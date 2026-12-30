package com.robotics.ga;

import com.robotics.kinematics.MatrixUtils;
import com.robotics.kinematics.RobotArm2D;
import com.robotics.kinematics.TestMatrix;
import com.robotics.kinematics.TestRobot;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Executable, dependency-free benchmark, console demonstration and evidence generator. */
public final class GeneticAlgorithmDemo {

    private enum Expected { CONVERGED, REJECTED, MAX_GENERATIONS }

    private record Scenario(String name, double a1, double a2, double x, double y,
            GAConfig config, Expected expected) { }

    private record Run(Scenario scenario, long seed, GAResult result, String status,
            double verifiedX, double verifiedY, double verifiedError, boolean passed, String message) {
        boolean successful() {
            return passed && result != null && result.converged() && verifiedError < 0.01;
        }
    }

    @FunctionalInterface
    private interface Check { void run() throws Exception; }

    private final Path output;
    private final List<List<?>> generations = new ArrayList<>();
    private final List<List<?>> checks = new ArrayList<>();
    private final List<Run> runs = new ArrayList<>();
    private final String timestamp = ZonedDateTime.now(ZoneId.of("Asia/Kuala_Lumpur")).toString();
    private PrintWriter transcript;
    private int assertions;
    private int failures;

    private GeneticAlgorithmDemo(Path output) {
        this.output = output.toAbsolutePath().normalize();
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 1) {
            throw new IllegalArgumentException("Usage: GeneticAlgorithmDemo [results-directory]");
        }
        GeneticAlgorithmDemo demo = new GeneticAlgorithmDemo(
                args.length == 0 ? Path.of("docs", "results") : Path.of(args[0]));
        demo.execute();
        if (demo.failures != 0) {
            throw new AssertionError(demo.failures + " checks failed; see " + demo.output.resolve("test-report.md"));
        }
    }

    private void execute() throws IOException {
        Files.createDirectories(output);
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(
                output.resolve("console-demo.txt"), StandardCharsets.UTF_8))) {
            transcript = writer;
            log("GA benchmark at %s%n", timestamp);
            log("Required runs use seeds 0-9, once each; all attempts are retained.%n");
            runOriginalChecks();
            runInputChecks();

            double[][] targets = {{1.0, 1.0}, {-0.8, 1.2}, {1.2, -0.6}};
            for (int target = 0; target < targets.length; target++) {
                for (long seed = 0; seed < 10; seed++) {
                    runScenario(new Scenario("required_" + (target + 1), 1, 1,
                            targets[target][0], targets[target][1], GAConfig.defaults(), Expected.CONVERGED), seed);
                }
            }
            runScenario(new Scenario("outer_boundary", 1, 1, 2, 0,
                    GAConfig.defaults(), Expected.CONVERGED), 42);
            runScenario(new Scenario("unequal_lengths", 1.5, 0.75, 0.9, 0.8,
                    GAConfig.defaults(), Expected.CONVERGED), 42);
            runScenario(new Scenario("inner_boundary", 2, 1, 1, 0,
                    GAConfig.defaults(), Expected.CONVERGED), 42);
            runScenario(new Scenario("folded_origin", 1, 1, 0, 0,
                    GAConfig.defaults(), Expected.CONVERGED), 42);
            runScenario(new Scenario("unreachable_outer", 1, 1, 2.5, 0,
                    GAConfig.defaults(), Expected.REJECTED), 42);
            runScenario(new Scenario("unreachable_inner", 2, 1, 0.5, 0,
                    GAConfig.defaults(), Expected.REJECTED), 42);
            GAConfig shortRun = new GAConfig(2, 1, 0.8, 0.2, 1, 1, -180, 180, 0.01, 1L);
            runScenario(new Scenario("generation_limit", 1, 1, 1, 1,
                    shortRun, Expected.MAX_GENERATIONS), 1);

            writeArtifacts();
            log("%nFINAL: %d benchmark assertions, %d named checks, %d failed checks.%n",
                    assertions, checks.size(), failures);
            log("Report: %s%n", output.resolve("test-report.md"));
            if (writer.checkError()) {
                throw new IOException("Could not save the console transcript.");
            }
        }
    }

    private void runOriginalChecks() throws IOException {
        capture("Part A TestMatrix main", "part-a-testmatrix.txt", () -> TestMatrix.main(new String[0]));
        capture("Part A TestRobot main", "part-a-testrobot.txt", () -> TestRobot.main(new String[0]));
        capture("Existing automated GA/FK regression suite", "ga-checks.txt",
                () -> GeneticAlgorithmChecks.main(new String[0]));
        check("Explicit Part A transformation assertions", () -> {
            double root = Math.sqrt(3) / 2;
            double[][] first = MatrixUtils.createTransform(30, 1);
            double[][] second = MatrixUtils.createTransform(60, 1);
            double[][] expectedFirst = {{root, -.5, root}, {.5, root, .5}, {0, 0, 1}};
            double[][] expectedSecond = {{.5, -root, .5}, {root, .5, root}, {0, 0, 1}};
            double[][] expectedFinal = {{0, -1, root}, {1, 0, 1.5}, {0, 0, 1}};
            assertMatrix(first, expectedFirst);
            assertMatrix(second, expectedSecond);
            assertMatrix(MatrixUtils.multiply(first, second), expectedFinal);
        });
    }

    private void capture(String name, String file, Check action) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream original = System.out;
        boolean passed;
        try (PrintStream captured = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            passed = check(name, action);
        } finally {
            System.setOut(original);
        }
        String text = bytes.toString(StandardCharsets.UTF_8);
        Files.writeString(output.resolve(file), text, StandardCharsets.UTF_8);
        log("%n# %s: %s%n%s", name, passed ? "PASS" : "FAIL", text);
    }

    private void runInputChecks() {
        GeneticAlgorithm ga = new GeneticAlgorithm(GAConfig.defaults().withSeed(0L).withMaxGenerations(0));
        double[][] invalid = {
                {0, 1, 0, 0}, {-1, 1, 0, 0}, {Double.NaN, 1, 0, 0},
                {Double.POSITIVE_INFINITY, 1, 0, 0}, {1, 0, 0, 0}, {1, -1, 0, 0},
                {1, Double.NaN, 0, 0}, {1, Double.NEGATIVE_INFINITY, 0, 0},
                {1, 1, Double.NaN, 0}, {1, 1, 0, Double.POSITIVE_INFINITY},
                {1, 1, Double.NEGATIVE_INFINITY, 0}, {1, 1, 0, Double.NaN},
                {Double.MAX_VALUE, Double.MAX_VALUE, 0, 0}
        };
        for (int i = 0; i < invalid.length; i++) {
            double[] input = invalid[i];
            check("Invalid input " + i + " " + Arrays.toString(input),
                    () -> expectInvalid(() -> ga.solve(input[0], input[1], input[2], input[3])));
        }
        check("Reachability tolerance accepts outer roundoff", () ->
                require(ga.solve(1, 1, Math.nextUp(2.0), 0) != null, "Boundary roundoff rejected"));
        check("Reachability tolerance accepts inner roundoff", () ->
                require(ga.solve(2, 1, Math.nextDown(1.0), 0) != null, "Boundary roundoff rejected"));
        check("Reachability tolerance does not use the 0.01 error allowance", () ->
                expectInvalid(() -> ga.solve(1, 1, 2.000001, 0)));
        check("Elitism under disruptive mutation", () -> {
            GAConfig config = new GAConfig(8, 30, 1, 1, 1, 2, -180, 180, 1e-12, 4702L, 180, 180);
            GAResult result = new GeneticAlgorithm(config).solve(1, 1, 1, 1);
            assertHistory(result, config, 1, 1, 1, 1);
            require(result.history().stream().skip(1).anyMatch(g ->
                    g.error() == result.history().get(g.generation() - 1).error()),
                    "Expected a retained elite during disruptive mutation");
        });
    }

    private void runScenario(Scenario scenario, long seed) {
        GAConfig config = scenario.config().withSeed(seed);
        List<GenerationResult> callbacks = new ArrayList<>();
        RobotArm2D verifier = new RobotArm2D(scenario.a1(), scenario.a2());
        log("%n# CASE %s target=(%s,%s) a1=%s a2=%s seed=%d expected=%s%n",
                scenario.name(), scenario.x(), scenario.y(), scenario.a1(), scenario.a2(), seed, scenario.expected());
        log("case_id,seed,a1,a2,target_x,target_y,generation,q1_degrees,q2_degrees,fk_x,fk_y,error,verified_fk_x,verified_fk_y,verified_error%n");
        GAResult actual = null;
        RuntimeException exception = null;
        try {
            actual = new GeneticAlgorithm(config).solve(scenario.a1(), scenario.a2(), scenario.x(), scenario.y(), g -> {
                callbacks.add(g);
                verifier.setAngles(g.q1(), g.q2());
                double[] point = verifier.forwardKinematics();
                double error = Math.hypot(point[0] - scenario.x(), point[1] - scenario.y());
                List<?> row = List.of(scenario.name(), seed, scenario.a1(), scenario.a2(), scenario.x(), scenario.y(),
                        g.generation(), g.q1(), g.q2(), g.endEffectorX(), g.endEffectorY(), g.error(), point[0], point[1], error);
                generations.add(row);
                log("%s%n", plainCsvRow(row));
            }, () -> false);
        } catch (RuntimeException failure) {
            exception = failure;
        }

        GAResult result = actual;
        RuntimeException thrown = exception;
        double verifiedX = Double.NaN;
        double verifiedY = Double.NaN;
        double verifiedError = Double.NaN;
        if (result != null) {
            verifier.setAngles(result.best().q1(), result.best().q2());
            double[] finalPoint = verifier.forwardKinematics();
            verifiedX = finalPoint[0];
            verifiedY = finalPoint[1];
            verifiedError = Math.hypot(verifiedX - scenario.x(), verifiedY - scenario.y());
        }
        double finalError = verifiedError;
        boolean passed = check(scenario.name() + " seed=" + seed, () -> {
            if (scenario.expected() == Expected.REJECTED) {
                require(thrown instanceof IllegalArgumentException, "Expected workspace rejection, got " + thrown);
                require(thrown.getMessage().contains("annular workspace"), "Unexpected rejection reason: " + thrown);
                require(callbacks.isEmpty(), "Unreachable target started a population search");
                return;
            }
            require(thrown == null && result != null, "Unexpected solver exception: " + thrown);
            assertHistory(result, config, scenario.a1(), scenario.a2(), scenario.x(), scenario.y());
            require(callbacks.equals(result.history()), "Callbacks and returned history differ");
            require(result.randomSeed() == seed, "Wrong recorded seed");
            if (scenario.expected() == Expected.CONVERGED) {
                require(result.converged() && result.status() == GAResult.Status.CONVERGED, "Did not converge");
                require(finalError < 0.01 && finalError < config.targetError(), "FK-verified error is not strictly below threshold");
            } else {
                require(!result.converged() && result.status() == GAResult.Status.MAX_GENERATIONS,
                        "Generation exhaustion was incorrectly classified");
                require(result.best().generation() == config.maxGenerations(), "Did not exhaust the configured budget");
                require(finalError >= config.targetError(), "Failure scenario actually reached the target");
            }
        });
        String status = result != null ? result.status().name()
                : thrown instanceof IllegalArgumentException ? "REJECTED" : "EXCEPTION";
        String message = thrown == null ? "" : thrown.toString();
        if (!passed) {
            message = checks.get(checks.size() - 1).get(3).toString();
        }
        Run run = new Run(scenario, seed, result, status, verifiedX, verifiedY, verifiedError, passed, message);
        runs.add(run);
        log("# FINAL case=%s target=(%s,%s) seed=%d status=%s passed=%s%s%n",
                scenario.name(), scenario.x(), scenario.y(), seed, status, passed,
                result == null ? " message=" + message : " generation=" + result.best().generation()
                        + " q1=" + result.best().q1() + " q2=" + result.best().q2()
                        + " fk_x=" + verifiedX + " fk_y=" + verifiedY + " verified_error=" + verifiedError);
    }

    private void assertHistory(GAResult result, GAConfig config, double a1, double a2, double x, double y) {
        RobotArm2D verifier = new RobotArm2D(a1, a2);
        double previous = Double.POSITIVE_INFINITY;
        require(result.history().size() == result.best().generation() + 1, "Incomplete generation history");
        require(result.best().generation() <= config.maxGenerations(), "Exceeded the generation budget");
        for (int i = 0; i < result.history().size(); i++) {
            GenerationResult g = result.history().get(i);
            require(g.generation() == i, "Non-contiguous generation numbers");
            require(g.q1() >= config.minAngle() && g.q1() < config.maxAngle()
                    && g.q2() >= config.minAngle() && g.q2() < config.maxAngle(), "Angles outside the search interval");
            verifier.setAngles(g.q1(), g.q2());
            double[] point = verifier.forwardKinematics();
            require(point[0] == g.endEffectorX() && point[1] == g.endEffectorY(), "Stored endpoint differs from fresh FK");
            require(Math.hypot(point[0] - x, point[1] - y) == g.error(), "Stored error differs from fresh FK");
            require(g.error() <= previous, "Best-so-far error increased; elitism failed");
            previous = g.error();
        }
    }

    private boolean check(String name, Check action) {
        int before = assertions;
        try {
            action.run();
            checks.add(List.of(name, "PASS", assertions - before, ""));
            return true;
        } catch (Exception | AssertionError failure) {
            failures++;
            checks.add(List.of(name, "FAIL", assertions - before, failure.toString()));
            log("# FAILED CHECK %s: %s%n", name, failure);
            return false;
        }
    }

    private void require(boolean condition, String message) {
        assertions++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private void expectInvalid(Check action) throws Exception {
        assertions++;
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    private void assertMatrix(double[][] actual, double[][] expected) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                require(Math.abs(actual[row][column] - expected[row][column]) < 1e-12, "Part A matrix mismatch");
            }
        }
    }

    private void writeArtifacts() throws IOException {
        csv("generations.csv", List.of("case_id", "seed", "a1", "a2", "target_x", "target_y", "generation",
                "q1_degrees", "q2_degrees", "fk_x", "fk_y", "error", "verified_fk_x", "verified_fk_y", "verified_error"), generations);
        List<List<?>> runRows = new ArrayList<>();
        for (Run run : runs) {
            Scenario s = run.scenario();
            GAConfig c = s.config();
            GenerationResult best = run.result() == null ? null : run.result().best();
            runRows.add(List.of(s.name(), s.a1(), s.a2(), s.x(), s.y(), run.seed(), c.populationSize(), c.maxGenerations(),
                    c.crossoverRate(), c.mutationProbability(), c.tournamentSize(), c.eliteCount(), s.expected(), run.status(),
                    run.passed(), best == null ? "" : best.generation(), best == null ? "" : run.result().history().size(),
                    best == null ? "" : best.q1(), best == null ? "" : best.q2(), best == null ? "" : best.endEffectorX(),
                    best == null ? "" : best.endEffectorY(), best == null ? "" : best.error(),
                    best == null ? "" : run.verifiedX(), best == null ? "" : run.verifiedY(),
                    best == null ? "" : run.verifiedError(), best == null ? "" : Math.abs(best.error() - run.verifiedError()), run.message()));
        }
        csv("runs.csv", List.of("case_id", "a1", "a2", "target_x", "target_y", "seed", "population_size", "max_generations",
                "crossover_rate", "mutation_probability", "tournament_size", "elite_count", "expected_status", "actual_status",
                "passed", "final_generation", "history_size", "q1_degrees", "q2_degrees", "fk_x", "fk_y", "reported_error",
                "verified_fk_x", "verified_fk_y", "verified_error", "error_difference", "message"), runRows);
        csv("checks.csv", List.of("check", "status", "assertions", "message"), checks);
        List<List<?>> summaries = new ArrayList<>();
        for (String name : List.of("required_1", "required_2", "required_3")) {
            List<Run> group = group(name);
            long successes = group.stream().filter(Run::successful).count();
            double[] errors = group.stream().mapToDouble(Run::verifiedError).toArray();
            double[] counts = group.stream().mapToDouble(r -> r.result() == null ? Double.NaN : r.result().best().generation()).toArray();
            summaries.add(List.of(name, group.get(0).scenario().x(), group.get(0).scenario().y(), group.size(), successes,
                    100.0 * successes / group.size(), min(errors), mean(errors), max(errors), min(counts), mean(counts), max(counts)));
        }
        csv("required-summary.csv", List.of("case_id", "target_x", "target_y", "runs", "successes", "success_rate_percent",
                "min_verified_error", "mean_verified_error", "max_verified_error", "min_generation", "mean_generation", "max_generation"), summaries);
        GAConfig defaults = GAConfig.defaults();
        csv("configuration.csv", List.of("parameter", "value"), List.of(
                List.of("timestamp_Asia_Kuala_Lumpur", timestamp), List.of("java_version", System.getProperty("java.version")),
                List.of("java_vm", System.getProperty("java.vm.name")), List.of("os", System.getProperty("os.name")),
                List.of("required_seeds", "0,1,2,3,4,5,6,7,8,9"), List.of("population_size", defaults.populationSize()),
                List.of("max_generations", defaults.maxGenerations()), List.of("crossover_rate", defaults.crossoverRate()),
                List.of("mutation_probability_per_gene", defaults.mutationProbability()), List.of("tournament_size", defaults.tournamentSize()),
                List.of("elite_count", defaults.eliteCount()), List.of("min_angle_degrees", defaults.minAngle()),
                List.of("max_angle_degrees_exclusive", defaults.maxAngle()), List.of("target_error_strictly_less_than", defaults.targetError()),
                List.of("initial_mutation_stddev_degrees", defaults.initialMutationMagnitude()),
                List.of("final_mutation_stddev_degrees", defaults.finalMutationMagnitude()),
                List.of("cooling", "geometric; minimum reached at 75% of the generation budget"),
                List.of("diversity", "10% random immigrants after 50 generations without improvement"),
                List.of("tuning_applied", "none; results use the current GAConfig defaults")));
        writeReport();
    }

    private void writeReport() throws IOException {
        StringBuilder report = new StringBuilder("# Genetic Algorithm test report\n\n");
        report.append("Generated: ").append(timestamp).append(". Java ").append(System.getProperty("java.version")).append(".\n\n");
        report.append("Outcome: **").append(failures == 0 ? "PASS" : "FAIL").append("**; ")
                .append(checks.size()).append(" named checks, ").append(failures).append(" failed checks, ")
                .append(assertions).append(" benchmark assertions. The separate regression suite count is in [ga-checks.txt](ga-checks.txt).\n\n");
        report.append("## Method and parameters\n\n")
                .append("Each required target uses a1=a2=1 and seeds 0-9 exactly once, without retries or discarded attempts. ")
                .append("Success requires CONVERGED and a freshly FK-verified error strictly below 0.01. ")
                .append("Every generation is also checked for normalized angles, contiguous numbering, matching FK coordinates/error and non-increasing best error.\n\n")
                .append("Defaults: population 200; 2000 generations after generation 0; crossover 0.8; mutation 0.2 per gene; ")
                .append("tournament 3; elites 2; angles [-180,180); Gaussian mutation 20 to 0.05 degrees, cooled by 75% of the budget. ")
                .append("After 50 stagnant generations, 10% random immigrants restore diversity. No tuning was applied. ")
                .append("The deliberate generation-limit test uses population 2, tournament 1, elite 1 and a one-generation budget.\n\n")
                .append("## Required target success rates\n\n")
                .append("| Target | Successes | Rate | Verified error min / mean / max | Generations min / mean / max |\n")
                .append("|---|---|---|---|---|\n");
        for (String name : List.of("required_1", "required_2", "required_3")) {
            List<Run> group = group(name);
            long successes = group.stream().filter(Run::successful).count();
            double[] errors = group.stream().mapToDouble(Run::verifiedError).toArray();
            double[] counts = group.stream().mapToDouble(r -> r.result() == null ? Double.NaN : r.result().best().generation()).toArray();
            report.append(String.format(Locale.ROOT, "| (%s, %s) | %d/%d | %.1f%% | %.10f / %.10f / %.10f | %.0f / %.1f / %.0f |%n",
                    group.get(0).scenario().x(), group.get(0).scenario().y(), successes, group.size(), 100.0 * successes / group.size(),
                    min(errors), mean(errors), max(errors), min(counts), mean(counts), max(counts)));
        }
        report.append("\nThese are measured rates for this finite seed sample, not a guarantee for all seeds. ")
                .append("Full-precision results are retained in the CSV files.\n\n")
                .append("## Per-seed final results\n\n| Target | Seed | Status | Final generation | FK-verified error |\n|---|---|---|---|---|\n");
        for (Run run : runs) {
            if (run.scenario().name().startsWith("required_")) {
                report.append(String.format(Locale.ROOT, "| (%s, %s) | %d | %s | %s | %.10f |%n",
                        run.scenario().x(), run.scenario().y(), run.seed(), run.status(),
                        run.result() == null ? "N/A" : run.result().best().generation(), run.verifiedError()));
            }
        }
        report.append("\n## Edge cases\n\n| Case | a1 / a2 | Target | Actual status | Final generation | Verified error | Test |\n|---|---|---|---|---|---|---|\n");
        for (Run run : runs) {
            if (!run.scenario().name().startsWith("required_")) {
                report.append(String.format(Locale.ROOT, "| %s | %s / %s | (%s, %s) | %s | %s | %s | %s |%n",
                        run.scenario().name(), run.scenario().a1(), run.scenario().a2(), run.scenario().x(), run.scenario().y(),
                        run.status(), run.result() == null ? "N/A" : run.result().best().generation(),
                        run.result() == null ? "N/A" : Double.toString(run.verifiedError()), run.passed() ? "PASS" : "FAIL"));
            }
        }
        report.append("\nExpected rejection and deliberate exhaustion are passing tests only when their expected outcomes occur. ")
                .append("Invalid-input and boundary-tolerance checks are recorded in [checks.csv](checks.csv). ")
                .append("The original TestMatrix and TestRobot mains were executed; their output is saved separately. ")
                .append("They contain no assertions, so explicit matrix assertions and the existing FK regression checks were also run.\n\n")
                .append("## Failures\n\n");
        if (failures == 0) {
            report.append("No failed checks were observed.\n");
        } else {
            for (List<?> row : checks) {
                if (row.get(1).equals("FAIL")) {
                    report.append("- ").append(row.get(0)).append(": ").append(row.get(3)).append('\n');
                }
            }
        }
        report.append("\n## Evidence and reproduction\n\n")
                .append("- [runs.csv](runs.csv): every attempt, final angles, original/FK-verified positions and errors, status and parameters.\n")
                .append("- [generations.csv](generations.csv): every emitted generation, including independent FK checks.\n")
                .append("- [required-summary.csv](required-summary.csv): success rates and error/generation statistics.\n")
                .append("- [configuration.csv](configuration.csv): environment, seeds and mutation settings.\n")
                .append("- [checks.csv](checks.csv): assertion groups and failures.\n")
                .append("- [console-demo.txt](console-demo.txt): full console demonstration.\n")
                .append("- [part-a-testmatrix.txt](part-a-testmatrix.txt), [part-a-testrobot.txt](part-a-testrobot.txt), [ga-checks.txt](ga-checks.txt): original/regression output.\n\n")
                .append("From the Maven project directory on Windows:\n\n```powershell\n.\\run-ga-tests.ps1\n```\n\n")
                .append("Or compile and run directly:\n\n```powershell\nmvn test-compile\n")
                .append("java -Xmx512m -cp \"target/test-classes;target/classes\" com.robotics.ga.GeneticAlgorithmDemo docs/results\n```\n\n")
                .append("The standalone suite exits nonzero after saving evidence if any check fails. ")
                .append("Maven Surefire does not automatically discover these dependency-free main-based checks. ")
                .append("Use a colon classpath separator on macOS/Linux. Part A's FK calculations and original controls/animation logic are preserved.\n");
        Files.writeString(output.resolve("test-report.md"), report, StandardCharsets.UTF_8);
    }

    private List<Run> group(String name) {
        return runs.stream().filter(run -> run.scenario().name().equals(name)).toList();
    }

    private static double min(double[] values) { return Arrays.stream(values).min().orElse(Double.NaN); }
    private static double max(double[] values) { return Arrays.stream(values).max().orElse(Double.NaN); }
    private static double mean(double[] values) { return Arrays.stream(values).average().orElse(Double.NaN); }

    private void csv(String file, List<String> header, List<? extends List<?>> rows) throws IOException {
        try (var writer = Files.newBufferedWriter(output.resolve(file), StandardCharsets.UTF_8)) {
            writer.write(quotedCsvRow(header));
            writer.newLine();
            for (List<?> row : rows) {
                if (row.size() != header.size()) {
                    throw new IOException("Wrong CSV column count in " + file);
                }
                writer.write(quotedCsvRow(row));
                writer.newLine();
            }
        }
    }

    private static String quotedCsvRow(List<?> row) {
        return row.stream().map(value -> "\"" + value.toString().replace("\"", "\"\"") + "\"")
                .collect(java.util.stream.Collectors.joining(","));
    }

    private static String plainCsvRow(List<?> row) {
        return row.stream().map(Object::toString).collect(java.util.stream.Collectors.joining(","));
    }

    private void log(String format, Object... arguments) {
        String text = String.format(Locale.ROOT, format, arguments);
        System.out.print(text);
        transcript.print(text);
    }
}
