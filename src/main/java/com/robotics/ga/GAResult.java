package com.robotics.ga;

import java.util.List;
import java.util.Objects;

/** Complete immutable run history, explicit termination reason, and actual random seed. */
public record GAResult(List<GenerationResult> history, Status status, long randomSeed) {

    public enum Status {
        CONVERGED,
        MAX_GENERATIONS,
        CANCELLED
    }

    public GAResult {
        history = List.copyOf(history);
        Objects.requireNonNull(status, "status");
        if (history.isEmpty()) {
            throw new IllegalArgumentException("A run must include its initial generation.");
        }
    }

    public boolean converged() {
        return status == Status.CONVERGED;
    }

    /** Elitism makes the last generation's best candidate the best of the whole run. */
    public GenerationResult best() {
        return history.get(history.size() - 1);
    }
}
