package pl.eduevent.eventRegistration.api;

import pl.eduevent.eventRegistration.domain.RegistrationStatus;

import java.util.UUID;

public record RegistrationResponse(
        UUID eventId,
        UUID userId,
        RegistrationStatus status,
        Integer waitlistPosition
) {
}
