package com.hybridtrack.attendance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceEventRepository extends JpaRepository<AttendanceEvent, UUID> {

    List<AttendanceEvent> findTop20ByUserIdAndOccurredAtAfterOrderByOccurredAtDesc(UUID userId, Instant after);
}
