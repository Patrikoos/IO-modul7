package pl.eduevent.attendance.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record GenerateQrCodeRequest(
        @NotNull LocalDateTime expiresAt
) {
}
