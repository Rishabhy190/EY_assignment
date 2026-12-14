package com.hybridtrack.outlier.domain.rules;

import com.hybridtrack.outlier.OutlierProperties;
import com.hybridtrack.outlier.domain.MemberStats;
import com.hybridtrack.outlier.domain.OutlierFlag;
import com.hybridtrack.outlier.domain.OutlierRule;
import com.hybridtrack.outlier.domain.Severity;
import com.hybridtrack.outlier.domain.TeamStats;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class FrequentLateRule implements OutlierRule {

    private final OutlierProperties props;

    public FrequentLateRule(OutlierProperties props) {
        this.props = props;
    }

    @Override
    public Optional<OutlierFlag> evaluate(MemberStats m, TeamStats team) {
        if (m.lateDays() < props.lateDays()) {
            return Optional.empty();
        }
        Severity severity = m.lateDays() >= props.lateDaysHigh() ? Severity.HIGH : Severity.MEDIUM;
        return Optional.of(new OutlierFlag("FREQUENT_LATE", severity, m.lateDays() + " days", ">= " + props.lateDays(),
                "Late on " + m.lateDays() + " of the last " + m.recordedDays() + " working days (threshold: "
                        + props.lateDays() + ")"));
    }
}
