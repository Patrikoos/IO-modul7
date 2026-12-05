package pl.eduevent.calendar.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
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

@Service
@RequiredArgsConstructor
public class KalendarzService {

    private final IWydarzeniaClient wydarzeniaClient;
    private final IUzytkownicyClient uzytkownicyClient;

    public WidokKalendarza zbudujKalendarz(FiltrKalendarzaDTO filtr) {
        TypWidoku typ = filtr.getTypWidoku() != null ? filtr.getTypWidoku() : TypWidoku.MIESIECZNY;
        LocalDate ref = filtr.getDataOdniesienia() != null ? filtr.getDataOdniesienia() : LocalDate.now();
        LocalDate[] zakres = obliczZakresDat(typ, ref);

        KontekstUzytkownikaDTO kontekst = filtr.getUzytkownikId() != null
                ? uzytkownicyClient.pobierzKontekstUzytkownika(
                filtr.getUzytkownikId(),
                filtr.getRolaModuluUzytkownikow())
                : KontekstUzytkownikaDTO.gosc();

        boolean tylkoPubliczne = kontekst.getRola() == RolaUzytkownika.GOSC
                || kontekst.getRola() == RolaUzytkownika.UCZESTNIK;

        List<WydarzenieDTO> wydarzenia = wydarzeniaClient.pobierzWydarzenia(zakres[0], zakres[1], tylkoPubliczne);
        Set<UUID> zapisane = Set.copyOf(kontekst.getZapisaneWydarzeniaIds());
        Set<UUID> organizowane = Set.copyOf(kontekst.getOrganizowaneWydarzeniaIds());

        List<PozycjaKalendarza> pozycje = wydarzenia.stream()
                .filter(w -> filtrujWidocznoscKalendarza(w, kontekst, zapisane, organizowane, filtr.isTylkoMoje()))
                .map(w -> PozycjaKalendarza.builder()
                        .wydarzenie(w)
                        .czyZapisany(zapisane.contains(w.getId()))
                        .czyOrganizator(organizowane.contains(w.getId()))
                        .build())
                .sorted(Comparator.comparing(p -> p.getWydarzenie().getDataRozpoczecia()))
                .toList();

        // Wykrywanie konfliktów również w widoku kalendarza (dla zalogowanych)
        if (kontekst.getRola() == RolaUzytkownika.UCZESTNIK) {
            List<PozycjaKalendarza> tylkoZapisane = pozycje.stream()
                    .filter(PozycjaKalendarza::isCzyZapisany)
                    .toList();
            oznaczKonflikty(tylkoZapisane, kontekst.getRola());
        } else if (kontekst.getRola() == RolaUzytkownika.ORGANIZATOR
                || kontekst.getRola() == RolaUzytkownika.ADMINISTRATOR) {
            oznaczKonflikty(pozycje, kontekst.getRola());
        }

        WidokKalendarza widok = new WidokKalendarza();
        widok.setTypWidoku(typ);
        widok.setTylkoMoje(filtr.isTylkoMoje());
        widok.setZakresOd(zakres[0]);
        widok.setZakresDo(zakres[1]);
        widok.setPozycje(pozycje);
        return widok;
    }

    public Harmonogram zbudujHarmonogram(UUID uzytkownikId, Role rolaModulu1, LocalDate dataOd, LocalDate dataDo) {
        if (uzytkownikId == null || rolaModulu1 == null) {
            throw new AccessDeniedException("Gość nie ma dostępu do widoku harmonogramu.");
        }

        KontekstUzytkownikaDTO kontekst = uzytkownicyClient.pobierzKontekstUzytkownika(uzytkownikId, rolaModulu1);
        if (kontekst.getRola() == RolaUzytkownika.GOSC) {
            throw new AccessDeniedException("Gość nie ma dostępu do widoku harmonogramu.");
        }

        LocalDate od = dataOd != null ? dataOd : LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate doDaty = dataDo != null ? dataDo : od.plusDays(6);

        boolean tylkoPubliczne = kontekst.getRola() == RolaUzytkownika.UCZESTNIK;
        List<WydarzenieDTO> wydarzenia = wydarzeniaClient.pobierzWydarzenia(od, doDaty, tylkoPubliczne);

        Set<UUID> zapisane = Set.copyOf(kontekst.getZapisaneWydarzeniaIds());
        Set<UUID> organizowane = Set.copyOf(kontekst.getOrganizowaneWydarzeniaIds());

        List<PozycjaKalendarza> pozycje = new ArrayList<>();
        for (WydarzenieDTO w : wydarzenia) {
            boolean pasuje = switch (kontekst.getRola()) {
                case UCZESTNIK -> zapisane.contains(w.getId());
                case ORGANIZATOR -> organizowane.contains(w.getId());
                case ADMINISTRATOR -> true;
                case GOSC -> false;
            };
            if (pasuje) {
                pozycje.add(PozycjaKalendarza.builder()
                        .wydarzenie(w)
                        .czyZapisany(zapisane.contains(w.getId()))
                        .czyOrganizator(organizowane.contains(w.getId()))
                        .build());
            }
        }

        pozycje.sort(Comparator.comparing(p -> p.getWydarzenie().getDataRozpoczecia()));
        int liczbaKonfliktow = oznaczKonflikty(pozycje, kontekst.getRola());

        Harmonogram harmonogram = new Harmonogram();
        harmonogram.setUzytkownikId(uzytkownikId);
        harmonogram.setRola(kontekst.getRola());
        harmonogram.setZakresOd(od);
        harmonogram.setZakresDo(doDaty);
        harmonogram.setPozycje(pozycje);
        harmonogram.setLiczbaKonfliktow(liczbaKonfliktow);
        return harmonogram;
    }

    int oznaczKonflikty(List<PozycjaKalendarza> pozycje, RolaUzytkownika rola) {
        int liczbaKonfliktow = 0;
        boolean sprawdzajMiejsce = (rola == RolaUzytkownika.ORGANIZATOR || rola == RolaUzytkownika.ADMINISTRATOR);

        for (int i = 0; i < pozycje.size(); i++) {
            PozycjaKalendarza a = pozycje.get(i);
            WydarzenieDTO wa = a.getWydarzenie();
            LocalDateTime startA = wa.getDataRozpoczecia();
            LocalDateTime endA = startA.plusMinutes(wa.getCzasTrwaniaMin());

            for (int j = i + 1; j < pozycje.size(); j++) {
                PozycjaKalendarza b = pozycje.get(j);
                WydarzenieDTO wb = b.getWydarzenie();
                LocalDateTime startB = wb.getDataRozpoczecia();
                LocalDateTime endB = startB.plusMinutes(wb.getCzasTrwaniaMin());

                boolean nakladanieCzasu = startA.isBefore(endB) && startB.isBefore(endA);
                if (nakladanieCzasu) {
                    a.setCzyKonfliktTerminu(true);
                    b.setCzyKonfliktTerminu(true);
                    liczbaKonfliktow++;

                    if (sprawdzajMiejsce && czyTaSamaLokalizacja(wa.getLokalizacja(), wb.getLokalizacja())) {
                        a.setCzyKonfliktMiejsca(true);
                        b.setCzyKonfliktMiejsca(true);
                    }
                }
            }
        }
        return liczbaKonfliktow;
    }

    private boolean czyTaSamaLokalizacja(String locA, String locB) {
        if (locA == null || locB == null || locA.isBlank() || locB.isBlank()) {
            return false;
        }
        return locA.trim().equalsIgnoreCase(locB.trim());
    }

    private boolean filtrujWidocznoscKalendarza(
            WydarzenieDTO w,
            KontekstUzytkownikaDTO kontekst,
            Set<UUID> zapisane,
            Set<UUID> organizowane,
            boolean tylkoMoje) {
        if (!tylkoMoje || kontekst.getRola() == RolaUzytkownika.GOSC || kontekst.getRola() == RolaUzytkownika.ADMINISTRATOR) {
            return true;
        }
        if (kontekst.getRola() == RolaUzytkownika.UCZESTNIK) {
            return zapisane.contains(w.getId());
        }
        if (kontekst.getRola() == RolaUzytkownika.ORGANIZATOR) {
            return organizowane.contains(w.getId());
        }
        return true;
    }

    private LocalDate[] obliczZakresDat(TypWidoku typ, LocalDate ref) {
        return switch (typ) {
            case DZIENNY -> new LocalDate[]{ref, ref};
            case TYGODNIOWY -> new LocalDate[]{
                    ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                    ref.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            };
            case MIESIECZNY -> new LocalDate[]{
                    ref.withDayOfMonth(1),
                    ref.with(TemporalAdjusters.lastDayOfMonth())
            };
        };
    }
}