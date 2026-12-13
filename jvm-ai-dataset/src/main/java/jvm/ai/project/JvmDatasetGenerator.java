package jvm.ai.project;


import jvm.ai.project.config.JvmAiConfiguration;
import jvm.ai.project.dataset.JvmDatasetWriter;
import jvm.ai.project.detectors.JvmEventDetector;
import jvm.ai.project.detectors.JvmStateDetector;
import jvm.ai.project.model.JvmEvent;
import jvm.ai.project.model.JvmSnapshot;
import jvm.ai.project.model.JvmState;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
public class JvmDatasetGenerator {

    private final JvmEventDetector eventDetector;
    private final JvmStateDetector stateDetector;

    public JvmDatasetGenerator(JvmAiConfiguration configuration) {
        this.eventDetector = new JvmEventDetector(configuration.detection());
        this.stateDetector = new JvmStateDetector(configuration.states());
    }

    public Path generate(
            Path dataDirectory,
            UUID experimentId,
            Optional<Instant> unavailableAt
    ) throws IOException {

        SnapshotRepository repository =
                new SnapshotRepository(dataDirectory);

        List<JvmSnapshot> snapshots =
                repository.findByExperimentId(experimentId);

        if (snapshots.size() < 2) {
            throw new IllegalStateException(
                    "At least two snapshots are required"
            );
        }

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

        if (unavailableAt.isPresent()) {

            JvmSnapshot unavailableSnapshot = new JvmSnapshot(
                    unavailableAt.get(),
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    -1,
                    -1,
                    -1,
                    -1,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN
            );

            Set<JvmEvent> events =
                    Set.of(JvmEvent.PROCESS_UNAVAILABLE);

            datasetWriter.write(
                    unavailableSnapshot,
                    events,
                    stateDetector.detect(events)
            );
        }

        log.info("Snapshots read: {}", snapshots.size());
        log.info("Snapshots classified: {}", snapshots.size() - 1);
        log.info("Terminal outage recorded: {}", unavailableAt.isPresent());
        log.info("Dataset generated: {}", outputFile.toAbsolutePath());

        return outputFile;
    }
}