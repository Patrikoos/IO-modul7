package pl.eduevent.users.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pl.eduevent.users.api.InvalidInputException;

class PasswordHasherTest {
    private final PasswordHasher hasher = new PasswordHasher(new BCryptPasswordEncoder(4));

    @Test
    void independentlySaltsHashesAndVerifiesExactInput() {
        String password = "  Hasło ze spacją  ";
        String hash = hasher.toHash(password);
        assertNotEquals(password, hash);
        assertNotEquals(hash, hasher.toHash(password));
        assertTrue(hasher.verifyPassword(password, hash));
        assertFalse(hasher.verifyPassword(password.strip(), hash));
    }

    @Test
    void rejectsUnencodableInputsDuringCreationAndVerification() {
        String password = "😀".repeat(17) + "abcd";
        String hash = hasher.toHash(password);
        assertTrue(hasher.verifyPassword(password, hash));
        assertFalse(hasher.verifyPassword(password + "a", hash));
        assertFalse(hasher.verifyPassword(null, hash));
        assertFalse(hasher.verifyPassword("😀".repeat(17) + "abce", hash));
        assertThrows(InvalidInputException.class, () -> hasher.toHash(password + "a"));
    }

    @Test
    void acceptsExistingBcryptPasswordsAndRejectsLegacyFormat() {
        var encoder = new BCryptPasswordEncoder(4);
        String longPassword = "ą".repeat(36);
        assertTrue(hasher.verifyPassword(longPassword, encoder.encode(longPassword)));
        assertTrue(hasher.verifyPassword("admin", encoder.encode("admin")));
        assertFalse(hasher.verifyPassword("admin", "{pbkdf2-sha256}" + "0".repeat(96)));
    }
}
