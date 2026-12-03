package pl.eduevent.users.domain;

import java.beans.Transient;
import java.util.Objects;
import java.util.UUID;
import pl.eduevent.users.api.Role;

public final class User {
    private final UUID id;
    private final boolean active;
    private String login;
    private String passwordHash;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;

    public User(UUID id, String login, String passwordHash, String firstName, String lastName,
                String email, Role role) {
        this(id, login, passwordHash, firstName, lastName, email, role, true);
    }

    public User(UUID id, String login, String passwordHash, String firstName, String lastName,
                String email, Role role, boolean active) {
        this.id = Objects.requireNonNull(id);
        this.active = active;
        changeLogin(login);
        changePassword(passwordHash);
        updateProfile(firstName, lastName, email);
        changeRole(role);
    }

    public void changeLogin(String newLogin) {
        login = UserValidation.login(newLogin);
    }

    public void changePassword(String newPasswordHash) {
        if (newPasswordHash == null || newPasswordHash.isBlank()) {
            throw new IllegalArgumentException("Wymagany skrót hasła.");
        }
        passwordHash = newPasswordHash;
    }

    public void updateProfile(String firstName, String lastName, String email) {
        String validFirstName = UserValidation.name(firstName);
        String validLastName = UserValidation.name(lastName);
        String validEmail = UserValidation.email(email);
        this.firstName = validFirstName;
        this.lastName = validLastName;
        this.email = validEmail;
    }

    public void changeRole(Role role) {
        this.role = Objects.requireNonNull(role);
    }

    public UUID getId() { return id; }
    public boolean isActive() { return active; }
    public String getLogin() { return login; }
    @Transient
    public String getPasswordHash() { return passwordHash; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
}
