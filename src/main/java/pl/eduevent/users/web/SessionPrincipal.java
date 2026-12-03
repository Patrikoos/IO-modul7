package pl.eduevent.users.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.security.Principal;
import java.util.UUID;

/** Nazwą podmiotu dla Spring Security jest identyfikator konta. */
record SessionPrincipal(UUID userId, @JsonIgnore UUID sessionId) implements Principal {
    @Override
    public String getName() {
        return userId.toString();
    }

    @Override
    public String toString() {
        return "SessionPrincipal[userId=" + userId + "]";
    }
}
