package com.robotics.ga;

import com.robotics.kinematics.RobotArm2D;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** JDK-only automated checks; run this main after Maven test-compile (no test libraries needed). */
public final class GeneticAlgorithmChecks {

    private static int assertions;

    private GeneticAlgorithmChecks() { }

    public static void main(String[] args) {
        testPartARegression();
        testConfigurationAndNormalization();
        testOperators();
        testInputValidation();
        testTerminationAndHistory();
        testRequiredTargets();
        testAdditionalTargetsAndSeeds();
        System.out.println("PASS: " + assertions + " assertions.");
    }

    private static void testPartARegression() {
        double[][] cases = {
                {30, 60, Math.sqrt(3) / 2, 1.5}, {90, 0, 0, 2},
                {0, 90, 1, 1}, {0, 0, 2, 0}, {-90, 0, 0, -2}, {0, 180, 0, 0}
        };
        RobotArm2D arm = new RobotArm2D(1, 1);
        for (double[] c : cases) {
            arm.setAngles(c[0], c[1]);
            double[] point = arm.forwardKinematics();
            check(Math.hypot(point[0] - c[2], point[1] - c[3]) < 1e-12, "Part A FK regression");
        }
        arm.setAngles(30, 60);
        new GeneticAlgorithm(GAConfig.defaults().withSeed(42L)).solve(arm, 1, 1);
        check(arm.getQ1() == 30 && arm.getQ2() == 60
                && arm.getA1() == 1 && arm.getA2() == 1, "Caller model must remain unchanged");
    }

    private static void testConfigurationAndNormalization() {
        GAConfig config = GAConfig.defaults();
        check(config.populationSize() == 200 && config.maxGenerations() == 2000, "Default population and limit");
        check(config.crossoverRate() == 0.8 && config.mutationProbability() == 0.2, "Default operator rates");
        check(config.tournamentSize() == 3 && config.eliteCount() == 2, "Default selection and elites");
        check(config.randomSeed() == null && config.targetError() == 0.01, "Default seed and target error");
        double magnitude = config.mutationMagnitude(0);
        for (int generation = 1; generation <= config.maxGenerations(); generation++) {
            double next = config.mutationMagnitude(generation);
            check(next <= magnitude + 1e-12 && next > 0, "Mutation magnitude must decrease");
            magnitude = next;
        }
        check(Math.abs(magnitude - 0.05) < 1e-12, "Mutation reaches its configured minimum");
        check(Chromosome.normalizeAngle(180, -180, 180) == -180, "Upper angle wraps to lower");
        check(Chromosome.normalizeAngle(540, -180, 180) == -180, "Multiple rotations normalize");
        check(Chromosome.normalizeAngle(-181, -180, 180) == 179, "Negative rotations normalize");
        double huge = Chromosome.normalizeAngle(Double.MAX_VALUE, -180, 180);
        check(Double.isFinite(huge) && huge >= -180 && huge < 180, "Large finite angle normalizes");
        expect(IllegalArgumentException.class, () -> new Chromosome(Double.NaN, 0));
        expect(IllegalArgumentException.class, () -> Chromosome.normalizeAngle(0, 1, 1));
        expect(IllegalArgumentException.class, () -> new GAConfig(1, 10, .8, .2, 1, 1, -180, 180, .01, null));
        expect(IllegalArgumentException.class, () -> config.withMaxGenerations(-1));
        expect(IllegalArgumentException.class, () -> configuration(10, Double.NaN, .2, .01, 1));
        expect(IllegalArgumentException.class, () -> configuration(10, .8, 1.1, .01, 1));
        expect(IllegalArgumentException.class, () -> configuration(10, .8, .2, .02, 1));
        expect(IllegalArgumentException.class, () -> new GAConfig(20, 10, .8, .2, 21, 2, -180, 180, .01, null));
        expect(IllegalArgumentException.class, () -> new GAConfig(20, 10, .8, .2, 3, 20, -180, 180, .01, null));
        expect(IllegalArgumentException.class, () -> new GAConfig(20, 10, .8, .2, 3, 2, 0, 0, .01, null));
        expect(IllegalArgumentException.class, () -> new GAConfig(20, 10, .8, .2, 3, 2, -180, 180, .01, null, 0, 0));
    }

    private static void testOperators() {
        Chromosome first = new Chromosome(10, 20);
        Chromosome second = new Chromosome(-30, -40);
        Random random = new Random(4702);
        GeneticAlgorithm noOperators = new GeneticAlgorithm(configuration(1, 0, 0, .01, 1));
        check(noOperators.crossover(first, second, random).equals(first), "Zero crossover copies a parent");
        check(noOperators.mutate(first, 20, random).equals(first), "Zero mutation preserves genes");

        GeneticAlgorithm operators = new GeneticAlgorithm(configuration(1, 1, 1, .01, 1));
        boolean mixed = false;
        for (int i = 0; i < 100; i++) {
            Chromosome child = operators.crossover(first, second, random);
            check((child.q1() == first.q1() || child.q1() == second.q1())
                    && (child.q2() == first.q2() || child.q2() == second.q2()), "Uniform crossover inherits genes");
            mixed |= !child.equals(first) && !child.equals(second);
            Chromosome mutated = operators.mutate(new Chromosome(179, -179), 20, random);
            check(mutated.q1() >= -180 && mutated.q1() < 180
                    && mutated.q2() >= -180 && mutated.q2() < 180, "Mutation remains in angle bounds");
        }
        check(mixed, "Uniform crossover can combine different parents' genes");
        check(first.equals(new Chromosome(10, 20)) && second.equals(new Chromosome(-30, -40)), "Parents stay immutable");
    }

    private static void testInputValidation() {
        GeneticAlgorithm ga = new GeneticAlgorithm(GAConfig.defaults().withSeed(1L).withMaxGenerations(0));
        for (double invalid : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            expect(IllegalArgumentException.class, () -> ga.solve(invalid, 1, 0, 0));
            expect(IllegalArgumentException.class, () -> ga.solve(1, invalid, 0, 0));
        }
        expect(IllegalArgumentException.class, () -> ga.solve(Double.MAX_VALUE, Double.MAX_VALUE, 0, 0));
        expect(IllegalArgumentException.class, () -> ga.solve(1, 1, Double.NaN, 0));
        expect(IllegalArgumentException.class, () -> ga.solve(1, 1, 0, Double.POSITIVE_INFINITY));
        expect(IllegalArgumentException.class, () -> ga.solve(1, 1, 2.0000000001, 0));
        expect(IllegalArgumentException.class, () -> ga.solve(2, 1, 0, 0));
        expect(IllegalArgumentException.class, () -> ga.solve(1, 1, Double.MAX_VALUE, Double.MAX_VALUE));
        check(ga.solve(1, 1, Math.nextUp(2.0), 0) != null, "Outer-boundary roundoff is tolerated");
        check(ga.solve(2, 1, Math.nextDown(1.0), 0) != null, "Inner-boundary roundoff is tolerated");
    }

    private static void testTerminationAndHistory() {
        GeneticAlgorithm limited = new GeneticAlgorithm(configuration(3, 0, 0, 1e-12, 7));
        List<GenerationResult> callbacks = new ArrayList<>();
        GAResult result = limited.solve(1, 1, 1, 1, callbacks::add, () -> false);
        check(result.status() == GAResult.Status.MAX_GENERATIONS && !result.converged(), "Limit must not report success");
        check(result.history().size() == 4 && callbacks.equals(result.history()), "Include generation 0 and all callbacks");
        expect(UnsupportedOperationException.class, () -> result.history().clear());
        validateHistory(result, 1, 1, 1, 1);

        GAResult cancelled = limited.solve(1, 1, 1, 1, generation -> { }, () -> true);
        check(cancelled.status() == GAResult.Status.CANCELLED && cancelled.history().size() == 1,
                "Cooperative cancellation returns initial history");
        Thread.currentThread().interrupt();
        try {
            check(limited.solve(1, 1, 1, 1).status() == GAResult.Status.CANCELLED, "Interruption stops a run");
        } finally {
            Thread.interrupted();
        }

        GAResult initial = new GeneticAlgorithm(configuration(0, .8, .2, 1e-15, 1)).solve(.001, .001, 0, 0);
        double exactError = initial.best().error();
        GAResult equal = new GeneticAlgorithm(configuration(0, .8, .2, exactError, 1)).solve(.001, .001, 0, 0);
        check(!equal.converged(), "Error equal to threshold is not convergence");
        GAResult below = new GeneticAlgorithm(configuration(0, .8, .2, Math.nextUp(exactError), 1)).solve(.001, .001, 0, 0);
        check(below.converged() && below.best().generation() == 0, "Initialization can already satisfy the strict target");

        GAConfig seeded = GAConfig.defaults().withSeed(42L);
        GAResult repeat1 = new GeneticAlgorithm(seeded).solve(1, 1, 1, 1);
        GAResult repeat2 = new GeneticAlgorithm(seeded).solve(1, 1, 1, 1);
        check(repeat1.equals(repeat2), "Fixed seeds reproduce complete histories");
        GAResult unseeded = new GeneticAlgorithm().solve(1, 1, 1, 1);
        check(unseeded.equals(new GeneticAlgorithm(GAConfig.defaults().withSeed(unseeded.randomSeed()))
                .solve(1, 1, 1, 1)), "The reported generated seed reproduces its run");

        // With both operators disabled, immigrants are the only source of new candidates.
        GAResult immigrants = new GeneticAlgorithm(configuration(200, 0, 0, 1e-12, 1)).solve(1, 1, 1, 1);
        check(immigrants.status() == GAResult.Status.MAX_GENERATIONS && immigrants.history().size() == 201,
                "Stagnant search preserves its history and terminates; immigrants need not improve the best");
        validateHistory(immigrants, 1, 1, 1, 1);
    }

    private static void testRequiredTargets() {
        double[][] targets = {{1, 1}, {.5, 1.5}, {-1, .5}};
        for (int i = 0; i < targets.length; i++) {
            long seed = 42 + i;
            GAResult result = solveAndCheck(1, 1, targets[i][0], targets[i][1], seed);
            GenerationResult best = result.best();
            System.out.printf(java.util.Locale.ROOT,
                    "Target (%.1f, %.1f), seed %d: generation %d, angles (%.8f, %.8f), endpoint (%.8f, %.8f), error %.10f%n",
                    targets[i][0], targets[i][1], seed, best.generation(), best.q1(), best.q2(),
                    best.endEffectorX(), best.endEffectorY(), best.error());
        }
    }

    private static void testAdditionalTargetsAndSeeds() {
        solveAndCheck(1, 1, 2, 0, 45);
        solveAndCheck(1, 1, 0, 0, 46);
        solveAndCheck(2, 1, 1, 0, 47);
        solveAndCheck(2, 1, -1, -1, 48);
        for (long seed = 0; seed < 10; seed++) {
            solveAndCheck(1, 1, .5, 1.5, seed);
        }
    }

    private static GAResult solveAndCheck(double a1, double a2, double x, double y, long seed) {
        GAResult result = new GeneticAlgorithm(GAConfig.defaults().withSeed(seed)).solve(a1, a2, x, y);
        check(result.converged() && result.best().error() < .01, "Reachable target must converge for seed " + seed);
        validateHistory(result, a1, a2, x, y);
        return result;
    }

    private static void validateHistory(GAResult result, double a1, double a2, double x, double y) {
        RobotArm2D arm = new RobotArm2D(a1, a2);
        double lastError = Double.POSITIVE_INFINITY;
        for (int i = 0; i < result.history().size(); i++) {
            GenerationResult generation = result.history().get(i);
            check(generation.generation() == i, "Generation numbers are contiguous");
            check(generation.q1() >= -180 && generation.q1() < 180
                    && generation.q2() >= -180 && generation.q2() < 180, "History angles are normalized");
            arm.setAngles(generation.q1(), generation.q2());
            double[] p = arm.forwardKinematics();
            check(p[0] == generation.endEffectorX() && p[1] == generation.endEffectorY(), "History stores actual FK positions");
            check(Math.hypot(p[0] - x, p[1] - y) == generation.error(), "History stores actual Euclidean distances");
            check(generation.error() <= lastError, "Elitism preserves the best error");
            lastError = generation.error();
        }
    }

    private static GAConfig configuration(int generations, double crossover, double mutation, double error, long seed) {
        return new GAConfig(200, generations, crossover, mutation, 3, 2, -180, 180, error, seed);
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void expect(Class<? extends Throwable> expected, Runnable action) {
        assertions++;
        try {
            action.run();
        } catch (Throwable exception) {
            if (expected.isInstance(exception)) {
                return;
            }
            throw new AssertionError("Expected " + expected.getSimpleName(), exception);
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }
}
