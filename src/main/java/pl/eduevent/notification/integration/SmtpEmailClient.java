package pl.eduevent.notification.integration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import pl.eduevent.notification.config.NotificationMailProperties;

/**
 * Wysyłka powiadomień przez SMTP (Spring Mail). Rejestrowana w {@code NotificationMailConfig},
 * gdy skonfigurowano serwer pocztowy.
 */
@Slf4j
public class SmtpEmailClient implements EmailClient {

    static final String SUBJECT_PREFIX = "[EduEvent] ";

    private final JavaMailSender mailSender;
    private final NotificationMailProperties properties;

    public SmtpEmailClient(JavaMailSender mailSender, NotificationMailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void send(String recipientEmail, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(recipientEmail);
        message.setSubject(SUBJECT_PREFIX + subject);
        message.setText(body + footer());
        mailSender.send(message);
        log.info("Moduł 7: wysłano e-mail '{}' do {}", subject, recipientEmail);
    }

    private String footer() {
        String appUrl = properties.appUrl().replaceAll("/+$", "");
        return "\n\nWszystkie powiadomienia: " + appUrl + "/#/notifications"
                + "\n\n--\nWiadomość wysłana automatycznie przez system EduEvent. Prosimy na nią nie odpowiadać.";
    }
}
