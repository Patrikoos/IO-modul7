package pl.eduevent.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.notification.api.INotificationService;
import pl.eduevent.notification.dto.NotificationDto;
import pl.eduevent.notification.integration.EmailClient;
import pl.eduevent.notification.integration.NotificationCurrentUserProvider;
import pl.eduevent.notification.integration.NotificationRegistrationClient;
import pl.eduevent.notification.model.Notification;
import pl.eduevent.notification.model.NotificationType;
import pl.eduevent.notification.repository.NotificationRepository;
import pl.eduevent.notification.service.NotificationMessages.EventInfo;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.UserContactDto;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService implements INotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationRegistrationClient registrationClient;
    private final EventModuleApi eventModuleApi;
    private final IUserProfile userProfile;
    private final EmailClient emailClient;
    private final NotificationCurrentUserProvider currentUserProvider;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Override
    @Transactional
    public NotificationDto createNotification(UUID userId, UUID eventId, NotificationType type) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(type, "type");
        EventResponse event = eventModuleApi.findEventById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono wydarzenia o id " + eventId));
        return save(userId, eventId, type, EventInfo.from(event));
    }

    @Override
    public void sendNotification(NotificationDto notification) {
        try {
            String email = userProfile.findUserContact(notification.userId())
                    .map(UserContactDto::email)
                    .filter(address -> !address.isBlank())
                    .orElse(null);
            if (email == null) {
                log.warn("Moduł 7: brak adresu e-mail użytkownika {}, pominięto wysyłkę powiadomienia {}",
                        notification.userId(), notification.id());
                return;
            }
            emailClient.send(email, notification.title(), notification.message());
        } catch (RuntimeException ex) {
            // Błąd kanału e-mail nie może cofnąć powiadomienia in-app ani operacji innego modułu.
            log.error("Moduł 7: nie udało się wysłać e-maila dla powiadomienia {}", notification.id(), ex);
        }
    }

    @Override
    public List<NotificationDto> getHistory(UUID userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(NotificationDto::from)
                .toList();
    }

    @Override
    public List<NotificationDto> getMyNotifications() {
        return getHistory(requireCurrentUserId());
    }

    @Override
    public long countMyUnread() {
        return notificationRepository.countByUserIdAndReadFalse(requireCurrentUserId());
    }

    @Override
    @Transactional
    public NotificationDto markAsRead(UUID notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, requireCurrentUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono powiadomienia."));
        notification.markAsRead();
        return NotificationDto.from(notification);
    }

    @Override
    @Transactional
    public int markAllAsRead() {
        return notificationRepository.markAllAsRead(requireCurrentUserId());
    }

    // ---- Moduł 4 ----

    @Override
    @Transactional
    public void notifyRegistrationConfirmed(UUID userId, UUID eventId) {
        createNotification(userId, eventId, NotificationType.REGISTRATION_CONFIRMED);
    }

    @Override
    @Transactional
    public void notifyWaitlistPromoted(UUID userId, UUID eventId) {
        createNotification(userId, eventId, NotificationType.WAITLIST_PROMOTED);
    }

    // ---- Moduł 2 ----

    @Override
    @Transactional
    public void notifyEventPublished(UUID eventId, String title, LocalDate date) {
        List<UUID> recipients = registrationClient.findActiveRegistrantIds(eventId);
        if (recipients.isEmpty()) {
            return;
        }
        EventInfo info = currentEventInfo(eventId, new EventInfo(title, date, null, null));
        recipients.forEach(userId -> save(userId, eventId, NotificationType.EVENT_PUBLISHED, info));
    }

    @Override
    @Transactional
    public void notifyEventUpdated(UUID eventId, String title, LocalDate date, String location) {
        List<UUID> recipients = registrationClient.findActiveRegistrantIds(eventId);
        if (recipients.isEmpty()) {
            return;
        }
        EventInfo info = currentEventInfo(eventId, new EventInfo(title, date, null, location));
        recipients.forEach(userId -> save(userId, eventId, NotificationType.EVENT_UPDATED, info));
    }

    @Override
    @Transactional
    public void notifyEventCancelled(UUID eventId, String title) {
        // Moduł 2 woła tę metodę po usunięciu wydarzenia w tej samej transakcji; zapisy znikną kaskadowo
        // dopiero przy zatwierdzeniu, więc odbiorców odczytujemy przed zapisem powiadomień.
        List<UUID> recipients = registrationClient.findActiveRegistrantIds(eventId);
        EventInfo info = new EventInfo(title, null, null, null);
        // event_id = NULL: wydarzenie przestaje istnieć, a powiadomienie ma zostać w historii.
        recipients.forEach(userId -> save(userId, null, NotificationType.EVENT_CANCELLED, info));
    }

    @Override
    @Transactional
    public int sendEventReminders(LocalDate eventDate) {
        int created = 0;
        for (EventResponse event : eventModuleApi.findPublishedEventsBetween(eventDate, eventDate)) {
            EventInfo info = EventInfo.from(event);
            for (UUID userId : registrationClient.findConfirmedUserIds(event.id())) {
                if (!notificationRepository.existsByUserIdAndEventIdAndType(userId, event.id(), NotificationType.EVENT_REMINDER)) {
                    save(userId, event.id(), NotificationType.EVENT_REMINDER, info);
                    created++;
                }
            }
        }
        return created;
    }

    private EventInfo currentEventInfo(UUID eventId, EventInfo fallback) {
        return eventModuleApi.findEventById(eventId).map(EventInfo::from).orElse(fallback);
    }

    private NotificationDto save(UUID userId, UUID eventId, NotificationType type, EventInfo event) {
        NotificationMessages.Content content = NotificationMessages.of(type, event);
        Notification saved = notificationRepository.save(
                new Notification(userId, eventId, type, content.title(), content.message(), clock.instant()));
        NotificationDto dto = NotificationDto.from(saved);
        eventPublisher.publishEvent(new NotificationCreatedEvent(dto));
        return dto;
    }

    private UUID requireCurrentUserId() {
        return currentUserProvider.getCurrentUserId()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wymagane jest zalogowanie."));
    }
}
