package jvm.ai.project.config;


import jvm.ai.project.model.StateDefinition;

import java.util.List;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
// Import StateDefinition from your model package.

@ConfigurationProperties(prefix = "jvm-ai")
public record JvmAiConfiguration(
        JvmDetectionConfig detection,
        List<StateDefinition> states,
        PredictionConfig prediction
) {

    public JvmAiConfiguration {

        Objects.requireNonNull(detection, "Detection configuration is required");
        Objects.requireNonNull(states, "State definitions are required");
        Objects.requireNonNull(prediction, "Prediction configuration is required");

        states = List.copyOf(states);

        if (states.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one state must be defined"
            );
        }

        long defaultStates = states.stream()
                .filter(StateDefinition::defaultState)
                .count();

        if (defaultStates != 1) {
            throw new IllegalArgumentException(
                    "Exactly one default state must be defined"
            );
        }

        long distinctStates = states.stream()
                .map(StateDefinition::name)
                .distinct()
                .count();

        if (distinctStates != states.size()) {
            throw new IllegalArgumentException(
                    "Duplicate state definitions are not allowed"
            );
        }

        boolean validFailureState = states.stream()
                .anyMatch(state ->
                        state.name().equals(prediction.failureState())
                                && state.absorbing());

        if (!validFailureState) {
            throw new IllegalArgumentException(
                    "Failure state must be defined and absorbing"
            );
        }
    }
}
