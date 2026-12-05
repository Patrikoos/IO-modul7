package pl.eduevent.event.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JdbcRegistrationQueryClient implements RegistrationQueryClient {

    private final JdbcClient jdbcClient;

    @Override
    public int countConfirmedRegistrations(UUID eventId) {
        return jdbcClient.sql("""
                SELECT COUNT(*)
                FROM event_registrations
                WHERE event_id = :eventId AND status = 'CONFIRMED'
                """)
                .param("eventId", eventId)
                .query(Long.class)
                .single()
                .intValue();
    }

    @Override
    public List<UUID> findRegisteredUserIds(UUID eventId) {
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