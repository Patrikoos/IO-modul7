package pl.eduevent.users.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pl.eduevent.users.api.Role;
import pl.eduevent.users.domain.PasswordHasher;
import pl.eduevent.users.domain.Session;
import pl.eduevent.users.domain.User;
import pl.eduevent.users.port.SessionRepository;
import pl.eduevent.users.port.UserRepository;

/** Detached copies ensure tests observe only changes that the services actually persist. */
final class ServiceFixture {
    static final Instant NOW = Instant.parse("2026-01-03T12:15:00Z");
    static final Duration LIFETIME = Duration.ofMinutes(90);
    static final String PASSWORD = "Próbne hasło użytkownika";

    final UserRepository users = mock(UserRepository.class);
    final SessionRepository sessions = mock(SessionRepository.class);
    final PasswordHasher hasher = new PasswordHasher(new BCryptPasswordEncoder(4));
    final Map<UUID, User> accounts = new LinkedHashMap<>();
    final Map<UUID, Session> tokens = new LinkedHashMap<>();
    final AuthService auth;
    final UserService profiles;

    ServiceFixture() {
        when(users.save(any())).thenAnswer(call -> {
            User user = call.getArgument(0);
            accounts.put(user.getId(), copyUser(user));
            return user;
        });
        when(users.findById(any())).thenAnswer(call -> byId(call.getArgument(0)));
        when(users.findByIdForUpdate(any())).thenAnswer(call -> byId(call.getArgument(0)));
        when(users.findByLogin(any())).thenAnswer(call -> byLogin(call.getArgument(0)));
        when(users.findByLoginForUpdate(any())).thenAnswer(call -> byLogin(call.getArgument(0)));
        when(users.findByEmail(any())).thenAnswer(call -> accounts.values().stream()
                .filter(user -> user.getEmail().equals(call.getArgument(0))).findFirst().map(ServiceFixture::copyUser));
        when(users.findAll()).thenAnswer(call -> accounts.values().stream().map(ServiceFixture::copyUser).toList());
        when(users.findAllById(anyCollection())).thenAnswer(call -> {
            Collection<UUID> requested = call.getArgument(0);
            return requested.stream().distinct().flatMap(id -> byId(id).stream()).toList();
        });
        when(sessions.save(any())).thenAnswer(call -> {
            Session session = call.getArgument(0);
            tokens.put(session.getId(), copySession(session));
            return session;
        });
        when(sessions.findById(any())).thenAnswer(call -> Optional.ofNullable(tokens.get(call.getArgument(0)))
                .map(ServiceFixture::copySession));
        doAnswer(call -> {
            UUID userId = call.getArgument(0);
            tokens.values().stream().filter(token -> token.getUserId().equals(userId)).forEach(Session::invalidate);
            return null;
        }).when(sessions).invalidateAllByUserId(any());

        auth = new AuthService(users, sessions, hasher, Clock.fixed(NOW, ZoneOffset.UTC), LIFETIME);
        profiles = new UserService(auth, users, sessions, hasher);
    }

    User account(String login, Role role) {
        User user = new User(UUID.randomUUID(), login, hasher.toHash(PASSWORD), "Anna", "Żuk", login + "@uw.pl", role);
        accounts.put(user.getId(), user);
        return user;
    }

    UUID signIn(User user) {
        return auth.login(user.getLogin(), PASSWORD).sessionId();
    }

    private Optional<User> byId(UUID id) {
        return Optional.ofNullable(accounts.get(id)).map(ServiceFixture::copyUser);
    }

    private Optional<User> byLogin(String login) {
        return accounts.values().stream().filter(user -> user.getLogin().equals(login))
                .findFirst().map(ServiceFixture::copyUser);
    }

    private static User copyUser(User user) {
        return new User(user.getId(), user.getLogin(), user.getPasswordHash(), user.getFirstName(), user.getLastName(),
                user.getEmail(), user.getRole());
    }

    private static Session copySession(Session session) {
        return new Session(session.getId(), session.getUserId(), session.getCreatedAt(),
                session.getExpiresAt(), session.isActive());
    }
}
