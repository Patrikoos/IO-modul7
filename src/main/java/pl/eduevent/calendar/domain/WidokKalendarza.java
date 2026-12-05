package pl.eduevent.calendar.domain;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WidokKalendarza extends WidokCzasowy {
    private TypWidoku typWidoku;
    private boolean tylkoMoje;

    @Override
    public List<PozycjaKalendarza> generujPozycje() {
        return List.copyOf(pozycje);
    }
}