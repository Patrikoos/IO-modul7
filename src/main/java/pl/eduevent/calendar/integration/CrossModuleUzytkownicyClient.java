package pl.eduevent.calendar.integration;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.eduevent.calendar.api.KontekstUzytkownikaDTO;
import pl.eduevent.calendar.domain.RolaUzytkownika;
import pl.eduevent.event.api.EventModuleApi;
import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.users.api.Role;

@Component
@RequiredArgsConstructor
public class CrossModuleUzytkownicyClient implements IUzytkownicyClient {

    private final EventModuleApi eventModuleApi;
    private final UserRegistrationsLookup registrationsLookup;

    @Override
    public KontekstUzytkownikaDTO pobierzKontekstUzytkownika(UUID uzytkownikId, Role rolaModulu1) {
        if (uzytkownikId == null || rolaModulu1 == null) {
            return KontekstUzytkownikaDTO.gosc();
        }

        RolaUzytkownika rola = mapujRole(rolaModulu1);

        List<UUID> organizowaneIds = (rola == RolaUzytkownika.ORGANIZATOR || rola == RolaUzytkownika.ADMINISTRATOR)
                ? eventModuleApi.findPublishedEvents().stream()
                .filter(e -> Objects.equals(uzytkownikId, e.organizerId()))
                .map(EventResponse::id)
                .toList()
                : List.of();

        List<UUID> zapisaneIds = registrationsLookup.findRegisteredEventIds(uzytkownikId);

        KontekstUzytkownikaDTO dto = new KontekstUzytkownikaDTO();
        dto.setUzytkownikId(uzytkownikId);
        dto.setRola(rola);
        dto.setOrganizowaneWydarzeniaIds(organizowaneIds);
        dto.setZapisaneWydarzeniaIds(zapisaneIds);
        return dto;
    }

    private RolaUzytkownika mapujRole(Role role) {
        return switch (role) {
            case PARTICIPANT -> RolaUzytkownika.UCZESTNIK;
            case ORGANIZER -> RolaUzytkownika.ORGANIZATOR;
            case ADMIN -> RolaUzytkownika.ADMINISTRATOR;
        };
    }
}