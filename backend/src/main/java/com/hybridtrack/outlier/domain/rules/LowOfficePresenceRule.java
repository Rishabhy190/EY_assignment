package com.hybridtrack.outlier.domain.rules;

import com.hybridtrack.common.config.PolicyProperties;
import com.hybridtrack.outlier.OutlierProperties;
import com.hybridtrack.outlier.domain.MemberStats;
import com.hybridtrack.outlier.domain.OutlierFlag;
import com.hybridtrack.outlier.domain.OutlierRule;
import com.hybridtrack.outlier.domain.Severity;
import com.hybridtrack.outlier.domain.TeamStats;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Below the organisation's hybrid-work policy target (e.g. 60% = 3 office days a week). */
@Component
public class LowOfficePresenceRule implements OutlierRule {

    private final OutlierProperties props;
    private final PolicyProperties policy;

    public LowOfficePresenceRule(OutlierProperties props, PolicyProperties policy) {
        this.props = props;
        this.policy = policy;
    }

    @Override
    public Optional<OutlierFlag> evaluate(MemberStats m, TeamStats team) {
        double pct = m.wfoPct();
        if (pct >= policy.wfoTargetPct()) {
            return Optional.empty();
        }
        Severity severity = pct < props.lowPresenceHighBelowPct() ? Severity.HIGH : Severity.MEDIUM;
        return Optional.of(new OutlierFlag("LOW_OFFICE_PRESENCE", severity, Math.round(pct) + "%",
                ">= " + policy.wfoTargetPct() + "%", "In office on " + m.wfoDays() + " of " + m.recordedDays()
                        + " working days (" + Math.round(pct) + "%), below the " + policy.wfoTargetPct() + "% policy"));
    }
}
