package com.route.assistant.config;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.time.Duration;

/** Replaces the client of Spring AI, which has no setting for the timeout, the retries or the address. */
@Configuration
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "google-genai")
public class GeminiConfig {

    @Bean
    Client googleGenAiClient(@Value("${spring.ai.google.genai.api-key}") String apiKey,
                             @Value("${app.gemini.timeout}") Duration timeout,
                             @Value("${app.gemini.base-url:}") String baseUrl) {
        Assert.hasText(apiKey, "GEMINI_API_KEY must be set, or use ASSISTANT_PROVIDER=ollama");
        HttpOptions.Builder http = HttpOptions.builder()
                .apiVersion("v1beta")
                .timeout((int) timeout.toMillis())
                .retryOptions(HttpRetryOptions.builder().attempts(1).build());
        if (StringUtils.hasText(baseUrl)) {
            http.baseUrl(baseUrl);
        }
        return Client.builder().apiKey(apiKey).httpOptions(http.build()).build();
    }

    @Bean
    GoogleGenAiEmbeddingConnectionDetails embeddingConnection(Client client) {
        return GoogleGenAiEmbeddingConnectionDetails.builder().genAiClient(client).build();
    }
}
