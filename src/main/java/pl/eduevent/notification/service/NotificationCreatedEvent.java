package pl.eduevent.notification.service;

import pl.eduevent.notification.dto.NotificationDto;

/**
 * Zdarzenie aplikacyjne publikowane po zapisaniu powiadomienia; wyzwala wysyłkę e-mail po commicie.
 */
public record NotificationCreatedEvent(NotificationDto notification) {
}
