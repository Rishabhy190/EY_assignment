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
public class FrequentAbsenceRule implements OutlierRule {

    private final OutlierProperties props;

    public FrequentAbsenceRule(OutlierProperties props) {
        this.props = props;
    }

    @Override
    public Optional<OutlierFlag> evaluate(MemberStats m, TeamStats team) {
        if (m.absentDays() < props.absentDays()) {
            return Optional.empty();
        }
        Severity severity = m.absentDays() >= props.absentDaysHigh() ? Severity.HIGH : Severity.MEDIUM;
        return Optional.of(new OutlierFlag("FREQUENT_ABSENCE", severity, m.absentDays() + " days",
                ">= " + props.absentDays(), "No attendance recorded on " + m.absentDays() + " of the last "
                        + m.recordedDays() + " working days (threshold: " + props.absentDays()
                        + "). Approved leave is not yet modelled; check before acting."));
    }
}
