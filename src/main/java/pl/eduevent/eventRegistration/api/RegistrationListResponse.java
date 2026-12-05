package pl.eduevent.eventRegistration.api;

import java.util.List;

public record RegistrationListResponse(
        List<RegistrationResponse> confirmedRegistrations,
        List<RegistrationResponse> waitlistRegistrations,
        List<RegistrationResponse> cancelledRegistrations
) {
}
