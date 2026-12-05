package pl.eduevent.notification.exception;

import java.time.Instant;

/**
 * Ujednolicony format odpowiedzi błędu dla Modułu 7 (Powiadomienia).
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path
) {
    public static ApiErrorResponse of(int status, String error, String message, String path) {
        return new ApiErrorResponse(Instant.now(), status, error, message, path);
    }
}
