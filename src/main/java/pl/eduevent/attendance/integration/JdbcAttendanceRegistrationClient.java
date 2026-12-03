package pl.eduevent.attendance.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Fallback;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Component
@Fallback
@RequiredArgsConstructor
class JdbcAttendanceRegistrationClient implements AttendanceRegistrationClient {
    private final JdbcClient jdbcClient;

    @Override
    public List<UUID> findConfirmedParticipantIds(UUID eventId) {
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
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean lockConfirmedRegistration(UUID eventId, UUID participantId) {
        return jdbcClient.sql("""
                SELECT user_id
                FROM event_registrations
                WHERE event_id = :eventId AND user_id = :participantId AND status = 'CONFIRMED'
                FOR UPDATE
                """)
                .param("eventId", eventId)
                .param("participantId", participantId)
                .query(UUID.class)
                .optional()
                .isPresent();
    }
}
