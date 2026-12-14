package com.hybridtrack.attendance;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DailyAttendanceRepository extends JpaRepository<DailyAttendance, DailyAttendance.Key> {

    List<DailyAttendance> findByIdUserIdAndIdWorkDateBetweenOrderByIdWorkDate(UUID userId, LocalDate from,
                                                                              LocalDate to);

    List<DailyAttendance> findByIdUserIdInAndIdWorkDateBetween(Collection<UUID> userIds, LocalDate from,
                                                               LocalDate to);

    List<DailyAttendance> findByIdUserIdInAndIdWorkDate(Collection<UUID> userIds, LocalDate date);

    /**
     * Set-based ABSENT marking for one office and day: one INSERT for all users instead of a loop.
     * Users who already have a row (any activity) are left untouched, which makes it idempotent.
     */
    @Modifying
    @Query(value = """
            insert into daily_attendance (user_id, work_date, status, late, updated_at)
            select u.id, :date, 'ABSENT', false, :now
            from app_user u
            where u.home_office_id = :officeId and u.created_at < :dayEnd
            on conflict (user_id, work_date) do nothing
            """, nativeQuery = true)
    int insertAbsentees(@Param("officeId") UUID officeId, @Param("date") LocalDate date,
                        @Param("dayEnd") Instant dayEnd, @Param("now") Instant now);
}
