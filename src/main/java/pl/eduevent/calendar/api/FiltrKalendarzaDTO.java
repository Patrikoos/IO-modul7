package pl.eduevent.calendar.api;

import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pl.eduevent.calendar.domain.TypWidoku;
import pl.eduevent.users.api.Role;

@Getter
@Setter
@NoArgsConstructor
public class FiltrKalendarzaDTO {
    private TypWidoku typWidoku;
    private LocalDate dataOdniesienia;
    private boolean tylkoMoje;
    private UUID uzytkownikId;
    private Role rolaModuluUzytkownikow;
}