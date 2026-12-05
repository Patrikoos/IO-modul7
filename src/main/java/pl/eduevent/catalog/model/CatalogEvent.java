package pl.eduevent.catalog.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Widok wydarzenia prezentowany w katalogu (połączenie danych z Modułów 2, 1 i 4)")
public record CatalogEvent (
        @Schema(description = "Podstawowe i szczegółowe dane opublikowanego wydarzenia z Modułu 2")
        EventData event,
        @Schema(description = "Publiczne dane organizatora z Modułu 1 (wyłącznie identyfikator i nazwa)")
        OrganizerData organizer,
        @Schema(description = "Aktualna liczba wolnych miejsc z Modułu 4")
        int availableSeats
){}