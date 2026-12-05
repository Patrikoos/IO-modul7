package pl.eduevent.eventRegistration.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "event_registrations",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_event_registrations_event_id_user_id",
                columnNames = {"event_id", "user_id"}
        ))
@Getter
public class Registration {
    
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    
    @Column(name = "event_id", nullable = false)
    private UUID eventId;
    
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    
    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RegistrationStatus status;
    
    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;
    
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    
    public Registration(UUID eventId, UUID userId) {
        this.eventId = eventId;
        this.userId = userId;
    }
    
    public Registration() {
    }
    
    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        
        if (registeredAt == null) {
            registeredAt = now;
        }
        
        updatedAt = now;
    }
    
    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
    
    public void renew() {
        this.registeredAt = Instant.now();
    }
}
