package pl.eduevent.notification.integration;

import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Identyfikator zalogowanego użytkownika ustawiony przez filtr sesji opartej na Module 1.
 */
@Component
public class NotificationCurrentUserProvider {

    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    public Optional<UUID> getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!trustResolver.isAuthenticated(authentication)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(authentication.getName()));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
