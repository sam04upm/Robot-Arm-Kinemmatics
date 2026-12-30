# Documentation regeneration and verification

Run commands from the Maven project root. The tools here are documentation-only and lie outside Maven's source directories; they add no application dependency and do not change the JavaFX application or its solver.

## Inputs and scope

`SourceInventory.java` uses the JDK compiler tree API (`JavacTask.parse`) to parse all Java files in `src/main/java` and `src/test/java` with release 17 syntax. It records named types, fields, constructors and methods, then adds implicit record accessors/canonical constructors and ordinary default constructors where appropriate. It does not load the application or infer inherited JavaFX APIs. `source-members.csv` preserves complete parameter names/types and source visibility. The UML generator formats parameter types for readability and supplies manually reviewed runtime relationships.

`generate_documentation.py` reads that inventory plus existing Java-generated CSV in `docs/results/audit`. It validates required-run outcomes, seed coverage, history numbering, non-increasing errors, independent FK-error agreement and final-row consistency before writing tables and figures. It never computes a new robot solution. The script preserves original string precision for selected run/history CSV and computes aggregate statistics with Python's standard `statistics` module.

## Regenerate source and result artifacts

Requirements: a full JDK 17 or later, Python 3.9 or later with Matplotlib installed, and the recorded audit evidence. Matplotlib is a plot-generation requirement only, not a Java application dependency. The verified environment used JDK 23.0.1 and the available Python installation.

```powershell
java docs/tools/SourceInventory.java .
python docs/tools/generate_documentation.py
```

This recreates the five class-diagram sources grouped by Java package, source-member and hash inventories, selected measured CSV, generated Markdown results, and PNG/SVG convergence curves. Production diagrams select only `src/main/java`; the six test/support files, including `TestMatrix` and `TestRobot`, are selected from `src/test/java`. It leaves the two manually reviewed architecture/flow diagrams unchanged. If source or results change, also review the narrative chapters, parameter explanations and manually reviewed relationships; generating a new manifest alone does not establish agreement with old test results.

To obtain new measurements, run the Java suites described in the root README into a new results directory, inspect their outcomes, and intentionally update the evidence input path and documentation. Do not overwrite historical evidence and silently describe it as the same experiment.

## Render PlantUML

PlantUML **1.2025.10** was used to render and validate all seven diagrams. Its JAR was downloaded as a documentation tool into ignored `target/documentation-tools`; it is not bundled with the application and is not a POM dependency. Obtain that version of the official PlantUML JAR and put it at the path below, or substitute your local JAR path. `mvn clean` removes it because it is under `target`.

```powershell
java -DPLANTUML_LIMIT_SIZE=24000 -jar target/documentation-tools/plantuml-1.2025.10.jar -charset UTF-8 -tsvg -failfast2 docs/diagrams/*.puml
```

Class and architecture diagrams request the bundled Smetana layout engine. The activity flow uses PlantUML's activity rendering. SVG preserves legibility for the large detailed class view; the split diagrams and overview are easier to read in a report. The [renderer log](../generated/diagram-rendering.txt) records the actual tool version and result.

## Validate documentation and build

```powershell
python docs/tools/verify_documentation.py
mvn -B verify
```

The verifier checks current-source hashes, evidence hashes, local documentation links, diagram XML/render outputs, source coverage and selected CSV against the original Java evidence. Its result is saved to `docs/generated/documentation-verification.txt`. It does not replace Java tests. The documentation-stage [Maven log](../generated/maven-verify.txt) records a successful build; the explicit test-suite results are separately linked in the results chapter because Maven does not invoke their main methods.

The [convergence chart](../generated/convergence-seed42.png) was visually inspected after rendering. PlantUML sources were syntax-checked by successful rendering and the architecture, flow and overview views inspected. This concerns documentation figures; it does not claim a new GUI screenshot or demo video.
