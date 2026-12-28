package com.route.lms.common;

import com.route.lms.certificate.event.CertificateIssued;
import com.route.lms.certificate.event.CertificateListener;
import com.route.lms.common.mail.MailService;
import com.route.lms.enrollment.event.EnrollmentConfirmed;
import com.route.lms.enrollment.event.WelcomeListener;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

class EmailListenerTests {

    private static final EnrollmentConfirmed ENROLLED =
            new EnrollmentConfirmed(1L, "Sara Ali", "sara@example.test", "Spring Boot", "Feb 2027");

    private final JavaMailSender sender = Mockito.mock(JavaMailSender.class);
    private final MailService mail = new MailService(sender, "lms@example.test");

    @Test
    void enrollmentSendsAWelcomeEmail() {
        new WelcomeListener(mail).welcome(ENROLLED);
        SimpleMailMessage message = sent();
        assertThat(message.getFrom()).isEqualTo("lms@example.test");
        assertThat(message.getTo()).containsExactly("sara@example.test");
        assertThat(message.getSubject()).isEqualTo("Welcome to Spring Boot");
        assertThat(message.getText()).contains("Sara Ali", "Feb 2027");
    }

    @Test
    void certificateEmailHoldsTheCodeAndTheLink() {
        new CertificateListener(mail, "https://lms.example.test").announce(new CertificateIssued("AB12CD34",
                "Sara Ali", "sara@example.test", "Spring Boot", new BigDecimal("87.50")));
        assertThat(sent().getText()).contains("87.50", "code is AB12CD34",
                "https://lms.example.test/api/v1/certificates/verify/AB12CD34");
    }

    @Test
    void aMailServerThatIsDownFailsNothing() {
        doThrow(new MailSendException("down")).when(sender).send(any(SimpleMailMessage.class));
        assertThatCode(() -> new WelcomeListener(mail).welcome(ENROLLED)).doesNotThrowAnyException();
    }

    private SimpleMailMessage sent() {
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(message.capture());
        return message.getValue();
    }
}
