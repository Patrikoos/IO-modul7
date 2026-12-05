package pl.eduevent.attendance.api;

import pl.eduevent.attendance.dto.AttendanceList;
import pl.eduevent.attendance.dto.AttendanceListEntry;
import pl.eduevent.attendance.dto.ParticipationHistoryEntry;
import pl.eduevent.attendance.dto.QrCodeView;
import pl.eduevent.attendance.model.AttendanceStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface IAttendanceService {
    List<AttendanceListEntry> getAttendanceList(UUID eventId);

    void markAttendance(UUID eventId, UUID participantId, AttendanceStatus status);

    QrCodeView generateQrCode(UUID eventId, LocalDateTime expiresAt);

    void confirmAttendance(String token);

    AttendanceList getSummary(UUID eventId);

    List<ParticipationHistoryEntry> getOwnHistory();
}
