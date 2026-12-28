package com.route.lms.enrollment.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Runs after the commit, so nobody is welcomed to an enrollment that was rolled back. */
@Slf4j
@Component
public class WelcomeListener {

    @TransactionalEventListener
    public void welcome(EnrollmentConfirmed event) {
        log.info("Welcome {}! You are enrolled in {} ({}), enrollment {}", event.studentName(), event.courseTitle(),
                event.cohortName(), event.enrollmentId());
    }
}
