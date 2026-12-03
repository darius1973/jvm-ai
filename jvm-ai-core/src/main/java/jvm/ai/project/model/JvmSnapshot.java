package jvm.ai.project.model;


import java.time.Instant;

public record JvmSnapshot(
        Instant timestamp,
        double heapUsed,
        double heapCommitted,
        double heapMax,
        long youngGcCount,
        long oldGcCount,
        long gcPauseMillis,
        int liveThreads,
        double processCpuUsage,
        double requestsPerSecond,
        double errorRate,
        double p95Latency
) {}
