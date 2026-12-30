# Measured required-target results

Generated from existing Java test CSV files; no new solver run or invented result is used.
Seed 42 is selected because it is the GUI default and matches the three existing audit screenshots, not because it is the best seed.

| Target X | Target Y | Seed | q1 (degrees) | q2 (degrees) | FK X | FK Y | Error | Final generation | Status |
|---|---|---|---|---|---|---|---|---|---|
| 1.0 | 1.0 | 42 | 90.1793689525 | -90.5635684293 | 0.996846944228 | 0.99328960414 | 0.00741425473662 | 7 | CONVERGED |
| -0.8 | 1.2 | 42 | 80.0898473419 | 87.1330376286 | -0.803134110691 | 1.20623783299 | 0.00698091757432 | 20 | CONVERGED |
| 1.2 | -0.6 | 42 | -74.4903159868 | 96.3034019953 | 1.19580222757 | -0.592005384978 | 0.00902968231404 | 26 | CONVERGED |

Displayed digits are rounded; CSV stores original full-precision values.

| Target | Runs / successes | Error min / mean / max | Generation min / median / mean / max | Initial-population successes |
|---|---|---|---|---|
| (1.0, 1.0) | 100 / 100 | 0.001449370145 / 0.006725111307 / 0.009988090461 | 0 / 10 / 11.11 / 45 | 1 |
| (-0.8, 1.2) | 100 / 100 | 0.0001835248721 / 0.006868689918 / 0.009917690916 | 3 / 11 / 12.42 / 31 | 0 |
| (1.2, -0.6) | 100 / 100 | 0.000641900514 / 0.006606577608 / 0.009917417937 | 0 / 11 / 11.09 / 26 | 1 |

The 100 seeds per target are 0-99, each once. The older 10-seed benchmark is a subset of this seed range, not another 30 distinct cases.
All histories are contiguous, non-increasing and equal their Java FK-verified errors. Twenty further generated unequal-link targets also passed.

Existing audit: 58,514 extra assertions; 957 JavaFX assertions; 3 application-startup assertions. See the original reports for scope and prior failures.

## Data and evidence

- [Selected final results](required-target-results.csv)
- [Selected complete generation histories](selected-generation-histories.csv)
- [100-seed summary](required-target-summary.csv)
- [Selected history analysis](selected-history-analysis.csv)
- [All 320 final runs](../results/audit/extended-runs.csv)
- [All 4,270 recorded generations](../results/audit/extended-generations.csv)
- [Original 10-seed benchmark](../results/audit/benchmark/test-report.md)
- [Java audit checks](../results/audit/audit-test-report.md)
- [JavaFX report](../results/audit/ui/ui-test-report.md)
