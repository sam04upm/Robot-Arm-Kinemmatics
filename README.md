# SCARA Kinematics Studio

A JavaFX desktop application for CSC4702 Robotic System Development: planar two-link forward kinematics and inverse kinematics using an original real-valued Genetic Algorithm. The FK calculation uses custom 3x3 homogeneous transformations and matrix multiplication. Every GA candidate is evaluated through the existing `RobotArm2D` FK engine. No external GA, analytical IK, numerical IK or robotics solver is used.

The application has **Forward Kinematics** and **Inverse Kinematics** tabs, a dark engineering workspace, actual-generation replay, a convergence chart, complete generation history and CSV export.

## Setup and launch

Requirements: a full JDK capable of compiling release 17, Maven, and a graphical desktop for JavaFX. `pom.xml` targets **Java 17**, uses **JavaFX 17.0.8**, and declares only `javafx-controls` as an application dependency. The recorded Windows checks used **JDK 23.0.1 and Maven 3.9.12**; a separate JDK 17 runtime run is not claimed.

Run these commands from the directory containing `pom.xml`:

```powershell
java -version
mvn -version
mvn -B clean verify
.\run-app.ps1
```

The Windows launcher compiles and loads the matching JavaFX Windows JARs from the Maven repository. It accepts `-Offline` and `-MavenLocalRepository`, for example:

```powershell
.\run-app.ps1 -Offline -MavenLocalRepository "$env:USERPROFILE\.m2\repository"
```

Offline mode requires dependencies and build plugins already cached. The configured Maven launcher is also available as `mvn javafx:run`; its plugin must be downloadable or cached. The audited environment verified the direct launcher and real JavaFX Application lifecycle; it did not successfully execute an offline `javafx:run` with the initially uncached launcher plugin. The project is not packaged as a self-contained native installer or executable fat JAR.

## Using the application

**Forward Kinematics:** enter positive link lengths and finite joint angles in degrees, then Calculate. Startup uses lengths 1/1 and angles 30/60; the endpoint is approximately (0.8660,1.5000). Animation uses 60 keyframes over 1.2 seconds. Reverse Motion restores the previous stored lengths and angles; it is one-level reversal. Reset stops animation and returns to lengths 1/1, angles 0/0.

**Inverse Kinematics:** enter lengths and target X/Y, or select one of the three presets: (1,1), (-0.8,1.2), (1.2,-0.6). Lengths, coordinates and error share the same arbitrary workspace unit. Set population, generation budget, crossover probability, per-gene mutation probability and seed, then Run GA. The GUI seed starts at 42; blank chooses a fresh seed that is displayed with the result.

Cancel retains completed generations. Reset cancels and clears the run and restores defaults. Results distinguish convergence, generation exhaustion, cancellation, unreachable workspace and invalid input. A search runs on a background Task and never mutates either tab's display robot from the worker thread.

Replay, Pause/Resume, speed control, the generation scrubber and table selection show actual recorded best chromosomes. IK poses are not interpolated into invented solutions. Final metric cards remain the final result during replay. All generations remain in the table and CSV; for long histories the chart samples actual points and always includes the final record. Its dashed line is 0.01, and success requires error strictly below it.

Export CSV writes full-precision generation results with lengths, target, configuration, actual seed, status and elapsed search time. The native file chooser is a manual interaction; programmatic export is covered by integration tests.

## Console and Java API

Compile, then run `a1 a2 targetX targetY [seed]`:

```powershell
mvn -B test-compile
java -cp target/classes com.robotics.service.InverseKinematicsRunner 1 1 1 1 42
java -cp target/classes com.robotics.service.InverseKinematicsRunner 1 1 -0.8 1.2 42
java -cp target/classes com.robotics.service.InverseKinematicsRunner 1 1 1.2 -0.6 42
```

With no arguments, the runner prompts for values on one line. Without a seed it chooses and reports a new one. It prints every generation's angles, FK endpoint and Euclidean error, then the explicit final status. Exit codes: 0 convergence, 1 valid run without convergence, 2 invalid/unreachable input. The engine and console need no JavaFX UI to run.

```java
import com.robotics.ga.GAConfig;
import com.robotics.ga.GAResult;
import com.robotics.ga.GeneticAlgorithm;

GAConfig config = GAConfig.defaults().withSeed(42L);
GAResult result = new GeneticAlgorithm(config).solve(1, 1, 1, 1);
System.out.println(result.status());
System.out.println(result.best());
```

Default engine settings are population 200, maximum generations 2000, crossover 0.8, mutation 0.2 per gene, tournament size 3, elite count 2, angles [-180,180) degrees and strict error <0.01. Gaussian mutation standard deviation cools from 20 to 0.05 degrees by 75% of the budget. After 50 generations without improvement, 10% random immigrants are added without replacing elites. The engine default seed is null; the GUI supplies 42 unless edited.

Generation 0 evaluates the initial population. A limit of 2000 permits 2001 history records, and a zero budget can succeed only if the initial population already meets tolerance. `GAResult.history()` is immutable; statuses are `CONVERGED`, `MAX_GENERATIONS` and `CANCELLED`. The full constructor and callback/cancellation overload are documented in [the GA chapter](docs/GENETIC_ALGORITHM.md).

Lengths must be finite, positive and have a finite sum. The target must be finite and lie in `abs(a1-a2) <= hypot(x,y) <= a1+a2`, allowing eight ULPs for boundary roundoff. Reachability does not guarantee stochastic convergence. Raw `RobotArm2D` setters remain simple mutable model operations; GUI and GA entry points provide validation.

## Build and automated checks

The test suites use runnable `main` methods rather than JUnit. **Maven compilation/verify does not execute their assertions through Surefire.** Run the explicit checks:

Surefire excludes the assertion-free `TestMatrix` and `TestRobot` console examples from JUnit discovery; `GeneticAlgorithmDemo` executes them explicitly as part of the GA script.

```powershell
mvn -B clean verify
.\run-ga-tests.ps1 -ResultsDirectory docs/results/new-run/benchmark
java -Xmx512m -cp "target/test-classes;target/classes" com.robotics.service.AssignmentAuditChecks docs/results/new-run/audit
.\run-ui-tests.ps1 -ResultsDirectory docs/results/new-run/ui
```

Both test scripts accept `-Offline` and `-MavenLocalRepository`. Choose a new results directory to preserve the recorded audit evidence. The GA script executes `GeneticAlgorithmDemo`, which also invokes the original `TestMatrix`/`TestRobot` console examples and the `GeneticAlgorithmChecks` regression suite. Equivalent direct commands are:

```powershell
java -Xmx512m -cp "target/test-classes;target/classes" com.robotics.ga.GeneticAlgorithmDemo docs/results/new-run/benchmark
java -cp "target/test-classes;target/classes" com.robotics.ga.GeneticAlgorithmChecks
java -cp "target/test-classes;target/classes" com.robotics.kinematics.TestMatrix
java -cp "target/test-classes;target/classes" com.robotics.kinematics.TestRobot
```

On Linux/macOS, use `:` in Java classpaths; the supplied PowerShell JavaFX launch/test scripts select Windows runtime JARs. A graphical desktop is needed for `run-ui-tests.ps1`. These tests exercise real JavaFX controls, Tasks, timelines, replay, cancellation, table/chart consistency, CSV export and four laptop window sizes; the script also starts a separate real Application lifecycle smoke test. It does not perform OS mouse/keyboard or native file-dialog automation.

## Recorded results

The 29-30 December 2026 audit measured 100 seeds (0-99) once per required target, with lengths 1/1 and unchanged defaults. All 300 required runs converged with independently FK-verified error strictly below 0.01. The older 10-seed benchmark is a subset of those seed ranges, not 30 additional distinct cases.

| Target | Successes | Final error range | Final generation range |
|---|---|---|---|
| (1.0,1.0) | 100/100 | 0.001449370145 - 0.009988090461 | 0-45 |
| (-0.8,1.2) | 100/100 | 0.000183524872 - 0.009917690916 | 3-31 |
| (1.2,-0.6) | 100/100 | 0.000641900514 - 0.009917417937 | 0-26 |

These rates describe the tested seeds, not a guarantee for all reachable targets. Twenty further unequal-link targets passed. Boundary targets, unreachable outer/inner targets, invalid input, generation-limit failure, elitism, normalization, immutable history and cancellation also have actual checks.

Recorded suites passed: 4,154 GA/FK regression assertions; 2,728 benchmark assertions; 58,514 extended audit assertions; 957 JavaFX integration assertions; and three Application startup/shutdown assertions. Original Part A console examples also ran; those two mains print results and contain no assertions. The initial interrupted-export defect and its before-fix failure log remain documented honestly.

- [Full technical documentation](docs/README.md)
- [Results, convergence analysis and test scope](docs/RESULTS_AND_CONVERGENCE.md)
- [Final angles, endpoint, error and generation table](docs/generated/RESULTS.md)
- [All 320 extended runs](docs/results/audit/extended-runs.csv) and [4,270 actual generation rows](docs/results/audit/extended-generations.csv)
- [JavaFX report and actual screenshot links](docs/results/audit/ui/ui-test-report.md)
- [Requirement-by-requirement audit](docs/ASSIGNMENT_COMPLIANCE.md)

## Project structure

```text
Robot-Arm-Kinemmatics/
  pom.xml
  README.md
  run-app.ps1
  run-ga-tests.ps1
  run-ui-tests.ps1
  src/main/java/com/robotics/
    app/
      MainApp.java                 Application shell and FK tab
    kinematics/
      MatrixUtils.java             Custom homogeneous matrices and multiplication
      RobotArm2D.java              Shared FK model
    ga/
      Chromosome.java              Immutable degree genes and normalization
      GAConfig.java                Validated parameters and mutation schedule
      GeneticAlgorithm.java        JavaFX-independent genetic IK engine
      GenerationResult.java        One generation's best actual candidate
      GAResult.java                Complete immutable history and explicit status
    ui/
      ArmVisualizer.java           Cartesian Canvas rendering
      InverseKinematicsPane.java    IK form, plot, table, chart, replay and lifecycle
    service/
      IKRunRequest.java            Immutable run inputs and workspace predicate
      IKSolverTask.java             Background search and concurrent result queue
      InverseKinematicsRunner.java  Console entry point
    util/
      IKCsvExporter.java            Interruptible full-precision CSV writing
  src/main/resources/com/robotics/robotics.css
  src/test/java/com/robotics/
    kinematics/
      TestMatrix.java              Original matrix console example
      TestRobot.java               Original robot console example
    ga/
      GeneticAlgorithmChecks.java
      GeneticAlgorithmDemo.java
    service/
      AssignmentAuditChecks.java
    ui/
      InverseKinematicsUiChecks.java
  docs/
    README.md                      Documentation index
    ARCHITECTURE.md
    FORWARD_KINEMATICS.md
    GENETIC_ALGORITHM.md
    RESULTS_AND_CONVERGENCE.md
    SCREENSHOTS_AND_DEMO.md
    ASSIGNMENT_COMPLIANCE.md
    diagrams/                      Editable PlantUML and rendered SVG
    generated/                     Derived measured tables, plots and manifests
    results/audit/                 Original Java test evidence and actual captures
    tools/                         Documentation extraction/generation/verification
```

Production contains 14 Java files; all six test/support classes live under `src/test/java`. The application entry point is `com.robotics.app.MainApp`. GA operator checks share `com.robotics.ga` so `crossover` and `mutate` remain package-private. The shared stylesheet stays at `/com/robotics/robotics.css` and is loaded with an absolute classpath lookup.

The [31 December package-refactor report](docs/results/package-refactor-2026-12-31/refactor-report.md) records file moves, reference updates and fresh verification separately from the historical audit above.

The supplied assignment PDF is in the workspace's parent `docs` directory, outside this Maven repository; the compliance audit records its location and extracted evidence. Technical documentation, UML, measured results and a demo storyboard are now available. Final assignment formatting, team review, recording the demo and university submission still require completion; no video or external submission is claimed.

Team: SAMINI - ABINASH - KARTHIK - HE YUKE.
