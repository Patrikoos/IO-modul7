package pl.eduevent.users.api;

public class AccessDeniedException extends RuntimeException {
    public AccessDeniedException() {
        super("Brak uprawnień do operacji.");
    }
}
