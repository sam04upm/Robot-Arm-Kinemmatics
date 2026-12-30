package com.robotics.service;

import com.robotics.ga.GAResult;
import com.robotics.ga.GenerationResult;
import com.robotics.ga.GeneticAlgorithm;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.concurrent.Task;

/** The worker never reads controls or mutates the robot used by the display. */
public final class IKSolverTask extends Task<GAResult> {

    private final IKRunRequest request;
    private final AtomicBoolean stopRequested = new AtomicBoolean();
    private final ConcurrentLinkedQueue<GenerationResult> pending = new ConcurrentLinkedQueue<>();
    private volatile long startedNanos;
    private volatile long elapsedNanos;

    public IKSolverTask(IKRunRequest request) {
        this.request = java.util.Objects.requireNonNull(request);
    }

    @Override
    protected GAResult call() {
        startedNanos = System.nanoTime();
        try {
            return new GeneticAlgorithm(request.config()).solve(request.a1(), request.a2(),
                    request.targetX(), request.targetY(), generation -> {
                        pending.add(generation);
                        updateProgress(generation.generation(), Math.max(1, request.config().maxGenerations()));
                        updateMessage("Searching generation " + generation.generation());
                    }, () -> stopRequested.get() || isCancelled());
        } finally {
            elapsedNanos = System.nanoTime() - startedNanos;
        }
    }

    /** Cooperative cancellation retains the engine's partial history in GAResult. */
    public void requestCancellation() {
        stopRequested.set(true);
    }

    public List<GenerationResult> drainGenerations(int limit) {
        List<GenerationResult> drained = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            GenerationResult next = pending.poll();
            if (next == null) {
                break;
            }
            drained.add(next);
        }
        return drained;
    }

    public void discardPending() {
        pending.clear();
    }

    public long elapsedNanos() {
        return elapsedNanos != 0 ? elapsedNanos
                : startedNanos == 0 ? 0 : System.nanoTime() - startedNanos;
    }
}
