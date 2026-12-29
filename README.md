
# SCARA Kinematics Studio

## Project Overview

SCARA Kinematics Studio is a 2D engineering desktop application built with
Java and JavaFX for forward and genetic inverse kinematics.

The application demonstrates Forward Kinematics through
homogeneous transformation matrices and Inverse Kinematics
through a custom Genetic Algorithm.

All kinematics calculations are implemented manually
without external robotics libraries or built-in
kinematics solvers.

## Technologies Used

- Java 17
- JavaFX 17
- Apache Maven
- Visual Studio Code
- Git and GitHub

## Project Progress

### Part A - Forward Kinematics

- [x] Homogeneous transformation matrices
- [x] Custom matrix multiplication
- [x] Robot arm model
- [x] JavaFX visualization
- [x] Interactive arm length inputs
- [x] Interactive joint angle inputs
- [x] Joint and end-effector calculations
- [x] Smooth motion animation
- [x] Reverse Motion functionality
- [x] Reset functionality
- [x] Input validation
- [x] Functional testing
- [x] UML class diagram draft
- [x] Part A report draft
- [ ] Final documentation review

### Part B - Inverse Kinematics

- [x] Chromosome representation
- [x] Genetic Algorithm implementation
- [x] Euclidean distance fitness function
- [x] Tournament selection
- [x] Uniform crossover
- [x] Decreasing perturbation mutation and angle normalization
- [x] Elitism and random immigrants after stagnation
- [x] Generation-by-generation output
- [x] Console target coordinate input interface
- [x] Three required targets, 10 seeds each, with FK-verified error below 0.01
- [x] JavaFX Part B interface with an independent robot model
- [x] Recorded-pose replay, convergence chart, generation table and CSV export
- [ ] Convergence analysis
- [ ] Part B report

### Final Submission

- [ ] Final UML class diagram
- [ ] Complete assignment report
- [ ] Output screenshots
- [ ] Demo video
- [ ] Source code submission

## Project Structure

```text
KinematicsAssignment/
├── src/main/java/com/robotics/
│   ├── MainApp.java
│   ├── MatrixUtils.java
│   ├── RobotArm2D.java
│   ├── ArmVisualizer.java
│   ├── TestMatrix.java
│   ├── TestRobot.java
│   ├── Chromosome.java
│   ├── GAConfig.java
│   ├── GeneticAlgorithm.java
│   ├── GenerationResult.java
│   ├── GAResult.java
│   ├── InverseKinematicsRunner.java
│   ├── InverseKinematicsPane.java
│   ├── IKRunRequest.java
│   ├── IKSolverTask.java
│   └── IKCsvExporter.java
├── src/main/resources/com/robotics/robotics.css
├── src/test/java/com/robotics/
│   ├── GeneticAlgorithmChecks.java
│   ├── GeneticAlgorithmDemo.java
│   └── InverseKinematicsUiChecks.java
├── docs/results/
├── run-ga-tests.ps1
├── run-ui-tests.ps1
├── run-app.ps1
├── .gitignore
├── pom.xml
└── README.md
```

## Class Responsibilities

| Class | Responsibility |
|---|---|
| MainApp | GUI and animation control |
| MatrixUtils | Transformation and matrix calculations |
| RobotArm2D | Forward Kinematics calculations |
| ArmVisualizer | Robotic arm visualization |
| TestMatrix | Matrix calculation testing |
| TestRobot | Robot model testing |
| Chromosome | Immutable real-valued joint angles and normalization |
| GAConfig | Validated parameters, mutation schedule and optional seed |
| GeneticAlgorithm | JavaFX-independent GA, using RobotArm2D FK for every candidate |
| GenerationResult | Best angles, FK position and error in one generation |
| GAResult | Immutable complete history, termination status and actual seed |
| InverseKinematicsRunner | Console target input and per-generation CSV output |
| GeneticAlgorithmDemo | Automated multi-seed benchmark, full console demonstration and CSV/Markdown evidence |
| InverseKinematicsPane | IK controls, displayed model, table, chart, replay and worker lifecycle |
| IKRunRequest | Immutable run inputs and annular-workspace validation |
| IKSolverTask | Background JavaFX Task and thread-safe generation queue |
| IKCsvExporter | Full-precision atomic CSV export without JavaFX dependencies |

## How to Run

### Prerequisites

- Java Development Kit 17
- Apache Maven
- Git

### Verify Installation

```bash
java -version
mvn -version
```

### Launch Application

```bash
mvn clean javafx:run
```

On Windows, the direct launcher also builds and starts the same application:

```powershell
.\run-app.ps1
```

It uses the JavaFX runtime matching `pom.xml` and does not require the separate
`javafx-maven-plugin` to be cached. Like the test scripts, it supports `-Offline`
and `-MavenLocalRepository`. In the restricted test environment, the original
offline `javafx:run` goal could not resolve that uncached plugin; compilation,
the direct JavaFX launch, and the integration checks worked using cached runtime
dependencies. `pom.xml` and its original Maven launcher configuration are unchanged.

## Part B - Genetic Inverse Kinematics

The application opens with two tabs: **Forward Kinematics** and **Inverse
Kinematics**. Sam's original FK inputs, calculations, smooth motion, reverse
and reset logic are preserved. Both tabs share a restyled, scalable drawing view. The IK tab has its own displayed
robot, so neither the GA worker nor replay can overwrite the FK pose.

The GA engine remains independent of JavaFX. No external GA, kinematics or
numerical IK solver is used. The console entry point and Java API still work.

### Studio layout and theme

The application uses an external JavaFX stylesheet at
`src/main/resources/com/robotics/robotics.css`: dark navy/slate surfaces,
cyan controls and link 1, amber link 2, a rose target and green convergence.
The shared header, FK/IK tabs and status bar surround a configuration sidebar
and Cartesian workspace. IK results and the convergence chart sit beside the
plot; the sortable generation table spans the bottom of the workspace.

At shorter window heights the configuration form and workspace scroll
independently, keeping Run/Cancel/Reset visible. The canvas scales to its
container; metric values and status messages provide tooltips for full text.
Inputs identify workspace units or degrees and include parameter help. The
three IK preset buttons load actual targets for a subsequent GA run.

Real JavaFX Scene snapshots and layout assertions cover both tabs at window
sizes 1280x720, 1366x768, 1440x900 and 1024x768. These checks include canvas
resizing, horizontal containment, an accessible bottom history panel and a
visible Run button. See [design review](docs/results/studio-design-review.md),
[layout measurements](docs/results/ui-layout-results.csv) and
[JavaFX test results](docs/results/ui-test-report.md).

### Using the IK workspace

1. Enter positive arm lengths and a finite target X/Y, or select an example target.
2. Set population, generation limit, crossover and per-gene mutation rates.
   The seed defaults to 42; leave it blank for a new seed, reported with the results.
3. Press **Run GA**. The form is locked during the search; **Cancel** retains the
   completed generations. **Reset** cancels and discards the run, clears the
   results and restores all defaults.
4. Inspect q1/q2, the computed end-effector coordinates, error, final generation,
   measured search time, actual seed and convergence status. Unreachable targets,
   invalid input, cancellation and generation exhaustion have distinct messages.
5. Use **Replay**, **Pause/Resume**, the speed slider, generation scrubber or a
   table row to inspect recorded best chromosomes. The arm steps directly between
   actual recorded poses; it never interpolates invented intermediate solutions.
6. Press **Export CSV** to save all generations with full-precision coordinates,
   angles, errors, target, lengths, seed, status and search time.

The Cartesian plot labels the base, elbow, end effector, both links and target.
It shows both workspace boundaries when the arm lengths differ. No arm pose is
shown before the GA has produced a chromosome. Editing the form after a run
leaves that run's plot/results unchanged until another search is started.

The chart includes a dashed 0.01 threshold. Every generation remains in the
sortable TableView and CSV. For histories longer than 1,000 generations, the
chart samples recorded points to bound rendering work, always including the
final generation; the underlying results and replay are complete.

UI population limits are 3-10,000 (fixed tournament 3 and elites 2), and the
generation budget is 0-100,000. Probabilities must be in [0,1]. Zero generations
evaluates the initial population only. Smaller windows provide scrolling rather
than clipping the controls.

The worker receives immutable inputs and owns its evaluation model. Immutable
generation records reach the FX thread through a concurrent queue, drained in
batches; chart work is bounded and Task progress updates are coalesced. All
display-model changes happen on the FX thread. Cooperative cancellation returns
partial history; reset/shutdown invalidate stale callbacks and stop pending
work. CSV export also runs in the background and replaces the destination only
after a complete write.

### Console demonstration

Compile, then run with `a1 a2 targetX targetY [seed]`:

```bash
mvn test-compile
java -cp target/classes com.robotics.InverseKinematicsRunner 1 1 1 1 42
```

With no arguments, the runner prompts for those values on one line. Omit the
seed for a random run; the actual seed is always printed so the run can be
reproduced. Output contains generation number, q1/q2 in degrees, end-effector
X/Y and Euclidean error for every generation, followed by an explicit status.
Exit codes are 0 for convergence, 1 for a valid run that did not converge, and
2 for invalid input. Redirect standard output to save the CSV generation log.

### Parameters and operators

| Parameter | Default |
|---|---|
| Population size | 200 |
| Maximum generations after generation 0 | 2000 |
| Uniform crossover probability per selected parent pair | 0.8 |
| Mutation probability per gene | 0.2 |
| Tournament size | 3, sampled with replacement |
| Elite count | 2 |
| Angle search interval | [-180, 180) degrees |
| Convergence condition | Euclidean error strictly less than 0.01 units |
| Gaussian mutation standard deviation | 20 degrees, decreasing to 0.05 degrees |
| Diversity restoration | After 50 generations without improvement, insert 10% random immigrants |

Initialization samples both genes independently and uniformly. Tournament
selection minimizes Euclidean distance. Uniform crossover chooses each gene
independently from either parent, producing one child per selected pair.
Mutation perturbs each gene independently, then wraps it into the configured
interval. Elites survive unchanged. Mutation magnitude decreases geometrically
to its minimum by 75% of the generation limit. Immigrants never replace elites.

All candidate positions are calculated by `RobotArm2D.setAngles()` followed by
the existing `forwardKinematics()` method. The GA uses its own model instance;
passing an existing robot to `solve(robot, x, y)` snapshots its lengths without
altering its pose.

Arm lengths must be positive and finite, their sum must be finite, and targets
must have finite coordinates and lie within the annular workspace
`abs(a1-a2) <= hypot(x,y) <= a1+a2`. Eight floating-point ULPs are allowed for
boundary roundoff; the target itself is never changed and the convergence test
remains strict. Custom angle intervals may span up to 360 degrees. For narrower
intervals the annular check is necessary but cannot guarantee a solution within
the restricted angles; such runs may return `MAX_GENERATIONS`.

### Java API

```java
GAConfig config = new GAConfig(
        200, 2000, 0.8, 0.2, 3, 2, -180, 180, 0.01, 42L);
GAResult result = new GeneticAlgorithm(config).solve(1, 1, 1, 1);
GenerationResult best = result.best();
System.out.println(result.status());
System.out.println(best);
```

`GAConfig.defaults().withSeed(42L)` uses the same defaults. A null seed requests
a fresh seed. The full configuration constructor additionally accepts initial
and final mutation magnitudes. Target-error settings must be positive and no
greater than 0.01.

`result.history()` is immutable and includes generation 0 plus every evaluated
generation up to convergence, cancellation or the limit. `result.converged()`
is true only for `CONVERGED`; other statuses are `MAX_GENERATIONS` and
`CANCELLED`. `best()` returns the final best candidate, retained through elitism.
An overload accepts a generation listener and cancellation supplier; callbacks
run on the caller's thread. Thread interruption also requests cancellation.

### Automated checks

Run the full benchmark from the Maven project directory on Windows:

```powershell
.\run-ga-tests.ps1
```

This compiles with Maven and executes the dependency-free automated checks and
console demonstration. Optional script arguments are `-ResultsDirectory`,
`-Offline`, and `-MavenLocalRepository`. No changes to `pom.xml` are needed.

The equivalent direct commands are:

```powershell
mvn test-compile
java -Xmx512m -cp "target/test-classes;target/classes" com.robotics.GeneticAlgorithmDemo docs/results
```

On macOS/Linux, use `:` instead of `;` in the classpath. Maven Surefire does not
automatically execute these main-based checks; use the script or explicit Java
command. Any failed check produces a nonzero exit after saving the report.

The demonstration prints target, seed, generation, best angles, FK endpoint and
error for every generation, followed by each run's final status. It runs each
required target once for every seed from 0 through 9, with no discarded attempts
or retries. A separate `RobotArm2D` recomputes every recorded pose and error.

Measured results with unchanged defaults and `a1=a2=1`:

| Target | Success rate | Final error range | Final generation range |
|---|---|---|---|
| (1.0, 1.0) | 10/10 (100%) | 0.0030580167 - 0.0099399087 | 5 - 39 |
| (-0.8, 1.2) | 10/10 (100%) | 0.0018523313 - 0.0095062388 | 4 - 24 |
| (1.2, -0.6) | 10/10 (100%) | 0.0010755142 - 0.0076326326 | 3 - 15 |

These are observed rates for the tested seeds, not guarantees for every seed.
No GA tuning was required. Full-precision results, per-seed errors and generation
counts are in the generated [test report](docs/results/test-report.md).

The benchmark also checks outer/inner workspace boundaries, unequal lengths,
the folded origin, unreachable target `(2.5,0)`, an unreachable inner-workspace
target, invalid inputs, floating-point boundary tolerance and deliberate
generation exhaustion. It runs both original Part A console tests, explicit
matrix assertions, and the existing GA/FK regression suite. Assertions cover
strict error thresholds, elitism under disruptive mutation, monotonic best
fitness, normalization, mutation cooling, reproducibility, immutable history
and cancellation.

Generated evidence is stored under the Maven project's `docs/results`:

- `runs.csv`: every benchmark attempt and final FK-verified result.
- `generations.csv`: all generation histories with independent FK values.
- `required-summary.csv`: measured success rates and statistics.
- `checks.csv` and `configuration.csv`: assertion outcomes and environment/parameters.
- `console-demo.txt`: complete demonstration output.
- `part-a-testmatrix.txt`, `part-a-testrobot.txt`, `ga-checks.txt`: original/regression output.
- `test-report.md`: concise generated report, including any failures.

The older regression suite can also be run independently:

```powershell
java -cp "target/test-classes;target/classes" com.robotics.GeneticAlgorithmChecks
```

### JavaFX integration checks

On Windows, with a desktop available:

```powershell
.\run-ui-tests.ps1
```

The script accepts the same `-ResultsDirectory`, `-Offline` and
`-MavenLocalRepository` arguments. It compiles the project, locates the Windows
JavaFX runtime matching `pom.xml`, and runs real MainApp/Task/timeline checks.
It tests both tabs, FK calculate/reverse/reset, successful and exhausted runs,
invalid/unreachable inputs, cancellation, reset/worker races, CSV export,
recorded-pose replay, sorting, scrubbing, generated seeds, all three presets,
parameter tooltips and four laptop window sizes.
A 2,001-generation run verifies complete table history and chart sampling.

Actual results are saved in [ui-test-report.md](docs/results/ui-test-report.md),
with [IK](docs/results/ik-workspace.png) and [FK](docs/results/fk-workspace.png)
screenshots and an exported CSV fixture. Compilation targets Java 17 and uses
JavaFX 17.0.8; these checks ran on the available JDK 23.0.1. A separate process
checks the actual MainApp.main/Application.launch startup, stylesheet loading
and normal Application.stop shutdown; its result is in `launch-smoke.txt`.

## Part A Test Results

Both arm lengths are set to 1 unit.

| q1 | q2 | End-effector X | End-effector Y | Result |
|---|---|---|---|---|
| 30 | 60 | 0.8660 | 1.5000 | Pass |
| 90 | 0 | 0.0000 | 2.0000 | Pass |
| 0 | 90 | 1.0000 | 1.0000 | Pass |
| 0 | 0 | 2.0000 | 0.0000 | Pass |

Additional successful tests include reverse motion,
animation cancellation, reset and invalid input handling.

## Assignment Compliance

All Forward Kinematics calculations are implemented
manually using Java.

JavaFX is used for graphical visualization, animation
and user interaction.

No built-in robotics kinematics or inverse kinematics
solvers are used in the reviewed Part A implementation.

## Team Members
SAMINI - ABINASH - KARTHIK - HE YUKE

## Current Status

Part A programming is completed and tested.

Part B's GA engine, JavaFX interface, console runner and automated checks are implemented.
Screenshots and generated test reports are available under docs/results.
The final assignment report, updated UML and submission demo video remain pending.
