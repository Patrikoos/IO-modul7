package pl.eduevent.users.api;

public class AccountConflictException extends RuntimeException {
    public AccountConflictException() {
        super("Login lub adres e-mail jest już zajęty.");
    }
}
