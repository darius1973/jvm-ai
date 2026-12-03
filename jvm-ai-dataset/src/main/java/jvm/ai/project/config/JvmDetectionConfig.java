package jvm.ai.project.config;


public record JvmDetectionConfig(
        double heapUsageIncreasingRatio,
        double heapUsageImminentRatio,
        double heapUsageCriticalRatio,
        double allocationRateHighBytesPerSecond,
        double youngGcFrequencyHighPerSecond,
        double oldGcFrequencyHighPerSecond,
        double gcPauseIncreasingMillisPerSecond,
        double gcOverheadCriticalRatio,
        double cpuUsageHighRatio,
        double cpuUsageCriticalRatio,
        double requestLatencyIncreasingMillis,
        double errorRateIncreasing
) {
    public static JvmDetectionConfig defaults() {
        return new JvmDetectionConfig(
                0.05,       // heap usage increase: 5 percentage points
                0.70,        // heap usage imminent ratio
                0.90,       // heap usage critical: 90%
                50_000_000, // allocation rate: 50 MB/s
                5.0,        // young GC: 5 collections/s
                1.0,        // old GC: 1 collection/s
                100.0,      // GC pause increase: 100 ms/s
                0.30,       // GC overhead: 30%
                0.75,       // CPU high: 75%
                0.90,       // CPU critical: 90%
                500.0,      // p95 latency increase: 500 ms
                0.05        // error rate increase: 5 percentage points
        );
    }
}
