package jvm.ai.project;

import jvm.ai.project.model.JvmState;
import jvm.ai.project.model.MarkovModel;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MarkovModelLoader {

    public MarkovModel load(
            Path modelFile,
            Duration sampleInterval
    ) throws IOException {

        if (sampleInterval == null
                || sampleInterval.isZero()
                || sampleInterval.isNegative()) {

            throw new IllegalArgumentException(
                    "Invalid sample interval"
            );
        }

        Map<JvmState, Map<JvmState, Double>> transitions =
                new LinkedHashMap<>();

        try (BufferedReader reader =
                     Files.newBufferedReader(modelFile)) {

            String header = reader.readLine();

            if (header == null || !header.startsWith("state,")) {
                throw new IllegalArgumentException(
                        "Invalid Markov model header"
                );
            }

            List<JvmState> states = Arrays.stream(header.split(",", -1))
                    .skip(1)
                    .map(JvmState::new)
                    .toList();

            if (states.stream().distinct().count() != states.size()) {
                throw new IllegalArgumentException(
                        "Duplicate states in Markov model header"
                );
            }

            for (JvmState from : states) {

                String line = reader.readLine();

                if (line == null) {
                    throw new IllegalArgumentException(
                            "Incomplete transition matrix"
                    );
                }

                String[] values = line.split(",", -1);

                if (values.length != states.size() + 1
                        || !values[0].equals(from.name())) {

                    throw new IllegalArgumentException(
                            "Invalid model row: " + line
                    );
                }

                Map<JvmState, Double> row = new LinkedHashMap<>();

                double sum = 0.0;

                for (int i = 0; i < states.size(); i++) {

                    double probability =
                            Double.parseDouble(values[i + 1]);

                    if (!Double.isFinite(probability)
                            || probability < 0.0
                            || probability > 1.0) {

                        throw new IllegalArgumentException(
                                "Invalid transition probability"
                        );
                    }

                    row.put(states.get(i), probability);
                    sum += probability;
                }

                if (Math.abs(sum - 1.0) > 1e-9) {
                    throw new IllegalArgumentException(
                            "Invalid probability sum for " + from.name()
                    );
                }

                transitions.put(from, Map.copyOf(row));
            }

            if (reader.readLine() != null) {
                throw new IllegalArgumentException(
                        "Unexpected extra model rows"
                );
            }
        }

        return new MarkovModel(
                Map.copyOf(transitions),
                sampleInterval
        );
    }
}