"""Check documentation links, provenance, diagrams and CSV fidelity without running a solver."""
from pathlib import Path
import csv
import hashlib
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
DOCS = ROOT / "docs"
GENERATED = DOCS / "generated"
AUDIT = DOCS / "results/audit"
checks = []
(GENERATED / "documentation-verification.txt").write_text("Documentation verification in progress.\n", encoding="utf-8")


def check(condition, message):
    if not condition:
        raise AssertionError(message)
    checks.append("PASS: " + message)


def rows(path):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def verify_hashes(manifest, base):
    data = rows(manifest)
    for item in data:
        path = base / item["path"]
        check(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == item["sha256"],
              "SHA-256 matches " + item["path"])
    return data


source_files = verify_hashes(GENERATED / "source-manifest.csv", ROOT)
verify_hashes(GENERATED / "evidence-manifest.csv", DOCS)
java_files = sorted(ROOT.glob("src/*/java/**/*.java"))
check(len(java_files) == 20, "20 application/test Java source files present")
check({p.relative_to(ROOT).as_posix() for p in java_files}
      == {r["path"] for r in source_files if r["path"].endswith(".java")}, "Manifest covers every application/test Java source")
members = rows(GENERATED / "source-members.csv")
check({r["source"] for r in members} == {p.relative_to(ROOT).as_posix() for p in java_files},
      "Parsed declaration inventory covers every application/test Java source")
types = [r for r in members if r["kind"] in {"class", "record", "enum", "interface"}]
check(len(types) == 29 and len(members) == 486, "Inventory has 29 named types and 486 declarations")
full_uml = (DOCS / "diagrams/classes.puml").read_text(encoding="utf-8")
for item in types:
    if item["source"].startswith("src/main/"):
        check(('"' + item["class"] + '" as ') in full_uml, "Full UML contains " + item["class"])

diagrams = sorted((DOCS / "diagrams").glob("*.puml"))
check(len(diagrams) == 7, "Seven editable PlantUML diagrams present")
for source in diagrams:
    output = source.with_suffix(".svg")
    document = ET.parse(output)
    text = " ".join(document.getroot().itertext())
    check(document.getroot().tag.endswith("svg") and "Syntax Error" not in text,
          "Rendered SVG is valid and contains no syntax-error page: " + output.name)
    check(source.stat().st_mtime <= output.stat().st_mtime, "SVG is current: " + output.name)

markdown = [ROOT / "README.md", DOCS / "tools/README.md", GENERATED / "RESULTS.md"] + sorted(DOCS.glob("*.md"))
links = 0
for path in markdown:
    content = path.read_text(encoding="utf-8")
    # Inline links/images only; existing audit reference definitions are separately inspected.
    for target in re.findall(r"!?\[[^\]]*\]\(([^)]+)\)", content):
        if target.startswith(("http:", "https:", "mailto:", "#")):
            continue
        destination = target.split("#", 1)[0].strip("<>")
        check((path.parent / destination).resolve().exists(),
              "Local link resolves: " + path.relative_to(ROOT).as_posix() + " -> " + destination)
        links += 1
    check(content.count("```") % 2 == 0, "Code fences balanced: " + path.relative_to(ROOT).as_posix())
    check("\\r\n" not in content, "No escaped newline artifacts: " + path.relative_to(ROOT).as_posix())

all_runs = rows(AUDIT / "extended-runs.csv")
selected = rows(GENERATED / "required-target-results.csv")
check(len(selected) == 3 and selected == [r for r in all_runs if r["case"].startswith("required_") and r["seed"] == "42"],
      "Selected final results exactly preserve original Java rows")
history = rows(AUDIT / "extended-generations.csv")
selected_history = rows(GENERATED / "selected-generation-histories.csv")
expected = [row for result in selected for row in history if (row["case"], row["seed"]) == (result["case"], result["seed"])]
check(len(selected_history) == 56 and selected_history == expected, "All 56 selected history rows exactly preserve Java evidence")
check(len(all_runs) == 320 and len(history) == 4270, "Original extended evidence has 320 runs and 4270 generation rows")
required = [r for r in all_runs if r["case"].startswith("required_")]
check(len(required) == 300 and all(r["passed"] == "true" and r["status"] == "CONVERGED" and float(r["error"]) < .01 for r in required),
      "All 300 required runs have actual success and strict error below 0.01")
check(all(row["error"] == row["verified_error"] for row in history), "Every recorded error matches independently verified Java FK error")
check((GENERATED / "convergence-seed42.png").read_bytes().startswith(b"\x89PNG\r\n\x1a\n"), "Convergence PNG present")
check(ET.parse(GENERATED / "convergence-seed42.svg").getroot().tag.endswith("svg"), "Convergence SVG is valid XML")

summary = ["Documentation verification: PASS", "", *checks, "",
           f"{len(checks)} checks passed; {links} local inline links resolved.",
           "This validates documentation artifacts and retained evidence; it does not rerun Java/GUI tests."]
(GENERATED / "documentation-verification.txt").write_text("\n".join(summary) + "\n", encoding="utf-8")
print(summary[0])
print(summary[-2])
