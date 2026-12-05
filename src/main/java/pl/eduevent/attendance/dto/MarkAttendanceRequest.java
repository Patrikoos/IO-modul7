package pl.eduevent.attendance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import pl.eduevent.attendance.model.AttendanceStatus;

public record MarkAttendanceRequest(
        @NotNull @Schema(allowableValues = {"OBECNY", "NIEOBECNY"}) AttendanceStatus status
) {
}
