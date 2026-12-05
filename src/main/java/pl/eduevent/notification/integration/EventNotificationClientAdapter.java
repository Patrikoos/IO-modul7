package pl.eduevent.notification.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import pl.eduevent.event.integration.NotificationClient;
import pl.eduevent.notification.api.INotificationService;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Implementacja kontraktu Modułu 2 ({@link NotificationClient}). Zastępuje stub
 * {@code LoggingNotificationClient} oznaczony jako {@code @Fallback}, bez zmian w kodzie Modułu 2.
 * <p>
 * Serwis powiadomień jest pobierany leniwie ({@link ObjectProvider}), bo sam korzysta z {@code EventModuleApi}
 * (implementowanego przez {@code EventService}), a {@code EventService} wymaga tego adaptera — bez tego
 * powstałaby cykliczna zależność beanów.
 */
@Component
@RequiredArgsConstructor
public class EventNotificationClientAdapter implements NotificationClient {

    private final ObjectProvider<INotificationService> notificationService;

    @Override
    public void notifyEventPublished(UUID eventId, String title, LocalDate date) {
        notificationService.getObject().notifyEventPublished(eventId, title, date);
    }

    @Override
    public void notifyEventUpdated(UUID eventId, String title, LocalDate date, String location) {
        notificationService.getObject().notifyEventUpdated(eventId, title, date, location);
    }

    @Override
    public void notifyEventCancelled(UUID eventId, String title) {
        notificationService.getObject().notifyEventCancelled(eventId, title);
    }
}
