package jvm.ai.project.model;

import java.time.Duration;
import java.util.Map;

public record MarkovModel(
        Map<JvmState, Map<JvmState, Double>> transitions,
        Duration sampleInterval
) {}
