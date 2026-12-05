package pl.eduevent.notification.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Fallback;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Odczyt zapisów bezpośrednio ze wspólnej tabeli {@code event_registrations}, do czasu udostępnienia
 * kontraktu Javy przez Moduł 4. Implementacja Modułu 4 oznaczona jako zwykły bean zastąpi ten fallback.
 */
@Component
@Fallback
@RequiredArgsConstructor
class JdbcNotificationRegistrationClient implements NotificationRegistrationClient {

    private final JdbcClient jdbcClient;

    @Override
    public List<UUID> findConfirmedUserIds(UUID eventId) {
        return jdbcClient.sql("""
                SELECT user_id
                FROM event_registrations
                WHERE event_id = :eventId AND status = 'CONFIRMED'
                ORDER BY registered_at, user_id
                """)
                .param("eventId", eventId)
                .query(UUID.class)
                .list();
    }

    @Override
    public List<UUID> findActiveRegistrantIds(UUID eventId) {
        return jdbcClient.sql("""
                SELECT user_id
                FROM event_registrations
                WHERE event_id = :eventId AND status IN ('CONFIRMED', 'WAITLIST')
                ORDER BY registered_at, user_id
                """)
                .param("eventId", eventId)
                .query(UUID.class)
                .list();
    }
}
