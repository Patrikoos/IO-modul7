package pl.eduevent.attendance.dto;

import pl.eduevent.attendance.model.AttendanceStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record ParticipationHistoryEntry(
        UUID eventID,
        String eventTitle,
        LocalDateTime eventDate,
        AttendanceStatus status
) {
}
