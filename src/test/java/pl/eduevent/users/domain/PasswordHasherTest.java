package pl.eduevent.users.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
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
    void verifiesExistingPbkdf2HashesBeyondTheBcryptLimit() {
        String password = "ą".repeat(37);
        var legacy = new Pbkdf2PasswordEncoder("", 16, 600_000,
                Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
        String hash = "{pbkdf2-sha256}" + legacy.encode(password);
        assertTrue(hasher.verifyPassword(password, hash));
        assertFalse(hasher.verifyPassword(password + "a", hash));
    }
}
