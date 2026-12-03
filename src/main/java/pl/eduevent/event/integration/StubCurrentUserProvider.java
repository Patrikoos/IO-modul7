package pl.eduevent.event.integration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Deweloperski stub CurrentUserProvider — aktywny WYŁĄCZNIE w profilu "dev"
 * oraz po jawnym ustawieniu flagi eduevent.dev.stub-auth=true.
 * Gdy użytkownik jest uwierzytelniony w Spring Security, odczytuje jego dane (błędny UUID -> Optional.empty()).
 * Gdy żądanie jest anonimowe, zwraca testowego organizatora do pracy ze Swaggerem / UI bez Modułu 1.
 */
@Component
@Profile("dev & !standalone")
@ConditionalOnProperty(name = "eduevent.dev.stub-auth", havingValue = "true")
public class StubCurrentUserProvider implements CurrentUserProvider {

    private final UUID defaultOrganizerId;

    public StubCurrentUserProvider(
            @Value("${eduevent.dev.default-organizer-id:00000000-0000-0000-0000-000000000001}") UUID defaultOrganizerId
    ) {
        this.defaultOrganizerId = defaultOrganizerId;
    }

    @Override
    public Optional<UUID> getCurrentUserId() {
        Authentication authentication = getAuthenticated();
        if (authentication != null) {
            String name = authentication.getName();
            if (name == null || name.isBlank()) {
                return Optional.empty();
            }
            try {
                UUID id = UUID.fromString(name);
                return id.toString().equalsIgnoreCase(name) ? Optional.of(id) : Optional.empty();
            } catch (IllegalArgumentException ignored) {
                return Optional.empty();
            }
        }
        return Optional.of(defaultOrganizerId);
    }

    @Override
    public boolean isAdmin() {
        Authentication authentication = getAuthenticated();
        return authentication != null && getCurrentUserId().isPresent() && hasRole(authentication, "ROLE_ADMIN");
    }

    @Override
    public boolean isOrganizerOrAdmin() {
        Authentication authentication = getAuthenticated();
        if (authentication == null) {
            return true;
        }
        return getCurrentUserId().isPresent() && (hasRole(authentication, "ROLE_ORGANIZER") || hasRole(authentication, "ROLE_ADMIN"));
    }

    private Authentication getAuthenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return null;
        }
        return authentication;
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }
}
