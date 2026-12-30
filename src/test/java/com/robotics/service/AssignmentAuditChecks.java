package com.robotics.service;

import com.robotics.ga.GAConfig;
import com.robotics.ga.GAResult;
import com.robotics.ga.GenerationResult;
import com.robotics.ga.GeneticAlgorithm;
import com.robotics.kinematics.MatrixUtils;
import com.robotics.kinematics.RobotArm2D;
import com.robotics.util.IKCsvExporter;

import java.io.BufferedWriter;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Additional examiner checks. Trigonometry below is an independent FK oracle, never an IK solver. */
public final class AssignmentAuditChecks {
    @FunctionalInterface private interface Check { void run() throws Exception; }
    private record Trial(int target, long seed, double error, int generation, boolean passed) { }
    private final Path output;
    private final List<String> checks = new ArrayList<>(List.of("check,status,assertions,message"));
    private final List<Trial> trials = new ArrayList<>();
    private int assertions;
    private int failures;
    private BufferedWriter generations;
    private BufferedWriter runs;

    private AssignmentAuditChecks(Path output) { this.output = output; }

    public static void main(String[] args) throws Exception {
        AssignmentAuditChecks audit = new AssignmentAuditChecks(
                args.length == 0 ? Path.of("docs/results/audit") : Path.of(args[0]));
        audit.execute();
        if (audit.failures != 0) { throw new AssertionError(audit.failures + " audit checks failed"); }
    }

    private void execute() throws Exception {
        Files.createDirectories(output);
        try (BufferedWriter history = Files.newBufferedWriter(output.resolve("extended-generations.csv"), StandardCharsets.UTF_8);
             BufferedWriter results = Files.newBufferedWriter(output.resolve("extended-runs.csv"), StandardCharsets.UTF_8)) {
            generations = history; runs = results;
            history.write("case,seed,a1,a2,target_x,target_y,generation,q1,q2,fk_x,fk_y,error,verified_error\n");
            results.write("case,seed,a1,a2,target_x,target_y,status,generation,q1,q2,fk_x,fk_y,error,passed,message\n");
            check("Non-commutative custom matrix multiplication", this::matrices);
            check("FK against independent trigonometry, including unequal links and negative angles", this::forwardOracle);
            check("UI and engine agree on annular bounds and floating-point tolerance", this::workspaceAgreement);
            check("One GA instance supports independent concurrent solves", this::concurrentSolves);
            check("Cancelled CSV export retains destination and removes temporary file", this::csvCancellation);
            double[][] targets = {{1, 1}, {-.8, 1.2}, {1.2, -.6}};
            for (int target = 0; target < targets.length; target++) {
                for (long seed = 0; seed < 100; seed++) {
                    runTrial("required_" + (target + 1), target, seed, 1, 1, targets[target][0], targets[target][1]);
                }
            }
            Random random = new Random(4702);
            for (int sample = 0; sample < 20; sample++) {
                double a1 = .5 + random.nextDouble() * 1.5, a2 = .5 + random.nextDouble() * 1.5;
                RobotArm2D source = new RobotArm2D(a1, a2);
                source.setAngles(-180 + random.nextDouble() * 360, -180 + random.nextDouble() * 360);
                double[] target = source.forwardKinematics();
                runTrial("generated_" + sample, -1, 1000 + sample, a1, a2, target[0], target[1]);
            }
        } finally {
            Files.write(output.resolve("audit-checks.csv"), checks, StandardCharsets.UTF_8);
        }
        List<String> summary = new ArrayList<>(List.of("case,runs,successes,min_error,mean_error,max_error,min_generation,mean_generation,max_generation"));
        for (int target = 0; target < 3; target++) {
            int index = target;
            List<Trial> group = trials.stream().filter(t -> t.target() == index).toList();
            summary.add(csv("required_" + (target + 1), group.size(), group.stream().filter(Trial::passed).count(),
                    group.stream().mapToDouble(Trial::error).min().orElse(Double.NaN),
                    group.stream().mapToDouble(Trial::error).average().orElse(Double.NaN),
                    group.stream().mapToDouble(Trial::error).max().orElse(Double.NaN),
                    group.stream().mapToInt(Trial::generation).min().orElse(-1),
                    group.stream().mapToInt(Trial::generation).average().orElse(Double.NaN),
                    group.stream().mapToInt(Trial::generation).max().orElse(-1)));
        }
        Files.write(output.resolve("extended-summary.csv"), summary, StandardCharsets.UTF_8);
        String report = "# Additional assignment audit tests\n\nOutcome: **" + (failures == 0 ? "PASS" : "FAIL")
                + "**; " + assertions + " assertions, " + (checks.size() - 1) + " checks, " + failures + " failed checks.\n\n"
                + "The three required targets use seeds 0-99 once each. Twenty further targets are generated from FK poses with unequal links; "
                + "those source angles are never passed to the GA. Every recorded generation is recomputed with a fresh RobotArm2D and "
                + "checked against independent forward trigonometry. No inverse equations or other solvers are used.\n\n"
                + "Full outcomes: [audit-checks.csv](audit-checks.csv), [extended-runs.csv](extended-runs.csv), "
                + "[extended-summary.csv](extended-summary.csv), [extended-generations.csv](extended-generations.csv).\n";
        Files.writeString(output.resolve("audit-test-report.md"), report, StandardCharsets.UTF_8);
        System.out.print(report);
    }

    private void matrices() {
        double[][] a = {{1, 2, 3}, {0, 1, 4}, {5, 6, 0}}, b = {{-2, 1, 0}, {3, 0, 0}, {4, 5, 1}};
        double[][] ab = {{16, 16, 3}, {19, 20, 4}, {8, 5, 0}}, ba = {{-2, -3, -2}, {3, 6, 9}, {9, 19, 32}};
        double[][] actualAB = MatrixUtils.multiply(a, b), actualBA = MatrixUtils.multiply(b, a);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                require(actualAB[r][c] == ab[r][c] && actualBA[r][c] == ba[r][c], "Matrix order or product is wrong");
            }
        }
    }

    private void forwardOracle() {
        for (double[] lengths : new double[][] {{1, 1}, {2, .5}, {.75, 1.5}}) {
            for (int q1 = -180; q1 <= 180; q1 += 45) {
                for (int q2 = -180; q2 <= 180; q2 += 45) { verifyForward(lengths[0], lengths[1], q1, q2); }
            }
        }
        Random random = new Random(4702);
        for (int i = 0; i < 1000; i++) {
            verifyForward(.1 + random.nextDouble() * 3, .1 + random.nextDouble() * 3,
                    random.nextDouble() * 1440 - 720, random.nextDouble() * 1440 - 720);
        }
    }

    private void verifyForward(double a1, double a2, double q1, double q2) {
        RobotArm2D robot = new RobotArm2D(a1, a2); robot.setAngles(q1, q2);
        double first = Math.toRadians(q1), combined = Math.toRadians(q1 + q2);
        double[] joint = robot.getJointPosition(), point = robot.forwardKinematics();
        double[][] matrix = robot.getFinalTransform();
        near(joint[0], a1 * Math.cos(first)); near(joint[1], a1 * Math.sin(first));
        near(point[0], a1 * Math.cos(first) + a2 * Math.cos(combined));
        near(point[1], a1 * Math.sin(first) + a2 * Math.sin(combined));
        near(matrix[0][0], Math.cos(combined)); near(matrix[0][1], -Math.sin(combined));
        near(matrix[1][0], Math.sin(combined)); near(matrix[1][1], Math.cos(combined));
        require(matrix[2][0] == 0 && matrix[2][1] == 0 && matrix[2][2] == 1, "Homogeneous row changed");
    }

    private void workspaceAgreement() {
        GAConfig config = new GAConfig(2, 0, .8, .2, 1, 1, -180, 180, .01, 1L);
        GeneticAlgorithm engine = new GeneticAlgorithm(config);
        for (double[] lengths : new double[][] {{1, 1}, {2, 1}, {.75, 1.5}}) {
            double inner = Math.abs(lengths[0] - lengths[1]), outer = lengths[0] + lengths[1];
            for (double radius : new double[] {0, inner, Math.nextDown(inner), (inner + outer) / 2,
                    outer, Math.nextUp(outer), outer + 16 * Math.ulp(outer), outer + .000001}) {
                boolean reachable = new IKRunRequest(lengths[0], lengths[1], radius, 0, config).reachable();
                boolean accepted;
                try { engine.solve(lengths[0], lengths[1], radius, 0); accepted = true; }
                catch (IllegalArgumentException invalid) { accepted = false; }
                require(reachable == accepted, "GUI and engine disagree on workspace bounds");
            }
        }
    }

    private void concurrentSolves() throws Exception {
        GeneticAlgorithm engine = new GeneticAlgorithm(GAConfig.defaults().withSeed(4702L));
        GAResult first = engine.solve(1, 1, 1, 1), second = engine.solve(1.5, .75, .9, .8);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> engine.solve(1, 1, 1, 1));
            var b = executor.submit(() -> engine.solve(1.5, .75, .9, .8));
            require(a.get(5, TimeUnit.SECONDS).equals(first), "Concurrent solve corrupted the first history");
            require(b.get(5, TimeUnit.SECONDS).equals(second), "Concurrent solve corrupted the second history");
        } finally { executor.shutdownNow(); }
    }

    private void csvCancellation() throws Exception {
        IKRunRequest request = new IKRunRequest(1, 1, 1, 1, GAConfig.defaults().withSeed(42L));
        GAResult result = new GeneticAlgorithm(request.config()).solve(1, 1, 1, 1);
        Path destination = output.resolve("cancelled-export.csv");
        Files.writeString(destination, "existing destination", StandardCharsets.UTF_8);
        Thread.currentThread().interrupt();
        try {
            try { IKCsvExporter.write(destination, request, result, 1); throw new AssertionError("Interrupted export completed"); }
            catch (InterruptedIOException expected) { /* Destination must stay untouched. */ }
        } finally { Thread.interrupted(); }
        require(Files.readString(destination).equals("existing destination"), "Cancelled export overwrote the destination");
        try (var files = Files.list(output)) {
            require(files.noneMatch(p -> p.getFileName().toString().startsWith("ik-export-")), "Export leaked its temporary file");
        }
    }

    private void runTrial(String name, int targetIndex, long seed, double a1, double a2, double x, double y) throws Exception {
        GAResult result = null;
        String message = "";
        boolean passed = false;
        try {
            result = new GeneticAlgorithm(GAConfig.defaults().withSeed(seed)).solve(a1, a2, x, y);
            GAResult completed = result;
            passed = check(name + " seed=" + seed, () -> {
                RobotArm2D verifier = new RobotArm2D(a1, a2);
                double previous = Double.POSITIVE_INFINITY;
                for (int i = 0; i < completed.history().size(); i++) {
                    GenerationResult g = completed.history().get(i);
                    require(g.generation() == i && g.error() <= previous, "History numbering or elitism failed");
                    verifier.setAngles(g.q1(), g.q2());
                    double[] point = verifier.forwardKinematics();
                    double error = Math.hypot(point[0] - x, point[1] - y);
                    require(point[0] == g.endEffectorX() && point[1] == g.endEffectorY() && error == g.error(), "Fresh FK differs from the log");
                    verifyForward(a1, a2, g.q1(), g.q2());
                    generations.write(csv(name, seed, a1, a2, x, y, i, g.q1(), g.q2(), point[0], point[1], g.error(), error) + "\n");
                    previous = error;
                }
                require(completed.converged() && completed.best().error() < .01, "Run did not reach strict accuracy");
            });
            if (!passed) { message = "See audit-checks.csv"; }
        } catch (RuntimeException failure) {
            message = failure.toString();
            String detail = message;
            check(name + " seed=" + seed, () -> { throw new AssertionError(detail); });
        }
        GenerationResult best = result == null ? null : result.best();
        trials.add(new Trial(targetIndex, seed, best == null ? Double.NaN : best.error(), best == null ? -1 : best.generation(), passed));
        runs.write(csv(name, seed, a1, a2, x, y, result == null ? "ERROR" : result.status(),
                best == null ? -1 : best.generation(), best == null ? "" : best.q1(), best == null ? "" : best.q2(),
                best == null ? "" : best.endEffectorX(), best == null ? "" : best.endEffectorY(),
                best == null ? "" : best.error(), passed, message) + "\n");
    }

    private boolean check(String name, Check action) {
        int before = assertions;
        try { action.run(); checks.add(csv(name, "PASS", assertions - before, "")); return true; }
        catch (Exception | AssertionError failure) {
            failures++; checks.add(csv(name, "FAIL", assertions - before, failure.toString())); return false;
        }
    }

    private void near(double actual, double expected) { require(Math.abs(actual - expected) < 1e-12, "Independent FK mismatch"); }
    private void require(boolean condition, String message) { assertions++; if (!condition) { throw new AssertionError(message); } }
    private static String csv(Object... values) {
        return java.util.Arrays.stream(values).map(value -> "\"" + value.toString().replace("\"", "\"\"") + "\"")
                .collect(java.util.stream.Collectors.joining(","));
    }
}
