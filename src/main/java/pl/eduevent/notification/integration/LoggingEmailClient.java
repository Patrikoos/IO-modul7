package pl.eduevent.notification.integration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Fallback;
import org.springframework.stereotype.Component;

/**
 * Domyślna implementacja (stub) kanału e-mail: zapisuje wiadomość w logu.
 * Bean z prawdziwą wysyłką (np. JavaMailSender) zastąpi ten fallback bez zmian w serwisie.
 */
@Slf4j
@Component
@Fallback
class LoggingEmailClient implements EmailClient {

    @Override
    public void send(String recipientEmail, String subject, String body) {
        log.info("[Moduł 7 e-mail stub] Do: {}, temat: '{}', treść: '{}'", recipientEmail, subject, body);
    }
}
