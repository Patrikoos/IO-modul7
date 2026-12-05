package pl.eduevent.calendar.integration;

import pl.eduevent.calendar.api.KontekstUzytkownikaDTO;

public interface IUzytkownicyClient {
    KontekstUzytkownikaDTO pobierzKontekstUzytkownika(Long uzytkownikId);
}
