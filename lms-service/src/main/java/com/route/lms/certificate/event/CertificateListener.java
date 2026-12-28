package com.route.lms.certificate.event;

import com.route.lms.common.mail.MailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Runs after the commit, so a certificate that was rolled back is never announced. */
@Slf4j
@Component
public class CertificateListener {

    private final MailService mail;
    private final String publicUrl;

    public CertificateListener(MailService mail, @Value("${app.public-url}") String publicUrl) {
        this.mail = mail;
        this.publicUrl = publicUrl;
    }

    @Async
    @TransactionalEventListener
    public void announce(CertificateIssued event) {
        log.info("Certificate {} issued to {} for {} with grade {}", event.verificationCode(), event.studentName(),
                event.courseTitle(), event.finalGrade());
        mail.send(event.studentEmail(), "Your certificate for " + event.courseTitle(), """
                Congratulations %s,

                You passed %s with a final grade of %s.

                Your certificate code is %s. Anyone can check it here:
                %s/api/v1/certificates/verify/%s

                Route Academy""".formatted(event.studentName(), event.courseTitle(), event.finalGrade(),
                event.verificationCode(), publicUrl, event.verificationCode()));
    }
}
