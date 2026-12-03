package pl.eduevent.users.api;

import java.util.UUID;

/** Dane konta widoczne na liście administratora. */
public record AdminUserDto(UUID id, String login, String firstName, String lastName, String email, Role role) {}
