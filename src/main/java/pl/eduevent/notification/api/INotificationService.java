package pl.eduevent.notification.api;

import pl.eduevent.notification.dto.NotificationDto;
import pl.eduevent.notification.model.NotificationType;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Publiczny interfejs Modułu 7 (Powiadomienia i komunikacja z uczestnikami).
 * <p>
 * Moduł 4 (Zapisy i lista rezerwowa) woła {@link #notifyRegistrationConfirmed} oraz {@link #notifyWaitlistPromoted}.
 * Moduł 2 (Wydarzenia) jest podłączony przez adapter swojego kontraktu {@code NotificationClient}.
 */
public interface INotificationService {

    /** Tworzy powiadomienie in-app dla użytkownika na podstawie danych wydarzenia z Modułu 2. */
    NotificationDto createNotification(UUID userId, UUID eventId, NotificationType type);

    /** Wysyła powiadomienie kanałem e-mail na adres pobrany z Modułu 1. */
    void sendNotification(NotificationDto notification);

    /** Historia powiadomień wskazanego użytkownika, od najnowszych. */
    List<NotificationDto> getHistory(UUID userId);

    // ---- Operacje zalogowanego użytkownika (REST) ----

    List<NotificationDto> getMyNotifications();

    long countMyUnread();

    NotificationDto markAsRead(UUID notificationId);

    int markAllAsRead();

    // ---- Kontrakt dla Modułu 4 (Zapisy i lista rezerwowa) ----

    /** Potwierdzenie zapisu na wydarzenie (zapis na listę główną). */
    void notifyRegistrationConfirmed(UUID userId, UUID eventId);

    /** Przeniesienie uczestnika z listy rezerwowej na listę główną. */
    void notifyWaitlistPromoted(UUID userId, UUID eventId);

    // ---- Zdarzenia Modułu 2 (Wydarzenia) ----

    void notifyEventPublished(UUID eventId, String title, LocalDate date);

    void notifyEventUpdated(UUID eventId, String title, LocalDate date, String location);

    void notifyEventCancelled(UUID eventId, String title);

    /** Przypomnienia o opublikowanych wydarzeniach odbywających się w podanym dniu. Zwraca liczbę nowych powiadomień. */
    int sendEventReminders(LocalDate eventDate);
}
