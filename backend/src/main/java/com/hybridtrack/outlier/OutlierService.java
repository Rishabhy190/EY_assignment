package com.hybridtrack.outlier;

import com.hybridtrack.attendance.AttendanceStatsService;
import com.hybridtrack.attendance.AttendanceTotals;
import com.hybridtrack.common.config.PolicyProperties;
import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.integrity.IntegrityService;
import com.hybridtrack.integrity.IntegrityService.AlertCounts;
import com.hybridtrack.org.AccessPolicy;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import com.hybridtrack.outlier.domain.MemberStats;
import com.hybridtrack.outlier.domain.OutlierDetector;
import com.hybridtrack.outlier.domain.OutlierDetector.MemberOutliers;
import com.hybridtrack.outlier.domain.OutlierRule;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes outliers on demand per team from the daily read model (cheap at team size, always fresh).
 * Outliers are prompts for a conversation, not verdicts.
 */
@Service
@Transactional(readOnly = true)
public class OutlierService {

    public record TeamOutliers(UUID teamId, LocalDate from, LocalDate to, int membersEvaluated,
                               List<MemberOutliers> outliers) {
    }

    private final AttendanceStatsService stats;
    private final IntegrityService integrityService;
    private final OrgService orgService;
    private final AccessPolicy accessPolicy;
    private final OutlierDetector detector;
    private final OutlierProperties props;
    private final PolicyProperties policy;
    private final Clock clock;

    public OutlierService(AttendanceStatsService stats, IntegrityService integrityService, OrgService orgService,
                          AccessPolicy accessPolicy, List<OutlierRule> rules, OutlierProperties props, PolicyProperties policy,
                          Clock clock) {
        this.stats = stats;
        this.integrityService = integrityService;
        this.orgService = orgService;
        this.accessPolicy = accessPolicy;
        this.detector = new OutlierDetector(rules, props.minRecordedDays());
        this.props = props;
        this.policy = policy;
        this.clock = clock;
    }

    public TeamOutliers forTeam(CurrentUser viewer, UUID teamId) {
        accessPolicy.assertCanManageTeam(viewer, teamId);
        return compute(teamId);
    }

    /** Internal use (leadership aggregates): no individual data leaves this service, only counts. */
    public int countForTeam(UUID teamId) {
        return compute(teamId).outliers().size();
    }

    private TeamOutliers compute(UUID teamId) {
        // window of completed days; today is partial and would skew the numbers
        LocalDate to = policy.today(clock).minusDays(1);
        LocalDate from = to.minusDays(props.windowDays() - 1L);
        List<User> members = orgService.teamMembers(teamId);
        List<UUID> ids = members.stream().map(User::getId).toList();
        Map<UUID, AttendanceTotals> totals = stats.totalsForUsers(ids, from, to);
        Map<UUID, AlertCounts> alerts = integrityService.countsByUser(ids,
                from.atStartOfDay(ZoneId.of(policy.reportingTimezone())).toInstant());

        List<MemberStats> memberStats = members.stream().map(u -> {
            AttendanceTotals t = totals.getOrDefault(u.getId(), AttendanceTotals.empty(u.getId(), teamId));
            AlertCounts a = alerts.getOrDefault(u.getId(), AlertCounts.NONE);
            return new MemberStats(u.getId(), u.getFullName(), t.recordedDays(), t.wfoDays(), t.wfhDays(),
                    t.absentDays(), t.lateDays(), t.wfoMinutes(), t.wfoDaysWithHours(), a.raised(), a.rejected());
        }).toList();

        return new TeamOutliers(teamId, from, to, memberStats.size(), detector.detect(memberStats));
    }
}
