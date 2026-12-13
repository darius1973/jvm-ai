package jvm.ai.project.config;


import jvm.ai.project.model.JvmState;

import java.time.Duration;
import java.util.Objects;

// Import JvmState from your model package.

public record PredictionConfig(
        Duration window,
        JvmState failureState,
        double failureHorizonThreshold,
        RiskThresholds riskThresholds
) {

    public PredictionConfig {

        Objects.requireNonNull(window, "Prediction window is required");

        Objects.requireNonNull(
                failureState,
                "Failure state is required"
        );

        Objects.requireNonNull(
                riskThresholds,
                "Risk thresholds are required"
        );

        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException(
                    "Prediction window must be positive"
            );
        }

        if (!Double.isFinite(failureHorizonThreshold)
                || failureHorizonThreshold <= 0
                || failureHorizonThreshold > 1) {

            throw new IllegalArgumentException(
                    "Failure horizon threshold must be in the range (0, 1]"
            );
        }
    }
}
