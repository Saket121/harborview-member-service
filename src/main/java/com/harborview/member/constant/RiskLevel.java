package com.harborview.member.constant;

import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Member risk levels assigned by clinical stratification.
 * Each level carries a numeric weight used in priority scoring.
 */
public enum RiskLevel {

    VERY_HIGH("Very High", 4),
    HIGH("High", 3),
    MODERATE("Moderate", 2),
    LOW("Low", 1);

    private static final Map<String, RiskLevel> BY_LABEL = Stream.of(values())
            .collect(Collectors.toMap(RiskLevel::getLabel, r -> r));

    private final String label;
    private final int weight;

    RiskLevel(String label, int weight) {
        this.label = label;
        this.weight = weight;
    }

    public String getLabel() {
        return label;
    }

    public int getWeight() {
        return weight;
    }

    public static RiskLevel fromLabel(String label) {
        return label == null ? null : BY_LABEL.get(label);
    }

    public static int weightOf(String label) {
        RiskLevel level = fromLabel(label);
        return level != null ? level.weight : 0;
    }
}
