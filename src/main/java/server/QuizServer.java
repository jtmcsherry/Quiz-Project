package server;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.net.InetSocketAddress;
import java.io.*;

public class QuizServer {
    public static void main(String[] args) throws IOException {
        HttpServer server = start(8080);
        System.out.println("Quiz Project running at http://localhost:8080");
    }

    public static HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new StaticHandler());
        server.createContext("/api/sections", new SectionsHandler());
        server.createContext("/api/question", new QuestionHandler());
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

        String json = """
            {
                "sections": [
                    {"id": "math", "name": "Mathematics"},
                    {"id": "science", "name": "Science"},
                    {"id": "history", "name": "History"},
                    {"id": "geography", "name": "Geography"}
                ]
            }
            """;

        sendJson(exchange, json);
    }

    private void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes();
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }
}

class QuestionHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Content-Type", "application/json");

        try {
            String query = exchange.getRequestURI().getQuery();
            String section = "math";
            String difficulty = "easy";
            int count = 1;

            if (query != null) {
                for (String param : query.split("&")) {
                    String[] pair = param.split("=", 2);
                    if (pair.length == 2) {
                        switch (pair[0]) {
                            case "section" -> section = pair[1];
                            case "difficulty" -> difficulty = pair[1];
                            case "count" -> count = Math.min(Math.max(Integer.parseInt(pair[1]), 1), 20);
                        }
                    }
                }
            }

            String json = String.format("""
                {
                    "section": "%s",
                    "difficulty": "%s",
                    "count": %d,
                    "questions": [
                        {
                            "id": 1,
                            "question": "Placeholder question for %s (%s level)",
                            "options": ["Answer A", "Answer B", "Answer C", "Answer D"],
                            "correctIndex": 0
                        }
                    ]
                }
                """, escapeJson(section), escapeJson(difficulty), count,
                     escapeJson(section), escapeJson(difficulty));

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
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
