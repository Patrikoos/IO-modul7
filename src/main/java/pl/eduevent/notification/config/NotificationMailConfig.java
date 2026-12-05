package pl.eduevent.notification.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.util.StringUtils;
import pl.eduevent.notification.integration.SmtpEmailClient;

import java.util.Properties;

/**
 * Kanał e-mail Modułu 7. Gdy podano {@code MAIL_HOST}, rejestruje {@link SmtpEmailClient}, który zastępuje
 * stub {@code LoggingEmailClient} (oznaczony {@code @Fallback}). Wysyłka odbywa się asynchronicznie,
 * aby żądanie użytkownika nie czekało na serwer SMTP.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
@EnableConfigurationProperties(NotificationMailProperties.class)
class NotificationMailConfig {

    @Bean
    @Conditional(SmtpConfiguredCondition.class)
    SmtpEmailClient smtpEmailClient(NotificationMailProperties properties) {
        return new SmtpEmailClient(notificationMailSender(properties.smtp()), properties);
    }

    static JavaMailSenderImpl notificationMailSender(NotificationMailProperties.Smtp smtp) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(smtp.host().trim());
        sender.setPort(smtp.port());
        sender.setDefaultEncoding("UTF-8");
        if (StringUtils.hasText(smtp.username())) {
            sender.setUsername(smtp.username());
            sender.setPassword(smtp.password());
        }
        Properties javaMail = sender.getJavaMailProperties();
        javaMail.put("mail.transport.protocol", "smtp");
        javaMail.put("mail.smtp.auth", String.valueOf(smtp.auth() && StringUtils.hasText(smtp.username())));
        javaMail.put("mail.smtp.starttls.enable", String.valueOf(smtp.starttls()));
        javaMail.put("mail.smtp.connectiontimeout", "5000");
        javaMail.put("mail.smtp.timeout", "10000");
        javaMail.put("mail.smtp.writetimeout", "10000");
        return sender;
    }
}
