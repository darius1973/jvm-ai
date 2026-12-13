package jvm.ai.project.model;

public record EventDefinition(
        String name,
        String metric,
        Operator operator,
        double threshold
) {}
