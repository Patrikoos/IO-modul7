package pl.eduevent.users.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import pl.eduevent.users.api.InvalidInputException;
import pl.eduevent.users.api.Role;

class UserTest {
    private final User user = new User(UUID.randomUUID(), "anna", "encoded-value",
            "Anna", "Żuk", "anna@uw.pl", Role.PARTICIPANT);

    @Test
    void changesOnlyValidatedAccountData() {
        UUID id = user.getId();
        user.changeLogin("  ANIA ");
        user.updateProfile(" Joanna ", " Kowalska ", " Joanna@UW.PL ");
        user.changeRole(Role.ORGANIZER);
        user.changePassword("new-encoded-value");
        assertEquals(id, user.getId());
        assertEquals("ania", user.getLogin());
        assertEquals("Joanna", user.getFirstName());
        assertEquals("Kowalska", user.getLastName());
        assertEquals("joanna@uw.pl", user.getEmail());
        assertEquals(Role.ORGANIZER, user.getRole());
        assertEquals("new-encoded-value", user.getPasswordHash());
        assertFalse(user.toString().contains(user.getPasswordHash()));
    }

    @Test
    void invalidInputLeavesUserUnchanged() {
        assertThrows(InvalidInputException.class, () -> user.updateProfile("Nowe", "Dane", "invalid"));
        assertThrows(InvalidInputException.class, () -> user.changeLogin("x"));
        assertThrows(IllegalArgumentException.class, () -> user.changePassword(""));
        assertEquals("Anna", user.getFirstName());
        assertEquals("Żuk", user.getLastName());
        assertEquals("anna@uw.pl", user.getEmail());
        assertEquals("anna", user.getLogin());
        assertEquals("encoded-value", user.getPasswordHash());
    }
}
