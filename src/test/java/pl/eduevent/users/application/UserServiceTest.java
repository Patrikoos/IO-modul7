package pl.eduevent.users.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pl.eduevent.users.application.ServiceFixture.PASSWORD;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import pl.eduevent.users.api.*;
import pl.eduevent.users.domain.Session;
import pl.eduevent.users.domain.User;

class UserServiceTest {
    private static final String NEW_PASSWORD = "Nowe hasło użytkownika";
    private final ServiceFixture data = new ServiceFixture();
    private final IUserProfile profiles = data.profiles;

    @ParameterizedTest
    @EnumSource(Role.class)
    void eachRoleEditsOnlyItsOwnProfileAndCanRetainUnchangedIdentifiers(Role role) {
        User owner = data.account("anna", role);
        UUID id = data.signIn(owner);
        User other = data.account("maria", Role.PARTICIPANT);
        UUID otherSession = data.signIn(other);
        UserProfileDto otherProfile = profiles.getOwnProfile(otherSession);

        profiles.updateProfile(id, new UpdateProfileRequest("Alicja", "Żuk", " ANNA@UW.PL "));
        profiles.changeLogin(id, " ANNA ");
        profiles.updateProfile(id, new UpdateProfileRequest(" Łucja ", " Bąk ", " Inny@UW.PL "));
        profiles.changeLogin(id, " NOWY ");
        assertEquals(new UserProfileDto(owner.getId(), "nowy", "Łucja", "Bąk", "inny@uw.pl", role),
                profiles.getOwnProfile(id));
        assertEquals(otherProfile, profiles.getOwnProfile(otherSession));
        assertThrows(InvalidCredentialsException.class, () -> data.auth.login("anna", PASSWORD));
        assertEquals(owner.getId(), data.auth.validateSession(data.auth.login("nowy", PASSWORD).sessionId()).id());
    }

    @Test
    void rejectsConflictsAndInvalidProfileChangesWithoutSaving() {
        User owner = data.account("anna", Role.PARTICIPANT);
        data.account("maria", Role.ORGANIZER);
        UUID id = data.signIn(owner);
        UserProfileDto original = profiles.getOwnProfile(id);

        assertThrows(AccountConflictException.class, () -> profiles.changeLogin(id, " MARIA "));
        assertThrows(AccountConflictException.class,
                () -> profiles.updateProfile(id, new UpdateProfileRequest("New", "Name", " MARIA@UW.PL ")));
        assertThrows(InvalidInputException.class, () -> profiles.changeLogin(id, "x"));
        assertThrows(InvalidInputException.class,
                () -> profiles.updateProfile(id, new UpdateProfileRequest("New", "", "a@b.pl")));
        assertThrows(InvalidInputException.class, () -> profiles.updateProfile(id, null));
        verify(data.users, never()).save(any());
        assertEquals(original, profiles.getOwnProfile(id));
    }

    @Test
    void cannotWriteWithSessionRevokedWhileWaitingForAccountLock() {
        User owner = data.account("anna", Role.PARTICIPANT);
        UUID id = data.signIn(owner);
        Session active = data.tokens.get(id);
        Session revoked = new Session(id, owner.getId(), active.getCreatedAt(), active.getExpiresAt(), false);
        when(data.sessions.findById(id)).thenReturn(Optional.of(active)).thenReturn(Optional.of(revoked));

        assertThrows(InvalidSessionException.class, () -> profiles.changeLogin(id, "nowy"));
        verify(data.users, never()).save(any());
        assertEquals("anna", data.accounts.get(owner.getId()).getLogin());
    }

    @Test
    void passwordRotationRevokesAllOwnerSessionsAndKeepsOtherAccountsActive() {
        User owner = data.account("anna", Role.PARTICIPANT);
        UUID first = data.signIn(owner);
        UUID second = data.signIn(owner);
        User other = data.account("maria", Role.ORGANIZER);
        UUID otherSession = data.signIn(other);

        profiles.changePassword(first, PASSWORD, NEW_PASSWORD);
        assertThrows(InvalidSessionException.class, () -> profiles.getOwnProfile(first));
        assertThrows(InvalidSessionException.class, () -> data.auth.validateSession(second));
        assertEquals(other.getId(), profiles.getOwnProfile(otherSession).id());
        assertThrows(InvalidCredentialsException.class, () -> data.auth.login("anna", PASSWORD));
        assertEquals(owner.getId(), profiles.getOwnProfile(data.auth.login("anna", NEW_PASSWORD).sessionId()).id());
        assertNotEquals(NEW_PASSWORD, data.accounts.get(owner.getId()).getPasswordHash());
    }

    @Test
    void wrongCurrentPasswordOrInvalidNewPasswordLeavesCredentialsAndSessionsUsable() {
        User owner = data.account("anna", Role.PARTICIPANT);
        UUID id = data.signIn(owner);
        String originalHash = owner.getPasswordHash();
        assertThrows(InvalidCredentialsException.class, () -> profiles.changePassword(id, "inne hasło", NEW_PASSWORD));
        assertThrows(InvalidInputException.class, () -> profiles.changePassword(id, PASSWORD, "krótkie"));
        verify(data.users, never()).save(any());
        verify(data.sessions, never()).invalidateAllByUserId(any());
        assertEquals(originalHash, data.accounts.get(owner.getId()).getPasswordHash());
        assertEquals(owner.getId(), data.auth.validateSession(id).id());
        assertNotNull(data.auth.login("anna", PASSWORD));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PARTICIPANT", "ORGANIZER"})
    void requiresAdministratorBeforeListingOrLookingUpTarget(Role role) {
        User owner = data.account("anna", role);
        UUID id = data.signIn(owner);
        UUID target = UUID.randomUUID();
        assertThrows(AccessDeniedException.class, () -> profiles.getAllUsers(id));
        assertThrows(AccessDeniedException.class, () -> profiles.changeUserRole(id, target, Role.ADMIN));
        verify(data.users, never()).findAll();
        verify(data.users, never()).findById(target);
        verify(data.users, never()).findByIdForUpdate(target);
        verify(data.users, never()).save(any());
    }

    @Test
    void administratorListsAccountsAndCanChangeRolesIncludingItsOwn() {
        User admin = data.account("admin", Role.ADMIN);
        User target = data.account("anna", Role.PARTICIPANT);
        UUID adminSession = data.signIn(admin);
        UUID targetSession = data.signIn(target);
        Set<AdminUserDto> expected = Set.of(
                new AdminUserDto(admin.getId(), "admin", "Anna", "Żuk", "admin@uw.pl", Role.ADMIN),
                new AdminUserDto(target.getId(), "anna", "Anna", "Żuk", "anna@uw.pl", Role.PARTICIPANT));
        assertEquals(expected, Set.copyOf(profiles.getAllUsers(adminSession)));
        profiles.changeUserRole(adminSession, target.getId(), Role.ORGANIZER);
        profiles.changeUserRole(adminSession, target.getId(), Role.ORGANIZER);
        assertEquals(Role.ORGANIZER, data.auth.validateSession(targetSession).role());

        profiles.changeUserRole(adminSession, admin.getId(), Role.PARTICIPANT);
        assertThrows(AccessDeniedException.class, () -> profiles.getAllUsers(adminSession));
        assertThrows(AccessDeniedException.class, () -> profiles.changeUserRole(adminSession, target.getId(), Role.ADMIN));
        assertEquals(Role.ORGANIZER, data.auth.validateSession(targetSession).role());
    }

    @Test
    void reportsMissingTargetAndInvalidRoleToAdministratorWithoutSaving() {
        User admin = data.account("admin", Role.ADMIN);
        UUID id = data.signIn(admin);
        assertThrows(UserNotFoundException.class, () -> profiles.changeUserRole(id, UUID.randomUUID(), Role.ADMIN));
        assertThrows(InvalidInputException.class, () -> profiles.changeUserRole(id, admin.getId(), null));
        verify(data.users, never()).save(any());
    }

    @Test
    void everyDirectProtectedOperationRejectsMissingSession() {
        UUID id = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        assertThrows(InvalidSessionException.class, () -> profiles.getOwnProfile(id));
        assertThrows(InvalidSessionException.class, () -> profiles.updateProfile(id, new UpdateProfileRequest("A", "B", "a@uw.pl")));
        assertThrows(InvalidSessionException.class, () -> profiles.changeLogin(id, "nowy"));
        assertThrows(InvalidSessionException.class, () -> profiles.changePassword(id, PASSWORD, NEW_PASSWORD));
        assertThrows(InvalidSessionException.class, () -> profiles.changeUserRole(id, target, Role.ORGANIZER));
        assertThrows(InvalidSessionException.class, () -> profiles.getAllUsers(id));
        verify(data.users, never()).findById(target);
        verify(data.users, never()).findByIdForUpdate(target);
        verify(data.users, never()).save(any());
        verify(data.sessions, never()).invalidateAllByUserId(any());
    }

    @Test
    void internalDirectoryReturnsOnlyRequestedExistingNamesOrContact() {
        User first = data.account("ala", Role.ORGANIZER);
        User second = data.account("ola", Role.ORGANIZER);
        data.account("ewa", Role.PARTICIPANT);
        UUID missing = UUID.randomUUID();
        UserNameDto firstName = new UserNameDto(first.getId(), "Anna", "Żuk");
        UserNameDto secondName = new UserNameDto(second.getId(), "Anna", "Żuk");
        assertEquals(firstName, profiles.findUserName(first.getId()).orElseThrow());
        assertEquals(new UserContactDto(second.getId(), "ola@uw.pl"), profiles.findUserContact(second.getId()).orElseThrow());
        assertTrue(profiles.findUserName(missing).isEmpty());
        assertTrue(profiles.findUserContact(missing).isEmpty());
        List<UserNameDto> names = profiles.findUserNames(List.of(first.getId(), missing, second.getId(), first.getId()));
        assertEquals(2, names.size());
        assertEquals(Set.of(firstName, secondName), Set.copyOf(names));
        assertTrue(profiles.findUserNames(List.of()).isEmpty());
        verify(data.users, never()).findAll();
    }
}
