package pl.eduevent.attendance.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.attendance.dto.AttendanceList;
import pl.eduevent.attendance.dto.AttendanceListEntry;
import pl.eduevent.attendance.dto.ParticipationHistoryEntry;
import pl.eduevent.attendance.dto.QrCodeView;
import pl.eduevent.attendance.integration.AttendanceUserClient;
import pl.eduevent.attendance.model.AttendanceStatus;
import pl.eduevent.attendance.repository.AttendanceRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttendanceService {
    private final AttendanceRepository attendanceRepository;
    private final AttendanceUserClient attendanceUserClient;

    public List<AttendanceListEntry> getAttendanceList(UUID eventID){
        return null;
    }

    public void markAttendance(UUID eventID, UUID participantID, AttendanceStatus status){
        return;
    }

    public QrCodeView generateQrCode(UUID eventID, LocalDateTime expiresAt){
        return null;
    }

    public void confirmAttendance(String token){
        return;
    }

    public AttendanceList getSummary(UUID eventID){
        return null;
    }

    public List<ParticipationHistoryEntry> getOwnHistory(){
        return null;
    }
}
