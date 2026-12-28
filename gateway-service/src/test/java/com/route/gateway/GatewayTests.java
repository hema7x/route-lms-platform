package com.route.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** Sends real requests through the gateway to a small server that stands in for lms-service. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayTests {

    private static final int LMS_PORT = freePort();

    @LocalServerPort int port;
    private final HttpClient http = HttpClient.newHttpClient();
    private HttpServer lms;
    private volatile String received;

    @DynamicPropertySource
    static void lms(DynamicPropertyRegistry registry) {
        registry.add("LMS_URL", () -> "http://localhost:" + LMS_PORT);
    }

    @BeforeEach
    void start() throws IOException {
        lms = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), LMS_PORT), 0);
        lms.createContext("/", exchange -> {
            var headers = exchange.getRequestHeaders();
            received = String.join(" ", exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                    headers.getFirst("X-Forwarded-Host"), headers.getFirst("Authorization"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = "{\"code\":\"COHORT_FULL\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(409, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        lms.start();
    }

    @AfterEach
    void stop() {
        lms.stop(0);
    }

    @Test
    void passesApiRequestsAndAnswersThroughUnchanged() throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/courses?q=a%20b", "{\"x\":1}");
        assertThat(received).isEqualTo("POST /api/v1/courses?q=a%20b localhost:" + port + " Bearer abc {\"x\":1}");
        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(response.body()).isEqualTo("{\"code\":\"COHORT_FULL\"}");
    }

    @Test
    void routesSwagger() throws Exception {
        send("GET", "/v3/api-docs", "");
        assertThat(received).startsWith("GET /v3/api-docs ");
    }

    @Test
    void hidesEverythingElse() throws Exception {
        assertThat(send("POST", "/internal/assist", "{}").statusCode()).isEqualTo(404);
        assertThat(received).isNull();
    }

    @Test
    void answers503WhenTheLmsIsDown() throws Exception {
        lms.stop(0);
        HttpResponse<String> response = send("GET", "/api/v1/courses", "");
        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(response.body()).contains("\"code\":\"LMS_UNAVAILABLE\"", "\"path\":\"/api/v1/courses\"");
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer abc").header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
