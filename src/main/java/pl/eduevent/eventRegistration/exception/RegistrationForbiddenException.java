package pl.eduevent.eventRegistration.exception;

public class RegistrationForbiddenException extends RuntimeException {
    public RegistrationForbiddenException(String message) {
        super(message);
    }
}
