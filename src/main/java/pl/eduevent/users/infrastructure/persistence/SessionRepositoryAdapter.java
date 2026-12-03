package pl.eduevent.users.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.users.domain.Session;
import pl.eduevent.users.port.SessionRepository;

@Repository
@Transactional(readOnly = true)
class SessionRepositoryAdapter implements SessionRepository {
    private final JpaSessionRepository rows;
    private final EntityManager entityManager;

    SessionRepositoryAdapter(JpaSessionRepository rows, EntityManager entityManager) {
        this.rows = rows;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public Session save(Session session) {
        return snapshot(rows.saveAndFlush(PersistenceMapper.toEntity(session)));
    }

    @Override
    public Optional<Session> findById(UUID id) {
        return rows.findById(id).map(this::snapshot);
    }

    @Override
    @Transactional
    public void deleteById(UUID id) {
        rows.deleteById(id);
    }

    @Override
    @Transactional
    public void invalidateAllByUserId(UUID userId) {
        rows.invalidateAllByUserId(userId);
    }

    @Override
    @Transactional
    public void deleteAllByUserId(UUID userId) {
        rows.deleteAllByUserId(userId);
    }

    private Session snapshot(SessionEntity row) {
        Session session = PersistenceMapper.toDomain(row);
        entityManager.detach(row);
        return session;
    }
}
