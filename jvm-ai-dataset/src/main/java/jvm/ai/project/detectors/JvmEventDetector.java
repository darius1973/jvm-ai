package jvm.ai.project.detectors;


import jvm.ai.project.config.JvmDetectionConfig;
import jvm.ai.project.model.JvmEvent;
import jvm.ai.project.model.JvmSnapshot;

import java.time.Duration;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public class JvmEventDetector {

    private final JvmDetectionConfig config;

    public JvmEventDetector(JvmDetectionConfig config) {
        this.config = Objects.requireNonNull(config);
    }

    public Set<JvmEvent> detect(
            JvmSnapshot older,
            JvmSnapshot previous,
            JvmSnapshot current
    ) {
        Objects.requireNonNull(previous);
        Objects.requireNonNull(current);

        double elapsedSeconds = Duration.between(
                previous.timestamp(),
                current.timestamp()
        ).toNanos() / 1_000_000_000.0;

        if (elapsedSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Snapshots must be in chronological order"
            );
        }

        if (older != null
                && !older.timestamp().isBefore(previous.timestamp())) {

            throw new IllegalArgumentException(
                    "Snapshots must be in chronological order"
            );
        }

        Set<JvmEvent> events =
                EnumSet.noneOf(JvmEvent.class);

        detectMemoryEvents(older, previous, current, events);

        detectGcEvents(
                previous, current, elapsedSeconds, events
        );

        detectCpuEvents(current, events);

        detectApplicationEvents(previous, current, events);

        return events;
    }

    private void detectMemoryEvents(
            JvmSnapshot older,
            JvmSnapshot previous,
            JvmSnapshot current,
            Set<JvmEvent> events
    ) {
        if (previous.heapCommitted() > 0) {

            double heapIncreaseRatio =
                    (current.heapUsed() - previous.heapUsed())
                            / previous.heapCommitted();

            if (heapIncreaseRatio
                    >= config.heapUsageIncreasingRatio()) {

                events.add(JvmEvent.HEAP_USAGE_INCREASING);
            }
        }

        if (current.heapMax() <= 0) {
            return;
        }

        double heapUsageRatio =
                current.heapUsed() / current.heapMax();

        if (heapUsageRatio >= config.heapUsageCriticalRatio()) {

            events.add(JvmEvent.HEAP_USAGE_CRITICAL);

        } else if (heapUsageRatio >= config.heapUsageImminentRatio()
                && isHeapGrowthSustained(older, previous, current)) {

            events.add(JvmEvent.HEAP_EXHAUSTION_IMMINENT);
        }
    }

    private boolean isHeapGrowthSustained(
            JvmSnapshot older,
            JvmSnapshot previous,
            JvmSnapshot current
    ) {
        return older != null
                && previous.heapUsed() > older.heapUsed()
                && current.heapUsed() > previous.heapUsed();
    }

    private void detectGcEvents(
            JvmSnapshot previous,
            JvmSnapshot current,
            double elapsedSeconds,
            Set<JvmEvent> events
    ) {
        long youngGcDelta =
                current.youngGcCount()
                        - previous.youngGcCount();

        long oldGcDelta =
                current.oldGcCount()
                        - previous.oldGcCount();

        long gcTimeDelta =
                current.gcPauseMillis()
                        - previous.gcPauseMillis();

        double youngGcFrequency =
                youngGcDelta / elapsedSeconds;

        double oldGcFrequency =
                oldGcDelta / elapsedSeconds;

        double gcMillisPerSecond =
                gcTimeDelta / elapsedSeconds;

        double gcOverheadRatio =
                gcTimeDelta / (elapsedSeconds * 1000.0);

        if (youngGcFrequency
                >= config.youngGcFrequencyHighPerSecond()) {

            events.add(JvmEvent.YOUNG_GC_FREQUENCY_HIGH);
        }

        if (oldGcFrequency
                >= config.oldGcFrequencyHighPerSecond()) {

            events.add(JvmEvent.OLD_GC_FREQUENCY_HIGH);
        }

        if (gcMillisPerSecond
                >= config.gcPauseIncreasingMillisPerSecond()) {

            events.add(JvmEvent.GC_PAUSE_INCREASING);
        }

        if (gcOverheadRatio
                >= config.gcOverheadCriticalRatio()) {

            events.add(JvmEvent.GC_OVERHEAD_CRITICAL);
        }
    }

    private void detectCpuEvents(
            JvmSnapshot current,
            Set<JvmEvent> events
    ) {
        double cpuUsage = current.processCpuUsage();

        if (!Double.isFinite(cpuUsage)
                || cpuUsage < 0
                || cpuUsage > 1) {
            return;
        }

        if (cpuUsage >= config.cpuUsageCriticalRatio()) {
            events.add(JvmEvent.CPU_USAGE_CRITICAL);

        } else if (cpuUsage >= config.cpuUsageHighRatio()) {
            events.add(JvmEvent.CPU_USAGE_HIGH);
        }
    }

    private void detectApplicationEvents(
            JvmSnapshot previous,
            JvmSnapshot current,
            Set<JvmEvent> events
    ) {
        if (Double.isFinite(previous.p95Latency())
                && Double.isFinite(current.p95Latency())) {

            double latencyIncrease =
                    current.p95Latency()
                            - previous.p95Latency();

            if (latencyIncrease
                    >= config.requestLatencyIncreasingMillis()) {

                events.add(JvmEvent.REQUEST_LATENCY_INCREASING);
            }
        }

        if (Double.isFinite(previous.errorRate())
                && Double.isFinite(current.errorRate())) {

            double errorIncrease =
                    current.errorRate()
                            - previous.errorRate();

            if (errorIncrease
                    >= config.errorRateIncreasing()) {

                events.add(JvmEvent.REQUEST_ERRORS_INCREASING);
            }
        }
    }

}
