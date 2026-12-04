package pl.eduevent.attendance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.attendance.dto.AttendanceList;
import pl.eduevent.attendance.dto.AttendanceListEntry;
import pl.eduevent.attendance.dto.ParticipationHistoryEntry;
import pl.eduevent.attendance.dto.QrCodeView;
import pl.eduevent.attendance.integration.AttendanceRegistrationClient;
import pl.eduevent.attendance.integration.AttendanceUserClient;
import pl.eduevent.attendance.model.Attendance;
import pl.eduevent.attendance.model.AttendanceQrCode;
import pl.eduevent.attendance.model.AttendanceStatus;
import pl.eduevent.attendance.repository.AttendanceRepository;
import pl.eduevent.attendance.repository.QrCodeRepository;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventCategoryDto;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.event.model.EventStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-04T10:00:00Z");
    private static final LocalDateTime FIXED_NOW = LocalDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC);

    private static final UUID ORGANIZER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_ORGANIZER_ID = UUID.fromString("00000000-0000-0000-0000-000000000099");
    private static final UUID PARTICIPANT_1 = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID PARTICIPANT_2 = UUID.fromString("10000000-0000-0000-0000-000000000002");
    private static final UUID PARTICIPANT_3 = UUID.fromString("10000000-0000-0000-0000-000000000003");
    private static final UUID EVENT_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID EVENT_2_ID = UUID.fromString("20000000-0000-0000-0000-000000000002");

    @Mock
    private AttendanceRepository attendanceRepository;
    @Mock
    private AttendanceUserClient attendanceUserClient;
    @Mock
    private QrCodeRepository qrCodeRepository;
    @Mock
    private AttendanceRegistrationClient attendanceRegistrationClient;
    @Mock
    private EventModuleApi eventModuleApi;

    private AttendanceService attendanceService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        attendanceService = new AttendanceService(
                attendanceRepository,
                attendanceUserClient,
                qrCodeRepository,
                attendanceRegistrationClient,
                eventModuleApi,
                fixedClock
        );
    }

    // -------------------------------------------------------------------------
    // getAttendanceList
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getAttendanceList łączy listę główną z wpisami obecności i traktuje brak wpisu jako NIEOZNACZONA")
    void getAttendanceList_returnsConfirmedParticipantsWithStatusesAndFallbackName() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);
        when(attendanceRegistrationClient.findConfirmedParticipantIds(EVENT_ID))
                .thenReturn(List.of(PARTICIPANT_1, PARTICIPANT_2, PARTICIPANT_3));
        when(attendanceUserClient.getDisplayNames(Set.of(PARTICIPANT_1, PARTICIPANT_2, PARTICIPANT_3)))
                .thenReturn(Map.of(
                        PARTICIPANT_1, "Anna Kowalska",
                        PARTICIPANT_2, "Jan Nowak"
                ));

        Attendance markedPresent = new Attendance(EVENT_ID, PARTICIPANT_1);
        markedPresent.changeStatus(AttendanceStatus.OBECNY, ORGANIZER_ID, FIXED_INSTANT);
        Attendance markedAbsent = new Attendance(EVENT_ID, PARTICIPANT_2);
        markedAbsent.changeStatus(AttendanceStatus.NIEOBECNY, ORGANIZER_ID, FIXED_INSTANT);

        when(attendanceRepository.findByEventId(EVENT_ID)).thenReturn(List.of(markedPresent, markedAbsent));

        List<AttendanceListEntry> result = attendanceService.getAttendanceList(EVENT_ID);

        assertThat(result).containsExactly(
                new AttendanceListEntry(PARTICIPANT_1, "Anna Kowalska", AttendanceStatus.OBECNY),
                new AttendanceListEntry(PARTICIPANT_2, "Jan Nowak", AttendanceStatus.NIEOBECNY),
                new AttendanceListEntry(PARTICIPANT_3, PARTICIPANT_3.toString(), AttendanceStatus.NIEOZNACZONA)
        );
    }

    @Test
    @DisplayName("getAttendanceList dla pustej listy głównej zwraca pustą listę bez odpytywania obecności")
    void getAttendanceList_noConfirmedParticipants_returnsEmptyList() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);
        when(attendanceRegistrationClient.findConfirmedParticipantIds(EVENT_ID)).thenReturn(List.of());

        List<AttendanceListEntry> result = attendanceService.getAttendanceList(EVENT_ID);

        assertThat(result).isEmpty();
        verify(attendanceRepository, never()).findByEventId(any());
    }

    @Test
    @DisplayName("getAttendanceList odrzuca brak zalogowania (401), brak roli organizatora (403) i cudze wydarzenie (403)")
    void getAttendanceList_authorizationChecks() {
        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.empty());
        assertThatThrownBy(() -> attendanceService.getAttendanceList(EVENT_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.of(ORGANIZER_ID));
        when(attendanceUserClient.isOrganizer()).thenReturn(false);
        assertThatThrownBy(() -> attendanceService.getAttendanceList(EVENT_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));

        when(attendanceUserClient.isOrganizer()).thenReturn(true);
        when(eventModuleApi.findEventById(EVENT_ID)).thenReturn(Optional.of(sampleEvent(EVENT_ID, OTHER_ORGANIZER_ID)));
        assertThatThrownBy(() -> attendanceService.getAttendanceList(EVENT_ID))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    // -------------------------------------------------------------------------
    // markAttendance
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("markAttendance tworzy nowy wpis przy pierwszym oznaczeniu i ustawia metodę MANUAL")
    void markAttendance_firstMark_createsAttendance() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);
        when(attendanceRegistrationClient.lockConfirmedRegistration(EVENT_ID, PARTICIPANT_1)).thenReturn(true);
        when(attendanceRepository.findByEventAndParticipant(EVENT_ID, PARTICIPANT_1)).thenReturn(Optional.empty());

        attendanceService.markAttendance(EVENT_ID, PARTICIPANT_1, AttendanceStatus.OBECNY);

        ArgumentCaptor<Attendance> captor = ArgumentCaptor.forClass(Attendance.class);
        verify(attendanceRepository).save(captor.capture());

        Attendance saved = captor.getValue();
        assertThat(saved.getEventId()).isEqualTo(EVENT_ID);
        assertThat(saved.getParticipantId()).isEqualTo(PARTICIPANT_1);
        assertThat(saved.getStatus()).isEqualTo(AttendanceStatus.OBECNY);
        assertThat(saved.getMarkedBy()).isEqualTo(ORGANIZER_ID);
        assertThat(saved.getMarkedAt()).isEqualTo(FIXED_INSTANT);
        assertThat(saved.getConfirmationMethod()).isEqualTo("MANUAL");
    }

    @Test
    @DisplayName("markAttendance aktualizuje istniejący wpis bez tworzenia duplikatu")
    void markAttendance_existingEntry_updatesInPlace() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);
        when(attendanceRegistrationClient.lockConfirmedRegistration(EVENT_ID, PARTICIPANT_1)).thenReturn(true);

        Attendance existing = new Attendance(EVENT_ID, PARTICIPANT_1);
        existing.changeStatus(AttendanceStatus.OBECNY, ORGANIZER_ID, FIXED_INSTANT.minusSeconds(60));
        when(attendanceRepository.findByEventAndParticipant(EVENT_ID, PARTICIPANT_1)).thenReturn(Optional.of(existing));

        attendanceService.markAttendance(EVENT_ID, PARTICIPANT_1, AttendanceStatus.NIEOBECNY);

        verify(attendanceRepository).save(existing);
        assertThat(existing.getStatus()).isEqualTo(AttendanceStatus.NIEOBECNY);
        assertThat(existing.getMarkedAt()).isEqualTo(FIXED_INSTANT);
        assertThat(existing.getConfirmationMethod()).isEqualTo("MANUAL");
    }

    @Test
    @DisplayName("markAttendance odrzuca status NIEOZNACZONA oraz uczestnika spoza listy głównej")
    void markAttendance_invalidStatusOrNotConfirmed_throwsBadRequest() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);

        assertThatThrownBy(() -> attendanceService.markAttendance(EVENT_ID, PARTICIPANT_1, AttendanceStatus.NIEOZNACZONA))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        when(attendanceRegistrationClient.lockConfirmedRegistration(EVENT_ID, PARTICIPANT_1)).thenReturn(false);
        assertThatThrownBy(() -> attendanceService.markAttendance(EVENT_ID, PARTICIPANT_1, AttendanceStatus.OBECNY))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(attendanceRepository, never()).save(any());
    }

    // -------------------------------------------------------------------------
    // generateQrCode & confirmAttendance
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("generateQrCode generuje unikalny token, zapisuje ważny kod QR i zwraca QrCodeView")
    void generateQrCode_validExpiration_savesAndReturnsView() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);
        LocalDateTime expiresAt = FIXED_NOW.plusMinutes(15);
        when(qrCodeRepository.save(any(AttendanceQrCode.class))).thenAnswer(inv -> inv.getArgument(0));

        QrCodeView view1 = attendanceService.generateQrCode(EVENT_ID, expiresAt);
        QrCodeView view2 = attendanceService.generateQrCode(EVENT_ID, expiresAt);

        assertThat(view1.eventID()).isEqualTo(EVENT_ID);
        assertThat(view1.expiresAt()).isEqualTo(expiresAt);
        assertThat(view1.qrContent()).isNotBlank();
        assertThat(view1.qrContent()).isNotEqualTo(view2.qrContent());

        ArgumentCaptor<AttendanceQrCode> captor = ArgumentCaptor.forClass(AttendanceQrCode.class);
        verify(qrCodeRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues().getFirst().getCreatedAt()).isEqualTo(FIXED_NOW);
    }

    @Test
    @DisplayName("generateQrCode odrzuca datę wygaśnięcia w przeszłości lub równą aktualnej")
    void generateQrCode_pastOrCurrentExpiration_throwsBadRequest() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);

        assertThatThrownBy(() -> attendanceService.generateQrCode(EVENT_ID, FIXED_NOW))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> attendanceService.generateQrCode(EVENT_ID, FIXED_NOW.minusMinutes(1)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(qrCodeRepository, never()).save(any());
    }

    @Test
    @DisplayName("confirmAttendance oznacza zalogowanego uczestnika z listy głównej jako OBECNY metodą QR")
    void confirmAttendance_validTokenAndConfirmedParticipant_marksPresent() {
        AttendanceQrCode code = new AttendanceQrCode(EVENT_ID, "valid-token", FIXED_NOW.minusMinutes(5));
        code.setExpiresAt(FIXED_NOW.plusMinutes(10));

        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.of(PARTICIPANT_1));
        when(qrCodeRepository.findByToken("valid-token")).thenReturn(Optional.of(code));
        when(attendanceRegistrationClient.lockConfirmedRegistration(EVENT_ID, PARTICIPANT_1)).thenReturn(true);
        when(attendanceRepository.findByEventAndParticipant(EVENT_ID, PARTICIPANT_1)).thenReturn(Optional.empty());

        attendanceService.confirmAttendance("valid-token");

        ArgumentCaptor<Attendance> captor = ArgumentCaptor.forClass(Attendance.class);
        verify(attendanceRepository).save(captor.capture());
        Attendance saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(AttendanceStatus.OBECNY);
        assertThat(saved.getMarkedBy()).isEqualTo(PARTICIPANT_1);
        assertThat(saved.getMarkedAt()).isEqualTo(FIXED_INSTANT);
        assertThat(saved.getConfirmationMethod()).isEqualTo("QR");
    }

    @Test
    @DisplayName("confirmAttendance odrzuca wygasły token oraz uczestnika spoza listy głównej")
    void confirmAttendance_expiredTokenOrNotConfirmed_throwsBadRequest() {
        AttendanceQrCode expired = new AttendanceQrCode(EVENT_ID, "expired-token", FIXED_NOW.minusMinutes(20));
        expired.setExpiresAt(FIXED_NOW.minusMinutes(1));

        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.of(PARTICIPANT_1));
        when(qrCodeRepository.findByToken("expired-token")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> attendanceService.confirmAttendance("expired-token"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        AttendanceQrCode valid = new AttendanceQrCode(EVENT_ID, "valid-token", FIXED_NOW.minusMinutes(5));
        valid.setExpiresAt(FIXED_NOW.plusMinutes(10));
        when(qrCodeRepository.findByToken("valid-token")).thenReturn(Optional.of(valid));
        when(attendanceRegistrationClient.lockConfirmedRegistration(EVENT_ID, PARTICIPANT_1)).thenReturn(false);

        assertThatThrownBy(() -> attendanceService.confirmAttendance("valid-token"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(attendanceRepository, never()).save(any());
    }

    // -------------------------------------------------------------------------
    // getSummary
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getSummary poprawnie zlicza obecnych, nieobecnych, nieoznaczonych i procent frekwencji")
    void getSummary_calculatesCountsAndPercentage() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);
        when(attendanceRegistrationClient.findConfirmedParticipantIds(EVENT_ID))
                .thenReturn(List.of(PARTICIPANT_1, PARTICIPANT_2, PARTICIPANT_3));

        Attendance present = new Attendance(EVENT_ID, PARTICIPANT_1);
        present.changeStatus(AttendanceStatus.OBECNY, ORGANIZER_ID, FIXED_INSTANT);
        Attendance absent = new Attendance(EVENT_ID, PARTICIPANT_2);
        absent.changeStatus(AttendanceStatus.NIEOBECNY, ORGANIZER_ID, FIXED_INSTANT);

        when(attendanceRepository.findByEventId(EVENT_ID)).thenReturn(List.of(present, absent));

        AttendanceList summary = attendanceService.getSummary(EVENT_ID);

        assertThat(summary.eventId()).isEqualTo(EVENT_ID);
        assertThat(summary.participantsCount()).isEqualTo(3);
        assertThat(summary.presentCount()).isEqualTo(1);
        assertThat(summary.absentCount()).isEqualTo(1);
        assertThat(summary.unmarkedCount()).isEqualTo(1);
        assertThat(summary.attendancePercentage()).isCloseTo(33.333f, within(0.01f));
    }

    @Test
    @DisplayName("getSummary dla pustej listy uczestników zwraca zera i null dla frekwencji (brak danych)")
    void getSummary_emptyList_returnsZerosAndNullPercentage() {
        mockAuthorizedOrganizer(EVENT_ID, ORGANIZER_ID);
        when(attendanceRegistrationClient.findConfirmedParticipantIds(EVENT_ID)).thenReturn(List.of());

        AttendanceList summary = attendanceService.getSummary(EVENT_ID);

        assertThat(summary).isEqualTo(new AttendanceList(EVENT_ID, 0, 0, 0, 0, null));
    }

    @Test
    @DisplayName("getSummary pozwala administratorowi zarządzać własnym wydarzeniem")
    void getSummary_adminOwner_isAuthorized() {
        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.of(ORGANIZER_ID));
        when(attendanceUserClient.isOrganizer()).thenReturn(false);
        when(attendanceUserClient.isAdmin()).thenReturn(true);
        when(eventModuleApi.findEventById(EVENT_ID)).thenReturn(Optional.of(sampleEvent(EVENT_ID, ORGANIZER_ID)));
        when(attendanceRegistrationClient.findConfirmedParticipantIds(EVENT_ID)).thenReturn(List.of());

        AttendanceList summary = attendanceService.getSummary(EVENT_ID);

        assertThat(summary).isEqualTo(new AttendanceList(EVENT_ID, 0, 0, 0, 0, null));
    }

    // -------------------------------------------------------------------------
    // getOwnHistory
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getOwnHistory zwraca historię zalogowanego uczestnika wraz z fallbackiem dla usuniętego wydarzenia")
    void getOwnHistory_returnsParticipantHistoryWithEventDetails() {
        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.of(PARTICIPANT_1));

        Attendance a1 = new Attendance(EVENT_ID, PARTICIPANT_1);
        a1.changeStatus(AttendanceStatus.OBECNY, PARTICIPANT_1, FIXED_INSTANT);
        Attendance a2 = new Attendance(EVENT_2_ID, PARTICIPANT_1);
        a2.changeStatus(AttendanceStatus.NIEOBECNY, ORGANIZER_ID, FIXED_INSTANT);

        when(attendanceRepository.findByParticipantId(PARTICIPANT_1)).thenReturn(List.of(a1, a2));
        when(eventModuleApi.findEventById(EVENT_ID)).thenReturn(Optional.of(sampleEvent(EVENT_ID, ORGANIZER_ID)));
        when(eventModuleApi.findEventById(EVENT_2_ID)).thenReturn(Optional.empty());

        List<ParticipationHistoryEntry> history = attendanceService.getOwnHistory();

        assertThat(history).containsExactly(
                new ParticipationHistoryEntry(
                        EVENT_ID,
                        "Warsztaty Spring",
                        LocalDateTime.of(2026, 12, 10, 14, 30),
                        AttendanceStatus.OBECNY
                ),
                new ParticipationHistoryEntry(
                        EVENT_2_ID,
                        "Nieznane wydarzenie",
                        null,
                        AttendanceStatus.NIEOBECNY
                )
        );
    }

    @Test
    @DisplayName("getOwnHistory bez zalogowanego użytkownika rzuca 401 Unauthorized")
    void getOwnHistory_unauthenticated_throwsUnauthorized() {
        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.getOwnHistory())
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private void mockAuthorizedOrganizer(UUID eventId, UUID organizerId) {
        when(attendanceUserClient.getCurrentUserId()).thenReturn(Optional.of(organizerId));
        when(attendanceUserClient.isOrganizer()).thenReturn(true);
        when(eventModuleApi.findEventById(eventId)).thenReturn(Optional.of(sampleEvent(eventId, organizerId)));
    }

    private EventResponse sampleEvent(UUID eventId, UUID organizerId) {
        return new EventResponse(
                eventId,
                "Warsztaty Spring",
                "Opis",
                LocalDate.of(2026, 12, 10),
                LocalTime.of(14, 30),
                90,
                "Aula A1",
                "Dr Jan",
                50,
                10,
                40,
                EventStatus.PUBLISHED,
                organizerId,
                new EventCategoryDto(UUID.randomUUID(), "Warsztat", "Opis"),
                FIXED_INSTANT,
                FIXED_INSTANT
        );
    }
}
