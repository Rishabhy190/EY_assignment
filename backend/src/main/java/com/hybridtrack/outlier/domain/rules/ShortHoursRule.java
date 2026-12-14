package com.hybridtrack.outlier.domain.rules;

import com.hybridtrack.outlier.OutlierProperties;
import com.hybridtrack.outlier.domain.MemberStats;
import com.hybridtrack.outlier.domain.OutlierFlag;
import com.hybridtrack.outlier.domain.OutlierRule;
import com.hybridtrack.outlier.domain.Severity;
import com.hybridtrack.outlier.domain.TeamStats;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Persistently short verified office presence: the "check in and walk out" pattern. */
@Component
public class ShortHoursRule implements OutlierRule {

    private final OutlierProperties props;

    public ShortHoursRule(OutlierProperties props) {
        this.props = props;
    }

    @Override
    public Optional<OutlierFlag> evaluate(MemberStats m, TeamStats team) {
        Double avg = m.avgWfoHours();
        if (avg == null || m.wfoDaysWithHours() < props.shortHoursMinDays() || avg >= props.shortHours()) {
            return Optional.empty();
        }
        String hours = String.format(Locale.ROOT, "%.1f h", avg);
        return Optional.of(new OutlierFlag("SHORT_HOURS", Severity.MEDIUM, hours, ">= " + props.shortHours() + " h",
                "Average verified office presence is " + hours + " across " + m.wfoDaysWithHours()
                        + " office days (expected at least " + props.shortHours() + " h)"));
    }
}
