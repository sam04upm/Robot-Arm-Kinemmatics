package com.robotics.ga;

/** Best evaluated candidate in one generation; positions come from RobotArm2D FK. */
public record GenerationResult(
        int generation,
        double q1,
        double q2,
        double endEffectorX,
        double endEffectorY,
        double error) {

    public GenerationResult {
        if (generation < 0 || !Double.isFinite(q1) || !Double.isFinite(q2)
                || !Double.isFinite(endEffectorX) || !Double.isFinite(endEffectorY)
                || Double.isNaN(error) || error < 0) {
            throw new IllegalArgumentException("Invalid generation result.");
        }
        // Positive infinity is possible only when a distance exceeds double's range.
    }

    public Chromosome chromosome() {
        return new Chromosome(q1, q2);
    }
}
