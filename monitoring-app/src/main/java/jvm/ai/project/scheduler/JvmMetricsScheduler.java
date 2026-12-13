package jvm.ai.project.scheduler;

import jvm.ai.project.JvmDatasetGenerator;
import jvm.ai.project.MarkovChainTrainer;
import jvm.ai.project.MarkovPredictionEngine;
import jvm.ai.project.config.JvmAiConfiguration;
import jvm.ai.project.detectors.JvmEventDetector;
import jvm.ai.project.detectors.JvmStateDetector;
import jvm.ai.project.jvm.ai.collector.MicrometerJvmMetricsCollector;
import jvm.ai.project.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import jvm.ai.project.SnapshotRepository;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Component
@RequiredArgsConstructor
public class JvmMetricsScheduler {

    private final MicrometerJvmMetricsCollector metricsCollector;
    private final SnapshotRepository snapshotRepository;
    private final ConfigurableApplicationContext applicationContext;

    private final JvmAiConfiguration configuration;

    private final JvmEventDetector eventDetector;
    private final JvmStateDetector stateDetector;
    private final Optional<MarkovPredictionEngine> predictionEngine;

    private final UUID monitoringSessionId = UUID.randomUUID();

    private JvmSnapshot olderSnapshot;
    private JvmSnapshot previousSnapshot;

    private boolean trainingCompleted;

    public synchronized void finishTraining() {

        if (predictionEngine.isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Application is running in prediction mode"
            );
        }

        completeTraining(Optional.empty());
    }

    @Scheduled(fixedRate = 5000)
    public void collectMetrics() {

        if (trainingCompleted) {
            return;
        }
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

        log.info("Current JVM state: {}", currentState.name());

        boolean isDefaultState = configuration.states().stream()
                .anyMatch(definition ->
                        definition.defaultState()
                                && definition.name().equals(currentState));

        if (isDefaultState) {
            return;
        }

        Prediction prediction =
                predictionEngine.orElseThrow().predict(currentState);

        log.info("Detected JVM events: {}", events);
        log.info("Prediction: {}", prediction);

        if (prediction.type() == PredictionType.HIGH_RISK
                || prediction.type() == PredictionType.CRITICAL_RISK) {

            log.warn("""

            ================ JVM FAILURE PREDICTION ================
            Current state                       : {}
            Failure probability within ({})     : {}%
            Average predicted time to failure   : {}
            {}% failure horizon                 : {}
            Risk level                          : {}
            Most likely failure path            : {}
            ========================================================
            """,
                    currentState.name(),
                    prediction.predictionWindow(),
                    String.format("%.4f", prediction.probability() * 100),
                    prediction.expectedDuration()
                            .map(duration -> Math.round(
                                    duration.toMillis() / 1000.0
                            ) + " seconds")
                            .orElse("Unavailable"),
                    configuration.prediction().failureHorizonThreshold() * 100,
                    prediction.failureHorizon()
                            .map(duration -> duration.toSeconds() + " seconds")
                            .orElse("Not reached"),
                    prediction.type(),
                    prediction.predictedEvolution());
        }
    }

    private void handleCollectionFailure(Exception exception) {

        olderSnapshot = null;
        previousSnapshot = null;

        if (predictionEngine.isEmpty()) {

            log.warn("JVM metrics collection failed: {}",
                    exception.toString());

            completeTraining(Optional.of(Instant.now()));
            return;
        }

        log.error("Monitored application is unavailable: {}",
                exception.toString());
    }

    private void completeTraining(Optional<Instant> unavailableAt) {

        if (trainingCompleted) {
            return;
        }
        trainingCompleted = true;
        log.info("Completing training session: {}", monitoringSessionId);
        int exitCode = 0;

        try {
            Path dataDirectory = Path.of("data", "experiments");
            Path modelFile = Path.of("data", "models", "markov-model.csv");

            log.info("Generating classified dataset");

            Path datasetFile = new JvmDatasetGenerator(configuration).generate(
                    dataDirectory,
                    monitoringSessionId,
                    unavailableAt
            );

            log.info("Training cumulative Markov model");

            MarkovChainTrainer trainer = new MarkovChainTrainer(configuration);

            double[][] probabilities = trainer.train(
                    dataDirectory.resolve("classified")
            );

            trainer.print(probabilities);
            trainer.save(probabilities, modelFile);

            log.info("""

                ================ JVM TRAINING COMPLETED ================
                Training session   : {}
                Completion reason  : {}
                Raw dataset        : {}
                Classified dataset : {}
                Trained model      : {}
                ========================================================
                """,
                    monitoringSessionId,
                    unavailableAt.isPresent()
                            ? "PROCESS_UNAVAILABLE"
                            : "NORMAL_COMPLETION",
                    dataDirectory.resolve(monitoringSessionId + ".csv"),
                    datasetFile,
                    modelFile
            );

        } catch (Exception exception) {
            exitCode = 1;
            log.error("Training failed", exception);

        } finally {

            int finalExitCode = exitCode;
            log.info("Closing monitoring application");
            new Thread(() ->
                    SpringApplication.exit(
                            applicationContext,
                            () -> finalExitCode
                    )
            ).start();
        }
    }
}