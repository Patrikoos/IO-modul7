package pl.eduevent.catalog.provider;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.eventRegistration.api.IEventRegistration;

@Component
@Profile("!standalone")
public class ModuleAvailabilityProvider implements AvailabilityProvider {

    private final EventModuleApi eventModuleApi;
    private final IEventRegistration registrations;

    public ModuleAvailabilityProvider(
            EventModuleApi eventModuleApi,
            IEventRegistration registrations
    ) {
        this.eventModuleApi = eventModuleApi;
        this.registrations = registrations;
    }

    @Override
    public int getAvailableSeats(UUID eventId) {
        EventResponse event = eventModuleApi.findEventById(eventId)
                .orElseThrow(() -> new IllegalStateException(
                        "Brak wydarzenia o ID " + eventId));

        int confirmedCount = registrations.getMainList(eventId).size();

        return Math.max(0, event.capacity() - confirmedCount);
    }
}