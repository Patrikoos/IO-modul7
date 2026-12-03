package pl.eduevent.users.domain;

import java.beans.Transient;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class Session {
    private final UUID id;
    private final UUID userId;
    private final Instant createdAt;
    private Instant expiresAt;
    private boolean active;

    public Session(UUID id, UUID userId, Instant createdAt, Instant expiresAt, boolean active) {
        this.id = Objects.requireNonNull(id);
        this.userId = Objects.requireNonNull(userId);
        this.createdAt = Objects.requireNonNull(createdAt);
        changeExpires(expiresAt);
        this.active = active;
    }

    public boolean isValid(Instant now) {
        return active && !now.isBefore(createdAt) && now.isBefore(expiresAt);
    }

    public void changeExpires(Instant expiresAt) {
        if (!Objects.requireNonNull(expiresAt).isAfter(createdAt)) {
            throw new IllegalArgumentException("Sesja musi wygasnąć po chwili jej utworzenia.");
        }
        this.expiresAt = expiresAt;
    }

    public void invalidate() {
        active = false;
    }

    @Transient
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isActive() { return active; }
}
