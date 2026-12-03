package pl.eduevent.users.api;

import java.time.Instant;
import java.util.UUID;

/** Zwracany przy logowaniu. sessionId stanowi poświadczenie typu Bearer. */
public record SessionDto(UUID sessionId, Instant expiresAt) {
    @Override
    public String toString() {
        return "SessionDto[expiresAt=" + expiresAt + "]";
    }
}
