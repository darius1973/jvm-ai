package jvm.ai.project.config;


public record RiskThresholds(
        double moderate,
        double high,
        double critical
) {

    public RiskThresholds {

        validateThreshold("moderate", moderate);
        validateThreshold("high", high);
        validateThreshold("critical", critical);

        if (!(moderate < high && high < critical)) {
            throw new IllegalArgumentException(
                    "Risk thresholds must satisfy: moderate < high < critical"
            );
        }
    }

    private static void validateThreshold(
            String name,
            double value
    ) {

        if (!Double.isFinite(value) || value <= 0 || value > 1) {
            throw new IllegalArgumentException(
                    name + " threshold must be in the range (0, 1]"
            );
        }
    }
}
