package pl.eduevent.catalog.model;

import java.time.LocalDateTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dane opublikowanego wydarzenia pobrane z Modułu 2")
public record EventData(
        @Schema(description = "Identyfikator UUID wydarzenia")
        UUID id,
        @Schema(description = "Tytuł wydarzenia")
        String title,
        @Schema(description = "Opis wydarzenia")
        String description,
        @Schema(description = "Data i godzina rozpoczęcia wydarzenia (ISO-8601)")
        LocalDateTime startTime,
        @Schema(description = "Czas trwania wydarzenia w minutach")
        Integer durationMinutes,
        @Schema(description = "Lokalizacja wydarzenia")
        String location,
        @Schema(description = "Identyfikator UUID kategorii")
        UUID categoryId,
        @Schema(description = "Nazwa kategorii wydarzenia")
        String categoryName,
        @Schema(description = "Identyfikator UUID organizatora")
        UUID organizerId,
        @Schema(description = "Prowadzący wydarzenie")
        String speaker,
        @Schema(description = "Status wydarzenia (w katalogu wyłącznie PUBLISHED)")
        String status
) {}