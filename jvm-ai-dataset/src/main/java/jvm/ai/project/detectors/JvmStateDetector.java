package jvm.ai.project.detectors;


import jvm.ai.project.model.JvmEvent;
import jvm.ai.project.model.JvmState;
import jvm.ai.project.model.StateDefinition;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class JvmStateDetector {

    private final List<StateDefinition> states;
    private final JvmState defaultState;

    public JvmStateDetector(List<StateDefinition> definitions) {

        Objects.requireNonNull(definitions);

        List<StateDefinition> defaults = definitions.stream()
                .filter(StateDefinition::defaultState)
                .toList();

        if (defaults.size() != 1) {
            throw new IllegalArgumentException(
                    "Exactly one default state must be defined"
            );
        }

        this.defaultState = defaults.get(0).name();

        this.states = definitions.stream()
                .filter(state -> !state.defaultState())
                .sorted(Comparator.comparingInt(
                        StateDefinition::priority).reversed())
                .toList();
    }

    public JvmState detect(Collection<JvmEvent> events) {

        Objects.requireNonNull(events);

        return states.stream()
                .filter(state -> events.stream()
                        .map(JvmEvent::name)
                        .anyMatch(state.events()::contains))
                .map(StateDefinition::name)
                .findFirst()
                .orElse(defaultState);
    }
}