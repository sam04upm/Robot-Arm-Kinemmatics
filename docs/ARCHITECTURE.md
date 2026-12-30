# System architecture and class model

This describes the package organization as of 31 December 2026. The [source manifest](generated/source-manifest.csv) records current source hashes; historical measurements remain in `results/audit`. JavaFX supplies rendering, controls and concurrency helpers; the only declared application dependency is `javafx-controls`, with its JavaFX transitive dependencies. The GA and kinematics code use the Java standard library.

| Package | Production classes |
|---|---|
| `com.robotics.app` | `MainApp` |
| `com.robotics.kinematics` | `RobotArm2D`, `MatrixUtils` |
| `com.robotics.ga` | `Chromosome`, `GAConfig`, `GAResult`, `GenerationResult`, `GeneticAlgorithm` |
| `com.robotics.ui` | `ArmVisualizer`, `InverseKinematicsPane` |
| `com.robotics.service` | `IKRunRequest`, `IKSolverTask`, `InverseKinematicsRunner` |
| `com.robotics.util` | `IKCsvExporter` |

Tests mirror these packages under `src/test/java`: the original `TestMatrix` and `TestRobot` examples use `kinematics`; `GeneticAlgorithmChecks` and `GeneticAlgorithmDemo` use `ga`; `AssignmentAuditChecks` uses `service`; `InverseKinematicsUiChecks` uses `ui`. Keeping operator checks in the GA package preserves the package-private `crossover` and `mutate` methods without adding public APIs. No production member visibility was widened.

Both `pom.xml` and `run-app.ps1` launch `com.robotics.app.MainApp`. The stylesheet remains at `src/main/resources/com/robotics/robotics.css`; its absolute `/com/robotics/robotics.css` lookup remains valid from the new app package. The package split preserves the existing responsibilities and dependencies without adding modules, interfaces or framework layers.

## Diagrams and source inventory

- [Complete production UML: PlantUML](diagrams/classes.puml) / [SVG](diagrams/classes.svg).
- [Core FK/GA UML: PlantUML](diagrams/core-classes.puml) / [SVG](diagrams/core-classes.svg).
- [UI/worker UML: PlantUML](diagrams/ui-classes.puml) / [SVG](diagrams/ui-classes.svg).
- [Test classes: PlantUML](diagrams/test-classes.puml) / [SVG](diagrams/test-classes.svg).
- [Class overview: PlantUML](diagrams/class-overview.puml) / [SVG](diagrams/class-overview.svg).
- [System architecture: PlantUML](diagrams/system-architecture.puml) / [SVG](diagrams/system-architecture.svg).

![Runtime boundaries](diagrams/system-architecture.svg)

The complete class diagram includes all 14 production source files and the nested `Candidate` record and `Status` enum. The test diagram covers the six test/support files and their named nested types, including the two original console examples. Diagrams group types by their Java package. Together the [machine-readable inventory](generated/source-members.csv) contains 29 named types and 486 declarations, including type declarations and generated record accessors/constructors. It was extracted with the JDK compiler's syntax-tree API, not inferred from class names.

UML visibility is `+` public, `-` private, `#` protected and `~` package access. Parameter types are shown in diagrams; the CSV also gives parameter names, source paths, modifiers and inheritance. Record fields, explicit methods and implicit accessors/canonical constructors are included. Inherited JavaFX members, compiler-generated `equals`/`hashCode`/`toString`, enum `values`/`valueOf`, and anonymous classes are omitted. Dependencies for local variables are dashed; stored references are associations with multiplicities. Immutable shared values use plain associations rather than exclusive composition. These are source diagrams, not a promise to list every inherited runtime method.

## Class responsibilities

| Class | Responsibility and principal entry points |
|---|---|
| `MatrixUtils` | Creates a link's 3x3 homogeneous transform, performs custom triple-loop multiplication, prints matrices. `createTransform`, `multiply`, `printMatrix`. |
| `RobotArm2D` | Mutable link lengths and joint angles; `getT1`, `getT2`, `getFinalTransform`, `getJointPosition`, `forwardKinematics`. Shared calculation implementation for both parts. |
| `ArmVisualizer` | Canvas drawing from FK positions, Cartesian axes, annular workspace, links/joints, optional target and recorded pose. `drawArm` overloads. |
| `MainApp` | Application shell and FK tab; validates input, calculates, animates, reverses one stored pose, resets, closes IK resources. |
| `Chromosome` | Immutable real-valued degree genes; finite-value checks and wrapping normalization. |
| `GAConfig` | Immutable validated GA parameters, optional seed, exponential mutation schedule. |
| `GeneticAlgorithm` | Selection, crossover, mutation, elitism and stagnation handling; local FK evaluation; `solve` overloads return full history. |
| `GenerationResult` | Immutable generation index, best angles, calculated endpoint and Euclidean error; `chromosome()` reconstructs that recorded value. |
| `GAResult` | Nonempty immutable history, explicit status and actual seed; `best()` returns the final record. |
| `IKRunRequest` | Immutable lengths, target and configuration; validates finite inputs and offers `reachable()` for annular-workspace checking. |
| `IKSolverTask` | Background `Task<GAResult>`, cooperative stop flag, thread-safe generation queue, progress and elapsed search time. |
| `InverseKinematicsPane` | Form, private display model, table/chart/metrics, task lifecycle, replay/scrubbing, CSV job submission and cleanup. |
| `IKCsvExporter` | JavaFX-independent UTF-8 CSV writing through a temporary file, interruption checks and destination replacement. |
| `InverseKinematicsRunner` | Console arguments or stdin, generation output, final status and process exit codes. |
| `TestMatrix`, `TestRobot` | Original console FK demonstrations; they print values and contain no automated assertions. |

## Model and thread ownership

1. `MainApp` owns the FK display robot and its animation timeline on the FX application thread. `InverseKinematicsPane` owns a separate IK display robot. Each `ArmVisualizer` reads the model supplied for drawing.
2. The pane captures a validated `IKRunRequest` on the FX thread. `IKSolverTask.call()` runs on the pane's single daemon executor. The engine constructs a third, local `RobotArm2D` used only by that `solve` call. The worker never reads text fields or changes either displayed robot.
3. Every evaluated generation produces an immutable `GenerationResult`. The worker queues it using `ConcurrentLinkedQueue`; its callback also uses `Task.updateProgress` and `updateMessage`. An FX animation timer drains at most 500 queued records every 100 ms or later.
4. Completion installs the complete `GAResult.history()`, including records not yet drained. The pane's version counter and task identity reject stale completion events after reset. The table uses a `SortedList` view, keeping chronological history separate from user sorting.
5. Replay sets the IK display robot to actual recorded angles. A 180 ms timeline advances one recorded generation per tick, adjusted by speed from 0.25x to 4x. Scrubbing or selecting a table row chooses an actual generation and stops playback. No intermediate IK solution is synthesized.
6. CSV export captures immutable completed-run values and uses an anonymous `Task<Void>` on the same executor. It does not read changing controls from the worker. Interruptible writing finishes a temporary file before moving it over the destination; `ATOMIC_MOVE` is attempted, with a normal replacement fallback when unsupported.

The engine object holds only its immutable configuration. Population, random generator and evaluation robot are per call. `RobotArm2D` itself has no synchronization or input validation: callers must validate inputs and avoid concurrent access. `solve(robot, x, y)` reads the supplied robot's lengths and does not mutate it; callers should still avoid modifying those lengths concurrently with the snapshot.

## Lifecycle and output semantics

**Cancel** sets a cooperative flag. The engine completes its current generation, records it, then returns `CANCELLED` unless that record already meets the success condition. **Reset** and `close()` additionally interrupt/cancel tasks, discard pending records and invalidate callbacks. Cancellation is checked at generation boundaries, not after every individual candidate; a large population can delay response until that boundary. A task forcibly cancelled by reset need not expose its return value, because reset intentionally clears the run.

FK animation interpolates joint angles over 60 keyframes at 20 ms intervals. Reverse Motion restores the previously stored lengths and animates to the previous angles. It is a one-level pose reversal, not an arbitrary motion-history stack. IK replay is a different operation: it steps through recorded best chromosomes.

The table, CSV and replay retain every generation. `rebuildChart()` uses a stride of `ceil(history.size()/1000.0)` when necessary and always adds the last record, so the chart contains at most roughly 1,001 actual samples plus the 0.01 threshold series. Final metric cards remain final-run results while replay changes the visible pose. Elapsed time is measured around the solver task with `System.nanoTime()`; it includes its generation callbacks and excludes replay/export. It is not a calibrated cross-machine performance benchmark.

## Verification boundary

The [audit report](results/audit/audit-test-report.md) and [JavaFX report](results/audit/ui/ui-test-report.md) document actual automated runs. JavaFX checks used real stages, scenes, tasks and timelines, plus scene snapshots at four window sizes. They did not use OS mouse/keyboard automation or exercise the native file chooser. The [screenshot and demo checklist](SCREENSHOTS_AND_DEMO.md) keeps those remaining manual checks separate from completed evidence.
