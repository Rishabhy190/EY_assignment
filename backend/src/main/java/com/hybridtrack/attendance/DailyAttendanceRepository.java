package com.hybridtrack.attendance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyAttendanceRepository extends JpaRepository<DailyAttendance, DailyAttendance.Key> {

    List<DailyAttendance> findByIdUserIdAndIdWorkDateBetweenOrderByIdWorkDate(UUID userId, LocalDate from,
                                                                              LocalDate to);

    List<DailyAttendance> findByIdUserIdInAndIdWorkDateBetween(Collection<UUID> userIds, LocalDate from,
                                                               LocalDate to);

    List<DailyAttendance> findByIdUserIdInAndIdWorkDate(Collection<UUID> userIds, LocalDate date);
}
