package pl.eduevent.eventRegistration.service;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.event.model.Event;
import pl.eduevent.event.model.EventStatus;
import pl.eduevent.eventRegistration.api.IEventRegistration;
import pl.eduevent.eventRegistration.api.RegistrationListResponse;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class RegistrationService implements IEventRegistration {
    
    private final RegistrationRepository registrationRepository;
    private final INotificationService notificationService;
    private final IUserProfile userProfile;
    
    public RegistrationService(
            RegistrationRepository registrationRepository,
            INotificationService notificationService,
            IUserProfile userProfile
    ) {
        this.registrationRepository = registrationRepository;
        this.notificationService = notificationService;
        this.userProfile = userProfile;
    }
    
    @Transactional
    public RegistrationResponse register(UUID eventId) {
        UUID participantId = requireRole("ROLE_PARTICIPANT");
        Event event = requirePublishedEventAndLock(eventId);
        
        if (event.getStatus() != EventStatus.PUBLISHED || hasStarted(event)) {
            throw new RegistrationConflictException("Event is not published or has already started");
        }
        
        Registration registration = registrationRepository
                .findByEventIdAndUserId(eventId, participantId)
                .orElse(null);
        
        if (registration != null && registration.getStatus() != RegistrationStatus.CANCELLED) {
            throw new RegistrationConflictException("User is already registered for the event");
        }
        
        if (registration == null) {
            registration = new Registration(eventId, participantId);
        } else {
            registration.renew();
        }
        
        boolean hasAvailableSpots = registrationRepository.countByEventIdAndStatus(
                eventId,
                RegistrationStatus.CONFIRMED
        ) < event.getCapacity();
        
        if (hasAvailableSpots) {
            registration.setStatus(RegistrationStatus.CONFIRMED);
        } else {
            registration.setStatus(RegistrationStatus.WAITLIST);
        }
        
        Registration saved = registrationRepository.save(registration);
        if (saved.getStatus() == RegistrationStatus.CONFIRMED) {
            notificationService.notifyRegistrationConfirmed(participantId, eventId);
        }
        return toResponse(saved, null);
    }

    @Transactional
    public void cancelRegistration(UUID eventId) {
        UUID participantId = requireParticipantId();
        Event event = requirePublishedEventAndLock(eventId);

        Registration registration = registrationRepository.findByEventIdAndUserId(eventId, participantId)
                .filter(registration1 -> registration1.getStatus() != RegistrationStatus.CANCELLED)
                .orElseThrow(() -> new RegistrationNotFoundException("Registration not found or already cancelled"));

        boolean wasConfirmed = registration.getStatus() == RegistrationStatus.CONFIRMED;
        registration.setStatus(RegistrationStatus.CANCELLED);

        if (wasConfirmed) {
            autoPromoteNextFromWaitingList(event);
        }
    }
    
    public RegistrationResponse getCurrentUserRegistration(UUID eventId) {
        UUID participantId = requireParticipantId();
        
        Registration registration = registrationRepository.findByEventIdAndUserId(eventId, participantId)
                .orElseThrow(() -> new RegistrationNotFoundException("Registration not found"));
        
        Integer position = null;
        
        if (registration.getStatus() == RegistrationStatus.WAITLIST) {
            List<Registration> waitingList = registrationRepository.findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
                    eventId,
                    RegistrationStatus.WAITLIST
            );
            
            position = waitingList.indexOf(registration) + 1;
        }
        
        return toResponse(registration, position);
    }
    
    public RegistrationListResponse getEventRegistrations(UUID eventId, RegistrationStatus status) {
        UUID organizerId = requireRole("ROLE_ORGANIZER");
        
        Event event = registrationRepository.findEvent(eventId)
                .orElseThrow(() -> new RegistrationNotFoundException("Event not found"));
        
        if (!event.getOrganizerId().equals(organizerId)) {
            throw new RegistrationForbiddenException("User is not the organizer of the event");
        }
        
        if (status == null) {
            return new RegistrationListResponse(
                    getRegistrationsByStatus(eventId, RegistrationStatus.CONFIRMED),
                    getRegistrationsByStatus(eventId, RegistrationStatus.WAITLIST),
                    getRegistrationsByStatus(eventId, RegistrationStatus.CANCELLED)
            );
        }
        
        List<RegistrationResponse> registrations = getRegistrationsByStatus(eventId, status);
        
        return switch (status) {
            case CONFIRMED -> new RegistrationListResponse(registrations, List.of(), List.of());
            case WAITLIST -> new RegistrationListResponse(List.of(), registrations, List.of());
            case CANCELLED -> new RegistrationListResponse(List.of(), List.of(), registrations);
        };
    }

    @Transactional
    public RegistrationResponse promoteFromWaitingList(UUID eventId, UUID participantId) {
        UUID organizerId = requireRole("ROLE_ORGANIZER");

        Event event = registrationRepository.lockEvent(eventId)
                .orElseThrow(() -> new RegistrationNotFoundException("Event not found"));

        if (!event.getOrganizerId().equals(organizerId)) {
            throw new RegistrationForbiddenException("User is not the organizer of the event");
        }

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new RegistrationConflictException("Event is not published");
        }

        Registration registration = registrationRepository.findByEventIdAndUserId(eventId, participantId)
                .orElseThrow(() -> new RegistrationNotFoundException("Registration not found"));

        if (registration.getStatus() != RegistrationStatus.WAITLIST) {
            throw new RegistrationConflictException("Registration is not on the waiting list");
        }

        long confirmedCount = registrationRepository.countByEventIdAndStatus(
                eventId, RegistrationStatus.CONFIRMED);
        if (confirmedCount >= event.getCapacity()) {
            throw new RegistrationConflictException("Event is full");
        }

        promote(registration);
        notificationService.notifyWaitlistPromoted(registration.getUserId(), eventId);

        return toResponse(registration, null);
    }

    private void promote(Registration registration) {
        registration.setStatus(RegistrationStatus.CONFIRMED);
    }

    private List<RegistrationResponse> getRegistrationsByStatus(UUID eventId, RegistrationStatus status) {
        List<Registration> registrations = registrationRepository
                .findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(eventId, status);
        Map<UUID, String> logins = userProfile.findUserLogins(registrations.stream()
                        .map(Registration::getUserId)
                        .distinct()
                        .toList())
                .stream()
                .collect(Collectors.toMap(UserLoginDto::id, UserLoginDto::login));

        return registrations.stream()
                .map(registration -> toResponse(registration, null, logins.get(registration.getUserId())))
                .toList();
    }

    private void autoPromoteNextFromWaitingList(Event event) {
        long confirmed = registrationRepository.countByEventIdAndStatus(
                event.getId(), RegistrationStatus.CONFIRMED);

        if (confirmed >= event.getCapacity()) {
            return;
        }

        registrationRepository
                .findFirstByEventIdAndStatusOrderByRegisteredAtAscIdAsc(event.getId(), RegistrationStatus.WAITLIST)
                .ifPresent(registration -> {
                    promote(registration);
                    notificationService.notifyWaitlistPromoted(registration.getUserId(), event.getId());
                });
    }

    
    private Event requirePublishedEventAndLock(UUID eventId) {
        Event event = registrationRepository.lockEvent(eventId)
                .orElseThrow(() -> new RegistrationConflictException("Event not found"));
        
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new RegistrationConflictException("Event is not published");
        }
        
        return event;
    }
    
    private UUID requireParticipantId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("User is not authenticated");
        }
        
        if (authentication.getAuthorities().stream()
                .noneMatch(authority -> authority.getAuthority().equals("ROLE_PARTICIPANT"))) {
            throw new IllegalStateException("User does not have the PARTICIPANT role");
        }
        
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("User ID is not a valid UUID", e);
        }
    }
    
    private boolean hasStarted(Event event) {
        return !LocalDateTime.of(event.getDate(), event.getTime())
                .isAfter(LocalDateTime.now());
    }
    
    private UUID requireRole(String requiredRole) {
        Authentication authentication = authenticatedUser();
        
        boolean hasRequiredRole = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(requiredRole));
        
        if (!hasRequiredRole) {
            throw new RegistrationForbiddenException("User does not have the required role: " + requiredRole);
        }
        
        return userIdFromAuthentication(authentication);
    }
    
    private Authentication authenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new RegistrationForbiddenException("User is not authenticated");
        }
        
        return authentication;
    }
    
    private UUID userIdFromAuthentication(Authentication authentication) {
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            throw new RegistrationForbiddenException("User ID is not a valid UUID");
        }
    }
    
    private RegistrationResponse toResponse(Registration registration, Integer position) {
        String login = userProfile.findUserLogins(List.of(registration.getUserId())).stream()
                .filter(user -> user.id().equals(registration.getUserId()))
                .map(UserLoginDto::login)
                .findFirst()
                .orElse(null);
        return toResponse(registration, position, login);
    }

    private RegistrationResponse toResponse(Registration registration, Integer position, String login) {
        return new RegistrationResponse(
                registration.getEventId(),
                registration.getUserId(),
                login,
                registration.getStatus(),
                position
        );
        
    }
    
    @Override
    public boolean isUserRegistered(UUID eventId, UUID participantId) {
        return registrationRepository
                .findByEventIdAndUserId(eventId, participantId)
                .filter(registration ->
                        registration.getStatus() != RegistrationStatus.CANCELLED)
                .isPresent();
    }
    
    @Override
    public List<UUID> getMainList(UUID eventId) {
        return registrationRepository
                .findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
                        eventId,
                        RegistrationStatus.CONFIRMED
                )
                .stream()
                .map(Registration::getUserId)
                .toList();
    }
    
    @Override
    public List<UUID> getWaitingList(UUID eventId) {
        return registrationRepository
                .findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
                        eventId,
                        RegistrationStatus.WAITLIST
                )
                .stream()
                .map(Registration::getUserId)
                .toList();
    }
}
