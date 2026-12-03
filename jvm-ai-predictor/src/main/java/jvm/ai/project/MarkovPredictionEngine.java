package jvm.ai.project;

import jvm.ai.project.model.JvmState;
import jvm.ai.project.model.MarkovModel;
import jvm.ai.project.model.Prediction;
import jvm.ai.project.model.PredictionType;

import java.util.EnumSet;
import java.util.Optional;

import java.time.Duration;
import java.util.Set;
import java.util.StringJoiner;

public class MarkovPredictionEngine {

    private final MarkovModel model;
    private final Duration predictionWindow;
    private final double incidentThreshold;

    private static final double FAILURE_HORIZON_THRESHOLD = 0.90;

        public MarkovPredictionEngine(
                MarkovModel model,
                Duration predictionWindow,
                double incidentThreshold
        ) {
            if (model == null || predictionWindow == null
                    || predictionWindow.isZero() || predictionWindow.isNegative()
                    || !Double.isFinite(incidentThreshold)
                    || incidentThreshold < 0.0 || incidentThreshold > 1.0) {
                throw new IllegalArgumentException("Invalid prediction configuration");
            }

            this.model = model;
            this.predictionWindow = predictionWindow;
            this.incidentThreshold = incidentThreshold;

            if (predictionWindow.toNanos() % model.sampleInterval().toNanos() != 0) {
                throw new IllegalArgumentException(
                        "Prediction window must be divisible by sample interval"
                );
            }
        }

    public Prediction predict(JvmState currentState) {

        if (currentState == null) {
            throw new IllegalArgumentException(
                    "Current state cannot be null"
            );
        }

        int steps = Math.toIntExact(
                predictionWindow.toNanos()
                        / model.sampleInterval().toNanos()
        );

        double[] probabilities =
                new double[JvmState.values().length];

        probabilities[currentState.ordinal()] = 1.0;

        Optional<Duration> failureHorizon =
                currentState == JvmState.OUTAGE
                        ? Optional.of(Duration.ZERO)
                        : Optional.empty();

        for (int step = 1; step <= steps; step++) {

            probabilities =
                    calculateNextDistribution(probabilities);

            double outageProbability =
                    probabilities[JvmState.OUTAGE.ordinal()];

            if (failureHorizon.isEmpty()
                    && outageProbability >= FAILURE_HORIZON_THRESHOLD) {

                failureHorizon = Optional.of(
                        model.sampleInterval().multipliedBy(step)
                );
            }
        }

        double outageProbability =
                probabilities[JvmState.OUTAGE.ordinal()];

        PredictionType type =
                outageProbability >= incidentThreshold
                        ? PredictionType.INCIDENT_EXPECTED
                        : PredictionType.HEALTHY;

        return new Prediction(
                outageProbability,
                type,
                predictionWindow,
                failureHorizon,
                calculateExpectedDuration(currentState),
                predictEvolution(currentState)
        );
    }

    private Optional<Duration> calculateExpectedDuration(
            JvmState currentState
    ) {
        if (currentState == JvmState.OUTAGE) {
            return Optional.of(Duration.ZERO);
        }

        double[] probabilities =
                new double[JvmState.values().length];

        probabilities[currentState.ordinal()] = 1.0;

        double expectedSteps = 0.0;

        int maxIterations = 10_000;
        double tolerance = 1e-10;

        for (int step = 0; step < maxIterations; step++) {

            double survivalProbability = Math.max(
                    0.0,
                    1.0 - probabilities[JvmState.OUTAGE.ordinal()]
            );

            if (survivalProbability < tolerance) {

                long expectedNanos = Math.round(
                        expectedSteps
                                * model.sampleInterval().toNanos()
                );

                return Optional.of(
                        Duration.ofNanos(expectedNanos)
                );
            }

            expectedSteps += survivalProbability;

            probabilities =
                    calculateNextDistribution(probabilities);
        }

        return Optional.empty();
    }

    private double[] calculateNextDistribution(double[] current) {
        double[] next = new double[JvmState.values().length];

        for (JvmState from : JvmState.values()) {
            for (JvmState to : JvmState.values()) {
                double transitionProbability =
                        model.transitions().get(from).get(to);

                next[to.ordinal()] +=
                        current[from.ordinal()] * transitionProbability;
            }
        }

        return next;
    }

    private String predictEvolution(JvmState currentState) {
        StringJoiner evolution = new StringJoiner(" -> ");
        Set<JvmState> visited = EnumSet.noneOf(JvmState.class);

        while (visited.add(currentState)) {
            evolution.add(currentState.name());

            if (currentState == JvmState.OUTAGE) {
                break;
            }

            JvmState nextState = null;
            double highestProbability = 0.0;

            for (JvmState state : JvmState.values()) {
                if (visited.contains(state)) {
                    continue;
                }

                double probability = model.transitions()
                        .get(currentState).get(state);

                if (probability > highestProbability) {
                    highestProbability = probability;
                    nextState = state;
                }
            }

            if (nextState == null) {
                break;
            }

            currentState = nextState;
        }

        return evolution.toString();
    }
}
