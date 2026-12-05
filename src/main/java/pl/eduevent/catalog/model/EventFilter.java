package pl.eduevent.catalog.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Pojedynczy filtr katalogu (typ + wartość)")
public record EventFilter (
        @Schema(description = "Typ filtra: DATE, CATEGORY, ORGANIZER, LOCATION lub AVAILABILITY")
        FilterType type,
        @Schema(description = "Wartość filtra: RRRR-MM-DD (DATE), UUID (CATEGORY/ORGANIZER), nazwa miejsca (LOCATION), AVAILABLE lub FULL (AVAILABILITY)")
        String value
){}
