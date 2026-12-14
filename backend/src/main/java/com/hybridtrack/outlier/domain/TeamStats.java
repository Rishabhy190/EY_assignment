package com.hybridtrack.outlier.domain;

import java.util.List;

/** Team-level distribution of WFO %, used for the relative (z-score) rule. */
public record TeamStats(int size, double meanWfoPct, double stdDevWfoPct) {

    public static TeamStats of(List<MemberStats> members) {
        int n = members.size();
        if (n == 0) {
            return new TeamStats(0, 0, 0);
        }
        double mean = members.stream().mapToDouble(MemberStats::wfoPct).average().orElse(0);
        double variance = members.stream().mapToDouble(m -> Math.pow(m.wfoPct() - mean, 2)).sum() / n;
        return new TeamStats(n, mean, Math.sqrt(variance));
    }

    /** How many standard deviations {@code value} lies from the team mean (0 if the team has no spread). */
    public double zScore(double value) {
        return stdDevWfoPct == 0 ? 0 : (value - meanWfoPct) / stdDevWfoPct;
    }
}
