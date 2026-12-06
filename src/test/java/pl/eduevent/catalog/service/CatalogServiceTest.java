package pl.eduevent.catalog.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import pl.eduevent.catalog.model.CatalogEvent;
import pl.eduevent.catalog.model.CatalogQuery;
import pl.eduevent.catalog.model.EventData;
import pl.eduevent.catalog.model.EventFilter;
import pl.eduevent.catalog.model.FilterType;
import pl.eduevent.catalog.model.OrganizerData;
import pl.eduevent.catalog.model.SortOrder;
import pl.eduevent.catalog.provider.AvailabilityProvider;
import pl.eduevent.catalog.provider.EventProvider;
import pl.eduevent.catalog.provider.OrganizerProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CatalogServiceTest {

    private final UUID organizerId = UUID.randomUUID();
    private final EventProvider eventProvider = mock(EventProvider.class);
    private final AvailabilityProvider availabilityProvider = mock(AvailabilityProvider.class);

    private CatalogService service;

    @BeforeEach
    void setUp() {
        OrganizerProvider organizerProvider =
                id -> new OrganizerData(id, "Koło naukowe");

        service = new CatalogService(
                eventProvider, organizerProvider, availabilityProvider
        );
    }

    @Test
    void searchWithBlankKeywordReturnsOnlyPublishedEvents() {
        EventData published = event("Warsztaty Java", "PUBLISHED");
        EventData draft = event("Java od podstaw", "DRAFT");

        when(eventProvider.findByKeyword("")).thenReturn(List.of(published, draft));
        when(availabilityProvider.getAvailableSeats(published.id())).thenReturn(5);

        List<CatalogEvent> results =
                service.search(new CatalogQuery("   ", null, SortOrder.DATE_ASC));

        assertEquals(
                List.of(new CatalogEvent(
                        published, new OrganizerData(organizerId, "Koło naukowe"), 5
                )),
                results
        );
    }

    @Test
    void fullFilterReturnsOnlyEventsWithNoSeatsLeft() {
        EventData available = event("Warsztaty Java", "PUBLISHED");
        EventData full = event("Warsztaty React", "PUBLISHED");

        when(eventProvider.findByKeyword("")).thenReturn(List.of(available, full));
        when(availabilityProvider.getAvailableSeats(available.id())).thenReturn(5);
        when(availabilityProvider.getAvailableSeats(full.id())).thenReturn(0);

        List<CatalogEvent> results = service.search(new CatalogQuery(
                "",
                new EventFilter(FilterType.AVAILABILITY, "FULL"),
                SortOrder.DATE_ASC
        ));

        assertEquals(1, results.size());
        assertEquals(full.id(), results.getFirst().event().id());
        assertEquals(0, results.getFirst().availableSeats());
    }

    @Test
    void invalidDateIsRejectedBeforeLookingUpEvents() {
        CatalogQuery query = new CatalogQuery(
                "",
                new EventFilter(FilterType.DATE, "abc"),
                SortOrder.DATE_ASC
        );

        assertThrows(IllegalArgumentException.class, () -> service.search(query));
        verifyNoInteractions(eventProvider);
    }

    @Test
    void eventDetailsAreHiddenForDraft() {
        EventData draft = event("Szkic warsztatów", "DRAFT");
        when(eventProvider.findById(draft.id())).thenReturn(draft);

        assertNull(service.getEventDetails(draft.id()));
        verifyNoInteractions(availabilityProvider);
    }

    private EventData event(String title, String status) {
        return new EventData(
                UUID.randomUUID(),
                title,
                "Opis wydarzenia testowego",
                LocalDateTime.of(2026, 12, 10, 16, 0),
                60,
                "Sala 101",
                UUID.randomUUID(),
                "Warsztaty",
                organizerId,
                "Jan Kowalski",
                status
        );
    }
}