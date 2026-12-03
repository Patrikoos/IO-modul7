package pl.eduevent.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Inicjalizator danych deweloperskich — aktywny WYŁĄCZNIE w profilu "dev"
 * oraz po jawnym ustawieniu flagi eduevent.dev.stub-auth=true.
 * Zapewnia istnienie demonstracyjnego organizatora o UUID zgodnym z StubCurrentUserProvider,
 * aby testy w Swaggerze / UI (POST /api/events) nie kończyły się błędem klucza obcego.
 */
@Slf4j
@Component
@Profile("dev & !standalone")
@ConditionalOnProperty(name = "eduevent.dev.stub-auth", havingValue = "true")
public class DevDataInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final UUID defaultOrganizerId;

    public DevDataInitializer(
            JdbcTemplate jdbcTemplate,
            @Value("${eduevent.dev.default-organizer-id:00000000-0000-0000-0000-000000000001}") UUID defaultOrganizerId
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.defaultOrganizerId = defaultOrganizerId;
    }

    @Override
    public void run(ApplicationArguments args) {
        int inserted = jdbcTemplate.update(
                """
                INSERT INTO users (id, email, password_hash, first_name, last_name, role, is_active)
                VALUES (?, 'organizer.dev@eduevent.local', 'DEV_NO_PASSWORD_HASH', 'Jan', 'Organizator', 'ORGANIZER', TRUE)
                ON CONFLICT (id) DO NOTHING
                """,
                defaultOrganizerId
        );
        if (inserted > 0) {
            log.info("[DevDataInitializer] Dodano demonstracyjnego organizatora (id={}) do tabeli users.", defaultOrganizerId);
        }
    }
}
