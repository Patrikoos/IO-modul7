package pl.eduevent.calendar.integration;

import pl.eduevent.calendar.api.WydarzenieDTO;

import java.time.LocalDate;
import java.util.List;

public interface IWydarzeniaClient {
    List<WydarzenieDTO> pobierzWydarzenia(LocalDate dataOd, LocalDate dataDo, boolean tylkoPubliczne);
}
