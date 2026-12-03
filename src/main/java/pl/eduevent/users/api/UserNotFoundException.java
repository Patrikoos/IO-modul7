package pl.eduevent.users.api;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException() {
        super("Nie znaleziono konta.");
    }
}
