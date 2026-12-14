package com.hybridtrack.outlier.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Runs every rule over every member; members without enough history are not judged. */
public final class OutlierDetector {

    public record MemberOutliers(UUID userId, String name, Severity highestSeverity, List<OutlierFlag> flags) {
    }

    private final List<OutlierRule> rules;
    private final int minRecordedDays;

    public OutlierDetector(List<OutlierRule> rules, int minRecordedDays) {
        this.rules = List.copyOf(rules);
        this.minRecordedDays = minRecordedDays;
    }

    public List<MemberOutliers> detect(List<MemberStats> members) {
        List<MemberStats> judged = members.stream().filter(m -> m.recordedDays() >= minRecordedDays).toList();
        TeamStats team = TeamStats.of(judged);
        return judged.stream()
                .map(m -> new MemberOutliers(m.userId(), m.name(), null, rules.stream()
                        .map(rule -> rule.evaluate(m, team))
                        .flatMap(Optional::stream)
                        .sorted(Comparator.comparing(OutlierFlag::severity).reversed())
                        .toList()))
                .filter(o -> !o.flags().isEmpty())
                .map(o -> new MemberOutliers(o.userId(), o.name(), o.flags().get(0).severity(), o.flags()))
                .sorted(Comparator.comparing(MemberOutliers::highestSeverity).reversed()
                        .thenComparing(o -> -o.flags().size())
                        .thenComparing(MemberOutliers::name))
                .toList();
    }
}
