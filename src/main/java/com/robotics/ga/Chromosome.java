package com.robotics.ga;

/** Immutable, real-valued joint angles in degrees. */
public record Chromosome(double q1, double q2) {

    public Chromosome {
        if (!Double.isFinite(q1) || !Double.isFinite(q2)) {
            throw new IllegalArgumentException("Joint angles must be finite.");
        }
    }

    public Chromosome normalized(double minAngle, double maxAngle) {
        return new Chromosome(
                normalizeAngle(q1, minAngle, maxAngle),
                normalizeAngle(q2, minAngle, maxAngle));
    }

    /** Wrap into [minAngle, maxAngle); 180 and -180 describe the same default pose. */
    public static double normalizeAngle(double angle, double minAngle, double maxAngle) {
        double width = maxAngle - minAngle;
        if (!Double.isFinite(angle) || !Double.isFinite(minAngle)
                || !Double.isFinite(maxAngle) || !Double.isFinite(width) || width <= 0 || width > 360) {
            throw new IllegalArgumentException("Angle and angle interval must be finite and valid.");
        }

        // Separate remainders avoid overflowing angle - minAngle for large values.
        double offset = (angle % width - minAngle % width) % width;
        if (offset < 0) {
            offset += width;
        }
        double result = minAngle + offset;
        return result >= maxAngle ? minAngle : result;
    }
}
