package pl.eduevent.users.api;

/** Komplet edytowalnych danych osobowych właściciela sesji. */
public record UpdateProfileRequest(String firstName, String lastName, String email) {}
