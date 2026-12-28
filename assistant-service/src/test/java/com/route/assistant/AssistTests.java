package com.route.assistant;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the whole service against a small HTTP server that answers like Gemini. */
@SpringBootTest(properties = {"app.internal-key=test-key", "spring.ai.model.chat=google-genai",
        "spring.ai.google.genai.api-key=test-gemini-key", "spring.ai.google.genai.chat.model=test-model"})
@AutoConfigureMockMvc
class AssistTests {

    private static final HttpServer GEMINI = startFakeGemini();
    private static final String QUESTION = """
            {"type":"LESSON_QUESTION","lessonTitle":"Classes","lessonContent":"class A { int x; } uses {braces} 100%",
             "question":"What is a class?"}""";

    private static volatile int modelStatus;
    private static volatile String modelAnswer;
    private static volatile String modelRequest;
    private static volatile String modelPath;
    private static volatile String modelKey;

    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void gemini(DynamicPropertyRegistry registry) {
        registry.add("app.gemini.base-url", () -> "http://localhost:" + GEMINI.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        GEMINI.stop(0);
    }

    @BeforeEach
    void setUp() {
        modelStatus = 200;
        modelAnswer = " A blueprint. ";
        modelRequest = null;
    }

    @Test
    void answersALessonQuestionFromTheLesson() throws Exception {
        send("test-key", QUESTION).andExpect(status().isOk()).andExpect(jsonPath("$.text").value("A blueprint."));
        assertThat(modelPath).isEqualTo("/v1beta/models/test-model:generateContent");
        assertThat(modelKey).isEqualTo("test-gemini-key");
        assertThat(JsonPath.<String>read(modelRequest, "$.systemInstruction.parts[0].text")).contains("only the text inside <lesson>");
        assertThat(JsonPath.<String>read(modelRequest, "$.contents[0].parts[0].text"))
                .contains("class A { int x; } uses {braces} 100%", "What is a class?");
    }

    @Test
    void draftsFeedbackWithoutAScore() throws Exception {
        send("test-key", """
                {"type":"FEEDBACK_DRAFT","assignmentDescription":"Write a loop","maxScore":20,"submission":"for(;;){}"}""")
                .andExpect(status().isOk());
        assertThat(JsonPath.<String>read(modelRequest, "$.systemInstruction.parts[0].text"))
                .contains("Strengths, Problems, Suggestion", "Do not give a score");
        assertThat(JsonPath.<String>read(modelRequest, "$.contents[0].parts[0].text")).contains("Write a loop", "for(;;){}");
    }

    @Test
    void rejectsAMissingOrWrongKey() throws Exception {
        send(null, QUESTION).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        send("wrong", QUESTION).andExpect(status().isUnauthorized());
        assertThat(modelRequest).isNull();
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        send("test-key", "{\"type\":\"OTHER\"}").andExpect(status().isBadRequest());
        send("test-key", "{\"type\":\"LESSON_QUESTION\",\"lessonTitle\":\"t\"}").andExpect(status().isBadRequest());
    }

    @Test
    void reportsAFailingModel() throws Exception {
        modelStatus = 500;
        send("test-key", QUESTION).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MODEL_UNAVAILABLE"));
        modelStatus = 200;
        modelAnswer = " ";
        send("test-key", QUESTION).andExpect(status().isServiceUnavailable());
    }

    private ResultActions send(String key, String json) throws Exception {
        var request = post("/internal/assist").contentType(MediaType.APPLICATION_JSON).content(json);
        if (key != null) {
            request.header("X-Internal-Key", key);
        }
        return mvc.perform(request);
    }

    private static HttpServer startFakeGemini() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                modelPath = exchange.getRequestURI().getPath();
                modelKey = exchange.getRequestHeaders().getFirst("x-goog-api-key");
                modelRequest = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                byte[] body = """
                        {"candidates":[{"index":0,"finishReason":"STOP",
                         "content":{"role":"model","parts":[{"text":"%s"}]}}]}""".formatted(modelAnswer)
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(modelStatus, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
