package server;

import org.junit.jupiter.api.*;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QuizServerTest {
    private static HttpServer server;
    private static int port = 8081;
    private static HttpClient client = HttpClient.newHttpClient();
    private static String authToken;
    private static String quizId;

    @BeforeAll
    static void setUp() throws IOException {
        server = QuizServer.start(port);
    }

    @AfterAll
    static void tearDown() {
        server.stop(0);
    }

    @Test
    @Order(1)
    void testSectionsEndpoint() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/sections"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Mathematics"));
        assertTrue(response.body().contains("Science"));
    }

    @Test
    @Order(2)
    void testRegister() throws Exception {
        String username = "test_" + System.currentTimeMillis();
        String body = "{\"username\":\"" + username + "\",\"password\":\"testpass\"}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"success\":true"));
    }

    @Test
    @Order(3)
    void testRegisterDuplicate() throws Exception {
        String username = "dupreg_" + System.currentTimeMillis();
        String body = "{\"username\":\"" + username + "\",\"password\":\"pass\"}";

        client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertTrue(response.body().contains("\"success\":false"));
    }

    @Test
    @Order(4)
    void testLogin() throws Exception {
        String username = "loginuser_" + System.currentTimeMillis();
        client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"mypass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"mypass\"}"))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"success\":true"));
        assertTrue(response.body().contains("\"token\":"));
    }

    @Test
    @Order(5)
    void testLoginWrongPassword() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"nonexistent\",\"password\":\"wrong\"}"))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertTrue(response.body().contains("\"success\":false"));
    }

    @Test
    @Order(6)
    void testQuizStart() throws Exception {
        String username = "quizuser_" + System.currentTimeMillis();
        client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        HttpResponse<String> loginRes = client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        authToken = loginRes.body().split("\"token\":\"")[1].split("\"")[0];

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/quiz/start"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"token\":\"" + authToken + "\",\"section\":\"math\",\"difficulty\":\"easy\",\"count\":3}"))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"quizId\":"));
        assertTrue(response.body().contains("\"question\":"));

        quizId = response.body().split("\"quizId\":\"")[1].split("\"")[0];
    }

    @Test
    @Order(7)
    void testQuizCheckCorrectAndWrong() throws Exception {
        // Submit a wrong answer first — unlocks the correctAnswer
        HttpRequest wrongReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/quiz/check"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"quizId\":\"" + quizId + "\",\"questionId\":0,\"answer\":\"-99999\"}"))
                .build();

        HttpResponse<String> wrongRes = client.send(wrongReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, wrongRes.statusCode());
        assertTrue(wrongRes.body().contains("\"correct\":false"));
        assertTrue(wrongRes.body().contains("\"attemptsUsed\":1"));
        assertTrue(wrongRes.body().contains("\"locked\":false"));

        // Extract correctAnswer from the wrong response
        String correctAnswer = wrongRes.body().split("\"correctAnswer\":\"")[1].split("\"")[0];

        // Submit the correct answer on second try
        HttpRequest correctReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/quiz/check"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"quizId\":\"" + quizId + "\",\"questionId\":0,\"answer\":\"" + correctAnswer + "\"}"))
                .build();

        HttpResponse<String> correctRes = client.send(correctReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, correctRes.statusCode());
        assertTrue(correctRes.body().contains("\"correct\":true"));
        assertTrue(correctRes.body().contains("\"attemptsUsed\":2"));
        assertTrue(correctRes.body().contains("\"locked\":true"));
    }

    @Test
    @Order(8)
    void testQuizCheckWrong() throws Exception {
        String username = "quizcheck2_" + System.currentTimeMillis();
        client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        HttpResponse<String> loginRes = client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        String token = loginRes.body().split("\"token\":\"")[1].split("\"")[0];

        HttpResponse<String> startRes = client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/quiz/start"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"token\":\"" + token + "\",\"section\":\"math\",\"difficulty\":\"easy\",\"count\":1}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        String qid = startRes.body().split("\"quizId\":\"")[1].split("\"")[0];

        // First wrong attempt - should not be locked, 1 attempt used
        HttpRequest wrong1 = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/quiz/check"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"quizId\":\"" + qid + "\",\"questionId\":0,\"answer\":\"wrong\"}"))
                .build();

        HttpResponse<String> resp1 = client.send(wrong1, HttpResponse.BodyHandlers.ofString());
        assertTrue(resp1.body().contains("\"correct\":false"));
        assertTrue(resp1.body().contains("\"attemptsUsed\":1"));
        assertTrue(resp1.body().contains("\"locked\":false"));

        // Second wrong attempt - should be locked, 2 attempts used
        HttpRequest wrong2 = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/quiz/check"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"quizId\":\"" + qid + "\",\"questionId\":0,\"answer\":\"stillwrong\"}"))
                .build();

        HttpResponse<String> resp2 = client.send(wrong2, HttpResponse.BodyHandlers.ofString());
        assertTrue(resp2.body().contains("\"correct\":false"));
        assertTrue(resp2.body().contains("\"attemptsUsed\":2"));
        assertTrue(resp2.body().contains("\"locked\":true"));
    }

    @Test
    @Order(9)
    void testQuizSubmit() throws Exception {
        // Use the quiz from testQuizStart - already answered one question correctly
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/quiz/submit"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"quizId\":\"" + quizId + "\"}"))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"success\":true"));
        assertTrue(response.body().contains("\"score\":"));
        assertTrue(response.body().contains("\"total\":3"));
    }

    @Test
    @Order(10)
    void testSaveResult() throws Exception {
        String username = "resultuser_" + System.currentTimeMillis();
        client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        HttpResponse<String> loginRes = client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        String token = loginRes.body().split("\"token\":\"")[1].split("\"")[0];

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/result"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"token\":\"" + token + "\",\"section\":\"math\",\"difficulty\":\"easy\","
                        + "\"score\":4,\"totalQuestions\":5,\"durationSeconds\":30}"))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertTrue(response.body().contains("\"success\":true"));
    }

    @Test
    @Order(11)
    void testStats() throws Exception {
        String username = "statshttp_" + System.currentTimeMillis();
        client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        HttpResponse<String> loginRes = client.send(HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + username + "\",\"password\":\"pass\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());

        String token = loginRes.body().split("\"token\":\"")[1].split("\"")[0];

        HttpRequest statsReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/stats?token=" + token))
                .GET()
                .build();

        HttpResponse<String> response = client.send(statsReq, HttpResponse.BodyHandlers.ofString());
        assertTrue(response.body().contains("\"success\":true"));
    }

    @Test
    @Order(12)
    void testStaticFileServed() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Quiz Project"));
    }

    @Test
    @Order(13)
    void testNotFound() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/nonexistent.html"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(404, response.statusCode());
    }
}
