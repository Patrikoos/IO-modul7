package pl.eduevent.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import pl.eduevent.notification.api.INotificationService;

/**
 * Wysyła e-mail dopiero po zatwierdzeniu transakcji, aby wycofana operacja (np. nieudana edycja wydarzenia)
 * nie wygenerowała wiadomości. Wysyłka działa w osobnym wątku, więc żądanie nie czeka na serwer SMTP.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "eduevent.notifications.email.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationEmailDispatcher {

    private final INotificationService notificationService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        notificationService.sendNotification(event.notification());
    }
}
