package pl.eduevent.notification.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import pl.eduevent.notification.config.NotificationMailProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SmtpEmailClientTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    @DisplayName("Wysyła wiadomość z nadawcą, prefiksem tematu i linkiem do powiadomień")
    void send_buildsMessage() {
        var properties = new NotificationMailProperties("EduEvent <noreply@test.local>", "http://localhost:5173/", null);
        var client = new SmtpEmailClient(mailSender, properties);

        client.send("anna@example.org", "Przypomnienie: Warsztaty", "Przypominamy o wydarzeniu.");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getFrom()).isEqualTo("EduEvent <noreply@test.local>");
        assertThat(message.getTo()).containsExactly("anna@example.org");
        assertThat(message.getSubject()).isEqualTo("[EduEvent] Przypomnienie: Warsztaty");
        assertThat(message.getText())
                .startsWith("Przypominamy o wydarzeniu.")
                .contains("http://localhost:5173/#/notifications");
    }
}
