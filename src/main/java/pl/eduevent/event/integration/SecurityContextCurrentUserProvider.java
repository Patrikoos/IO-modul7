package pl.eduevent.event.integration;

import org.springframework.context.annotation.Fallback;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Domyślna implementacja CurrentUserProvider oparta wyłącznie na SecurityContextHolder.
 * Brak uwierzytelnionego użytkownika lub błędny format UUID w kontekście daje pusty wynik
 * i brak ról. Gdy Moduł 1 dostarczy własną implementację (bez @Fallback), zostanie ona użyta automatycznie.
 */
@Component
@Fallback
public class SecurityContextCurrentUserProvider implements CurrentUserProvider {

    @Override
    public Optional<UUID> getCurrentUserId() {
        Authentication authentication = getAuthenticated();
        if (authentication == null) {
            return Optional.empty();
        }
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

    @Override
    public boolean isAdmin() {
        Authentication authentication = getAuthenticated();
        return authentication != null && getCurrentUserId().isPresent() && hasRole(authentication, "ROLE_ADMIN");
    }

    @Override
    public boolean isOrganizerOrAdmin() {
        Authentication authentication = getAuthenticated();
        if (authentication == null) {
            return false;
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
