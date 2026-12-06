package pl.eduevent.catalog.provider;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import pl.eduevent.catalog.model.EventData;
import pl.eduevent.catalog.model.OrganizerData;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventCategoryDto;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.event.model.EventStatus;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.UserNameDto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogDataProvidersTest {

    @Test
    void eventProviderMatchesDescriptionAndMapsEventData() {
        UUID eventId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 12, 10);
        LocalTime time = LocalTime.of(16, 0);

        EventResponse matching = new EventResponse(
                eventId, "Warsztaty", "Wprowadzenie do Javy",
                date, time, 60, "Sala 101", "Jan Kowalski",
                10, 0, 10, EventStatus.PUBLISHED, organizerId,
                new EventCategoryDto(categoryId, "Programowanie", null),
                null, null
        );
        EventResponse unrelated = mock(EventResponse.class);
        when(unrelated.title()).thenReturn("Warsztaty React");

        EventModuleApi events = mock(EventModuleApi.class);
        when(events.findPublishedEvents()).thenReturn(List.of(matching, unrelated));

        List<EventData> results = new ModuleEventProvider(events)
                .findByKeyword("  JAVY  ");

        assertEquals(List.of(new EventData(
                eventId, "Warsztaty", "Wprowadzenie do Javy",
                LocalDateTime.of(date, time), 60, "Sala 101", categoryId,
                "Programowanie", organizerId, "Jan Kowalski", "PUBLISHED"
        )), results);
    }

    @Test
    void organizerProviderReturnsDisplayNameOrFallback() {
        UUID knownId = UUID.randomUUID();
        UUID missingId = UUID.randomUUID();
        IUserProfile users = mock(IUserProfile.class);

        when(users.findUserName(knownId))
                .thenReturn(Optional.of(new UserNameDto(knownId, "Anna", "Kowalska")));
        when(users.findUserName(missingId)).thenReturn(Optional.empty());

        ModuleOrganizerProvider provider = new ModuleOrganizerProvider(users);

        assertEquals(new OrganizerData(knownId, "Anna Kowalska"),
                provider.getOrganizer(knownId));
        assertEquals(new OrganizerData(missingId, "Nieznany organizator"),
                provider.getOrganizer(missingId));
    }
}