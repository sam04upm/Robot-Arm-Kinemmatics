package com.robotics.ga;

/** Validated GA parameters; a null seed requests a new, reported seed on each run. */
public record GAConfig(
        int populationSize,
        int maxGenerations,
        double crossoverRate,
        double mutationProbability,
        int tournamentSize,
        int eliteCount,
        double minAngle,
        double maxAngle,
        double targetError,
        Long randomSeed,
        double initialMutationMagnitude,
        double finalMutationMagnitude) {

    public GAConfig() {
        this(200, 2000, 0.8, 0.2, 3, 2,
                -180, 180, 0.01, null, 20, 0.05);
    }

    public GAConfig(int populationSize, int maxGenerations,
            double crossoverRate, double mutationProbability,
            int tournamentSize, int eliteCount, double minAngle, double maxAngle,
            double targetError, Long randomSeed) {
        this(populationSize, maxGenerations, crossoverRate, mutationProbability,
                tournamentSize, eliteCount, minAngle, maxAngle, targetError, randomSeed,
                Math.min(20, maxAngle - minAngle),
                Math.min(0.05, maxAngle - minAngle));
    }

    public GAConfig {
        if (populationSize < 2 || maxGenerations < 0) {
            throw new IllegalArgumentException("Population must be at least 2; generations cannot be negative.");
        }
        if (!isProbability(crossoverRate) || !isProbability(mutationProbability)) {
            throw new IllegalArgumentException("Crossover and mutation probabilities must be in [0, 1].");
        }
        if (tournamentSize < 1 || tournamentSize > populationSize) {
            throw new IllegalArgumentException("Tournament size must be between 1 and the population size.");
        }
        if (eliteCount < 1 || eliteCount >= populationSize) {
            throw new IllegalArgumentException("Elite count must be positive and smaller than the population.");
        }
        double width = maxAngle - minAngle;
        if (!Double.isFinite(minAngle) || !Double.isFinite(maxAngle)
                || !Double.isFinite(width) || width <= 0 || width > 360) {
            throw new IllegalArgumentException("The finite angle interval must span more than 0 and at most 360 degrees.");
        }
        if (!Double.isFinite(targetError) || targetError <= 0 || targetError > 0.01) {
            throw new IllegalArgumentException("Target error must be positive and at most 0.01 units.");
        }
        if (!Double.isFinite(initialMutationMagnitude) || !Double.isFinite(finalMutationMagnitude)
                || finalMutationMagnitude <= 0 || initialMutationMagnitude < finalMutationMagnitude
                || initialMutationMagnitude > width) {
            throw new IllegalArgumentException("Mutation magnitudes must satisfy 0 < final <= initial <= angle span.");
        }
    }

    public static GAConfig defaults() {
        return new GAConfig();
    }

    public GAConfig withSeed(Long seed) {
        return new GAConfig(populationSize, maxGenerations, crossoverRate, mutationProbability,
                tournamentSize, eliteCount, minAngle, maxAngle, targetError, seed,
                initialMutationMagnitude, finalMutationMagnitude);
    }

    public GAConfig withMaxGenerations(int generations) {
        return new GAConfig(populationSize, generations, crossoverRate, mutationProbability,
                tournamentSize, eliteCount, minAngle, maxAngle, targetError, randomSeed,
                initialMutationMagnitude, finalMutationMagnitude);
    }

    /** Gaussian standard deviation in degrees, cooled to its minimum by 75% of the run. */
    public double mutationMagnitude(int generation) {
        if (generation < 0) {
            throw new IllegalArgumentException("Generation cannot be negative.");
        }
        if (generation == 0) {
            return initialMutationMagnitude;
        }
        double progress = Math.min(1, generation / Math.max(1, 0.75 * maxGenerations));
        if (progress == 1) {
            return finalMutationMagnitude;
        }
        return Math.exp((1 - progress) * Math.log(initialMutationMagnitude)
                + progress * Math.log(finalMutationMagnitude));
    }

    private static boolean isProbability(double value) {
        return Double.isFinite(value) && value >= 0 && value <= 1;
    }
}
