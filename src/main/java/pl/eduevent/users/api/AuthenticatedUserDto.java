package pl.eduevent.users.api;

import java.util.UUID;

/** Tożsamość i aktualna rola właściciela ważnej sesji. */
public record AuthenticatedUserDto(UUID id, Role role) {}
