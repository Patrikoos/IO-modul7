package pl.eduevent.attendance.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
class DatabaseAttendanceUserClient implements AttendanceUserClient {
    private final JdbcClient jdbcClient;
    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    @Override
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

    @Override
    public boolean isAdmin() {
        return hasRole("ROLE_ADMIN");
    }

    @Override
    public boolean isOrganizer() {
        return hasRole("ROLE_ORGANIZER");
    }

    private boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return trustResolver.isAuthenticated(authentication) && authentication.getAuthorities().stream()
                .anyMatch(authority -> role.equals(authority.getAuthority()));
    }

    @Override
    public Map<UUID, String> getDisplayNames(Set<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return jdbcClient.sql("""
                SELECT id, first_name, last_name
                FROM users
                WHERE id IN (:userIds)
                """)
                .param("userIds", userIds)
                .query(resultSet -> {
                    Map<UUID, String> names = new HashMap<>();
                    while (resultSet.next()) {
                        UUID id = resultSet.getObject("id", UUID.class);
                        names.put(id, resultSet.getString("first_name") + " " + resultSet.getString("last_name"));
                    }
                    return names;
                });
    }
}
