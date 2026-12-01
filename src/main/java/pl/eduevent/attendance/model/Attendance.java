package pl.eduevent.attendance.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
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
    private final UUID eventID;

    @Column(name = "participant_id", nullable = false, updatable = false)
    private final UUID participantID;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AttendanceStatus status = AttendanceStatus.NIEOZNACZONA;

    @Setter
    @Column(name = "marked_at")
    private LocalDateTime markedAt;

    @Setter
    @Column(name = "marked_by")
    private UUID markedBy;

    public void changeStatus(@NonNull AttendanceStatus status, @NonNull UUID markedBy, @NonNull LocalDateTime markedAt) {
        this.status = status;
        this.markedAt = markedAt;
        this.markedBy = markedBy;
    }
}
