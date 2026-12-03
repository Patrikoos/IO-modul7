package pl.eduevent.event.controller;

import org.springframework.context.annotation.Profile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pl.eduevent.event.dto.EventCreateRequest;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.event.dto.EventUpdateRequest;
import pl.eduevent.event.dto.PublicEventResponse;
import pl.eduevent.event.service.EventService;
import pl.eduevent.event.service.PublicEventCatalog;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@Profile("!standalone")
@RequestMapping("/api/events")
@Tag(name = "Events", description = "Moduł 2: Zarządzanie cyklem życia wydarzeń")
public class EventController {

    private final EventService eventService;
    private final PublicEventCatalog catalog;

    public EventController(EventService eventService, PublicEventCatalog catalog) {
        this.eventService = eventService;
        this.catalog = catalog;
    }

    @GetMapping
    @Operation(summary = "Pobierz publiczny katalog opublikowanych wydarzeń")
    public List<PublicEventResponse> listPublished() {
        return catalog.listPublished();
    }

    @PostMapping
    @Operation(summary = "Utwórz nowe wydarzenie (domyślnie DRAFT lub od razu PUBLISHED)")
    public ResponseEntity<EventResponse> create(@Valid @RequestBody EventCreateRequest body) {
        EventResponse created = eventService.createEvent(body);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/my")
    @Operation(summary = "Pobierz wszystkie wydarzenia zalogowanego organizatora")
    public List<EventResponse> listOrganizerEvents() {
        return eventService.getMyEvents();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Pobierz szczegóły wybranego wydarzenia")
    public EventResponse findById(@PathVariable UUID id) {
        return eventService.getEventById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Zaktualizuj dane wydarzenia")
    public EventResponse update(@PathVariable UUID id, @Valid @RequestBody EventUpdateRequest body) {
        return eventService.updateEvent(id, body);
    }

    @PatchMapping("/{id}/publish")
    @Operation(summary = "Opublikuj wydarzenie (przejście DRAFT -> PUBLISHED)")
    public EventResponse publish(@PathVariable UUID id) {
        return eventService.publishEvent(id);
    }

    @PatchMapping("/{id}/archive")
    @Operation(summary = "Zarchiwizuj wydarzenie (przejście PUBLISHED -> ARCHIVED)")
    public EventResponse archive(@PathVariable UUID id) {
        return eventService.archiveEvent(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Usuń wydarzenie")
    public void remove(@PathVariable UUID id) {
        eventService.deleteEvent(id);
    }
}
