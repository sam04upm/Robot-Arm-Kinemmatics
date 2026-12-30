"""Generate documentation artifacts from parsed Java declarations and existing Java test evidence.

This tool does not implement FK, IK, or a GA. It never manufactures run results.
Run SourceInventory.java first, then run this file from the Maven project root.
"""
from collections import defaultdict
from pathlib import Path
import csv
import hashlib
import json
import statistics
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
DOCS = ROOT / "docs"
GENERATED = DOCS / "generated"
DIAGRAMS = DOCS / "diagrams"
AUDIT = DOCS / "results" / "audit"
for directory in (GENERATED, DIAGRAMS):
    directory.mkdir(parents=True, exist_ok=True)


def read_csv(path):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def write_csv(path, rows, fields):
    with path.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)


members = read_csv(GENERATED / "source-members.csv")
types = {row["class"]: row for row in members if row["kind"] in {"class", "record", "enum", "interface"}}
by_type = defaultdict(list)
for row in members:
    by_type[row["class"]].append(row)


def parameter_types(text):
    parts, current, depth = [], "", 0
    for char in text:
        if char in "<([":
            depth += 1
        if char in ">)]":
            depth -= 1
        if char == "," and depth == 0:
            parts.append(current.strip())
            current = ""
        else:
            current += char
    if current.strip():
        parts.append(current.strip())
    return ", ".join(part.rsplit(" ", 1)[0].removeprefix("final ") for part in parts)


UML_HEADER = """@startuml
!pragma layout smetana
skinparam backgroundColor #FFFFFF
skinparam shadowing false
skinparam classAttributeIconSize 0
skinparam classFontSize 13
skinparam classAttributeFontSize 11
skinparam classBackgroundColor #F1F7FB
skinparam classBorderColor #31506B
skinparam ArrowColor #31506B
skinparam packageStyle rectangle
hide empty members
"""

RELATIONS = [
    ('GeneticAlgorithm --> "1" GAConfig : config', {"GeneticAlgorithm", "GAConfig"}),
    ('GeneticAlgorithm ..> RobotArm2D : creates local evaluationArm', {"GeneticAlgorithm", "RobotArm2D"}),
    ('GeneticAlgorithm ..> GeneticAlgorithm_Candidate : creates / sorts local populations', {"GeneticAlgorithm", "GeneticAlgorithm.Candidate"}),
    ('GeneticAlgorithm ..> GAResult : returns', {"GeneticAlgorithm", "GAResult"}),
    ('GeneticAlgorithm_Candidate --> "1" Chromosome : chromosome', {"GeneticAlgorithm.Candidate", "Chromosome"}),
    ('GeneticAlgorithm ..> GenerationResult : creates one per completed generation', {"GeneticAlgorithm", "GenerationResult"}),
    ('GAResult --> "1..*" GenerationResult : immutable history', {"GAResult", "GenerationResult"}),
    ('GAResult --> "1" GAResult_Status : status', {"GAResult", "GAResult.Status"}),
    ('GenerationResult ..> Chromosome : chromosome() creates a value', {"GenerationResult", "Chromosome"}),
    ('RobotArm2D ..> MatrixUtils : createTransform / multiply', {"RobotArm2D", "MatrixUtils"}),
    ('IKRunRequest --> "1" GAConfig : config', {"IKRunRequest", "GAConfig"}),
    ('MainApp *-- "1" RobotArm2D : robot (FK)', {"MainApp", "RobotArm2D"}),
    ('MainApp *-- "1" ArmVisualizer : visualizer (FK)', {"MainApp", "ArmVisualizer"}),
    ('MainApp *-- "1" InverseKinematicsPane : inverseKinematicsPane', {"MainApp", "InverseKinematicsPane"}),
    ('InverseKinematicsPane *-- "1" RobotArm2D : displayRobot (IK)', {"InverseKinematicsPane", "RobotArm2D"}),
    ('InverseKinematicsPane *-- "1" ArmVisualizer : visualizer (IK)', {"InverseKinematicsPane", "ArmVisualizer"}),
    ('InverseKinematicsPane --> "0..1" IKSolverTask : activeTask', {"InverseKinematicsPane", "IKSolverTask"}),
    ('InverseKinematicsPane --> "0..1" GAResult : lastResult', {"InverseKinematicsPane", "GAResult"}),
    ('InverseKinematicsPane --> "0..1" IKRunRequest : currentRequest', {"InverseKinematicsPane", "IKRunRequest"}),
    ('InverseKinematicsPane --> "1" IKRunRequest : previewRequest', {"InverseKinematicsPane", "IKRunRequest"}),
    ('InverseKinematicsPane --> "0..*" GenerationResult : history', {"InverseKinematicsPane", "GenerationResult"}),
    ('InverseKinematicsPane ..> IKCsvExporter : background export task', {"InverseKinematicsPane", "IKCsvExporter"}),
    ('IKSolverTask --> "1" IKRunRequest : request', {"IKSolverTask", "IKRunRequest"}),
    ('IKSolverTask --> "0..*" GenerationResult : pending queue', {"IKSolverTask", "GenerationResult"}),
    ('IKSolverTask ..> GeneticAlgorithm : constructs in call()', {"IKSolverTask", "GeneticAlgorithm"}),
    ('ArmVisualizer ..> RobotArm2D : reads supplied model FK', {"ArmVisualizer", "RobotArm2D"}),
    ('IKCsvExporter ..> IKRunRequest : write argument', {"IKCsvExporter", "IKRunRequest"}),
    ('IKCsvExporter ..> GAResult : write argument', {"IKCsvExporter", "GAResult"}),
    ('InverseKinematicsRunner ..> GeneticAlgorithm : constructs / solve', {"InverseKinematicsRunner", "GeneticAlgorithm"}),
    ('InverseKinematicsRunner ..> GAConfig : defaults / withSeed', {"InverseKinematicsRunner", "GAConfig"}),
    ('TestMatrix ..> MatrixUtils : main', {"TestMatrix", "MatrixUtils"}),
    ('TestRobot ..> RobotArm2D : main', {"TestRobot", "RobotArm2D"}),
]


def render_class(row, detail=True):
    name = row["class"]
    alias = name.replace(".", "_")
    keyword = row["kind"] if row["kind"] in {"interface", "enum"} else "class"
    stereotype = row["kind"] if row["kind"] == "record" else ""
    if row["visibility"] == "-":
        stereotype = "private " + stereotype
    if "final" in row["modifiers"] and row["kind"] != "record":
        stereotype += " final"
    result = [f'{keyword} "{name}" as {alias}' + (f' <<{stereotype.strip()}>>' if stereotype.strip() else "") + " {"]
    if detail:
        for member in by_type[name]:
            kind = member["kind"]
            if kind not in {"field", "enum_value", "method", "constructor"}:
                continue
            modifiers = member["modifiers"].split()
            prefix = member["visibility"] + " "
            if "static" in modifiers and kind != "enum_value":
                prefix += "{static} "
            if kind == "enum_value":
                result.append("  " + prefix + member["name"])
            elif kind == "field":
                result.append("  " + prefix + member["name"] + " : " + member["type"] + (" {final}" if "final" in modifiers else ""))
            else:
                signature = member["name"] + "(" + parameter_types(member["parameters"]) + ")"
                if member["type"]:
                    signature += " : " + member["type"]
                if member["origin"].startswith("implicit"):
                    signature += " <<implicit>>"
                result.append("  " + prefix + signature)
    result.append("}")
    return "\n".join(result)


def uml_file(name, selected, title, detail=True, external=False):
    lines = [UML_HEADER, "title " + title]
    packages = defaultdict(list)
    for type_name in sorted(selected):
        package = types[type_name]["source"].split("/java/", 1)[1].rsplit("/", 1)[0].replace("/", ".")
        packages[package].append(type_name)
    for package, names in sorted(packages.items()):
        lines.append(f'package "{package}" {{')
        for type_name in names:
            lines.append(render_class(types[type_name], detail))
        lines.append("}")
    if external:
        for base, alias, child, declaration in [
            ("javafx.application.Application", "FxApplication", "MainApp", "abstract class"),
            ("javafx.scene.canvas.Canvas", "FxCanvas", "ArmVisualizer", "class"),
            ("javafx.scene.layout.BorderPane", "FxBorderPane", "InverseKinematicsPane", "class"),
            ("javafx.concurrent.Task<GAResult>", "FxTask", "IKSolverTask", "abstract class"),
            ("java.lang.AutoCloseable", "AutoCloseable", "InverseKinematicsPane", "interface"),
        ]:
            if child in selected:
                lines.append(f'{declaration} "{base}" as {alias} <<external>>')
                lines.append(f'{alias} <|{".." if declaration == "interface" else "--"} {child}')
    for relation, needed in RELATIONS:
        if needed <= set(selected):
            if not detail:
                # Keep the overview readable; full diagrams retain every reviewed relationship.
                if "..>" in relation and not any(relation.startswith(prefix) for prefix in (
                        "GeneticAlgorithm ..> RobotArm2D", "GeneticAlgorithm ..> GeneticAlgorithm_Candidate",
                        "RobotArm2D ..>", "IKSolverTask ..> GeneticAlgorithm",
                        "InverseKinematicsRunner ..> GeneticAlgorithm", "TestMatrix ..>", "TestRobot ..>",
                        "InverseKinematicsPane ..> IKCsvExporter")):
                    continue
                relation = relation.split(" : ")[0]
            lines.append(relation)
    if name == "test-classes.puml":
        for type_name in selected:
            if "." in type_name:
                outer = type_name.split(".", 1)[0]
                if outer in selected:
                    lines.append(f'{outer} ..> {type_name.replace(".", "_")} : nested type')
    legend = (["+ public | - private | # protected | ~ package access",
               "Parameter types shown; full names/signatures are in generated/source-members.csv.",
               "Record accessors/canonical and default constructors marked implicit where generated.",
               "Object/Record equality methods, enum utility methods, anonymous classes and inherited members omitted."]
              if detail else ["Relationship overview: members, labels and some local dependencies omitted.",
                              "See classes.puml for source declarations and detailed relationships."])
    lines.extend(["legend bottom", *legend,
                  "Multiplicity 1 describes initialized application state; optional state is 0..1.",
                  "Plain associations do not assert exclusive ownership of immutable shared values.", "endlegend", "@enduml", ""])
    (DIAGRAMS / name).write_text("\n".join(lines), encoding="utf-8")


production = {name for name, row in types.items() if row["source"].startswith("src/main/")}
core = {"RobotArm2D", "MatrixUtils", "Chromosome", "GAConfig", "GeneticAlgorithm", "GeneticAlgorithm.Candidate",
        "GenerationResult", "GAResult", "GAResult.Status", "IKRunRequest"}
ui = {"MainApp", "InverseKinematicsPane", "ArmVisualizer", "IKSolverTask", "IKCsvExporter", "IKRunRequest",
      "RobotArm2D", "GAResult", "GAResult.Status", "GenerationResult"}
tests = {name for name, row in types.items() if row["source"].startswith("src/test/")}
uml_file("classes.puml", production, "SCARA Kinematics Studio - complete production declarations", external=True)
uml_file("core-classes.puml", core, "Kinematics and GA - source declarations")
uml_file("ui-classes.puml", ui, "JavaFX integration - source declarations", external=True)
uml_file("test-classes.puml", tests, "Executable test/support classes - source declarations")
uml_file("class-overview.puml", production, "SCARA Kinematics Studio - relationships overview", detail=False, external=True)

# Treat existing Java-generated files as the authoritative measured data, preserving text precision.
runs = read_csv(AUDIT / "extended-runs.csv")
history = read_csv(AUDIT / "extended-generations.csv")
required = [r for r in runs if r["case"].startswith("required_")]
assert len(required) == 300 and all(r["passed"] == "true" and r["status"] == "CONVERGED" and float(r["error"]) < .01 for r in required)
groups = defaultdict(list)
for row in history:
    groups[(row["case"], row["seed"])].append(row)
for run in runs:
    sequence = groups[(run["case"], run["seed"])]
    assert len(sequence) == int(run["generation"]) + 1
    assert [int(r["generation"]) for r in sequence] == list(range(len(sequence)))
    assert all(float(b["error"]) <= float(a["error"]) for a, b in zip(sequence, sequence[1:]))
    assert all(r["error"] == r["verified_error"] for r in sequence)
    assert all(sequence[-1][key] == run[key] for key in ("q1", "q2", "fk_x", "fk_y", "error"))

selected = [r for r in required if r["seed"] == "42"]
assert len(selected) == 3
write_csv(GENERATED / "required-target-results.csv", selected, list(runs[0]))
selected_history = [row for run in selected for row in groups[(run["case"], run["seed"])]]
write_csv(GENERATED / "selected-generation-histories.csv", selected_history, list(history[0]))
summary = []
for name in ("required_1", "required_2", "required_3"):
    group = [r for r in required if r["case"] == name]
    assert {int(r["seed"]) for r in group} == set(range(100))
    errors, counts = [float(r["error"]) for r in group], [int(r["generation"]) for r in group]
    summary.append(dict(case=name, target_x=group[0]["target_x"], target_y=group[0]["target_y"], runs=len(group),
                        successes=sum(r["passed"] == "true" for r in group), min_error=min(errors), mean_error=statistics.mean(errors),
                        max_error=max(errors), min_generation=min(counts), median_generation=statistics.median(counts),
                        mean_generation=statistics.mean(counts), max_generation=max(counts),
                        initial_population_successes=counts.count(0)))
write_csv(GENERATED / "required-target-summary.csv", summary, list(summary[0]))

history_stats = []
for run in selected:
    sequence = groups[(run["case"], run["seed"])]
    initial, final = float(sequence[0]["error"]), float(sequence[-1]["error"])
    improvements = sum(float(b["error"]) < float(a["error"]) for a, b in zip(sequence, sequence[1:]))
    history_stats.append(dict(case=run["case"], seed=run["seed"], initial_error=initial, final_error=final,
                              final_generation=run["generation"], strict_improvements=improvements,
                              plateau_transitions=len(sequence)-1-improvements,
                              reduction_percent=100*(initial-final)/initial if initial else 0))
write_csv(GENERATED / "selected-history-analysis.csv", history_stats, list(history_stats[0]))

metadata = json.loads((AUDIT / "audit-metadata.json").read_text(encoding="utf-8"))
table = ["# Measured required-target results", "", "Generated from existing Java test CSV files; no new solver run or invented result is used.",
         "Seed 42 is selected because it is the GUI default and matches the three existing audit screenshots, not because it is the best seed.", "",
         "| Target X | Target Y | Seed | q1 (degrees) | q2 (degrees) | FK X | FK Y | Error | Final generation | Status |",
         "|---|---|---|---|---|---|---|---|---|---|"]
for r in selected:
    table.append("| " + " | ".join([r["target_x"], r["target_y"], r["seed"]] + [f'{float(r[k]):.12g}' for k in ("q1", "q2", "fk_x", "fk_y", "error")] + [r["generation"], r["status"]]) + " |")
table += ["", "Displayed digits are rounded; CSV stores original full-precision values.", "",
          "| Target | Runs / successes | Error min / mean / max | Generation min / median / mean / max | Initial-population successes |",
          "|---|---|---|---|---|"]
for r in summary:
    table.append(f'| ({r["target_x"]}, {r["target_y"]}) | {r["runs"]} / {r["successes"]} | '
                 + " / ".join(f'{r[k]:.10g}' for k in ("min_error", "mean_error", "max_error"))
                 + f' | {r["min_generation"]} / {r["median_generation"]:g} / {r["mean_generation"]:.2f} / {r["max_generation"]} | {r["initial_population_successes"]} |')
table += ["", "The 100 seeds per target are 0-99, each once. The older 10-seed benchmark is a subset of this seed range, not another 30 distinct cases.",
          "All histories are contiguous, non-increasing and equal their Java FK-verified errors. Twenty further generated unequal-link targets also passed.", "",
          f'Existing audit: {metadata["extended_audit_assertions"]:,} extra assertions; {metadata["ui_assertions"]} JavaFX assertions; '
          + f'{metadata["ui_launch_assertions"]} application-startup assertions. See the original reports for scope and prior failures.', "",
          "## Data and evidence", "", "- [Selected final results](required-target-results.csv)",
          "- [Selected complete generation histories](selected-generation-histories.csv)",
          "- [100-seed summary](required-target-summary.csv)", "- [Selected history analysis](selected-history-analysis.csv)",
          "- [All 320 final runs](../results/audit/extended-runs.csv)",
          "- [All 4,270 recorded generations](../results/audit/extended-generations.csv)",
          "- [Original 10-seed benchmark](../results/audit/benchmark/test-report.md)",
          "- [Java audit checks](../results/audit/audit-test-report.md)", "- [JavaFX report](../results/audit/ui/ui-test-report.md)", ""]
(GENERATED / "RESULTS.md").write_text("\n".join(table), encoding="utf-8")

# Scientific figures use recorded points only. Matplotlib is a documentation tool, never an app dependency.
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
plt.rcParams.update({"font.size": 10, "axes.spines.top": False, "axes.spines.right": False})
fig, axes = plt.subplots(1, 3, figsize=(12, 3.7), constrained_layout=True)
for axis, run in zip(axes, selected):
    sequence = groups[(run["case"], run["seed"])]
    axis.step([int(r["generation"]) for r in sequence], [float(r["error"]) for r in sequence], where="post", color="#087e99", linewidth=1.8, label="Recorded best error")
    axis.plot([int(r["generation"]) for r in sequence], [float(r["error"]) for r in sequence], ".", color="#087e99", markersize=3)
    axis.axhline(.01, color="#a56b00", linestyle="--", linewidth=1.2, label="0.01 threshold")
    axis.set(title=f'Target ({run["target_x"]}, {run["target_y"]}), seed 42', xlabel="Generation", ylabel="Euclidean error (units)")
    axis.set_ylim(bottom=0)
    axis.grid(alpha=.2)
axes[0].legend(fontsize=8)
fig.savefig(GENERATED / "convergence-seed42.png", dpi=180)
fig.savefig(GENERATED / "convergence-seed42.svg")
plt.close(fig)

manifest = []
for path in sorted(list((ROOT / "src").rglob("*.java")) + [ROOT / "pom.xml", ROOT / "src/main/resources/com/robotics/robotics.css"]):
    manifest.append(dict(path=path.relative_to(ROOT).as_posix(), sha256=hashlib.sha256(path.read_bytes()).hexdigest()))
write_csv(GENERATED / "source-manifest.csv", manifest, ["path", "sha256"])
evidence_paths = [AUDIT / "extended-runs.csv", AUDIT / "extended-generations.csv", AUDIT / "audit-metadata.json"]
write_csv(GENERATED / "evidence-manifest.csv", [dict(path=p.relative_to(DOCS).as_posix(), sha256=hashlib.sha256(p.read_bytes()).hexdigest()) for p in evidence_paths], ["path", "sha256"])
print(f'Generated 5 UML sources from {len(types)} named Java types, results from {len(runs)} recorded runs and {len(history)} recorded generations.')
print(f'Selected histories: {len(selected_history)} rows; all assertions and data checks passed.')
