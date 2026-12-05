package pl.eduevent.notification.integration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.eduevent.event.dto.EventCreateRequest;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.event.dto.EventUpdateRequest;
import pl.eduevent.event.service.EventService;
import pl.eduevent.notification.api.INotificationService;
import pl.eduevent.notification.dto.NotificationDto;
import pl.eduevent.notification.model.NotificationType;
import pl.eduevent.users.PostgresIntegrationTest;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.RegisterRequest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Przepływ end-to-end: Moduł 2 (wydarzenia) -> Moduł 7 (powiadomienia), z odbiorcami z tabeli zapisów Modułu 4.
 */
@SpringBootTest(properties = "eduevent.notifications.reminders.enabled=false")
class NotificationIntegrationIT extends PostgresIntegrationTest {

    @Autowired private IAuth auth;
    @Autowired private EventService eventService;
    @Autowired private INotificationService notificationService;
    @Autowired private JdbcTemplate sql;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Zmiana terminu i usunięcie wydarzenia tworzą powiadomienia dla zapisanych uczestników")
    void eventChangesNotifyRegisteredParticipants() {
        UUID organizerId = register("organizator7");
        UUID confirmedId = register("uczestnik7a");
        UUID waitlistId = register("uczestnik7b");
        sql.update("UPDATE users SET role = 'ORGANIZER' WHERE id = ?", organizerId);
        UUID categoryId = sql.queryForObject("SELECT id FROM event_categories ORDER BY name LIMIT 1", UUID.class);

        signInAs(organizerId, "ORGANIZER");
        LocalDate date = LocalDate.now().plusDays(10);
        EventResponse event = eventService.createEvent(new EventCreateRequest("Warsztaty Spring", "opis", date,
                LocalTime.of(14, 30), 90, "Sala 101", "dr Nowak", 30, categoryId, true));
        sql.update("INSERT INTO event_registrations (event_id, user_id, status) VALUES (?, ?, 'CONFIRMED')",
                event.id(), confirmedId);
        sql.update("INSERT INTO event_registrations (event_id, user_id, status, waitlist_position) VALUES (?, ?, 'WAITLIST', 1)",
                event.id(), waitlistId);

        eventService.updateEvent(event.id(), new EventUpdateRequest("Warsztaty Spring", "opis", date.plusDays(1),
                LocalTime.of(15, 0), 90, "Sala 202", "dr Nowak", 30, categoryId));

        assertThat(notificationService.getHistory(confirmedId))
                .singleElement()
                .satisfies(n -> {
                    assertThat(n.type()).isEqualTo(NotificationType.EVENT_UPDATED);
                    assertThat(n.eventId()).isEqualTo(event.id());
                    assertThat(n.message()).contains("Sala 202", "15:00");
                });
        assertThat(notificationService.getHistory(waitlistId)).hasSize(1);

        eventService.deleteEvent(event.id());

        List<NotificationDto> history = notificationService.getHistory(confirmedId);
        assertThat(history).extracting(NotificationDto::type)
                .containsExactlyInAnyOrder(NotificationType.EVENT_UPDATED, NotificationType.EVENT_CANCELLED);
        assertThat(history).filteredOn(n -> n.type() == NotificationType.EVENT_CANCELLED)
                .singleElement()
                .satisfies(n -> assertThat(n.eventId()).isNull());
        // Powiadomienie o zmianie zostaje w historii, a powiązanie z usuniętym wydarzeniem jest zerowane.
        assertThat(history).allSatisfy(n -> assertThat(n.eventId()).isNull());
    }

    @Test
    @DisplayName("Zapis (Moduł 4), przypomnienie i oznaczanie jako przeczytane")
    void registrationReminderAndReadStatus() {
        UUID organizerId = register("organizator8");
        UUID participantId = register("uczestnik8");
        sql.update("UPDATE users SET role = 'ORGANIZER' WHERE id = ?", organizerId);
        UUID categoryId = sql.queryForObject("SELECT id FROM event_categories ORDER BY name LIMIT 1", UUID.class);

        signInAs(organizerId, "ORGANIZER");
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        EventResponse event = eventService.createEvent(new EventCreateRequest("Seminarium AI", "opis", tomorrow,
                LocalTime.of(10, 0), 60, "Aula", "prof. Kowalski", 50, categoryId, true));
        sql.update("INSERT INTO event_registrations (event_id, user_id, status) VALUES (?, ?, 'CONFIRMED')",
                event.id(), participantId);

        notificationService.notifyRegistrationConfirmed(participantId, event.id());
        assertThat(notificationService.sendEventReminders(tomorrow)).isEqualTo(1);
        assertThat(notificationService.sendEventReminders(tomorrow)).isZero();

        signInAs(participantId, "PARTICIPANT");
        assertThat(notificationService.getMyNotifications()).extracting(NotificationDto::type)
                .containsExactlyInAnyOrder(NotificationType.REGISTRATION_CONFIRMED, NotificationType.EVENT_REMINDER);
        assertThat(notificationService.countMyUnread()).isEqualTo(2);

        UUID firstId = notificationService.getMyNotifications().getFirst().id();
        assertThat(notificationService.markAsRead(firstId).read()).isTrue();
        assertThat(notificationService.countMyUnread()).isEqualTo(1);
        assertThat(notificationService.markAllAsRead()).isEqualTo(1);
        assertThat(notificationService.countMyUnread()).isZero();
    }

    private UUID register(String login) {
        return auth.register(new RegisterRequest(login, "bezpieczne haslo 123", "Imię", "Nazwisko",
                login + "@example.org")).id();
    }

    private static void signInAs(UUID userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                userId.toString(), null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
