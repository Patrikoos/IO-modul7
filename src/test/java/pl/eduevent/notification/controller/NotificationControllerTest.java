package pl.eduevent.notification.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.notification.api.INotificationService;
import pl.eduevent.notification.dto.NotificationDto;
import pl.eduevent.notification.exception.NotificationExceptionHandler;
import pl.eduevent.notification.model.NotificationType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    private static final UUID USER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID EVENT_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID NOTIFICATION_ID = UUID.fromString("30000000-0000-0000-0000-000000000001");

    @Mock
    private INotificationService notificationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new NotificationController(notificationService))
                .setControllerAdvice(new NotificationExceptionHandler())
                .build();
    }

    private static NotificationDto dto(boolean read) {
        return new NotificationDto(NOTIFICATION_ID, USER_ID, EVENT_ID, NotificationType.EVENT_REMINDER,
                "Przypomnienie: Warsztaty", "Treść", read, Instant.parse("2026-12-05T10:00:00Z"));
    }

    @Test
    @DisplayName("GET /api/notifications/my zwraca historię powiadomień (200 OK)")
    void getMyNotifications_returns200() throws Exception {
        when(notificationService.getMyNotifications()).thenReturn(List.of(dto(false)));

        mockMvc.perform(get("/api/notifications/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(NOTIFICATION_ID.toString()))
                .andExpect(jsonPath("$[0].type").value("EVENT_REMINDER"))
                .andExpect(jsonPath("$[0].read").value(false));
    }

    @Test
    @DisplayName("GET /api/notifications/my/unread-count zwraca liczbę nieprzeczytanych")
    void getUnreadCount_returnsCount() throws Exception {
        when(notificationService.countMyUnread()).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/my/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3));
    }

    @Test
    @DisplayName("PATCH /api/notifications/{id}/read oznacza powiadomienie jako przeczytane")
    void markAsRead_returns200() throws Exception {
        when(notificationService.markAsRead(NOTIFICATION_ID)).thenReturn(dto(true));

        mockMvc.perform(patch("/api/notifications/{id}/read", NOTIFICATION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
    }

    @Test
    @DisplayName("PATCH /api/notifications/{id}/read dla cudzego powiadomienia zwraca 404")
    void markAsRead_notFound_returns404() throws Exception {
        when(notificationService.markAsRead(NOTIFICATION_ID))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono powiadomienia."));

        mockMvc.perform(patch("/api/notifications/{id}/read", NOTIFICATION_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Nie znaleziono powiadomienia."));
    }

    @Test
    @DisplayName("PATCH /api/notifications/{id}/read z błędnym UUID zwraca 400")
    void markAsRead_invalidId_returns400() throws Exception {
        mockMvc.perform(patch("/api/notifications/{id}/read", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PATCH /api/notifications/my/read-all zwraca liczbę oznaczonych")
    void markAllAsRead_returnsUpdatedCount() throws Exception {
        when(notificationService.markAllAsRead()).thenReturn(2);

        mockMvc.perform(patch("/api/notifications/my/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(2));
    }
}
