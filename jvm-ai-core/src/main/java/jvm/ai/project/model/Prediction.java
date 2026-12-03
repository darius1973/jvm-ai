package jvm.ai.project.model;


import java.time.Duration;
import java.util.Optional;

public record Prediction(

        double probability,
        PredictionType type,
        Duration predictionWindow,

        Optional<Duration> failureHorizon,
        Optional<Duration> expectedDuration,
        String predictedEvolution
) {
}
