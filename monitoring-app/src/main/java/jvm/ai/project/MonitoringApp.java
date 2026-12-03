package jvm.ai.project;


import jvm.ai.project.config.JvmDetectionConfig;
import jvm.ai.project.detectors.JvmEventDetector;
import jvm.ai.project.detectors.JvmStateDetector;
import jvm.ai.project.jvm.ai.collector.MicrometerJvmMetricsCollector;
import jvm.ai.project.model.MarkovModel;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;

@SpringBootApplication
@EnableScheduling
public class MonitoringApp {

    public static void main(String[] args) {
        SpringApplication.run(MonitoringApp.class, args);
    }

    @Bean
    public SnapshotRepository snapshotRepository() {
        return new SnapshotRepository(
                Path.of("data", "experiments")
        );
    }

    @Bean(destroyMethod = "close")
    public MicrometerJvmMetricsCollector jvmMetricsCollector()
            throws IOException {

        return new MicrometerJvmMetricsCollector(
                "service:jmx:rmi:///jndi/rmi://localhost:9010/jmxrmi"
        );
    }

    @Bean
    public JvmEventDetector jvmEventDetector() {
        return new JvmEventDetector(
                JvmDetectionConfig.defaults()
        );
    }

    @Bean
    public JvmStateDetector jvmStateDetector() {
        return new JvmStateDetector();
    }

    @Bean
    @ConditionalOnProperty(
            name = "jvm.ai.prediction.enabled",
            havingValue = "true"
    )
    public MarkovPredictionEngine markovPredictionEngine()
            throws IOException {

        MarkovModel model = new MarkovModelLoader().load(
                Path.of("data", "models", "markov-model.csv"),
                Duration.ofSeconds(5)
        );

        return new MarkovPredictionEngine(
                model,
                Duration.ofMinutes(5),
                0.30
        );
    }
}