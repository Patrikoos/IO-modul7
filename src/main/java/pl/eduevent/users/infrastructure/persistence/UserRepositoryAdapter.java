package pl.eduevent.users.infrastructure.persistence;

import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.users.api.AccountConflictException;
import pl.eduevent.users.api.AccountInUseException;
import pl.eduevent.users.domain.User;
import pl.eduevent.users.port.UserRepository;

@Repository
@Transactional(readOnly = true)
class UserRepositoryAdapter implements UserRepository {
    private static final Set<String> ACCOUNT_UNIQUE_KEYS = Set.of(
            "uq_users_login", "uq_users_email", "users_email_key", "uq_users_email_normalized");
    private final JpaUserRepository rows;
    private final EntityManager entityManager;

    UserRepositoryAdapter(JpaUserRepository rows, EntityManager entityManager) {
        this.rows = rows;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public User save(User user) {
        try {
            // Flush here so a concurrent uniqueness conflict reaches Java and HTTP callers alike.
            return snapshot(rows.saveAndFlush(PersistenceMapper.toEntity(user)));
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof PSQLException pg && "23505".equals(pg.getSQLState())) {
                ServerErrorMessage error = pg.getServerErrorMessage();
                if (error != null && error.getConstraint() != null
                        && ACCOUNT_UNIQUE_KEYS.contains(error.getConstraint())) {
                    throw new AccountConflictException();
                }
            }
            throw ex;
        }
    }

    @Override
    @Transactional
    public void deleteById(UUID id) {
        try {
            rows.deleteById(id);
            rows.flush();
        } catch (DataIntegrityViolationException ex) {
            // PostgreSQL reports RESTRICT separately from a foreign-key violation.
            if (ex.getMostSpecificCause() instanceof PSQLException pg
                    && ("23001".equals(pg.getSQLState()) || "23503".equals(pg.getSQLState()))) {
                throw new AccountInUseException();
            }
            throw ex;
        }
    }

    @Override
    public Optional<User> findById(UUID id) {
        return rows.findById(id).map(this::snapshot);
    }

    @Override
    public Optional<User> findByLogin(String login) {
        return rows.findByLogin(login).map(this::snapshot);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return rows.findByEmail(email).map(this::snapshot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<User> findByIdForUpdate(UUID id) {
        return rows.lockById(id).map(this::snapshot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<User> findByLoginForUpdate(String login) {
        return rows.lockByLogin(login).map(this::snapshot);
    }

    @Override
    public List<User> findAll() {
        return rows.findAll().stream().map(this::snapshot).toList();
    }

    @Override
    public List<User> findAllById(Collection<UUID> ids) {
        return rows.findAllById(ids).stream().map(this::snapshot).toList();
    }

    private User snapshot(UserEntity row) {
        // A subsequent read (especially after acquiring a lock) must see the latest committed role/hash.
        User user = PersistenceMapper.toDomain(row);
        entityManager.detach(row);
        return user;
    }
}
