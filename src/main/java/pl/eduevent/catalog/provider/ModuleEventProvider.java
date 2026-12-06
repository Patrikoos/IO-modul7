package pl.eduevent.catalog.provider;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import pl.eduevent.catalog.model.EventData;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventCategoryDto;
import pl.eduevent.event.dto.EventResponse;

@Component
@Profile("!standalone")
public class ModuleEventProvider implements EventProvider {

    private final EventModuleApi eventModuleApi;

    public ModuleEventProvider(EventModuleApi eventModuleApi) {
        this.eventModuleApi = eventModuleApi;
    }

    @Override
    public List<EventData> findByKeyword(String keyword) {
        String phrase = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
        List<EventData> results = new ArrayList<>();

        for (EventResponse response : eventModuleApi.findPublishedEvents()) {
            if (phrase.isEmpty()
                    || containsPhrase(response.title(), phrase)
                    || containsPhrase(response.description(), phrase)) {
                results.add(toEventData(response));
            }
        }

        return results;
    }

    @Override
    public EventData findById(UUID eventId) {
        return eventModuleApi.findEventById(eventId)
                .map(this::toEventData)
                .orElse(null);
    }

    private boolean containsPhrase(String text, String phrase) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(phrase);
    }

    private EventData toEventData(EventResponse response) {
        EventCategoryDto category = response.category();

        return new EventData(
                response.id(),
                response.title(),
                response.description(),
                LocalDateTime.of(response.date(), response.time()),
                response.durationMinutes(),
                response.location(),
                category == null ? null : category.id(),
                category == null ? null : category.name(),
                response.organizerId(),
                response.speaker(),
                response.status().name()
        );
    }
}