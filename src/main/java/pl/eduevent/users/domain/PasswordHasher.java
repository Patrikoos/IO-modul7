package pl.eduevent.users.domain;

import java.util.Objects;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

public final class PasswordHasher {
    private static final String PREFIX = "{pbkdf2-sha256}";
    private static final Pbkdf2PasswordEncoder LEGACY = new Pbkdf2PasswordEncoder("", 16, 600_000,
            Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
    private final BCryptPasswordEncoder encoder;

    public PasswordHasher(BCryptPasswordEncoder encoder) {
        this.encoder = Objects.requireNonNull(encoder);
    }

    public String toHash(String password) {
        return encoder.encode(UserValidation.password(password));
    }

    public boolean verifyPassword(String password, String hash) {
        if (!UserValidation.canVerifyPassword(password) || hash == null) {
            return false;
        }
        if (hash.startsWith(PREFIX)) {
            return LEGACY.matches(password, hash.substring(PREFIX.length()));
        }
        return hash.startsWith("$2") && UserValidation.fitsBcrypt(password) && encoder.matches(password, hash);
    }
}
