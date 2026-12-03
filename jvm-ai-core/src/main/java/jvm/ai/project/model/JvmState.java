package jvm.ai.project.model;


public enum JvmState {

    NORMAL,

    ALLOCATION_PRESSURE,

    GC_PRESSURE,

    CPU_PRESSURE,

    RESOURCE_EXHAUSTION,

    DEGRADED,

    IMMINENT_RESOURCE_EXHAUSTION, OUTAGE
}
