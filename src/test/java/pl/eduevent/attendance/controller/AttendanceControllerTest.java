package pl.eduevent.attendance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.attendance.api.IAttendanceService;
import pl.eduevent.attendance.dto.AttendanceList;
import pl.eduevent.attendance.dto.AttendanceListEntry;
import pl.eduevent.attendance.dto.ParticipationHistoryEntry;
import pl.eduevent.attendance.dto.QrCodeView;
import pl.eduevent.attendance.exception.AttendanceExceptionHandler;
import pl.eduevent.attendance.model.AttendanceStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AttendanceControllerTest {

    private static final UUID EVENT_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID PARTICIPANT_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");

    @Mock
    private IAttendanceService attendanceService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new AttendanceController(attendanceService))
                .setControllerAdvice(new AttendanceExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/attendance/events/{eventId} zwraca listę obecności (200 OK)")
    void getAttendanceList_returns200() throws Exception {
        when(attendanceService.getAttendanceList(EVENT_ID)).thenReturn(List.of(
                new AttendanceListEntry(PARTICIPANT_ID, "Anna Kowalska", AttendanceStatus.OBECNY)
        ));

        mockMvc.perform(get("/api/attendance/events/{eventId}", EVENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].participantId").value(PARTICIPANT_ID.toString()))
                .andExpect(jsonPath("$[0].displayName").value("Anna Kowalska"))
                .andExpect(jsonPath("$[0].status").value("OBECNY"));
    }

    @Test
    @DisplayName("GET /api/attendance/events/{eventId}/summary zwraca statystyki frekwencji (200 OK)")
    void getSummary_returns200() throws Exception {
        when(attendanceService.getSummary(EVENT_ID))
                .thenReturn(new AttendanceList(EVENT_ID, 10, 7, 2, 1, 70.0f));

        mockMvc.perform(get("/api/attendance/events/{eventId}/summary", EVENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(EVENT_ID.toString()))
                .andExpect(jsonPath("$.participantsCount").value(10))
                .andExpect(jsonPath("$.presentCount").value(7))
                .andExpect(jsonPath("$.absentCount").value(2))
                .andExpect(jsonPath("$.unmarkedCount").value(1))
                .andExpect(jsonPath("$.attendancePercentage").value(70.0));
    }

    @Test
    @DisplayName("PUT /api/attendance/events/{eventId}/participants/{participantId} zwraca 204 No Content")
    void markAttendance_validRequest_returns204() throws Exception {
        doNothing().when(attendanceService).markAttendance(EVENT_ID, PARTICIPANT_ID, AttendanceStatus.OBECNY);

        mockMvc.perform(put("/api/attendance/events/{eventId}/participants/{participantId}", EVENT_ID, PARTICIPANT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "OBECNY" }
                                """))
                .andExpect(status().isNoContent());

        verify(attendanceService).markAttendance(EVENT_ID, PARTICIPANT_ID, AttendanceStatus.OBECNY);
    }

    @Test
    @DisplayName("PUT z pustym statusem zwraca 400 Bad Request z fieldErrors.status")
    void markAttendance_nullStatus_returns400Validation() throws Exception {
        mockMvc.perform(put("/api/attendance/events/{eventId}/participants/{participantId}", EVENT_ID, PARTICIPANT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.status").exists());

        verify(attendanceService, never()).markAttendance(any(), any(), any());
    }

    @Test
    @DisplayName("POST /api/attendance/events/{eventId}/qr zwraca 201 Created z danymi kodu QR")
    void generateQrCode_validRequest_returns201() throws Exception {
        LocalDateTime expiresAt = LocalDateTime.of(2026, 12, 10, 12, 0);
        when(attendanceService.generateQrCode(EVENT_ID, expiresAt))
                .thenReturn(new QrCodeView(EVENT_ID, "secret-qr-token", expiresAt));

        mockMvc.perform(post("/api/attendance/events/{eventId}/qr", EVENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "expiresAt": "2026-12-10T12:00:00" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventID").value(EVENT_ID.toString()))
                .andExpect(jsonPath("$.qrContent").value("secret-qr-token"));
    }

    @Test
    @DisplayName("POST /api/attendance/confirm z pustym tokenem zwraca 400 Bad Request")
    void confirmAttendance_blankToken_returns400Validation() throws Exception {
        mockMvc.perform(post("/api/attendance/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "   " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.token").exists());

        verify(attendanceService, never()).confirmAttendance(any());
    }

    @Test
    @DisplayName("POST /api/attendance/confirm z poprawnym tokenem zwraca 204 No Content")
    void confirmAttendance_validToken_returns204() throws Exception {
        doNothing().when(attendanceService).confirmAttendance("secret-qr-token");

        mockMvc.perform(post("/api/attendance/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "secret-qr-token" }
                                """))
                .andExpect(status().isNoContent());

        verify(attendanceService).confirmAttendance("secret-qr-token");
    }

    @Test
    @DisplayName("GET /api/attendance/my zwraca historię uczestnictwa (200 OK)")
    void getOwnHistory_returns200() throws Exception {
        when(attendanceService.getOwnHistory()).thenReturn(List.of(
                new ParticipationHistoryEntry(
                        EVENT_ID,
                        "Warsztaty Spring",
                        LocalDateTime.of(2026, 12, 10, 14, 30),
                        AttendanceStatus.OBECNY
                )
        ));

        mockMvc.perform(get("/api/attendance/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventID").value(EVENT_ID.toString()))
                .andExpect(jsonPath("$[0].eventTitle").value("Warsztaty Spring"))
                .andExpect(jsonPath("$[0].status").value("OBECNY"));
    }

    @Test
    @DisplayName("Wyjątek ResponseStatusException jest mapowany przez AttendanceExceptionHandler na ApiErrorResponse")
    void exceptionHandler_mapsResponseStatusAndInvalidUuid() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Dostęp ma wyłącznie organizator wydarzenia."))
                .when(attendanceService).getSummary(EVENT_ID);

        mockMvc.perform(get("/api/attendance/events/{eventId}/summary", EVENT_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Dostęp ma wyłącznie organizator wydarzenia."));

        mockMvc.perform(get("/api/attendance/events/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
