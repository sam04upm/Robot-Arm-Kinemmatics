# CSC4702 Assignment 1 compliance audit

> **Documentation update, 30 December 2026:** This audit below preserves the findings at the time it was completed. A later documentation task added the [technical documentation set](README.md), [source-based UML](diagrams/classes.puml), [worked FK calculation](FORWARD_KINEMATICS.md), [GA explanation and parameter table](GENETIC_ALGORITHM.md), [measured convergence analysis](RESULTS_AND_CONVERGENCE.md), and [screenshot checklist / planned storyboard](SCREENSHOTS_AND_DEMO.md). Statements below that UML or report material was absent describe the earlier audit snapshot, not the current documentation directory. The demo video, final student submission formatting/review and external submission are still not claimed complete. Numerical audit evidence has not been replaced or fabricated.

Audit started 29 December 2026 and completed 30 December 2026 (Asia/Kuala_Lumpur). Reviewed base commit `de554534c2150b648b4d644c7b877793a1a3b90d` plus the local audit fixes described below. All results in `results/audit` were produced during this audit; earlier results in `results/` are not substituted for fresh execution.

> **Package refactor, 31 December 2026:** Production now uses `app`, `kinematics`, `ga`, `ui`, `service` and `util` beneath `com.robotics`, with 14 production files and six test/support files. Source links and reproduction commands below point to their new locations. Earlier counts and maintainability findings remain historical audit observations. Fresh results are in the [package-refactor report](results/package-refactor-2026-12-31/refactor-report.md); original audit logs and captures are retained unchanged.

**Examiner verdict: programming requirements PASS for the reviewed implementation and executed cases; the complete assignment submission is NOT READY.** The UML diagram, completed student assignment report and demo video were not found. Passing code tests does not satisfy those missing deliverables, and this audit is not a replacement for the student report.

## Authority, scope and status meanings

The authoritative source is the supplied three-page [Assignment 1 PDF](../../docs/ASSIGNMENT-KINEMATICS_CSC4702_CSC4702_2026_2027.pdf), located in the workspace's parent `docs` directory, outside this Maven repository. All three pages were extracted with pypdf, rendered using the native Windows PDF API, and visually read: [page 1](results/audit/assignment-page-1.png), [page 2](results/audit/assignment-page-2.png), [page 3](results/audit/assignment-page-3.png). The PDF requires a JavaFX FK program and UML, GA-based IK, three targets below 0.01, a report with worked FK/GA/results evidence, output screenshots, and a demo video submitted with source via PutraBlast.

Scope: every production Java class, every test Java class, `pom.xml`, `README.md`, the JavaFX CSS, all three PowerShell launch/test scripts, and generated test evidence. Sixteen production classes and four test classes compiled in the final clean build.

- **PASS:** implementation or artifact was directly inspected and supported by the stated evidence.
- **FAIL:** a required deliverable is absent or incomplete in the reviewed workspace.
- **UNVERIFIED:** execution, external delivery or another claim cannot be established from this environment.

No official numeric mark is assigned: the supplied PDF does not provide component weights.

## Part A: forward kinematics

| ID | Requirement | Status | Implementation file and method | Supporting evidence / remaining work |
|---|---|---|---|---|
| A1 | User enters q1, q2, a1, a2 | PASS | [MainApp.java][main], `start`, `calculateAndDraw` | `InverseKinematicsUiChecks.testPartA` changes all four inputs, including unequal lengths and negative angles. |
| A2 | Own homogeneous transformation matrices | PASS | [MatrixUtils.java][matrix], `createTransform`; [RobotArm2D.java][robot], `getT1`, `getT2` | Own 3x3 rotation/translation construction. Explicit matrix assertions in `GeneticAlgorithmDemo.runOriginalChecks`; independent FK tests described below. |
| A3 | Own matrix multiplication and correct order | PASS | [MatrixUtils.java][matrix], `multiply`; [RobotArm2D.java][robot], `getFinalTransform` | Triple-loop multiplication computes T1 times T2. `AssignmentAuditChecks.matrices` checks both orders of a non-commutative example. |
| A4 | Fixed first joint / base | PASS | [ArmVisualizer.java][visualizer], `render`; [RobotArm2D.java][robot] | Base is mathematical (0,0); canvas centre is only its screen projection. Own FK uses no base translation. Fresh FK screenshots and source inspected. |
| A5 | Correct second-joint coordinates | PASS | [RobotArm2D.java][robot], `getJointPosition` | Equals `(a1 cos q1, a1 sin q1)`. Tested over 1,243 initial oracle poses, further GA histories, and an unequal-link JavaFX input case. |
| A6 | Correct end-effector coordinates | PASS | [RobotArm2D.java][robot], `forwardKinematics` | Matrix output agrees with independent forward trigonometry within 1e-12 in the tested ordinary-scale cases. Worked example below and original console examples executed. |
| A7 | JavaFX arm pose | PASS | [MainApp.java][main], `start`; [ArmVisualizer.java][visualizer], `drawArm`, `render` | Real JavaFX Scene captures, including [FK view](results/audit/ui/fk-workspace.png); canvas gets joint/end positions from the own FK model. |
| A8 | Forward movement | PASS | [MainApp.java][main], `animateMotion` | Actual Timeline/keyframes run in integration tests; endpoint angles and FK coordinates asserted. Reset during motion prevents later keyframes from changing the reset pose. |
| A9 | Reverse movement | PASS | [MainApp.java][main], `reverseMotion`, `animateMotion` | Integration tests restore previous q1/q2 and previous unequal-link lengths. Reverse is a one-level undo. Lengths are restored immediately; angles animate back. It is not an arbitrary motion-history player. |
| A10 | UML diagram | FAIL | No UML artifact found | README's previously checked draft claims were corrected. Produce a diagram reflecting the final FK, GA, Task and UI classes and include it in the student report. |

### Mathematical convention and independent worked check

Angles are **degrees**, converted to radians in `MatrixUtils.createTransform`. Positive rotation is counterclockwise. q1 is relative to world +X; q2 is relative to link 1. Column vectors are used. The endpoint-frame transform is:

```text
T(q,a) = [ cos(q)  -sin(q)  a cos(q) ]
         [ sin(q)   cos(q)  a sin(q) ]
         [   0       0         1     ]

T1 = T(q1,a1); T2 = T(q2,a2); Tfinal = T1 * T2
B = (a1 cos(q1), a1 sin(q1))
C = (a1 cos(q1) + a2 cos(q1+q2),
     a1 sin(q1) + a2 sin(q1+q2))
```

The direct trigonometric expression is used only as a **forward** test oracle. Production IK never uses it to solve for angles. The canvas maps mathematical Y upward by subtracting it from the screen centre.

For a1=a2=1, q1=30 degrees, q2=60 degrees, write r=sqrt(3)/2:

```text
T1 = [ r   -0.5   r   ]      T2 = [ 0.5  -r    0.5 ]
     [ 0.5  r     0.5 ]           [ r     0.5  r   ]
     [ 0    0     1   ]           [ 0     0    1   ]

(T1*T2)[0,0] = r*0.5 - 0.5*r = 0
(T1*T2)[0,1] = -r*r - 0.5*0.5 = -1
(T1*T2)[1,0] = 0.5*0.5 + r*r = 1
(T1*T2)[1,1] = -0.5*r + r*0.5 = 0
X = r*0.5 - 0.5*r + r = r = 0.8660254037844386
Y = 0.5*0.5 + r*r + 0.5 = 1.5

Tfinal = [ 0  -1   r   ]; B = (r, 0.5); C = (r, 1.5)
         [ 1   0   1.5 ]
         [ 0   0   1   ]
```

Fresh program output is X=0.8660, Y=1.5000, agreeing after display rounding: [TestMatrix output](results/audit/benchmark/part-a-testmatrix.txt), [TestRobot output](results/audit/benchmark/part-a-testrobot.txt). Those two mains have no assertions; the independent assertion suites were also run.

## Part B: inverse kinematics

| ID | Requirement | Status | Implementation file and method | Supporting evidence / remaining work |
|---|---|---|---|---|
| B1 | Own Java GA; no closed-form IK or other solver | PASS | [GeneticAlgorithm.java][ga], `solve`, `nextGeneration`, `evaluate`; [pom.xml][pom] | Source inspected; only JavaFX is a project dependency. No inverse trigonometric IK, Jacobian/descent solver, robotics library or GA library found. |
| B2 | Real-valued chromosome q1/q2 | PASS | [Chromosome.java][chromosome], record constructor, `normalized` | Immutable doubles in degrees. Gene/normalization tests cover negative angles, wrapping, multiple rotations and huge finite values. |
| B3 | Candidate positions evaluated through existing FK | PASS | [GeneticAlgorithm.java][ga], `evaluate` | Calls worker-local `RobotArm2D.setAngles`, then `forwardKinematics`; no separate production FK or IK solver. Fresh FK verifies every recorded extended-run generation. |
| B4 | Euclidean-distance minimisation | PASS | [GeneticAlgorithm.java][ga], `evaluate`, `BY_ERROR` | `Math.hypot(endX-targetX,endY-targetY)`; ascending distance wins. Logged errors equal independently recomputed distances. |
| B5 | Random initial population | PASS | [GeneticAlgorithm.java][ga], `randomChromosome`, initialization in `solve` | Both genes sampled uniformly. Seed reproducibility checks compare complete histories. Seed is stored even when initially unspecified. |
| B6 | Standard selection | PASS | [GeneticAlgorithm.java][ga], `tournamentSelect` | Tournament sampled with replacement; lowest error wins. Default tournament size 3, validated against population size. |
| B7 | Standard crossover | PASS | [GeneticAlgorithm.java][ga], `crossover` | Uniform, independently inherits each gene. Default crossover probability 0.8. Tests verify inheritance, mixed offspring, disabled crossover and immutable parents. |
| B8 | Perturbation mutation | PASS | [GeneticAlgorithm.java][ga], `mutate`; [GAConfig.java][config], `mutationMagnitude` | Per-gene Gaussian perturbation, default probability 0.2; decreasing standard deviation 20 to 0.05 degrees by 75% of budget. Tests cover cooling and angle bounds. |
| B9 | Elitism / preservation of diversity | PASS | [GeneticAlgorithm.java][ga], `nextGeneration` | Two elites copied unchanged. After 50 stagnant generations, 10% immigrants replace only non-elites. Disruptive-mutation and stagnant-run checks; every logged best error is non-increasing. |
| B10 | Object-oriented classes | PASS | [Chromosome.java][chromosome], [GAConfig.java][config], [GeneticAlgorithm.java][ga], [GenerationResult.java][generation], [GAResult.java][result], [RobotArm2D.java][robot] | Distinct model/configuration/engine/result responsibilities; immutable records support safe history transfer. No external GA framework. |
| B11 | Class to input target, run GA, output every generation's angles and FK endpoint | PASS | [InverseKinematicsRunner.java][runner], `main`; [InverseKinematicsPane.java][ik], `runGA`, `buildWorkspace` | Three CLI targets plus stdin mode executed. Per-generation q1/q2/X/Y/error printed; GUI table and CSV retain every generation. [CLI exit checks](results/audit/cli-checks.csv). |
| B12 | Three actual targets with error strictly below 0.01 | PASS | [GeneticAlgorithmDemo.java][demo], `runScenario`; [AssignmentAuditChecks.java][audit], `runTrial` | Required targets (1,1), (-0.8,1.2), (1.2,-0.6): 10 seeds each in baseline benchmark, then 100 seeds each in extended audit. All passed strict assertions with fresh FK verification. |
| B13 | Accurate convergence history | PASS | [GeneticAlgorithm.java][ga], `solve`; [GAResult.java][result] | Initial generation 0 and every completed generation recorded. Immutable history, contiguous indices, callback equality, actual FK positions and monotonic errors tested. Max 2000 breeding generations means at most 2001 rows. |
| B14 | Screenshots showing all test targets | PASS | [InverseKinematicsUiChecks.java][ui], `testPresets`, `snapshot` | Real captures: [(1,1)](results/audit/ui/ik-target-1.png), [(-0.8,1.2)](results/audit/ui/ik-target-2.png), [(1.2,-0.6)](results/audit/ui/ik-target-3.png). Visually inspected and compared with seed-42 records. Include these in the student report. |
| B15 | Explain GA parameter choice and convergence in the student report | FAIL | README and generated benchmark reports contain settings/statistics; completed student report absent | Add reasoned parameter choices, discussion of plateaus/cooling/diversity and results. Merely listing defaults or claiming universal convergence is insufficient. |
| B16 | Optional animation driven by actual GA output | PASS | [InverseKinematicsPane.java][ik], `showGeneration`, `replay`, `pauseOrResume` | Exact recorded chromosome poses drive the separate display model; no interpolation or fabricated IK poses. Replay, pause/resume, speed, scrubbing and sorted-row selection tested. |
| B17 | Explain how angles reach the visualisation | PASS as implementation evidence | [InverseKinematicsPane.java][ik], `collectLiveGenerations`, `showGeneration`; [IKSolverTask.java][task], `call` | Immutable records pass through a concurrent queue; FX thread calls `displayRobot.setAngles(record.q1(),record.q2())`, then the own FK renderer. Explain this direct Java call path in the final report. |

### Actual target results and convergence

Default parameters were used without retuning: population 200, max breeding generations 2000, crossover 0.8, mutation 0.2 per gene, tournament 3, elites 2, angles [-180,180), success error <0.01. All 300 target/seed combinations below are distinct; the earlier 30-run benchmark repeats seeds 0-9 within this larger set.

| Target, a1=a2=1 | Seeds | Successes | Final error min / mean / max | Final generation min / mean / max |
|---|---|---|---|---|
| (1,1) | 0-99 | 100/100 | 0.0014493701 / 0.0067251113 / 0.0099880905 | 0 / 11.11 / 45 |
| (-0.8,1.2) | 0-99 | 100/100 | 0.0001835249 / 0.0068686899 / 0.0099176909 | 3 / 12.42 / 31 |
| (1.2,-0.6) | 0-99 | 100/100 | 0.0006419005 / 0.0066065776 / 0.0099174179 | 0 / 11.09 / 26 |

Measured means and complete per-seed records: [extended-summary.csv](results/audit/extended-summary.csv), [extended-runs.csv](results/audit/extended-runs.csv). Another 20 generated targets with unequal link lengths also passed. Their source angles generated the targets through FK and were **never** given to the GA. All 4,270 extended-run generation rows were FK-checked and saved in [extended-generations.csv](results/audit/extended-generations.csv).

The following actual seed-42 results correspond to the three fresh GUI screenshots. Values here are rounded for reading; CSV files preserve full precision.

| Target | Generation | q1 (degrees) | q2 (degrees) | FK X | FK Y | Euclidean error |
|---|---|---|---|---|---|---|
| (1,1) | 7 | 90.179368953 | -90.563568429 | 0.996846944 | 0.993289604 | 0.007414254737 |
| (-0.8,1.2) | 20 | 80.089847342 | 87.133037629 | -0.803134111 | 1.206237833 | 0.006980917574 |
| (1.2,-0.6) | 26 | -74.490315987 | 96.303401995 | 1.195802228 | -0.592005385 | 0.009029682314 |

The tested targets typically converge early relative to the budget. Plateaus are valid retained elites, not fabricated progress. A zero-generation success means a randomly initialised candidate already met the threshold. These observations do not prove success for every reachable target, seed, link scale or narrower joint interval, and they do not establish an optimal parameter set.

## Engineering review

| Topic | Status | Implementation / evidence | Assessment and limitations |
|---|---|---|---|
| FX thread safety | PASS | [IKSolverTask.java][task], `call`; [InverseKinematicsPane.java][ik], `collectLiveGenerations`, Task callbacks | Worker owns its evaluation model; controls/display model are used on FX thread. Atomic cancellation, concurrent record queue, immutable request/results, coalesced Task progress. Background-responsiveness and reset-race tests pass. Public UI methods must be called on the FX thread. |
| Engine independence / concurrent calls | PASS | [GeneticAlgorithm.java][ga], `solve`; `AssignmentAuditChecks.concurrentSolves` | Engine has immutable configuration and per-call population, Random and FK model. Concurrent calls on one engine reproduce their sequential histories. `RobotArm2D` itself is mutable and is not a generally thread-safe shared object. |
| Finite inputs and positive lengths | PASS at application/GA entry points | [MainApp.java][main], `calculateAndDraw`; [GAConfig.java][config] constructor; [IKRunRequest.java][request] constructor; [GeneticAlgorithm.java][ga], `validateTarget` | Reject NaN/infinity, non-positive lengths, overflowing length sum, malformed rates/counts/seeds. Negative and zero-length FK UI cases also tested. Raw `RobotArm2D` setters do not validate; future callers must retain entry-point validation. |
| Reachability and tolerance | PASS | [GeneticAlgorithm.java][ga], `validateTarget`; [IKRunRequest.java][request], `reachable` | Annulus `abs(a1-a2) <= hypot(x,y) <= a1+a2`, allowing 8 ULPs for boundary roundoff, not 0.01 units. Inner/outer boundary, unreachable and GUI/engine-agreement tests pass. Narrower angle ranges may make annularly reachable targets infeasible; documented and allowed to exhaust the budget. |
| Strict convergence / termination | PASS | [GeneticAlgorithm.java][ga], `solve`; [GAResult.java][result], `Status` | Uses `<`, never `<=`. Tests include exactly-equal threshold, initial success, exhausted generation limit and interrupted/cooperative cancellation. Convergence of the completed generation is checked before cancellation; an already successful generation can legitimately finish as CONVERGED. |
| Cancellation / reset / shutdown | PASS after fix | [IKSolverTask.java][task], `requestCancellation`; [InverseKinematicsPane.java][ik], `cancelRun`, `reset`, `isCurrent`, `close`; [IKCsvExporter.java][exporter], `write` | Cancel retains completed generations; reset discards them and invalidates stale callbacks. Engine checks cancellation between complete generations, not inside each candidate evaluation. CSV now rejects a pre-interrupted worker before filesystem work. |
| Complete generation logging | PASS | [GeneticAlgorithm.java][ga], `solve`; [IKCsvExporter.java][exporter], `write`; [InverseKinematicsRunner.java][runner], `main` | In-memory history and CSV retain doubles; CLI/UI numeric text is rounded. Assess strict accuracy from actual values/CSV, not display rounding. Deliberate limit tests and long 2001-row UI test pass. |
| Chart accuracy | PASS | [InverseKinematicsPane.java][ik], `rebuildChart`; `InverseKinematicsUiChecks.testLongHistory` | Points reference actual recorded errors and a 0.01 reference line. Histories over 1000 rows are sampled for chart rendering only; table/export/replay remain complete. Non-finite distances are omitted from the chart, not replaced with invented errors. |
| Replay accuracy | PASS | [InverseKinematicsPane.java][ik], `showGeneration`; `testConvergence`, `testPlayback`, `testSortedHistory` | Every row of the default run and replay/scrub selections checked against recorded q1/q2 and fresh FK. Sorted TableView uses a separate SortedList, preserving chronological replay history. |
| CSV integrity | PASS after fix | [IKCsvExporter.java][exporter], `write`; `AssignmentAuditChecks.csvCancellation`; UI export test | Complete write precedes replacement; temporary file cleanup tested. Target/length/seed snapshots survive form edits; exported angles/errors checked at full precision. Atomic move has an explicit non-atomic filesystem fallback. A replacement that finishes before cancellation is delivered cannot be retroactively cancelled. |
| Part A regression risk | PASS for exercised cases | Core [RobotArm2D.java][robot] and [MatrixUtils.java][matrix] unchanged by this audit | Pure FK checks, negative/unequal-link UI input, reverse length restoration, reset-during-animation and invalid inputs pass. FK and IK use different display models. This audit did not rewrite Part A motion or kinematics. |
| Hardcoded/fabricated results | PASS on inspected source and executions | [Source scan](results/audit/source-scan.txt), all production classes, generated-target tests | Preset **inputs**, configuration defaults and independent test oracles are legitimate constants. No target-to-answer lookup, preloaded result CSV, hardcoded solution angles or manufactured history found in production. README result tables are documentation, not runtime data sources. |
| Maintainability | PASS with recommendations | Existing `com.robotics` package, pure GA/model and explicit worker/export classes | UI class remains large and view/controller concerns are combined. Workspace validation is duplicated between request and engine; agreement is now tested. Future modest extraction/shared validation may help, but no architectural rewrite was justified for this audit. |
| Ordinary Maven test discovery | FAIL as a standalone complete test gate | [pom.xml][pom], README; `maven-online-clean-verify.txt` | Surefire does not execute these main-based suites automatically. `clean verify` built successfully, but its success alone is not evidence that the GA/UI tests ran. All executable suites were explicitly run separately below. CI should invoke them or later wire equivalent tests into the Maven lifecycle. |
| Java 17 runtime / other OS | UNVERIFIED | Maven release 17 compilation; JavaFX 17.0.8; runtime JDK 23.0.1 | Release-17 compilation passes. An actual JDK-17 runtime execution was not performed; the default runtime used was JDK 23. Linux/macOS and other DPI/accessibility settings were not tested. |

Absolute 0.01-unit accuracy is not guaranteed for arbitrarily extreme floating-point scales. The constructor accepts finite dimensions, and the GA may honestly report non-convergence where double precision or the stochastic search cannot meet the requested absolute tolerance. No universal convergence claim is made.

## Executed checks and evidence

| Check | Actual result | Evidence |
|---|---|---|
| Initial offline clean compilation | PASS, 16 main + 3 then-existing test sources, release 17 | [maven-clean-build.txt](results/audit/maven-clean-build.txt) |
| Offline clean verify attempt | BLOCKED by uncached standard `maven-jar-plugin:3.4.1` | [maven-clean-verify.txt](results/audit/maven-clean-verify.txt). This was a dependency-cache blocker, not a Java compilation defect. |
| Final clean verify after normal plugin download | PASS, 16 main + 4 test sources, JAR built | [maven-online-clean-verify.txt](results/audit/maven-online-clean-verify.txt). No POM dependency/configuration changes were required. |
| Original `TestMatrix` and `TestRobot` mains | PASS execution; assertion-free examples | [Matrix output](results/audit/benchmark/part-a-testmatrix.txt), [robot output](results/audit/benchmark/part-a-testrobot.txt) |
| Existing GA/FK regression suite | PASS, 4,154 assertions | [ga-checks.txt](results/audit/benchmark/ga-checks.txt) |
| Existing benchmark and required 10 seeds per target | PASS, 2,728 assertions, 58 checks, 30/30 required runs | [Benchmark report](results/audit/benchmark/test-report.md), [all attempts](results/audit/benchmark/runs.csv), [all histories](results/audit/benchmark/generations.csv) |
| New independent / extended audit checks | PASS, 58,514 assertions, 325 checks; 300/300 required seed runs and 20/20 generated targets | [Audit report](results/audit/audit-test-report.md), [check outcomes](results/audit/audit-checks.csv) |
| Updated JavaFX integration suite | PASS, 957 assertions, 14 groups | [UI report](results/audit/ui/ui-test-report.md), [invocation log](results/audit/ui-invocation.txt), [layout measurements](results/audit/ui/ui-layout-results.csv) |
| Real `MainApp.main` lifecycle in separate process | PASS, 3 assertions | [launch-smoke.txt](results/audit/ui/launch-smoke.txt) |
| Console argument and stdin entry points | PASS, 3 reachable targets, invalid input, unreachable target, stdin | [cli-checks.csv](results/audit/cli-checks.csv); `cli-target1.txt` through `cli-target3.txt`, `cli-invalid.txt`, `cli-unreachable.txt`, `cli-interactive.txt` in the same directory |
| Diff whitespace check for source/document changes | PASS | `git diff --check` returned exit 0. Existing raw console examples intentionally retain their own matrix-print formatting. |

The JavaFX environment **was able to execute** real stages, Scenes, controls, Tasks and Timelines. Both tabs were captured and layout-checked at outer window sizes 1280x720, 1366x768, 1440x900 and 1024x768; all three target screenshots above were newly captured and inspected. Tests operate controls programmatically and capture the actual JavaFX Scene. They do **not** constitute manual OS mouse/keyboard testing, native FileChooser interaction or exhaustive pixel-level verification.

Maven emitted non-fatal JavaFX effective-model warnings; its final process exited 0 and built the JAR. The temporary missing-plugin blocker was resolved. The earlier offline failure remains in the evidence rather than being erased.

### Verified defects fixed

1. **CSV cancellation before first filesystem operation.** A pre-interrupted export reached `Files.createTempFile` before checking cancellation. On the installed JDK this reproduced an `InternalError` during lazy temporary-name random initialization. [Failing reproduction](results/audit/csv-cancellation-before-fix.txt) and [checks completed before that failure](results/audit/audit-before-fix-checks.csv) are retained. An early interruption check in `IKCsvExporter.write` now throws `InterruptedIOException` before filesystem work. The regression verifies that an existing destination remains untouched and no temporary export file remains.
2. **Overstated screenshot evidence on failed UI runs.** The old test-report footer unconditionally claimed all resolution images were captured. It now lists only successful PNG writes from the current invocation; lack of a PNG writer is an error. The updated test also saves each actual preset-target result.
3. **Incorrect documentation claims.** README marked a UML draft and Part A report draft as present, although neither artifact could be found. Those checkboxes are now unselected and explicitly state absence.

No FK/GA mathematical defect was reproduced in the executed cases. No solver, parameter retuning or kinematics/animation rewrite was introduced. The production fix is confined to CSV cancellation; additional changes are tests, evidence and documentation.

## Submission requirements and remaining work

| Required submission item | Status | Evidence / action |
|---|---|---|
| Java source and runnable application | PASS as local artifacts | Sources compile and application lifecycle passes. Deliver the project with its launch instructions and dependencies. |
| UML diagram in report | FAIL | No UML source/image/document found in the reviewed project or supplied parent docs. Draw and review it against the final classes. |
| Completed assignment report | FAIL | README and generated test/audit reports are supporting engineering evidence, not the complete student assignment report. |
| Report's manual FK matrices, multiplication and one worked comparison | FAIL in submission report | Verified calculation and program comparison are provided above for inclusion; no completed report containing them was found. |
| Report's chromosome, fitness, operators and parameter values | FAIL in submission report | Implementation and README provide the facts. Explain the choices and cite measured convergence, including limits/plateaus and any failed attempts. |
| Per-target q1/q2, FK X/Y and final error | PASS as evidence | Full-precision CSV, seed-42 table and actual target screenshots above. Include these in the final report. |
| Output screenshots for all three targets | PASS as artifacts | Three fresh inspected captures exist; embed legible versions in the student report. |
| Demo video | FAIL | No demo video was found. Record inputs, forward/reverse FK, GA execution, per-generation evidence and the three actual successful target results. |
| Actual PutraBlast submission / acceptance | UNVERIFIED | No submission receipt or course-platform access was provided; GitHub publication is not proof of PutraBlast submission. |

Priority: complete the UML and student report, include the verified worked example and all three target outputs, record the demo, then confirm the required source/report/video upload. Retain honest `MAX_GENERATIONS`/`CANCELLED` reporting during the demonstration; never edit an unsuccessful result into a successful one.

## Reproduction

From the Maven project directory, using the installed Windows runtime/cache:

```powershell
mvn -B "-Dmaven.repo.local=C:\Users\abina\.m2\repository" clean verify
java -Xmx512m -cp "target/test-classes;target/classes" com.robotics.ga.GeneticAlgorithmDemo docs/results/audit/benchmark
java -Xmx512m -cp "target/test-classes;target/classes" com.robotics.service.AssignmentAuditChecks docs/results/audit
powershell -NoProfile -ExecutionPolicy Bypass -File .\run-ui-tests.ps1 -Offline -MavenLocalRepository C:\Users\abina\.m2\repository -ResultsDirectory docs/results/audit/ui
```

The first command may use `-o` once all existing plugins/dependencies are cached. Other computers should use their own Maven cache path. On macOS/Linux use a colon classpath separator and the platform's JavaFX runtime; the supplied PowerShell UI launcher is Windows-specific. Reproduction of numeric seeded runs does not depend on prior CSV/screenshot files.

[main]: ../src/main/java/com/robotics/app/MainApp.java
[matrix]: ../src/main/java/com/robotics/kinematics/MatrixUtils.java
[robot]: ../src/main/java/com/robotics/kinematics/RobotArm2D.java
[visualizer]: ../src/main/java/com/robotics/ui/ArmVisualizer.java
[ga]: ../src/main/java/com/robotics/ga/GeneticAlgorithm.java
[chromosome]: ../src/main/java/com/robotics/ga/Chromosome.java
[config]: ../src/main/java/com/robotics/ga/GAConfig.java
[generation]: ../src/main/java/com/robotics/ga/GenerationResult.java
[result]: ../src/main/java/com/robotics/ga/GAResult.java
[runner]: ../src/main/java/com/robotics/service/InverseKinematicsRunner.java
[ik]: ../src/main/java/com/robotics/ui/InverseKinematicsPane.java
[task]: ../src/main/java/com/robotics/service/IKSolverTask.java
[request]: ../src/main/java/com/robotics/service/IKRunRequest.java
[exporter]: ../src/main/java/com/robotics/util/IKCsvExporter.java
[pom]: ../pom.xml
[demo]: ../src/test/java/com/robotics/ga/GeneticAlgorithmDemo.java
[audit]: ../src/test/java/com/robotics/service/AssignmentAuditChecks.java
[ui]: ../src/test/java/com/robotics/ui/InverseKinematicsUiChecks.java
