package pl.eduevent.calendar.integration;

import java.util.List;
import java.util.UUID;

public interface UserRegistrationsLookup {
    List<UUID> findRegisteredEventIds(UUID userId);
}