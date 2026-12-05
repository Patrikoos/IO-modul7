package pl.eduevent.eventRegistration.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pl.eduevent.eventRegistration.api.RegistrationListResponse;
import pl.eduevent.eventRegistration.api.RegistrationResponse;
import pl.eduevent.eventRegistration.domain.RegistrationStatus;
import pl.eduevent.eventRegistration.exception.RegistrationNotFoundException;
import pl.eduevent.eventRegistration.service.RegistrationService;

import java.util.UUID;

@RestController
@RequestMapping("/api/events/{eventId}/registrations")
public class RegistrationController {
    
    private final RegistrationService registrationService;
    
    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }
    
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@PathVariable("eventId") UUID eventId) {
        return registrationService.register(eventId);
    }
    
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable("eventId") UUID eventId) {
        registrationService.cancelRegistration(eventId);
    }
    
    @GetMapping("/me")
    public ResponseEntity<RegistrationResponse> getCurrentUserRegistration(
            @PathVariable("eventId") UUID eventId) {
        try {
            return ResponseEntity.ok(registrationService.getCurrentUserRegistration(eventId));
        } catch (RegistrationNotFoundException ex) {
            return ResponseEntity.noContent().build();
        }
    }
    
    @GetMapping
    public RegistrationListResponse getEventRegistrations(
            @PathVariable("eventId") UUID eventId,
            @RequestParam(value = "status", required = false) RegistrationStatus status) {
        return registrationService.getEventRegistrations(eventId, status);
    }

    @PostMapping("/{userId}/promote")
    public RegistrationResponse promoteFromWaitingList(
            @PathVariable("eventId") UUID eventId,
            @PathVariable("userId") UUID userId) {
        return registrationService.promoteFromWaitingList(eventId, userId);
    }

}
