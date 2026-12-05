package pl.eduevent.notification.integration;

import java.util.List;
import java.util.UUID;

/**
 * Odczyt odbiorców powiadomień z Modułu 4 (Zapisy uczestników i lista rezerwowa).
 */
public interface NotificationRegistrationClient {

    /** Uczestnicy z potwierdzonym zapisem (lista główna). */
    List<UUID> findConfirmedUserIds(UUID eventId);

    /** Uczestnicy z potwierdzonym zapisem oraz z listy rezerwowej. */
    List<UUID> findActiveRegistrantIds(UUID eventId);
}
