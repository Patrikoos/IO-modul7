package pl.eduevent.attendance.dto;

import jakarta.validation.constraints.NotBlank;

public record ConfirmAttendanceRequest(
        @NotBlank String token
) {
}
