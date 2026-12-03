package jvm.ai.project.scheduler;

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

        olderSnapshot = null;
        previousSnapshot = null;

        if (predictionEngine.isEmpty()) {
            stopMonitoring(exception);
            return;
        }

        log.error("Monitored application is unavailable: {}",
                exception.toString());
    }

    private void stopMonitoring(Exception exception) {

        log.warn("JVM metrics collection failed: {}",
                exception.toString());

        log.info("Stopping monitoring session: {}",
                monitoringSessionId);

        log.info("Closing monitoring application");

        SpringApplication.exit(applicationContext, () -> 0);
    }
}