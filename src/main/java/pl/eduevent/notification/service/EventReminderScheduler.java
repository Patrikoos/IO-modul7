package pl.eduevent.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pl.eduevent.notification.api.INotificationService;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Wyzwalacz przypomnień: raz dziennie tworzy powiadomienia o wydarzeniach odbywających się następnego dnia.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "eduevent.notifications.reminders.enabled", havingValue = "true", matchIfMissing = true)
public class EventReminderScheduler {

    private final INotificationService notificationService;
    private final Clock clock;

    @Scheduled(cron = "${eduevent.notifications.reminders.cron:0 0 8 * * *}")
    public void sendTomorrowReminders() {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        int created = notificationService.sendEventReminders(tomorrow);
        log.info("Moduł 7: utworzono {} przypomnień o wydarzeniach z dnia {}", created, tomorrow);
    }
}
