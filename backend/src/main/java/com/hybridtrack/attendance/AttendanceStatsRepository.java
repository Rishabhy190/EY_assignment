package com.hybridtrack.attendance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Aggregations over the daily read model, done in SQL (GROUP BY + FILTER) so only small result sets
 * travel to the application. Only working days ({@code :dows}, ISO day-of-week numbers) are counted.
 */
public interface AttendanceStatsRepository extends Repository<DailyAttendance, DailyAttendance.Key> {

    interface UserTotalsRow {
        UUID getUserId();

        UUID getTeamId();

        int getRecordedDays();

        int getWfoDays();

        int getWfhDays();

        int getAbsentDays();

        int getPendingDays();

        int getLateDays();

        long getWfoMinutes();

        int getWfoDaysWithHours();
    }

    interface DateStatusRow {
        LocalDate getDay();

        String getStatus();

        int getTotal();
    }

    interface OfficeDayRow {
        UUID getOfficeId();

        LocalDate getDay();

        int getHeadcount();
    }

    String TOTALS_COLUMNS = """
            d.user_id as userId, u.team_id as teamId,
            count(*) as recordedDays,
            count(*) filter (where d.status = 'WFO') as wfoDays,
            count(*) filter (where d.status = 'WFH') as wfhDays,
            count(*) filter (where d.status = 'ABSENT') as absentDays,
            count(*) filter (where d.status = 'PENDING_REVIEW') as pendingDays,
            count(*) filter (where d.late) as lateDays,
            coalesce(sum(d.worked_minutes) filter (where d.status = 'WFO' and d.worked_minutes is not null), 0) as wfoMinutes,
            count(*) filter (where d.status = 'WFO' and d.worked_minutes is not null) as wfoDaysWithHours
            """;

    @Query(value = "select " + TOTALS_COLUMNS + """
            from daily_attendance d join app_user u on u.id = d.user_id
            where d.user_id in (:userIds)
              and d.work_date between :fromDate and :toDate
              and cast(extract(isodow from d.work_date) as int) in (:dows)
            group by d.user_id, u.team_id
            """, nativeQuery = true)
    List<UserTotalsRow> totalsForUsers(@Param("userIds") Collection<UUID> userIds, @Param("fromDate") LocalDate from,
                                       @Param("toDate") LocalDate to, @Param("dows") Collection<Integer> dows);

    @Query(value = "select " + TOTALS_COLUMNS + """
            from daily_attendance d join app_user u on u.id = d.user_id
            where u.team_id is not null
              and d.work_date between :fromDate and :toDate
              and cast(extract(isodow from d.work_date) as int) in (:dows)
            group by d.user_id, u.team_id
            """, nativeQuery = true)
    List<UserTotalsRow> totalsForAllTeamMembers(@Param("fromDate") LocalDate from, @Param("toDate") LocalDate to,
                                                @Param("dows") Collection<Integer> dows);

    @Query(value = """
            select d.work_date as day, d.status as status, count(*) as total
            from daily_attendance d
            where d.user_id in (:userIds)
              and d.work_date between :fromDate and :toDate
              and cast(extract(isodow from d.work_date) as int) in (:dows)
            group by d.work_date, d.status
            order by d.work_date
            """, nativeQuery = true)
    List<DateStatusRow> dailyStatusCounts(@Param("userIds") Collection<UUID> userIds, @Param("fromDate") LocalDate from,
                                          @Param("toDate") LocalDate to, @Param("dows") Collection<Integer> dows);

    @Query(value = """
            select cast(date_trunc('week', d.work_date) as date) as day, d.status as status, count(*) as total
            from daily_attendance d join app_user u on u.id = d.user_id
            where u.team_id is not null
              and d.work_date between :fromDate and :toDate
              and cast(extract(isodow from d.work_date) as int) in (:dows)
            group by 1, d.status
            order by 1
            """, nativeQuery = true)
    List<DateStatusRow> weeklyStatusCounts(@Param("fromDate") LocalDate from, @Param("toDate") LocalDate to,
                                           @Param("dows") Collection<Integer> dows);

    @Query(value = """
            select d.office_id as officeId, d.work_date as day, count(*) as headcount
            from daily_attendance d
            where d.status = 'WFO' and d.office_id is not null
              and d.work_date between :fromDate and :toDate
              and cast(extract(isodow from d.work_date) as int) in (:dows)
            group by d.office_id, d.work_date
            """, nativeQuery = true)
    List<OfficeDayRow> officeHeadcounts(@Param("fromDate") LocalDate from, @Param("toDate") LocalDate to,
                                        @Param("dows") Collection<Integer> dows);
}
