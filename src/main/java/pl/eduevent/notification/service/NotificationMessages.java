package pl.eduevent.notification.service;

import pl.eduevent.event.dto.EventResponse;
import pl.eduevent.notification.model.NotificationType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Szablony treści powiadomień (tytuł i wiadomość) dla poszczególnych typów.
 */
final class NotificationMessages {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int MAX_TITLE_LENGTH = 255;

    private NotificationMessages() {
    }

    record EventInfo(String title, LocalDate date, LocalTime time, String location) {
        static EventInfo from(EventResponse event) {
            return new EventInfo(event.title(), event.date(), event.time(), event.location());
        }
    }

    record Content(String title, String message) {
    }

    static Content of(NotificationType type, EventInfo event) {
        String name = "„" + safe(event.title()) + "”";
        String when = describeWhen(event);
        return switch (type) {
            case REGISTRATION_CONFIRMED -> content(
                    "Potwierdzenie zapisu: " + safe(event.title()),
                    "Twój zapis na wydarzenie " + name + " został potwierdzony." + when);
            case WAITLIST_PROMOTED -> content(
                    "Zwolniło się miejsce: " + safe(event.title()),
                    "Twój zapis na wydarzenie " + name + " został przeniesiony z listy rezerwowej na listę uczestników." + when);
            case EVENT_PUBLISHED -> content(
                    "Nowe wydarzenie: " + safe(event.title()),
                    "Opublikowano wydarzenie " + name + "." + when);
            case EVENT_UPDATED -> content(
                    "Zmiana terminu lub miejsca: " + safe(event.title()),
                    "Organizator zmienił szczegóły wydarzenia " + name + ". Aktualne dane:" + when);
            case EVENT_CANCELLED -> content(
                    "Odwołano wydarzenie: " + safe(event.title()),
                    "Wydarzenie " + name + ", na które masz zapis, zostało odwołane. Zapis został anulowany.");
            case EVENT_REMINDER -> content(
                    "Przypomnienie: " + safe(event.title()),
                    "Przypominamy o wydarzeniu " + name + ", na które masz zapis." + when);
        };
    }

    private static String describeWhen(EventInfo event) {
        StringBuilder text = new StringBuilder();
        if (event.date() != null) {
            text.append(" Termin: ").append(DATE.format(event.date()));
            if (event.time() != null) {
                text.append(", godz. ").append(TIME.format(event.time()));
            }
            text.append('.');
        }
        if (event.location() != null && !event.location().isBlank()) {
            text.append(" Miejsce: ").append(event.location().trim()).append('.');
        }
        return text.toString();
    }

    private static Content content(String title, String message) {
        String trimmedTitle = title.length() > MAX_TITLE_LENGTH ? title.substring(0, MAX_TITLE_LENGTH) : title;
        return new Content(trimmedTitle, message);
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "bez tytułu" : value.trim();
    }
}
