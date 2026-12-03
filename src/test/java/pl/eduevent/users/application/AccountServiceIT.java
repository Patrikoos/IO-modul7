package pl.eduevent.users.application;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.utility.MountableFile;
import pl.eduevent.users.PostgresIntegrationTest;
import pl.eduevent.users.api.AccessDeniedException;
import pl.eduevent.users.api.AdminUserDto;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.InvalidCredentialsException;
import pl.eduevent.users.api.InvalidSessionException;
import pl.eduevent.users.api.RegisterRequest;
import pl.eduevent.users.api.Role;
import pl.eduevent.users.api.SessionDto;
import pl.eduevent.users.api.UpdateProfileRequest;
import pl.eduevent.users.api.UserContactDto;
import pl.eduevent.users.api.UserNameDto;
import pl.eduevent.users.api.UserProfileDto;

@SpringBootTest
class AccountServiceIT extends PostgresIntegrationTest {
    private static final String OLD_PASSWORD = "stare hasło testowe";
    private static final String NEW_PASSWORD = "nowe hasło testowe";

    @Autowired private IAuth auth;
    @Autowired private IUserProfile profiles;
    @Autowired private JdbcTemplate sql;
    @Autowired private TransactionTemplate transactions;

    @BeforeEach
    void clearIsolatedDatabase() {
        sql.execute("truncate table user_sessions, users cascade");
    }

    @Test
    void existingSessionGainsAndLosesAdminAccessImmediately() {
        UserProfileDto operator = register("operator");
        UserProfileDto member = register("member");
        sql.update("update users set role = 'ADMIN' where id = ?", operator.id());
        UUID operatorSession = auth.login("operator", OLD_PASSWORD).sessionId();
        UUID memberSession = auth.login("member", OLD_PASSWORD).sessionId();
        assertThatThrownBy(() -> profiles.getAllUsers(memberSession)).isInstanceOf(AccessDeniedException.class);

        profiles.changeUserRole(operatorSession, member.id(), Role.ADMIN);
        assertThat(auth.validateSession(memberSession).role()).isEqualTo(Role.ADMIN);
        assertThat(profiles.getAllUsers(memberSession)).extracting(AdminUserDto::id)
                .containsExactlyInAnyOrder(member.id(), operator.id());
        profiles.changeUserRole(operatorSession, member.id(), Role.ORGANIZER);
        assertThat(auth.validateSession(memberSession).role()).isEqualTo(Role.ORGANIZER);
        assertThatThrownBy(() -> profiles.getAllUsers(memberSession)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> profiles.changeUserRole(memberSession, UUID.randomUUID(), Role.ADMIN))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void operatorScriptRequiresMatchingAccountAndCanOnlyGrantTheFirstAdmin() throws Exception {
        UserProfileDto operator = register("operator");
        UserProfileDto member = register("member");
        UUID operatorSession = auth.login(operator.login(), OLD_PASSWORD).sessionId();
        UUID memberSession = auth.login(member.login(), OLD_PASSWORD).sessionId();
        String script = "/tmp/grant-first-admin.sql";
        Path source = Path.of("scripts", "grant-first-admin.sql").toAbsolutePath();
        DATABASE.copyFileToContainer(MountableFile.forHostPath(source.toString()), script);

        assertThat(grantFirstAdmin(script, operator, member.email())).isNotZero();
        assertThat(auth.validateSession(operatorSession).role()).isEqualTo(Role.PARTICIPANT);
        assertThat(grantFirstAdmin(script, operator, operator.email().toUpperCase(Locale.ROOT))).isZero();
        assertThat(auth.validateSession(operatorSession).role()).isEqualTo(Role.ADMIN);
        assertThat(grantFirstAdmin(script, operator, operator.email())).isNotZero();
        assertThat(grantFirstAdmin(script, member, member.email())).isNotZero();
        assertThat(auth.validateSession(memberSession).role()).isEqualTo(Role.PARTICIPANT);
        assertThat(sql.queryForObject("select count(*) from users where role = 'ADMIN'", Integer.class)).isOne();
    }

    private int grantFirstAdmin(String script, UserProfileDto account, String confirmedEmail) throws Exception {
        return DATABASE.execInContainer("psql", "-X", "--no-password", "--username", DATABASE.getUsername(),
                "--dbname", DATABASE.getDatabaseName(), "-v", "account_id=" + account.id(),
                "-v", "account_login=" + account.login(), "-v", "account_email=" + confirmedEmail,
                "-f", script).getExitCode();
    }

    @Test
    void disablingAccountRevokesSessionsAndReactivationRequiresFreshLogin() {
        UserProfileDto account = register("alice");
        UUID first = auth.login(account.login(), OLD_PASSWORD).sessionId();
        UUID second = auth.login(account.login(), OLD_PASSWORD).sessionId();
        sql.update("update users set is_active = false where id = ?", account.id());
        assertThatThrownBy(() -> auth.login(account.login(), OLD_PASSWORD))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> auth.validateSession(first)).isInstanceOf(InvalidSessionException.class);
        assertThatThrownBy(() -> profiles.changeLogin(second, "newalice")).isInstanceOf(InvalidSessionException.class);
        assertThat(sql.queryForObject("select count(*) from user_sessions where user_id = ? and is_active",
                Long.class, account.id())).isZero();

        sql.update("update users set is_active = true where id = ?", account.id());
        for (UUID old : List.of(first, second)) {
            assertThatThrownBy(() -> auth.validateSession(old)).isInstanceOf(InvalidSessionException.class);
        }
        UUID fresh = auth.login(account.login(), OLD_PASSWORD).sessionId();
        assertThat(auth.validateSession(fresh).id()).isEqualTo(account.id());
    }

    @Test
    void directoryViewsReturnCurrentNamesAndContactsForRequestedIds() {
        UserProfileDto anna = register("anna");
        UserProfileDto olga = register("olga");
        register("adam");
        UUID session = auth.login("anna", OLD_PASSWORD).sessionId();
        profiles.updateProfile(session, new UpdateProfileRequest("Maria", "Górska", "Maria@example.pl"));
        UUID absent = UUID.randomUUID();
        UserNameDto maria = new UserNameDto(anna.id(), "Maria", "Górska");
        assertThat(profiles.findUserName(anna.id())).contains(maria);
        assertThat(profiles.findUserNames(List.of(olga.id(), anna.id(), absent)))
                .containsExactlyInAnyOrder(maria, new UserNameDto(olga.id(), olga.firstName(), olga.lastName()));
        assertThat(profiles.findUserContact(anna.id())).contains(new UserContactDto(anna.id(), "maria@example.pl"));
        assertThat(profiles.findUserName(absent)).isEmpty();
        assertThat(profiles.findUserContact(absent)).isEmpty();
    }

    @Test
    void sessionWriteFailureRollsBackPasswordChange() {
        register("anna");
        UUID session = auth.login("anna", OLD_PASSWORD).sessionId();
        // Force the PostgreSQL write that revokes sessions to fail after the hash change.
        sql.execute("alter table user_sessions add constraint test_keep_sessions_active check (is_active)");
        try {
            assertThatThrownBy(() -> profiles.changePassword(session, OLD_PASSWORD, NEW_PASSWORD))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            sql.execute("alter table user_sessions drop constraint test_keep_sessions_active");
        }
        assertThat(auth.validateSession(session).role()).isEqualTo(Role.PARTICIPANT);
        assertThat(auth.login("anna", OLD_PASSWORD)).isNotNull();
        assertThatThrownBy(() -> auth.login("anna", NEW_PASSWORD)).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginWaitingForPasswordRotationRechecksTheUpdatedHash() throws Exception {
        UserProfileDto user = register("anna");
        UUID firstSession = auth.login("anna", OLD_PASSWORD).sessionId();
        UUID secondSession = auth.login("anna", OLD_PASSWORD).sessionId();
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<SessionDto> oldLogin = transactions.execute(status -> {
                int changingPassword = sql.queryForObject("select pg_backend_pid()", Integer.class);
                sql.queryForObject("select id from users where id = ? for update", UUID.class, user.id());
                CompletableFuture<Integer> loginProcess = new CompletableFuture<>();
                Future<SessionDto> login = pool.submit(() -> transactions.execute(loginStatus -> {
                    loginProcess.complete(sql.queryForObject("select pg_backend_pid()", Integer.class));
                    return auth.login("anna", OLD_PASSWORD);
                }));
                int checkingPassword = loginProcess.orTimeout(10, SECONDS).join();
                // Observe a real database lock wait, so the two operations cannot simply run in sequence.
                await().pollInSameThread().atMost(Duration.ofSeconds(10)).until(() ->
                        sql.queryForObject("select ? = any(pg_blocking_pids(?))", Boolean.class,
                                changingPassword, checkingPassword));
                profiles.changePassword(firstSession, OLD_PASSWORD, NEW_PASSWORD);
                return login;
            });
            assertThatThrownBy(() -> oldLogin.get(15, SECONDS))
                    .isInstanceOf(ExecutionException.class).hasCauseInstanceOf(InvalidCredentialsException.class);
        }
        assertThatThrownBy(() -> auth.validateSession(firstSession)).isInstanceOf(InvalidSessionException.class);
        assertThatThrownBy(() -> auth.validateSession(secondSession)).isInstanceOf(InvalidSessionException.class);
        assertThat(sql.queryForObject("select count(*) from user_sessions where is_active", Integer.class)).isZero();
        UUID newSession = auth.login("anna", NEW_PASSWORD).sessionId();
        assertThat(auth.validateSession(newSession).id()).isEqualTo(user.id());
    }

    private UserProfileDto register(String login) {
        return auth.register(new RegisterRequest(login, OLD_PASSWORD, "Anna", "Żak", login + "@example.pl"));
    }
}
