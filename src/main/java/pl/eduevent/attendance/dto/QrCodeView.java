package pl.eduevent.attendance.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record QrCodeView(
        UUID eventID,
        String qrContent,
        LocalDateTime expiresAt
) {
}
