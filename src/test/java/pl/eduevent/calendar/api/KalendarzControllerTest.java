package pl.eduevent.calendar.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import pl.eduevent.calendar.domain.Harmonogram;
import pl.eduevent.calendar.domain.TypWidoku;
import pl.eduevent.calendar.domain.WidokKalendarza;
import pl.eduevent.calendar.service.KalendarzService;
import pl.eduevent.users.api.AuthenticatedUserDto;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.InvalidSessionException;
import pl.eduevent.users.api.Role;

@ExtendWith(MockitoExtension.class)
class KalendarzControllerTest {

    @Mock
    private KalendarzService kalendarzService;

    @Mock
    private IAuth authService;

    private KalendarzController controller;

    @BeforeEach
    void setUp() {
        controller = new KalendarzController(kalendarzService, authService);
    }

    @Test
    void pobierzKalendarzBezNaglowkaAuthUruchamiaTrybGoscia() {
        when(kalendarzService.zbudujKalendarz(any())).thenReturn(new WidokKalendarza());
        LocalDate ref = LocalDate.of(2026, 12, 10);

        ResponseEntity<WidokKalendarza> response = controller.pobierzKalendarz(null, TypWidoku.TYGODNIOWY, ref, true);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        ArgumentCaptor<FiltrKalendarzaDTO> captor = ArgumentCaptor.forClass(FiltrKalendarzaDTO.class);
        verify(kalendarzService).zbudujKalendarz(captor.capture());

        FiltrKalendarzaDTO przekazanyFiltr = captor.getValue();
        assertNull(przekazanyFiltr.getUzytkownikId());
        assertNull(przekazanyFiltr.getRolaModuluUzytkownikow());
        assertFalse(przekazanyFiltr.isTylkoMoje());
        assertEquals(TypWidoku.TYGODNIOWY, przekazanyFiltr.getTypWidoku());
        verifyNoInteractions(authService);
    }

    @Test
    void pobierzKalendarzZPoprawnaSesjaPrzekazujeDaneUzytkownika() {
        UUID sessionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        AuthenticatedUserDto session = mock(AuthenticatedUserDto.class);
        when(session.id()).thenReturn(userId);
        when(session.role()).thenReturn(Role.PARTICIPANT);

        when(authService.validateSession(sessionId)).thenReturn(session);
        when(kalendarzService.zbudujKalendarz(any())).thenReturn(new WidokKalendarza());

        controller.pobierzKalendarz("Bearer " + sessionId, TypWidoku.MIESIECZNY, null, true);

        ArgumentCaptor<FiltrKalendarzaDTO> captor = ArgumentCaptor.forClass(FiltrKalendarzaDTO.class);
        verify(kalendarzService).zbudujKalendarz(captor.capture());

        assertEquals(userId, captor.getValue().getUzytkownikId());
        assertEquals(Role.PARTICIPANT, captor.getValue().getRolaModuluUzytkownikow());
        assertTrue(captor.getValue().isTylkoMoje());
    }

    @Test
    void pobierzHarmonogramBezTokenaZwraca401Unauthorized() {
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> controller.pobierzHarmonogram(null, null, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        verifyNoInteractions(kalendarzService);
    }

    @Test
    void pobierzHarmonogramZWygaslaSesjaZwraca401Unauthorized() {
        UUID expiredSession = UUID.randomUUID();
        when(authService.validateSession(expiredSession)).thenThrow(new InvalidSessionException());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> controller.pobierzHarmonogram("Bearer " + expiredSession, null, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        verifyNoInteractions(kalendarzService);
    }

    @Test
    void pobierzHarmonogramZNiepoprawnymFormatemUuidZwraca401Unauthorized() {
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> controller.pobierzHarmonogram("Bearer nie-poprawny-uuid", null, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        verifyNoInteractions(authService);
    }

    @Test
    void pobierzHarmonogramZPoprawnaSesjaZwraca200() {
        UUID sessionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        LocalDate od = LocalDate.of(2026, 12, 7);
        LocalDate doDaty = LocalDate.of(2026, 12, 13);

        AuthenticatedUserDto session = mock(AuthenticatedUserDto.class);
        when(session.id()).thenReturn(userId);
        when(session.role()).thenReturn(Role.ORGANIZER);

        when(authService.validateSession(sessionId)).thenReturn(session);
        Harmonogram expected = new Harmonogram();
        when(kalendarzService.zbudujHarmonogram(userId, Role.ORGANIZER, od, doDaty)).thenReturn(expected);

        ResponseEntity<Harmonogram> response = controller.pobierzHarmonogram("Bearer " + sessionId, od, doDaty);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(expected, response.getBody());
    }
}