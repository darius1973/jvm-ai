package jvm.ai.project.simulators;


import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class AllocationStormSimulator {

    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile long checksum;

    private ExecutorService executor;

    public synchronized void start() {
        if (running.get()) {
            return;
        }

        running.set(true);
        executor = Executors.newSingleThreadExecutor();

        executor.submit(() -> {
            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(10);

            long counter = 0;

            try {
                while (running.get()
                        && System.nanoTime() < deadline) {

                    byte[] allocation = new byte[64 * 1024];

                    allocation[0] = (byte) counter;

                    checksum += allocation[0];

                    counter++;
                }
            } finally {
                running.set(false);

                synchronized (AllocationStormSimulator.this) {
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
