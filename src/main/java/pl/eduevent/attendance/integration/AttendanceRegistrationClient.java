package pl.eduevent.attendance.integration;

import java.util.List;
import java.util.UUID;

//Dane z modułu 4 potrzebne do obsługi obecności
public interface AttendanceRegistrationClient {
    List<UUID> findConfirmedParticipantIds(UUID eventId);

    // Sprawdza i blokuje potwierdzony zapis do końca transakcji oznaczania obecności
    boolean lockConfirmedRegistration(UUID eventId, UUID participantId);
}
