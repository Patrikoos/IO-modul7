package pl.eduevent.users.port;

import java.util.Optional;
import java.util.UUID;
import pl.eduevent.users.domain.Session;

public interface SessionRepository {
    Session save(Session session);

    Optional<Session> findById(UUID id);

    void deleteById(UUID id);

    void deleteAllByUserId(UUID userId);

    void invalidateAllByUserId(UUID userId);
}
