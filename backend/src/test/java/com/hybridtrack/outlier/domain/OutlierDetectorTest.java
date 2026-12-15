package com.hybridtrack.outlier.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hybridtrack.common.config.PolicyProperties;
import com.hybridtrack.outlier.OutlierProperties;
import com.hybridtrack.outlier.domain.OutlierDetector.MemberOutliers;
import com.hybridtrack.outlier.domain.rules.FrequentAbsenceRule;
import com.hybridtrack.outlier.domain.rules.FrequentLateRule;
import com.hybridtrack.outlier.domain.rules.IntegrityRiskRule;
import com.hybridtrack.outlier.domain.rules.LowOfficePresenceRule;
import com.hybridtrack.outlier.domain.rules.ShortHoursRule;
import com.hybridtrack.outlier.domain.rules.TeamDeviationRule;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutlierDetectorTest {

    private static final OutlierProperties PROPS = new OutlierProperties(30, 5, 10, 3, 6, 30, 6.0, 5, 2, 3, -2.0, 5, 5);
    private static final PolicyProperties POLICY = new PolicyProperties(60,
            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), "Asia/Kolkata");

    private final OutlierDetector detector = new OutlierDetector(List.of(
            new FrequentLateRule(PROPS), new FrequentAbsenceRule(PROPS), new LowOfficePresenceRule(PROPS, POLICY),
            new ShortHoursRule(PROPS), new IntegrityRiskRule(PROPS), new TeamDeviationRule(PROPS)), PROPS.minRecordedDays());

    /** A model employee: 20 recorded days, 16 in office (80%), never late, 8.5 h days. */
    private static MemberStats good(String name) {
        return new MemberStats(UUID.randomUUID(), name, 20, 16, 4, 0, 0, 16 * 510, 16, 0, 0);
    }

    private static List<MemberStats> teamWith(MemberStats... extra) {
        List<MemberStats> team = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            team.add(good("Good " + i));
        }
        team.addAll(List.of(extra));
        return team;
    }

    private static List<String> rules(MemberOutliers o) {
        return o.flags().stream().map(OutlierFlag::rule).toList();
    }

    @Test
    void wellBehavedTeamHasNoOutliers() {
        assertThat(detector.detect(teamWith())).isEmpty();
    }

    @Test
    void chronicLatecomerIsFlaggedWithReason() {
        MemberStats late = new MemberStats(UUID.randomUUID(), "Late Lata", 20, 16, 4, 0, 11, 16 * 480, 16, 0, 0);
        List<MemberOutliers> result = detector.detect(teamWith(late));
        assertThat(result).hasSize(1);
        assertThat(result.get(0).highestSeverity()).isEqualTo(Severity.HIGH);
        assertThat(result.get(0).flags().get(0).reason()).contains("Late on 11 of the last 20 working days");
    }

    @Test
    void alwaysWfhIsBelowPolicyAndFarFromTeam() {
        MemberStats remote = new MemberStats(UUID.randomUUID(), "Remote Ravi", 20, 2, 18, 0, 0, 2 * 500, 2, 0, 0);
        MemberOutliers o = detector.detect(teamWith(remote)).get(0);
        assertThat(rules(o)).containsExactlyInAnyOrder("LOW_OFFICE_PRESENCE", "TEAM_DEVIATION");
        assertThat(o.highestSeverity()).isEqualTo(Severity.HIGH); // 10% is below the 30% "high" line
    }

    @Test
    void checkInAndLeavePatternIsFlaggedAsShortHours() {
        MemberStats walker = new MemberStats(UUID.randomUUID(), "Walkout Wasim", 20, 16, 4, 0, 0, 16 * 120, 16, 0, 0);
        assertThat(rules(detector.detect(teamWith(walker)).get(0))).containsExactly("SHORT_HOURS");
    }

    @Test
    void repeatedRejectedCheckInsAreAnIntegrityRisk() {
        MemberStats spoofer = new MemberStats(UUID.randomUUID(), "Spoofy Sam", 20, 16, 4, 0, 0, 16 * 500, 16, 3, 2);
        MemberOutliers o = detector.detect(teamWith(spoofer)).get(0);
        assertThat(rules(o)).containsExactly("INTEGRITY_RISK");
        assertThat(o.highestSeverity()).isEqualTo(Severity.HIGH);
    }

    @Test
    void absencesAtTheThresholdAreFlaggedMedium() {
        int absent = PROPS.absentDays();
        MemberStats absentee = new MemberStats(UUID.randomUUID(), "Absent Anil", 20, 17 - absent, 3, absent, 0,
                (17L - absent) * 510, 17 - absent, 0, 0);
        assertThat(detector.detect(teamWith(absentee))).singleElement()
                .satisfies(o -> assertThat(o.flags()).anySatisfy(f -> {
                    assertThat(f.rule()).isEqualTo("FREQUENT_ABSENCE");
                    assertThat(f.severity()).isEqualTo(Severity.MEDIUM);
                }));
    }

    @Test
    void absencesAtTheHighThresholdAreFlaggedHigh() {
        int absent = PROPS.absentDaysHigh();
        MemberStats absentee = new MemberStats(UUID.randomUUID(), "Absent Asha", 20, 20 - absent, 0, absent, 0,
                (20L - absent) * 510, 20 - absent, 0, 0);
        assertThat(detector.detect(teamWith(absentee))).singleElement()
                .satisfies(o -> assertThat(o.flags()).anySatisfy(f -> {
                    assertThat(f.rule()).isEqualTo("FREQUENT_ABSENCE");
                    assertThat(f.severity()).isEqualTo(Severity.HIGH);
                }));
    }

    @Test
    void newJoinersWithLittleHistoryAreNotJudged() {
        MemberStats newbie = new MemberStats(UUID.randomUUID(), "New Nisha", 3, 0, 0, 3, 0, 0, 0, 0, 0);
        assertThat(detector.detect(teamWith(newbie))).isEmpty();
    }

    @Test
    void zScoreRuleNeedsAMinimumTeamSize() {
        MemberStats low = new MemberStats(UUID.randomUUID(), "Low Leo", 20, 13, 7, 0, 0, 13 * 500, 13, 0, 0);
        List<MemberStats> tiny = List.of(good("A"), good("B"), low);
        assertThat(detector.detect(tiny)).isEmpty(); // 65% meets policy; team too small for statistics
    }
}
