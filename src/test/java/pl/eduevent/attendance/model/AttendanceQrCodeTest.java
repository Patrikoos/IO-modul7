package pl.eduevent.attendance.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AttendanceQrCodeTest {

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 4, 10, 0, 0);
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 4, 10, 15, 0);

    @Test
    @DisplayName("Kod QR jest ważny ściśle pomiędzy createdAt a expiresAt")
    void isValidAt_insideWindow_returnsTrue() {
        AttendanceQrCode code = new AttendanceQrCode(UUID.randomUUID(), "token-123", CREATED_AT);
        code.setExpiresAt(EXPIRES_AT);

        assertThat(code.isValidAt(CREATED_AT.plusSeconds(1))).isTrue();
        assertThat(code.isValidAt(EXPIRES_AT.minusSeconds(1))).isTrue();
    }

    @Test
    @DisplayName("Kod QR jest nieważny przed createdAt oraz w chwili lub po expiresAt")
    void isValidAt_outsideOrAtBoundaries_returnsFalse() {
        AttendanceQrCode code = new AttendanceQrCode(UUID.randomUUID(), "token-123", CREATED_AT);
        code.setExpiresAt(EXPIRES_AT);

        assertThat(code.isValidAt(CREATED_AT.minusSeconds(1))).isFalse();
        assertThat(code.isValidAt(CREATED_AT)).isFalse();
        assertThat(code.isValidAt(EXPIRES_AT)).isFalse();
        assertThat(code.isValidAt(EXPIRES_AT.plusSeconds(1))).isFalse();
    }
}
