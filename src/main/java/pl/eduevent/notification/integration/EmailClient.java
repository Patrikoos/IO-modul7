package pl.eduevent.notification.integration;

/**
 * Kanał e-mail (wersja rozszerzona Modułu 7).
 */
public interface EmailClient {

    void send(String recipientEmail, String subject, String body);
}
