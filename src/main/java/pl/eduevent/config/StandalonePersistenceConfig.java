package pl.eduevent.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration(proxyBeanMethods = false)
@Profile("standalone")
@EntityScan("pl.eduevent.users.infrastructure.persistence")
@EnableJpaRepositories("pl.eduevent.users.infrastructure.persistence")
class StandalonePersistenceConfig {}
