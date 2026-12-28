package com.route.lms.common.logging;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Logs every service method that takes longer than 500 ms, also when it fails. It logs only the name and the
 * duration, never the arguments, because they can hold passwords and tokens.
 */
@Slf4j
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE) // Around the transaction, so a slow commit counts too.
public class SlowServiceAspect {

    private static final long LIMIT_MS = 500;

    @Around("execution(* com.route.lms..service..*(..))")
    public Object time(ProceedingJoinPoint call) throws Throwable {
        long start = System.nanoTime();
        try {
            return call.proceed();
        } finally {
            long duration = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            if (duration > LIMIT_MS) {
                log.warn("Slow service method {} took {} ms", call.getSignature().toShortString(), duration);
            }
        }
    }
}
