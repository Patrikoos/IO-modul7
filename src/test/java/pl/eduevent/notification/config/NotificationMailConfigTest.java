package pl.eduevent.notification.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import pl.eduevent.notification.integration.SmtpEmailClient;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMailConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(NotificationMailConfig.class);

    @Test
    @DisplayName("Bez MAIL_HOST nie rejestruje klienta SMTP (zostaje stub logujący)")
    void withoutHost_noSmtpClient() {
        runner.withPropertyValues("eduevent.notifications.email.smtp.host=")
                .run(context -> assertThat(context).doesNotHaveBean(SmtpEmailClient.class));
    }

    @Test
    @DisplayName("Z MAIL_HOST rejestruje klienta SMTP")
    void withHost_registersSmtpClient() {
        runner.withPropertyValues("eduevent.notifications.email.smtp.host=smtp.example.org")
                .run(context -> assertThat(context).hasSingleBean(SmtpEmailClient.class));
    }

    @Test
    @DisplayName("Konfiguruje serwer, port, logowanie i STARTTLS")
    void mailSender_usesSmtpSettings() {
        JavaMailSenderImpl sender = NotificationMailConfig.notificationMailSender(
                new NotificationMailProperties.Smtp(" smtp.example.org ", 2525, "user", "secret", true, false));

        assertThat(sender.getHost()).isEqualTo("smtp.example.org");
        assertThat(sender.getPort()).isEqualTo(2525);
        assertThat(sender.getUsername()).isEqualTo("user");
        assertThat(sender.getJavaMailProperties())
                .containsEntry("mail.smtp.auth", "true")
                .containsEntry("mail.smtp.starttls.enable", "false");
    }

    @Test
    @DisplayName("Bez loginu nie próbuje uwierzytelniania (np. Mailpit)")
    void mailSender_withoutUsername_disablesAuth() {
        JavaMailSenderImpl sender = NotificationMailConfig.notificationMailSender(
                new NotificationMailProperties.Smtp("localhost", 1025, "", "", true, false));

        assertThat(sender.getUsername()).isNull();
        assertThat(sender.getJavaMailProperties()).containsEntry("mail.smtp.auth", "false");
    }
}
