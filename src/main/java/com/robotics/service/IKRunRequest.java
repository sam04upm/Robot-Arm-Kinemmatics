package com.robotics.service;

import com.robotics.ga.GAConfig;

import java.util.Objects;

/** Immutable inputs shared by the worker, replay and CSV export. */
public record IKRunRequest(double a1, double a2, double targetX, double targetY, GAConfig config) {

    public IKRunRequest {
        Objects.requireNonNull(config, "config");
        if (!Double.isFinite(a1) || !Double.isFinite(a2) || a1 <= 0 || a2 <= 0
                || !Double.isFinite(a1 + a2)) {
            throw new IllegalArgumentException("Arm lengths and their sum must be finite and greater than zero.");
        }
        if (!Double.isFinite(targetX) || !Double.isFinite(targetY)) {
            throw new IllegalArgumentException("Target X and Y must be finite numbers.");
        }
    }

    public boolean reachable() {
        double radius = Math.hypot(targetX, targetY);
        double outer = a1 + a2;
        double inner = Math.abs(a1 - a2);
        double tolerance = 8 * Math.ulp(Math.max(outer, radius));
        return Double.isFinite(radius)
                && !(radius > outer && radius - outer > tolerance)
                && !(radius < inner && inner - radius > tolerance);
    }
}
