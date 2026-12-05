package pl.eduevent.calendar.integration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.eduevent.calendar.api.WydarzenieDTO;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;

@Component
@RequiredArgsConstructor
public class EventModuleWydarzeniaClient implements IWydarzeniaClient {

    private final EventModuleApi eventModuleApi;

    @Override
    public List<WydarzenieDTO> pobierzWydarzenia(LocalDate dataOd, LocalDate dataDo, boolean tylkoPubliczne) {
        // EventModuleApi udostępnia obecnie wydarzenia opublikowane w zadanym przedziale dat.
        // Gdy EventModuleApi zostanie rozszerzone o findAllEventsBetween(dataOd, dataDo),
        // tutaj należy rozgałęzić wywołanie na podstawie flagi tylkoPubliczne.
        List<EventResponse> events = eventModuleApi.findPublishedEventsBetween(dataOd, dataDo);

        return events.stream()
                .map(this::mapToWydarzenieDto)
                .toList();
    }

    private WydarzenieDTO mapToWydarzenieDto(EventResponse event) {
        LocalTime startTime = event.time() != null ? event.time() : LocalTime.MIDNIGHT;
        LocalDateTime start = event.date() != null
                ? LocalDateTime.of(event.date(), startTime)
                : null;

        int durationMin = (event.durationMinutes() != null && event.durationMinutes() > 0)
                ? event.durationMinutes()
                : 60;

        WydarzenieDTO dto = new WydarzenieDTO();
        dto.setId(event.id());
        dto.setTytul(event.title());
        dto.setKrotkiOpis(event.description());
        dto.setDataRozpoczecia(start);
        dto.setCzasTrwaniaMin(durationMin);
        dto.setLokalizacja(event.location());
        dto.setStatus(event.status() != null ? event.status().name() : "PUBLISHED");
        dto.setOrganizatorId(event.organizerId());
        return dto;
    }
}