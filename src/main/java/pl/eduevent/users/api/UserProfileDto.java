package pl.eduevent.users.api;

import java.util.UUID;

/** Dane konta zwracane jego właścicielowi. */
public record UserProfileDto(UUID id, String login, String firstName, String lastName, String email, Role role) {}
