package com.route.lms.common.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;

@Validated
@ConfigurationProperties("app.assistant")
public record AssistantProperties(
        @NotNull URI url,
        @NotBlank String internalKey,
        @NotNull Duration questionTimeout,
        @NotNull Duration draftTimeout,
        @Positive int questionsPerHour,
        @Positive int parallelDrafts) {

    /** Records print every field by default; the key must never reach a log. */
    @Override
    public String toString() {
        return "AssistantProperties[url=" + url + "]";
    }
}
