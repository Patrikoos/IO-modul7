package pl.eduevent.users.api;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Nieprawidłowy login lub hasło.");
    }
}
