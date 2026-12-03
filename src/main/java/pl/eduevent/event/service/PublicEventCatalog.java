package pl.eduevent.event.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.eduevent.event.dto.EventMapper;
import pl.eduevent.event.dto.PublicEventResponse;
import pl.eduevent.event.model.Event;
import pl.eduevent.event.model.EventStatus;
import pl.eduevent.event.repository.EventRepository;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.UserNameDto;

@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicEventCatalog {
    private final EventRepository events;
    private final EventMapper mapper;
    private final IUserProfile profiles;
    private final JdbcClient jdbc;

    public List<PublicEventResponse> listPublished() {
        List<Event> published = events.findAllByStatusOrderByDateAscTimeAsc(EventStatus.PUBLISHED);
        if (published.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> names = profiles.findUserNames(published.stream()
                        .map(Event::getOrganizerId).distinct().toList()).stream()
                .collect(Collectors.toMap(UserNameDto::id, user -> user.firstName() + " " + user.lastName()));
        // The organizer panel retains its existing registration integration.
        Map<UUID, Integer> registrations = jdbc.sql("""
                select r.event_id, count(*) as confirmed
                from event_registrations r
                join events e on e.id = r.event_id
                where r.status = 'CONFIRMED' and e.status = 'PUBLISHED'
                group by r.event_id
                """).query((row, index) -> Map.entry(row.getObject("event_id", UUID.class),
                        row.getInt("confirmed"))).list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return published.stream().map(event -> new PublicEventResponse(
                mapper.toResponse(event, registrations.getOrDefault(event.getId(), 0)),
                names.get(event.getOrganizerId()))).toList();
    }
}
