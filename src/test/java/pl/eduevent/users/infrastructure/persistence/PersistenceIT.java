package pl.eduevent.users.infrastructure.persistence;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import pl.eduevent.users.PostgresIntegrationTest;
import pl.eduevent.users.api.AccountConflictException;
import pl.eduevent.users.api.Role;
import pl.eduevent.users.domain.Session;
import pl.eduevent.users.domain.User;
import pl.eduevent.users.port.SessionRepository;
import pl.eduevent.users.port.UserRepository;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({UserRepositoryAdapter.class, SessionRepositoryAdapter.class})
@TestPropertySource(properties = "spring.flyway.locations=classpath:db/io-baseline,classpath:db/io-integration,classpath:db/account-lifecycle")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PersistenceIT extends PostgresIntegrationTest {
    private static final Instant START = Instant.parse("2026-01-01T10:00:00.123456Z");

    @Autowired private UserRepository users;
    @Autowired private SessionRepository sessions;
    @Autowired private JdbcTemplate sql;
    @Autowired private TransactionTemplate transactions;

    @BeforeEach
    void clearIsolatedDatabase() {
        sql.execute("truncate table user_sessions, users cascade");
    }

    @Test
    void flywaySchemaPersistsBothEntitiesAcrossTransactions() {
        User anna = users.save(account(" Anna ", " ANNA@example.pl "));
        assertThat(users.findByLogin("anna").orElseThrow().getId()).isEqualTo(anna.getId());
        assertThat(users.findByEmail("anna@example.pl").orElseThrow().getPasswordHash()).isEqualTo("test-hash");
        transactions.executeWithoutResult(status -> {
            User target = users.findByIdForUpdate(anna.getId()).orElseThrow();
            target.changeRole(Role.ORGANIZER);
            users.save(target);
        });
        assertThat(users.findById(anna.getId()).orElseThrow().getRole()).isEqualTo(Role.ORGANIZER);
        assertThat(users.findAllById(List.of(anna.getId(), UUID.randomUUID()))).hasSize(1);

        Session session = sessions.save(sessionFor(anna.getId()));
        Session restored = sessions.findById(session.getId()).orElseThrow();
        assertThat(restored).usingRecursiveComparison().isEqualTo(session);
        restored.invalidate();
        sessions.save(restored);
        assertThat(sessions.findById(session.getId()).orElseThrow().isActive()).isFalse();
        sessions.deleteById(session.getId());
        assertThat(sessions.findById(session.getId())).isEmpty();
    }

    @Test
    void invalidatesOnlyTheOwnersSessionsIncludingPreviouslyReadSessions() {
        User owner = users.save(account("anna", "anna@example.pl"));
        User other = users.save(account("adam", "adam@example.pl"));
        Session one = sessions.save(sessionFor(owner.getId()));
        Session two = sessions.save(sessionFor(owner.getId()));
        Session unrelated = sessions.save(sessionFor(other.getId()));
        transactions.executeWithoutResult(status -> {
            assertThat(sessions.findById(one.getId()).orElseThrow().isActive()).isTrue();
            sessions.invalidateAllByUserId(owner.getId());
            assertThat(sessions.findById(one.getId()).orElseThrow().isActive()).isFalse();
        });
        assertThat(sessions.findById(two.getId()).orElseThrow().isActive()).isFalse();
        assertThat(sessions.findById(unrelated.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void foreignKeyRequiresAnExistingOwner() {
        assertThatThrownBy(() -> sessions.save(sessionFor(UUID.randomUUID())))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(sql.queryForObject("select count(*) from user_sessions", Integer.class)).isZero();
    }

    @Test
    void databaseRejectsUnknownRolesAndNoncanonicalLogins() {
        UUID id = users.save(account("anna", "anna@example.pl")).getId();
        assertThatThrownBy(() -> sql.update("update users set role = 'GUEST' where id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> sql.update("update users set login = 'Anna' where id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void legacyWriterGetsALoginAndEmailConflictsUseCanonicalIdentity() {
        UUID id = sql.queryForObject("""
                insert into users (email, password_hash, first_name, last_name, role)
                values ('Anna@Example.pl', 'test-hash', 'Anna', 'Żak', 'ORGANIZER')
                returning id
                """, UUID.class);
        User user = users.findByEmail("anna@example.pl").orElseThrow();
        assertThat(user.getId()).isEqualTo(id);
        assertThat(user.getLogin()).matches("user-[0-9a-f-]{36}");
        assertThatThrownBy(() -> users.save(account("someone", "anna@example.pl")))
                .isInstanceOf(AccountConflictException.class);
        assertThat(sql.queryForObject("select email from users where id = ?", String.class, id))
                .isEqualTo("Anna@Example.pl");
    }

    @Test
    void upgradesIoV2WithoutChangingAccountIdsOrEventReferences() {
        String schema = "io_upgrade";
        schemaMigrations(schema).target("2").load().migrate();
        UUID userId = sql.queryForObject("""
                insert into io_upgrade.users (email, password_hash, first_name, last_name, role)
                values ('Organizer@Example.pl', 'test-hash', 'Jan', 'Żak', 'ORGANIZER')
                returning id
                """, UUID.class);
        sql.update("""
                insert into io_upgrade.events (title, event_date, event_time, location, capacity, organizer_id, category_id)
                values ('Seminar', current_date, '10:00', 'Room A', 30, ?,
                        (select id from io_upgrade.event_categories limit 1))
                """, userId);

        assertThat(schemaMigrations(schema).load().migrate().migrationsExecuted).isEqualTo(2);
        assertThat(sql.queryForObject("select login from io_upgrade.users where id = ?", String.class, userId))
                .isEqualTo("user-" + userId);
        assertThat(sql.queryForObject("select organizer_id from io_upgrade.events", UUID.class)).isEqualTo(userId);
        assertThat(sql.queryForObject("select count(*) from io_upgrade.user_sessions", Long.class)).isZero();
    }

    @Test
    void conflictingLegacyEmailsLeaveTheIoSchemaAtV2() {
        String schema = "io_email_collision";
        schemaMigrations(schema).target("2").load().migrate();
        sql.update("""
                insert into io_email_collision.users (email, password_hash, first_name, last_name, role)
                values ('Anna@Example.pl', 'test-hash', 'Anna', 'Żak', 'PARTICIPANT'),
                       ('anna@example.pl', 'test-hash', 'Anna', 'Kowalska', 'PARTICIPANT')
                """);

        assertThatThrownBy(() -> schemaMigrations(schema).load().migrate()).isInstanceOf(FlywayException.class);
        assertThat(sql.queryForObject("select count(*) from io_email_collision.users", Long.class)).isEqualTo(2);
        assertThat(sql.queryForObject("""
                select count(*) from information_schema.columns
                where table_schema = 'io_email_collision' and table_name = 'users' and column_name = 'login'
                """, Long.class)).isZero();
    }

    private FluentConfiguration schemaMigrations(String schema) {
        return Flyway.configure().dataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword())
                .schemas(schema).locations("classpath:db/io-baseline", "classpath:db/io-integration",
                        "classpath:db/account-lifecycle");
    }

    @Test
    void conflictingAccountUpdatesRollBack() {
        User first = users.save(account("anna", "anna@example.pl"));
        User other = users.save(account("adam", "adam@example.pl"));
        other.changeLogin(first.getLogin());
        assertThatThrownBy(() -> users.save(other)).isInstanceOf(AccountConflictException.class);
        User original = users.findById(other.getId()).orElseThrow();
        assertThat(original.getLogin()).isEqualTo("adam");
        original.updateProfile("Adam", "Kowal", first.getEmail());
        assertThatThrownBy(() -> users.save(original)).isInstanceOf(AccountConflictException.class);
        assertThat(users.findById(other.getId()).orElseThrow().getEmail()).isEqualTo("adam@example.pl");
    }

    @Test
    void concurrentInsertsProduceOneAccountAndOneTypedConflict() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> register = () -> {
            User user = account("anna", UUID.randomUUID() + "@example.pl");
            assertThat(users.findByLogin(user.getLogin())).isEmpty();
            ready.countDown();
            assertThat(start.await(10, SECONDS)).isTrue();
            try {
                users.save(user);
                return true;
            } catch (AccountConflictException ex) {
                return false;
            }
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(register);
            var second = pool.submit(register);
            try {
                assertThat(ready.await(10, SECONDS)).isTrue();
            } finally {
                start.countDown();
            }
            assertThat(List.of(first.get(15, SECONDS), second.get(15, SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(users.findAll()).hasSize(1);
    }

    @Test
    void authenticationAndPasswordChangesContendForTheSameRowLock() throws Exception {
        User user = users.save(account("anna", "anna@example.pl"));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (var pool = Executors.newSingleThreadExecutor()) {
            var login = pool.submit(() -> transactions.executeWithoutResult(status -> {
                users.findByLoginForUpdate("anna").orElseThrow();
                locked.countDown();
                try {
                    if (!release.await(10, SECONDS)) {
                        throw new AssertionError("Timed out waiting for password change");
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(ex);
                }
            }));
            try {
                assertThat(locked.await(10, SECONDS)).isTrue();
                assertThatThrownBy(() -> transactions.executeWithoutResult(status -> {
                    sql.execute("set local lock_timeout = '250ms'");
                    users.findByIdForUpdate(user.getId());
                })).hasRootCauseInstanceOf(org.postgresql.util.PSQLException.class)
                        .rootCause().extracting("SQLState").isEqualTo("55P03");
            } finally {
                release.countDown();
            }
            login.get(15, SECONDS);
        }
    }

    private static User account(String login, String email) {
        return new User(UUID.randomUUID(), login, "test-hash", "Anna", "Żak", email, Role.PARTICIPANT);
    }

    private static Session sessionFor(UUID owner) {
        return new Session(UUID.randomUUID(), owner, START, START.plusSeconds(3600), true);
    }
}
