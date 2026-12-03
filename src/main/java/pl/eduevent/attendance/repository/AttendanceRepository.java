package pl.eduevent.attendance.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.eduevent.attendance.model.Attendance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRepository extends JpaRepository<Attendance, UUID> {
    @Query("""
            SELECT attendance 
            FROM Attendance attendance
            WHERE attendance.eventId = :eventId and attendance.participantId = :participantId
            """)
    Optional<Attendance> findByEventAndParticipant(
            @Param("eventId") UUID eventId,
            @Param("participantId") UUID participantId
    );

    List<Attendance> findByEventId(UUID eventId);

    List<Attendance> findByParticipantId(UUID participantId);
}
