package pl.eduevent.users.api;

import java.util.UUID;

/** Login konta udostępniany zaufanym modułom. */
public record UserLoginDto(UUID id, String login) {}