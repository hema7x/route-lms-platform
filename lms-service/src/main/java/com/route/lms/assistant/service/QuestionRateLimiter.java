package com.route.lms.assistant.service;

import com.route.lms.common.config.AssistantProperties;
import com.route.lms.common.error.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class QuestionRateLimiter {

    private static final Duration WINDOW = Duration.ofHours(1);

    private final AssistantProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<Long, Deque<Instant>> questions = new ConcurrentHashMap<>();

    public void acquire(Long studentId) {
        Instant now = clock.instant();
        questions.compute(studentId, (id, times) -> {
            Deque<Instant> recent = times == null ? new ArrayDeque<>() : times;
            while (!recent.isEmpty() && !recent.peekFirst().isAfter(now.minus(WINDOW))) {
                recent.pollFirst();
            }
            if (recent.size() >= properties.questionsPerHour()) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                        "You can ask " + properties.questionsPerHour() + " questions per hour");
            }
            recent.addLast(now);
            return recent;
        });
    }
}
