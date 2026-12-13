package jvm.ai.project;


import jvm.ai.project.config.JvmAiConfiguration;
import jvm.ai.project.model.JvmState;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringJoiner;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import jvm.ai.project.model.StateDefinition;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MarkovChainTrainer {

    private final List<JvmState> states;
    private final Set<JvmState> absorbingStates;

    public MarkovChainTrainer(JvmAiConfiguration configuration) {

        this.states = configuration.states().stream()
                .map(StateDefinition::name)
                .toList();

        this.absorbingStates = configuration.states().stream()
                .filter(StateDefinition::absorbing)
                .map(StateDefinition::name)
                .collect(Collectors.toUnmodifiableSet());
    }

    public double[][] train(Path datasetPath) throws IOException {

        var counts = new long[states.size()][states.size()];

        if (Files.isDirectory(datasetPath)) {

            try (var files = Files.list(datasetPath)) {

                for (Path datasetFile : files
                        .filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".csv"))
                        .sorted()
                        .toList()) {

                    accumulateTransitions(datasetFile, counts);
                }
            }

        } else {
            accumulateTransitions(datasetPath, counts);
        }

        return calculateProbabilities(counts);
    }

    private void accumulateTransitions(
            Path datasetFile,
            long[][] counts
    ) throws IOException {

        log.info("Training from: {}", datasetFile);

        try (BufferedReader reader =
                     Files.newBufferedReader(datasetFile)) {

            String header = reader.readLine();

            if (header == null || !header.endsWith(",state")) {
                throw new IllegalArgumentException(
                        "Invalid classified dataset: " + datasetFile
                );
            }

            JvmState previous = null;
            String line;

            while ((line = reader.readLine()) != null) {

                if (line.isBlank()) {
                    continue;
                }

                JvmState current = extractState(line);

                int currentIndex = indexOf(current);

                if (previous != null) {
                    counts[indexOf(previous)][currentIndex]++;
                }

                previous = current;
            }
        }
    }

    private JvmState extractState(String line) {

        String value = line
                .substring(line.lastIndexOf(',') + 1)
                .replace("\"", "")
                .trim();

        return new JvmState(value);
    }

    private int indexOf(JvmState state) {

        int index = states.indexOf(state);

        if (index < 0) {
            throw new IllegalArgumentException(
                    "Unknown JVM state: " + state.name()
            );
        }

        return index;
    }

    private double[][] calculateProbabilities(long[][] counts) {

        var probabilities =
                new double[states.size()][states.size()];

        for (int i = 0; i < states.size(); i++) {

            if (absorbingStates.contains(states.get(i))) {
                probabilities[i][i] = 1.0;
                continue;
            }

            long total = 0;

            for (int j = 0; j < states.size(); j++) {
                total += counts[i][j];
            }

            if (total == 0) {

                probabilities[i][i] = 1.0;

                log.info("No outgoing transitions observed for: {}", states.get(i).name());

                continue;
            }

            for (int j = 0; j < states.size(); j++) {
                probabilities[i][j] =
                        (double) counts[i][j] / total;
            }
        }

        return probabilities;
    }

    public void save(
            double[][] probabilities,
            Path outputFile
    ) throws IOException {

        Files.createDirectories(
                outputFile.toAbsolutePath().getParent()
        );

        try (BufferedWriter writer =
                     Files.newBufferedWriter(outputFile)) {

            StringJoiner header = new StringJoiner(",");
            header.add("state");

            for (JvmState state : states) {
                header.add(state.name());
            }

            writer.write(header.toString());
            writer.newLine();

            for (int i = 0; i < states.size(); i++) {

                StringJoiner row = new StringJoiner(",");
                row.add(states.get(i).name());

                for (int j = 0; j < states.size(); j++) {
                    row.add(Double.toString(probabilities[i][j]));
                }

                writer.write(row.toString());
                writer.newLine();
            }
        }
    }

    public void print(double[][] probabilities) {

        for (int i = 0; i < states.size(); i++) {

            for (int j = 0; j < states.size(); j++) {

                if (probabilities[i][j] > 0) {

                    System.out.printf(
                            "%s -> %s : %.4f%n",
                            states.get(i).name(),
                            states.get(j).name(),
                            probabilities[i][j]
                    );
                }
            }
        }
    }
}