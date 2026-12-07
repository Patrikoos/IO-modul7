package pl.eduevent.users.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.users.api.*;
import pl.eduevent.users.domain.PasswordHasher;
import pl.eduevent.users.domain.Session;
import pl.eduevent.users.domain.User;
import pl.eduevent.users.domain.UserValidation;
import pl.eduevent.users.port.SessionRepository;
import pl.eduevent.users.port.UserRepository;

@Service
@Transactional
public class AuthService implements IAuth {
    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordHasher hasher;
    private final Clock clock;
    private final Duration lifetime;
    private final String dummyHash;

    public AuthService(UserRepository users, SessionRepository sessions, PasswordHasher hasher,
                       @Qualifier("userSessionClock") Clock clock,
                       @Value("${eduevent.users.session-ttl}") Duration lifetime) {
        this.users = users;
        this.sessions = sessions;
        this.hasher = hasher;
        this.clock = clock;
        this.lifetime = lifetime.truncatedTo(ChronoUnit.MICROS);
        if (!this.lifetime.isPositive()) {
            throw new IllegalArgumentException("Czas ważności sesji musi wynosić co najmniej mikrosekundę.");
        }
        this.dummyHash = hasher.toHash(UUID.randomUUID().toString().replace("-", ""));
    }

    @Override
    public UserProfileDto register(RegisterRequest request) {
        return profile(createAccount(request));
    }

    User createAccount(RegisterRequest request) {
        if (request == null) {
            throw new InvalidInputException("Brak danych rejestracji.");
        }
        String login = UserValidation.login(request.login());
        String email = UserValidation.email(request.email());
        String first = UserValidation.name(request.firstName());
        String last = UserValidation.name(request.lastName());
        String password = UserValidation.password(request.password());
        if (users.findByLogin(login).isPresent() || users.findByEmail(email).isPresent()) {
            throw new AccountConflictException();
        }
        User user = new User(UUID.randomUUID(), login, hasher.toHash(password), first, last, email, Role.PARTICIPANT);
        return users.save(user);
    }

    @Override
    public SessionDto login(String login, String password) {
        String canonicalLogin;
        try {
            canonicalLogin = UserValidation.existingLogin(login);
        } catch (InvalidInputException ex) {
            throw new InvalidCredentialsException();
        }
        Optional<User> account = users.findByLoginForUpdate(canonicalLogin).filter(User::isActive);
        boolean matches = hasher.verifyPassword(password, account.map(User::getPasswordHash).orElse(dummyHash));
        if (!matches || account.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        Instant start = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Session session = sessions.save(new Session(UUID.randomUUID(), account.get().getId(),
                start, start.plus(lifetime), true));
        return new SessionDto(session.getId(), session.getExpiresAt());
    }

    @Override
    public void logout(UUID sessionId) {
        LockedAccount account = lockAccount(sessionId);
        account.session().invalidate();
        sessions.save(account.session());
    }

    @Override
    @Transactional(readOnly = true)
    public AuthenticatedUserDto validateSession(UUID sessionId) {
        User user = currentUser(sessionId);
        return new AuthenticatedUserDto(user.getId(), user.getRole());
    }

    User currentUser(UUID sessionId) {
        UUID userId = activeSession(sessionId).getUserId();
        User user = users.findById(userId).filter(User::isActive).orElseThrow(InvalidSessionException::new);
        // Under READ COMMITTED, a revocation can commit between the session and role reads.
        activeSession(sessionId);
        return user;
    }

    User ownerForWrite(UUID sessionId) {
        return lockAccount(sessionId).user();
    }

    private LockedAccount lockAccount(UUID sessionId) {
        UUID userId = activeSession(sessionId).getUserId();
        User owner = users.findByIdForUpdate(userId).filter(User::isActive).orElseThrow(InvalidSessionException::new);
        // A password change or logout may have committed while this request waited for the owner.
        return new LockedAccount(owner, activeSession(sessionId));
    }

    private Session activeSession(UUID sessionId) {
        if (sessionId == null) {
            throw new InvalidSessionException();
        }
        return sessions.findById(sessionId).filter(s -> s.isValid(clock.instant()))
                .orElseThrow(InvalidSessionException::new);
    }

    static UserProfileDto profile(User user) {
        return new UserProfileDto(user.getId(), user.getLogin(), user.getFirstName(), user.getLastName(),
                user.getEmail(), user.getRole());
    }

    private record LockedAccount(User user, Session session) {}
}
