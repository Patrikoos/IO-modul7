package pl.eduevent.users.api;

import java.util.UUID;

/** Dane odbiorcy dla modułu powiadomień. */
public record UserContactDto(UUID id, String email) {}
