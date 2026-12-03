package pl.eduevent.users.api;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Dane podawane podczas rejestracji uczestnika. */
public record RegisterRequest(
        String login,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
        String firstName,
        String lastName,
        String email) {
    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
