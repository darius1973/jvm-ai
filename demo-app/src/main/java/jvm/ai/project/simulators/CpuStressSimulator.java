package jvm.ai.project.simulators;


import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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

        running.set(true);
        executor = Executors.newSingleThreadExecutor();

        executor.submit(() -> {
            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(15);

            long counter = 1;

            try {
                while (running.get()
                        && System.nanoTime() < deadline) {

                    result = (long) Math.sqrt(counter * 12345.678);

                    counter++;
                }
            } finally {
                running.set(false);
                synchronized (CpuStressSimulator.this) {
                    if (executor != null) {
                        executor.shutdown();
                        executor = null;
                    }
                }
            }
        });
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
