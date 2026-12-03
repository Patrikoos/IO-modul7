package pl.eduevent.users.infrastructure.security;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pl.eduevent.users.domain.PasswordHasher;

@Configuration(proxyBeanMethods = false)
class AccountSecurityConfiguration {
    @Bean
    Clock userSessionClock() {
        return Clock.systemUTC();
    }

    @Bean
    PasswordHasher accountPasswordHasher() {
        return new PasswordHasher(new BCryptPasswordEncoder(12));
    }
}
