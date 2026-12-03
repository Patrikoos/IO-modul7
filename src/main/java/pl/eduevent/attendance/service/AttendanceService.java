package pl.eduevent.attendance.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.attendance.api.IAttendanceService;
import pl.eduevent.attendance.dto.AttendanceList;
import pl.eduevent.attendance.dto.AttendanceListEntry;
import pl.eduevent.attendance.dto.ParticipationHistoryEntry;
import pl.eduevent.attendance.dto.QrCodeView;
import pl.eduevent.attendance.integration.AttendanceRegistrationClient;
import pl.eduevent.attendance.integration.AttendanceUserClient;
import pl.eduevent.attendance.model.Attendance;
import pl.eduevent.attendance.model.AttendanceStatus;
import pl.eduevent.attendance.repository.AttendanceRepository;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttendanceService implements IAttendanceService {
    private final AttendanceRepository attendanceRepository;
    private final AttendanceUserClient attendanceUserClient;
    private final AttendanceRegistrationClient attendanceRegistrationClient;
    private final EventModuleApi eventModuleApi;
    private final Clock clock;

    @Override
    public List<AttendanceListEntry> getAttendanceList(UUID eventId) {
        requireEventOrganizer(eventId);
        List<UUID> participantIds = attendanceRegistrationClient.findConfirmedParticipantIds(eventId);
        if (participantIds.isEmpty()) {
            return List.of();
        }

        Map<UUID, String> displayNames = attendanceUserClient.getDisplayNames(Set.copyOf(participantIds));
        Map<UUID, AttendanceStatus> statuses = findAttendanceStatuses(eventId);

        return participantIds.stream()
                .map(participantId -> new AttendanceListEntry(
                        participantId,
                        displayNames.getOrDefault(participantId, participantId.toString()),
                        statuses.getOrDefault(participantId, AttendanceStatus.NIEOZNACZONA)))
                .toList();
    }

    @Override
    @Transactional
    public void markAttendance(UUID eventId, UUID participantId, AttendanceStatus status) {
        UUID organizerId = requireEventOrganizer(eventId);
        if (status != AttendanceStatus.OBECNY && status != AttendanceStatus.NIEOBECNY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wybierz status OBECNY lub NIEOBECNY.");
        }
        if (!attendanceRegistrationClient.lockConfirmedRegistration(eventId, participantId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uczestnik nie jest na liście głównej wydarzenia.");
        }

        Attendance attendance = attendanceRepository.findByEventAndParticipant(eventId, participantId)
                .orElseGet(() -> new Attendance(eventId, participantId));
        attendance.changeStatus(status, organizerId, clock.instant());
        attendance.setConfirmationMethod("MANUAL");
        attendanceRepository.save(attendance);
    }

    private UUID requireEventOrganizer(UUID eventId) {
        UUID userId = attendanceUserClient.getCurrentUserId()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Zaloguj się."));
        if (!attendanceUserClient.isOrganizer()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Wymagana jest rola organizatora.");
        }
        EventResponse event = eventModuleApi.findEventById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono wydarzenia."));
        if (!userId.equals(event.organizerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Dostęp ma wyłącznie organizator wydarzenia.");
        }
        return userId;
    }

    @Override
    public QrCodeView generateQrCode(UUID eventID, LocalDateTime expiresAt){
        return null;
    }

    @Override
    public void confirmAttendance(String token){
        return;
    }

    @Override
    public AttendanceList getSummary(UUID eventId) {
        requireEventOrganizer(eventId);
        List<UUID> participantIds = attendanceRegistrationClient.findConfirmedParticipantIds(eventId);
        int participantsCount = participantIds.size();
        if (participantsCount == 0) {
            return new AttendanceList(eventId, 0, 0, 0, 0, null);
        }

        Map<UUID, AttendanceStatus> statuses = findAttendanceStatuses(eventId);
        int presentCount = 0;
        int absentCount = 0;
        for (UUID participantId : participantIds) {
            AttendanceStatus status = statuses.get(participantId);
            if (status == AttendanceStatus.OBECNY) {
                presentCount++;
            } else if (status == AttendanceStatus.NIEOBECNY) {
                absentCount++;
            }
        }

        int unmarkedCount = participantsCount - presentCount - absentCount;
        float attendancePercentage = 100f * presentCount / participantsCount;
        return new AttendanceList(eventId, participantsCount, presentCount, absentCount, unmarkedCount, attendancePercentage);
    }

    @Override
    public List<ParticipationHistoryEntry> getOwnHistory(){
        return null;
    }

    private Map<UUID, AttendanceStatus> findAttendanceStatuses(UUID eventId) {
        return attendanceRepository.findByEventId(eventId).stream()
                .collect(Collectors.toMap(Attendance::getParticipantId, Attendance::getStatus));
    }
}
