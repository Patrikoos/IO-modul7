package pl.eduevent.calendar.domain;

import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Harmonogram extends WidokCzasowy {
    private UUID uzytkownikId;
    private RolaUzytkownika rola;
    private int liczbaKonfliktow;

    @Override
    public List<PozycjaKalendarza> generujPozycje() {
        return List.copyOf(pozycje);
    }
}