package pl.eduevent.event.integration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CurrentUserProviderTest {

    private static final UUID DEFAULT_ORGANIZER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private final SecurityContextCurrentUserProvider securityProvider = new SecurityContextCurrentUserProvider();
    private final StubCurrentUserProvider stubProvider = new StubCurrentUserProvider(DEFAULT_ORGANIZER_ID);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Domyślny provider: brak uwierzytelnienia daje pusty UUID i brak ról")
    void securityProvider_noAuth_returnsEmptyAndNoRoles() {
        assertThat(securityProvider.getCurrentUserId()).isEmpty();
        assertThat(securityProvider.isAdmin()).isFalse();
        assertThat(securityProvider.isOrganizerOrAdmin()).isFalse();
    }

    @Test
    @DisplayName("Domyślny provider: AnonymousAuthenticationToken daje pusty UUID i brak ról")
    void securityProvider_anonymousToken_returnsEmptyAndNoRoles() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken(
                        "key",
                        "anonymousUser",
                        List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))
                )
        );

        assertThat(securityProvider.getCurrentUserId()).isEmpty();
        assertThat(securityProvider.isAdmin()).isFalse();
        assertThat(securityProvider.isOrganizerOrAdmin()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"bad-uuid, ROLE_ORGANIZER", "bad-uuid, ROLE_ADMIN", "1-1-1-1-1, ROLE_ORGANIZER", "1-1-1-1-1, ROLE_ADMIN"})
    @DisplayName("Domyślny provider: błędny format UUID w kontekście daje pusty UUID")
    void securityProvider_invalidUuidPrincipal_returnsEmptyUuid(String principal, String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        "n/a",
                        List.of(new SimpleGrantedAuthority(role))
                )
        );

        assertThat(securityProvider.getCurrentUserId()).isEmpty();
        assertThat(securityProvider.isOrganizerOrAdmin()).isFalse();
        assertThat(securityProvider.isAdmin()).isFalse();
    }

    @Test
    @DisplayName("Domyślny provider: PARTICIPANT ma UUID, ale nie ma uprawnień organizatora ani admina")
    void securityProvider_participant_returnsUuidWithoutOrganizerRole() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        USER_ID.toString(),
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_PARTICIPANT"))
                )
        );

        assertThat(securityProvider.getCurrentUserId()).contains(USER_ID);
        assertThat(securityProvider.isAdmin()).isFalse();
        assertThat(securityProvider.isOrganizerOrAdmin()).isFalse();
    }

    @Test
    @DisplayName("Domyślny provider: ORGANIZER ma UUID i isOrganizerOrAdmin=true")
    void securityProvider_organizer_returnsUuidAndOrganizerRole() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        USER_ID.toString(),
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_ORGANIZER"))
                )
        );

        assertThat(securityProvider.getCurrentUserId()).contains(USER_ID);
        assertThat(securityProvider.isAdmin()).isFalse();
        assertThat(securityProvider.isOrganizerOrAdmin()).isTrue();
    }

    @Test
    @DisplayName("Domyślny provider: ADMIN ma UUID, isAdmin=true i isOrganizerOrAdmin=true")
    void securityProvider_admin_returnsUuidAndAdminRole() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        USER_ID.toString(),
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );

        assertThat(securityProvider.getCurrentUserId()).contains(USER_ID);
        assertThat(securityProvider.isAdmin()).isTrue();
        assertThat(securityProvider.isOrganizerOrAdmin()).isTrue();
    }

    @Test
    @DisplayName("StubCurrentUserProvider (dev): anonim dostaje demonstracyjnego organizatora")
    void stubProvider_noAuth_returnsDefaultOrganizer() {
        assertThat(stubProvider.getCurrentUserId()).contains(DEFAULT_ORGANIZER_ID);
        assertThat(stubProvider.isOrganizerOrAdmin()).isTrue();
        assertThat(stubProvider.isAdmin()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"bad-uuid, ROLE_ORGANIZER", "bad-uuid, ROLE_ADMIN", "1-1-1-1-1, ROLE_ORGANIZER", "1-1-1-1-1, ROLE_ADMIN"})
    @DisplayName("StubCurrentUserProvider (dev): błędny UUID uwierzytelnionego użytkownika daje Optional.empty()")
    void stubProvider_authenticatedInvalidUuid_returnsEmpty(String principal, String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        "n/a",
                        List.of(new SimpleGrantedAuthority(role))
                )
        );

        assertThat(stubProvider.getCurrentUserId()).isEmpty();
        assertThat(stubProvider.isOrganizerOrAdmin()).isFalse();
        assertThat(stubProvider.isAdmin()).isFalse();
    }
}
