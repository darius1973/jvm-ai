package jvm.ai.project.model;


public record JvmState(String name) {

    public JvmState {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "State name cannot be empty"
            );
        }
    }

}
