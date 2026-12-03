package pl.eduevent.users.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionTest {
    private final Instant start = Instant.parse("2026-01-01T00:00:00Z");
    private final Instant end = start.plusSeconds(60);
    private final Session session = new Session(UUID.randomUUID(), UUID.randomUUID(), start, end, true);

    @Test
    void validFromCreationUntilExclusiveExpiry() {
        assertFalse(session.isValid(start.minusNanos(1)));
        assertTrue(session.isValid(start));
        assertTrue(session.isValid(end.minusNanos(1)));
        assertFalse(session.isValid(end));
        assertFalse(session.isValid(end.plusSeconds(1)));
    }

    @Test
    void invalidationSurvivesExpiryExtension() {
        session.invalidate();
        session.invalidate();
        session.changeExpires(end.plusSeconds(60));
        assertFalse(session.isActive());
        assertFalse(session.isValid(end));
        assertFalse(session.toString().contains(session.getId().toString()));
    }

    @Test
    void requiresPositiveLifetime() {
        assertThrows(IllegalArgumentException.class, () -> session.changeExpires(start));
        assertEquals(end, session.getExpiresAt());
        assertThrows(IllegalArgumentException.class,
                () -> new Session(UUID.randomUUID(), UUID.randomUUID(), end, start, true));
    }
}
