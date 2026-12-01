package pl.eduevent.attendance.integration;

import org.springframework.context.annotation.Fallback;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@Fallback
public class StubAttendanceUserClient implements AttendanceUserClient {

    private static final UUID DEFAULT_USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Override
    public Optional<UUID> getCurrentUserId() {
        return Optional.of(DEFAULT_USER_ID);
    }

    @Override
    public boolean isAdmin() {
        return false;
    }

    @Override
    public Map<UUID, String> getDisplayNames(Set<UUID> userIds) {
        return userIds.stream()
                .collect(Collectors.toMap(
                        id -> id,
                        id -> "Uczestnik " + id.toString().substring(0, 8)
                ));
    }
}
