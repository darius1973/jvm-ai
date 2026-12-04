package jvm.ai.project.simulators;


import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class CpuStressSimulator {

    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile long result;

    private ExecutorService executor;

    public synchronized void start() {

        if (running.get()) {
            return;
        }

        int workers = Runtime.getRuntime().availableProcessors();

        running.set(true);

        executor = Executors.newFixedThreadPool(workers);

        for (int i = 0; i < workers; i++) {

            executor.submit(() -> {

                long counter = 1;

                while (running.get()
                        && !Thread.currentThread().isInterrupted()) {

                    result = (long) Math.sqrt(counter * 12345.678);

                    counter++;
                }
            });
        }
    }

    public synchronized void stop() {

        running.set(false);

        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    public boolean isRunning() {
        return running.get();
    }
}
