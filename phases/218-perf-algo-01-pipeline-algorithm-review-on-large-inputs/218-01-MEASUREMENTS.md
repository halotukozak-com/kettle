# 218-01 measurements: pipeline stages on current main, growth, lost work, decisions

Measured tree: origin/main at `fe2b457279c7001f902e1b35ec12584928784c96` (merge of pull request 231; contains the three merged fix pull requests of the previous phase). Scratch worktree `/Users/bartlomiejkozak/IdeaProjects/kettle-pipeline-probe` on branch `scratch/pipeline-probe` (never pushed, no pull request, removed at the end). Probes are uncommitted test classes plus a counter patch; archived under `$SCRATCH/probes-218/` (`instrumentation.patch`, `Pipeline*.kt`, `ProbeCounters.kt`). In the scratch worktree only: `ProbeCounters` (kettle-util main), counter and variant hooks in the metadata front end, the tasty emitter, the consumer and `ZipFile`, `-Xreturn-value-checker=disable` and one `testImplementation(project(":kettle-consumer-support"))` line in kettle-consumer's build file. None of it is in the repository.

Hardware and runtime: Apple M2 Pro (10 cores), OpenJDK 21.0.11, kettle-consumer test JVM `maxHeapSize = "4g"` (checked in `kettle-consumer/build.gradle.kts`). `SCRATCH=/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad`; raw output in `$SCRATCH/raw218/` (`final/stages.tsv`, `final/stats.tsv`, `final/tables.md`, `final/growth.txt`, `sweep.tsv`, `sweep2.tsv`, `lostwork-*.txt`, `lostwork2.txt`, `cache-probe.txt`, `batch-jars.txt`, `cold-consumermain2.txt`, `input-sha256.txt`) and Gradle logs `$SCRATCH/218-01-probe*.log` (each one ends in `BUILD SUCCESSFUL`, decided from the BUILD line and the JUnit XML, one module per invocation, `--rerun`, no whole suite).

Inputs (from the offline Gradle cache; SHA-256 in `raw218/input-sha256.txt`): kotlin-stdlib 2.5.0-Beta2 `bcc83804...36ef`, arrow-core-jvm 2.2.3 `a2d334ad...7a47`, arrow-annotations-jvm 2.2.3 `5db812b4...e1bc`, arrow-atomic-jvm 2.2.3 `9605a129...f755`. Arrow-core classpath is stdlib + arrow-annotations + arrow-atomic; every stdlib subset has the full stdlib as classpath.

Environment caveat, stated once: the machine was shared with other sessions. Load average rose to about 1000 for several minutes during the run (`uptime` samples in `raw218/load-*.txt`). Allocation figures are thread-allocated bytes and do not depend on load; two independent full runs of the seven first inputs differ by at most 9.0 percent per stage (stages above 100 KB), so that is the noise floor of every allocation ratio below. Wall figures are used ONLY as shares, and only the clean points (arrow-annotations to stdlib, first run) feed the rule; the three member-axis points `mem1279`, `mem2787`, `mem5933` and the cold-run table were taken inside the load spike and their wall columns are not usable (mem5933 total 5205 ms against 856 MB of allocation). The decision-relevant wall comparisons of Task 3 were repeated at load 20 to 50 and both readings are quoted.

No wall-clock assertion exists anywhere; the probes record wall as data only and are not committed.

## Harness sanity test (red then green)

`PipelineStageProbe.harnessReportsEveryStageWithPositiveAllocation` runs the stage harness on a generated 2-class jar and asserts the stage list equals the ten stage names (the eight plan stages plus `sidecar-guard` and `mrjar-patch`, kept separate so the plan's stages are not distorted) and every stage allocates. First attempt failed at compile (not counted). RED run `$SCRATCH/218-01-probe-red.log`: `BUILD FAILED`, `AssertionFailedError: expected: <[extract, explode, map, backing-spec-count, emission, sidecar-guard, runtime-backing, attribution, mrjar-patch, jar-write]> but was: <[]>` (stage list empty, as required). GREEN run `$SCRATCH/218-01-probe-green.log`: `BUILD SUCCESSFUL`, JUnit XML `tests="1" failures="0"`.

## Per-stage numbers

Stage definitions, replayed from `DerivedJarAssembler` (private steps copied into the probe harness, public entry points used otherwise): `extract` = `ClasspathIndex.of(classpath)` + `MetadataModuleExtractor.extractFrom(target, classpath)`; `explode` = copy of `explodeIntoWorkDir`; `map` = `module.mapped()`; `backing-spec-count` = `RuntimeBackingSpec.allFor` per unit (the once-per-unit spec list); `emission` = per-unit `Scala3TastyEmitter().writeTo` (1 worker for the tables; the 4-worker figure has its own table); `sidecar-guard` = `checkRuntimeBackingSidecarExpectation`; `runtime-backing` = `RuntimeBackingPass.run` (called alone, before attribution); `attribution` = `TastyAttributionPass.run` (its internal backing run finds no sidecars left and is a walk plus no-op, which is why attribution here is small); `mrjar-patch`; `jar-write` = copy of `writeJarDeterministically`. Wall = median of 5 warm runs after 2 warm-up derivations in the same JVM; allocation = minimum of 5 warm runs of the calling thread (`ThreadMXBean.getThreadAllocatedBytes`; emission on 1 worker, so complete); pool peak = median of 5 of the summed heap memory-pool peak after `resetPeakUsage` per stage (indicative only, GC-dependent). One cold first run per input is recorded in its own table.

Input points (class count = `.class` entries excluding `META-INF/versions`; member count = functions + properties of the extracted module, nested classes included). Package-aligned stdlib subsets keep the whole package set together with `MANIFEST.MF` and the `kotlin_module` entry; no subset failed to extract, none was dropped.

| point | what it is | classes | members | units | jar files | work files after derivation |
|---|---|---|---|---|---|---|
| arrow-annotations | 4-class jar | 4 | 0 | 1 | 6 | 8 |
| sub067 | `kotlin/sequences` | 67 | 324 | 4 | 71 | 79 |
| sub106 | + comparisons, random, math, `kotlin` root | 106 | 640 | 10 | 110 | 135 |
| arrow-core | arrow-core-jvm 2.2.3 | 164 | 810 | 43 | 166 | 267 |
| mem1279 | sequences, comparisons, random, math, `kotlin` root | 233 | 1279 | 56 | 238 | 369 |
| sub259 | sub106 + `kotlin/collections*` | 259 | 4542 | 40 | 264 | 344 |
| mem2787 | mem1279 + text, ranges, time | 397 | 2787 | 106 | 403 | 641 |
| sub536 | sub259 + text, ranges, io, time, uuid | 536 | 6679 | 122 | 542 | 797 |
| mem5933 | mem2787 + collections* | 550 | 6689 | 136 | 557 | 850 |
| stdlib | kotlin-stdlib 2.5.0-Beta2 | 1032 | 8044 | 293 | 1045 | 1608 |

(The `mem*` points were added because the class-count axis alone is confounded: sub106 to sub259 multiplies members by 7.1 for 2.4 times the classes, because `kotlin/collections` is the member-heavy package. Class count and member count are two different axes; both are reported.) 10 points in all, 9 above the trivial arrow-annotations.

### Raw tables (rows ordered by class count)
**wall ms (median of 5 warm, 1 emission worker)**

| input | classes | members | units | work files | extract | explode | map | backing-spec-count | emission | sidecar-guard | runtime-backing | attribution | mrjar-patch | jar-write | total |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| arrow-annotations | 4 | 0 | 1 | 8 | 3.2 | 1.0 | 0.1 | 0.0 | 1.4 | 0.2 | 1.2 | 0.6 | 0.0 | 1.0 | 8.8 |
| sub067 | 67 | 324 | 4 | 79 | 29.1 | 10.1 | 7.3 | 5.9 | 16.0 | 0.3 | 6.0 | 2.1 | 0.0 | 11.5 | 88.3 |
| sub106 | 106 | 640 | 10 | 135 | 26.3 | 15.2 | 6.9 | 7.5 | 16.2 | 0.3 | 8.9 | 2.9 | 0.0 | 15.2 | 99.3 |
| arrow-core | 164 | 810 | 43 | 267 | 46.9 | 28.5 | 14.8 | 12.6 | 46.9 | 0.3 | 51.1 | 9.6 | 0.0 | 54.9 | 265.6 |
| mem1279 | 233 | 1279 | 56 | 369 | 163.3 | 69.5 | 44.1 | 43.2 | 119.4 | 0.4 | 111.1 | 27.4 | 0.0 | 74.3 | 652.8 |
| sub259 | 259 | 4542 | 40 | 344 | 83.8 | 37.8 | 43.6 | 47.7 | 70.8 | 0.3 | 45.6 | 7.9 | 0.0 | 61.1 | 398.4 |
| mem2787 | 397 | 2787 | 106 | 641 | 232.8 | 171.7 | 57.0 | 51.0 | 169.5 | 0.3 | 148.5 | 39.3 | 0.0 | 112.9 | 983.1 |
| sub536 | 536 | 6679 | 122 | 797 | 106.9 | 68.4 | 51.1 | 65.3 | 122.1 | 0.3 | 91.5 | 26.6 | 0.0 | 113.9 | 646.2 |
| mem5933 | 550 | 6689 | 136 | 850 | 1233.5 | 344.1 | 279.3 | 297.1 | 958.7 | 1.6 | 922.3 | 177.2 | 0.0 | 991.5 | 5205.3 |
| stdlib | 1032 | 8044 | 293 | 1608 | 150.5 | 130.3 | 60.3 | 67.2 | 192.3 | 0.3 | 140.1 | 56.8 | 0.2 | 170.8 | 968.7 |

**thread-allocated MB (min of 5)**

| input | classes | members | units | work files | extract | explode | map | backing-spec-count | emission | sidecar-guard | runtime-backing | attribution | mrjar-patch | jar-write | total |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| arrow-annotations | 4 | 0 | 1 | 8 | 1.32 | 0.13 | 0.01 | 0.00 | 0.16 | 0.01 | 0.10 | 0.04 | 0.00 | 0.19 | 1.95 |
| sub067 | 67 | 324 | 4 | 79 | 24.81 | 1.76 | 7.87 | 9.80 | 13.94 | 0.01 | 2.42 | 0.22 | 0.00 | 1.70 | 62.53 |
| sub106 | 106 | 640 | 10 | 135 | 35.18 | 2.73 | 10.91 | 13.10 | 18.60 | 0.01 | 3.87 | 0.39 | 0.00 | 2.90 | 87.69 |
| arrow-core | 164 | 810 | 43 | 267 | 76.15 | 4.70 | 22.40 | 20.93 | 44.86 | 0.00 | 31.15 | 2.46 | 0.00 | 5.66 | 208.31 |
| mem1279 | 233 | 1279 | 56 | 369 | 64.02 | 5.84 | 17.91 | 18.46 | 29.56 | 0.00 | 11.19 | 1.55 | 0.00 | 7.81 | 156.34 |
| sub259 | 259 | 4542 | 40 | 344 | 196.20 | 6.72 | 91.76 | 113.52 | 156.92 | 0.01 | 60.25 | 1.42 | 0.00 | 7.11 | 633.91 |
| mem2787 | 397 | 2787 | 106 | 641 | 115.86 | 10.13 | 34.82 | 39.59 | 59.83 | 0.00 | 28.06 | 2.97 | 0.00 | 12.82 | 304.09 |
| sub536 | 536 | 6679 | 122 | 797 | 278.87 | 13.95 | 119.63 | 150.32 | 205.30 | 0.00 | 83.93 | 3.67 | 0.00 | 15.92 | 871.59 |
| mem5933 | 550 | 6689 | 136 | 850 | 277.52 | 14.13 | 116.79 | 141.72 | 199.68 | 0.00 | 85.98 | 4.00 | 0.00 | 16.93 | 856.74 |
| stdlib | 1032 | 8044 | 293 | 1608 | 361.76 | 25.93 | 132.63 | 161.09 | 233.30 | 0.00 | 99.13 | 7.26 | 0.01 | 32.09 | 1053.21 |

**pool peak MB (median of 5)**

| input | classes | members | units | work files | extract | explode | map | backing-spec-count | emission | sidecar-guard | runtime-backing | attribution | mrjar-patch | jar-write | total |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| arrow-annotations | 4 | 0 | 1 | 8 | 13.0 | 13.0 | 13.0 | 13.0 | 13.0 | 13.0 | 15.1 | 15.1 | 15.1 | 15.1 | 15.1 |
| sub067 | 67 | 324 | 4 | 79 | 36.6 | 38.6 | 43.8 | 29.1 | 42.7 | 37.6 | 41.8 | 41.8 | 41.8 | 43.9 | 43.9 |
| sub106 | 106 | 640 | 10 | 135 | 47.4 | 50.6 | 27.6 | 40.2 | 50.9 | 23.8 | 28.0 | 28.0 | 28.0 | 32.2 | 50.9 |
| arrow-core | 164 | 810 | 43 | 267 | 59.3 | 55.2 | 40.0 | 57.5 | 68.1 | 68.1 | 79.8 | 41.9 | 41.9 | 47.9 | 79.8 |
| mem1279 | 233 | 1279 | 56 | 369 | 54.5 | 48.1 | 50.3 | 52.6 | 46.4 | 46.3 | 50.9 | 25.6 | 25.6 | 34.0 | 54.5 |
| sub259 | 259 | 4542 | 40 | 344 | 84.4 | 67.3 | 126.5 | 125.0 | 132.0 | 98.5 | 135.3 | 93.4 | 93.4 | 99.7 | 135.3 |
| mem2787 | 397 | 2787 | 106 | 641 | 62.8 | 64.9 | 98.2 | 94.9 | 105.0 | 52.4 | 79.7 | 63.1 | 63.1 | 75.7 | 105.0 |
| sub536 | 536 | 6679 | 122 | 797 | 113.3 | 112.1 | 121.6 | 150.1 | 171.0 | 122.3 | 169.6 | 75.3 | 75.3 | 92.1 | 171.0 |
| mem5933 | 550 | 6689 | 136 | 850 | 101.4 | 86.8 | 152.5 | 150.5 | 181.0 | 94.5 | 178.4 | 141.0 | 141.0 | 157.7 | 181.0 |
| stdlib | 1032 | 8044 | 293 | 1608 | 117.4 | 97.4 | 140.4 | 167.1 | 180.9 | 109.4 | 189.5 | 115.3 | 115.3 | 148.9 | 189.5 |

**cold first run in the JVM (wall ms, 1 worker; first run of the input, input order as measured)**

| input | extract | explode | map | backing-spec-count | emission | sidecar-guard | runtime-backing | attribution | mrjar-patch | jar-write | total |
|---|---|---|---|---|---|---|---|---|---|---|---|
| arrow-annotations | 8.8 | 1.3 | 1.1 | 0.9 | 2.4 | 0.3 | 3.6 | 1.2 | 0.0 | 1.4 | 21.0 |
| sub067 | 204.8 | 17.4 | 34.7 | 24.7 | 30.1 | 0.3 | 14.0 | 2.0 | 0.0 | 12.9 | 340.9 |
| sub106 | 29.6 | 14.8 | 10.2 | 20.1 | 28.8 | 0.2 | 14.3 | 3.1 | 0.0 | 15.7 | 136.8 |
| arrow-core | 61.0 | 26.9 | 20.5 | 26.4 | 79.6 | 0.3 | 94.1 | 10.9 | 0.0 | 59.4 | 379.3 |
| mem1279 | 941.8 | 122.1 | 489.2 | 160.4 | 1763.3 | 14.3 | 606.3 | 100.0 | 1.7 | 231.8 | 4431.0 |
| sub259 | 152.3 | 40.4 | 96.3 | 109.2 | 138.8 | 0.2 | 138.8 | 7.9 | 0.0 | 62.0 | 745.9 |
| mem2787 | 268.7 | 136.0 | 77.0 | 541.4 | 441.1 | 0.6 | 389.7 | 66.9 | 0.0 | 201.2 | 2122.7 |
| sub536 | 122.8 | 71.2 | 80.1 | 140.4 | 143.1 | 0.3 | 108.3 | 26.2 | 0.0 | 109.5 | 802.0 |
| mem5933 | 1398.1 | 402.4 | 435.4 | 714.1 | 818.3 | 2.4 | 2643.9 | 268.3 | 0.0 | 669.5 | 7352.3 |
| stdlib | 185.6 | 160.0 | 112.6 | 78.7 | 247.2 | 0.3 | 154.6 | 53.8 | 0.7 | 166.0 | 1159.5 |

**4-worker emission: emission wall ms and total wall ms (median of 5)**

| input | emission w1 | emission w4 | total w1 | total w4 |
|---|---|---|---|---|
| arrow-annotations | 1.4 | 1.7 | 8.8 | 9.3 |
| sub067 | 16.0 | 10.6 | 88.3 | 72.5 |
| sub106 | 16.2 | 9.7 | 99.3 | 85.9 |
| arrow-core | 46.9 | 15.8 | 265.6 | 212.5 |
| mem1279 | 119.4 | 51.9 | 652.8 | 419.7 |
| sub259 | 70.8 | 42.5 | 398.4 | 361.5 |
| mem2787 | 169.5 | 112.2 | 983.1 | 902.9 |
| sub536 | 122.1 | 46.5 | 646.2 | 561.2 |
| mem5933 | 958.7 | 202.9 | 5205.3 | 1465.6 |
| stdlib | 192.3 | 64.8 | 968.7 | 845.8 |

## Growth per stage

Measure: thread-allocated bytes, ratio per doubling = `(alloc_big/alloc_small)^(1/log2(axis_big/axis_small))` for consecutive points of a series on one axis. Classification: linear (at most 2.2), mildly superlinear (2.2 to 2.5), superlinear (above 2.5 on two consecutive doublings). Noise floor 9 percent per stage between independent runs.

### Real-library series

Each block lists the ratio between consecutive points of the series; the axis ratio of each step is on the header line (a step with axis ratio below 2 is normalised to a per-doubling figure, which magnifies noise, so a single value from such a step is not read alone).

```

series ['sub067', 'sub106', 'mem1279', 'mem2787', 'mem5933'] axis=members: axis ratios 1.98 2.00 2.18 2.40
  extract              1.43  1.82  1.70  2.00
  explode              1.56  2.14  1.63  1.30
  map                  1.39  1.64  1.81  2.61
  backing-spec-count   1.34  1.41  1.97  2.74
  emission             1.34  1.59  1.87  2.60
  sidecar-guard        1.73  0.29  0.99  1.00
  runtime-backing      1.61  2.90  2.27  2.43
  attribution          1.78  3.97  1.78  1.27
  mrjar-patch          1.01  0.99  0.91  1.00
  jar-write            1.72  2.70  1.55  1.25
  TOTAL                1.41  1.78  1.81  2.27

series ['sub067', 'sub106', 'mem1279', 'mem2787', 'mem5933', 'stdlib'] axis=members: axis ratios 1.98 2.00 2.18 2.40 1.20
  extract              1.43  1.82  1.70  2.00  2.71
  explode              1.56  2.14  1.63  1.30  9.77
  map                  1.39  1.64  1.81  2.61  1.61
  backing-spec-count   1.34  1.41  1.97  2.74  1.62
  emission             1.34  1.59  1.87  2.60  1.79
  sidecar-guard        1.73  0.29  0.99  1.00  1.00
  runtime-backing      1.61  2.90  2.27  2.43  1.71
  attribution          1.78  3.97  1.78  1.27  9.42
  mrjar-patch          1.01  0.99  0.91  1.00  7045.65
  jar-write            1.72  2.70  1.55  1.25  11.06
  TOTAL                1.41  1.78  1.81  2.27  2.17

series ['sub067', 'sub106', 'sub259', 'sub536', 'stdlib'] axis=class_entries: axis ratios 1.58 2.44 2.07 1.93
  extract              1.70  3.79  1.40  1.32
  explode              1.93  2.01  2.01  1.93
  map                  1.64  5.22  1.29  1.12
  backing-spec-count   1.55  5.34  1.31  1.08
  emission             1.55  5.23  1.29  1.14
  sidecar-guard        2.26  0.95  0.51  0.61
  runtime-backing      2.03  8.42  1.37  1.19
  attribution          2.36  2.72  2.47  2.06
  mrjar-patch          1.01  0.92  0.99  12.25
  jar-write            2.23  2.01  2.16  2.10
  TOTAL                1.67  4.64  1.35  1.22

series ['mem1279', 'sub259', 'mem2787', 'sub536', 'mem5933', 'stdlib'] axis=class_entries: axis ratios 1.11 1.53 1.35 1.03 1.88
  extract              1537.79  0.43  7.60  0.88  1.34
  explode              2.52  1.95  2.09  1.42  1.95
  map                  44645.61  0.21  17.29  0.52  1.15
  backing-spec-count   147623.70  0.18  21.77  0.21  1.15
  emission             56266.63  0.21  17.23  0.47  1.19
  sidecar-guard        2038.49  0.15  2.93  0.00  1.00
  runtime-backing      61579.66  0.29  12.55  1.91  1.17
  attribution          0.56  3.30  1.63  10.01  1.93
  mrjar-patch          0.51  1.00  0.98  1.30  13.42
  jar-write            0.54  2.60  1.65  5.21  2.02
  TOTAL                9625.92  0.30  11.37  0.63  1.26
```

Reading, per axis, with the number of points used:

- Member axis, series `sub067, sub106, mem1279, mem2787, mem5933` (5 points, 4 steps with axis ratios 1.98, 2.00, 2.18, 2.40): TOTAL 1.41, 1.78, 1.81, 2.27. Stage maxima: map 1.39, 1.64, 1.81, 2.61; backing-spec-count 1.34, 1.41, 1.97, 2.74; emission 1.34, 1.59, 1.87, 2.60; runtime-backing 1.61, 2.90, 2.27, 2.43; extract 1.43, 1.82, 1.70, 2.00. Values above 2.5 occur once per stage (the last step for map, backing-spec-count, emission; the second step for runtime-backing, whose neighbours are 1.61 and 2.27), never on two consecutive doublings, so rule S is not met by any stage. The upward trend of map, backing-spec-count and emission is real and is explained below as a per-member cost that depends on the package mix, not as a data-structure effect.
- Class axis, series `sub067, sub106, sub259, sub536, stdlib` (5 points, axis ratios 1.58, 2.44, 2.07, 1.93): the only values above 2.5 are single steps at sub106 to sub259 (extract 3.79, map 5.22, backing-spec-count 5.34, emission 5.23, runtime-backing 8.42, attribution 2.72), exactly the step where members grow 7.1 times; the neighbouring steps are 1.1 to 1.7. Not two consecutive doublings. Per member allocation of map: 13.7 KB (mem1279), 12.2 (mem2787), 19.7 (sub259), 17.5 (sub536), 17.1 (mem5933), 15.8 (stdlib): not monotone in size, so it follows the package mix (generic extension-heavy `kotlin/collections` costs more per member), not the size.
- Mixed class-axis series including arrow-core (arrow-annotations to stdlib, 7 points): the arrow-annotations step (4 to 67 classes) and the arrow-core step are dominated by fixed per-derivation cost and by different library composition (arrow-core: 43 units for 164 classes, a heavy runtime-backing share at 37.6 KB per member against 12 for stdlib); no consecutive-doubling pattern.
- Per-unit allocation falls with size for the units-driven stages (attribution 54, 38, 56, 35, 29, 24 KB per unit for sub067 to stdlib; explode and jar-write stay at 15 to 22 KB per work file at every point), the signature of linear cost with fixed overhead, not of superlinear cost.

### Controlled one-dimension sweeps (the narrower probe)

Synthetic jars compiled with kctfork, one dimension grown at a time, 5 sizes (4 doublings), minimum of 3 warm allocation figures per stage, same harness (`PipelineStageProbeSweep`). Shapes: `facade` (N top-level extension functions in one file), `classes` (N/10 classes of 10 members), `oneclass` (one class, N members: N/2 functions + N/2 properties), `entries` (N empty classes, no members), `nested` (one outer class with N nested classes), `enum` (one enum class with N entries), `overloads` (N same-named top-level functions of one name with six parameters over four types). Ratio per doubling of allocation, per stage, in consecutive pairs:

```
== facade
n: [250, 500, 1000, 2000, 4000]  members: ['250', '500', '1000', '2000', '4000']  classes: ['0', '0', '0', '0', '0']  units: ['1', '1', '1', '1', '1']
  extract              alloc MB      9.01     16.21     29.49     56.22    109.27   ratio/doubling 1.80 1.82 1.91 1.94
  explode              alloc MB      0.09      0.05      0.05      0.05      0.05   ratio/doubling 0.51 1.00 1.00 1.02
  map                  alloc MB      5.92     11.82     23.37     45.01     86.98   ratio/doubling 2.00 1.98 1.93 1.93
  backing-spec-count   alloc MB      7.83     15.65     30.20     59.99    119.82   ratio/doubling 2.00 1.93 1.99 2.00
  emission             alloc MB     11.52     21.82     42.40     82.33    163.04   ratio/doubling 1.89 1.94 1.94 1.98
  sidecar-guard        alloc MB      0.01      0.01      0.01      0.01      0.01   ratio/doubling 1.00 1.00 1.00 1.00
  runtime-backing      alloc MB      1.69      3.32      6.56     12.65     24.86   ratio/doubling 1.97 1.97 1.93 1.97
  attribution          alloc MB      0.04      0.06      0.09      0.17      0.32   ratio/doubling 1.49 1.66 1.80 1.89
  mrjar-patch          alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  jar-write            alloc MB      0.12      0.12      0.12      0.12      0.12   ratio/doubling 1.00 1.00 1.00 1.00
  TOTAL                alloc MB     36.23     69.06    132.29    256.54    504.47   ratio/doubling 1.91 1.92 1.94 1.97

== classes
n: [250, 500, 1000, 2000, 4000]  members: ['250', '500', '1000', '2000', '4000']  classes: ['25', '50', '100', '200', '400']  units: ['25', '50', '100', '200', '400']
  extract              alloc MB      8.01     14.99     29.09     57.19    112.92   ratio/doubling 1.87 1.94 1.97 1.97
  explode              alloc MB      0.62      1.23      2.45      4.87      9.73   ratio/doubling 1.97 1.99 1.99 2.00
  map                  alloc MB      3.85      7.70     15.28     29.72     59.17   ratio/doubling 2.00 1.98 1.95 1.99
  backing-spec-count   alloc MB      0.12      0.24      0.49      0.97      1.69   ratio/doubling 2.00 2.00 2.00 1.74
  emission             alloc MB      3.32      6.59     13.17     26.28     51.87   ratio/doubling 1.98 2.00 2.00 1.97
  sidecar-guard        alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  runtime-backing      alloc MB      0.05      0.09      0.18      0.32      0.65   ratio/doubling 1.91 1.95 1.83 2.00
  attribution          alloc MB      0.51      1.01      2.02      3.97      7.86   ratio/doubling 1.99 1.99 1.97 1.98
  mrjar-patch          alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  jar-write            alloc MB      1.09      2.14      4.24      8.19     15.92   ratio/doubling 1.96 1.98 1.93 1.94
  TOTAL                alloc MB     17.57     33.99     66.90    131.53    259.81   ratio/doubling 1.93 1.97 1.97 1.98

== oneclass
n: [250, 500, 1000, 2000, 4000]  members: ['250', '500', '1000', '2000', '4000']  classes: ['1', '1', '1', '1', '1']  units: ['1', '1', '1', '1', '1']
  extract              alloc MB      4.59      8.08     15.17     29.40     57.47   ratio/doubling 1.76 1.88 1.94 1.95
  explode              alloc MB      0.07      0.05      0.05      0.05      0.05   ratio/doubling 0.64 1.00 1.00 1.00
  map                  alloc MB      1.94      3.88      7.75     15.51     31.04   ratio/doubling 2.00 2.00 2.00 2.00
  backing-spec-count   alloc MB      0.09      0.19      0.36      0.73      1.46   ratio/doubling 1.99 1.96 2.00 2.01
  emission             alloc MB      1.59      3.15      6.28     12.54     25.04   ratio/doubling 1.98 1.99 2.00 2.00
  sidecar-guard        alloc MB      0.01      0.01      0.01      0.01      0.01   ratio/doubling 1.00 1.00 1.00 1.00
  runtime-backing      alloc MB      1.21      2.39      4.74      9.47     18.49   ratio/doubling 1.98 1.98 2.00 1.95
  attribution          alloc MB      0.22      0.42      0.82      1.62      3.24   ratio/doubling 1.92 1.96 1.98 2.00
  mrjar-patch          alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  jar-write            alloc MB      0.08      0.08      0.08      0.08      0.08   ratio/doubling 1.00 1.00 1.00 1.00
  TOTAL                alloc MB      9.79     18.24     35.25     69.40    136.88   ratio/doubling 1.86 1.93 1.97 1.97
```

```
== entries
n: [1000, 2000, 4000, 8000, 16000]  members: ['0', '0', '0', '0', '0']  classes: ['1000', '2000', '4000', '8000', '16000']  units: ['1000', '2000', '4000', '8000', '16000']
  extract              alloc MB     80.13    159.82    334.52    732.19   1719.66   ratio/doubling 1.99 2.09 2.19 2.35
  explode              alloc MB     22.17     44.33     88.63    177.27    354.61   ratio/doubling 2.00 2.00 2.00 2.00
  map                  alloc MB      4.49      4.99      9.81     19.65     39.36   ratio/doubling 1.11 1.97 2.00 2.00
  backing-spec-count   alloc MB      1.52      2.82      5.65     11.30     22.59   ratio/doubling 1.85 2.00 2.00 2.00
  emission             alloc MB     19.55     36.73     73.46    146.94    294.07   ratio/doubling 1.88 2.00 2.00 2.00
  sidecar-guard        alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  runtime-backing      alloc MB      1.62      3.24      6.47     12.93     25.86   ratio/doubling 2.00 2.00 2.00 2.00
  attribution          alloc MB      8.81     17.55     35.07     70.06    140.20   ratio/doubling 1.99 2.00 2.00 2.00
  mrjar-patch          alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  jar-write            alloc MB     39.41     78.83    157.71    315.47    631.03   ratio/doubling 2.00 2.00 2.00 2.00
  TOTAL                alloc MB    177.70    348.31    711.33   1485.81   3227.39   ratio/doubling 1.96 2.04 2.09 2.17

== nested
n: [250, 500, 1000, 2000, 4000]  members: ['250', '500', '1000', '2000', '4000']  classes: ['251', '501', '1001', '2001', '4001']  units: ['1', '1', '1', '1', '1']
  extract              alloc MB     35.16     69.68    138.83    280.67    576.35   ratio/doubling 1.98 1.99 2.02 2.05
  explode              alloc MB      5.65     11.26     22.48     44.88     89.68   ratio/doubling 1.99 2.00 2.00 2.00
  map                  alloc MB      1.41      2.74      4.44      8.86     17.61   ratio/doubling 1.94 1.62 2.00 1.99
  backing-spec-count   alloc MB      0.37      0.72      1.33      2.65      5.27   ratio/doubling 1.98 1.84 1.98 1.99
  emission             alloc MB      4.51      8.84     17.65     34.29     68.49   ratio/doubling 1.96 2.00 1.94 2.00
  sidecar-guard        alloc MB      0.00      0.01      0.01      0.00      0.00   ratio/doubling 1.14 0.99 0.87 1.00
  runtime-backing      alloc MB      6.82     13.59     26.40     52.21    104.41   ratio/doubling 1.99 1.94 1.98 2.00
  attribution          alloc MB      0.48      0.95      1.88      3.82      7.65   ratio/doubling 1.96 1.98 2.04 2.00
  mrjar-patch          alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  jar-write            alloc MB      5.03      9.95     19.81     39.60     79.08   ratio/doubling 1.98 1.99 2.00 2.00
  TOTAL                alloc MB     59.42    117.74    232.83    466.97    948.53   ratio/doubling 1.98 1.98 2.01 2.03

== enum
n: [125, 250, 500, 1000, 2000]  members: ['0', '0', '0', '0', '0']  classes: ['1', '1', '1', '1', '1']  units: ['1', '1', '1', '1', '1']
  extract              alloc MB      1.38      1.75      2.48      3.76      6.56   ratio/doubling 1.27 1.41 1.52 1.74
  explode              alloc MB      0.05      0.06      0.07      0.05      0.05   ratio/doubling 1.17 1.29 0.65 1.00
  map                  alloc MB      0.03      0.06      0.11      0.22      0.44   ratio/doubling 1.99 1.95 2.01 2.01
  backing-spec-count   alloc MB      0.01      0.01      0.03      0.06      0.11   ratio/doubling 2.18 2.10 2.01 2.01
  emission             alloc MB      0.72      1.33      2.54      4.99      9.89   ratio/doubling 1.85 1.91 1.96 1.98
  sidecar-guard        alloc MB      0.01      0.01      0.01      0.01      0.01   ratio/doubling 1.00 1.00 1.00 1.00
  runtime-backing      alloc MB      0.43      0.80      1.53      2.93      5.83   ratio/doubling 1.87 1.91 1.92 1.99
  attribution          alloc MB      0.07      0.12      0.21      0.40      0.77   ratio/doubling 1.66 1.80 1.89 1.96
  mrjar-patch          alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  jar-write            alloc MB      0.10      0.10      0.10      0.10      0.10   ratio/doubling 1.00 1.00 1.00 1.00
  TOTAL                alloc MB      2.78      4.23      7.07     12.51     23.77   ratio/doubling 1.52 1.67 1.77 1.90

== overloads
n: [250, 500, 1000, 2000, 4000]  members: ['250', '500', '1000', '2000', '4000']  classes: ['0', '0', '0', '0', '0']  units: ['1', '1', '1', '1', '1']
  extract              alloc MB      9.10     17.19     33.26     64.80    126.54   ratio/doubling 1.89 1.93 1.95 1.95
  explode              alloc MB      0.09      0.05      0.05      0.05      0.05   ratio/doubling 0.50 1.00 1.00 1.02
  map                  alloc MB      7.01     14.58     28.61     58.75    110.90   ratio/doubling 2.08 1.96 2.05 1.89
  backing-spec-count   alloc MB      6.72     14.21     27.67     56.41    109.16   ratio/doubling 2.12 1.95 2.04 1.93
  emission             alloc MB      8.33     17.29     33.82     68.98    135.07   ratio/doubling 2.08 1.96 2.04 1.96
  sidecar-guard        alloc MB      0.01      0.01      0.01      0.01      0.01   ratio/doubling 1.00 1.00 1.00 1.00
  runtime-backing      alloc MB      1.54      3.22      6.19     12.92     24.22   ratio/doubling 2.09 1.93 2.09 1.87
  attribution          alloc MB      0.03      0.04      0.07      0.12      0.22   ratio/doubling 1.40 1.57 1.73 1.84
  mrjar-patch          alloc MB      0.00      0.00      0.00      0.00      0.00   ratio/doubling 1.00 1.00 1.00 1.00
  jar-write            alloc MB      0.12      0.12      0.12      0.12      0.12   ratio/doubling 1.00 1.00 1.00 1.00
  TOTAL                alloc MB     32.94     66.70    129.79    262.16    506.29   ratio/doubling 2.02 1.95 2.02 1.93
```

Every stage in every shape sits at 1.9 to 2.1 per doubling except two entries that are named below: `extract` on `entries` (1.99, 2.09, 2.19, 2.35, rising) and `extract` on `enum` (1.27, 1.41, 1.52, 1.74, rising towards 2 from below, i.e. a shrinking fixed cost, not superlinear). `map` on `entries` starts at 1.11 and 1.97 (fixed cost), then 2.00. The `overloads` shape is the same-name-collision shape of the earlier merge defect: map stays at 2.08, 1.96, 2.05, 1.89, so the collision merge is linear after the earlier fix.

### Stage verdicts (rule: classification by the numbers above)

Stage extract: linear on members (1.43, 1.82, 1.70, 2.00) and on classes in every synthetic shape except `entries`, where it is mildly superlinear (2.35 at 8000 to 16000); the cause of that one is named in the next section.
Stage explode: linear (class axis 1.93, 2.01, 2.01, 1.93; `entries` sweep 2.00 at every doubling; 15 to 22 KB per work file at every point).
Stage map: linear (every isolated dimension 1.9 to 2.1; wall ratio arrow-core to stdlib 4.08 first run and 2.50 second run for 6.29 times the classes, against 14 times in the earlier census: the collision-merge defect is gone).
Stage backing-spec-count: linear (isolated dimensions 1.9 to 2.1; per-member cost follows package mix like map).
Stage emission: linear (isolated dimensions 1.9 to 2.1; 4-worker busy time balanced, see emission section).
Stage runtime-backing: linear (isolated dimensions 1.9 to 2.1, `nested` 1.94 to 2.00; real series 2.90, 2.27, 2.43 never above 2.5 twice in a row; per-member allocation 5.9 to 12.6 KB varies with the spec mix, 37.6 KB for arrow-core).
Stage attribution: linear in units (isolated dimensions 1.97 to 2.04; per-unit allocation falls from 54 to 24 KB with size).
Stage jar-write: linear in files (`entries` sweep 2.00; 19.5 to 22 KB per work file at every point).
Stage sidecar-guard and mrjar-patch: constant and at most 0.3 ms (the guard is a lazy early-exit walk; stdlib has one `META-INF/versions` class, arrow-core none), not part of any ratio.

Wall share rule for naming a cause (a stage whose wall share of the warm stdlib derivation grows between arrow-core and stdlib by more than 1.5 times the class-count ratio, i.e. a wall ratio above 9.44): no stage meets it (largest real stage ratios: backing-spec-count 5.33 and attribution 5.94 first run; 6.95 and 4.42 second run). `mrjar-patch` shows a ratio of 12 only because it goes from 0.0 to 0.2 ms.

Warm stdlib wall split (median of 5, first run, 1 emission worker, total 968.7 ms; 845.8 ms with 4 emission workers): extract 150.5 (15.5 percent), explode 130.3 (13.4), map 60.3 (6.2), backing-spec-count 67.2 (6.9), emission 192.3 (19.9), sidecar-guard 0.3, runtime-backing 140.1 (14.5), attribution 56.8 (5.9), mrjar-patch 0.2, jar-write 170.8 (17.6). Census split for comparison (before the three fixes): extract 386, explode 191, mapping 388, emission 351, allFor 80, backing 426, attribution 89, jar write 216, total about 2127 ms. What moved: mapping 388 to 60 ms (the facade collision merge and interning), backing 426 to 140 (single read-write), emission 351 to 192, extract 386 to 150, total 2127 to 969 ms (2.2 times). Explode and jar-write did not move (and are linear, about 31 percent of the warm derivation together).

## Named causes and the narrower probes

No stage meets rule S (two consecutive doublings above 2.5) and no stage meets the wall-share growth trigger, so no cause is *required*. The narrower sweep above was run for every stage anyway, and two data-structure or repeated-work findings came out of it. Both were found by counters and in-process variants, not by reading alone (the grep hit that suggested the first one is labelled a hypothesis until the probe).

Cause: repeated list copy in the extraction loop, `kettle-metadata-frontend/.../MetadataModuleExtractor.kt`, `processEntries` (`val rest = remaining.drop(1)` per entry inside a `tailrec` function over the list of internal names): `drop(1)` allocates a new list per entry, so n entries copy about n squared over 2 references. Hypothesis from the `entries` sweep (extract 1.99, 2.09, 2.19, 2.35 per doubling, rising; every other stage flat at 2.00); measured by the scratch variant `probeLinearLoop` (`subList(1, size)` instead of `drop(1)`), allocation of the whole extraction, n = entries: 1000: 41 MB against 39 MB (saved 2 MB); 4000: 190 against 158 (32 MB); 16000: 1146 against 634 (512 MB saved, wall 584 to 305 ms in the second run); the saved bytes grow 16 times per 4 times the entries, i.e. quadratically. Real stdlib (1033 entries): 212 against 210 MB, wall 79.7 against 77.7 ms (0.2 percent of the warm derivation); arrow-core 37 against 37 MB. Proposed shape: iterate the names with an index or a plain `for`, no per-entry list copy. Verdict under the rule: extract on `entries` tops out at 2.35 (below 2.5) and the recoverable wall is 0.2 percent (below 3), so DROP; recorded as an accepted entry with its number.

Cause: every target class is read from the jar and parsed twice by the extractor, `MetadataModuleExtractor.kt`, `localAliasesOf` (alias pre-pass: `index.bytesOf` + `MetadataReader.read` for every class of the target) and then `processEntries` (the same two calls again for the same class). Measured by counters in the scratch copy (not by reading): per derivation of stdlib `extract.prepass.parse` 1033 and `extract.main.parse` 1033; arrow-core 164 and 164. `ClasspathIndex.bytesOf` served 2401 reads for 1033 distinct classes in the stdlib derivation (histogram reads per class to classes: 2 reads 724, 3 reads 297, 4 reads 6, 6 reads 5, 8 reads 1) and 407 reads for 174 distinct classes in arrow-core (1: 10, 2: 106, 3: 53, 4: 3, 6: 1, 8: 1); the third read of 297 stdlib classes is a hypothesis (the second `ClasspathIndex` that `assemble` builds for `RuntimeBackingPass`/`TastyAttributionPass` external lookups, which for stdlib contains the target itself; not separately counted). In-process variant `probeReuse` (the pre-pass keeps the parsed `KotlinClassFile` per class and the main loop reuses it), the whole of `extractFrom` (index + pre-pass + main), median of 5 after 3 warm-up: stdlib 143.0 to 110.5 ms in the first run (recoverable 32.6 ms = 3.26 percent of that run's 1000.3 ms warm derivation) and 144.9 to 89.3 ms in the repeat at lower load (55.6 ms = 6.76 percent of 821.8 ms); arrow-core 50.8 to 34.5 ms (4.79 percent) and 33.6 to 18.4 ms (8.31 percent); allocation 361 to 243 MB (stdlib), 74 to 47 MB (arrow-core). Cost of the variant: retained heap after extraction rises from 15 to 39 MB for stdlib (3 to 8 MB for arrow-core), because every parsed class stays alive until extraction ends. Proposed shape: parse once and share, or make the pre-pass collect only the alias facts of the file-facade and multi-file-part classes it needs (it ignores every other class) and skip the others after a cheap kind check. Verdict: W met in both runs.

Stage extract otherwise: linear (see above); `localAliasesOf` alone is 43 to 61 ms and 118 MB for stdlib (about 30 to 40 percent of extraction), which is what the parse-once variant removes.

Items the census left open:

(a) one directory listing for the four work-directory walks. Counters on a stdlib derivation: `walk.guard` 1, `walk.findSidecars` 1, `walk.attribution` 1, `walk.jarWrite` 1, plus `walk.mrjar` 1 over the `META-INF/versions` subtree only (arrow-core: no mrjar walk). In-process variant (four `Files.walk` replaced by one listing plus in-memory filters), median of 9 after 3 warm-up, stdlib 1608 files: four walks 41.8 ms, one listing 12.4 ms, recoverable 29.4 ms = 2.88 percent of the 1022.6 ms warm derivation (first run); repeat at lower load 37.6, 11.9, 25.6 ms = 2.75 percent of 932.7 ms; arrow-core 267 files: 3.8 ms = 1.72 percent and 4.2 ms = 2.03 percent. The earlier phase measured 2.88 percent. Three readings, all below 3 percent: DROP.

(b) parallel extraction and mapping. Scratch variants, 4 and 8 workers: extraction by partitioning the internal-name list per worker (each worker with its own `MetadataModuleExtractor` over the shared `ClasspathIndex`, the pre-pass done once serially; an upper bound, the partial modules are not merged), mapping by partitioning `KModule.files` per worker (each chunk through its own `mapped()`, an upper bound: no cross-file merge). Stdlib, median of 5 after 2 warm-up: extraction 136.1 ms serial to 86.1 (4 workers) and 76.0 (8); mapping 48.1 to 21.7 and 20.7; upper bound of the gain 76.3 ms (9.1 percent of the 842.6 ms warm derivation) at 4 workers and 87.4 ms (10.4 percent) at 8; repeat at lower load 99.8 ms = 11.2 percent (4 workers), 105.0 ms = 11.8 percent (8). Arrow-core: 17.1 ms = 8.8 percent and 16.1 ms = 8.2 percent at 4 workers. W met as an upper bound; the real gain is smaller (merge, shared diagnostics ordering, the serial pre-pass of 43 to 61 ms stays). Shared objects between per-class extractions and per-file mappings (read from source, grep for `var`, `mutable*`, `HashMap`, `lazy`):
  - `ClasspathIndex.cache`: `ConcurrentHashMap` with `computeIfAbsent`; the mapping function does not call back into `resolve`, so it is safe as it stands. The `entries` map and `roots` are immutable after `of()`. `bytesOf` opens a `ZipFile` per call: thread-safe.
  - `MetadataDiagnostics.items`: a plain `mutableListOf`, shared by `MetadataTypeMapperImpl`, `MetadataMemberExtractor` and `MetadataClassExtractor`: NOT thread-safe, and the order of the diagnostics list is part of the output (`MetadataExtractionResult.diagnostics`, printed by `ConsumerMain`); parallel extraction needs a synchronized sink and a deterministic merge order.
  - Local state of `extract`: `groups` (`LinkedHashMap` of file groups, multi-file-class parts of one facade are accumulated across separate classes), `tooNewMvWarned` (a `var`, emits one module-level diagnostic): shared mutable, must become per-worker plus an ordered merge.
  - `localAliases` (built by the pre-pass): read-only afterwards, safe to share.
  - `MetadataClassExtractor`/`MetadataMemberExtractor`/`MetadataTypeMapperImpl`: no `var` or mutable collection fields found; the per-class `by lazy { InheritedPropertyNames.of(...) }` is a local, default-synchronized lazy.
  - Mapping: `KotlinToScala3Mapper` per `mapped()` call holds `unsupported: MutableList`, `refusedNestedTypeNames: MutableSet` and `topLevelDeclsByFullName: var Map`; `file.toScala3()` appends to the first two and `refuseAndAbortIfUnrepresentable` READS `refusedNestedTypeNames` for references into other files, so the refusals of a file depend on which other files were mapped before it: per-file parallel mapping changes outputs unless the refused-name set is computed first. `mergeCrossFileToplevelCollisions` and `relocateCompanionNamedFactories` are whole-module passes and stay serial.
  - `KFileDecl.facadeBaseName` is a `by lazy` (synchronized by default), safe.
  The two dashboard decisions of the same names are answered accept; this plan records the measurement only.

(c) one cold JVM per derived jar. `ConsumerMain` cold wall (JVM start to exit, median of 3, `java -cp <test runtime classpath>`): stdlib 2.45, 2.43, 2.30 s; arrow-core 1.00, 0.97, 0.99 s; arrow-annotations (4 classes) 0.36, 0.37, 0.36 s; `java -version` alone 0.05 s. A 4-class jar already costs about 0.35 s per process (class loading and cold JIT; the warm in-process derivation of it is 9 ms), consistent with the census figure of about 300 ms. Jars per build: in the sbt override (`KettleClasspathOverride.scala`, `Fork.java(ForkOptions(), args)`), the Mill override (`Jvm.callProcess`) and the Gradle transform (`execOperations.javaexec` inside `KettleDerivedJarTransform.transform`) one JVM is started per jar that misses the cache; each process indexes the FULL original classpath (sbt, Mill) or the artifact's own dependencies plus the resolution classpath (Gradle). In-process variant: three Kotlin jars of the Arrow classpath (arrow-annotations, arrow-atomic, arrow-core) derived by `ConsumerMain` in three processes 1.75, 1.81, 2.06, 1.91, 1.66 s (median 1.81 s) against one process doing the three in sequence 0.99, 1.01, 1.02, 0.96, 0.98 s (median 0.99 s): 0.82 s saved on a cold cache, taken at load 40 to 110 so absolute values are inflated, the ratio is the finding. Against the warm stdlib derivation (about 0.97 s) that is far above the 3 percent line. It applies to cache misses only (once per jar per Kettle and Scala version); Gradle runs one transform per artifact, so batching there needs a different architecture. W met; behaviour change, gated by the dashboard decision.

Index built twice per derivation (`extractFrom` and `assemble` each call `ClasspathIndex.of`): `of(classpath)` is 0.2 ms for stdlib and 0.3 ms for the three arrow roots (0.02 and 0.13 percent); a synthetic 120-jar classpath takes 12.8 ms per build (about 1.5 percent of a warm stdlib derivation, once wasted). Below 3 percent: DROP.

## Lost-work checks

### Derived-jar cache (driven the way the sbt and Mill overrides do: classify, `contentHash`, `lookup`, on miss derive and `store`)

Test first: `PipelineCacheProbe` was written before reading how often the overrides hash, with the expectation 1 derivation per distinct jar, 0 in a second evaluation and 1 `contentHash` per jar per evaluation. RED/GREEN record: the derivation assertions held, the hash assertion failed (`$SCRATCH/218-01-probe-cache.log`, `BUILD FAILED`, `AssertionFailedError: contentHash computations per jar per evaluation ==> expected: <[1]>`): each jar is hashed twice per evaluation because one evaluation calls `substitute` once for `Compile` and once for `Runtime` (sbt) or for `compileClasspath` and `runClasspath` (Mill), and each call hashes every non-runtime Kotlin jar (read in `KettleClasspathOverride.scala` of both plugins: `DerivedJarCache.contentHash(f)` then `cache.lookup`). Measured on the classpath arrow-core, arrow-annotations, arrow-atomic, stdlib (stdlib is classified as a runtime jar and skipped):

| evaluation | derivations (per jar) | `contentHash` calls (per jar) |
|---|---|---|
| 1, cold cache, two scopes | 3 (1, 1, 1) | 6 (2, 2, 2) |
| 2, same process | 0 | 6 |
| 3, second process on the same cache | 0 | 6 (total wall 67 ms for 6 hashes and 6 lookups) |

`contentHash` warm: arrow-core (746,946 B) 0.4 ms, stdlib (1,906,807 B) 1.0 ms; the census cold first call was 20 ms. So the hash is repeated 2 times per jar per evaluation, about 2 ms per evaluation for three jars (0.1 percent of one warm stdlib derivation): not wasteful enough. Derivations are not repeated: 1 per distinct jar, 0 afterwards, 0 from a second process. Same input derived twice by two layers: within one process the `Compile` pass derives and stores, the `Runtime` pass hits; Gradle does not use `DerivedJarCache` (it relies on `@CacheableTransform` and Gradle's own transform cache, input artifact content hash), so the two caches never see the same jar in one build tool. Unproven: whether `Compile` and `Runtime` tasks can run concurrently and both miss the empty cache (then both derive, `store` is an atomic move, so correctness holds); that needs real sbt and Mill runs. What the existing tests pin (read, not run): `SbtPluginCacheNoOpTest` and `MillPluginCacheNoOpTest` (tag `external-launcher`, 3 sequential real invocations on one `KETTLE_CACHE_DIR`: cold derives with the miss line and the `Kettle: derived ` banner, warm is a no-op with the hit line, no banner, identical cached jar by last-modified time and SHA-256, and a run after deleting the cache re-derives under the same key), `DerivedJarCacheTest` (unit level). Gradle, sbt and Mill cold and warm build runs: not measured locally (they need those builds; CI lanes).

### Class-file and zip reads per derivation (counters in the scratch copy; stdlib, one derivation; arrow-core in brackets)

| site | count | verdict |
|---|---|---|
| `ZipFile` opens (`kettle-util` `ZipFile` constructor, all call sites) | 2405 (415) | the next row plus four (two index table-of-contents passes, the explode, one more) |
| `ClasspathIndex.bytesOf` / `readBytes` (each call opens the jar) | 2401 reads, 1033 distinct classes (407, 174) | 724 classes read twice, 297 three times, 12 more than three times (maximum 8: `kotlin/io/path/PathsKt__PathUtilsKt`); the double read is the extractor pre-pass plus main loop, see above (KEEP) |
| per-read open versus one open, in-process (2401 reads) | 74.4 against 54.0 ms, 20.5 ms recoverable = 2.3 percent of a 880 ms warm derivation (repeat at load 20 to 30; the loaded first reading was 16.5 ms) | DROP (below 3 percent; the earlier phase measured 0.77 percent for 1033 reads); would halve if the double parse is removed |
| `RuntimeBackingPass` `ClassFileStore.read` (disk reads) | 504 reads, 504 distinct (87, 87) | once per class, no lost work, as planned after the earlier single read-write change |
| `TastyAttributionPass` class-file reads | 494 reads for 293 classes (69 for 43): 201 patched classes (26 in arrow-core) are read twice (`hasTastyAttribute(Files.readAllBytes(classFile))` then `Files.readAllBytes(classFile)` again in the `else` branch) | second read costs 8.4 ms for stdlib = 0.95 percent of 880 ms: DROP |
| `TastyAttributionPass` `.tasty` reads | 293 (43) | once per unit |
| `Files.walk` of the work directory | 4 full-or-lazy walks plus 1 on the `META-INF/versions` subtree | 2.75 to 2.88 percent recoverable, DROP |

### Parallel emission

The earlier audit covered `writeTo` and `allFor`. What it did not cover, checked here:
- `specsFor`: in production `RuntimeBackingSpec.allFor(unit)`, a function of one unit; the list is computed once per unit before the emission guard (pinned by `SpecComputationCountTest`). No static mutable state found in `kettle-tasty-emitter`, `kettle-mapper`, `kettle-model` or `kettle-util` main sources (no top-level mutable collection, no `ConcurrentHashMap`, `synchronized`, `AtomicInteger`, `ThreadLocal`; the mutable collections are locals of single calls).
- `module.mapped()` result: `MappedUnit` and its unit are data classes read by exactly one task each; the per-unit outputs are disjoint: 293 distinct `classPath` values for 293 units (stdlib), 43 for 43 (arrow-core), so the `Files.notExists(work.resolve(unit.classPath))` check before the write has no cross-unit race.
- `beforeEmission`: a test hook, default no-op, not used in production.
- `ClassFileStore`: not referenced by the emitter (only by `RuntimeBackingPass`, which creates one per `run` and runs after emission on one thread).
- Byte identity at 1, 2, 4, 8 workers on current main: stdlib jar SHA-256 prefix `20f4d3c310a5` and the SHA-256 of every one of the 293 `.tasty` files identical for all four worker counts; arrow-core jar `d13c58bb0060` and all 43 `.tasty` identical (`raw218/lostwork-emission.txt`, `identicalToWorkers1=true` on all 8 rows).
- Idle-worker evidence, fixed pool of 4 over the 293 stdlib units, median of 5 after 2 warm-up (second run, load 44 to 69): wall 56.8 ms, busy per thread 55.9, 55.9, 56.2, 56.4 ms (spread 0.5 ms, units per thread 23, 72, 98, 100), the single-worker emission 198.3 ms; 8 workers 56.8 ms (no gain), longest first ordering 57.4 ms (4 workers) and 52.4 ms (8): recoverable 0.01 to 0.42 percent of the warm derivation. First run at higher load: busy 80.9, 81.3, 82.3, 83.0 ms, wall 83.8 ms, same picture. Arrow-core: wall 11.4 ms, busy 8.6, 8.7, 10.4, 11.2. The longest single unit is 42.5 ms against 166.5 ms total, so four workers can nearly saturate. In the production dispatcher (`Dispatchers.Default.limitedParallelism(4)`, units per distinct thread over the run): stdlib 59, 12, 97, 109, 16 (5 threads used over time, at most 4 concurrent), arrow-core 9, 17, 6, 11.

## Not measured, and unproven

- Gradle, sbt and Mill cold and warm build runs, and whether the sbt `Compile` and `Runtime` tasks can run concurrently and both miss the cache: not measured locally (need real builds; the existing external-launcher tests were read, not run).
- Wall figures of the `mem1279`, `mem2787`, `mem5933` points and of the cold-run table: taken inside a load spike, unusable; allocation figures of those points are valid. Wall shares in the rule come from the clean first run; the decision-relevant wall comparisons were repeated at lower load and both readings are quoted.
- Parallel extraction and mapping: upper bounds only (partitioned variants, outputs not merged and not compared with the serial output); the real gain is smaller by an unmeasured amount.
- The third read of 297 stdlib classes (in addition to the pre-pass and main loop reads) is a hypothesis (second `ClasspathIndex` of `assemble`), not counted separately.
- The per-member cost differences between package mixes (map 12 to 20 KB per member) are explained by composition (generic extension-heavy packages) from per-point figures, not isolated by a probe on a controlled member kind.
- `localAliasesOf` share of extraction (30 to 40 percent) is from one stage measurement (43 to 61 ms against 143 to 145 ms), not from a profile.
- The first synthetic sweep source (`facade`, `classes`, `oneclass`) was overwritten by the second shape set in the archived `PipelineStageProbeSweep.kt`; its output is kept in `raw218/sweep.tsv` and the table above.

## Decisions

Rule applied exactly as fixed in the plan (S: allocation ratio per doubling above 2.5 on two consecutive doublings; W: recoverable share of the warm stdlib derivation at least 3 percent from an in-process variant). No number was reinterpreted after it was seen.

DECISION extract: DROP (S) maximum 2.00 on the member axis; 2.35 on the 16000-entry sweep (one reading, below 2.5)
DECISION explode: DROP (S) 1.93 to 2.01 per doubling on the class axis, 2.00 on the entries sweep
DECISION map: DROP (S) 2.61 once (last member step), 1.81 before; isolated dimensions 1.9 to 2.1
DECISION backing-spec-count: DROP (S) 2.74 once, 1.97 before; isolated dimensions 1.9 to 2.1
DECISION emission: DROP (S) 2.60 once, 1.87 before; isolated dimensions 1.9 to 2.1
DECISION runtime-backing: DROP (S) 2.90 then 2.27 then 2.43, never two consecutive above 2.5; isolated dimensions 1.9 to 2.1
DECISION attribution: DROP (S) 2.72 once on the class axis, isolated dimensions 1.97 to 2.04
DECISION jar-write: DROP (S) 2.00 on the entries sweep, 2.0 to 2.2 on the class axis
DECISION extract-entries-list-drop: DROP (S) extract 2.35 at 16000 entries (not above 2.5), (W) 0.2 percent recoverable on stdlib; quadratic term is real (saved 2 MB, 32 MB, 512 MB at 1000, 4000, 16000 entries); accepted entry, fix is one line
DECISION walk-listing: DROP (W) 2.75 to 2.88 percent of the warm stdlib derivation (three readings, all below 3)
DECISION parallel-extract-map: KEEP (W) upper bound 9.1 to 11.2 percent at 4 workers; measurement result only, gated by the dashboard decision pipeline-parallel-extract-map (answered accept); shared mutable `MetadataDiagnostics`, `groups`, `tooNewMvWarned`, mapper `unsupported` and `refusedNestedTypeNames`
DECISION batch-jars-per-process: KEEP (W) 3 Kotlin jars 1.81 s to 0.99 s (0.82 s saved, about 0.35 s fixed cost per process); measurement result only, gated by the dashboard decision pipeline-batch-jars-per-process (answered accept); cache misses only, Gradle transform is per artifact
DECISION cache-lost-work: DROP (W) derivations 1 per distinct jar then 0 (also from a second process); contentHash 2 per jar per evaluation at 0.4 to 1.0 ms, about 0.1 percent
DECISION read-twice-extract-parse: KEEP (W) every target class read and parsed twice (1033 plus 1033 parses for stdlib); parse-once variant recovers 3.26 percent and 6.76 percent of the warm stdlib derivation (arrow-core 4.79 and 8.31 percent), at +24 MB retained heap
DECISION read-twice-attribution-class: DROP (W) 201 of 293 stdlib class files read twice in the attribution pass, second read 8.4 ms = 0.95 percent
DECISION read-twice-zip-open: DROP (W) 2401 per-read `ZipFile` opens for 1033 classes, 20.5 ms recoverable = 2.3 percent (earlier phase 0.77 percent for half the reads)
DECISION index-built-twice: DROP (W) `ClasspathIndex.of` twice per derivation costs 0.2 to 0.3 ms (0.02 to 0.13 percent); 12.8 ms (about 1.5 percent) for a synthetic 120-jar classpath
DECISION emission-idle-workers: DROP (W) busy per worker 55.9 to 56.4 ms of 56.8 ms wall; 8 workers 0.01 percent, longest-first 0.42 percent recoverable; jar and all `.tasty` identical at 1, 2, 4, 8 workers

KEEP lines for plan 218-02: `read-twice-extract-parse` (act), `parallel-extract-map` and `batch-jars-per-process` (measurement results; both gated by their accepted dashboard decisions). Open choices that need the user are on the dashboard: `extract-entries-list-drop-hygiene` and `extract-parse-once-shape`.
