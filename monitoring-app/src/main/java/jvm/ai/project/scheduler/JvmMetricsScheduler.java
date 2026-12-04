package jvm.ai.project.scheduler;

import jvm.ai.project.JvmDatasetGenerator;
import jvm.ai.project.MarkovChainTrainer;
import jvm.ai.project.MarkovPredictionEngine;
import jvm.ai.project.detectors.JvmEventDetector;
import jvm.ai.project.detectors.JvmStateDetector;
import jvm.ai.project.jvm.ai.collector.MicrometerJvmMetricsCollector;
import jvm.ai.project.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import jvm.ai.project.SnapshotRepository;

@Slf4j
@Component
@RequiredArgsConstructor
public class JvmMetricsScheduler {

    private final MicrometerJvmMetricsCollector metricsCollector;
    private final SnapshotRepository snapshotRepository;
    private final ConfigurableApplicationContext applicationContext;

    private final JvmEventDetector eventDetector;
    private final JvmStateDetector stateDetector;
    private final Optional<MarkovPredictionEngine> predictionEngine;

    private final UUID monitoringSessionId = UUID.randomUUID();

    private JvmSnapshot olderSnapshot;
    private JvmSnapshot previousSnapshot;

    @Scheduled(fixedRate = 5000)
    public void collectMetrics() {

        JvmSnapshot snapshot;

        try {
            snapshot = metricsCollector.collect();
        } catch (Exception exception) {
            handleCollectionFailure(exception);
            return;
        }

        try {
            snapshotRepository.save(monitoringSessionId, snapshot);

            if (predictionEngine.isPresent()) {
                processPrediction(snapshot);
            } else {
                log.info("Training mode - JVM snapshot collected at {}",
                        snapshot.timestamp());
            }

            olderSnapshot = previousSnapshot;
            previousSnapshot = snapshot;

        } catch (Exception exception) {
            olderSnapshot = null;
            previousSnapshot = null;

            log.error("Failed to process JVM metrics", exception);
        }
    }

    private void processPrediction(JvmSnapshot snapshot) {

        if (previousSnapshot == null) {
            return;
        }

        Set<JvmEvent> events =
                eventDetector.detect(olderSnapshot, previousSnapshot, snapshot);

        JvmState currentState = stateDetector.detect(events);

        log.info("Current JVM state: {}", currentState);

        if (currentState == JvmState.NORMAL) {
            return;
        }

        Prediction prediction =
                predictionEngine.orElseThrow().predict(currentState);

        log.info("Detected JVM events: {}", events);
        log.info("Prediction: {}", prediction);

        if (prediction.type() == PredictionType.INCIDENT_EXPECTED) {
            log.warn("""

            ================ JVM FAILURE PREDICTION ================
            Current state                            : {}
            Failure probability within ({} min)      : {}%
            Average predicted time to failure        : {}
            90% failure horizon                      : {}
            Decision                                 : {}
            Predicted evolution                      : {}
            ========================================================
            """,
                    currentState,
                    prediction.predictionWindow().toMinutes(),
                    String.format("%.4f", prediction.probability() * 100),
                    prediction.expectedDuration()
                            .map(duration -> Math.round(duration.toMillis() / 1000.0) + " seconds")
                            .orElse("Unavailable"),
                    prediction.failureHorizon()
                            .map(duration -> duration.toSeconds() + " seconds")
                            .orElse("Not reached"),
                    prediction.type(),
                    prediction.predictedEvolution());
        }
    }

    private void handleCollectionFailure(Exception exception) {

        Instant unavailableAt = Instant.now();

        olderSnapshot = null;
        previousSnapshot = null;

        if (predictionEngine.isEmpty()) {
            completeTraining(unavailableAt, exception);
            return;
        }

        log.error("Monitored application is unavailable: {}",
                exception.toString());
    }

    private void completeTraining(
            Instant unavailableAt,
            Exception exception
    ) {

        log.warn("JVM metrics collection failed: {}",
                exception.toString());

        log.info("Completing training session: {}",
                monitoringSessionId);

        int exitCode = 0;

        try {
            Path dataDirectory = Path.of("data", "experiments");
            Path modelFile = Path.of("data", "models", "markov-model.csv");

            log.info("Generating classified dataset");

            Path datasetFile = new JvmDatasetGenerator().generate(
                    dataDirectory,
                    monitoringSessionId,
                    Optional.of(unavailableAt)
            );

            log.info("Training Markov model");

            MarkovChainTrainer trainer = new MarkovChainTrainer();

            double[][] probabilities = trainer.train(datasetFile);

            trainer.print(probabilities);
            trainer.save(probabilities, modelFile);

            log.info("""

                ================ JVM TRAINING COMPLETED ================
                Training session   : {}
                Raw dataset        : {}
                Classified dataset : {}
                Trained model      : {}
                ========================================================
                """,
                    monitoringSessionId,
                    dataDirectory.resolve(monitoringSessionId + ".csv"),
                    datasetFile,
                    modelFile
            );

        } catch (Exception trainingException) {
            exitCode = 1;
            log.error("Training failed", trainingException);

        } finally {
            log.info("Closing monitoring application");

            int finalExitCode = exitCode;
            SpringApplication.exit(applicationContext, () -> finalExitCode);
        }
    }
}