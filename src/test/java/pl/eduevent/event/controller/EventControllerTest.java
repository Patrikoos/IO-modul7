package pl.eduevent.event.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.eduevent.event.dto.EventCategoryDto;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.event.exception.EventAccessDeniedException;
import pl.eduevent.event.exception.EventExceptionHandler;
import pl.eduevent.event.exception.EventNotFoundException;
import pl.eduevent.event.exception.InvalidEventStateException;
import pl.eduevent.event.model.EventStatus;
import pl.eduevent.event.service.EventService;
import pl.eduevent.event.service.PublicEventCatalog;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class EventControllerTest {

    private static final UUID EVENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORGANIZER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID CATEGORY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private EventService eventService;
    @Mock
    private PublicEventCatalog catalog;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new EventController(eventService, catalog),
                        new EventCategoryController(eventService)
                )
                .setControllerAdvice(new EventExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/events zwraca 201 Created z nagłówkiem Location")
    void createEvent_validRequest_returns201() throws Exception {
        when(eventService.createEvent(any())).thenReturn(sampleResponse(EventStatus.DRAFT));

        String json = """
                {
                  "title": "Wykład Java 25",
                  "description": "Nowości w Javie",
                  "date": "2026-12-15",
                  "time": "14:00:00",
                  "durationMinutes": 90,
                  "location": "Aula A1",
                  "speaker": "dr Kowalski",
                  "capacity": 100,
                  "categoryId": "22222222-2222-2222-2222-222222222222",
                  "publishImmediately": false
                }
                """;

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/events/" + EVENT_ID)))
                .andExpect(jsonPath("$.id").value(EVENT_ID.toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    @DisplayName("POST /api/events zwraca 400 z fieldErrors przy błędach walidacji @Valid")
    void createEvent_invalidRequest_returns400WithFieldErrors() throws Exception {
        String invalidJson = """
                {
                  "title": "",
                  "date": null,
                  "time": null,
                  "location": "",
                  "capacity": 0,
                  "categoryId": null,
                  "publishImmediately": false
                }
                """;

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.capacity").exists());
    }

    @Test
    @DisplayName("POST /api/events zwraca 400 przy niepoprawnym formacie JSON (HttpMessageNotReadableException)")
    void createEvent_malformedJson_returns400() throws Exception {
        String brokenJson = """
                {
                  "title": "Test",
                  "date": "nie-jest-data"
                }
                """;

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(brokenJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET /api/events/{id} zwraca 404 gdy wydarzenie nie istnieje")
    void getEventById_notFound_returns404() throws Exception {
        when(eventService.getEventById(EVENT_ID)).thenThrow(new EventNotFoundException(EVENT_ID));

        mockMvc.perform(get("/api/events/{id}", EVENT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("GET /api/events/{id} zwraca 400 przy niepoprawnym UUID")
    void getEventById_invalidUuid_returns400() throws Exception {
        mockMvc.perform(get("/api/events/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET /api/events/my zwraca 403 przy braku uprawnień")
    void listOrganizerEvents_forbidden_returns403() throws Exception {
        when(eventService.getMyEvents()).thenThrow(new EventAccessDeniedException("Brak uprawnień"));

        mockMvc.perform(get("/api/events/my"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("PUT /api/events/{id} zwraca 200 po poprawnej aktualizacji")
    void updateEvent_valid_returns200() throws Exception {
        when(eventService.updateEvent(eq(EVENT_ID), any())).thenReturn(sampleResponse(EventStatus.PUBLISHED));

        String json = """
                {
                  "title": "Wykład Java 25",
                  "description": "Aktualizacja",
                  "date": "2026-12-15",
                  "time": "14:00:00",
                  "durationMinutes": 90,
                  "location": "Aula B2",
                  "speaker": "dr Kowalski",
                  "capacity": 100,
                  "categoryId": "22222222-2222-2222-2222-222222222222"
                }
                """;

        mockMvc.perform(put("/api/events/{id}", EVENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    @DisplayName("PATCH /api/events/{id}/publish zwraca 409 przy błędnym przejściu statusu")
    void publishEvent_invalidState_returns409() throws Exception {
        when(eventService.publishEvent(EVENT_ID))
                .thenThrow(new InvalidEventStateException("Nie można opublikować"));

        mockMvc.perform(patch("/api/events/{id}/publish", EVENT_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("PATCH /api/events/{id}/archive zwraca 200 ze statusem ARCHIVED")
    void archiveEvent_valid_returns200() throws Exception {
        when(eventService.archiveEvent(EVENT_ID)).thenReturn(sampleResponse(EventStatus.ARCHIVED));

        mockMvc.perform(patch("/api/events/{id}/archive", EVENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    @DisplayName("DELETE /api/events/{id} zwraca 204 No Content")
    void deleteEvent_valid_returns204() throws Exception {
        doNothing().when(eventService).deleteEvent(EVENT_ID);

        mockMvc.perform(delete("/api/events/{id}", EVENT_ID))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /api/events/{id} zwraca 409 dla zarchiwizowanego wydarzenia")
    void deleteEvent_archived_returns409() throws Exception {
        doThrow(new InvalidEventStateException("Nie można usunąć zarchiwizowanego wydarzenia."))
                .when(eventService).deleteEvent(EVENT_ID);

        mockMvc.perform(delete("/api/events/{id}", EVENT_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("GET /api/categories zwraca listę kategorii")
    void listCategories_returns200() throws Exception {
        when(eventService.getAllCategories()).thenReturn(List.of(
                new EventCategoryDto(CATEGORY_ID, "Wykład", "Otwarte wykłady")
        ));

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Wykład"));
    }

    private EventResponse sampleResponse(EventStatus status) {
        return new EventResponse(
                EVENT_ID,
                "Wykład Java 25",
                "Nowości w Javie",
                LocalDate.of(2026, 12, 15),
                LocalTime.of(14, 0),
                90,
                "Aula A1",
                "dr Kowalski",
                100,
                0,
                100,
                status,
                ORGANIZER_ID,
                new EventCategoryDto(CATEGORY_ID, "Wykład", "Otwarte wykłady"),
                Instant.parse("2026-12-01T10:00:00Z"),
                Instant.parse("2026-12-01T10:00:00Z")
        );
    }
}
