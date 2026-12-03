package pl.eduevent.users.api;

public class InvalidSessionException extends RuntimeException {
    public InvalidSessionException() {
        super("Wymagana jest ważna sesja.");
    }
}
