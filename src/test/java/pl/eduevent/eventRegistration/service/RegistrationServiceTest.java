package pl.eduevent.eventRegistration.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.eduevent.event.model.Event;
import pl.eduevent.event.model.EventStatus;
import pl.eduevent.eventRegistration.api.RegistrationResponse;
import pl.eduevent.eventRegistration.domain.Registration;
import pl.eduevent.eventRegistration.domain.RegistrationStatus;
import pl.eduevent.eventRegistration.exception.RegistrationConflictException;
import pl.eduevent.eventRegistration.exception.RegistrationForbiddenException;
import pl.eduevent.eventRegistration.exception.RegistrationNotFoundException;
import pl.eduevent.eventRegistration.repository.RegistrationRepository;
import pl.eduevent.notification.api.INotificationService;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.UserLoginDto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@ExtendWith(MockitoExtension.class)
public class RegistrationServiceTest {
    
    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID PARTICIPANT_ID = UUID.randomUUID();
    private static final UUID OTHER_PARTICIPANT_ID = UUID.randomUUID();
    private static final UUID ORGANIZER_ID = UUID.randomUUID();

    @Mock
    private RegistrationRepository registrationRepository;
    @Mock
    private INotificationService notificationService;
    @Mock
    private IUserProfile userProfile;
    
    private RegistrationService registrationService;
    private Event event;
    
    @BeforeEach
    void setUp() {
        registrationService = new RegistrationService(registrationRepository, notificationService, userProfile);
        event = publishedEvent(1);
        setParticipantId(PARTICIPANT_ID);
    }
    
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }
    
    @Test
    void registersAsConfirmedWhenEventHasAvailableSpots() {
        lockEvent();
        
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.empty());
        
        when(registrationRepository.countByEventIdAndStatus(EVENT_ID, RegistrationStatus.CONFIRMED))
                .thenReturn(0L);
        
        saveArgument();
        
        RegistrationResponse registrationResponse = registrationService.register(EVENT_ID);
        
        assertThat(registrationResponse.eventId()).isEqualTo(EVENT_ID);
        assertThat(registrationResponse.userId()).isEqualTo(PARTICIPANT_ID);
        assertThat(registrationResponse.status()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(registrationResponse.waitlistPosition()).isNull();
        verify(notificationService).notifyRegistrationConfirmed(PARTICIPANT_ID, EVENT_ID);
    }
    
    @Test
    void registersOnWaitlistWhenEventIsFull() {
        lockEvent();
        
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.empty());
        
        when(registrationRepository.countByEventIdAndStatus(EVENT_ID, RegistrationStatus.CONFIRMED))
                .thenReturn(1L);
        
        saveArgument();
        
        RegistrationResponse registrationResponse = registrationService.register(EVENT_ID);
        
        assertThat(registrationResponse.eventId()).isEqualTo(EVENT_ID);
        assertThat(registrationResponse.userId()).isEqualTo(PARTICIPANT_ID);
        assertThat(registrationResponse.status()).isEqualTo(RegistrationStatus.WAITLIST);
        assertThat(registrationResponse.waitlistPosition()).isNull();
        verifyNoInteractions(notificationService);
    }
    
    @Test
    void rejectsDuplicateActiveRegistration() {
        lockEvent();
        
        Registration existingRegistration = registration(PARTICIPANT_ID, RegistrationStatus.CONFIRMED);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(existingRegistration));
        
        assertThatThrownBy(() -> registrationService.register(EVENT_ID))
                .isInstanceOf(RegistrationConflictException.class);
        
        verify(registrationRepository, never()).save(any());
    }
    
    @Test
    void cancellationPromotesNextFromWaitlist() {
        lockEvent();
        
        Registration confirmedRegistration = registration(PARTICIPANT_ID, RegistrationStatus.CONFIRMED);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(confirmedRegistration));
        
        Registration waitlistRegistration = registration(OTHER_PARTICIPANT_ID, RegistrationStatus.WAITLIST);
        when(registrationRepository.findFirstByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
                EVENT_ID,
                RegistrationStatus.WAITLIST
        )).thenReturn(Optional.of(waitlistRegistration));
        
        registrationService.cancelRegistration(EVENT_ID);

        assertThat(confirmedRegistration.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(waitlistRegistration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verify(notificationService).notifyWaitlistPromoted(OTHER_PARTICIPANT_ID, EVENT_ID);
    }
    
    @Test
    void cancellingWaitlistRegistrationDoesNotPromoteAnyone() {
        lockEvent();
        
        Registration waitlistRegistration = registration(PARTICIPANT_ID, RegistrationStatus.WAITLIST);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(waitlistRegistration));
        
        registrationService.cancelRegistration(EVENT_ID);
        
        assertThat(waitlistRegistration.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        
        verify(registrationRepository, never())
                .findFirstByEventIdAndStatusOrderByRegisteredAtAscIdAsc(EVENT_ID, RegistrationStatus.WAITLIST);
    }
    
    @Test
    void canRegisterAgainAfterCancellation() {
        lockEvent();
        
        Registration cancelledRegistration = registration(PARTICIPANT_ID, RegistrationStatus.CANCELLED);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(cancelledRegistration));
        
        when(registrationRepository.countByEventIdAndStatus(EVENT_ID, RegistrationStatus.CONFIRMED))
                .thenReturn(0L);
        
        saveArgument();
        
        RegistrationResponse registrationResponse = registrationService.register(EVENT_ID);
        
        assertThat(registrationResponse.status()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(cancelledRegistration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(cancelledRegistration.getRegisteredAt()).isNotNull();
    }
    
    @Test
    void cannotRegisterForUnpublishedEvent() {
        event.setStatus(EventStatus.DRAFT);
        lockEvent();
        
        assertThatThrownBy(() -> registrationService.register(EVENT_ID))
                .isInstanceOf(RegistrationConflictException.class);
    }
    
    @Test
    void rejectsRegistrationForEventThatHasAlreadyStarted() {
        event.setDate(LocalDate.now().minusDays(1));
        lockEvent();
        
        assertThatThrownBy(() -> registrationService.register(EVENT_ID))
                .isInstanceOf(RegistrationConflictException.class);
        
        verify(registrationRepository, never()).findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID);
    }
    
    @Test
    void rejectsRegistrationForNonParticipantRole() {
        setOrganizerId(PARTICIPANT_ID);
        
        assertThatThrownBy(() -> registrationService.register(EVENT_ID))
                .isInstanceOf(RegistrationForbiddenException.class);
        
        verify(registrationRepository, never()).lockEvent(EVENT_ID);
    }
    
    @Test
    void isUserRegisteredReturnsTrueForActiveRegistration() {
        Registration registration = registration(
                PARTICIPANT_ID,
                RegistrationStatus.CONFIRMED
        );
        
        when(registrationRepository.findByEventIdAndUserId(
                EVENT_ID,
                PARTICIPANT_ID
        )).thenReturn(Optional.of(registration));
        
        assertThat(registrationService.isUserRegistered(
                EVENT_ID,
                PARTICIPANT_ID
        )).isTrue();
    }
    
    @Test
    void isUserRegisteredReturnsFalseForCancelledRegistration() {
        Registration registration = registration(
                PARTICIPANT_ID,
                RegistrationStatus.CANCELLED
        );
        
        when(registrationRepository.findByEventIdAndUserId(
                EVENT_ID,
                PARTICIPANT_ID
        )).thenReturn(Optional.of(registration));
        
        assertThat(registrationService.isUserRegistered(
                EVENT_ID,
                PARTICIPANT_ID
        )).isFalse();
    }
    
    @Test
    void isUserRegisteredReturnsFalseWhenRegistrationDoesNotExist() {
        when(registrationRepository.findByEventIdAndUserId(
                EVENT_ID,
                PARTICIPANT_ID
        )).thenReturn(Optional.empty());
        
        assertThat(registrationService.isUserRegistered(
                EVENT_ID,
                PARTICIPANT_ID
        )).isFalse();
    }
    
    @Test
    void returnsConfirmedParticipantIdsAsMainList() {
        Registration first = registration(
                PARTICIPANT_ID,
                RegistrationStatus.CONFIRMED
        );
        Registration second = registration(
                OTHER_PARTICIPANT_ID,
                RegistrationStatus.CONFIRMED
        );
        
        when(registrationRepository
                .findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
                        EVENT_ID,
                        RegistrationStatus.CONFIRMED
                ))
                .thenReturn(List.of(first, second));
        
        assertThat(registrationService.getMainList(EVENT_ID))
                .containsExactly(PARTICIPANT_ID, OTHER_PARTICIPANT_ID);
    }
    
    @Test
    void returnsWaitingParticipantIdsAsWaitingList() {
        Registration waitingParticipant = registration(
                PARTICIPANT_ID,
                RegistrationStatus.WAITLIST
        );
        
        when(registrationRepository
                .findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
                        EVENT_ID,
                        RegistrationStatus.WAITLIST
                ))
                .thenReturn(List.of(waitingParticipant));
        
        assertThat(registrationService.getWaitingList(EVENT_ID))
                .containsExactly(PARTICIPANT_ID);
    }
    
    private void lockEvent() {
        when(registrationRepository.lockEvent(EVENT_ID)).thenReturn(Optional.of(event));
    }
    
    private void saveArgument() {
        when(registrationRepository.save(any(Registration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }
    
    private static Registration registration(UUID userId, RegistrationStatus status) {
        Registration registration = new Registration(EVENT_ID, userId);
        registration.setStatus(status);
        
        return registration;
    }
    
    private static Event publishedEvent(int capacity) {
        return Event.builder()
                .id(EVENT_ID)
                .date(LocalDate.now().plusDays(2))
                .time(LocalTime.MIDNIGHT)
                .capacity(capacity)
                .status(EventStatus.PUBLISHED)
                .organizerId(UUID.randomUUID())
                .build();
    }
    
    private static void setParticipantId(UUID participantId) {
        var authentication = new UsernamePasswordAuthenticationToken(
                participantId.toString(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_PARTICIPANT"))
        );
        
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
    
    private static void setOrganizerId(UUID organizerId) {
        var authentication = new UsernamePasswordAuthenticationToken(
                organizerId.toString(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ORGANIZER"))
        );
        
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @Test
    void organizerCannotPromoteWaitlistedParticipantWhenEventIsFull() {
        event.setOrganizerId(ORGANIZER_ID);
        setOrganizerId(ORGANIZER_ID);
        lockEvent();

        Registration waitlisted = registration(PARTICIPANT_ID, RegistrationStatus.WAITLIST);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(waitlisted));
        when(registrationRepository.countByEventIdAndStatus(EVENT_ID, RegistrationStatus.CONFIRMED))
                .thenReturn(1L);

        assertThatThrownBy(() -> registrationService.promoteFromWaitingList(EVENT_ID, PARTICIPANT_ID))
                .isInstanceOf(RegistrationConflictException.class);

        assertThat(waitlisted.getStatus()).isEqualTo(RegistrationStatus.WAITLIST);
        verify(notificationService, never()).notifyWaitlistPromoted(any(), any());
    }

    @Test
    void organizerPromotesWaitlistedParticipantWhenEventHasAvailableSpot() {
        event.setOrganizerId(ORGANIZER_ID);
        setOrganizerId(ORGANIZER_ID);
        lockEvent();

        Registration waitlisted = registration(PARTICIPANT_ID, RegistrationStatus.WAITLIST);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(waitlisted));
        when(registrationRepository.countByEventIdAndStatus(EVENT_ID, RegistrationStatus.CONFIRMED))
                .thenReturn(0L);

        RegistrationResponse response = registrationService.promoteFromWaitingList(EVENT_ID, PARTICIPANT_ID);

        assertThat(response.status()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(waitlisted.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verify(notificationService).notifyWaitlistPromoted(PARTICIPANT_ID, EVENT_ID);
    }

    @Test
    void registrationListIncludesParticipantLogin() {
        event.setOrganizerId(ORGANIZER_ID);
        setOrganizerId(ORGANIZER_ID);
        Registration confirmed = registration(PARTICIPANT_ID, RegistrationStatus.CONFIRMED);
        when(registrationRepository.findEvent(EVENT_ID)).thenReturn(Optional.of(event));
        when(registrationRepository.findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
                EVENT_ID, RegistrationStatus.CONFIRMED)).thenReturn(List.of(confirmed));
        when(userProfile.findUserLogins(List.of(PARTICIPANT_ID)))
                .thenReturn(List.of(new UserLoginDto(PARTICIPANT_ID, "anna.nowak")));

        var response = registrationService.getEventRegistrations(EVENT_ID, RegistrationStatus.CONFIRMED);

        assertThat(response.confirmedRegistrations()).hasSize(1);
        assertThat(response.confirmedRegistrations().getFirst().login()).isEqualTo("anna.nowak");
    }

    @Test
    void rejectsPromotionByOrganizerOfAnotherEvent() {
        event.setOrganizerId(ORGANIZER_ID);
        setOrganizerId(UUID.randomUUID());
        lockEvent();

        assertThatThrownBy(() -> registrationService.promoteFromWaitingList(EVENT_ID, PARTICIPANT_ID))
                .isInstanceOf(RegistrationForbiddenException.class);

        verify(registrationRepository, never()).findByEventIdAndUserId(any(), any());
    }

    @Test
    void rejectsPromotionByParticipant() {
        assertThatThrownBy(() -> registrationService.promoteFromWaitingList(EVENT_ID, OTHER_PARTICIPANT_ID))
                .isInstanceOf(RegistrationForbiddenException.class);

        verify(registrationRepository, never()).lockEvent(any());
    }

    @ParameterizedTest
    @EnumSource(value = RegistrationStatus.class, names = {"CONFIRMED", "CANCELLED"})
    void rejectsPromotionWhenRegistrationIsNotOnWaitlist(RegistrationStatus status) {
        event.setOrganizerId(ORGANIZER_ID);
        setOrganizerId(ORGANIZER_ID);
        lockEvent();

        Registration registration = registration(PARTICIPANT_ID, status);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(registration));

        assertThatThrownBy(() -> registrationService.promoteFromWaitingList(EVENT_ID, PARTICIPANT_ID))
                .isInstanceOf(RegistrationConflictException.class);

        assertThat(registration.getStatus()).isEqualTo(status);
    }

    @Test
    void rejectsPromotionWhenRegistrationDoesNotExist() {
        event.setOrganizerId(ORGANIZER_ID);
        setOrganizerId(ORGANIZER_ID);
        lockEvent();

        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> registrationService.promoteFromWaitingList(EVENT_ID, PARTICIPANT_ID))
                .isInstanceOf(RegistrationNotFoundException.class);
    }

    @Test
    void rejectsPromotionForUnpublishedEvent() {
        event.setOrganizerId(ORGANIZER_ID);
        event.setStatus(EventStatus.DRAFT);
        setOrganizerId(ORGANIZER_ID);
        lockEvent();

        assertThatThrownBy(() -> registrationService.promoteFromWaitingList(EVENT_ID, PARTICIPANT_ID))
                .isInstanceOf(RegistrationConflictException.class);
    }

    @Test
    void cancellationDoesNotPromoteWhenEventIsStillFull() {
        lockEvent();

        Registration confirmed = registration(PARTICIPANT_ID, RegistrationStatus.CONFIRMED);
        when(registrationRepository.findByEventIdAndUserId(EVENT_ID, PARTICIPANT_ID))
                .thenReturn(Optional.of(confirmed));
        when(registrationRepository.countByEventIdAndStatus(EVENT_ID, RegistrationStatus.CONFIRMED))
                .thenReturn(1L);

        registrationService.cancelRegistration(EVENT_ID);

        assertThat(confirmed.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        verify(registrationRepository, never())
                .findFirstByEventIdAndStatusOrderByRegisteredAtAscIdAsc(any(), any());
    }
}
