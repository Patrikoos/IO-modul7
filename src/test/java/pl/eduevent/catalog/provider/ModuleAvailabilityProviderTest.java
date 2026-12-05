package pl.eduevent.catalog.provider;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.eventRegistration.api.IEventRegistration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ModuleAvailabilityProviderTest {

    private final EventModuleApi events = mock(EventModuleApi.class);
    private final IEventRegistration registrations = mock(IEventRegistration.class);
    private final ModuleAvailabilityProvider provider =
            new ModuleAvailabilityProvider(events, registrations);

    @Test
    void confirmedRegistrationTakesTheLastSeat() {
        UUID eventId = UUID.randomUUID();
        EventResponse event = mock(EventResponse.class);

        when(event.capacity()).thenReturn(1);
        when(event.availableSeats()).thenReturn(1);
        when(events.findEventById(eventId)).thenReturn(Optional.of(event));
        when(registrations.getMainList(eventId))
                .thenReturn(List.of(), List.of(UUID.randomUUID()));

        assertEquals(1, provider.getAvailableSeats(eventId));
        assertEquals(0, provider.getAvailableSeats(eventId));
    }

    @Test
    void availableSeatsNeverGoBelowZero() {
        UUID eventId = UUID.randomUUID();
        EventResponse event = mock(EventResponse.class);

        when(event.capacity()).thenReturn(1);
        when(events.findEventById(eventId)).thenReturn(Optional.of(event));
        when(registrations.getMainList(eventId))
                .thenReturn(List.of(UUID.randomUUID(), UUID.randomUUID()));

        assertEquals(0, provider.getAvailableSeats(eventId));
    }

    @Test
    void missingEventStopsBeforeReadingRegistrations() {
        UUID eventId = UUID.randomUUID();
        when(events.findEventById(eventId)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> provider.getAvailableSeats(eventId));
        verifyNoInteractions(registrations);
    }
}