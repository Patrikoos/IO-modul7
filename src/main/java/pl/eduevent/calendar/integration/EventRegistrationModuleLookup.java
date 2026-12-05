package pl.eduevent.calendar.integration;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.eventRegistration.api.IEventRegistration;

@Component
@RequiredArgsConstructor
public class EventRegistrationModuleLookup implements UserRegistrationsLookup {

    private final EventModuleApi eventModuleApi;
    private final IEventRegistration eventRegistration;

    @Override
    public List<UUID> findRegisteredEventIds(UUID userId) {
        return eventModuleApi.findPublishedEvents().stream()
                .map(EventResponse::id)
                .filter(eventId -> eventRegistration.isUserRegistered(eventId, userId))
                .toList();
    }
}