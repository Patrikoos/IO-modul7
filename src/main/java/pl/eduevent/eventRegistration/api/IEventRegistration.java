package pl.eduevent.eventRegistration.api;

import java.util.List;
import java.util.UUID;

public interface IEventRegistration {
    
    boolean isUserRegistered(UUID eventId, UUID participantId);
    
    List<UUID> getMainList(UUID eventId);
    
    List<UUID> getWaitingList(UUID eventId);
}
