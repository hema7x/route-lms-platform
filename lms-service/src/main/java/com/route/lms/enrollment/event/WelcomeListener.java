package com.route.lms.enrollment.event;

import com.route.lms.common.mail.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Runs after the commit, so nobody is welcomed to an enrollment that was rolled back. */
@Slf4j
@Component
@RequiredArgsConstructor
public class WelcomeListener {

    private final MailService mail;

    @Async
    @TransactionalEventListener
    public void welcome(EnrollmentConfirmed event) {
        log.info("Welcome {}! You are enrolled in {} ({}), enrollment {}", event.studentName(), event.courseTitle(),
                event.cohortName(), event.enrollmentId());
        mail.send(event.studentEmail(), "Welcome to " + event.courseTitle(), """
                Hello %s,

                You are enrolled in %s (%s).

                Route Academy""".formatted(event.studentName(), event.courseTitle(), event.cohortName()));
    }
}
