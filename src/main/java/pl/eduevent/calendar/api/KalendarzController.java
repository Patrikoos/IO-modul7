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
import pl.eduevent.users.api.AuthenticatedUserDto;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.InvalidSessionException;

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

        AuthenticatedUserDto authUser = uwierzytelnijOpcjonalnie(authHeader);

        FiltrKalendarzaDTO filtr = new FiltrKalendarzaDTO();
        filtr.setTypWidoku(typWidoku);
        filtr.setDataOdniesienia(dataOdniesienia);
        filtr.setTylkoMoje(authUser != null && tylkoMoje);
        filtr.setUzytkownikId(authUser != null ? authUser.id() : null);
        filtr.setRolaModuluUzytkownikow(authUser != null ? authUser.role() : null);

        return ResponseEntity.ok(kalendarzService.zbudujKalendarz(filtr));
    }

    @GetMapping("/schedule")
    public ResponseEntity<Harmonogram> pobierzHarmonogram(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataOd,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataDo) {

        AuthenticatedUserDto authUser = uwierzytelnijOpcjonalnie(authHeader);
        if (authUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wymagane logowanie do widoku harmonogramu.");
        }

        return ResponseEntity.ok(
                kalendarzService.zbudujHarmonogram(authUser.id(), authUser.role(), dataOd, dataDo)
        );
    }

    private AuthenticatedUserDto uwierzytelnijOpcjonalnie(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String sessionId = authHeader.substring(7).trim();
        if (sessionId.isEmpty()) {
            return null;
        }

        try {
            return authService.validateSession(UUID.fromString(sessionId));
        } catch (IllegalArgumentException | InvalidSessionException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Nieprawidłowa lub wygasła sesja.", ex);
        }
    }
}