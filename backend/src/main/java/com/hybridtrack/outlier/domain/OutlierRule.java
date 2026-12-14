package com.hybridtrack.outlier.domain;

import java.util.Optional;

/**
 * One explainable anomaly rule. To add a rule, implement this interface in {@code rules/} and annotate
 * it with {@code @Component}: the detector receives every rule through Spring's list injection.
 */
public interface OutlierRule {

    Optional<OutlierFlag> evaluate(MemberStats member, TeamStats team);
}
