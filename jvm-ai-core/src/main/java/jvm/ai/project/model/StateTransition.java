package jvm.ai.project.model;


public record StateTransition(
        JvmState from,
        JvmState to
) {}
