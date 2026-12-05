package pl.eduevent.calendar.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public abstract class WidokCzasowy {
    protected LocalDate zakresOd;
    protected LocalDate zakresDo;
    protected List<PozycjaKalendarza> pozycje = new ArrayList<>();

    public abstract List<PozycjaKalendarza> generujPozycje();
}