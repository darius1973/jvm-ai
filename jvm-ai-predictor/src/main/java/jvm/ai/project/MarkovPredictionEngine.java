package jvm.ai.project;

import jvm.ai.project.config.PredictionConfig;
import jvm.ai.project.config.RiskThresholds;
import jvm.ai.project.model.JvmState;
import jvm.ai.project.model.MarkovModel;
import jvm.ai.project.model.Prediction;
import jvm.ai.project.model.PredictionType;

import java.time.Duration;
import java.util.*;

public class MarkovPredictionEngine {

    private final MarkovModel model;
    private final PredictionConfig config;

    private final List<JvmState> states;
    private final Map<JvmState, Integer> stateIndices;

    private final JvmState failureState;
    private final int failureIndex;
    private final int steps;

    public MarkovPredictionEngine(
            MarkovModel model,
            PredictionConfig config
    ) {

        this.model = Objects.requireNonNull(model);
        this.config = Objects.requireNonNull(config);

        this.states = model.transitions().keySet().stream()
                .sorted(Comparator.comparing(JvmState::name))
                .toList();

        this.stateIndices = new HashMap<>();

        for (int i = 0; i < states.size(); i++) {
            stateIndices.put(states.get(i), i);
        }

        this.failureState = config.failureState();
        this.failureIndex = indexOf(failureState);

        Duration sampleInterval = model.sampleInterval();

        if (sampleInterval == null
                || sampleInterval.isZero()
                || sampleInterval.isNegative()) {

            throw new IllegalArgumentException(
                    "Sample interval must be positive"
            );
        }

        if (config.window().toNanos()
                % sampleInterval.toNanos() != 0) {

            throw new IllegalArgumentException(
                    "Prediction window must be divisible by sample interval"
            );
        }

        this.steps = Math.toIntExact(
                config.window().toNanos()
                        / sampleInterval.toNanos()
        );

        validateTransitionMatrix();
        validateFailureState();
    }

    private int indexOf(JvmState state) {

        Integer index = stateIndices.get(state);

        if (index == null) {
            throw new IllegalArgumentException(
                    "Unknown JVM state: " + state
            );
        }

        return index;
    }

    private void validateTransitionMatrix() {

        for (JvmState from : states) {

            Map<JvmState, Double> transitions =
                    model.transitions().get(from);

            if (transitions == null
                    || !transitions.keySet().equals(stateIndices.keySet())) {

                throw new IllegalArgumentException(
                        "Incomplete transition row for state: "
                                + from.name()
                );
            }

            double sum = 0.0;

            for (JvmState to : states) {

                Double probability = transitions.get(to);

                if (probability == null
                        || !Double.isFinite(probability)
                        || probability < 0.0
                        || probability > 1.0) {

                    throw new IllegalArgumentException(
                            "Invalid transition probability: "
                                    + from.name() + " -> " + to.name()
                    );
                }

                sum += probability;
            }

            if (Math.abs(sum - 1.0) > 1e-9) {

                throw new IllegalArgumentException(
                        "Transition probabilities must sum to 1: "
                                + from.name()
                );
            }
        }
    }

    private void validateFailureState() {

        Map<JvmState, Double> transitions =
                model.transitions().get(failureState);

        for (JvmState state : states) {

            double expected =
                    state.equals(failureState) ? 1.0 : 0.0;

            if (transitions.get(state) != expected) {

                throw new IllegalArgumentException(
                        "Failure state must be absorbing: "
                                + failureState.name()
                );
            }
        }
    }

    public Prediction predict(JvmState currentState) {

        Objects.requireNonNull(
                currentState,
                "Current state cannot be null"
        );

        double[] probabilities = new double[states.size()];

        probabilities[indexOf(currentState)] = 1.0;

        Optional<Duration> failureHorizon =
                currentState.equals(failureState)
                        ? Optional.of(Duration.ZERO)
                        : Optional.empty();

        for (int step = 1; step <= steps; step++) {

            probabilities =
                    calculateNextDistribution(probabilities);

            double failureProbability =
                    probabilities[failureIndex];

            if (failureHorizon.isEmpty()
                    && failureProbability
                    >= config.failureHorizonThreshold()) {

                failureHorizon = Optional.of(
                        model.sampleInterval().multipliedBy(step)
                );
            }
        }

        double failureProbability =
                probabilities[failureIndex];

        return new Prediction(
                failureProbability,
                classifyRisk(failureProbability),
                config.window(),
                failureHorizon,
                calculateExpectedDuration(currentState),
                predictEvolution(currentState, steps)
        );
    }

    private PredictionType classifyRisk(double probability) {

        RiskThresholds thresholds = config.riskThresholds();

        if (probability >= thresholds.critical()) {
            return PredictionType.CRITICAL_RISK;
        }

        if (probability >= thresholds.high()) {
            return PredictionType.HIGH_RISK;
        }

        if (probability >= thresholds.moderate()) {
            return PredictionType.MODERATE_RISK;
        }

        return PredictionType.LOW_RISK;
    }

    private Optional<Duration> calculateExpectedDuration(
            JvmState currentState
    ) {

        if (currentState.equals(failureState)) {
            return Optional.of(Duration.ZERO);
        }

        double[] probabilities = new double[states.size()];

        probabilities[indexOf(currentState)] = 1.0;

        double expectedSteps = 0.0;

        int maxIterations = 10_000;
        double tolerance = 1e-10;

        for (int step = 0; step < maxIterations; step++) {

            double survivalProbability = Math.max(
                    0.0,
                    1.0 - probabilities[failureIndex]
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

        double[] next = new double[states.size()];

        for (int from = 0; from < states.size(); from++) {

            Map<JvmState, Double> transitions =
                    model.transitions().get(states.get(from));

            for (int to = 0; to < states.size(); to++) {

                double transitionProbability =
                        transitions.get(states.get(to));

                next[to] +=
                        current[from] * transitionProbability;
            }
        }

        return next;
    }

    private String predictEvolution(
            JvmState currentState,
            int steps
    ) {

        int n = states.size();

        double[][] best = new double[steps + 1][n];
        int[][] previous = new int[steps + 1][n];

        for (int[] row : previous) {
            Arrays.fill(row, -1);
        }

        best[0][indexOf(currentState)] = 1.0;

        for (int step = 1; step <= steps; step++) {

            for (int from = 0; from < n; from++) {

                Map<JvmState, Double> transitions =
                        model.transitions().get(states.get(from));

                for (int to = 0; to < n; to++) {

                    double probability =
                            best[step - 1][from]
                                    * transitions.get(states.get(to));

                    if (probability > best[step][to]) {

                        best[step][to] = probability;
                        previous[step][to] = from;
                    }
                }
            }
        }

        if (best[steps][failureIndex] == 0.0) {

            return "No failure path found within prediction window";
        }

        List<JvmState> path = new ArrayList<>();

        int state = failureIndex;

        for (int step = steps; step >= 0; step--) {

            path.add(states.get(state));

            if (step > 0) {
                state = previous[step][state];
            }
        }

        Collections.reverse(path);

        StringJoiner evolution = new StringJoiner(" -> ");

        JvmState lastState = null;

        for (JvmState nextState : path) {

            if (!nextState.equals(lastState)) {
                evolution.add(nextState.name());
            }

            lastState = nextState;
        }

        return evolution.toString();
    }
}