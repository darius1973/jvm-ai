package jvm.ai.project;


import jvm.ai.project.model.JvmSnapshot;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class SnapshotRepository {

    private static final String HEADER =
            "timestamp,heapUsed,heapCommitted,heapMax,"
                    + "youngGcCount,oldGcCount,gcPauseMillis,"
                    + "liveThreads,cpuUsage,requestsPerSecond,"
                    + "errorRate,p95Latency";

    private final Path dataDirectory;

    public SnapshotRepository(Path dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    public synchronized void save(
            UUID experimentId,
            JvmSnapshot snapshot) throws IOException {

        Files.createDirectories(dataDirectory);

        Path file = getFile(experimentId);
        boolean newFile = !Files.exists(file);

        try (BufferedWriter writer = Files.newBufferedWriter(
                file,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND)) {

            if (newFile) {
                writer.write(HEADER);
                writer.newLine();
            }

            writer.write(toCsv(snapshot));
            writer.newLine();
        }
    }

    public List<JvmSnapshot> findByExperimentId(
            UUID experimentId) throws IOException {

        Path file = getFile(experimentId);

        if (!Files.exists(file)) {
            return List.of();
        }

        List<JvmSnapshot> snapshots = new ArrayList<>();

        List<String> lines = Files.readAllLines(file);

        for (int i = 1; i < lines.size(); i++) {
            String[] values = lines.get(i).split(",", -1);

            snapshots.add(new JvmSnapshot(
                    java.time.Instant.parse(values[0]),
                    Double.parseDouble(values[1]),
                    Double.parseDouble(values[2]),
                    Double.parseDouble(values[3]), // heapMax
                    Long.parseLong(values[4]),
                    Long.parseLong(values[5]),
                    Long.parseLong(values[6]),
                    Integer.parseInt(values[7]),
                    Double.parseDouble(values[8]),
                    Double.parseDouble(values[9]),
                    Double.parseDouble(values[10]),
                    Double.parseDouble(values[11])
            ));
        }

        return snapshots;
    }

    private String toCsv(JvmSnapshot snapshot) {
        return String.join(",",
                snapshot.timestamp().toString(),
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
                Double.toString(snapshot.p95Latency())
        );
    }

    private Path getFile(UUID experimentId) {
        return dataDirectory.resolve(experimentId + ".csv");
    }
}
