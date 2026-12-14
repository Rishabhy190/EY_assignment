package com.hybridtrack.outlier.domain.rules;

import com.hybridtrack.outlier.OutlierProperties;
import com.hybridtrack.outlier.domain.MemberStats;
import com.hybridtrack.outlier.domain.OutlierFlag;
import com.hybridtrack.outlier.domain.OutlierRule;
import com.hybridtrack.outlier.domain.Severity;
import com.hybridtrack.outlier.domain.TeamStats;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Repeated suspicious check-ins: the anti-cheat signals surfaced as a pattern. */
@Component
public class IntegrityRiskRule implements OutlierRule {

    private final OutlierProperties props;

    public IntegrityRiskRule(OutlierProperties props) {
        this.props = props;
    }

    @Override
    public Optional<OutlierFlag> evaluate(MemberStats m, TeamStats team) {
        boolean rejected = m.alertsRejected() >= props.integrityRejectedAlerts();
        boolean raised = m.alertsRaised() >= props.integrityRaisedAlerts();
        if (!rejected && !raised) {
            return Optional.empty();
        }
        return Optional.of(new OutlierFlag("INTEGRITY_RISK", Severity.HIGH,
                m.alertsRaised() + " flagged, " + m.alertsRejected() + " rejected",
                ">= " + props.integrityRejectedAlerts() + " rejected or >= " + props.integrityRaisedAlerts() + " flagged",
                m.alertsRaised() + " check-ins were flagged for review and " + m.alertsRejected()
                        + " were rejected by the manager in this period"));
    }
}
