package jvm.ai.project.simulators;


import org.springframework.stereotype.Component;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class ThreadExplosionSimulator {

    private static final int MAX_THREADS = 16;

    private ExecutorService executor;

    private CountDownLatch releaseLatch;

    public synchronized void start() {
        if (executor != null && !executor.isShutdown()) {
            return;
        }

        executor = Executors.newFixedThreadPool(MAX_THREADS);
        releaseLatch = new CountDownLatch(1);

        for (int i = 0; i < MAX_THREADS; i++) {
            executor.submit(() -> {
                try {
                    releaseLatch.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
    }

    public synchronized void stop() {
        if (releaseLatch != null) {
            releaseLatch.countDown();
            releaseLatch = null;
        }

        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }
}
