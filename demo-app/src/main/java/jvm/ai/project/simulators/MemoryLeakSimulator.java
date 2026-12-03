package jvm.ai.project.simulators;


import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
public class MemoryLeakSimulator {

    private static final int CHUNK_SIZE = 1024 * 1024;
    private static final int MAX_CHUNKS = 512;

    private final List<byte[]> retainedObjects =
            new ArrayList<>();

    private ScheduledExecutorService executor;

    public synchronized void start() {

        if (executor != null && !executor.isShutdown()) {
            return;
        }

        executor = Executors.newSingleThreadScheduledExecutor();

        executor.scheduleAtFixedRate(() -> {

            synchronized (MemoryLeakSimulator.this) {

                if (retainedObjects.size() < MAX_CHUNKS) {
                    retainedObjects.add(new byte[CHUNK_SIZE]);
                }
            }

        }, 0, 500, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {

        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }

        retainedObjects.clear();
    }

    public synchronized int getRetainedMegabytes() {
        return retainedObjects.size() * CHUNK_SIZE
                / (1024 * 1024);
    }
}