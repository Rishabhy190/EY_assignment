package com.hybridtrack.attendance;

import com.hybridtrack.attendance.domain.WorkMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceSessionRepository extends JpaRepository<AttendanceSession, UUID> {

    Optional<AttendanceSession> findByUserIdAndModeAndEndedAtIsNull(UUID userId, WorkMode mode);

    List<AttendanceSession> findByUserIdAndEndedAtIsNull(UUID userId);

    List<AttendanceSession> findByUserIdAndWorkDateOrderByStartedAt(UUID userId, LocalDate workDate);

    List<AttendanceSession> findByUserIdInAndEndedAtIsNullAndWorkDateLessThanEqual(Collection<UUID> userIds,
                                                                                LocalDate workDate);

    List<AttendanceSession> findByUserIdInAndWorkDate(Collection<UUID> userIds, LocalDate workDate);
}
