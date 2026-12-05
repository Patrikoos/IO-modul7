package pl.eduevent.calendar.integration;

import pl.eduevent.calendar.api.KontekstUzytkownikaDTO;
import pl.eduevent.users.api.Role;

import java.util.UUID;

public interface IUzytkownicyClient {
    KontekstUzytkownikaDTO pobierzKontekstUzytkownika(UUID uzytkownikId, Role rolaModulu1);
}
