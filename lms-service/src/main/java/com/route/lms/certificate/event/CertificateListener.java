package com.route.lms.certificate.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Runs after the commit, so a certificate that was rolled back is never announced. */
@Slf4j
@Component
public class CertificateListener {

    @TransactionalEventListener
    public void announce(CertificateIssued event) {
        log.info("Certificate {} issued to {} for {} with grade {}", event.verificationCode(), event.studentName(),
                event.courseTitle(), event.finalGrade());
    }
}
