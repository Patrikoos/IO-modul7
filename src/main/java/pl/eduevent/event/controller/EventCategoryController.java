package pl.eduevent.event.controller;

import org.springframework.context.annotation.Profile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.eduevent.event.dto.EventCategoryDto;
import pl.eduevent.event.service.EventService;

import java.util.List;

@RestController
@Profile("!standalone")
@RequestMapping("/api/categories")
@RequiredArgsConstructor
@Tag(name = "Event Categories", description = "Odczyt kategorii wydarzeń")
public class EventCategoryController {

    private final EventService eventService;

    @GetMapping
    @Operation(summary = "Pobierz listę dostępnych kategorii wydarzeń")
    public ResponseEntity<List<EventCategoryDto>> listCategories() {
        return ResponseEntity.ok(eventService.getAllCategories());
    }
}
