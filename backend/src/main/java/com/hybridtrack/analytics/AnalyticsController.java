package com.hybridtrack.analytics;

import com.hybridtrack.analytics.AnalyticsDtos.History;
import com.hybridtrack.analytics.AnalyticsDtos.OfficeUtilisation;
import com.hybridtrack.analytics.AnalyticsDtos.OrgOverview;
import com.hybridtrack.analytics.AnalyticsDtos.TeamComparison;
import com.hybridtrack.analytics.AnalyticsDtos.TeamMembers;
import com.hybridtrack.analytics.AnalyticsDtos.TeamSummary;
import com.hybridtrack.analytics.AnalyticsDtos.TrendPoint;
import com.hybridtrack.analytics.AnalyticsDtos.WeeklyTrendPoint;
import com.hybridtrack.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AnalyticsController {

    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    // ---- employee

    @GetMapping("/attendance/me/history")
    @Tag(name = "Attendance")
    @Operation(summary = "My daily records and totals (default: last 30 days)")
    public History myHistory(CurrentUser user,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return analytics.myHistory(user, from, to);
    }

    // ---- manager

    @GetMapping("/teams/{teamId}/summary")
    @PreAuthorize("hasRole('MANAGER')")
    @Tag(name = "Manager dashboard")
    @Operation(summary = "Team board for a day (default today): who is in office, at home, absent or pending review")
    public TeamSummary teamSummary(CurrentUser user, @PathVariable UUID teamId,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return analytics.teamSummary(user, teamId, date);
    }

    @GetMapping("/teams/{teamId}/members")
    @PreAuthorize("hasRole('MANAGER')")
    @Tag(name = "Manager dashboard")
    @Operation(summary = "Per-member totals over a range (default: last 30 completed days)")
    public TeamMembers teamMembers(CurrentUser user, @PathVariable UUID teamId,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return analytics.teamMembers(user, teamId, from, to);
    }

    @GetMapping("/teams/{teamId}/members/{userId}/history")
    @PreAuthorize("hasRole('MANAGER')")
    @Tag(name = "Manager dashboard")
    @Operation(summary = "One team member's daily records (drill-down)")
    public History memberHistory(CurrentUser user, @PathVariable UUID teamId, @PathVariable UUID userId,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return analytics.memberHistory(user, teamId, userId, from, to);
    }

    @GetMapping("/teams/{teamId}/trend")
    @PreAuthorize("hasRole('MANAGER')")
    @Tag(name = "Manager dashboard")
    @Operation(summary = "Daily WFO / WFH / pending / absent counts")
    public List<TrendPoint> teamTrend(CurrentUser user, @PathVariable UUID teamId,
                                      @RequestParam(defaultValue = "30") int days) {
        return analytics.teamTrend(user, teamId, days);
    }

    // ---- leadership

    @GetMapping("/analytics/org/overview")
    @PreAuthorize("hasRole('LEADERSHIP')")
    @Tag(name = "Leadership dashboard")
    @Operation(summary = "Organisation KPIs: WFO %, policy compliance, absence and lateness")
    public OrgOverview orgOverview(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return analytics.orgOverview(from, to);
    }

    @GetMapping("/analytics/org/trend")
    @PreAuthorize("hasRole('LEADERSHIP')")
    @Tag(name = "Leadership dashboard")
    @Operation(summary = "Weekly WFO / WFH / absence percentages")
    public List<WeeklyTrendPoint> orgTrend(@RequestParam(defaultValue = "12") int weeks) {
        return analytics.orgTrend(weeks);
    }

    @GetMapping("/analytics/org/teams")
    @PreAuthorize("hasRole('LEADERSHIP')")
    @Tag(name = "Leadership dashboard")
    @Operation(summary = "Team comparison (aggregates only; no individual data)")
    public List<TeamComparison> orgTeams(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return analytics.orgTeams(from, to);
    }

    @GetMapping("/analytics/org/offices")
    @PreAuthorize("hasRole('LEADERSHIP')")
    @Tag(name = "Leadership dashboard")
    @Operation(summary = "Office utilisation against capacity")
    public List<OfficeUtilisation> orgOffices(@RequestParam(defaultValue = "30") int days) {
        return analytics.orgOffices(days);
    }
}
