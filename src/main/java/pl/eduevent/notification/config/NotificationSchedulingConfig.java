package pl.eduevent.notification.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "eduevent.notifications.reminders.enabled", havingValue = "true", matchIfMissing = true)
class NotificationSchedulingConfig {
}
