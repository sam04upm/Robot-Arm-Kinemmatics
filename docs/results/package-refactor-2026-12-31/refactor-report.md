# Package refactor verification — 31 December 2026

The project now has the requested six production packages, 14 production Java files and six test/support Java files. This is an organizational refactor: calculations, GA operators, defaults, UI code and existing behavior are preserved. Verification was completed before staging or committing; publication follows the user's subsequent request to push to GitHub.

## Complete file-move summary

All production files below previously lived directly in `src/main/java/com/robotics/`. Each now declares the package matching its destination.

| Destination beneath `src/main/java/com/robotics/` | Moved files |
|---|---|
| `app/` | `MainApp.java` |
| `kinematics/` | `RobotArm2D.java`, `MatrixUtils.java` |
| `ga/` | `Chromosome.java`, `GAConfig.java`, `GAResult.java`, `GenerationResult.java`, `GeneticAlgorithm.java` |
| `ui/` | `ArmVisualizer.java`, `InverseKinematicsPane.java` |
| `service/` | `IKRunRequest.java`, `IKSolverTask.java`, `InverseKinematicsRunner.java` |
| `util/` | `IKCsvExporter.java` |

| Destination beneath `src/test/java/com/robotics/` | Moved files | Previous source tree |
|---|---|---|
| `kinematics/` | `TestMatrix.java`, `TestRobot.java` | `src/main/java/com/robotics/` |
| `ga/` | `GeneticAlgorithmChecks.java`, `GeneticAlgorithmDemo.java` | `src/test/java/com/robotics/` |
| `service/` | `AssignmentAuditChecks.java` | `src/test/java/com/robotics/` |
| `ui/` | `InverseKinematicsUiChecks.java` | `src/test/java/com/robotics/` |

## Updated references and accessibility

- All 20 package declarations and necessary explicit imports now match the new source locations. GA operator checks remain in `com.robotics.ga`, so `GeneticAlgorithm.crossover` and `mutate` keep package access. No member visibility was widened and no new application abstractions were added.
- `pom.xml` and `run-app.ps1` launch `com.robotics.app.MainApp`. Surefire 3.2.5 explicitly excludes the two assertion-free `TestMatrix`/`TestRobot` examples from JUnit discovery; the benchmark still executes both mains. The existing main-based assertion suites remain explicit commands.
- `run-ga-tests.ps1` invokes `com.robotics.ga.GeneticAlgorithmDemo`; both UI-test invocations use `com.robotics.ui.InverseKinematicsUiChecks`.
- README and active documentation commands use the relocated runner and test classes. The two Part A examples now require both `target/test-classes` and `target/classes`. The benchmark's generated reproduction command was updated too.
- The stylesheet stays at `src/main/resources/com/robotics/robotics.css`, byte-for-byte unchanged. `MainApp` retains its absolute `/com/robotics/robotics.css` lookup; application launch confirmed successful CSS loading.
- README structure, architecture/package documentation, source links, source inventories and hashes were updated. The five generated class diagrams and SVGs now group declarations by Java package and place the original examples in the test diagram. Historical audit descriptions are marked as historical; their source links and active reproduction commands use the new paths.

## Preservation evidence

Before edits, the Git working tree, index and all code/configuration were inspected. The 160 existing non-build files were archived outside the repository, including modified and untracked files. Existing changes included the README rewrite, the CSV interruption guard, expanded JavaFX checks, the untracked assignment audit and the documentation/evidence set.

[Preservation checks](preservation-checks.txt) compare all 20 Java files with that exact pre-refactor working tree. Once package/import lines and blank lines are excluded, every class body is identical; the only additional Java text change is the benchmark report's relocated command name. This also confirms unchanged calculations, parameter values, method visibility and UI code, including all pre-existing local fixes and test additions.

Every pre-existing file under `docs/results/` remains byte-for-byte unchanged. Existing measured result tables and convergence plots were retained; raw logs may therefore contain the package names that were correct for their historical invocation. Current commands are in the root README and this report. At the end of refactor verification, the Git index and HEAD were also checked unchanged.

The fresh extended audit exactly matches all 320 historical final-run rows, all 4,270 recorded generation rows and all three summary rows. This compares the complete seeded histories, not just final tolerance checks.

## Executed verification

Environment: Windows 11, JDK 23.0.1, compiler release 17, JavaFX 17.0.8, Maven 3.9.12. A separate JDK 17 runtime execution is not claimed.

| Check | Result | Evidence |
|---|---|---|
| Clean Maven compilation, test compilation and packaging | PASS: 14 production + six test/support sources, `BUILD SUCCESS`, exit 0 | [Clean build](maven-clean-verify.txt) |
| Existing GA/FK regression assertions | PASS: 4,154 assertions | [Regression output](benchmark/ga-checks.txt) |
| Existing GA benchmark and Part A examples | PASS: 2,728 assertions, 58 checks; both example mains executed | [Benchmark report](benchmark/test-report.md) |
| Extended assignment audit | PASS: 58,514 assertions, 325 checks, zero failures | [Audit report](audit/audit-test-report.md) |
| JavaFX integration | PASS: 957 assertions, all 14 groups | [UI report and actual captures](ui/ui-test-report.md) |
| Real `MainApp.main` Application lifecycle | PASS: both tabs and CSS loaded; normal `Application.stop`; three assertions | [Launch smoke test](ui/launch-smoke.txt) |
| Console entry point | PASS: all three targets and interactive input exit 0; invalid/unreachable input exits 2 | [CLI checks](cli-checks.json) |
| Source bodies, historical evidence and seeded-history comparison | PASS | [Preservation checks](preservation-checks.txt) |
| Documentation regeneration and diagram rendering | PASS: 20 sources, 29 named types, 486 declarations; seven rendered SVG diagrams | [Renderer output](diagram-rendering.txt), [documentation verification](../../generated/documentation-verification.txt) |

Maven does not execute the assertion mains automatically; all explicit suites above were run separately. The clean build used the existing local Maven cache explicitly. Before that adjustment, a default-cache offline attempt could not find a build plugin. After the example classes moved to test sources, an intermediate build attempted JUnit discovery; the explicit Surefire exclusions resolved it without introducing a test-library dependency. The retained [intermediate build log](maven-clean-verify-explicit-cache.txt) records that failure. The final clean build succeeded. Nonfatal Windows Maven-wrapper diagnostics and existing JavaFX effective-model warnings remain visible in the logs. PlantUML's Smetana renderer emitted a diagnostic but exited 0; the documentation verifier validates the resulting SVGs.

## Strict required-target accuracy

All targets use lengths 1/1 and unchanged GA defaults. Each target passed all 100 seeds from 0 through 99, once per seed without retries. Every history pose/error was recalculated using a fresh FK model and checked against an independent forward oracle.

| Target | Successes | Error at seed 42, rounded | Maximum error across 100 seeds |
|---|---|---|---|
| `(1.0, 1.0)` | 100/100 | 0.0074142547 | 0.009988090461161947 |
| `(-0.8, 1.2)` | 100/100 | 0.0069809176 | 0.009917690915907548 |
| `(1.2, -0.6)` | 100/100 | 0.0090296823 | 0.009917417936905154 |

All 300 errors are strictly below 0.01. See the [full-precision final rows](audit/extended-runs.csv), [complete histories](audit/extended-generations.csv) and [summary](audit/extended-summary.csv). Twenty additional unequal-link cases also passed. These are results for the tested seeds, not a guarantee for every possible stochastic run.

## Reproduction

Run from the directory containing `pom.xml`, using the existing Maven cache:

```powershell
mvn -B -o "-Dmaven.repo.local=$env:USERPROFILE\.m2\repository" clean verify
.\run-ga-tests.ps1 -Offline -MavenLocalRepository "$env:USERPROFILE\.m2\repository" -ResultsDirectory docs/results/refactor-rerun/benchmark
java -Xmx512m -cp "target/test-classes;target/classes" com.robotics.service.AssignmentAuditChecks docs/results/refactor-rerun/audit
.\run-ui-tests.ps1 -Offline -ResultsDirectory docs/results/refactor-rerun/ui
java -cp target/classes com.robotics.service.InverseKinematicsRunner 1 1 1 1 42
python docs/tools/verify_documentation.py
```

Use a fresh results directory to retain this run's evidence. JavaFX tests used actual controls, stages, workers, animation timelines and scene snapshots at four window sizes; they also verified the real application lifecycle. OS mouse/keyboard interaction and the native export chooser were outside these existing suites' scope.
