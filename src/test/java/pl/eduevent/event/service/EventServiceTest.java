package pl.eduevent.event.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final UUID ORGANIZER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID CATEGORY_ID = UUID.randomUUID();
    private static final UUID EVENT_ID = UUID.randomUUID();

    @Mock
    private EventRepository eventRepository;

    @Mock
    private EventCategoryRepository eventCategoryRepository;

    @Mock
    private NotificationClient notificationClient;

    @Mock
    private RegistrationQueryClient registrationQueryClient;

    @Mock
    private CurrentUserProvider currentUserProvider;

    private EventService eventService;
    private EventCategory sampleCategory;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        eventService = new EventService(
                eventRepository,
                eventCategoryRepository,
                new EventMapper(),
                notificationClient,
                registrationQueryClient,
                currentUserProvider,
                fixedClock
        );
        sampleCategory = EventCategory.builder()
                .id(CATEGORY_ID)
                .name("Wykład")
                .description("Otwarte wykłady")
                .build();
    }

    @Test
    @DisplayName("Tworzenie wydarzenia jako DRAFT nie wysyła powiadomienia")
    void createEvent_asDraft_savesAndDoesNotNotify() {
        mockOrganizerAuth();
        when(eventCategoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(sampleCategory));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> {
            Event e = inv.getArgument(0);
            e.setId(EVENT_ID);
            return e;
        });

        EventCreateRequest request = new EventCreateRequest(
                "Wykład o Spring Boot",
                "Opis wykładu",
                LocalDate.of(2026, 12, 10),
                LocalTime.of(14, 0),
                90,
                "Aula A1",
                "dr Jan Kowalski",
                100,
                CATEGORY_ID,
                false
        );

        EventResponse response = eventService.createEvent(request);

        assertThat(response.id()).isEqualTo(EVENT_ID);
        assertThat(response.status()).isEqualTo(EventStatus.DRAFT);
        assertThat(response.organizerId()).isEqualTo(ORGANIZER_ID);
        assertThat(response.availableSeats()).isEqualTo(100);
        verify(notificationClient, never()).notifyEventPublished(any(), any(), any());
    }

    @Test
    @DisplayName("Tworzenie wydarzenia z publishImmediately=true ustawia PUBLISHED i powiadamia")
    void createEvent_publishImmediately_setsPublishedAndNotifies() {
        mockOrganizerAuth();
        when(eventCategoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(sampleCategory));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> {
            Event e = inv.getArgument(0);
            e.setId(EVENT_ID);
            return e;
        });

        LocalDate futureDate = LocalDate.of(2026, 12, 15);
        EventCreateRequest request = new EventCreateRequest(
                "Warsztat Docker",
                "Praktyka",
                futureDate,
                LocalTime.of(12, 0),
                120,
                "Sala 204",
                "mgr Anna Nowak",
                30,
                CATEGORY_ID,
                true
        );

        EventResponse response = eventService.createEvent(request);

        assertThat(response.status()).isEqualTo(EventStatus.PUBLISHED);
        verify(notificationClient).notifyEventPublished(EVENT_ID, "Warsztat Docker", futureDate);
    }

    @Test
    @DisplayName("Tworzenie wydarzenia z przeszłą datą rzuca InvalidEventDataException")
    void createEvent_pastDate_throwsInvalidEventData() {
        mockOrganizerAuth();

        EventCreateRequest request = new EventCreateRequest(
                "Przeszłe wydarzenie",
                null,
                LocalDate.of(2026, 11, 20),
                LocalTime.of(9, 0),
                60,
                "Sala 101",
                null,
                20,
                CATEGORY_ID,
                false
        );

        assertThatThrownBy(() -> eventService.createEvent(request))
                .isInstanceOf(InvalidEventDataException.class)
                .hasMessageContaining("przyszłości");
    }

    @Test
    @DisplayName("Tworzenie wydarzenia z nieistniejącą kategorią rzuca EventCategoryNotFoundException")
    void createEvent_missingCategory_throwsNotFound() {
        mockOrganizerAuth();
        when(eventCategoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.empty());

        EventCreateRequest request = new EventCreateRequest(
                "Seminarium",
                null,
                LocalDate.of(2026, 12, 20),
                LocalTime.of(10, 0),
                60,
                "Sala 10",
                null,
                15,
                CATEGORY_ID,
                false
        );

        assertThatThrownBy(() -> eventService.createEvent(request))
                .isInstanceOf(EventCategoryNotFoundException.class);
    }

    @Test
    @DisplayName("Tworzenie wydarzenia bez roli organizatora/admina rzuca EventAccessDeniedException (403)")
    void createEvent_withoutOrganizerRole_throwsAccessDenied() {
        when(currentUserProvider.isOrganizerOrAdmin()).thenReturn(false);

        EventCreateRequest request = new EventCreateRequest(
                "Seminarium",
                null,
                LocalDate.of(2026, 12, 20),
                LocalTime.of(10, 0),
                60,
                "Sala 10",
                null,
                15,
                CATEGORY_ID,
                false
        );

        assertThatThrownBy(() -> eventService.createEvent(request))
                .isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    @DisplayName("Odczyt szkicu przez innego użytkownika rzuca EventAccessDeniedException (403)")
    void getEventById_draftByNonOwner_throwsAccessDenied() {
        Event draft = buildEvent(EventStatus.DRAFT);
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(draft));
        when(currentUserProvider.isAdmin()).thenReturn(false);
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(OTHER_USER_ID));
        when(currentUserProvider.isOrganizerOrAdmin()).thenReturn(true);

        assertThatThrownBy(() -> eventService.getEventById(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    @DisplayName("Odczyt nieistniejącego wydarzenia rzuca EventNotFoundException (404)")
    void getEventById_notFound_throwsNotFound() {
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventService.getEventById(EVENT_ID))
                .isInstanceOf(EventNotFoundException.class);
    }

    @Test
    @DisplayName("Edycja opublikowanego wydarzenia ze zmianą lokalizacji wysyła powiadomienie")
    void updateEvent_publishedScheduleChanged_notifies() {
        Event published = buildEvent(EventStatus.PUBLISHED);
        mockOwnerAuth();
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(published));
        when(registrationQueryClient.countConfirmedRegistrations(EVENT_ID)).thenReturn(10);
        when(eventCategoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(sampleCategory));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        EventUpdateRequest update = new EventUpdateRequest(
                "Zaktualizowany tytuł",
                "Nowy opis",
                LocalDate.of(2026, 12, 12),
                LocalTime.of(15, 0),
                90,
                "Aula B2",
                "prof. Nowak",
                50,
                CATEGORY_ID
        );

        EventResponse response = eventService.updateEvent(EVENT_ID, update);

        assertThat(response.location()).isEqualTo("Aula B2");
        assertThat(response.availableSeats()).isEqualTo(40);
        verify(notificationClient).notifyEventUpdated(EVENT_ID, "Zaktualizowany tytuł", LocalDate.of(2026, 12, 12), "Aula B2");
    }

    @Test
    @DisplayName("Edycja wydarzenia z limitem mniejszym niż liczba zapisanych rzuca InvalidEventDataException")
    void updateEvent_capacityLowerThanRegistered_throwsInvalidEventData() {
        Event published = buildEvent(EventStatus.PUBLISHED);
        mockOwnerAuth();
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(published));
        when(registrationQueryClient.countConfirmedRegistrations(EVENT_ID)).thenReturn(25);

        EventUpdateRequest update = new EventUpdateRequest(
                "Tytuł",
                null,
                LocalDate.of(2026, 12, 12),
                LocalTime.of(15, 0),
                60,
                "Aula A1",
                null,
                20,
                CATEGORY_ID
        );

        assertThatThrownBy(() -> eventService.updateEvent(EVENT_ID, update))
                .isInstanceOf(InvalidEventDataException.class)
                .hasMessageContaining("25");
    }

    @Test
    @DisplayName("Edycja zarchiwizowanego wydarzenia rzuca InvalidEventStateException (409)")
    void updateEvent_archived_throwsConflict() {
        Event archived = buildEvent(EventStatus.ARCHIVED);
        mockOwnerAuth();
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(archived));

        EventUpdateRequest update = new EventUpdateRequest(
                "Tytuł",
                null,
                LocalDate.of(2026, 12, 12),
                LocalTime.of(15, 0),
                60,
                "Aula A1",
                null,
                50,
                CATEGORY_ID
        );

        assertThatThrownBy(() -> eventService.updateEvent(EVENT_ID, update))
                .isInstanceOf(InvalidEventStateException.class);
    }

    @Test
    @DisplayName("Publikacja szkicu zmienia status na PUBLISHED i wysyła powiadomienie")
    void publishEvent_draft_transitionsToPublishedAndNotifies() {
        Event draft = buildEvent(EventStatus.DRAFT);
        mockOwnerAuth();
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(draft));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(registrationQueryClient.countConfirmedRegistrations(EVENT_ID)).thenReturn(0);

        EventResponse response = eventService.publishEvent(EVENT_ID);

        assertThat(response.status()).isEqualTo(EventStatus.PUBLISHED);
        verify(notificationClient).notifyEventPublished(EVENT_ID, draft.getTitle(), draft.getDate());
    }

    @Test
    @DisplayName("Ponowna publikacja już opublikowanego wydarzenia rzuca InvalidEventStateException (409)")
    void publishEvent_alreadyPublished_throwsConflict() {
        Event published = buildEvent(EventStatus.PUBLISHED);
        mockOwnerAuth();
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(published));

        assertThatThrownBy(() -> eventService.publishEvent(EVENT_ID))
                .isInstanceOf(InvalidEventStateException.class);
    }

    @Test
    @DisplayName("Archiwizacja opublikowanego wydarzenia zmienia status na ARCHIVED")
    void archiveEvent_published_transitionsToArchived() {
        Event published = buildEvent(EventStatus.PUBLISHED);
        mockOwnerAuth();
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(published));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(registrationQueryClient.countConfirmedRegistrations(EVENT_ID)).thenReturn(5);

        EventResponse response = eventService.archiveEvent(EVENT_ID);

        assertThat(response.status()).isEqualTo(EventStatus.ARCHIVED);
    }

    @Test
    @DisplayName("Archiwizacja szkicu (DRAFT) rzuca InvalidEventStateException (409)")
    void archiveEvent_draft_throwsConflict() {
        Event draft = buildEvent(EventStatus.DRAFT);
        mockOwnerAuth();
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> eventService.archiveEvent(EVENT_ID))
                .isInstanceOf(InvalidEventStateException.class);
    }

    @Test
    @DisplayName("Usunięcie opublikowanego wydarzenia wysyła powiadomienie o odwołaniu")
    void deleteEvent_published_deletesAndNotifies() {
        Event published = buildEvent(EventStatus.PUBLISHED);
        mockOwnerAuth();
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(published));

        eventService.deleteEvent(EVENT_ID);

        verify(eventRepository).delete(published);
        verify(notificationClient).notifyEventCancelled(EVENT_ID, published.getTitle());
    }

    @Test
    @DisplayName("Usunięcie szkicu (DRAFT) usuwa wydarzenie bez wysyłania powiadomienia")
    void deleteEvent_draft_deletesWithoutNotification() {
        Event draft = buildEvent(EventStatus.DRAFT);
        mockOwnerAuth();
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(draft));

        eventService.deleteEvent(EVENT_ID);

        verify(eventRepository).delete(draft);
        verify(notificationClient, never()).notifyEventCancelled(any(), any());
    }

    @Test
    @DisplayName("Usunięcie zarchiwizowanego wydarzenia rzuca InvalidEventStateException (409)")
    void deleteEvent_archived_throwsConflict() {
        Event archived = buildEvent(EventStatus.ARCHIVED);
        mockOwnerAuth();
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(archived));

        assertThatThrownBy(() -> eventService.deleteEvent(EVENT_ID))
                .isInstanceOf(InvalidEventStateException.class)
                .hasMessageContaining("zarchiwizowanego");
        verify(eventRepository, never()).delete(any());
    }

    @Test
    @DisplayName("EventModuleApi: findPublishedEventsBetween odrzuca błędny zakres dat")
    void findPublishedEventsBetween_invalidRange_throwsInvalidEventData() {
        LocalDate from = LocalDate.of(2026, 12, 20);
        LocalDate to = LocalDate.of(2026, 12, 10);

        assertThatThrownBy(() -> eventService.findPublishedEventsBetween(from, to))
                .isInstanceOf(InvalidEventDataException.class);
    }

    @Test
    @DisplayName("EventModuleApi: findPublishedEvents zwraca listę opublikowanych wydarzeń")
    void findPublishedEvents_returnsMappedList() {
        Event published = buildEvent(EventStatus.PUBLISHED);
        when(eventRepository.findAllByStatusOrderByDateAscTimeAsc(EventStatus.PUBLISHED))
                .thenReturn(List.of(published));
        when(registrationQueryClient.countConfirmedRegistrations(EVENT_ID)).thenReturn(12);

        List<EventResponse> results = eventService.findPublishedEvents();

        assertThat(results).hasSize(1);
        assertThat(results.get(0).registeredCount()).isEqualTo(12);
        assertThat(results.get(0).availableSeats()).isEqualTo(38);
    }

    // ---- Testy kontroli dostępu (Gość, Uczestnik, Inny Organizator, Admin) ----

    @Test
    @DisplayName("Gość (brak uwierzytelnienia) może odczytać szczegóły opublikowanego wydarzenia")
    void getEventById_publishedByGuest_succeeds() {
        Event published = buildEvent(EventStatus.PUBLISHED);
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(published));
        when(registrationQueryClient.countConfirmedRegistrations(EVENT_ID)).thenReturn(3);

        EventResponse response = eventService.getEventById(EVENT_ID);

        assertThat(response.id()).isEqualTo(EVENT_ID);
        assertThat(response.status()).isEqualTo(EventStatus.PUBLISHED);
    }

    @Test
    @DisplayName("Gość (brak uwierzytelnienia) nie może odczytać szkicu (DRAFT) ani pobrać /my")
    void guest_cannotReadDraftOrMyEvents() {
        Event draft = buildEvent(EventStatus.DRAFT);
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(draft));
        when(currentUserProvider.isAdmin()).thenReturn(false);
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventService.getEventById(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);

        when(currentUserProvider.isOrganizerOrAdmin()).thenReturn(false);
        assertThatThrownBy(() -> eventService.getMyEvents())
                .isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    @DisplayName("Uczestnik (PARTICIPANT) nie może edytować, publikować, archiwizować ani usuwać wydarzenia")
    void participant_cannotManageAnyEvent() {
        Event draft = buildEvent(EventStatus.DRAFT);
        Event published = buildEvent(EventStatus.PUBLISHED);
        when(currentUserProvider.isAdmin()).thenReturn(false);
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(OTHER_USER_ID));
        when(currentUserProvider.isOrganizerOrAdmin()).thenReturn(false);

        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(draft));
        assertThatThrownBy(() -> eventService.publishEvent(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);

        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(published));
        assertThatThrownBy(() -> eventService.archiveEvent(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);

        EventUpdateRequest update = new EventUpdateRequest(
                "Zmiana", null, LocalDate.of(2026, 12, 12), LocalTime.of(15, 0),
                60, "Aula A1", null, 50, CATEGORY_ID
        );
        assertThatThrownBy(() -> eventService.updateEvent(EVENT_ID, update))
                .isInstanceOf(EventAccessDeniedException.class);

        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(published));
        assertThatThrownBy(() -> eventService.deleteEvent(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    @DisplayName("Inny organizator nie może edytować, publikować, archiwizować ani usuwać cudzego wydarzenia")
    void otherOrganizer_cannotManageForeignEvent() {
        Event draft = buildEvent(EventStatus.DRAFT);
        Event published = buildEvent(EventStatus.PUBLISHED);
        when(currentUserProvider.isAdmin()).thenReturn(false);
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(OTHER_USER_ID));
        when(currentUserProvider.isOrganizerOrAdmin()).thenReturn(true);

        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(draft));
        assertThatThrownBy(() -> eventService.publishEvent(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);

        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(published));
        assertThatThrownBy(() -> eventService.archiveEvent(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);

        EventUpdateRequest update = new EventUpdateRequest(
                "Zmiana", null, LocalDate.of(2026, 12, 12), LocalTime.of(15, 0),
                60, "Aula A1", null, 50, CATEGORY_ID
        );
        assertThatThrownBy(() -> eventService.updateEvent(EVENT_ID, update))
                .isInstanceOf(EventAccessDeniedException.class);

        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(published));
        assertThatThrownBy(() -> eventService.deleteEvent(EVENT_ID))
                .isInstanceOf(EventAccessDeniedException.class);
    }

    @Test
    @DisplayName("Administrator może odczytać i opublikować cudzy szkic")
    void admin_canReadAndPublishForeignDraft() {
        Event draft = buildEvent(EventStatus.DRAFT);
        when(currentUserProvider.isAdmin()).thenReturn(true);
        when(eventRepository.findWithCategoryById(EVENT_ID)).thenReturn(Optional.of(draft));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(registrationQueryClient.countConfirmedRegistrations(EVENT_ID)).thenReturn(0);

        EventResponse viewed = eventService.getEventById(EVENT_ID);
        assertThat(viewed.status()).isEqualTo(EventStatus.DRAFT);

        EventResponse published = eventService.publishEvent(EVENT_ID);
        assertThat(published.status()).isEqualTo(EventStatus.PUBLISHED);
    }

    private void mockOrganizerAuth() {
        when(currentUserProvider.isOrganizerOrAdmin()).thenReturn(true);
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(ORGANIZER_ID));
    }

    private void mockOwnerAuth() {
        when(currentUserProvider.isAdmin()).thenReturn(false);
        when(currentUserProvider.isOrganizerOrAdmin()).thenReturn(true);
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(ORGANIZER_ID));
    }

    private Event buildEvent(EventStatus status) {
        return Event.builder()
                .id(EVENT_ID)
                .title("Konferencja AI")
                .description("Opis konferencji")
                .date(LocalDate.of(2026, 12, 10))
                .time(LocalTime.of(14, 0))
                .durationMinutes(60)
                .location("Aula A1")
                .speaker("dr Kowalski")
                .capacity(50)
                .status(status)
                .organizerId(ORGANIZER_ID)
                .category(sampleCategory)
                .createdAt(FIXED_NOW)
                .updatedAt(FIXED_NOW)
                .build();
    }
}
