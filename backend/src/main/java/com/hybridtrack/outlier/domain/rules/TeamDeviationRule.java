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

/**
 * Statistical rule: office presence far below the member's own team (z-score). Catches people who are
 * unusual in context even when above the absolute policy floor. Needs a minimum team size because
 * statistics over two or three people are noise.
 */
@Component
public class TeamDeviationRule implements OutlierRule {

    private final OutlierProperties props;

    public TeamDeviationRule(OutlierProperties props) {
        this.props = props;
    }

    @Override
    public Optional<OutlierFlag> evaluate(MemberStats m, TeamStats team) {
        if (team.size() < props.minTeamSize()) {
            return Optional.empty();
        }
        double z = team.zScore(m.wfoPct());
        if (z > props.zScoreThreshold()) {
            return Optional.empty();
        }
        return Optional.of(new OutlierFlag("TEAM_DEVIATION", Severity.MEDIUM, String.format(Locale.ROOT, "z = %.1f", z),
                "z <= " + props.zScoreThreshold(), String.format(Locale.ROOT,
                "Office presence %d%% vs team average %d%% (%.1f standard deviations below)",
                Math.round(m.wfoPct()), Math.round(team.meanWfoPct()), Math.abs(z))));
    }
}
