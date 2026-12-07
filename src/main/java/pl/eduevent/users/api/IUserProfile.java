package pl.eduevent.users.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Operacje konta oraz odczyty dozwolone zaufanym modułom tej samej aplikacji. */
public interface IUserProfile {
    UserProfileDto getOwnProfile(UUID sessionId);

    void updateProfile(UUID sessionId, UpdateProfileRequest request);

    void changeLogin(UUID sessionId, String newLogin);

    /** Po zmianie hasła wszystkie sesje konta tracą ważność. */
    void changePassword(UUID sessionId, String oldPassword, String newPassword);

    /** Wymaga aktualnej roli administratora. */
    void changeUserRole(UUID sessionId, UUID userId, Role role);

    /** Wymaga aktualnej roli administratora. */
    List<AdminUserDto> getAllUsers(UUID sessionId);

    /** Tworzy konto uczestnika. Wymaga aktualnej roli administratora. */
    UserProfileDto createUser(UUID sessionId, RegisterRequest request);

    void changeUserLogin(UUID sessionId, UUID userId, String newLogin);

    /** Unieważnia wszystkie sesje konta. Wymaga aktualnej roli administratora. */
    void resetUserPassword(UUID sessionId, UUID userId, String newPassword);

    void deleteUser(UUID sessionId, UUID userId);

    /** Odczyt wewnętrzny. Moduł wywołujący odpowiada za uprawnienie do swojego zasobu. */
    Optional<UserNameDto> findUserName(UUID userId);

    /** Odczyt wewnętrzny danych nazwiskowych wybranych kont. */
    List<UserNameDto> findUserNames(Collection<UUID> userIds);

    /** Odczyt wewnętrzny loginów wybranych kont. */
    List<UserLoginDto> findUserLogins(Collection<UUID> userIds);

    /** Odczyt wewnętrzny adresu do komunikacji z określonym odbiorcą. */
    Optional<UserContactDto> findUserContact(UUID userId);
}
