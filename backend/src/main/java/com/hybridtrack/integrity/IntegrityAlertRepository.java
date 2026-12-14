package com.hybridtrack.integrity;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IntegrityAlertRepository extends JpaRepository<IntegrityAlert, UUID> {

    List<IntegrityAlert> findByTeamIdAndStatusOrderByCreatedAtDesc(UUID teamId, AlertStatus status);

    List<IntegrityAlert> findTop50ByTeamIdOrderByCreatedAtDesc(UUID teamId);

    long countByStatus(AlertStatus status);

    long countByTeamIdAndStatus(UUID teamId, AlertStatus status);

    interface UserAlertCounts {
        UUID getUserId();

        long getRaised();

        long getRejected();
    }

    @Query("""
            select a.userId as userId,
                   count(a) as raised,
                   sum(case when a.status = com.hybridtrack.integrity.AlertStatus.REJECTED then 1 else 0 end) as rejected
            from IntegrityAlert a
            where a.userId in :userIds and a.createdAt >= :since
            group by a.userId
            """)
    List<UserAlertCounts> countsByUser(@Param("userIds") Collection<UUID> userIds, @Param("since") Instant since);
}
