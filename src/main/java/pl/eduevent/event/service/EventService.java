package pl.eduevent.event.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventCategoryDto;
import pl.eduevent.event.dto.EventCreateRequest;
import pl.eduevent.event.dto.EventMapper;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.event.dto.EventUpdateRequest;
import pl.eduevent.event.exception.EventAccessDeniedException;
import pl.eduevent.event.exception.EventCategoryNotFoundException;
import pl.eduevent.event.exception.EventNotFoundException;
import pl.eduevent.event.exception.InvalidEventDataException;
import pl.eduevent.event.exception.InvalidEventStateException;
import pl.eduevent.event.integration.CurrentUserProvider;
import pl.eduevent.event.integration.NotificationClient;
import pl.eduevent.event.integration.RegistrationQueryClient;
import pl.eduevent.event.model.Event;
import pl.eduevent.event.model.EventCategory;
import pl.eduevent.event.model.EventStatus;
import pl.eduevent.event.repository.EventCategoryRepository;
import pl.eduevent.event.repository.EventRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventService implements EventModuleApi {

    private final EventRepository eventRepository;
    private final EventCategoryRepository eventCategoryRepository;
    private final EventMapper eventMapper;
    private final NotificationClient notificationClient;
    private final RegistrationQueryClient registrationQueryClient;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    @Transactional
    public EventResponse createEvent(EventCreateRequest request) {
        requireOrganizerOrAdmin();
        UUID organizerId = requireCurrentUserId();

        validateEventScheduleAndCapacity(request.date(), request.time(), request.capacity(), request.durationMinutes());

        EventCategory category = eventCategoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new EventCategoryNotFoundException(request.categoryId()));

        Event event = eventMapper.toEntity(request, category, organizerId);

        if (request.publishImmediately()) {
            validateReadyForPublish(event);
            event.setStatus(EventStatus.PUBLISHED);
        }

        Event saved = eventRepository.save(event);

        if (saved.getStatus() == EventStatus.PUBLISHED) {
            notificationClient.notifyEventPublished(saved.getId(), saved.getTitle(), saved.getDate());
        }

        return eventMapper.toResponse(saved, 0);
    }

    public EventResponse getEventById(UUID eventId) {
        Event event = eventRepository.findWithCategoryById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        if (event.getStatus() == EventStatus.DRAFT) {
            requireOwnerOrAdmin(event);
        }

        int registeredCount = registrationQueryClient.countConfirmedRegistrations(event.getId());
        return eventMapper.toResponse(event, registeredCount);
    }

    public List<EventResponse> getMyEvents() {
        requireOrganizerOrAdmin();
        UUID organizerId = requireCurrentUserId();
        return getEventsByOrganizer(organizerId);
    }

    public List<EventResponse> getEventsByOrganizer(UUID organizerId) {
        return eventRepository.findAllByOrganizerIdOrderByDateAscTimeAsc(organizerId).stream()
                .map(event -> eventMapper.toResponse(
                        event,
                        registrationQueryClient.countConfirmedRegistrations(event.getId())
                ))
                .toList();
    }

    public List<EventCategoryDto> getAllCategories() {
        return eventCategoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(eventMapper::toCategoryDto)
                .toList();
    }

    @Transactional
    public EventResponse updateEvent(UUID eventId, EventUpdateRequest request) {
        Event event = eventRepository.findWithCategoryById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        requireOwnerOrAdmin(event);

        if (event.getStatus() == EventStatus.ARCHIVED) {
            throw new InvalidEventStateException("Nie można edytować zarchiwizowanego wydarzenia.");
        }

        validateEventScheduleAndCapacity(request.date(), request.time(), request.capacity(), request.durationMinutes());

        int registeredCount = registrationQueryClient.countConfirmedRegistrations(event.getId());
        if (request.capacity() < registeredCount) {
            throw new InvalidEventDataException(
                    "Limit miejsc (" + request.capacity()
                            + ") nie może być mniejszy niż aktualna liczba zapisanych uczestników ("
                            + registeredCount + ")."
            );
        }

        EventCategory category = eventCategoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new EventCategoryNotFoundException(request.categoryId()));

        boolean scheduleOrLocationChanged = !Objects.equals(event.getDate(), request.date())
                || !Objects.equals(event.getTime(), request.time())
                || !Objects.equals(event.getLocation(), request.location().trim());

        eventMapper.updateEntity(event, request, category);
        Event saved = eventRepository.save(event);

        if (saved.getStatus() == EventStatus.PUBLISHED && scheduleOrLocationChanged) {
            notificationClient.notifyEventUpdated(saved.getId(), saved.getTitle(), saved.getDate(), saved.getLocation());
        }

        return eventMapper.toResponse(saved, registeredCount);
    }

    @Transactional
    public EventResponse publishEvent(UUID eventId) {
        Event event = eventRepository.findWithCategoryById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        requireOwnerOrAdmin(event);

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new InvalidEventStateException(
                    "Publikować można wyłącznie wydarzenia w statusie DRAFT (obecny status: " + event.getStatus() + ")."
            );
        }

        validateReadyForPublish(event);

        event.setStatus(EventStatus.PUBLISHED);
        Event saved = eventRepository.save(event);

        notificationClient.notifyEventPublished(saved.getId(), saved.getTitle(), saved.getDate());

        int registeredCount = registrationQueryClient.countConfirmedRegistrations(saved.getId());
        return eventMapper.toResponse(saved, registeredCount);
    }

    @Transactional
    public EventResponse archiveEvent(UUID eventId) {
        Event event = eventRepository.findWithCategoryById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        requireOwnerOrAdmin(event);

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new InvalidEventStateException(
                    "Archiwizować można wyłącznie opublikowane wydarzenia (obecny status: " + event.getStatus() + ")."
            );
        }

        event.setStatus(EventStatus.ARCHIVED);
        Event saved = eventRepository.save(event);

        int registeredCount = registrationQueryClient.countConfirmedRegistrations(saved.getId());
        return eventMapper.toResponse(saved, registeredCount);
    }

    @Transactional
    public void deleteEvent(UUID eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        requireOwnerOrAdmin(event);

        if (event.getStatus() == EventStatus.ARCHIVED) {
            throw new InvalidEventStateException("Nie można usunąć zarchiwizowanego wydarzenia.");
        }

        boolean wasPublished = event.getStatus() == EventStatus.PUBLISHED;
        String title = event.getTitle();

        eventRepository.delete(event);

        if (wasPublished) {
            notificationClient.notifyEventCancelled(eventId, title);
        }
    }

    // ---- EventModuleApi (kontrakt dla Modułów 3, 4, 5, 7) ----

    @Override
    public Optional<EventResponse> findEventById(UUID eventId) {
        return eventRepository.findWithCategoryById(eventId)
                .map(event -> eventMapper.toResponse(
                        event,
                        registrationQueryClient.countConfirmedRegistrations(event.getId())
                ));
    }

    @Override
    public List<EventResponse> findPublishedEvents() {
        return eventRepository.findAllByStatusOrderByDateAscTimeAsc(EventStatus.PUBLISHED).stream()
                .map(event -> eventMapper.toResponse(
                        event,
                        registrationQueryClient.countConfirmedRegistrations(event.getId())
                ))
                .toList();
    }

    @Override
    public List<EventResponse> findPublishedEventsBetween(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new InvalidEventDataException("Zakres dat (from..to) jest nieprawidłowy.");
        }
        return eventRepository.findAllByStatusAndDateBetweenOrderByDateAscTimeAsc(EventStatus.PUBLISHED, from, to)
                .stream()
                .map(event -> eventMapper.toResponse(
                        event,
                        registrationQueryClient.countConfirmedRegistrations(event.getId())
                ))
                .toList();
    }

    // ---- Walidacje i uprawnienia ----

    private void validateEventScheduleAndCapacity(LocalDate date, LocalTime time, Integer capacity, Integer durationMinutes) {
        if (date == null || time == null) {
            throw new InvalidEventDataException("Data oraz godzina wydarzenia są wymagane.");
        }
        LocalDateTime eventDateTime = LocalDateTime.of(date, time);
        if (!eventDateTime.isAfter(LocalDateTime.now(clock))) {
            throw new InvalidEventDataException("Termin wydarzenia musi być datą z przyszłości.");
        }
        if (capacity == null || capacity <= 0) {
            throw new InvalidEventDataException("Limit miejsc musi być większy od 0.");
        }
        if (durationMinutes != null && durationMinutes <= 0) {
            throw new InvalidEventDataException("Czas trwania wydarzenia musi być większy od 0 minut.");
        }
    }

    private void validateReadyForPublish(Event event) {
        validateEventScheduleAndCapacity(event.getDate(), event.getTime(), event.getCapacity(), event.getDurationMinutes());
        if (event.getLocation() == null || event.getLocation().isBlank()) {
            throw new InvalidEventDataException("Aby opublikować wydarzenie, musi ono posiadać uzupełnioną lokalizację.");
        }
    }

    private void requireOrganizerOrAdmin() {
        if (!currentUserProvider.isOrganizerOrAdmin()) {
            throw new EventAccessDeniedException("Operacja wymaga roli Organizatora lub Administratora.");
        }
    }

    private UUID requireCurrentUserId() {
        return currentUserProvider.getCurrentUserId()
                .orElseThrow(() -> new EventAccessDeniedException("Brak uwierzytelnionego użytkownika."));
    }

    private void requireOwnerOrAdmin(Event event) {
        if (currentUserProvider.isAdmin()) {
            return;
        }
        UUID currentUserId = requireCurrentUserId();
        if (!currentUserProvider.isOrganizerOrAdmin() || !Objects.equals(event.getOrganizerId(), currentUserId)) {
            throw new EventAccessDeniedException("Brak uprawnień do zarządzania tym wydarzeniem.");
        }
    }
}
