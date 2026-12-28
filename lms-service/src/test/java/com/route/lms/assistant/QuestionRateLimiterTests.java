package com.route.lms.assistant;

import com.route.lms.assistant.service.QuestionRateLimiter;
import com.route.lms.common.config.AssistantProperties;
import com.route.lms.common.error.ApiException;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

class QuestionRateLimiterTests {

    private static final Instant START = Instant.parse("2027-01-01T10:00:00Z");

    private final Clock clock = Mockito.mock(Clock.class);
    private final QuestionRateLimiter limiter = new QuestionRateLimiter(new AssistantProperties(
            URI.create("http://localhost"), "k", Duration.ofSeconds(1), Duration.ofSeconds(1), 10, 5), clock);

    @Test
    void theEleventhQuestionInAnHourIsRefused() {
        when(clock.instant()).thenReturn(START);
        ask(1L, 10);
        assertThatThrownBy(() -> limiter.acquire(1L)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getStatus().value()).isEqualTo(429));
        limiter.acquire(2L);

        when(clock.instant()).thenReturn(START.plus(Duration.ofMinutes(59)));
        assertThatThrownBy(() -> limiter.acquire(1L)).isInstanceOf(ApiException.class);
        when(clock.instant()).thenReturn(START.plus(Duration.ofMinutes(60)));
        ask(1L, 10);
    }

    @Test
    void parallelRequestsCannotPassTheLimit() {
        when(clock.instant()).thenReturn(START);
        AtomicInteger accepted = new AtomicInteger();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 200; i++) {
                executor.submit(() -> {
                    limiter.acquire(1L);
                    return accepted.incrementAndGet();
                });
            }
        }
        assertThat(accepted).hasValue(10);
    }

    private void ask(Long student, int times) {
        for (int i = 0; i < times; i++) {
            limiter.acquire(student);
        }
    }
}
