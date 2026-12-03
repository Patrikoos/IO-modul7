package pl.eduevent.users.api;

public class AccountInUseException extends RuntimeException {
    public AccountInUseException() {
        super("Nie można usunąć konta powiązanego z innymi danymi.");
    }
}
