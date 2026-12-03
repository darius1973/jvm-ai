package jvm.ai.project.dataset;


import jvm.ai.project.model.JvmEvent;
import jvm.ai.project.model.JvmSnapshot;
import jvm.ai.project.model.JvmState;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collection;
import java.util.Objects;
import java.util.stream.Collectors;

public class JvmDatasetWriter {

    private static final String HEADER =
            "timestamp,heap_used,heap_committed,heap_max,"
                    + "young_gc_count,old_gc_count,gc_pause_ms,"
                    + "live_threads,cpu_usage,requests_per_second,"
                    + "error_rate,p95_latency_ms,events,state";

    private final Path outputFile;

    public JvmDatasetWriter(Path outputFile) {
        this.outputFile = Objects.requireNonNull(outputFile);
    }

    public synchronized void write(
            JvmSnapshot snapshot,
            Collection<JvmEvent> events,
            JvmState state
    ) throws IOException {

        Objects.requireNonNull(snapshot, "Snapshot cannot be null");
        Objects.requireNonNull(events, "Events cannot be null");
        Objects.requireNonNull(state, "State cannot be null");

        Path parent = outputFile.toAbsolutePath().getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        boolean writeHeader =
                !Files.exists(outputFile)
                        || Files.size(outputFile) == 0;

        try (BufferedWriter writer = Files.newBufferedWriter(
                outputFile,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        )) {

            if (writeHeader) {
                writer.write(HEADER);
                writer.newLine();
            }

            writer.write(toCsvRow(snapshot, events, state));
            writer.newLine();
        }
    }

    private String toCsvRow(
            JvmSnapshot snapshot,
            Collection<JvmEvent> events,
            JvmState state
    ) {

        String eventNames = events.isEmpty()
                ? "NONE"
                : events.stream()
                .map(Enum::name)
                .sorted()
                .collect(Collectors.joining(";"));

        return String.join(",",
                csv(snapshot.timestamp().toString()),
                Double.toString(snapshot.heapUsed()),
                Double.toString(snapshot.heapCommitted()),
                Double.toString(snapshot.heapMax()),
                Long.toString(snapshot.youngGcCount()),
                Long.toString(snapshot.oldGcCount()),
                Long.toString(snapshot.gcPauseMillis()),
                Integer.toString(snapshot.liveThreads()),
                Double.toString(snapshot.processCpuUsage()),
                Double.toString(snapshot.requestsPerSecond()),
                Double.toString(snapshot.errorRate()),
                Double.toString(snapshot.p95Latency()),
                csv(eventNames),
                csv(state.name())
        );
    }

    private String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}