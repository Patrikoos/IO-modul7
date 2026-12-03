package pl.eduevent.users.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaSessionRepository extends JpaRepository<SessionEntity, UUID> {
    @Modifying(flushAutomatically = true)
    @Query("delete from SessionEntity s where s.userId = :owner")
    void deleteAllByUserId(@Param("owner") UUID owner);

    @Modifying(flushAutomatically = true)
    @Query("update SessionEntity s set s.active = false where s.userId = :owner and s.active = true")
    void invalidateAllByUserId(@Param("owner") UUID owner);
}
