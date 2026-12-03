package pl.eduevent.attendance.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.eduevent.attendance.api.IAttendanceService;
import pl.eduevent.attendance.dto.AttendanceList;
import pl.eduevent.attendance.dto.AttendanceListEntry;
import pl.eduevent.attendance.dto.MarkAttendanceRequest;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
@Tag(name = "Attendance", description = "Moduł 6: Obecność, frekwencja i potwierdzanie udziału")
public class AttendanceController {

    private final IAttendanceService attendanceService;

    @GetMapping("/events/{eventId}")
    public List<AttendanceListEntry> getAttendanceList(@PathVariable UUID eventId) {
        return attendanceService.getAttendanceList(eventId);
    }

    @GetMapping("/events/{eventId}/summary")
    public AttendanceList getSummary(@PathVariable UUID eventId) {
        return attendanceService.getSummary(eventId);
    }

    @PutMapping("/events/{eventId}/participants/{participantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAttendance(
            @PathVariable UUID eventId,
            @PathVariable UUID participantId,
            @Valid @RequestBody MarkAttendanceRequest request
    ) {
        attendanceService.markAttendance(eventId, participantId, request.status());
    }
}
