# Demo Application

The `demo-app` module is a standalone Spring Boot application used as
the **application under test** in the JVM AI POC.

Its purpose is to generate controlled workloads that affect JVM
behavior, allowing the monitoring system to collect runtime metrics,
identify JVM states, and build datasets for Markov model training.

## Purpose

The application provides several workload simulators that reproduce
conditions commonly associated with JVM performance degradation and
potential outages.

It runs independently of the monitoring and prediction components.

## Workload Simulators

  -----------------------------------------------------------------------
  Simulator                           Description
  ----------------------------------- -----------------------------------
  `MemoryLeakSimulator`               Gradually retains allocated memory
                                      to increase heap usage.

  `CpuStressSimulator`                Generates CPU load through
                                      intensive computation.

  `AllocationStormSimulator`          Continuously allocates short-lived
                                      objects to increase allocation
                                      pressure and GC activity.

  `ThreadExplosionSimulator`          Creates multiple blocked worker
                                      threads to increase thread usage.

  `DatabaseLatencySimulator`          Simulates slow database operations
                                      through configurable delays.
  -----------------------------------------------------------------------

These simulators are intended to reproduce specific workload conditions
in a controlled environment.

They do not assign JVM states or make predictions. JVM states are
determined independently by the monitoring and dataset components based
on collected metrics.

## Architecture

The demo application runs in its own JVM process.

``` text
demo-app
    |
    +-- Spring Boot application
    |
    +-- Workload simulators
          |
          +-- Memory leak
          +-- CPU stress
          +-- Allocation storm
          +-- Thread explosion
          +-- Database latency
```

The separate `jvm-ai-monitor` application observes the demo
application's JVM and collects runtime metrics.

The collected data is subsequently used by:

-   `jvm-ai-dataset` -- snapshot storage, state detection, and dataset
    generation.
-   `jvm-ai-trainer` -- Markov transition model training.
-   `jvm-ai-predictor` -- outage probability estimation.

## Running the Application

Start the application using Maven:

``` bash
mvn -pl demo-app spring-boot:run
```

Alternatively, build the application:

``` bash
mvn -pl demo-app -am package
```

Then run the generated JAR:

``` bash
java -jar demo-app/target/demo-app.jar
```

## Running Experiments

Workload simulators can be started and stopped through the application's
experiment orchestration code.

Each simulator provides a bounded workload with a corresponding
start/stop lifecycle.

Experiments should be run while `jvm-ai-monitor` is active so that the
resulting JVM behavior is captured.

## Scope

This module deliberately contains no:

-   Markov model training.
-   Outage prediction logic.
-   JVM state classification.
-   Metrics persistence.
-   Monitoring scheduler.

Its sole responsibility is to provide a controllable JVM workload for
the monitoring and prediction POC.
