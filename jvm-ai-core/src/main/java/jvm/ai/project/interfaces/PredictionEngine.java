package jvm.ai.project.interfaces;


import jvm.ai.project.model.FeatureVector;
import jvm.ai.project.model.Prediction;

public interface PredictionEngine {
    Prediction predict(FeatureVector features);
}
