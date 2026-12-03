package jvm.ai.project.interfaces;


import jvm.ai.project.model.JvmSnapshot;

public interface JvmMetricsCollector {

    JvmSnapshot collect();

}
