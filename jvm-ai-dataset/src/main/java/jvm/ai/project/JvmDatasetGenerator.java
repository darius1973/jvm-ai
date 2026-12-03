package jvm.ai.project;


import jvm.ai.project.config.JvmDetectionConfig;
import jvm.ai.project.dataset.JvmDatasetWriter;
import jvm.ai.project.detectors.JvmEventDetector;
import jvm.ai.project.detectors.JvmStateDetector;
import jvm.ai.project.model.JvmEvent;
import jvm.ai.project.model.JvmSnapshot;
import jvm.ai.project.model.JvmState;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class JvmDatasetGenerator {

    public static void main(String[] args) throws Exception {

        if (args.length != 2) {
            throw new IllegalArgumentException(
                    "Usage: JvmDatasetGenerator <dataDirectory> <experimentId>"
            );
        }

        Path dataDirectory = Path.of(args[0]);
        UUID experimentId = UUID.fromString(args[1]);

        SnapshotRepository repository =
                new SnapshotRepository(dataDirectory);

        List<JvmSnapshot> snapshots =
                repository.findByExperimentId(experimentId);

        if (snapshots.size() < 2) {
            throw new IllegalStateException(
                    "At least two snapshots are required"
            );
        }

        JvmDetectionConfig config =
                JvmDetectionConfig.defaults();

        JvmEventDetector eventDetector =
                new JvmEventDetector(config);

        JvmStateDetector stateDetector =
                new JvmStateDetector();

        Path outputFile = dataDirectory
                .resolve("classified")
                .resolve(experimentId + ".csv");

        if (Files.exists(outputFile)) {
            throw new IllegalStateException(
                    "Dataset already exists: " + outputFile
            );
        }

        JvmDatasetWriter datasetWriter =
                new JvmDatasetWriter(outputFile);

        for (int i = 1; i < snapshots.size(); i++) {

            JvmSnapshot older = i >= 2
                    ? snapshots.get(i - 2)
                    : null;

            JvmSnapshot previous = snapshots.get(i - 1);
            JvmSnapshot current = snapshots.get(i);

            Set<JvmEvent> events =
                    eventDetector.detect(older, previous, current);

            JvmState state =
                    stateDetector.detect(events);

            datasetWriter.write(current, events, state);
        }

        System.out.println("Snapshots read: " + snapshots.size());
        System.out.println("Snapshots classified: " + (snapshots.size() - 1));
        System.out.println("Dataset generated: "
                + outputFile.toAbsolutePath());
    }
}
