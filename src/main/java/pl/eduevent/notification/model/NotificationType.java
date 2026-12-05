package pl.eduevent.notification.model;

/**
 * Typy powiadomień Modułu 7. Wartości odpowiadają ograniczeniu CHECK kolumny {@code notifications.type}.
 */
public enum NotificationType {
    REGISTRATION_CONFIRMED,
    WAITLIST_PROMOTED,
    EVENT_PUBLISHED,
    EVENT_UPDATED,
    EVENT_CANCELLED,
    EVENT_REMINDER
}
