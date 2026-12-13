package jvm.ai.project.model;


import java.util.List;
import java.util.Objects;

public record StateDefinition(
        JvmState name,
        int priority,
        boolean absorbing,
        boolean defaultState,
        List<String> events
) {
    public StateDefinition {
        Objects.requireNonNull(name);
        events = List.copyOf(events);
    }
}
