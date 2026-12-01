package pl.eduevent.attendance.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.eduevent.attendance.model.Attendance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRepository extends JpaRepository<Attendance, UUID> {
    Optional<Attendance> findByEventIDAndParticipantID(UUID eventID, UUID participantID);

    List<Attendance> findByEventID(UUID eventID);

    List<Attendance> findByParticipantID(UUID participantID);
}
