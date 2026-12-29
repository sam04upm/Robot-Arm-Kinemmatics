# JavaFX integration test report

Outcome: **PASS**. 864 assertions; 0 failed groups. Java 23.0.1.

- PASS: Two tabs and original Part A calculate/reverse/reset
- PASS: IK convergence, complete table and threshold chart
- PASS: Recorded-pose replay, pause/resume, speed and scrubbing
- PASS: Sorting history preserves replay order
- PASS: Full-precision CSV export and original target snapshot
- PASS: Responsive background search and retained cancellation history
- PASS: Reset invalidates a running worker and permits a fresh run
- PASS: Unreachable outer/inner targets are distinct from invalid input
- PASS: Generation limit reports non-convergence
- PASS: Long histories retain every row while chart sampling preserves actual data
- PASS: Blank seed reports the actual generated seed
- PASS: Reachable boundary and unequal lengths
- PASS: Laptop resolutions, scalable plots and accessible scroll panels
- PASS: Three functional IK presets and configuration tooltips

Tests ran on the JavaFX application thread with the real MainApp, controls, Task workers and timelines. Each displayed pose was checked against a recorded chromosome and the existing FK model. The engine regression benchmark is reported separately in test-report.md.

Screenshots: [IK workspace](ik-workspace.png), [FK workspace](fk-workspace.png). Both tabs also captured at 1280x720, 1366x768, 1440x900 and 1024x768 in studio-*.png.
