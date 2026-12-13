package jvm.ai.project.config;


public record JvmDetectionConfig(

        // Memory
        double heapUsageIncreasingRatio,
        double heapUsageCriticalRatio,
        double heapUsageImminentRatio,

        // Garbage collection
        double youngGcFrequencyHighPerSecond,
        double oldGcFrequencyHighPerSecond,
        double gcPauseIncreasingMillisPerSecond,
        double gcOverheadCriticalRatio,

        // CPU
        double cpuUsageCriticalRatio,
        double cpuUsageHighRatio,

        // Application
        double requestLatencyIncreasingMillis,
        double errorRateIncreasing

) {

    public JvmDetectionConfig {

        validateRatio(
                "heapUsageIncreasingRatio",
                heapUsageIncreasingRatio
        );

        validateRatio(
                "heapUsageCriticalRatio",
                heapUsageCriticalRatio
        );

        validateRatio(
                "heapUsageImminentRatio",
                heapUsageImminentRatio
        );

        validatePositive(
                "youngGcFrequencyHighPerSecond",
                youngGcFrequencyHighPerSecond
        );

        validatePositive(
                "oldGcFrequencyHighPerSecond",
                oldGcFrequencyHighPerSecond
        );

        validatePositive(
                "gcPauseIncreasingMillisPerSecond",
                gcPauseIncreasingMillisPerSecond
        );

        validateRatio(
                "gcOverheadCriticalRatio",
                gcOverheadCriticalRatio
        );

        validateRatio(
                "cpuUsageCriticalRatio",
                cpuUsageCriticalRatio
        );

        validateRatio(
                "cpuUsageHighRatio",
                cpuUsageHighRatio
        );

        validatePositive(
                "requestLatencyIncreasingMillis",
                requestLatencyIncreasingMillis
        );

        validateRatio(
                "errorRateIncreasing",
                errorRateIncreasing
        );

        if (heapUsageImminentRatio >= heapUsageCriticalRatio) {
            throw new IllegalArgumentException(
                    "Imminent heap threshold must be below critical threshold"
            );
        }

        if (cpuUsageHighRatio >= cpuUsageCriticalRatio) {
            throw new IllegalArgumentException(
                    "High CPU threshold must be below critical threshold"
            );
        }
    }

    private static void validateRatio(String name, double value) {

        if (!Double.isFinite(value) || value <= 0 || value > 1) {
            throw new IllegalArgumentException(
                    name + " must be in the range (0, 1]"
            );
        }
    }

    private static void validatePositive(String name, double value) {

        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(
                    name + " must be positive"
            );
        }
    }
}
