package pl.eduevent.users.infrastructure.persistence;

import pl.eduevent.users.domain.Session;
import pl.eduevent.users.domain.User;

final class PersistenceMapper {
    private PersistenceMapper() { }

    static UserEntity toEntity(User user) {
        UserEntity row = new UserEntity();
        row.id = user.getId();
        row.active = user.isActive();
        row.login = user.getLogin();
        row.passwordHash = user.getPasswordHash();
        row.firstName = user.getFirstName();
        row.lastName = user.getLastName();
        row.email = user.getEmail();
        row.role = user.getRole();
        return row;
    }

    static User toDomain(UserEntity row) {
        return User.restore(row.id, row.login, row.passwordHash, row.firstName, row.lastName, row.email, row.role, row.active);
    }

    static SessionEntity toEntity(Session session) {
        SessionEntity row = new SessionEntity();
        row.id = session.getId();
        row.userId = session.getUserId();
        row.createdAt = session.getCreatedAt();
        row.expiresAt = session.getExpiresAt();
        row.active = session.isActive();
        return row;
    }

    static Session toDomain(SessionEntity row) {
        return new Session(row.id, row.userId, row.createdAt, row.expiresAt, row.active);
    }
}
