package com.robotics.ga;

import com.robotics.kinematics.RobotArm2D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Genetic inverse kinematics using only the existing, custom RobotArm2D FK. */
public final class GeneticAlgorithm {

    private static final int STAGNATION_LIMIT = 50;
    private static final double IMMIGRANT_FRACTION = 0.10;
    private static final Comparator<Candidate> BY_ERROR = Comparator.comparingDouble(Candidate::error);

    private final GAConfig config;

    public GeneticAlgorithm() {
        this(GAConfig.defaults());
    }

    public GeneticAlgorithm(GAConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    public GAConfig config() {
        return config;
    }

    /** Snapshot lengths only; the supplied Part A model is never mutated. */
    public GAResult solve(RobotArm2D robot, double targetX, double targetY) {
        Objects.requireNonNull(robot, "robot");
        return solve(robot.getA1(), robot.getA2(), targetX, targetY);
    }

    public GAResult solve(double a1, double a2, double targetX, double targetY) {
        return solve(a1, a2, targetX, targetY, generation -> { }, () -> false);
    }

    /** Callbacks execute on the calling thread, not on the JavaFX application thread. */
    public GAResult solve(double a1, double a2, double targetX, double targetY,
            Consumer<GenerationResult> onGeneration, BooleanSupplier cancelled) {
        validateTarget(a1, a2, targetX, targetY);
        Objects.requireNonNull(onGeneration, "onGeneration");
        Objects.requireNonNull(cancelled, "cancelled");

        long seed = config.randomSeed() == null ? new Random().nextLong() : config.randomSeed();
        Random random = new Random(seed);
        RobotArm2D evaluationArm = new RobotArm2D(a1, a2);
        List<Candidate> population = new ArrayList<>(config.populationSize());

        // Uniform random initialization explores both joint angles independently.
        for (int i = 0; i < config.populationSize(); i++) {
            population.add(evaluate(randomChromosome(random), evaluationArm, targetX, targetY));
        }

        List<GenerationResult> history = new ArrayList<>();
        double previousBest = Double.POSITIVE_INFINITY;
        int stagnantGenerations = 0;

        for (int generation = 0; ; generation++) {
            population.sort(BY_ERROR);
            Candidate best = population.get(0);
            GenerationResult snapshot = new GenerationResult(generation,
                    best.chromosome().q1(), best.chromosome().q2(), best.x(), best.y(), best.error());
            history.add(snapshot);
            onGeneration.accept(snapshot);

            // A generation limit is a separate outcome, never implicit success.
            if (best.error() < config.targetError()) {
                return new GAResult(history, GAResult.Status.CONVERGED, seed);
            }
            if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) {
                return new GAResult(history, GAResult.Status.CANCELLED, seed);
            }
            if (generation == config.maxGenerations()) {
                return new GAResult(history, GAResult.Status.MAX_GENERATIONS, seed);
            }

            stagnantGenerations = best.error() < previousBest ? 0 : stagnantGenerations + 1;
            previousBest = best.error();
            boolean restoreDiversity = stagnantGenerations >= STAGNATION_LIMIT;
            if (restoreDiversity) {
                stagnantGenerations = 0;
            }
            population = nextGeneration(population, generation + 1, restoreDiversity,
                    random, evaluationArm, targetX, targetY);
        }
    }

    private List<Candidate> nextGeneration(List<Candidate> population, int generation,
            boolean restoreDiversity, Random random, RobotArm2D arm, double targetX, double targetY) {
        List<Candidate> next = new ArrayList<>(config.populationSize());

        // Elitism keeps the best evaluated candidates unchanged.
        next.addAll(population.subList(0, config.eliteCount()));

        // Replace part of a stagnant population with random immigrants, preserving elites.
        int immigrants = restoreDiversity
                ? Math.min(config.populationSize() - config.eliteCount(),
                        Math.max(1, (int) Math.ceil(config.populationSize() * IMMIGRANT_FRACTION)))
                : 0;
        for (int i = 0; i < immigrants; i++) {
            next.add(evaluate(randomChromosome(random), arm, targetX, targetY));
        }

        double magnitude = config.mutationMagnitude(generation);
        while (next.size() < config.populationSize()) {
            Chromosome first = tournamentSelect(population, random).chromosome();
            Chromosome second = tournamentSelect(population, random).chromosome();
            Chromosome child = mutate(crossover(first, second, random), magnitude, random);
            next.add(evaluate(child, arm, targetX, targetY));
        }
        return next;
    }

    private Candidate tournamentSelect(List<Candidate> population, Random random) {
        // Sample with replacement; the smallest Euclidean error wins the tournament.
        Candidate winner = population.get(random.nextInt(population.size()));
        for (int i = 1; i < config.tournamentSize(); i++) {
            Candidate challenger = population.get(random.nextInt(population.size()));
            if (challenger.error() < winner.error()) {
                winner = challenger;
            }
        }
        return winner;
    }

    Chromosome crossover(Chromosome first, Chromosome second, Random random) {
        // Uniform crossover chooses each gene independently from either parent.
        if (random.nextDouble() >= config.crossoverRate()) {
            return first;
        }
        return new Chromosome(random.nextBoolean() ? first.q1() : second.q1(),
                random.nextBoolean() ? first.q2() : second.q2());
    }

    Chromosome mutate(Chromosome chromosome, double magnitude, Random random) {
        // Each gene independently receives a Gaussian perturbation, then wraps to its interval.
        double q1 = chromosome.q1();
        double q2 = chromosome.q2();
        if (random.nextDouble() < config.mutationProbability()) {
            q1 += random.nextGaussian() * magnitude;
        }
        if (random.nextDouble() < config.mutationProbability()) {
            q2 += random.nextGaussian() * magnitude;
        }
        return new Chromosome(q1, q2).normalized(config.minAngle(), config.maxAngle());
    }

    private Chromosome randomChromosome(Random random) {
        double width = config.maxAngle() - config.minAngle();
        return new Chromosome(config.minAngle() + random.nextDouble() * width,
                config.minAngle() + random.nextDouble() * width)
                .normalized(config.minAngle(), config.maxAngle());
    }

    private Candidate evaluate(Chromosome chromosome, RobotArm2D arm, double targetX, double targetY) {
        arm.setAngles(chromosome.q1(), chromosome.q2());
        double[] end = arm.forwardKinematics();
        double error = Math.hypot(end[0] - targetX, end[1] - targetY);
        return new Candidate(chromosome, end[0], end[1], error);
    }

    private static void validateTarget(double a1, double a2, double targetX, double targetY) {
        double outerRadius = a1 + a2;
        if (!Double.isFinite(a1) || !Double.isFinite(a2) || a1 <= 0 || a2 <= 0
                || !Double.isFinite(outerRadius)) {
            throw new IllegalArgumentException("Arm lengths and their sum must be finite and positive.");
        }
        if (!Double.isFinite(targetX) || !Double.isFinite(targetY)) {
            throw new IllegalArgumentException("Target coordinates must be finite.");
        }
        double radius = Math.hypot(targetX, targetY);
        double innerRadius = Math.abs(a1 - a2);
        // Permit only a few rounding units at the boundary, not the GA's error tolerance.
        double tolerance = 8 * Math.ulp(Math.max(outerRadius, radius));
        if (!Double.isFinite(radius)
                || (radius > outerRadius && radius - outerRadius > tolerance)
                || (radius < innerRadius && innerRadius - radius > tolerance)) {
            throw new IllegalArgumentException("Target is outside the reachable annular workspace ["
                    + innerRadius + ", " + outerRadius + "].");
        }
    }

    private record Candidate(Chromosome chromosome, double x, double y, double error) { }
}
