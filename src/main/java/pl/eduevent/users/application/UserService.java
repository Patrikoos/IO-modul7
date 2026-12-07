package pl.eduevent.users.application;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.users.api.*;
import pl.eduevent.users.domain.PasswordHasher;
import pl.eduevent.users.domain.User;
import pl.eduevent.users.port.SessionRepository;
import pl.eduevent.users.port.UserRepository;

@Service
@Transactional(readOnly = true)
public class UserService implements IUserProfile {
    private final AuthService auth;
    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordHasher hasher;

    public UserService(AuthService auth, UserRepository users, SessionRepository sessions, PasswordHasher hasher) {
        this.auth = auth;
        this.users = users;
        this.sessions = sessions;
        this.hasher = hasher;
    }

    @Override
    public UserProfileDto getOwnProfile(UUID sessionId) {
        return AuthService.profile(auth.currentUser(sessionId));
    }

    @Override
    @Transactional
    public void updateProfile(UUID sessionId, UpdateProfileRequest request) {
        User owner = auth.ownerForWrite(sessionId);
        if (request == null) {
            throw new InvalidInputException("Brak danych profilu.");
        }
        owner.updateProfile(request.firstName(), request.lastName(), request.email());
        checkAvailability(users.findByEmail(owner.getEmail()), owner);
        users.save(owner);
    }

    @Override
    @Transactional
    public void changeLogin(UUID sessionId, String newLogin) {
        User owner = auth.ownerForWrite(sessionId);
        saveLogin(owner, newLogin);
    }

    private void saveLogin(User owner, String newLogin) {
        owner.changeLogin(newLogin);
        checkAvailability(users.findByLogin(owner.getLogin()), owner);
        users.save(owner);
    }

    private static void checkAvailability(Optional<User> existing, User owner) {
        if (existing.isPresent() && !existing.get().getId().equals(owner.getId())) {
            throw new AccountConflictException();
        }
    }

    @Override
    @Transactional
    public void changePassword(UUID sessionId, String oldPassword, String newPassword) {
        User owner = auth.ownerForWrite(sessionId);
        if (!hasher.verifyPassword(oldPassword, owner.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (oldPassword.equals(newPassword)) {
            throw new InvalidInputException("Podane hasło jest identyczne jak poprzednie hasło");
        }
        savePassword(owner, newPassword);
    }

    private void savePassword(User owner, String newPassword) {
        owner.changePassword(hasher.toHash(newPassword));
        users.save(owner);
        sessions.invalidateAllByUserId(owner.getId());
    }

    @Override
    @Transactional
    public void changeUserRole(UUID sessionId, UUID userId, Role role) {
        User caller = auth.currentUser(sessionId);
        requireAdmin(caller);
        if (userId == null || role == null) {
            throw new InvalidInputException("Wymagany jest identyfikator konta i rola.");
        }
        User user = lockAdminTarget(sessionId, userId, caller);
        user.changeRole(role);
        users.save(user);
    }

    @Override
    @Transactional
    public UserProfileDto createUser(UUID sessionId, RegisterRequest request) {
        requireAdmin(auth.ownerForWrite(sessionId));
        return AuthService.profile(auth.createAccount(request));
    }

    @Override
    @Transactional
    public void changeUserLogin(UUID sessionId, UUID userId, String newLogin) {
        saveLogin(lockAdminTarget(sessionId, userId), newLogin);
    }

    @Override
    @Transactional
    public void resetUserPassword(UUID sessionId, UUID userId, String newPassword) {
        savePassword(lockAdminTarget(sessionId, userId), newPassword);
    }

    @Override
    @Transactional
    public void deleteUser(UUID sessionId, UUID userId) {
        User target = lockAdminTarget(sessionId, userId);
        sessions.deleteAllByUserId(target.getId());
        users.deleteById(target.getId());
    }

    private User lockAdminTarget(UUID sessionId, UUID userId) {
        User caller = auth.currentUser(sessionId);
        requireAdmin(caller);
        requireId(userId);
        return lockAdminTarget(sessionId, userId, caller);
    }

    private User lockAdminTarget(UUID sessionId, UUID userId, User caller) {
        // Cross-account changes acquire the same two row locks in a stable order.
        // Recheck the caller after locking, including a possible concurrent demotion.
        Optional<User> target;
        if (caller.getId().compareTo(userId) < 0) {
            requireAdmin(auth.ownerForWrite(sessionId));
            target = users.findByIdForUpdate(userId);
        } else {
            target = users.findByIdForUpdate(userId);
            requireAdmin(auth.ownerForWrite(sessionId));
        }
        return target.orElseThrow(UserNotFoundException::new);
    }

    @Override
    public List<AdminUserDto> getAllUsers(UUID sessionId) {
        requireAdmin(auth.currentUser(sessionId));
        return users.findAll().stream().map(user -> new AdminUserDto(user.getId(), user.getLogin(),
                user.getFirstName(), user.getLastName(), user.getEmail(), user.getRole())).toList();
    }

    private static void requireAdmin(User caller) {
        if (caller.getRole() != Role.ADMIN) {
            throw new AccessDeniedException();
        }
    }

    @Override
    public Optional<UserNameDto> findUserName(UUID userId) {
        return users.findById(requireId(userId)).map(UserService::name);
    }

    @Override
    public List<UserNameDto> findUserNames(Collection<UUID> userIds) {
        if (userIds == null || userIds.stream().anyMatch(Objects::isNull)) {
            throw new InvalidInputException("Lista identyfikatorów kont zawiera błędne dane.");
        }
        if (userIds.isEmpty()) {
            return List.of();
        }
        return users.findAllById(Set.copyOf(userIds)).stream().map(UserService::name).toList();
    }

    @Override
    public List<UserLoginDto> findUserLogins(Collection<UUID> userIds) {
        if (userIds == null || userIds.stream().anyMatch(Objects::isNull)) {
            throw new InvalidInputException("Lista identyfikatorów kont zawiera błędne dane.");
        }
        if (userIds.isEmpty()) {
            return List.of();
        }
        return users.findAllById(Set.copyOf(userIds)).stream()
                .map(user -> new UserLoginDto(user.getId(), user.getLogin()))
                .toList();
    }

    @Override
    public Optional<UserContactDto> findUserContact(UUID userId) {
        return users.findById(requireId(userId)).map(user -> new UserContactDto(user.getId(), user.getEmail()));
    }

    private static UUID requireId(UUID id) {
        if (id == null) {
            throw new InvalidInputException("Brak identyfikatora konta.");
        }
        return id;
    }

    private static UserNameDto name(User user) {
        return new UserNameDto(user.getId(), user.getFirstName(), user.getLastName());
    }
}
