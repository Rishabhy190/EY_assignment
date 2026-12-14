package com.hybridtrack.analytics;

import com.hybridtrack.attendance.AttendanceTotals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Response shapes for the dashboards. Percentages are rounded to one decimal place. */
public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record Totals(int recordedDays, int wfoDays, int wfhDays, int absentDays, int pendingDays, int lateDays,
                         double wfoPct, Double avgWfoHours, int policyTargetPct, boolean meetsPolicy) {

        static Totals of(AttendanceTotals t, int targetPct) {
            return new Totals(t.recordedDays(), t.wfoDays(), t.wfhDays(), t.absentDays(), t.pendingDays(), t.lateDays(),
                    round(t.wfoPct()), t.avgWfoHours() == null ? null : round(t.avgWfoHours()), targetPct,
                    t.recordedDays() > 0 && t.wfoPct() >= targetPct);
        }
    }

    public record DayRecord(LocalDate date, String status, Instant firstCheckIn, Instant lastCheckOut,
                            Integer workedMinutes, boolean late, String officeName) {
    }

    public record History(UUID userId, String name, LocalDate from, LocalDate to, Totals totals, List<DayRecord> days) {
    }

    // ---- manager

    public record MemberToday(UUID userId, String name, String status, Instant firstCheckIn, Integer workedMinutes,
                              boolean late, String officeName) {
    }

    public record TeamSummary(UUID teamId, String teamName, LocalDate date, int members, int wfo, int wfh,
                              int pendingReview, int absent, int notCheckedIn, int late, long openIntegrityAlerts,
                              List<MemberToday> memberStatuses) {
    }

    public record MemberRow(UUID userId, String name, String homeOffice, Totals totals) {
    }

    public record TeamMembers(UUID teamId, LocalDate from, LocalDate to, List<MemberRow> members) {
    }

    public record TrendPoint(LocalDate date, int wfo, int wfh, int pendingReview, int absent) {
    }

    // ---- leadership

    public record OrgOverview(LocalDate from, LocalDate to, int employees, int teams, double wfoPct, double wfhPct,
                              double absencePct, double latePct, double policyCompliancePct, int policyTargetPct,
                              long openIntegrityAlerts) {
    }

    public record WeeklyTrendPoint(LocalDate weekStart, double wfoPct, double wfhPct, double absentPct) {
    }

    public record TeamComparison(UUID teamId, String teamName, String managerName, int members, double wfoPct,
                                 double policyCompliancePct, double latePct, double absencePct, int outliers,
                                 long openIntegrityAlerts) {
    }

    public record OfficeUtilisation(UUID officeId, String officeName, int capacity, int todayHeadcount,
                                    double avgDailyHeadcount, int peakHeadcount, double avgUtilisationPct) {
    }

    static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
