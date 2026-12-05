package pl.eduevent.attendance.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.eduevent.attendance.api.IAttendanceService;
import pl.eduevent.attendance.dto.AttendanceList;
import pl.eduevent.attendance.dto.AttendanceListEntry;
import pl.eduevent.attendance.dto.ConfirmAttendanceRequest;
import pl.eduevent.attendance.dto.GenerateQrCodeRequest;
import pl.eduevent.attendance.dto.MarkAttendanceRequest;
import pl.eduevent.attendance.dto.ParticipationHistoryEntry;
import pl.eduevent.attendance.dto.QrCodeView;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
@Tag(name = "Attendance", description = "Moduł 6: Obecność, frekwencja i potwierdzanie udziału")
public class AttendanceController {

    private final IAttendanceService attendanceService;

    @GetMapping("/events/{eventId}")
    @Operation(summary = "Pobierz listę obecności uczestników z listy głównej wydarzenia")
    public List<AttendanceListEntry> getAttendanceList(@PathVariable UUID eventId) {
        return attendanceService.getAttendanceList(eventId);
    }

    @GetMapping("/events/{eventId}/summary")
    @Operation(summary = "Pobierz podsumowanie frekwencji dla wydarzenia")
    public AttendanceList getSummary(@PathVariable UUID eventId) {
        return attendanceService.getSummary(eventId);
    }

    @PutMapping("/events/{eventId}/participants/{participantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ręcznie oznacz lub zmień status obecności uczestnika")
    public void markAttendance(
            @PathVariable UUID eventId,
            @PathVariable UUID participantId,
            @Valid @RequestBody MarkAttendanceRequest request
    ) {
        attendanceService.markAttendance(eventId, participantId, request.status());
    }

    @PostMapping("/events/{eventId}/qr")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Wygeneruj kod QR do potwierdzania obecności na wydarzeniu")
    public QrCodeView generateQrCode(
            @PathVariable UUID eventId,
            @Valid @RequestBody GenerateQrCodeRequest request
    ) {
        return attendanceService.generateQrCode(eventId, request.expiresAt());
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Potwierdź własną obecność za pomocą tokenu z kodu QR")
    public void confirmAttendance(@Valid @RequestBody ConfirmAttendanceRequest request) {
        attendanceService.confirmAttendance(request.token());
    }

    @GetMapping("/my")
    @Operation(summary = "Pobierz własną historię obecności na wydarzeniach")
    public List<ParticipationHistoryEntry> getOwnHistory() {
        return attendanceService.getOwnHistory();
    }
}
