package pl.eduevent.attendance.model;

import jakarta.persistence.*;
import lombok.*;
import org.jspecify.annotations.NonNull;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "attendances_qr_code")
@RequiredArgsConstructor
@AllArgsConstructor
@NoArgsConstructor(force = true)
@Getter
public class AttendanceQrCode {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;
    @Column(name = "event_id", nullable = false, updatable = false)
    private final UUID eventID;
    @Column(name = "token", nullable = false, updatable = false)
    private final String token;

    @Column(name = "created_at", nullable = false)
    private final LocalDateTime createdAt;
    @Setter
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    public boolean isValidAt(@NonNull LocalDateTime time) {
        return time.isBefore(expiresAt) && time.isAfter(createdAt);
    }
}
