package pl.eduevent.calendar.domain;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.eduevent.calendar.api.WydarzenieDTO;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PozycjaKalendarza {
    private WydarzenieDTO wydarzenie;
    private boolean czyZapisany;
    private boolean czyOrganizator;
    private boolean czyKonfliktTerminu;
    private boolean czyKonfliktMiejsca;
}