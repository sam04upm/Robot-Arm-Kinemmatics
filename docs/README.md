# SCARA Kinematics Studio: technical documentation

Documentation organization updated **31 December 2026**. Descriptions and source diagrams reflect the package refactor; the existing numerical analysis retains the 29-30 December audit evidence. Fresh refactor verification is recorded in the [package-refactor report](results/package-refactor-2026-12-31/refactor-report.md). Documentation tools do not implement another solver or generate synthetic run data.

## Reading order

| Chapter / artifact | Contents |
|---|---|
| [System architecture and UML](ARCHITECTURE.md) | Class responsibilities, real attributes/methods/visibility, relationships and multiplicities, model/thread ownership, task/replay/export lifecycle. |
| [Forward kinematics](FORWARD_KINEMATICS.md) | Degree and frame conventions, homogeneous matrices, every multiplication entry for the 30/60-degree example, comparison with executed program output. |
| [Genetic Algorithm](GENETIC_ALGORITHM.md) | Real-valued chromosome, Euclidean objective, all genetic operators, mutation schedule, final parameter table and rationale, validation and termination. |
| [Measured results and convergence](RESULTS_AND_CONVERGENCE.md) | All required targets, 100-seed statistics, actual history plots, boundary/failure cases, test outcomes and limits. |
| [Generated result tables](generated/RESULTS.md) | Automatically derived target results and statistics, with full-precision CSV links. |
| [Screenshots and demo](SCREENSHOTS_AND_DEMO.md) | Existing captured evidence, remaining manual checks and a proposed, unrecorded video storyboard. |
| [Assignment compliance audit](ASSIGNMENT_COMPLIANCE.md) | Requirement-by-requirement audit, supporting tests, verified defect/fix and historical submission gaps. A dated notice distinguishes this later documentation. |
| [Documentation regeneration](tools/README.md) | Source-inventory extraction, result processing, PlantUML rendering and verification commands. |

## Diagram files

All editable diagrams are PlantUML; SVG copies are provided for viewing and printing.

| Diagram | Editable source | Rendered version |
|---|---|---|
| Full production UML | [classes.puml](diagrams/classes.puml) | [classes.svg](diagrams/classes.svg) |
| Core FK and GA | [core-classes.puml](diagrams/core-classes.puml) | [core-classes.svg](diagrams/core-classes.svg) |
| JavaFX integration | [ui-classes.puml](diagrams/ui-classes.puml) | [ui-classes.svg](diagrams/ui-classes.svg) |
| Test/support classes | [test-classes.puml](diagrams/test-classes.puml) | [test-classes.svg](diagrams/test-classes.svg) |
| Class relationship overview | [class-overview.puml](diagrams/class-overview.puml) | [class-overview.svg](diagrams/class-overview.svg) |
| Runtime system architecture | [system-architecture.puml](diagrams/system-architecture.puml) | [system-architecture.svg](diagrams/system-architecture.svg) |
| GA flow and all termination outcomes | [ga-flow.puml](diagrams/ga-flow.puml) | [ga-flow.svg](diagrams/ga-flow.svg) |

The full UML is deliberately detailed; use the overview and split views for presentation. Exact parameter names and declaration metadata are in [source-members.csv](generated/source-members.csv).

## Measured data and provenance

- [Selected final target results](generated/required-target-results.csv): three actual seed-42 runs, chosen to match GUI defaults and screenshots.
- [Selected complete histories](generated/selected-generation-histories.csv): 56 records, including generation 0.
- [Required-target statistics](generated/required-target-summary.csv) and [selected-history analysis](generated/selected-history-analysis.csv): calculated from recorded CSV, with no solver reruns or retries.
- [All extended final runs](results/audit/extended-runs.csv): 300 required-target attempts and 20 additional unequal-link attempts.
- [All extended histories](results/audit/extended-generations.csv): 4,270 generation records with independently verified errors.
- [Original benchmark report](results/audit/benchmark/test-report.md), [extended audit report](results/audit/audit-test-report.md), [JavaFX report](results/audit/ui/ui-test-report.md) and [launch smoke test](results/audit/ui/launch-smoke.txt).
- [Source SHA-256 manifest](generated/source-manifest.csv), [evidence SHA-256 manifest](generated/evidence-manifest.csv), and [test environment metadata](results/audit/audit-metadata.json).
- [Documentation verification output](generated/documentation-verification.txt) and [documentation-stage Maven build](generated/maven-verify.txt).

## How to interpret the evidence

**Measured:** recorded chromosome angles, FK coordinates/errors, generations, seed success counts, Java assertion outcomes and existing JavaFX captures. The observed required-target success rate is 300/300 for seeds 0-99 per target, not a guarantee over arbitrary targets or seeds.

**Derived from measured data:** result summaries, percentages, medians and plots. Full-precision raw data remains linked and unchanged.

**Theoretical or source explanation:** matrix derivations, fitness definition, operator behavior and technical parameter justifications. No claim is made that the defaults were empirically optimal or that late-stage mutation/diversity mechanisms caused the short observed searches to converge.

**Planned or unverified:** native file-chooser interaction, OS-level mouse/keyboard testing, the demo storyboard's future recording and final university submission. Existing screenshots are identified individually; a screenshot or video is never claimed merely because a checklist describes it.

This set supplies technical report material and UML. The team still needs to review assignment formatting, select evidence, record the demo and perform the required submission. The root [README](../README.md) gives setup, application use and explicit test commands.
