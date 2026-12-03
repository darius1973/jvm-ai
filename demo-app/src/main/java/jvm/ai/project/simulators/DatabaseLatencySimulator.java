package jvm.ai.project.simulators;


import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
public class DatabaseLatencySimulator {

    public void simulateDelay() {
        simulateDelay(Duration.ofSeconds(2));
    }

    public void simulateDelay(Duration duration) {
        long millis = Math.max(
                0,
                Math.min(duration.toMillis(), 10_000)
        );

        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Database simulation interrupted", e
            );
        }
    }
}
