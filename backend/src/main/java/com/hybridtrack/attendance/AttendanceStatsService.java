package com.hybridtrack.attendance;

import com.hybridtrack.attendance.AttendanceStatsRepository.DateStatusRow;
import com.hybridtrack.attendance.AttendanceStatsRepository.OfficeDayRow;
import com.hybridtrack.attendance.AttendanceStatsRepository.UserTotalsRow;
import com.hybridtrack.common.config.PolicyProperties;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read API over the daily read model, used by analytics and outlier detection. */
@Service
@Transactional(readOnly = true)
public class AttendanceStatsService {

    private final AttendanceStatsRepository stats;
    private final DailyAttendanceRepository daily;
    private final PolicyProperties policy;

    public AttendanceStatsService(AttendanceStatsRepository stats, DailyAttendanceRepository daily,
                                  PolicyProperties policy) {
        this.stats = stats;
        this.daily = daily;
        this.policy = policy;
    }

    public Map<UUID, AttendanceTotals> totalsForUsers(Collection<UUID> userIds, LocalDate from, LocalDate to) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return stats.totalsForUsers(userIds, from, to, workingDayNumbers()).stream()
                .map(AttendanceStatsService::toTotals)
                .collect(Collectors.toMap(AttendanceTotals::userId, Function.identity()));
    }

    public List<AttendanceTotals> totalsForAllTeamMembers(LocalDate from, LocalDate to) {
        return stats.totalsForAllTeamMembers(from, to, workingDayNumbers()).stream()
                .map(AttendanceStatsService::toTotals)
                .toList();
    }

    public List<DateStatusRow> dailyStatusCounts(Collection<UUID> userIds, LocalDate from, LocalDate to) {
        return userIds.isEmpty() ? List.of() : stats.dailyStatusCounts(userIds, from, to, workingDayNumbers());
    }

    public List<DateStatusRow> weeklyStatusCounts(LocalDate from, LocalDate to) {
        return stats.weeklyStatusCounts(from, to, workingDayNumbers());
    }

    public List<OfficeDayRow> officeHeadcounts(LocalDate from, LocalDate to) {
        return stats.officeHeadcounts(from, to, workingDayNumbers());
    }

    public List<DailyAttendance> dailyRecords(UUID userId, LocalDate from, LocalDate to) {
        return daily.findByIdUserIdAndIdWorkDateBetweenOrderByIdWorkDate(userId, from, to);
    }

    public List<DailyAttendance> recordsOn(Collection<UUID> userIds, LocalDate date) {
        return userIds.isEmpty() ? List.of() : daily.findByIdUserIdInAndIdWorkDate(userIds, date);
    }

    private List<Integer> workingDayNumbers() {
        return policy.workingDays().stream().map(DayOfWeek::getValue).toList();
    }

    private static AttendanceTotals toTotals(UserTotalsRow r) {
        return new AttendanceTotals(r.getUserId(), r.getTeamId(), r.getRecordedDays(), r.getWfoDays(), r.getWfhDays(),
                r.getAbsentDays(), r.getPendingDays(), r.getLateDays(), r.getWfoMinutes(), r.getWfoDaysWithHours());
    }
}
