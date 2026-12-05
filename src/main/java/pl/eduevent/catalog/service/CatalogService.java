package pl.eduevent.catalog.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.eduevent.catalog.model.*;
import pl.eduevent.catalog.provider.AvailabilityProvider;
import pl.eduevent.catalog.provider.EventProvider;
import pl.eduevent.catalog.provider.OrganizerProvider;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@Profile("!standalone")
public class CatalogService {

    private final EventProvider eventProvider;
    private final OrganizerProvider organizerProvider;
    private final AvailabilityProvider availabilityProvider;

    public CatalogService(EventProvider eventProvider,
                          OrganizerProvider organizerProvider,
                          AvailabilityProvider availabilityProvider) {
        this.eventProvider = eventProvider;
        this.organizerProvider = organizerProvider;
        this.availabilityProvider = availabilityProvider;
    }

    public CatalogEvent getEventDetails(UUID eventId) {
        EventData event = eventProvider.findById(eventId);

        if (event == null || !"PUBLISHED".equals(event.status())) {
            return null;
        }

        return toCatalogEvent(event);
    }

    public List<CatalogEvent> search (CatalogQuery query) {
        String keyword = query.keyword() == null ? "" : query.keyword().strip();

        SortOrder sortOrder = query.sortOrder() == null
                ? SortOrder.DATE_ASC
                : query.sortOrder();

        EventFilter filter = query.filter();
        String value = "";
        LocalDate filterDate = null;
        UUID filterId = null;

        if (filter != null) {
            if (filter.type() == null || filter.value() == null || filter.value().isBlank()) {
                throw new IllegalArgumentException("Podaj typ i wartość filtra");
            }

            value = filter.value().strip();


            switch (filter.type()) {
                case DATE -> filterDate = parseFilterDate(value);
                case CATEGORY, ORGANIZER -> filterId = UUID.fromString(value);
                case AVAILABILITY -> {
                    if (!"AVAILABLE".equalsIgnoreCase(value) && !"FULL".equalsIgnoreCase(value)) {
                        throw new IllegalArgumentException(
                                "Dostępność musi mieć wartość AVAILABLE albo FULL");
                    }
                }
                case LOCATION -> {
                }
            }
        }

        List<EventData> matchingEvents = new ArrayList<>();

        for (EventData event : eventProvider.findByKeyword(keyword)) {
            if ("PUBLISHED".equals(event.status())
                    && matchesEventFilter(event, filter, value, filterDate, filterId)) {
                matchingEvents.add(event);
            }
        }

        matchingEvents.sort(eventComparator(sortOrder));

        List<CatalogEvent> results = new ArrayList<>();

        for (EventData event : matchingEvents) {
            CatalogEvent result = toCatalogEvent(event);

            if (filter == null || filter.type() != FilterType.AVAILABILITY) {
                results.add(result);
            } else if ("AVAILABLE".equalsIgnoreCase(value) && result.availableSeats() > 0) {
                results.add(result);
            } else if ("FULL".equalsIgnoreCase(value) && result.availableSeats() == 0) {
                results.add(result);
            }
        }

        return List.copyOf(results);
    }

    private boolean matchesEventFilter(
            EventData event,
            EventFilter filter,
            String value,
            LocalDate filterDate,
            UUID filterId
    ) {
        if (filter == null) {
            return true;
        }

        return switch (filter.type()) {
            case DATE -> filterDate.equals(event.startTime().toLocalDate());
            case CATEGORY -> filterId.equals(event.categoryId());
            case ORGANIZER -> filterId.equals(event.organizerId());
            case LOCATION -> value.equalsIgnoreCase(event.location());
            case AVAILABILITY -> true;
        };
    }

    private LocalDate parseFilterDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Podaj datę w formacie RRRR-MM-DD", exception);
        }
    }

    private Comparator<EventData> eventComparator(SortOrder sortOrder){
        Comparator<EventData> byDate = Comparator.comparing(EventData::startTime);
        Comparator<EventData> byTitle =
                Comparator.comparing(EventData::title,
                        String.CASE_INSENSITIVE_ORDER);


        return switch (sortOrder) {
            case DATE_ASC -> byDate;
            case DATE_DESC -> byDate.reversed();
            case TITLE_ASC -> byTitle;
            case TITLE_DESC -> byTitle.reversed();
        };
    }

    private CatalogEvent toCatalogEvent(EventData event) {
        OrganizerData organizer = organizerProvider.getOrganizer(event.organizerId());
        int availableSeats = availabilityProvider.getAvailableSeats(event.id());

        return new CatalogEvent(event, organizer, availableSeats);
    }

}
