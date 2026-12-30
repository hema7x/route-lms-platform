package com.route.lms.auth.event;

import com.route.lms.common.mail.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PasswordResetListener {

    private final MailService mail;
    private final String frontendUrl;

    public PasswordResetListener(MailService mail, @Value("${app.frontend-url}") String frontendUrl) {
        this.mail = mail;
        this.frontendUrl = frontendUrl;
    }

    @Async
    @TransactionalEventListener
    public void sendLink(PasswordResetRequested event) {
        mail.send(event.email(), "Reset your Route LMS password", """
                Hello %s,

                Open this link to choose a new password. It works for 30 minutes.

                %s/reset-password?token=%s

                If you did not ask for this, ignore this email.

                Route Academy""".formatted(event.name(), frontendUrl, event.token()));
    }
}
