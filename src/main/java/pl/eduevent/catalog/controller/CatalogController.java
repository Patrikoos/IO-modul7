package pl.eduevent.catalog.controller;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import pl.eduevent.catalog.model.CatalogEvent;
import pl.eduevent.catalog.model.CatalogQuery;
import pl.eduevent.catalog.service.CatalogService;

@RestController
@Profile("!standalone")
@RequestMapping("/api/catalog/events")
@Tag(name = "Catalog", description = "Moduł 3: Publiczny katalog, wyszukiwanie, filtrowanie i sortowanie wydarzeń")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    @Operation(
            summary = "Wyszukaj, filtruj i sortuj opublikowane wydarzenia",
            description = "Publiczny endpoint dostępny dla gości i zalogowanych użytkowników. "
                    + "Pusta fraza keyword zwraca wszystkie opublikowane wydarzenia. "
                    + "W jednym zapytaniu można zastosować najwyżej jeden filtr (filter.type i filter.value). "
                    + "Wyniki zwracane są w całości bez paginacji."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista opublikowanych wydarzeń spełniających kryteria"),
            @ApiResponse(responseCode = "400", description = "Nieprawidłowy typ lub format wartości filtra")
    })
    public List<CatalogEvent> search(@ParameterObject @ModelAttribute CatalogQuery query) {
        try {
            return catalogService.search(query);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );
        }
    }

    @GetMapping("/{eventId}")
    @Operation(
            summary = "Pobierz szczegóły opublikowanego wydarzenia",
            description = "Zwraca pełne dane opublikowanego wydarzenia wraz z publiczną nazwą organizatora "
                    + "oraz aktualną liczbą wolnych miejsc. Dostępny bez logowania."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Szczegóły opublikowanego wydarzenia"),
            @ApiResponse(responseCode = "404", description = "Wydarzenie nie istnieje lub nie jest opublikowane")
    })
    public CatalogEvent getEventDetails(
            @Parameter(description = "Identyfikator UUID wydarzenia", required = true)
            @PathVariable("eventId") UUID eventId
    ) {
        CatalogEvent event = catalogService.getEventDetails(eventId);

        if (event == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Nie znaleziono opublikowanego wydarzenia"
            );
        }

        return event;
    }
}