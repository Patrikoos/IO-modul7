package pl.eduevent.users.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pl.eduevent.users.application.ServiceFixture.*;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import pl.eduevent.users.api.*;
import pl.eduevent.users.domain.Session;
import pl.eduevent.users.domain.User;

class AuthServiceTest {
    private final ServiceFixture data = new ServiceFixture();
    private final IAuth auth = data.auth;

    @Test
    void registrationPersistsCanonicalParticipantWithPasswordHashAndNoSession() {
        UserProfileDto profile = auth.register(new RegisterRequest(" Anna ", PASSWORD, "Alicja", "Żuk", " A@UW.PL "));
        assertEquals(new UserProfileDto(profile.id(), "anna", "Alicja", "Żuk", "a@uw.pl", Role.PARTICIPANT), profile);
        User stored = data.accounts.get(profile.id());
        assertNotNull(stored);
        assertNotEquals(PASSWORD, stored.getPasswordHash());
        assertTrue(data.hasher.verifyPassword(PASSWORD, stored.getPasswordHash()));
        verify(data.sessions, never()).save(any());
    }

    @Test
    void invalidRegistrationOrCollisionCannotInsertAnAccount() {
        data.account("anna", Role.PARTICIPANT);
        assertThrows(InvalidInputException.class, () -> auth.register(null));
        assertThrows(InvalidInputException.class, () -> auth.register(new RegisterRequest(
                "nowy", "krótkie", "Ada", "Żuk", "ada@uw.pl")));
        assertThrows(AccountConflictException.class, () -> auth.register(new RegisterRequest(
                " ANNA ", PASSWORD, "Ada", "Żuk", "ada@uw.pl")));
        assertThrows(AccountConflictException.class, () -> auth.register(new RegisterRequest(
                "nowy", PASSWORD, "Ada", "Żuk", " ANNA@UW.PL ")));
        verify(data.users, never()).save(any());
        verify(data.sessions, never()).save(any());
    }

    @Test
    void loginsProduceDistinctServerSessionsUsingConfiguredClockAndLifetime() {
        User owner = data.account("anna", Role.ORGANIZER);
        SessionDto first = auth.login(" ANNA ", PASSWORD);
        SessionDto second = auth.login("anna", PASSWORD);
        assertNotEquals(first.sessionId(), second.sessionId());
        assertEquals(NOW.plus(LIFETIME), first.expiresAt());
        assertFalse(first.toString().contains(first.sessionId().toString()));
        Session stored = data.tokens.get(first.sessionId());
        assertEquals(owner.getId(), stored.getUserId());
        assertEquals(NOW, stored.getCreatedAt());
        assertEquals(first.expiresAt(), stored.getExpiresAt());
        assertTrue(stored.isActive());
    }

    @Test
    void invalidCredentialsGiveOneGenericErrorAndNeverCreateASession() {
        data.account("anna", Role.ORGANIZER);
        InvalidCredentialsException unknown = assertThrows(InvalidCredentialsException.class,
                () -> auth.login("nieznany", PASSWORD));
        InvalidCredentialsException wrong = assertThrows(InvalidCredentialsException.class,
                () -> auth.login("anna", "inne błędne hasło"));
        assertEquals(unknown.getMessage(), wrong.getMessage());
        assertFalse(wrong.getMessage().contains("inne błędne hasło"));
        assertThrows(InvalidCredentialsException.class, () -> auth.login("anna", null));
        assertThrows(InvalidCredentialsException.class, () -> auth.login("anna", PASSWORD.repeat(10)));
        verify(data.sessions, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void validatesUsingCurrentRoleAndRejectsSessionWhenOwnerIsGone(Role newRole) {
        User owner = data.account("anna", Role.PARTICIPANT);
        UUID id = data.signIn(owner);
        owner.changeRole(newRole);
        assertEquals(new AuthenticatedUserDto(owner.getId(), newRole), auth.validateSession(id));
        data.accounts.remove(owner.getId());
        assertThrows(InvalidSessionException.class, () -> auth.validateSession(id));
    }

    @Test
    void rejectsSessionRevokedDuringRoleLookup() {
        User owner = data.account("anna", Role.PARTICIPANT);
        UUID sessionId = data.signIn(owner);
        when(data.users.findById(owner.getId())).thenAnswer(call -> {
            data.tokens.get(sessionId).invalidate();
            owner.changeRole(Role.ADMIN);
            return Optional.of(owner);
        });

        assertThrows(InvalidSessionException.class, () -> auth.validateSession(sessionId));
    }

    @Test
    void rejectsMissingInactiveAndExactlyExpiredSessions() {
        User owner = data.account("anna", Role.PARTICIPANT);
        UUID expired = UUID.randomUUID();
        UUID inactive = UUID.randomUUID();
        data.tokens.put(expired, new Session(expired, owner.getId(), NOW.minusSeconds(60), NOW, true));
        data.tokens.put(inactive, new Session(inactive, owner.getId(), NOW, NOW.plusSeconds(60), false));
        assertThrows(InvalidSessionException.class, () -> auth.validateSession(null));
        assertThrows(InvalidSessionException.class, () -> auth.validateSession(UUID.randomUUID()));
        assertThrows(InvalidSessionException.class, () -> auth.validateSession(inactive));
        assertThrows(InvalidSessionException.class, () -> auth.validateSession(expired));
    }

    @Test
    void logoutInvalidatesOnlyPresentedSession() {
        User owner = data.account("anna", Role.PARTICIPANT);
        UUID first = data.signIn(owner);
        UUID second = data.signIn(owner);
        auth.logout(first);
        assertFalse(data.tokens.get(first).isActive());
        assertThrows(InvalidSessionException.class, () -> auth.validateSession(first));
        assertEquals(owner.getId(), auth.validateSession(second).id());
    }
}
