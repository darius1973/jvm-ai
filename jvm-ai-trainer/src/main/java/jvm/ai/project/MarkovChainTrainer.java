package jvm.ai.project;


import jvm.ai.project.model.JvmState;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringJoiner;

public class MarkovChainTrainer {

    private static final JvmState[] STATES =
            JvmState.values();

    public double[][] train(Path datasetFile)
            throws IOException {

        long[][] counts =
                new long[STATES.length][STATES.length];

        try (BufferedReader reader =
                     Files.newBufferedReader(datasetFile)) {

            String header = reader.readLine();

            if (header == null || !header.endsWith(",state")) {
                throw new IllegalArgumentException(
                        "Invalid classified dataset"
                );
            }

            JvmState previous = null;
            String line;

            while ((line = reader.readLine()) != null) {

                if (line.isBlank()) {
                    continue;
                }

                JvmState current = extractState(line);

                if (previous != null) {
                    counts[previous.ordinal()]
                            [current.ordinal()]++;
                }

                previous = current;
            }
        }

        return calculateProbabilities(counts);
    }

    private JvmState extractState(String line) {

        String value = line
                .substring(line.lastIndexOf(',') + 1)
                .replace("\"", "")
                .trim();

        return JvmState.valueOf(value);
    }

    private double[][] calculateProbabilities(
            long[][] counts
    ) {

        double[][] probabilities =
                new double[STATES.length][STATES.length];

        for (int i = 0; i < STATES.length; i++) {

            // OUTAGE is an absorbing state.
            if (STATES[i] == JvmState.OUTAGE) {
                probabilities[i][i] = 1.0;
                continue;
            }

            long total = 0;

            for (int j = 0; j < STATES.length; j++) {
                total += counts[i][j];
            }

            // No observed outgoing transitions.
            if (total == 0) {
                probabilities[i][i] = 1.0;

                System.out.println(
                        "No outgoing transitions observed for: "
                                + STATES[i]
                );

                continue;
            }

            for (int j = 0; j < STATES.length; j++) {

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

            for (JvmState state : STATES) {
                header.add(state.name());
            }

            writer.write(header.toString());
            writer.newLine();

            for (int i = 0; i < STATES.length; i++) {

                StringJoiner row = new StringJoiner(",");
                row.add(STATES[i].name());

                for (int j = 0; j < STATES.length; j++) {
                    row.add(
                            Double.toString(probabilities[i][j])
                    );
                }

                writer.write(row.toString());
                writer.newLine();
            }
        }
    }

    public void print(double[][] probabilities) {

        for (int i = 0; i < STATES.length; i++) {

            for (int j = 0; j < STATES.length; j++) {

                if (probabilities[i][j] > 0) {

                    System.out.printf(
                            "%s -> %s : %.4f%n",
                            STATES[i],
                            STATES[j],
                            probabilities[i][j]
                    );
                }
            }
        }
    }

    public static void main(String[] args)
            throws IOException {

        if (args.length != 2) {
            throw new IllegalArgumentException(
                    "Usage: MarkovChainTrainer " +
                            "<datasetFile> <modelFile>"
            );
        }

        Path datasetFile = Path.of(args[0]);
        Path modelFile = Path.of(args[1]);

        if (datasetFile.toAbsolutePath().normalize()
                .equals(modelFile.toAbsolutePath().normalize())) {

            throw new IllegalArgumentException(
                    "Dataset and model files must be different"
            );
        }

        MarkovChainTrainer trainer =
                new MarkovChainTrainer();

        double[][] probabilities =
                trainer.train(datasetFile);

        trainer.print(probabilities);

        trainer.save(probabilities, modelFile);

        System.out.println(
                "Markov model saved to: "
                        + modelFile.toAbsolutePath()
        );
    }
}
