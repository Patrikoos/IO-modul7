package pl.eduevent.users.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import pl.eduevent.users.api.Role;

@Entity
@Table(name = "users")
public class UserEntity {
    @Id
    UUID id;

    @Column(name = "is_active", nullable = false, insertable = false, updatable = false)
    boolean active = true;

    @Column(nullable = false, length = 64)
    String login;

    @Column(name = "password_hash", nullable = false)
    String passwordHash;

    @Column(name = "first_name", nullable = false, length = 100)
    String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    String lastName;

    @Column(nullable = false, length = 254)
    String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    Role role;

    protected UserEntity() { }
}
