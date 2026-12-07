package jvm.ai.project;

import jvm.ai.project.model.JvmState;
import jvm.ai.project.model.MarkovModel;
import jvm.ai.project.model.Prediction;
import jvm.ai.project.model.PredictionType;

import java.util.*;

import java.time.Duration;

public class MarkovPredictionEngine {

    private final MarkovModel model;
    private final Duration predictionWindow;

    private static final double FAILURE_HORIZON_THRESHOLD = 0.90;

        public MarkovPredictionEngine(
                MarkovModel model,
                Duration predictionWindow
        ) {
            if (model == null || predictionWindow == null
                    || predictionWindow.isZero() || predictionWindow.isNegative()) {
                throw new IllegalArgumentException("Invalid prediction configuration");
            }

            this.model = model;
            this.predictionWindow = predictionWindow;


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

        return new Prediction(
                outageProbability,
                classifyRisk(outageProbability),
                predictionWindow,
                failureHorizon,
                calculateExpectedDuration(currentState),
                predictEvolution(currentState, steps)
        );
    }

    private PredictionType classifyRisk(double probability) {

        if (probability >= 0.70) {
            return PredictionType.HIGH_RISK;
        }

        if (probability >= 0.30) {
            return PredictionType.HIGH_RISK;
        }

        if (probability >= 0.10) {
            return PredictionType.MODERATE_RISK;
        }

        return PredictionType.LOW_RISK;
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

    private String predictEvolution(JvmState currentState, int steps) {

        JvmState[] states = JvmState.values();
        int n = states.length;
        int outage = JvmState.OUTAGE.ordinal();

        double[][] best = new double[steps + 1][n];
        int[][] previous = new int[steps + 1][n];

        for (int[] row : previous) {
            Arrays.fill(row, -1);
        }

        best[0][currentState.ordinal()] = 1.0;

        for (int step = 1; step <= steps; step++) {

            for (JvmState from : states) {
                for (JvmState to : states) {

                    double probability =
                            best[step - 1][from.ordinal()]
                                    * model.transitions()
                                    .get(from).get(to);

                    if (probability > best[step][to.ordinal()]) {

                        best[step][to.ordinal()] = probability;

                        previous[step][to.ordinal()] =
                                from.ordinal();
                    }
                }
            }
        }

        if (best[steps][outage] == 0.0) {
            return "No failure path found within prediction window";
        }

        List<JvmState> path = new ArrayList<>();

        int state = outage;

        for (int step = steps; step >= 0; step--) {

            path.add(states[state]);

            if (step > 0) {
                state = previous[step][state];
            }
        }

        Collections.reverse(path);

        StringJoiner evolution = new StringJoiner(" -> ");

        JvmState lastState = null;

        for (JvmState nextState : path) {

            if (nextState != lastState) {
                evolution.add(nextState.name());
            }

            lastState = nextState;
        }

        return evolution.toString();
    }
}
