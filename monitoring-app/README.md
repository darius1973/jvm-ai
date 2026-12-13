# Monitoring App

## Overview

Monitoring App is a Spring Boot application designed to monitor JVM behavior and predict JVM outages using a machine learning model based on Markov chains.

The application operates in two modes: training and prediction.

## Functionality

- Collects JVM metrics remotely through JMX every five seconds.
- Persists timestamped JVM snapshots in CSV files.
- Detects JVM events based on configurable thresholds.
- Classifies JVM states according to predefined events and priorities.
- Generates classified datasets for model training.
- Trains a Markov model by calculating state transition probabilities.
- Predicts JVM outage probability, risk level, expected time to failure and the most likely failure path.

## Configuration

JVM detection thresholds, state definitions and prediction parameters are configured in:

`config/jvm-ai.yaml`

The operating mode is configured in:

`monitoring-app/src/main/resources/application.properties`

## Running the Application

Run both applications from the root directory of the project.

### 1. Start Demo App

Start Demo App with the following JVM options to enable remote JMX monitoring:

```properties
-Dcom.sun.management.jmxremote
-Dcom.sun.management.jmxremote.port=9010
-Dcom.sun.management.jmxremote.rmi.port=9010
-Dcom.sun.management.jmxremote.authenticate=false
-Dcom.sun.management.jmxremote.ssl=false
-Djava.rmi.server.hostname=localhost
```

Demo App runs on port 8080.

These JMX settings are intended for local experimentation only.

### 2. Training Mode

Set the following property in `application.properties`:

```properties
jvm.ai.prediction.enabled=false
```

Start Monitoring App by running the `MonitoringApp` main class.

Trigger a memory leak in Demo App:

```bash
curl -X POST http://localhost:8080/experiments/MEMORY_LEAK/start
```

Monitoring App collects JVM metrics throughout the experiment.

When the monitored application becomes unavailable, Monitoring App automatically generates a classified dataset, trains the cumulative Markov model, saves the transition matrix and shuts down.

Repeat the experiment to enrich the training dataset.

### 3. Prediction Mode

Set the following property in `application.properties`:

```properties
jvm.ai.prediction.enabled=true
```

Restart Demo App and Monitoring App.

Monitoring App loads the previously trained Markov model and performs real-time predictions based on the detected JVM state.

Trigger another memory leak and observe the monitoring logs for:

- Current JVM state
- Detected JVM events
- Outage probability
- Risk level
- Expected time to failure
- Most likely failure path

## Generated Data

| Location | Description |
|---|---|
| `data/experiments/` | Raw JVM snapshots |
| `data/experiments/classified/` | Classified training datasets |
| `data/models/markov-model.csv` | Trained Markov transition matrix |

## Limitations

The application is a proof of concept. Prediction accuracy depends on the quality, quantity and diversity of the training datasets. Additional training scenarios and validation are required before using the model in production.
