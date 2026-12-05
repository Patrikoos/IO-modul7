package pl.eduevent.eventRegistration.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pl.eduevent.event.model.Event;
import pl.eduevent.eventRegistration.domain.Registration;
import pl.eduevent.eventRegistration.domain.RegistrationStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RegistrationRepository extends JpaRepository<Registration, UUID> {
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select event from Event event where event.id = :eventId")
    Optional<Event> lockEvent(@Param("eventId") UUID eventId);
    
    @Query("select event from Event event where event.id = :eventId")
    Optional<Event> findEvent(@Param("eventId") UUID eventId);
    
    Optional<Registration> findByEventIdAndUserId(UUID eventId, UUID userId);
    
    long countByEventIdAndStatus(UUID eventId, RegistrationStatus status);
    
    Optional<Registration> findFirstByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
            UUID eventId,
            RegistrationStatus status
    );
    
    List<Registration> findAllByEventIdAndStatusOrderByRegisteredAtAscIdAsc(
            UUID eventId,
            RegistrationStatus status
    );
}
