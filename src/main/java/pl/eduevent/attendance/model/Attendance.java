package pl.eduevent.attendance.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendances")
@RequiredArgsConstructor
@AllArgsConstructor
@NoArgsConstructor(force = true)
@Getter
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "event_id", nullable = false, updatable = false)
    private final UUID eventId;

    @Column(name = "participant_id", nullable = false, updatable = false)
    private final UUID participantId;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AttendanceStatus status = AttendanceStatus.NIEOZNACZONA;

    @Setter
    @Column(name = "marked_at")
    private Instant markedAt;

    @Setter
    @Column(name = "marked_by")
    private UUID markedBy;

    @Setter
    @Column(name = "confirmation_method", length = 32)
    private String confirmationMethod;

    public void changeStatus(@NonNull AttendanceStatus status, @NonNull UUID markedBy, @NonNull Instant time) {
        this.status = status;
        this.markedAt = time;
        this.markedBy = markedBy;
    }
}
