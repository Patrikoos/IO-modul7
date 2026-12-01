package pl.eduevent.attendance.dto;

import pl.eduevent.attendance.model.AttendanceStatus;

import java.util.UUID;

public record AttendanceListEntry(
        UUID participantID,
        String displayName,
        AttendanceStatus status
) {
}
