# Genetic inverse kinematics

This chapter explains the implemented algorithm. Statements about observed reliability are confined to [Results and convergence](RESULTS_AND_CONVERGENCE.md); operator rationales below are engineering explanations, not measured parameter-comparison experiments.

## Chromosome, FK evaluation and objective

`Chromosome` is an immutable Java record with two finite `double` genes:

```text
chromosome = [q1, q2]                 angles in degrees
default search interval per gene = [-180, 180)
```

Each gene is real-valued rather than a bit string. Initialization samples the two angles independently and uniformly using `minAngle + random.nextDouble() * (maxAngle-minAngle)`. No inverse formula seeds the population. `normalized(min,max)` wraps angles into the half-open configured interval; for example, 180 and 540 become -180 under the defaults. This is wrapping, not clamping. A custom interval narrower than 360 degrees is allowed by the API; its wrap rule is the configured search rule and does not represent mechanical collision or joint-stop physics.

`GeneticAlgorithm.evaluate` calls these methods on the solve call's private FK robot:

```java
arm.setAngles(chromosome.q1(), chromosome.q2());
double[] end = arm.forwardKinematics();
double error = Math.hypot(end[0] - targetX, end[1] - targetY);
```

For target `(xt,yt)` and the matrix-based FK endpoint `(x(q1,q2),y(q1,q2))`, the minimized objective is:

```text
e(q1,q2) = sqrt((x(q1,q2)-xt)^2 + (y(q1,q2)-yt)^2)
```

Smaller error means better fitness. The code compares this distance directly; it does not convert it into reciprocal fitness or maximize a score. `Math.hypot` computes the Euclidean norm. Position and error are in the same workspace unit as the lengths. There is no orientation term, energy term, obstacle avoidance or preferred elbow configuration.

Only the existing `RobotArm2D` and `MatrixUtils` supply kinematics. There is no analytical IK, numerical Jacobian/gradient solver, external GA package or robotics solver in the application. Different seeds can return different valid elbow configurations, and the endpoint tolerance does not require an exact joint-angle solution.

## Genetic operators in `GeneticAlgorithm`

| Operator / method | Actual behavior | Technical purpose |
|---|---|---|
| Initialization / `randomChromosome` | Sample both genes independently across the configured interval, normalize and FK-evaluate every member. | Covers both joint dimensions without an inverse solution hint. |
| Selection / `tournamentSelect` | Draw `tournamentSize` candidates with replacement. Retain the candidate with strictly smaller error; ties leave the current winner. Select two parents in separate tournaments. | Gives lower-error parents a greater chance while allowing other candidates to reproduce. |
| Uniform crossover / `crossover` | With pair probability 0.8, independently choose each gene from either parent using `nextBoolean()`. Otherwise return the first parent's chromosome. Exactly one child is produced per parent-pair operation. | Recombines useful joint values; immutable parent records can safely be shared when copied. |
| Mutation / `mutate` | Independently for each gene, with probability 0.2, add `nextGaussian()*magnitude`. Normalize both genes afterward. | Perturbs inherited angles and introduces new values. Magnitude is a Gaussian standard deviation, not a maximum perturbation. |
| Elitism / `nextGeneration` | Copy the best `eliteCount` evaluated candidates unchanged before filling the next population. | Preserves the best-so-far error even when crossover or mutation disrupts other candidates. |
| Diversity / `nextGeneration` | After 50 consecutive generations without strict best-error improvement, insert uniform random immigrants into nonelite slots and reset the stagnation counter. | Restores exploration during stagnation without discarding elites. |

The immigrant count is `min(populationSize-eliteCount, max(1, ceil(0.10*populationSize)))`; it is 20 under the defaults. The population remains exactly the configured size. Each immigrant and offspring is FK-evaluated. Elites reuse their already calculated positions and errors because the robot lengths and target are fixed for that run.

## Mutation schedule

`GAConfig.mutationMagnitude(g)` uses:

```text
p(g)     = min(1, g / max(1, 0.75*maxGenerations))
sigma(0) = initialMutationMagnitude
sigma(g) = exp((1-p(g))*ln(initialMutationMagnitude)
               + p(g)*ln(finalMutationMagnitude))       for g > 0
```

When `p=1`, the method returns the final magnitude exactly. The generation being created is passed to the schedule, so the first breeding step uses `sigma(1)`; initialization itself does not mutate genes. Defaults decrease from 20 degrees to 0.05 degrees, reaching the minimum at generation 1,500 of a 2,000-generation budget. The schedule does not restart when immigrants are added.

Broad early perturbations and smaller late perturbations are intended to balance exploration and refinement. The required-target measurements terminate by generation 45, so those measurements do not establish the effectiveness of the late cooling stage or the 50-generation stagnation mechanism.

## Final implemented parameter table

These are current source defaults, not a claim that an optimization study selected them. `GAConfig` contains 12 configurable record components. The two diversity constants are private engine constants. The GUI exposes five configuration fields and fixes the remaining settings to the values shown.

| Parameter | Engine default | GUI behavior / API validation | Technical justification |
|---|---|---|---|
| Population size | 200 | GUI 3-10,000; API >=2 with compatible tournament/elites. | Broad two-dimensional sampling with modest per-generation FK work. |
| Maximum generations | 2,000 after generation 0 | GUI 0-100,000; API >=0. | Finite search budget; explicitly reports failure if tolerance is unmet. Required runs needed at most 45. |
| Crossover probability | 0.8 per selected pair | GUI configurable; finite [0,1]. | Frequent recombination while retaining a copy path. |
| Mutation probability | 0.2 per gene | GUI configurable; finite [0,1]. | Independent opportunities for either joint to explore new angles. |
| Tournament size | 3 | Fixed in GUI; API 1..population size. | Small tournament supplies selection pressure without always choosing the globally best member. |
| Elite count | 2 | Fixed in GUI; API 1..population size-1. | Preserves strong candidates while leaving room for new offspring. |
| Angle bounds | -180 to 180 degrees, upper bound excluded by normalization | Fixed in GUI; API finite width >0 and <=360. | Full revolution represents all planar revolute-joint orientations. |
| Success tolerance | error strictly <0.01 units | Fixed in GUI; API finite `0 < targetError <= 0.01`. | Enforces the assignment's strict distance threshold. |
| Random seed | `null` in engine and CLI | GUI field starts at 42; blank requests a fresh reported `long`. | Reproducible experiments when specified; explicit actual seed for reruns. |
| Initial mutation magnitude | 20 degrees | Full API constructor; finite and <=angle span. Ten-argument constructor caps it to the span. | Large initial angular perturbations. |
| Final mutation magnitude | 0.05 degrees | Full API constructor; `0 < final <= initial`. Ten-argument constructor caps it to the span. | Fine late-stage perturbations, with a nonzero exploration scale. |
| Cooling endpoint | 75% of generation budget | Implemented in `mutationMagnitude`, not a GUI setting. | Leaves the last quarter at the minimum magnitude. |
| Stagnation limit | 50 non-improving generations | Private `STAGNATION_LIMIT`, not a configurable field. | Triggers diversity restoration after a sustained plateau. |
| Immigrant fraction | 0.10 of population, bounded by free slots | Private `IMMIGRANT_FRACTION`. | Replaces a minority while retaining elites and most of the population. |

The fixed GUI tournament and elite settings explain its minimum population of three. `GAConfig` additionally rejects nonfinite bounds, probabilities and mutation magnitudes. It offers `defaults()`, `withSeed(...)` and `withMaxGenerations(...)`; changing other values uses a constructor.

## Validation and reachability

The engine rejects nonfinite or nonpositive lengths, nonfinite length sum, nonfinite target coordinates, and targets outside the planar annular workspace. For `r = hypot(targetX,targetY)`:

```text
inner = abs(a1-a2)       outer = a1+a2
inner <= r <= outer
tolerance = 8 * ulp(max(outer,r))
```

A difference beyond a boundary is accepted only when it is no larger than that floating-point tolerance. A nonfinite target radius is rejected. This rounding allowance is separate from the 0.01 fitness threshold: the target is never moved to a boundary and success still uses strict error comparison. `IKRunRequest` validates finite input in its constructor and supplies `reachable()`; the GUI checks that predicate before submitting a task. The engine repeats the workspace check for callers that bypass the GUI.

For a full 360-degree joint interval, the annulus describes the ideal planar workspace. With restricted search intervals it remains only a necessary condition. A target inside the annulus can still require angles outside the search domain, and the GA may reach its generation limit. A reachable target is never promised convergence for all seeds or parameter settings.

## Generation history and termination

![Implemented flow](diagrams/ga-flow.svg)

Editable [PlantUML flowchart](diagrams/ga-flow.puml).

Generation 0 is the fully evaluated initial population. For every generation the engine sorts by error, appends its best chromosome and calculated endpoint to history, and invokes the generation listener. It then checks these conditions in this exact order:

1. `best.error() < config.targetError()`: return `CONVERGED`.
2. Cancellation supplier true or caller thread interrupted: return `CANCELLED`.
3. `generation == maxGenerations`: return `MAX_GENERATIONS`.
4. Otherwise construct and evaluate the next population.

Consequently a simultaneous success and cancellation request returns convergence; a cancellation at the generation limit takes precedence over the limit when error is still too large. Zero generations evaluates only the initial population and can succeed if it already contains a sufficiently good candidate. If it does not, the outcome is generation exhaustion, not success. Validation failure throws before a population is initialized and is distinct from all three result statuses.

`GenerationResult` stores `generation`, `q1`, `q2`, `endEffectorX`, `endEffectorY` and `error`. It rejects negative indices, nonfinite angles/coordinates, NaN error and negative error. Positive-infinite error is representable for extreme finite-input subtraction overflow; it cannot satisfy success and is not plotted as a fabricated finite chart point. `GAResult` uses `List.copyOf` and requires nonempty history. Its `best()` is the last record: unchanged elites make the best error non-increasing across generations, although plateaus are allowed. A final generation number of `g` means `g+1` history records, not `g` records.

The listener and cancellation supplier run on the solve caller's thread. The [architecture chapter](ARCHITECTURE.md) describes how the JavaFX adapter transfers records safely and preserves actual poses for replay. Exceptions from a caller-supplied callback are not converted into a convergence result.

## Measured verification

The [results chapter](RESULTS_AND_CONVERGENCE.md) links actual final values, complete generation histories and checks for strict tolerance, independent FK recalculation, normalization, monotonicity, elitism, generation-limit failure, reachability, boundary tolerance, invalid inputs, reproducibility and cancellation. These tests demonstrate behavior for the executed cases; mathematical definitions and design rationales above do not substitute for those measurements.
