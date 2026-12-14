# JVM AI – Predicting JVM Outages with Machine Learning

## Overview

JVM AI is a proof-of-concept Java project demonstrating how Markov chains can be used to predict JVM outages with minimal computational overhead.

The project uses data collected during stress testing to train a predictive model. During live monitoring, the trained model estimates the probability of an outage and the most likely sequence of JVM states leading to failure.

## Project Structure

| Module | Description |
|---|---|
| `jvm-ai-core` | Common interfaces, models, configuration, event detection and state classification. |
| `jvm-ai-collector` | Collects JVM metrics remotely through JMX. |
| `jvm-ai-dataset` | Persists JVM snapshots and generates classified training datasets. |
| `jvm-ai-trainer` | Trains the Markov model by calculating state transition probabilities. |
| `jvm-ai-predictor` | Loads the trained model and predicts JVM outages. |
| `demo-app` | Spring Boot application equipped with stress simulators. |
| `monitoring-app` | Spring Boot application coordinating metrics collection, training and live prediction. |

## Configuration

The shared configuration is located in `config/jvm-ai.yaml`. It defines event detection thresholds, JVM states, state priorities and prediction parameters.

The monitoring application operates in training or prediction mode, controlled by the `jvm.ai.prediction.enabled` property in `monitoring-app/src/main/resources/application.properties`.

## Running the Experiment

Run the applications from the project root directory, using their main classes in IntelliJ IDEA.

### 1. Start DemoApp

Enable remote JMX using the following JVM options:

```text
-Dcom.sun.management.jmxremote
-Dcom.sun.management.jmxremote.port=9010
-Dcom.sun.management.jmxremote.rmi.port=9010
-Dcom.sun.management.jmxremote.authenticate=false
-Dcom.sun.management.jmxremote.ssl=false
-Djava.rmi.server.hostname=localhost
```

These JMX settings are intended for local experimentation only.

### 2. Train the Model

Set the following property in the monitoring application's `application.properties`:

```properties
jvm.ai.prediction.enabled=false
```

Start MonitoringApp and trigger a memory leak:

```bash
curl -X POST http://localhost:8080/experiments/MEMORY_LEAK/start
```

MonitoringApp collects JVM metrics every five seconds. When metrics collection fails, it completes the training session, generates a classified dataset, trains the cumulative Markov model and saves the transition matrix.

Repeat the experiment to enrich the training dataset.

### 3. Run Live Prediction

Set:

```properties
jvm.ai.prediction.enabled=true
```

Restart DemoApp and MonitoringApp, trigger another memory leak and observe the monitoring logs.

The trained model provides:

- Outage probability within the configured prediction window
- Risk level
- Estimated time to failure
- Failure probability horizon
- Most likely failure path

## Generated Data

| Location | Content |
|---|---|
| `data/experiments/` | Raw JVM snapshots |
| `data/experiments/classified/` | Classified training datasets |
| `data/models/markov-model.csv` | Trained Markov transition matrix |

## Limitations

This project is a proof of concept. Its predictions depend on the quality and diversity of the training data. Additional training scenarios and validation are required before production use.
