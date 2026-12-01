package pl.eduevent.attendance.dto;

import java.util.UUID;

public record AttendanceList(
        UUID eventID,
        int participantCount,
        int presentCount,
        int absentCount,
        int unmarkedCount,
        float attendancePercentage
) {
}
