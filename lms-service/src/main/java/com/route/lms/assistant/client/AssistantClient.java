package com.route.lms.assistant.client;

import com.route.lms.assistant.dao.LessonChunk;
import com.route.lms.common.config.AssistantProperties;
import com.route.lms.common.error.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Calls assistant-service. Every failure becomes 503 ASSISTANT_UNAVAILABLE. */
@Slf4j
@Component
public class AssistantClient {

    private final AssistantProperties properties;
    private final JsonMapper json;
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    public AssistantClient(AssistantProperties properties, JsonMapper json) {
        this.properties = properties;
        this.json = json;
    }

    public String answerQuestion(String lessonTitle, String lessonContent, String question) {
        return assist(Map.of("type", "LESSON_QUESTION", "lessonTitle", lessonTitle, "lessonContent", lessonContent,
                "question", question), properties.questionTimeout());
    }

    public String answerCourseQuestion(List<LessonChunk> excerpts, String question) {
        return assist(Map.of("type", "COURSE_QUESTION", "question", question, "excerpts", excerpts.stream()
                .map(chunk -> Map.of("lessonTitle", chunk.lessonTitle(), "content", chunk.content())).toList()),
                properties.questionTimeout());
    }

    public String draftFeedback(String assignmentDescription, int maxScore, String submission) {
        return assist(Map.of("type", "FEEDBACK_DRAFT", "assignmentDescription", assignmentDescription,
                "maxScore", maxScore, "submission", submission), properties.draftTimeout());
    }

    /** At most 100 texts. */
    public Embeddings embed(List<String> texts) {
        return send("/internal/embed", Map.of("texts", texts), properties.questionTimeout(), Embeddings.class);
    }

    private String assist(Map<String, Object> body, Duration timeout) {
        return send("/internal/assist", body, timeout, Answer.class).text();
    }

    private <T> T send(String path, Map<String, Object> body, Duration timeout, Class<T> answerType) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.url() + path))
                .header("Content-Type", "application/json")
                .header("X-Internal-Key", properties.internalKey())
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
        // The timeout is on the future, because HttpRequest.timeout does not cover reading the body.
        CompletableFuture<HttpResponse<String>> call = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        try {
            HttpResponse<String> response = call.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() != 200) {
                throw unavailable("status " + response.statusCode());
            }
            return json.readValue(response.body(), answerType);
        } catch (TimeoutException e) {
            call.cancel(true);
            throw unavailable("no answer within " + timeout.toSeconds() + " seconds");
        } catch (ExecutionException e) {
            throw unavailable(String.valueOf(e.getCause()));
        } catch (JacksonException e) {
            throw unavailable("unreadable answer");
        } catch (InterruptedException e) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            throw unavailable("interrupted");
        }
    }

    private static ApiException unavailable(String reason) {
        log.warn("assistant-service call failed: {}", reason);
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ASSISTANT_UNAVAILABLE",
                "The AI assistant is not available right now");
    }

    private record Answer(String text) {
    }
}
