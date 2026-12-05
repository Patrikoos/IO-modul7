package pl.eduevent.catalog.provider;

import java.util.UUID;

public interface AvailabilityProvider {
    int getAvailableSeats(UUID eventId);
}
