package pl.eduevent.calendar.api;

import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.calendar.domain.Harmonogram;
import pl.eduevent.calendar.domain.TypWidoku;
import pl.eduevent.calendar.domain.WidokKalendarza;
import pl.eduevent.calendar.service.KalendarzService;
import pl.eduevent.users.api.IAuth;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class KalendarzController {

    private final KalendarzService kalendarzService;
    private final IAuth authService;

    @GetMapping("/calendar")
    public ResponseEntity<WidokKalendarza> pobierzKalendarz(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(defaultValue = "MIESIECZNY") TypWidoku typWidoku,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataOdniesienia,
            @RequestParam(defaultValue = "false") boolean tylkoMoje) {

        UUID uzytkownikId = wyciagnijIdUzytkownikaLubNull(authHeader);

        FiltrKalendarzaDTO filtr = new FiltrKalendarzaDTO();
        filtr.setTypWidoku(typWidoku);
        filtr.setDataOdniesienia(dataOdniesienia);
        filtr.setTylkoMoje(uzytkownikId != null && tylkoMoje);
        filtr.setUzytkownikId(uzytkownikId);

        return ResponseEntity.ok(kalendarzService.zbudujKalendarz(filtr));
    }

    @GetMapping("/schedule")
    public ResponseEntity<Harmonogram> pobierzHarmonogram(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataOd,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataDo) {

        UUID uzytkownikId = wyciagnijIdUzytkownikaLubNull(authHeader);
        if (uzytkownikId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wymagane logowanie do widoku harmonogramu.");
        }

        return ResponseEntity.ok(kalendarzService.zbudujHarmonogram(uzytkownikId, dataOd, dataDo));
    }

    private UUID wyciagnijIdUzytkownikaLubNull(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String sessionId = authHeader.substring(7).trim();
        return authService.validateSession(sessionId)
                .map(session -> session.userId())
                .orElse(null);
    }
}