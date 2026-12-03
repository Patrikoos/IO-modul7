package pl.eduevent.attendance.integration;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface AttendanceUserClient {

    Optional<UUID> getCurrentUserId();

    boolean isAdmin();

    default boolean isOrganizer() {
        return false;
    }

    Map<UUID, String> getDisplayNames(Set<UUID> userIds);
}
