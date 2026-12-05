package pl.eduevent.catalog.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Parametry wyszukiwania, filtrowania i sortowania katalogu wydarzeń")
public record CatalogQuery (
        @Schema(description = "Fraza wyszukiwania w tytule i opisie wydarzenia (pusta zwraca wszystkie)")
        String keyword,
        @Schema(description = "Opcjonalny pojedynczy filtr (maksymalnie jeden filtr na zapytanie)")
        EventFilter filter,
        @Schema(description = "Kolejność sortowania wyników (domyślnie DATE_ASC)")
        SortOrder sortOrder
){}
