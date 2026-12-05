package pl.eduevent.notification.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventCategoryDto;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.event.model.EventStatus;
import pl.eduevent.notification.dto.NotificationDto;
import pl.eduevent.notification.integration.EmailClient;
import pl.eduevent.notification.integration.NotificationCurrentUserProvider;
import pl.eduevent.notification.integration.NotificationRegistrationClient;
import pl.eduevent.notification.model.Notification;
import pl.eduevent.notification.model.NotificationType;
import pl.eduevent.notification.repository.NotificationRepository;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.UserContactDto;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");
    private static final UUID USER_1 = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID USER_2 = UUID.fromString("10000000-0000-0000-0000-000000000002");
    private static final UUID EVENT_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID NOTIFICATION_ID = UUID.fromString("30000000-0000-0000-0000-000000000001");

    @Mock private NotificationRepository repository;
    @Mock private NotificationRegistrationClient registrationClient;
    @Mock private EventModuleApi eventModuleApi;
    @Mock private IUserProfile userProfile;
    @Mock private EmailClient emailClient;
    @Mock private NotificationCurrentUserProvider currentUserProvider;
    @Mock private ApplicationEventPublisher eventPublisher;

    private NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(repository, registrationClient, eventModuleApi, userProfile, emailClient,
                currentUserProvider, eventPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static EventResponse event(UUID id, LocalDate date) {
        return new EventResponse(id, "Warsztaty Spring", "opis", date, LocalTime.of(14, 30), 90, "Sala 101",
                "dr Nowak", 30, 2, 28, EventStatus.PUBLISHED, UUID.randomUUID(),
                new EventCategoryDto(UUID.randomUUID(), "Warsztaty", null), NOW, NOW);
    }

    private void saveReturnsArgument() {
        when(repository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Potwierdzenie zapisu (Moduł 4) tworzy powiadomienie z danymi wydarzenia i publikuje zdarzenie e-mail")
    void notifyRegistrationConfirmed_createsNotification() {
        when(eventModuleApi.findEventById(EVENT_ID)).thenReturn(Optional.of(event(EVENT_ID, LocalDate.of(2026, 12, 10))));
        saveReturnsArgument();

        service.notifyRegistrationConfirmed(USER_1, EVENT_ID);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        Notification saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(USER_1);
        assertThat(saved.getEventId()).isEqualTo(EVENT_ID);
        assertThat(saved.getType()).isEqualTo(NotificationType.REGISTRATION_CONFIRMED);
        assertThat(saved.getTitle()).isEqualTo("Potwierdzenie zapisu: Warsztaty Spring");
        assertThat(saved.getMessage()).contains("„Warsztaty Spring”", "10.12.2026", "14:30", "Sala 101");
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        verify(eventPublisher).publishEvent(any(NotificationCreatedEvent.class));
    }

    @Test
    @DisplayName("Awans z listy rezerwowej tworzy powiadomienie WAITLIST_PROMOTED")
    void notifyWaitlistPromoted_createsNotification() {
        when(eventModuleApi.findEventById(EVENT_ID)).thenReturn(Optional.of(event(EVENT_ID, LocalDate.of(2026, 12, 10))));
        saveReturnsArgument();

        service.notifyWaitlistPromoted(USER_1, EVENT_ID);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.WAITLIST_PROMOTED);
        assertThat(captor.getValue().getMessage()).contains("listy rezerwowej");
    }

    @Test
    @DisplayName("Utworzenie powiadomienia dla nieistniejącego wydarzenia zgłasza błąd")
    void createNotification_unknownEvent_throws() {
        when(eventModuleApi.findEventById(EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createNotification(USER_1, EVENT_ID, NotificationType.REGISTRATION_CONFIRMED))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Zmiana terminu (Moduł 2) powiadamia zapisanych i osoby z listy rezerwowej")
    void notifyEventUpdated_notifiesAllActiveRegistrants() {
        when(registrationClient.findActiveRegistrantIds(EVENT_ID)).thenReturn(List.of(USER_1, USER_2));
        when(eventModuleApi.findEventById(EVENT_ID)).thenReturn(Optional.of(event(EVENT_ID, LocalDate.of(2026, 12, 12))));
        saveReturnsArgument();

        service.notifyEventUpdated(EVENT_ID, "Warsztaty Spring", LocalDate.of(2026, 12, 12), "Sala 101");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(Notification::getUserId).containsExactly(USER_1, USER_2);
        assertThat(captor.getAllValues()).allSatisfy(n -> {
            assertThat(n.getType()).isEqualTo(NotificationType.EVENT_UPDATED);
            assertThat(n.getMessage()).contains("12.12.2026", "Sala 101");
        });
    }

    @Test
    @DisplayName("Zmiana wydarzenia bez zapisanych uczestników nie tworzy powiadomień")
    void notifyEventUpdated_noRegistrants_doesNothing() {
        when(registrationClient.findActiveRegistrantIds(EVENT_ID)).thenReturn(List.of());

        service.notifyEventUpdated(EVENT_ID, "Warsztaty Spring", LocalDate.of(2026, 12, 12), "Sala 101");

        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Odwołanie wydarzenia tworzy powiadomienia bez powiązania z usuniętym wydarzeniem")
    void notifyEventCancelled_createsNotificationsWithoutEventId() {
        when(registrationClient.findActiveRegistrantIds(EVENT_ID)).thenReturn(List.of(USER_1));
        saveReturnsArgument();

        service.notifyEventCancelled(EVENT_ID, "Warsztaty Spring");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getEventId()).isNull();
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.EVENT_CANCELLED);
        assertThat(captor.getValue().getTitle()).isEqualTo("Odwołano wydarzenie: Warsztaty Spring");
        verify(eventModuleApi, never()).findEventById(any());
    }

    @Test
    @DisplayName("Przypomnienia trafiają tylko do potwierdzonych uczestników i nie są dublowane")
    void sendEventReminders_skipsAlreadyReminded() {
        LocalDate tomorrow = LocalDate.of(2026, 12, 6);
        when(eventModuleApi.findPublishedEventsBetween(tomorrow, tomorrow)).thenReturn(List.of(event(EVENT_ID, tomorrow)));
        when(registrationClient.findConfirmedUserIds(EVENT_ID)).thenReturn(List.of(USER_1, USER_2));
        when(repository.existsByUserIdAndEventIdAndType(USER_1, EVENT_ID, NotificationType.EVENT_REMINDER)).thenReturn(true);
        when(repository.existsByUserIdAndEventIdAndType(USER_2, EVENT_ID, NotificationType.EVENT_REMINDER)).thenReturn(false);
        saveReturnsArgument();

        int created = service.sendEventReminders(tomorrow);

        assertThat(created).isEqualTo(1);
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_2);
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.EVENT_REMINDER);
    }

    @Test
    @DisplayName("Oznaczenie cudzego lub nieistniejącego powiadomienia zwraca 404")
    void markAsRead_foreignNotification_returns404() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(USER_1));
        when(repository.findByIdAndUserId(NOTIFICATION_ID, USER_1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markAsRead(NOTIFICATION_ID))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("Oznaczenie własnego powiadomienia ustawia status przeczytania")
    void markAsRead_ownNotification_setsRead() {
        Notification notification = new Notification(USER_1, EVENT_ID, NotificationType.EVENT_REMINDER, "t", "m", NOW);
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(USER_1));
        when(repository.findByIdAndUserId(NOTIFICATION_ID, USER_1)).thenReturn(Optional.of(notification));

        NotificationDto result = service.markAsRead(NOTIFICATION_ID);

        assertThat(result.read()).isTrue();
        assertThat(notification.isRead()).isTrue();
    }

    @Test
    @DisplayName("Operacje własne bez zalogowania zwracają 401")
    void getMyNotifications_anonymous_returns401() {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMyNotifications())
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    @DisplayName("Wysyłka e-mail używa adresu z Modułu 1")
    void sendNotification_usesEmailFromUserModule() {
        NotificationDto dto = new NotificationDto(NOTIFICATION_ID, USER_1, EVENT_ID, NotificationType.EVENT_REMINDER,
                "Przypomnienie", "Treść", false, NOW);
        when(userProfile.findUserContact(USER_1)).thenReturn(Optional.of(new UserContactDto(USER_1, "anna@example.org")));

        service.sendNotification(dto);

        verify(emailClient).send("anna@example.org", "Przypomnienie", "Treść");
    }

    @Test
    @DisplayName("Brak adresu lub błąd kanału e-mail nie przerywa działania")
    void sendNotification_failuresAreSwallowed() {
        NotificationDto dto = new NotificationDto(NOTIFICATION_ID, USER_1, EVENT_ID, NotificationType.EVENT_REMINDER,
                "Przypomnienie", "Treść", false, NOW);
        when(userProfile.findUserContact(USER_1)).thenReturn(Optional.empty());
        service.sendNotification(dto);
        verify(emailClient, never()).send(anyString(), anyString(), anyString());

        when(userProfile.findUserContact(USER_1)).thenReturn(Optional.of(new UserContactDto(USER_1, "anna@example.org")));
        doThrow(new IllegalStateException("SMTP niedostępny")).when(emailClient).send(anyString(), anyString(), anyString());
        service.sendNotification(dto);
    }
}
