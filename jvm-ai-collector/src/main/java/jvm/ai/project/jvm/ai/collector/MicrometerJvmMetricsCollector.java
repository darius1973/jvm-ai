package jvm.ai.project.jvm.ai.collector;


import com.sun.management.OperatingSystemMXBean;

import jvm.ai.project.model.JvmSnapshot;

import javax.management.MBeanServerConnection;
import javax.management.remote.JMXConnector;
import javax.management.remote.JMXConnectorFactory;
import javax.management.remote.JMXServiceURL;

import java.io.IOException;
import java.lang.management.*;
import java.time.Instant;
import java.util.List;

public class MicrometerJvmMetricsCollector
        implements AutoCloseable {

    private final JMXConnector connector;
    private final MemoryMXBean memoryMXBean;
    private final ThreadMXBean threadMXBean;
    private final OperatingSystemMXBean osMXBean;
    private final List<GarbageCollectorMXBean> gcBeans;

    public MicrometerJvmMetricsCollector(String jmxUrl)
            throws IOException {

        connector = JMXConnectorFactory.connect(
                new JMXServiceURL(jmxUrl)
        );

        MBeanServerConnection connection =
                connector.getMBeanServerConnection();

        memoryMXBean = ManagementFactory.getPlatformMXBean(
                connection, MemoryMXBean.class
        );

        threadMXBean = ManagementFactory.getPlatformMXBean(
                connection, ThreadMXBean.class
        );

        osMXBean = ManagementFactory.getPlatformMXBean(
                connection, OperatingSystemMXBean.class
        );

        gcBeans = ManagementFactory.getPlatformMXBeans(
                connection, GarbageCollectorMXBean.class
        );
    }

    public JvmSnapshot collect() {

        MemoryUsage heap = memoryMXBean.getHeapMemoryUsage();

        return new JvmSnapshot(
                Instant.now(),
                heap.getUsed(),
                heap.getCommitted(),
                heap.getMax(),
                youngGcCount(),
                oldGcCount(),
                gcPauseMillis(),
                threadMXBean.getThreadCount(),
                osMXBean.getProcessCpuLoad(),
                Double.NaN,
                Double.NaN,
                Double.NaN
        );
    }

    private long youngGcCount() {
        return gcBeans.stream()
                .filter(gc -> {
                    String name = gc.getName().toLowerCase();
                    return name.contains("young")
                            || name.contains("scavenge")
                            || name.contains("parnew")
                            || name.contains("new generation")
                            || name.equals("copy");
                })
                .mapToLong(gc ->
                        Math.max(gc.getCollectionCount(), 0))
                .sum();
    }

    private long oldGcCount() {
        return gcBeans.stream()
                .filter(gc -> {
                    String name = gc.getName().toLowerCase();
                    return name.contains("old")
                            || name.contains("tenured")
                            || name.contains("mark")
                            || name.contains("cms");
                })
                .mapToLong(gc ->
                        Math.max(gc.getCollectionCount(), 0))
                .sum();
    }

    private long gcPauseMillis() {
        return gcBeans.stream()
                .mapToLong(gc ->
                        Math.max(gc.getCollectionTime(), 0))
                .sum();
    }

    @Override
    public void close() throws IOException {
        connector.close();
    }
}