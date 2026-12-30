package com.route.lms.notification.event;

import com.route.lms.common.mail.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationMailer {

    private final MailService mail;
    private final String frontendUrl;

    public NotificationMailer(MailService mail, @Value("${app.frontend-url}") String frontendUrl) {
        this.mail = mail;
        this.frontendUrl = frontendUrl;
    }

    @Async
    @TransactionalEventListener
    public void send(NotificationCreated event) {
        mail.send(event.email(), "Route LMS: " + event.text(), """
                Hello %s,

                %s

                %s%s

                You can choose which emails you get in your profile.

                Route Academy""".formatted(event.name(), event.text(), frontendUrl, event.link()));
    }
}
