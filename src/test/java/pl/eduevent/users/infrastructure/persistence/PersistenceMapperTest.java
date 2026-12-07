package pl.eduevent.users.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import pl.eduevent.users.api.Role;
import pl.eduevent.users.domain.Session;
import pl.eduevent.users.domain.User;

class PersistenceMapperTest {
    @Test
    void loadsAccountsWithNamesOutsideTheCurrentLimits() {
        User user = new User(UUID.randomUUID(), "anna", "test-hash", "Anna", "Żak", "anna@test.pl", Role.ORGANIZER);
        UserEntity row = PersistenceMapper.toEntity(user);
        row.firstName = "Li";
        row.lastName = "a".repeat(51);

        User restored = PersistenceMapper.toDomain(row);

        assertThat(restored.getFirstName()).isEqualTo(row.firstName);
        assertThat(restored.getLastName()).isEqualTo(row.lastName);
    }

    @Test
    void mapsEveryAccountFieldInBothDirections() {
        User user = new User(UUID.randomUUID(), "anna", "test-hash", "Anna", "Żak", "anna@test.pl", Role.ORGANIZER);
        User result = PersistenceMapper.toDomain(PersistenceMapper.toEntity(user));
        assertThat(result).usingRecursiveComparison().isEqualTo(user);
    }

    @Test
    void mapsInvalidatedSessionWithoutChangingItsOwnerOrDates() {
        Instant start = Instant.parse("2026-01-01T10:00:00Z");
        Session session = new Session(UUID.randomUUID(), UUID.randomUUID(), start, start.plusSeconds(5), false);
        Session result = PersistenceMapper.toDomain(PersistenceMapper.toEntity(session));
        assertThat(result).usingRecursiveComparison().isEqualTo(session);
    }
}
