package com.hybridtrack.analytics;

import static com.hybridtrack.analytics.AnalyticsDtos.round;

import com.hybridtrack.analytics.AnalyticsDtos.DayRecord;
import com.hybridtrack.analytics.AnalyticsDtos.History;
import com.hybridtrack.analytics.AnalyticsDtos.MemberRow;
import com.hybridtrack.analytics.AnalyticsDtos.MemberToday;
import com.hybridtrack.analytics.AnalyticsDtos.OfficeUtilisation;
import com.hybridtrack.analytics.AnalyticsDtos.OrgOverview;
import com.hybridtrack.analytics.AnalyticsDtos.TeamComparison;
import com.hybridtrack.analytics.AnalyticsDtos.TeamMembers;
import com.hybridtrack.analytics.AnalyticsDtos.TeamSummary;
import com.hybridtrack.analytics.AnalyticsDtos.Totals;
import com.hybridtrack.analytics.AnalyticsDtos.TrendPoint;
import com.hybridtrack.analytics.AnalyticsDtos.WeeklyTrendPoint;
import com.hybridtrack.attendance.AttendanceStatsRepository.DateStatusRow;
import com.hybridtrack.attendance.AttendanceStatsRepository.OfficeDayRow;
import com.hybridtrack.attendance.AttendanceStatsService;
import com.hybridtrack.attendance.AttendanceTotals;
import com.hybridtrack.attendance.DailyAttendance;
import com.hybridtrack.common.config.PolicyProperties;
import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.integrity.IntegrityService;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.org.AccessPolicy;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.Team;
import com.hybridtrack.org.User;
import com.hybridtrack.outlier.OutlierService;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dashboards for the three roles. Every team-scoped method checks {@link AccessPolicy} first;
 * leadership methods return aggregates only and are cached (they are the most expensive and change slowly).
 */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    static final int DEFAULT_RANGE_DAYS = 30;
    static final int MAX_RANGE_DAYS = 366;

    private final AttendanceStatsService stats;
    private final OrgService orgService;
    private final OfficeService officeService;
    private final IntegrityService integrityService;
    private final OutlierService outlierService;
    private final AccessPolicy accessPolicy;
    private final PolicyProperties policy;
    private final Clock clock;

    public AnalyticsService(AttendanceStatsService stats, OrgService orgService, OfficeService officeService,
                            IntegrityService integrityService, OutlierService outlierService, AccessPolicy accessPolicy,
                            PolicyProperties policy, Clock clock) {
        this.stats = stats;
        this.orgService = orgService;
        this.officeService = officeService;
        this.integrityService = integrityService;
        this.outlierService = outlierService;
        this.accessPolicy = accessPolicy;
        this.policy = policy;
        this.clock = clock;
    }

    /** A validated date range; defaults to the last 30 days ending {@code defaultTo}. */
    public record Range(LocalDate from, LocalDate to) {
    }

    Range range(LocalDate from, LocalDate to, LocalDate defaultTo) {
        LocalDate end = to != null ? to : defaultTo;
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_RANGE_DAYS - 1L);
        if (start.isAfter(end) || ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw ApiException.badRequest("INVALID_RANGE", "'from' must be on or before 'to' and within "
                    + MAX_RANGE_DAYS + " days");
        }
        return new Range(start, end);
    }

    // ------------------------------------------------------------------ employee

    public History myHistory(CurrentUser viewer, LocalDate from, LocalDate to) {
        return history(orgService.getUser(viewer.id()), range(from, to, policy.today(clock)));
    }

    // ------------------------------------------------------------------ manager

    public History memberHistory(CurrentUser viewer, UUID teamId, UUID userId, LocalDate from, LocalDate to) {
        User member = accessPolicy.assertCanManageUser(viewer, userId);
        if (!teamId.equals(member.getTeamId())) {
            throw ApiException.notFound("Team member");
        }
        return history(member, range(from, to, policy.today(clock)));
    }

    public TeamSummary teamSummary(CurrentUser viewer, UUID teamId, LocalDate date) {
        accessPolicy.assertCanManageTeam(viewer, teamId);
        LocalDate day = date != null ? date : policy.today(clock);
        boolean isToday = day.equals(policy.today(clock));
        Team team = orgService.getTeam(teamId);
        List<User> members = orgService.teamMembers(teamId);
        Map<UUID, DailyAttendance> records = stats.recordsOn(ids(members), day).stream()
                .collect(Collectors.toMap(DailyAttendance::getUserId, Function.identity()));
        Map<UUID, String> officeNames = officeNames();

        List<MemberToday> statuses = new ArrayList<>();
        int wfo = 0, wfh = 0, pending = 0, absent = 0, notCheckedIn = 0, late = 0;
        for (User m : members) {
            DailyAttendance r = records.get(m.getId());
            String status = r != null ? r.getStatus().name() : (isToday ? "NOT_CHECKED_IN" : "NO_RECORD");
            switch (status) {
                case "WFO" -> wfo++;
                case "WFH" -> wfh++;
                case "PENDING_REVIEW" -> pending++;
                case "ABSENT" -> absent++;
                default -> notCheckedIn++;
            }
            if (r != null && r.isLate()) {
                late++;
            }
            statuses.add(new MemberToday(m.getId(), m.getFullName(), status, r == null ? null : r.getFirstCheckIn(),
                    r == null ? null : r.getWorkedMinutes(), r != null && r.isLate(),
                    r == null || r.getOfficeId() == null ? null : officeNames.get(r.getOfficeId())));
        }
        return new TeamSummary(teamId, team.getName(), day, members.size(), wfo, wfh, pending, absent, notCheckedIn,
                late, integrityService.openAlertCountForTeam(teamId), statuses);
    }

    public TeamMembers teamMembers(CurrentUser viewer, UUID teamId, LocalDate from, LocalDate to) {
        accessPolicy.assertCanManageTeam(viewer, teamId);
        Range r = range(from, to, completedUntil());
        List<User> members = orgService.teamMembers(teamId);
        Map<UUID, AttendanceTotals> totals = stats.totalsForUsers(ids(members), r.from(), r.to());
        Map<UUID, String> officeNames = officeNames();
        List<MemberRow> rows = members.stream()
                .map(m -> new MemberRow(m.getId(), m.getFullName(), officeNames.get(m.getHomeOfficeId()),
                        Totals.of(totals.getOrDefault(m.getId(), AttendanceTotals.empty(m.getId(), teamId)),
                                policy.wfoTargetPct())))
                .toList();
        return new TeamMembers(teamId, r.from(), r.to(), rows);
    }

    public List<TrendPoint> teamTrend(CurrentUser viewer, UUID teamId, int days) {
        accessPolicy.assertCanManageTeam(viewer, teamId);
        int span = Math.min(Math.max(days, 7), 90);
        LocalDate to = policy.today(clock);
        List<DateStatusRow> rows = stats.dailyStatusCounts(ids(orgService.teamMembers(teamId)),
                to.minusDays(span - 1L), to);
        Map<LocalDate, int[]> byDay = new TreeMap<>();
        for (DateStatusRow row : rows) {
            int[] c = byDay.computeIfAbsent(row.getDay(), d -> new int[4]);
            switch (row.getStatus()) {
                case "WFO" -> c[0] += row.getTotal();
                case "WFH" -> c[1] += row.getTotal();
                case "PENDING_REVIEW" -> c[2] += row.getTotal();
                default -> c[3] += row.getTotal();
            }
        }
        return byDay.entrySet().stream()
                .map(e -> new TrendPoint(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3]))
                .toList();
    }

    // ------------------------------------------------------------------ leadership (aggregates only)

    @Cacheable(cacheNames = "orgOverview", key = "#root.target.cacheKey(#from, #to)")
    public OrgOverview orgOverview(LocalDate from, LocalDate to) {
        Range r = range(from, to, completedUntil());
        List<AttendanceTotals> all = stats.totalsForAllTeamMembers(r.from(), r.to());
        int recorded = all.stream().mapToInt(AttendanceTotals::recordedDays).sum();
        int wfo = all.stream().mapToInt(AttendanceTotals::wfoDays).sum();
        int wfh = all.stream().mapToInt(AttendanceTotals::wfhDays).sum();
        int absent = all.stream().mapToInt(AttendanceTotals::absentDays).sum();
        int late = all.stream().mapToInt(AttendanceTotals::lateDays).sum();
        return new OrgOverview(r.from(), r.to(), orgService.allTeamMembers().size(), orgService.allTeams().size(),
                pct(wfo, recorded), pct(wfh, recorded), pct(absent, recorded), pct(late, recorded - absent),
                compliancePct(all), policy.wfoTargetPct(), integrityService.openAlertCount());
    }

    @Cacheable(cacheNames = "orgTrend", key = "#weeks")
    public List<WeeklyTrendPoint> orgTrend(int weeks) {
        int span = Math.min(Math.max(weeks, 4), 52);
        LocalDate to = completedUntil();
        LocalDate from = to.with(DayOfWeek.MONDAY).minusWeeks(span - 1L);
        Map<LocalDate, int[]> byWeek = new TreeMap<>();
        for (DateStatusRow row : stats.weeklyStatusCounts(from, to)) {
            int[] c = byWeek.computeIfAbsent(row.getDay(), d -> new int[4]);
            switch (row.getStatus()) {
                case "WFO" -> c[0] += row.getTotal();
                case "WFH" -> c[1] += row.getTotal();
                case "ABSENT" -> c[2] += row.getTotal();
                default -> c[3] += row.getTotal();
            }
        }
        return byWeek.entrySet().stream().map(e -> {
            int[] c = e.getValue();
            int total = c[0] + c[1] + c[2] + c[3];
            return new WeeklyTrendPoint(e.getKey(), pct(c[0], total), pct(c[1], total), pct(c[2], total));
        }).toList();
    }

    @Cacheable(cacheNames = "orgTeams", key = "#root.target.cacheKey(#from, #to)")
    public List<TeamComparison> orgTeams(LocalDate from, LocalDate to) {
        Range r = range(from, to, completedUntil());
        Map<UUID, List<AttendanceTotals>> byTeam = stats.totalsForAllTeamMembers(r.from(), r.to()).stream()
                .collect(Collectors.groupingBy(AttendanceTotals::teamId));
        List<User> allMembers = orgService.allTeamMembers();
        Map<UUID, Long> headcount = allMembers.stream().collect(Collectors.groupingBy(User::getTeamId, Collectors.counting()));
        List<Team> teams = orgService.allTeams();
        Map<UUID, User> managers = orgService.usersById(teams.stream().map(Team::getManagerId)
                .filter(Objects::nonNull).toList());

        return teams.stream().map(team -> {
            List<AttendanceTotals> t = byTeam.getOrDefault(team.getId(), List.of());
            int recorded = t.stream().mapToInt(AttendanceTotals::recordedDays).sum();
            int absent = t.stream().mapToInt(AttendanceTotals::absentDays).sum();
            User manager = managers.get(team.getManagerId());
            return new TeamComparison(team.getId(), team.getName(), manager == null ? null : manager.getFullName(),
                    headcount.getOrDefault(team.getId(), 0L).intValue(),
                    pct(t.stream().mapToInt(AttendanceTotals::wfoDays).sum(), recorded),
                    compliancePct(t),
                    pct(t.stream().mapToInt(AttendanceTotals::lateDays).sum(), recorded - absent),
                    pct(absent, recorded),
                    outlierService.countForTeam(team.getId()),
                    integrityService.openAlertCountForTeam(team.getId()));
        }).sorted(Comparator.comparingDouble(TeamComparison::wfoPct).reversed()).toList();
    }

    @Cacheable(cacheNames = "orgOffices", key = "#days")
    public List<OfficeUtilisation> orgOffices(int days) {
        int span = Math.min(Math.max(days, 7), 90);
        LocalDate today = policy.today(clock);
        LocalDate from = today.minusDays(span - 1L);
        Map<UUID, List<OfficeDayRow>> byOffice = stats.officeHeadcounts(from, today).stream()
                .collect(Collectors.groupingBy(OfficeDayRow::getOfficeId));
        long workingDays = from.datesUntil(today).filter(policy::isWorkingDay).count();

        return officeService.allOffices().stream().map(office -> {
            List<OfficeDayRow> rows = byOffice.getOrDefault(office.getId(), List.of());
            int todayCount = rows.stream().filter(r -> r.getDay().equals(today)).mapToInt(OfficeDayRow::getHeadcount).sum();
            List<OfficeDayRow> past = rows.stream().filter(r -> r.getDay().isBefore(today)).toList();
            double avg = workingDays == 0 ? 0 : past.stream().mapToInt(OfficeDayRow::getHeadcount).sum() / (double) workingDays;
            int peak = past.stream().mapToInt(OfficeDayRow::getHeadcount).max().orElse(0);
            return new OfficeUtilisation(office.getId(), office.getName(), office.getCapacity(), todayCount, round(avg),
                    peak, pct(avg, office.getCapacity()));
        }).toList();
    }

    /** Used in cache keys so that "default range" requests share an entry per day. */
    public String cacheKey(LocalDate from, LocalDate to) {
        Range r = range(from, to, completedUntil());
        return r.from() + ".." + r.to();
    }

    // ------------------------------------------------------------------ helpers

    private History history(User user, Range r) {
        Map<UUID, String> officeNames = officeNames();
        List<DayRecord> days = stats.dailyRecords(user.getId(), r.from(), r.to()).stream()
                .map(d -> new DayRecord(d.getWorkDate(), d.getStatus().name(), d.getFirstCheckIn(), d.getLastCheckOut(),
                        d.getWorkedMinutes(), d.isLate(), d.getOfficeId() == null ? null : officeNames.get(d.getOfficeId())))
                .toList();
        AttendanceTotals totals = stats.totalsForUsers(List.of(user.getId()), r.from(), r.to())
                .getOrDefault(user.getId(), AttendanceTotals.empty(user.getId(), user.getTeamId()));
        return new History(user.getId(), user.getFullName(), r.from(), r.to(), Totals.of(totals, policy.wfoTargetPct()), days);
    }

    /** Aggregates use completed days only: today is partial and would skew percentages. */
    private LocalDate completedUntil() {
        return policy.today(clock).minusDays(1);
    }

    private double compliancePct(List<AttendanceTotals> totals) {
        List<AttendanceTotals> withData = totals.stream().filter(t -> t.recordedDays() > 0).toList();
        long compliant = withData.stream().filter(t -> t.wfoPct() >= policy.wfoTargetPct()).count();
        return pct(compliant, withData.size());
    }

    private Map<UUID, String> officeNames() {
        return officeService.allOffices().stream().collect(Collectors.toMap(Office::getId, Office::getName));
    }

    private static List<UUID> ids(List<User> users) {
        return users.stream().map(User::getId).toList();
    }

    private static double pct(double part, double whole) {
        return whole <= 0 ? 0 : round(100.0 * part / whole);
    }
}
