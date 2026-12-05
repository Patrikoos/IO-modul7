# Moduł 7 — Powiadomienia: przewodnik integracyjny

Moduł 7 tworzy powiadomienia in-app (tabela `notifications`) i po zatwierdzeniu transakcji wysyła je e-mailem na adres pobrany z Modułu 1. Kod znajduje się w pakiecie [`pl.eduevent.notification`](../src/main/java/pl/eduevent/notification/).

## Typy powiadomień

| Typ | Kto wyzwala | Odbiorcy |
|---|---|---|
| `REGISTRATION_CONFIRMED` | Moduł 4 po potwierdzeniu zapisu | wskazany uczestnik |
| `WAITLIST_PROMOTED` | Moduł 4 po przeniesieniu z listy rezerwowej | wskazany uczestnik |
| `EVENT_PUBLISHED` | Moduł 2 przy publikacji | osoby już zapisane (zwykle brak) |
| `EVENT_UPDATED` | Moduł 2 przy zmianie daty, godziny lub miejsca opublikowanego wydarzenia | zapisani (`CONFIRMED`) i lista rezerwowa (`WAITLIST`) |
| `EVENT_CANCELLED` | Moduł 2 przy usunięciu opublikowanego wydarzenia | zapisani i lista rezerwowa |
| `EVENT_REMINDER` | Harmonogram Modułu 7, codziennie o 8:00 | zapisani (`CONFIRMED`) na wydarzenia z następnego dnia |

## Moduł 2 — Wydarzenia

Bez zmian po stronie Modułu 2. Klasa `EventNotificationClientAdapter` implementuje kontrakt `pl.eduevent.event.integration.NotificationClient` i zastępuje stub `LoggingNotificationClient` (oznaczony `@Fallback`).

Przy usunięciu wydarzenia Moduł 2 woła `notifyEventCancelled` po `delete`, w tej samej transakcji. Moduł 7 odczytuje odbiorców, zanim zapisy znikną kaskadowo przy zatwierdzeniu, a powiadomienie o odwołaniu zapisuje z `event_id = NULL`. Pokrywa to test `NotificationIntegrationIT`.

## Moduł 4 — Zapisy i lista rezerwowa

Wstrzyknij `pl.eduevent.notification.api.INotificationService` i wywołaj w tej samej transakcji co zmianę zapisu:

```java
notificationService.notifyRegistrationConfirmed(userId, eventId); // zapis na listę główną
notificationService.notifyWaitlistPromoted(userId, eventId);      // awans z listy rezerwowej
```

Do czasu udostępnienia kontraktu Javy przez Moduł 4 odbiorcy są czytani bezpośrednio z tabeli `event_registrations` (`JdbcNotificationRegistrationClient`, `@Fallback`). Jeśli Moduł 4 dostarczy własny bean `NotificationRegistrationClient`, zastąpi on ten odczyt automatycznie.

## Moduł 1 — Użytkownicy

Adres e-mail odbiorcy pochodzi z `IUserProfile.findUserContact(userId)`. Endpointy `/api/notifications/**` wymagają nagłówka `Authorization: Bearer <sessionId>`, weryfikowanego przez `IAuth.validateSession`. Użytkownik widzi i oznacza wyłącznie własne powiadomienia.

## E-mail

Każde powiadomienie in-app jest też wysyłane e-mailem, po zatwierdzeniu transakcji i w osobnym wątku. Błąd wysyłki nie cofa powiadomienia in-app ani operacji innego modułu.

- Bez `MAIL_HOST` działa `LoggingEmailClient`, który tylko zapisuje wiadomość w logu.
- Z `MAIL_HOST` działa `SmtpEmailClient` (Spring Mail). Temat ma prefiks `[EduEvent]`, a stopka zawiera link do zakładki Powiadomienia.

Przykład dla Gmaila: `MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`, `MAIL_USERNAME=<adres>`, `MAIL_PASSWORD=<hasło aplikacji>`. Do testów lokalnych bez prawdziwej skrzynki: Mailpit (`MAIL_HOST=localhost`, `MAIL_PORT=1025`, `MAIL_SMTP_STARTTLS=false`, bez loginu), skrzynka pod `http://localhost:8025`.

## Konfiguracja

| Właściwość | Zmienna środowiskowa | Domyślnie |
|---|---|---|
| `eduevent.notifications.reminders.enabled` | `NOTIFICATION_REMINDERS_ENABLED` | `true` |
| `eduevent.notifications.reminders.cron` | `NOTIFICATION_REMINDERS_CRON` | `0 0 8 * * *` |
| `eduevent.notifications.email.enabled` | `NOTIFICATION_EMAIL_ENABLED` | `true` |
| `eduevent.notifications.email.from` | `MAIL_FROM` | `EduEvent <noreply@eduevent.local>` |
| `eduevent.notifications.email.app-url` | `APP_URL` | `http://localhost:5173` |
| `eduevent.notifications.email.smtp.host` | `MAIL_HOST` | pusto (tylko log) |
| `eduevent.notifications.email.smtp.port` | `MAIL_PORT` | `587` |
| `eduevent.notifications.email.smtp.username` / `password` | `MAIL_USERNAME` / `MAIL_PASSWORD` | pusto |
| `eduevent.notifications.email.smtp.auth` | `MAIL_SMTP_AUTH` | `true` (tylko gdy podano login) |
| `eduevent.notifications.email.smtp.starttls` | `MAIL_SMTP_STARTTLS` | `true` |
