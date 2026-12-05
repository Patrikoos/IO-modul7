package pl.eduevent.catalog.model;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Publiczne dane organizatora wydarzenia (bez danych wrażliwych)")
public record OrganizerData(
        @Schema(description = "Identyfikator UUID organizatora")
        UUID id,
        @Schema(description = "Publiczna nazwa organizatora")
        String displayName
){}
