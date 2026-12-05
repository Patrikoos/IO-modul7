package pl.eduevent.calendar.api;

import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class WydarzenieDTO {
    private UUID id;
    private String tytul;
    private String krotkiOpis;
    private LocalDateTime dataRozpoczecia;
    private int czasTrwaniaMin;
    private String lokalizacja;
    private String status;
    private UUID organizatorId;
}