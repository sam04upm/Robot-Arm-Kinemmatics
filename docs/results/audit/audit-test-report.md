# Additional assignment audit tests

Outcome: **PASS**; 58514 assertions, 325 checks, 0 failed checks.

The three required targets use seeds 0-99 once each. Twenty further targets are generated from FK poses with unequal links; those source angles are never passed to the GA. Every recorded generation is recomputed with a fresh RobotArm2D and checked against independent forward trigonometry. No inverse equations or other solvers are used.

Full outcomes: [audit-checks.csv](audit-checks.csv), [extended-runs.csv](extended-runs.csv), [extended-summary.csv](extended-summary.csv), [extended-generations.csv](extended-generations.csv).
