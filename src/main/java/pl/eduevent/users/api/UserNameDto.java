package pl.eduevent.users.api;

import java.util.UUID;

/** Dane nazwiskowe dla modułów wydarzeń, katalogu i obecności. */
public record UserNameDto(UUID id, String firstName, String lastName) {}
