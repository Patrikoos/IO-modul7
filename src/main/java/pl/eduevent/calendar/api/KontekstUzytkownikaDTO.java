package pl.eduevent.calendar.api;

import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.eduevent.calendar.domain.RolaUzytkownika;

@Getter
@Setter
@NoArgsConstructor
public class KontekstUzytkownikaDTO {
    private UUID uzytkownikId;
    private RolaUzytkownika rola;
    private List<UUID> zapisaneWydarzeniaIds = List.of();
    private List<UUID> organizowaneWydarzeniaIds = List.of();

    public static KontekstUzytkownikaDTO gosc() {
        KontekstUzytkownikaDTO dto = new KontekstUzytkownikaDTO();
        dto.setRola(RolaUzytkownika.GOSC);
        dto.setZapisaneWydarzeniaIds(List.of());
        dto.setOrganizowaneWydarzeniaIds(List.of());
        return dto;
    }
}