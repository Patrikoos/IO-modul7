package pl.eduevent.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ustawienia kanału e-mail Modułu 7 ({@code eduevent.notifications.email.*}).
 * Wysyłka SMTP włącza się, gdy podano {@code smtp.host} (zmienna środowiskowa {@code MAIL_HOST}).
 */
@ConfigurationProperties(prefix = "eduevent.notifications.email")
public record NotificationMailProperties(
        String from,
        String appUrl,
        Smtp smtp
) {
    public NotificationMailProperties {
        if (from == null || from.isBlank()) {
            from = "EduEvent <noreply@eduevent.local>";
        }
        if (appUrl == null || appUrl.isBlank()) {
            appUrl = "http://localhost:5173";
        }
        if (smtp == null) {
            smtp = new Smtp(null, 587, null, null, true, true);
        }
    }

    public record Smtp(
            String host,
            Integer port,
            String username,
            String password,
            Boolean auth,
            Boolean starttls
    ) {
        public Smtp {
            if (port == null) {
                port = 587;
            }
            if (auth == null) {
                auth = true;
            }
            if (starttls == null) {
                starttls = true;
            }
        }
    }
}
