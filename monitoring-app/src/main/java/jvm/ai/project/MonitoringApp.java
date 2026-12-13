package jvm.ai.project;


import jvm.ai.project.config.JvmAiConfiguration;
import jvm.ai.project.detectors.JvmEventDetector;
import jvm.ai.project.detectors.JvmStateDetector;
import jvm.ai.project.jvm.ai.collector.MicrometerJvmMetricsCollector;
import jvm.ai.project.model.JvmState;
import jvm.ai.project.model.MarkovModel;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationPropertiesBinding;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.convert.converter.Converter;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(JvmAiConfiguration.class)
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
    public JvmEventDetector jvmEventDetector(
            JvmAiConfiguration configuration
    ) {
        return new JvmEventDetector(configuration.detection());
    }

    @Bean
    public JvmStateDetector jvmStateDetector(
            JvmAiConfiguration configuration
    ) {
        return new JvmStateDetector(configuration.states());
    }

    @Bean
    @ConditionalOnProperty(
            name = "jvm.ai.prediction.enabled",
            havingValue = "true"
    )
    public MarkovPredictionEngine markovPredictionEngine(
            JvmAiConfiguration configuration
    ) throws IOException {

        MarkovModel model = new MarkovModelLoader().load(
                Path.of("data", "models", "markov-model.csv"),
                Duration.ofSeconds(5)
        );

        return new MarkovPredictionEngine(
                model,
                configuration.prediction()
        );
    }

    @Bean
    @ConfigurationPropertiesBinding
    public static Converter<String, JvmState> jvmStateConverter() {
        return new Converter<String, JvmState>() {
            @Override
            public JvmState convert(String source) {
                return new JvmState(source);
            }
        };
    }
}