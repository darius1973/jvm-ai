package jvm.ai.project.service;


import jvm.ai.project.experiment.ExperimentType;
import jvm.ai.project.simulators.AllocationStormSimulator;
import jvm.ai.project.simulators.CpuStressSimulator;
import jvm.ai.project.simulators.MemoryLeakSimulator;
import jvm.ai.project.simulators.ThreadExplosionSimulator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExperimentService {

    private final MemoryLeakSimulator memoryLeakSimulator;
    private final CpuStressSimulator cpuStressSimulator;
    private final AllocationStormSimulator allocationStormSimulator;
    private final ThreadExplosionSimulator threadExplosionSimulator;
    private volatile UUID activeExperimentId;

    public void start(ExperimentType experiment) {
        switch (experiment) {
            case MEMORY_LEAK -> memoryLeakSimulator.start();
            case CPU_STRESS -> cpuStressSimulator.start();
            case ALLOCATION_STORM -> allocationStormSimulator.start();
            case THREAD_EXPLOSION -> threadExplosionSimulator.start();
        }
        activeExperimentId = UUID.randomUUID();
    }

    public void stop(ExperimentType experiment) {
        switch (experiment) {
            case MEMORY_LEAK -> memoryLeakSimulator.stop();
            case CPU_STRESS -> cpuStressSimulator.stop();
            case ALLOCATION_STORM -> allocationStormSimulator.stop();
            case THREAD_EXPLOSION -> threadExplosionSimulator.stop();
        }
    }

    public void stopAll() {
        memoryLeakSimulator.stop();
        cpuStressSimulator.stop();
        allocationStormSimulator.stop();
        threadExplosionSimulator.stop();
    }

    public Optional<UUID> getActiveExperimentId() {
        return Optional.ofNullable(activeExperimentId);
    }
}