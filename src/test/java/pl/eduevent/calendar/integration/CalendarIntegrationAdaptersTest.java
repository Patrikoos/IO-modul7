package pl.eduevent.calendar.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import pl.eduevent.calendar.api.KontekstUzytkownikaDTO;
import pl.eduevent.calendar.api.WydarzenieDTO;
import pl.eduevent.calendar.domain.RolaUzytkownika;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.users.api.Role;

class CalendarIntegrationAdaptersTest {

    @Test
    void eventModuleClientSkladaDateIGodzineZRekorduEventResponse() {
        UUID eventId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        LocalDate od = LocalDate.of(2026, 12, 1);
        LocalDate doDaty = LocalDate.of(2026, 12, 31);

        EventResponse response = new EventResponse(
                eventId,
                "Konferencja AI",
                "Opis wydarzenia",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(14, 30),
                90,
                "Aula Główna",
                "dr Jan Kowalski",
                100,
                40,
                60,
                null,
                organizerId,
                null,
                null,
                null
        );

        EventModuleApi eventApi = mock(EventModuleApi.class);
        when(eventApi.findPublishedEventsBetween(od, doDaty)).thenReturn(List.of(response));

        EventModuleWydarzeniaClient client = new EventModuleWydarzeniaClient(eventApi);
        List<WydarzenieDTO> wynik = client.pobierzWydarzenia(od, doDaty, true);

        assertEquals(1, wynik.size());
        WydarzenieDTO dto = wynik.get(0);
        assertEquals(eventId, dto.getId());
        assertEquals("Konferencja AI", dto.getTytul());
        assertEquals(LocalDateTime.of(2026, 12, 15, 14, 30), dto.getDataRozpoczecia());
        assertEquals(90, dto.getCzasTrwaniaMin());
        assertEquals("Aula Główna", dto.getLokalizacja());
        assertEquals(organizerId, dto.getOrganizatorId());
    }

    @Test
    void eventModuleClientStosujeDomyslneWartosciGdyBrakGodzinyICzasuTrwania() {
        LocalDate od = LocalDate.of(2026, 12, 1);
        LocalDate doDaty = LocalDate.of(2026, 12, 31);

        EventResponse response = new EventResponse(
                UUID.randomUUID(),
                "Wydarzenie całodniowe",
                null,
                LocalDate.of(2026, 12, 20),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        EventModuleApi eventApi = mock(EventModuleApi.class);
        when(eventApi.findPublishedEventsBetween(od, doDaty)).thenReturn(List.of(response));

        EventModuleWydarzeniaClient client = new EventModuleWydarzeniaClient(eventApi);
        WydarzenieDTO dto = client.pobierzWydarzenia(od, doDaty, true).get(0);

        assertEquals(LocalDateTime.of(2026, 12, 20, 0, 0), dto.getDataRozpoczecia());
        assertEquals(60, dto.getCzasTrwaniaMin());
    }

    @Test
    void crossModuleClientMapujeRoleOrganizatoraIWyszukujePowiazaneWydarzenia() {
        UUID organizerId = UUID.randomUUID();
        UUID ownEventId = UUID.randomUUID();
        UUID otherEventId = UUID.randomUUID();
        UUID registeredEventId = UUID.randomUUID();

        EventResponse ownEvent = new EventResponse(
                ownEventId, "Własne", null, LocalDate.now(), LocalTime.NOON, 60,
                "Sala 1", null, 50, 10, 40, null, organizerId, null, null, null
        );
        EventResponse otherEvent = new EventResponse(
                otherEventId, "Cudze", null, LocalDate.now(), LocalTime.NOON, 60,
                "Sala 2", null, 50, 10, 40, null, UUID.randomUUID(), null, null, null
        );

        EventModuleApi eventApi = mock(EventModuleApi.class);
        when(eventApi.findPublishedEvents()).thenReturn(List.of(ownEvent, otherEvent));

        UserRegistrationsLookup regLookup = userId -> List.of(registeredEventId);
        CrossModuleUzytkownicyClient client = new CrossModuleUzytkownicyClient(eventApi, regLookup);

        KontekstUzytkownikaDTO kontekst = client.pobierzKontekstUzytkownika(organizerId, Role.ORGANIZER);

        assertEquals(RolaUzytkownika.ORGANIZATOR, kontekst.getRola());
        assertEquals(List.of(ownEventId), kontekst.getOrganizowaneWydarzeniaIds());
        assertEquals(List.of(registeredEventId), kontekst.getZapisaneWydarzeniaIds());
    }

    @Test
    void crossModuleClientDlaUczestnikaNieWyszukujeOrganizowanychWydarzen() {
        UUID participantId = UUID.randomUUID();
        EventModuleApi eventApi = mock(EventModuleApi.class);
        UserRegistrationsLookup regLookup = userId -> List.of();

        CrossModuleUzytkownicyClient client = new CrossModuleUzytkownicyClient(eventApi, regLookup);
        KontekstUzytkownikaDTO kontekst = client.pobierzKontekstUzytkownika(participantId, Role.PARTICIPANT);

        assertEquals(RolaUzytkownika.UCZESTNIK, kontekst.getRola());
        assertTrue(kontekst.getOrganizowaneWydarzeniaIds().isEmpty());
    }
}