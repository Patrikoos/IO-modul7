package pl.eduevent.calendar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import pl.eduevent.calendar.api.FiltrKalendarzaDTO;
import pl.eduevent.calendar.api.KontekstUzytkownikaDTO;
import pl.eduevent.calendar.api.WydarzenieDTO;
import pl.eduevent.calendar.domain.Harmonogram;
import pl.eduevent.calendar.domain.PozycjaKalendarza;
import pl.eduevent.calendar.domain.RolaUzytkownika;
import pl.eduevent.calendar.domain.TypWidoku;
import pl.eduevent.calendar.domain.WidokKalendarza;
import pl.eduevent.calendar.integration.IUzytkownicyClient;
import pl.eduevent.calendar.integration.IWydarzeniaClient;
import pl.eduevent.users.api.Role;

@ExtendWith(MockitoExtension.class)
class KalendarzServiceTest {

    @Mock
    private IWydarzeniaClient wydarzeniaClient;

    @Mock
    private IUzytkownicyClient uzytkownicyClient;

    private KalendarzService kalendarzService;

    @BeforeEach
    void setUp() {
        kalendarzService = new KalendarzService(wydarzeniaClient, uzytkownicyClient);
    }

    @Test
    void zbudujKalendarzDlaGosciaWymuszaTylkoPubliczneIIgnorujeTylkoMoje() {
        LocalDate ref = LocalDate.of(2026, 12, 10);
        WydarzenieDTO w1 = utworzWydarzenie(UUID.randomUUID(), "Wykład otwarty", LocalDateTime.of(2026, 12, 10, 10, 0), 60, "Aula A");
        WydarzenieDTO w2 = utworzWydarzenie(UUID.randomUUID(), "Warsztat", LocalDateTime.of(2026, 12, 10, 10, 30), 60, "Aula A");

        when(wydarzeniaClient.pobierzWydarzenia(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), true))
                .thenReturn(List.of(w1, w2));

        FiltrKalendarzaDTO filtr = new FiltrKalendarzaDTO();
        filtr.setTypWidoku(TypWidoku.MIESIECZNY);
        filtr.setDataOdniesienia(ref);
        filtr.setTylkoMoje(true);
        filtr.setUzytkownikId(null);

        WidokKalendarza wynik = kalendarzService.zbudujKalendarz(filtr);

        assertEquals(2, wynik.getPozycje().size());
        assertFalse(wynik.getPozycje().get(0).isCzyKonfliktTerminu());
        assertFalse(wynik.getPozycje().get(0).isCzyKonfliktMiejsca());
        verifyNoInteractions(uzytkownicyClient);
    }

    @Test
    void zbudujKalendarzObliczaZakresTygodniowyOdPoniedzialkuDoNiedzieli() {
        // 2026-12-09 to środa -> poniedziałek 2026-12-07, niedziela 2026-12-13
        LocalDate sroda = LocalDate.of(2026, 12, 9);
        LocalDate poniedzialek = LocalDate.of(2026, 12, 7);
        LocalDate niedziela = LocalDate.of(2026, 12, 13);

        when(wydarzeniaClient.pobierzWydarzenia(poniedzialek, niedziela, true)).thenReturn(List.of());

        FiltrKalendarzaDTO filtr = new FiltrKalendarzaDTO();
        filtr.setTypWidoku(TypWidoku.TYGODNIOWY);
        filtr.setDataOdniesienia(sroda);

        WidokKalendarza wynik = kalendarzService.zbudujKalendarz(filtr);

        assertEquals(poniedzialek, wynik.getZakresOd());
        assertEquals(niedziela, wynik.getZakresDo());
        verify(wydarzeniaClient).pobierzWydarzenia(poniedzialek, niedziela, true);
    }

    @Test
    void zbudujKalendarzDlaUczestnikaFiltrujeTylkoMojeIOznaczaZapisane() {
        UUID userId = UUID.randomUUID();
        UUID zapisaneId = UUID.randomUUID();
        UUID inneId = UUID.randomUUID();
        LocalDate dzien = LocalDate.of(2026, 12, 12);

        KontekstUzytkownikaDTO kontekst = new KontekstUzytkownikaDTO();
        kontekst.setUzytkownikId(userId);
        kontekst.setRola(RolaUzytkownika.UCZESTNIK);
        kontekst.setZapisaneWydarzeniaIds(List.of(zapisaneId));

        WydarzenieDTO wZapisane = utworzWydarzenie(zapisaneId, "Moje szkolenie", LocalDateTime.of(2026, 12, 12, 12, 0), 90, "Sala 1");
        WydarzenieDTO wInne = utworzWydarzenie(inneId, "Inny wykład", LocalDateTime.of(2026, 12, 12, 14, 0), 60, "Sala 2");

        when(uzytkownicyClient.pobierzKontekstUzytkownika(userId, Role.PARTICIPANT)).thenReturn(kontekst);
        when(wydarzeniaClient.pobierzWydarzenia(dzien, dzien, true)).thenReturn(List.of(wZapisane, wInne));

        FiltrKalendarzaDTO filtr = new FiltrKalendarzaDTO();
        filtr.setTypWidoku(TypWidoku.DZIENNY);
        filtr.setDataOdniesienia(dzien);
        filtr.setUzytkownikId(userId);
        filtr.setRolaModuluUzytkownikow(Role.PARTICIPANT);
        filtr.setTylkoMoje(true);

        WidokKalendarza wynik = kalendarzService.zbudujKalendarz(filtr);

        assertEquals(1, wynik.getPozycje().size());
        assertEquals(zapisaneId, wynik.getPozycje().get(0).getWydarzenie().getId());
        assertTrue(wynik.getPozycje().get(0).isCzyZapisany());
        assertFalse(wynik.getPozycje().get(0).isCzyOrganizator());
    }

    @Test
    void zbudujHarmonogramBlokujeDostepDlaGoscia() {
        LocalDate od = LocalDate.of(2026, 12, 7);
        LocalDate doDaty = LocalDate.of(2026, 12, 13);

        assertThrows(
                AccessDeniedException.class,
                () -> kalendarzService.zbudujHarmonogram(null, null, od, doDaty)
        );
        verifyNoInteractions(wydarzeniaClient);
    }

    @Test
    void zbudujHarmonogramDlaUczestnikaWykrywaKonfliktCzasuBezKonfliktuMiejsca() {
        UUID userId = UUID.randomUUID();
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        UUID niezapisaneId = UUID.randomUUID();
        LocalDate od = LocalDate.of(2026, 12, 7);
        LocalDate doDaty = LocalDate.of(2026, 12, 13);

        KontekstUzytkownikaDTO kontekst = new KontekstUzytkownikaDTO();
        kontekst.setUzytkownikId(userId);
        kontekst.setRola(RolaUzytkownika.UCZESTNIK);
        kontekst.setZapisaneWydarzeniaIds(List.of(id1, id2));

        WydarzenieDTO w1 = utworzWydarzenie(id1, "Seminarium A", LocalDateTime.of(2026, 12, 8, 10, 0), 90, "Aula A1");
        WydarzenieDTO w2 = utworzWydarzenie(id2, "Seminarium B", LocalDateTime.of(2026, 12, 8, 11, 0), 60, "Aula A1");
        WydarzenieDTO w3 = utworzWydarzenie(niezapisaneId, "Obce wydarzenie", LocalDateTime.of(2026, 12, 8, 10, 0), 60, "Aula A1");

        when(uzytkownicyClient.pobierzKontekstUzytkownika(userId, Role.PARTICIPANT)).thenReturn(kontekst);
        when(wydarzeniaClient.pobierzWydarzenia(od, doDaty, true)).thenReturn(List.of(w1, w2, w3));

        Harmonogram harmonogram = kalendarzService.zbudujHarmonogram(userId, Role.PARTICIPANT, od, doDaty);

        assertEquals(2, harmonogram.getPozycje().size());
        assertEquals(1, harmonogram.getLiczbaKonfliktow());
        for (PozycjaKalendarza p : harmonogram.getPozycje()) {
            assertTrue(p.isCzyKonfliktTerminu());
            assertFalse(p.isCzyKonfliktMiejsca(), "Uczestnik nie powinien widzieć konfliktów lokalizacji");
        }
    }

    @Test
    void zbudujHarmonogramDlaOrganizatoraWykrywaKonfliktCzasuIMiejsca() {
        UUID organizerId = UUID.randomUUID();
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        UUID id3 = UUID.randomUUID();
        LocalDate od = LocalDate.of(2026, 12, 7);
        LocalDate doDaty = LocalDate.of(2026, 12, 13);

        KontekstUzytkownikaDTO kontekst = new KontekstUzytkownikaDTO();
        kontekst.setUzytkownikId(organizerId);
        kontekst.setRola(RolaUzytkownika.ORGANIZATOR);
        kontekst.setOrganizowaneWydarzeniaIds(List.of(id1, id2, id3));

        // w1 i w2 nakładają się czasowo i mają tę samą salę (wielkość liter i spacje ignorowane)
        WydarzenieDTO w1 = utworzWydarzenie(id1, "Wykład 1", LocalDateTime.of(2026, 12, 9, 10, 0), 60, "Aula A1");
        WydarzenieDTO w2 = utworzWydarzenie(id2, "Wykład 2", LocalDateTime.of(2026, 12, 9, 10, 30), 60, " aula a1 ");
        // w3 zaczyna się dokładnie o 11:30 (styk z końcem w2) -> brak konfliktu
        WydarzenieDTO w3 = utworzWydarzenie(id3, "Wykład 3", LocalDateTime.of(2026, 12, 9, 11, 30), 45, "Aula A1");

        when(uzytkownicyClient.pobierzKontekstUzytkownika(organizerId, Role.ORGANIZER)).thenReturn(kontekst);
        when(wydarzeniaClient.pobierzWydarzenia(od, doDaty, false)).thenReturn(List.of(w1, w2, w3));

        Harmonogram harmonogram = kalendarzService.zbudujHarmonogram(organizerId, Role.ORGANIZER, od, doDaty);

        assertEquals(3, harmonogram.getPozycje().size());
        assertEquals(1, harmonogram.getLiczbaKonfliktow());

        PozycjaKalendarza p1 = harmonogram.getPozycje().get(0);
        PozycjaKalendarza p2 = harmonogram.getPozycje().get(1);
        PozycjaKalendarza p3 = harmonogram.getPozycje().get(2);

        assertTrue(p1.isCzyKonfliktTerminu());
        assertTrue(p1.isCzyKonfliktMiejsca());
        assertTrue(p2.isCzyKonfliktTerminu());
        assertTrue(p2.isCzyKonfliktMiejsca());
        assertFalse(p3.isCzyKonfliktTerminu());
        assertFalse(p3.isCzyKonfliktMiejsca());
    }

    @Test
    void zbudujHarmonogramDlaAdministratoraPobieraWszystkieWydarzenia() {
        UUID adminId = UUID.randomUUID();
        LocalDate od = LocalDate.of(2026, 12, 7);
        LocalDate doDaty = LocalDate.of(2026, 12, 13);

        KontekstUzytkownikaDTO kontekst = new KontekstUzytkownikaDTO();
        kontekst.setUzytkownikId(adminId);
        kontekst.setRola(RolaUzytkownika.ADMINISTRATOR);

        WydarzenieDTO w1 = utworzWydarzenie(UUID.randomUUID(), "Dowolne 1", LocalDateTime.of(2026, 12, 10, 9, 0), 60, "Sala 10");
        WydarzenieDTO w2 = utworzWydarzenie(UUID.randomUUID(), "Dowolne 2", LocalDateTime.of(2026, 12, 10, 9, 15), 60, "Sala 20");

        when(uzytkownicyClient.pobierzKontekstUzytkownika(adminId, Role.ADMIN)).thenReturn(kontekst);
        when(wydarzeniaClient.pobierzWydarzenia(eq(od), eq(doDaty), eq(false))).thenReturn(List.of(w1, w2));

        Harmonogram harmonogram = kalendarzService.zbudujHarmonogram(adminId, Role.ADMIN, od, doDaty);

        assertEquals(2, harmonogram.getPozycje().size());
        assertEquals(1, harmonogram.getLiczbaKonfliktow());
        assertTrue(harmonogram.getPozycje().get(0).isCzyKonfliktTerminu());
        assertFalse(harmonogram.getPozycje().get(0).isCzyKonfliktMiejsca());
    }

    private WydarzenieDTO utworzWydarzenie(UUID id, String tytul, LocalDateTime start, int czasMin, String lokalizacja) {
        WydarzenieDTO dto = new WydarzenieDTO();
        dto.setId(id);
        dto.setTytul(tytul);
        dto.setDataRozpoczecia(start);
        dto.setCzasTrwaniaMin(czasMin);
        dto.setLokalizacja(lokalizacja);
        dto.setStatus("PUBLISHED");
        return dto;
    }
}