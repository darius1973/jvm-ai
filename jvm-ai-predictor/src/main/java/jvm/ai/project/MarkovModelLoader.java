package jvm.ai.project;


import jvm.ai.project.model.JvmState;
import jvm.ai.project.model.MarkovModel;
import jvm.ai.project.model.Prediction;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.StringJoiner;

public class MarkovModelLoader {

    public MarkovModel load(
            Path modelFile,
            Duration sampleInterval
    ) throws IOException {

        if (sampleInterval == null
                || sampleInterval.isZero()
                || sampleInterval.isNegative()) {

            throw new IllegalArgumentException(
                    "Invalid sample interval");
        }

        JvmState[] states = JvmState.values();

        Map<JvmState, Map<JvmState, Double>> transitions =
                new EnumMap<>(JvmState.class);

        try (BufferedReader reader =
                     Files.newBufferedReader(modelFile)) {

            StringJoiner expectedHeader = new StringJoiner(",");
            expectedHeader.add("state");

            for (JvmState state : states) {
                expectedHeader.add(state.name());
            }

            String header = reader.readLine();

            if (!expectedHeader.toString().equals(header)) {
                throw new IllegalArgumentException(
                        "Invalid Markov model header");
            }

            for (JvmState from : states) {

                String line = reader.readLine();

                if (line == null) {
                    throw new IllegalArgumentException(
                            "Incomplete transition matrix");
                }

                String[] values = line.split(",", -1);

                if (values.length != states.length + 1
                        || !values[0].equals(from.name())) {

                    throw new IllegalArgumentException(
                            "Invalid model row: " + line);
                }

                Map<JvmState, Double> row =
                        new EnumMap<>(JvmState.class);

                double sum = 0.0;

                for (int i = 0; i < states.length; i++) {

                    double probability =
                            Double.parseDouble(values[i + 1]);

                    if (!Double.isFinite(probability)
                            || probability < 0.0
                            || probability > 1.0) {

                        throw new IllegalArgumentException(
                                "Invalid transition probability");
                    }

                    row.put(states[i], probability);
                    sum += probability;
                }

                if (Math.abs(sum - 1.0) > 1e-9) {
                    throw new IllegalArgumentException(
                            "Invalid probability sum for " + from);
                }

                transitions.put(from, Map.copyOf(row));
            }

            if (reader.readLine() != null) {
                throw new IllegalArgumentException(
                        "Unexpected extra model rows");
            }
        }

        return new MarkovModel(
                Map.copyOf(transitions),
                sampleInterval
        );
    }

    public static void main(String[] args) throws IOException {

        if (args.length != 1) {
            throw new IllegalArgumentException(
                    "Usage: MarkovModelLoader <modelFile>");
        }

        MarkovModelLoader loader = new MarkovModelLoader();

        MarkovModel model = loader.load(
                Path.of(args[0]),
                Duration.ofSeconds(5)
        );

        MarkovPredictionEngine engine =
                new MarkovPredictionEngine(
                        model,
                        Duration.ofMinutes(5),
                        0.30
                );

        Prediction prediction = engine.predict(JvmState.IMMINENT_RESOURCE_EXHAUSTION);

        System.out.println("Current state: " + JvmState.IMMINENT_RESOURCE_EXHAUSTION);
        System.out.println("Prediction: " + prediction);
    }
}