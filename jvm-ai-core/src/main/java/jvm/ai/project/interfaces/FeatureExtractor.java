package jvm.ai.project.interfaces;


import jvm.ai.project.model.FeatureVector;
import jvm.ai.project.model.JvmSnapshot;

import java.util.List;

public interface FeatureExtractor {
    FeatureVector extract(List<JvmSnapshot> snapshots);
}
