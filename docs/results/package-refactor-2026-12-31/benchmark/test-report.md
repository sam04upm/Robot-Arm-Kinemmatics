# Genetic Algorithm test report

Generated: 2026-12-31T01:40:38.014259200+08:00[Asia/Kuala_Lumpur]. Java 23.0.1.

Outcome: **PASS**; 58 named checks, 0 failed checks, 2728 benchmark assertions. The separate regression suite count is in [ga-checks.txt](ga-checks.txt).

## Method and parameters

Each required target uses a1=a2=1 and seeds 0-9 exactly once, without retries or discarded attempts. Success requires CONVERGED and a freshly FK-verified error strictly below 0.01. Every generation is also checked for normalized angles, contiguous numbering, matching FK coordinates/error and non-increasing best error.

Defaults: population 200; 2000 generations after generation 0; crossover 0.8; mutation 0.2 per gene; tournament 3; elites 2; angles [-180,180); Gaussian mutation 20 to 0.05 degrees, cooled by 75% of the budget. After 50 stagnant generations, 10% random immigrants restore diversity. No tuning was applied. The deliberate generation-limit test uses population 2, tournament 1, elite 1 and a one-generation budget.

## Required target success rates

| Target | Successes | Rate | Verified error min / mean / max | Generations min / mean / max |
|---|---|---|---|---|
| (1.0, 1.0) | 10/10 | 100.0% | 0.0030580167 / 0.0068035458 / 0.0099399087 | 5 / 16.2 / 39 |
| (-0.8, 1.2) | 10/10 | 100.0% | 0.0018523313 / 0.0067890166 / 0.0095062388 | 4 / 14.7 / 24 |
| (1.2, -0.6) | 10/10 | 100.0% | 0.0010755142 / 0.0055011093 / 0.0076326326 | 3 / 9.5 / 15 |

These are measured rates for this finite seed sample, not a guarantee for all seeds. Full-precision results are retained in the CSV files.

## Per-seed final results

| Target | Seed | Status | Final generation | FK-verified error |
|---|---|---|---|---|
| (1.0, 1.0) | 0 | CONVERGED | 5 | 0.0032568627 |
| (1.0, 1.0) | 1 | CONVERGED | 17 | 0.0030580167 |
| (1.0, 1.0) | 2 | CONVERGED | 19 | 0.0097796116 |
| (1.0, 1.0) | 3 | CONVERGED | 9 | 0.0066689428 |
| (1.0, 1.0) | 4 | CONVERGED | 13 | 0.0089675420 |
| (1.0, 1.0) | 5 | CONVERGED | 39 | 0.0085490566 |
| (1.0, 1.0) | 6 | CONVERGED | 18 | 0.0066061568 |
| (1.0, 1.0) | 7 | CONVERGED | 16 | 0.0036588056 |
| (1.0, 1.0) | 8 | CONVERGED | 14 | 0.0099399087 |
| (1.0, 1.0) | 9 | CONVERGED | 12 | 0.0075505546 |
| (-0.8, 1.2) | 0 | CONVERGED | 14 | 0.0018523313 |
| (-0.8, 1.2) | 1 | CONVERGED | 4 | 0.0065316426 |
| (-0.8, 1.2) | 2 | CONVERGED | 9 | 0.0093302776 |
| (-0.8, 1.2) | 3 | CONVERGED | 24 | 0.0041245343 |
| (-0.8, 1.2) | 4 | CONVERGED | 18 | 0.0094989854 |
| (-0.8, 1.2) | 5 | CONVERGED | 23 | 0.0069862984 |
| (-0.8, 1.2) | 6 | CONVERGED | 17 | 0.0072800345 |
| (-0.8, 1.2) | 7 | CONVERGED | 19 | 0.0088620313 |
| (-0.8, 1.2) | 8 | CONVERGED | 11 | 0.0095062388 |
| (-0.8, 1.2) | 9 | CONVERGED | 8 | 0.0039177918 |
| (1.2, -0.6) | 0 | CONVERGED | 6 | 0.0010755142 |
| (1.2, -0.6) | 1 | CONVERGED | 3 | 0.0047682287 |
| (1.2, -0.6) | 2 | CONVERGED | 7 | 0.0066630092 |
| (1.2, -0.6) | 3 | CONVERGED | 9 | 0.0060202809 |
| (1.2, -0.6) | 4 | CONVERGED | 12 | 0.0069221291 |
| (1.2, -0.6) | 5 | CONVERGED | 7 | 0.0037540147 |
| (1.2, -0.6) | 6 | CONVERGED | 15 | 0.0066699575 |
| (1.2, -0.6) | 7 | CONVERGED | 9 | 0.0060615548 |
| (1.2, -0.6) | 8 | CONVERGED | 15 | 0.0054437716 |
| (1.2, -0.6) | 9 | CONVERGED | 12 | 0.0076326326 |

## Edge cases

| Case | a1 / a2 | Target | Actual status | Final generation | Verified error | Test |
|---|---|---|---|---|---|---|
| outer_boundary | 1.0 / 1.0 | (2.0, 0.0) | CONVERGED | 6 | 0.007579699778071996 | PASS |
| unequal_lengths | 1.5 / 0.75 | (0.9, 0.8) | CONVERGED | 7 | 0.009519269840880296 | PASS |
| inner_boundary | 2.0 / 1.0 | (1.0, 0.0) | CONVERGED | 2 | 0.0071541987293870435 | PASS |
| folded_origin | 1.0 / 1.0 | (0.0, 0.0) | CONVERGED | 0 | 0.0019141968064844517 | PASS |
| unreachable_outer | 1.0 / 1.0 | (2.5, 0.0) | REJECTED | N/A | N/A | PASS |
| unreachable_inner | 2.0 / 1.0 | (0.5, 0.0) | REJECTED | N/A | N/A | PASS |
| generation_limit | 1.0 / 1.0 | (1.0, 1.0) | MAX_GENERATIONS | 1 | 0.8060297225152346 | PASS |

Expected rejection and deliberate exhaustion are passing tests only when their expected outcomes occur. Invalid-input and boundary-tolerance checks are recorded in [checks.csv](checks.csv). The original TestMatrix and TestRobot mains were executed; their output is saved separately. They contain no assertions, so explicit matrix assertions and the existing FK regression checks were also run.

## Failures

No failed checks were observed.

## Evidence and reproduction

- [runs.csv](runs.csv): every attempt, final angles, original/FK-verified positions and errors, status and parameters.
- [generations.csv](generations.csv): every emitted generation, including independent FK checks.
- [required-summary.csv](required-summary.csv): success rates and error/generation statistics.
- [configuration.csv](configuration.csv): environment, seeds and mutation settings.
- [checks.csv](checks.csv): assertion groups and failures.
- [console-demo.txt](console-demo.txt): full console demonstration.
- [part-a-testmatrix.txt](part-a-testmatrix.txt), [part-a-testrobot.txt](part-a-testrobot.txt), [ga-checks.txt](ga-checks.txt): original/regression output.

From the Maven project directory on Windows:

```powershell
.\run-ga-tests.ps1
```

Or compile and run directly:

```powershell
mvn test-compile
java -Xmx512m -cp "target/test-classes;target/classes" com.robotics.ga.GeneticAlgorithmDemo docs/results
```

The standalone suite exits nonzero after saving evidence if any check fails. Maven Surefire does not automatically discover these dependency-free main-based checks. Use a colon classpath separator on macOS/Linux. Part A's FK calculations and original controls/animation logic are preserved.
