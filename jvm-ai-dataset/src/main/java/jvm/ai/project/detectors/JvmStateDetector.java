package jvm.ai.project.detectors;


import jvm.ai.project.model.JvmEvent;
import jvm.ai.project.model.JvmState;

import java.util.Collection;
import java.util.Objects;

public class JvmStateDetector {
    public JvmState detect(Collection<JvmEvent> events) {

        Objects.requireNonNull(events);

        if (events.contains(JvmEvent.OUT_OF_MEMORY_ERROR)
                || events.contains(JvmEvent.PROCESS_UNAVAILABLE)) {

            return JvmState.OUTAGE;
        }

        if (events.contains(JvmEvent.HEAP_USAGE_CRITICAL)) {

            return JvmState.RESOURCE_EXHAUSTION;
        }

        if (events.contains(JvmEvent.HEAP_EXHAUSTION_IMMINENT)) {
            return JvmState.IMMINENT_RESOURCE_EXHAUSTION;
        }

        if (events.contains(JvmEvent.REQUEST_LATENCY_INCREASING)
                || events.contains(JvmEvent.REQUEST_ERRORS_INCREASING)
                || events.contains(JvmEvent.REQUEST_TIMEOUTS)) {

            return JvmState.DEGRADED;
        }

        if (events.contains(JvmEvent.GC_OVERHEAD_CRITICAL)
                || events.contains(JvmEvent.GC_PAUSE_INCREASING)
                || events.contains(JvmEvent.YOUNG_GC_FREQUENCY_HIGH)
                || events.contains(JvmEvent.OLD_GC_FREQUENCY_HIGH)) {

            return JvmState.GC_PRESSURE;
        }

        if (events.contains(JvmEvent.CPU_USAGE_CRITICAL)
                || events.contains(JvmEvent.CPU_USAGE_HIGH)) {

            return JvmState.CPU_PRESSURE;
        }

        if (events.contains(JvmEvent.ALLOCATION_RATE_HIGH)) {

            return JvmState.ALLOCATION_PRESSURE;
        }

        return JvmState.NORMAL;
    }
}
