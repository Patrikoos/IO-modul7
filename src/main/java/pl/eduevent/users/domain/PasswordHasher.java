package pl.eduevent.users.domain;

import java.util.Objects;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class PasswordHasher {
    private final BCryptPasswordEncoder encoder;

    public PasswordHasher(BCryptPasswordEncoder encoder) {
        this.encoder = Objects.requireNonNull(encoder);
    }

    public String toHash(String password) {
        return encoder.encode(UserValidation.password(password));
    }

    public boolean verifyPassword(String password, String hash) {
        return hash != null && hash.startsWith("$2")
                && UserValidation.canVerifyPassword(password) && encoder.matches(password, hash);
    }
}
