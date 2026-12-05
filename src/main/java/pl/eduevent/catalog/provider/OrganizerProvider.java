package pl.eduevent.catalog.provider;


import pl.eduevent.catalog.model.OrganizerData;

import java.util.UUID;

public interface OrganizerProvider {
    OrganizerData getOrganizer(UUID organizerId);
}
