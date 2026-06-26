package server;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import database.DatabaseManager;
import database.PasswordHasher;
import database.SessionManager;
import quiz.Question;
import quiz.QuestionGenerator;
import quiz.QuizManager;
import quiz.QuizSession;
import quiz.SectionRegistry;

import java.net.InetSocketAddress;
import java.io.*;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class QuizServer {
    public static void main(String[] args) throws IOException {
        HttpServer server = start(8080);
        System.out.println("Quiz Project running at http://localhost:8080");
    }

    public static HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new StaticHandler());
        server.createContext("/api/sections", new SectionsHandler());
        server.createContext("/api/quiz/start", new QuizStartHandler());
        server.createContext("/api/quiz/check", new QuizCheckHandler());
        server.createContext("/api/quiz/submit", new QuizSubmitHandler());
        server.createContext("/api/register", new RegisterHandler());
        server.createContext("/api/login", new LoginHandler());
        server.createContext("/api/result", new SaveResultHandler());
        server.createContext("/api/stats", new StatsHandler());
        server.setExecutor(null);
        server.start();
        return server;
    }
}

class StaticHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";

        InputStream is = getClass().getResourceAsStream("/static" + path);
        if (is == null) {
            String response = "404 Not Found";
            exchange.sendResponseHeaders(404, response.length());
            exchange.getResponseBody().write(response.getBytes());
            exchange.getResponseBody().close();
            return;
        }

        String contentType = "text/html";
        if (path.endsWith(".css")) contentType = "text/css";
        else if (path.endsWith(".js")) contentType = "application/javascript";

        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, 0);
        is.transferTo(exchange.getResponseBody());
        exchange.getResponseBody().close();
        is.close();
    }
}

class SectionsHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        StringBuilder json = new StringBuilder("{\"sections\":[");
        boolean first = true;
        for (Map.Entry<String, String> entry : SectionRegistry.getSections().entrySet()) {
            if (!first) json.append(",");
            json.append(String.format("{\"id\":\"%s\",\"name\":\"%s\"}", entry.getKey(), entry.getValue()));
            first = false;
        }
        json.append("]}");

        sendJson(exchange, json.toString());
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }
}

class QuizStartHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String body = new String(exchange.getRequestBody().readAllBytes());
            String token = extractJsonValue(body, "token");
            String section = extractJsonValue(body, "section");
            String difficulty = extractJsonValue(body, "difficulty");
            int count = Integer.parseInt(extractJsonValueRaw(body, "count"));

            if (token == null || section == null || difficulty == null) {
                sendJson(exchange, "{\"error\":\"Missing required fields\"}");
                return;
            }

            String username = SessionManager.getInstance().getUsername(token);
            if (username == null) {
                sendJson(exchange, "{\"error\":\"Invalid session\"}");
                return;
            }

            Integer userId = DatabaseManager.getInstance().getUserId(username);
            if (userId == null) {
                sendJson(exchange, "{\"error\":\"User not found\"}");
                return;
            }

            // TODO: Replace placeholder with real QuestionGenerator calls
            QuestionGenerator generator = SectionRegistry.getGenerator(section);
            Question[] questions;
            if (generator != null) {
                questions = generator.generateQuestions(difficulty, Math.min(Math.max(count, 1), 20));
            } else {
                questions = new Question[0];
            }

            QuizSession session = QuizManager.getInstance().createSession(
                    userId, section, difficulty, Arrays.asList(questions));

            StringBuilder json = new StringBuilder();
            json.append(String.format("{\"quizId\":\"%s\",\"questions\":[", session.getQuizId()));
            List<Question> qs = session.getQuestions();
            for (int i = 0; i < qs.size(); i++) {
                if (i > 0) json.append(",");
                json.append(String.format("{\"id\":%d,\"question\":\"%s\"}",
                        i, escapeJson(qs.get(i).getQuestion())));
            }
            json.append("]}");

            sendJson(exchange, json.toString());
        } catch (Exception e) {
            sendJson(exchange, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private String extractJsonValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf("\"", start);
        if (end == -1) return null;
        return json.substring(start, end);
    }

    private String extractJsonValueRaw(String json, String key) {
        String search = "\"" + key + "\":";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf(",", start);
        if (end == -1) end = json.indexOf("}", start);
        if (end == -1) return null;
        return json.substring(start, end).trim();
    }
}

class QuizCheckHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String body = new String(exchange.getRequestBody().readAllBytes());
            String quizId = extractJsonValue(body, "quizId");
            int questionId = Integer.parseInt(extractJsonValueRaw(body, "questionId"));
            String answer = extractJsonValue(body, "answer");

            if (quizId == null || answer == null) {
                sendJson(exchange, "{\"error\":\"Missing required fields\"}");
                return;
            }

            QuizSession session = QuizManager.getInstance().getSession(quizId);
            if (session == null || session.isSubmitted()) {
                sendJson(exchange, "{\"error\":\"Invalid or expired quiz\"}");
                return;
            }

            QuizSession.CheckResult result = session.checkAnswer(questionId, answer);
            if (result == null) {
                sendJson(exchange, "{\"error\":\"Invalid question ID\"}");
                return;
            }

            String json = String.format(
                "{\"correct\":%b,\"correctAnswer\":\"%s\",\"attemptsUsed\":%d,\"locked\":%b}",
                result.correct, escapeJson(result.correctAnswer),
                result.attemptsUsed, result.locked);

            sendJson(exchange, json);
        } catch (Exception e) {
            sendJson(exchange, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private String extractJsonValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf("\"", start);
        if (end == -1) return null;
        return json.substring(start, end);
    }

    private String extractJsonValueRaw(String json, String key) {
        String search = "\"" + key + "\":";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf(",", start);
        if (end == -1) end = json.indexOf("}", start);
        if (end == -1) return null;
        return json.substring(start, end).trim();
    }
}

class QuizSubmitHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String body = new String(exchange.getRequestBody().readAllBytes());
            String quizId = extractJsonValue(body, "quizId");

            if (quizId == null) {
                sendJson(exchange, "{\"error\":\"Missing quizId\"}");
                return;
            }

            QuizSession session = QuizManager.getInstance().getSession(quizId);
            if (session == null || session.isSubmitted()) {
                sendJson(exchange, "{\"error\":\"Invalid or already submitted\"}");
                return;
            }

            QuizSession.QuizResult result = session.submit();
            if (result == null) {
                sendJson(exchange, "{\"error\":\"Failed to submit\"}");
                return;
            }

            DatabaseManager.getInstance().saveGameResult(
                session.getUserId(), session.getSection(), session.getDifficulty(),
                result.score, result.total, result.durationSeconds);

            String json = String.format(
                "{\"success\":true,\"score\":%d,\"total\":%d,\"durationSeconds\":%d}",
                result.score, result.total, result.durationSeconds);

            sendJson(exchange, json);
            QuizManager.getInstance().removeSession(quizId);
        } catch (Exception e) {
            sendJson(exchange, "{\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private String extractJsonValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf("\"", start);
        if (end == -1) return null;
        return json.substring(start, end);
    }
}

class RegisterHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String body = new String(exchange.getRequestBody().readAllBytes());
            String username = extractJsonValue(body, "username");
            String password = extractJsonValue(body, "password");

            if (username == null || password == null || username.isEmpty() || password.isEmpty()) {
                sendJson(exchange, "{\"success\":false,\"error\":\"Username and password required\"}");
                return;
            }

            DatabaseManager db = DatabaseManager.getInstance();
            String hash = PasswordHasher.hash(password);
            boolean success = db.registerUser(username, hash);

            if (success) {
                sendJson(exchange, "{\"success\":true}");
            } else {
                sendJson(exchange, "{\"success\":false,\"error\":\"Username already taken\"}");
            }
        } catch (Exception e) {
            sendJson(exchange, "{\"success\":false,\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private String extractJsonValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf("\"", start);
        if (end == -1) return null;
        return json.substring(start, end);
    }
}

class LoginHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String body = new String(exchange.getRequestBody().readAllBytes());
            String username = extractJsonValue(body, "username");
            String password = extractJsonValue(body, "password");

            if (username == null || password == null) {
                sendJson(exchange, "{\"success\":false,\"error\":\"Username and password required\"}");
                return;
            }

            DatabaseManager db = DatabaseManager.getInstance();
            String storedHash = db.getPasswordHash(username);

            if (storedHash != null && PasswordHasher.verify(password, storedHash)) {
                String token = SessionManager.getInstance().createSession(username);
                sendJson(exchange, String.format("{\"success\":true,\"token\":\"%s\",\"username\":\"%s\"}",
                        token, escapeJson(username)));
            } else {
                sendJson(exchange, "{\"success\":false,\"error\":\"Invalid username or password\"}");
            }
        } catch (Exception e) {
            sendJson(exchange, "{\"success\":false,\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private String extractJsonValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf("\"", start);
        if (end == -1) return null;
        return json.substring(start, end);
    }
}

class SaveResultHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String body = new String(exchange.getRequestBody().readAllBytes());
            String token = extractJsonValue(body, "token");
            String section = extractJsonValue(body, "section");
            String difficulty = extractJsonValue(body, "difficulty");
            int score = Integer.parseInt(extractJsonValueRaw(body, "score"));
            int totalQuestions = Integer.parseInt(extractJsonValueRaw(body, "totalQuestions"));
            int durationSeconds = Integer.parseInt(extractJsonValueRaw(body, "durationSeconds"));

            String username = SessionManager.getInstance().getUsername(token);
            if (username == null) {
                sendJson(exchange, "{\"success\":false,\"error\":\"Invalid session\"}");
                return;
            }

            DatabaseManager db = DatabaseManager.getInstance();
            Integer userId = db.getUserId(username);
            if (userId == null) {
                sendJson(exchange, "{\"success\":false,\"error\":\"User not found\"}");
                return;
            }

            boolean saved = db.saveGameResult(userId, section, difficulty, score, totalQuestions, durationSeconds);
            if (saved) {
                sendJson(exchange, "{\"success\":true}");
            } else {
                sendJson(exchange, "{\"success\":false,\"error\":\"Failed to save result\"}");
            }
        } catch (Exception e) {
            sendJson(exchange, "{\"success\":false,\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private String extractJsonValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf("\"", start);
        if (end == -1) return null;
        return json.substring(start, end);
    }

    private String extractJsonValueRaw(String json, String key) {
        String search = "\"" + key + "\":";
        int start = json.indexOf(search);
        if (start == -1) return null;
        start += search.length();
        int end = json.indexOf(",", start);
        if (end == -1) end = json.indexOf("}", start);
        if (end == -1) return null;
        return json.substring(start, end).trim();
    }
}

class StatsHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String query = exchange.getRequestURI().getQuery();
            String token = null;
            if (query != null) {
                for (String param : query.split("&")) {
                    String[] pair = param.split("=", 2);
                    if (pair.length == 2 && pair[0].equals("token")) {
                        token = pair[1];
                    }
                }
            }

            String username = SessionManager.getInstance().getUsername(token);
            if (username == null) {
                sendJson(exchange, "{\"success\":false,\"error\":\"Invalid session\"}");
                return;
            }

            DatabaseManager db = DatabaseManager.getInstance();
            Integer userId = db.getUserId(username);
            if (userId == null) {
                sendJson(exchange, "{\"success\":false,\"error\":\"User not found\"}");
                return;
            }

            Map<String, Object> stats = db.getUserStats(userId);
            if (stats == null || (int) stats.get("gamesPlayed") == 0) {
                sendJson(exchange, "{\"success\":true,\"gamesPlayed\":0,\"message\":\"No games played yet\"}");
                return;
            }

            String json = String.format(
                "{\"success\":true,\"gamesPlayed\":%d,\"averagePercentage\":%.1f,"
                + "\"averageDurationSeconds\":%.0f,\"mostCommonSection\":\"%s\","
                + "\"mostCommonDifficulty\":\"%s\"}",
                (int) stats.get("gamesPlayed"),
                (double) stats.get("averagePercentage"),
                (double) stats.get("averageDurationSeconds"),
                stats.get("mostCommonSection") != null ? stats.get("mostCommonSection") : "",
                stats.get("mostCommonDifficulty") != null ? stats.get("mostCommonDifficulty") : ""
            );

            sendJson(exchange, json);
        } catch (Exception e) {
            sendJson(exchange, "{\"success\":false,\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        }
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
