# Screenshot checklist and demo storyboard

## Existing captured evidence

These files were actually captured by the JavaFX audit checks. They are JavaFX `Scene` snapshots, not photographs or OS-level desktop screenshots. The [test report](results/audit/ui/ui-test-report.md) lists successful captures and [layout CSV](results/audit/ui/ui-layout-results.csv) records dimensions. The four laptop values below are requested **window** sizes; scene sizes differ because of window decorations and display scaling.

| Checklist | Actual file(s) | What the evidence supports |
|---|---|---|
| [x] FK workspace | [fk-workspace.png](results/audit/ui/fk-workspace.png) | Actual FK tab with the Cartesian arm drawing. Calculation/reverse/reset are also checked by assertions; a still image alone does not prove motion. |
| [x] IK target (1.0,1.0), seed 42 | [ik-target-1.png](results/audit/ui/ik-target-1.png) | Actual result pose, target, metrics, history and chart. Final generation 7, error about 0.00741425. |
| [x] IK target (-0.8,1.2), seed 42 | [ik-target-2.png](results/audit/ui/ik-target-2.png) | Actual result, generation 20, error about 0.00698092. |
| [x] IK target (1.2,-0.6), seed 42 | [ik-target-3.png](results/audit/ui/ik-target-3.png) | Actual result, generation 26, error about 0.00902968. |
| [x] Additional IK workspace capture | [ik-workspace.png](results/audit/ui/ik-workspace.png) | An additional captured UI state; do not assume it is one of the final seed-42 target states without inspecting it. |
| [x] 1280x720 | [FK](results/audit/ui/studio-fk-1280x720.png), [IK](results/audit/ui/studio-ik-1280x720.png) | Both tabs at the tested window size. |
| [x] 1366x768 | [FK](results/audit/ui/studio-fk-1366x768.png), [IK](results/audit/ui/studio-ik-1366x768.png) | Both tabs at the tested window size. |
| [x] 1440x900 | [FK](results/audit/ui/studio-fk-1440x900.png), [IK](results/audit/ui/studio-ik-1440x900.png) | Both tabs at the tested window size. |
| [x] 1024x768 | [FK](results/audit/ui/studio-fk-1024x768.png), [IK](results/audit/ui/studio-ik-1024x768.png) | Both tabs at the tested window size, with scrolling where required. |

There are 13 files in this list. Generated UML and convergence plots are diagrams, not application screenshots. No new application screenshot was captured by the documentation-generation script.

## Remaining manual capture checklist

- [ ] Capture invalid-length, unreachable-target, cancellation and generation-limit messages for the final submission if those images are desired. Their behaviors have automated assertions; dedicated screenshots are not claimed here.
- [ ] Use the native Export CSV file chooser, save a file, and open it to inspect header, first/last rows and full precision. Programmatic export is tested; native dialog interaction has not been tested.
- [ ] Check keyboard navigation, focus indication, tooltips and readable text on the submission machine using actual mouse/keyboard input.
- [ ] Record forward/reverse motion and replay/pause/resume as video; still images cannot demonstrate animation timing.
- [ ] Record and review a narrated demo. No completed demo video exists in this documentation set.

Keep target, seed, lengths and configuration visible in a result capture. Use full-precision CSV for marking calculations; labels in the UI are rounded. Preserve the original capture and identify any crop in the final report. Do not replace measured endpoint coordinates with target coordinates in captions.

## Proposed demo storyboard (not yet recorded)

Times are an editing plan, not measured application timings. Use the actual UI and current code; wait for each run's explicit status. The small default searches may finish too quickly for live progress to be visible, so use recorded replay to explain the generations.

| Approximate segment | Action and inputs | What to show / explain |
|---|---|---|
| 00:00-00:15 | Launch SCARA Kinematics Studio; show both tabs. | JavaFX desktop application; source uses custom Java FK and GA. Identify degrees and common workspace units. |
| 00:15-00:45 | FK: lengths 1,1; angles 30,60; Calculate. Then set 90,0 and Calculate. | First pose matches the worked matrix example `(0.8660,1.5000)`; second pose shows forward animation. Values are program outputs. |
| 00:45-01:00 | Press Reverse Motion, then Reset. | Reverse returns to the preceding stored pose; reset restores lengths 1,1 and angles 0,0. Explain one-level reverse. |
| 01:00-01:30 | IK: defaults, lengths 1,1, seed 42, preset (1,1), Run GA. | Target and annulus, final error below 0.01, generation 7 for the recorded source/configuration, history and threshold chart. Use actual displayed outcome if environment differs. |
| 01:30-02:00 | Set replay speed to 0.25x; Replay, Pause, Resume, scrub to a generation, select a table row. | Visible poses come from recorded chromosomes. Final metrics stay final while replay shows earlier records. No interpolated IK solution is asserted. |
| 02:00-02:35 | Reset as needed; run presets (-0.8,1.2) and (1.2,-0.6), seed 42. | Show actual endpoint/error and status for each; recorded final generations are 20 and 26. Link captions to exported data. |
| 02:35-02:55 | Reset; lengths 1,1, target (2.5,0); Run. Then set length 0. | Distinguish unreachable workspace from invalid positive-length input. Neither produces a successful GA result. |
| 02:55-03:15 | Reset; population 3, generation limit 0, seed 1, target (1,1); Run. | Show generation-limit failure rather than success. This GUI configuration is covered by the integration test. |
| 03:15-03:40 | Optional cancellation: Reset; lengths 1,000,000 each; target (1,000,000,1,000,000); population 10,000; generation limit 100,000; seed 42; Run then Cancel promptly. | Show responsive controls and retained partial generations. Huge length scale with absolute 0.01 tolerance makes a longer demonstration likely, but stochastic timing is not guaranteed. If already converged, report it and do not label it cancelled. |
| 03:40-04:00 | Reset; rerun a normal successful preset; Export CSV via chooser. | Show actual exported rows and matching final metrics. This native-dialog step remains a manual validation task. |
| 04:00-04:20 | Show source diagrams and repeated-seed result table. | Measured 100/100 success per required target; state tested seeds 0-99, strict error condition and finite-sample limit. End with actual final status, not a fabricated guarantee. |

For a shorter submission video, omit the optional cancellation scene and condense target runs. No soundtrack or other music is required. The storyboard does not assert that any listed future manual capture has already been completed.
