package pl.eduevent.attendance.dto;

import java.util.UUID;

public record AttendanceList(
        UUID eventId,
        int participantsCount,
        int presentCount,
        int absentCount,
        int unmarkedCount,
        Float attendancePercentage
) {
}
