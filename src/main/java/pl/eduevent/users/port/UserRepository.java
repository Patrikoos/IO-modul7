package pl.eduevent.users.port;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import pl.eduevent.users.domain.User;

public interface UserRepository {
    User save(User user);

    void deleteById(UUID id);

    Optional<User> findById(UUID id);

    Optional<User> findByLogin(String login);

    Optional<User> findByEmail(String email);

    /** Pobiera konto i blokuje jego zapis do końca transakcji wywołującej. */
    Optional<User> findByIdForUpdate(UUID id);

    /** Synchronizuje sprawdzenie hasła i utworzenie sesji ze zmianą hasła konta. */
    Optional<User> findByLoginForUpdate(String login);

    List<User> findAll();

    List<User> findAllById(Collection<UUID> ids);
}
