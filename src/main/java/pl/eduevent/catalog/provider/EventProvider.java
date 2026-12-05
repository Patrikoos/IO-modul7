package pl.eduevent.catalog.provider;

import pl.eduevent.catalog.model.EventData;

import java.util.List;
import java.util.UUID;

public interface EventProvider {

    List<EventData> findByKeyword(String keyword);
    EventData findById(UUID eventId);
}
