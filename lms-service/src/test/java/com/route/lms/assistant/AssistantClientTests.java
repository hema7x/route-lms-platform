package com.route.lms.assistant;

import com.jayway.jsonpath.JsonPath;
import com.route.lms.assistant.client.AssistantClient;
import com.route.lms.common.config.AssistantProperties;
import com.route.lms.common.error.ApiException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AssistantClientTests {

    private HttpServer server;
    private AssistantClient client;
    private volatile int status = 200;
    private volatile String body = "{\"text\":\"إجابة\"}";
    private volatile Duration bodyDelay = Duration.ZERO;
    private volatile String receivedKey;
    private volatile String receivedBody;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/internal/assist", exchange -> {
            receivedKey = exchange.getRequestHeaders().getFirst("X-Internal-Key");
            receivedBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().flush();
            try {
                Thread.sleep(bodyDelay);
                exchange.getResponseBody().write(bytes);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
        client = new AssistantClient(new AssistantProperties(
                URI.create("http://localhost:" + server.getAddress().getPort()), "the-key",
                Duration.ofMillis(700), Duration.ofSeconds(5), 10, 5), JsonMapper.builder().build());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void sendsTheKeyAndTheLesson() {
        assertThat(client.answerQuestion("T", "C", "س؟")).isEqualTo("إجابة");
        assertThat(receivedKey).isEqualTo("the-key");
        assertThat(JsonPath.<String>read(receivedBody, "$.type")).isEqualTo("LESSON_QUESTION");
        assertThat(JsonPath.<String>read(receivedBody, "$.question")).isEqualTo("س؟");
    }

    @Test
    void aSlowAnswerIsUnavailableEvenAfterTheHeadersArrived() {
        bodyDelay = Duration.ofSeconds(3);
        long start = System.nanoTime();
        assertUnavailable();
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
    }

    @Test
    void errorsAndUnreadableAnswersAreUnavailable() {
        status = 500;
        assertUnavailable();
        status = 200;
        body = "not json";
        assertUnavailable();
    }

    @Test
    void aStoppedServiceIsUnavailable() {
        server.stop(0);
        assertUnavailable();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> client.answerQuestion("T", "C", "Q")).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(503);
            assertThat(e.getCode()).isEqualTo("ASSISTANT_UNAVAILABLE");
        });
    }
}
