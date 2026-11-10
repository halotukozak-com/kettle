# Phase 129 Gate Evidence: Two-Worktree Before/After + Derived-Jar Parity

PHASE_BASE: 7ec4b8fdd40a276533468d997e10fa5c55c8be26
PHASE_HEAD: d451bb4c0afaa01d302e5f05508e537331f1a239

PHASE_BASE is the parent of the first phase-129 `refactor(129-02)` commit (`cc2879d3^`), resolving to the
`docs(129-01): add plan summary` commit. PHASE_HEAD is `git rev-parse HEAD` at gate launch (the
`docs(129-02): add plan summary` commit).

## Closure derivation

Raw `project(":...")`/`kettleConsumerTool()` grep across every `build.gradle.kts`:

```
buildSrc:
kettle-compiler-plugin: project(":kettle-consumer") project(":kettle-metadata-frontend") project(":kettle-runtime") project(":kettle-testkit")
kettle-consumer-support:
kettle-consumer: project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-tasty-emitter") project(":kettle-util")
kettle-coroutines-runtime: kettleConsumerTool() project(":kettle-runtime") project(":kettle-testkit")
kettle-gradle-plugin: project(":kettle-consumer-support") project(":kettle-model") project(":kettle-testkit") project(":kettle-util")
kettle-mapper: project(":kettle-model") project(":kettle-util")
kettle-metadata-frontend: project(":kettle-model") project(":kettle-util")
kettle-model: project(":kettle-util")
kettle-runtime: kettleConsumerTool()
kettle-tasty-emitter: project(":kettle-consumer") project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-model") project(":kettle-testkit") project(":kettle-util")
kettle-testkit: project(":kettle-consumer") project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-model") project(":kettle-runtime") project(":kettle-tasty-emitter") project(":kettle-util")
kettle-util:
```

Walking the reverse-dependency graph from `kettle-tasty-emitter` (direct dependents: `kettle-consumer`,
`kettle-testkit`; `kettleConsumerTool()` counted as a dependency on `kettle-consumer`): the closure is
`kettle-tasty-emitter` itself, plus every module depending on it directly or transitively —
`kettle-consumer` (direct), `kettle-testkit` (direct), `kettle-runtime` (depends on `kettle-consumer` via
`kettleConsumerTool()`), `kettle-compiler-plugin` (depends on `kettle-consumer`/`kettle-testkit`/
`kettle-runtime`), `kettle-coroutines-runtime` (depends on `kettle-consumer` via `kettleConsumerTool()`,
plus `kettle-runtime`/`kettle-testkit`), and `kettle-gradle-plugin` (depends on `kettle-testkit`). No other
module (`kettle-mapper`, `kettle-metadata-frontend`, `kettle-model`, `kettle-util`, `kettle-consumer-support`)
depends on `kettle-tasty-emitter`.

**Re-derived set (7 modules, dependency order): `kettle-tasty-emitter kettle-consumer kettle-runtime
kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin`.** This matches the
roadmap's and the plan's own gate-definitions set exactly — no difference to disclose.

## Scala-leg check

```
kettleScalaLtsVersion=3.9.0
kettleScalaLatestVersion=3.9.0
```

Equal — single-leg matrix, no second `-PscalaTestVersion` leg needed.

## Commit list and per-commit attribution

`git log --format='%h %s' c7e81d79..PHASE_HEAD`:

```
d451bb4c docs(129-02): add plan summary
a58697b3 refactor(129-02): extract ValueClass, ValueClassMemberBridgeRoot, ValueClassErasureBridge and ModuleFacade arms of RuntimeBackingPass.run
40920740 refactor(129-02): extract DirectBoxBridgeRoot, CtorDefaultForward, EnumClass and SuspendForward arms of RuntimeBackingPass.run
cc2879d3 refactor(129-02): extract CaseClass, PlainAccessors, DefaultForward and OperatorAliasRoot arms of RuntimeBackingPass.run
7ec4b8fd docs(129-01): add plan summary
32ef115a docs(129-01): record pre-extraction kettle-tasty-emitter per-testcase baseline
bd2319df test(129-01): pin run() dispatch for DIRECT_BOX_BRIDGE, VALUE_CLASS and VALUE_CLASS_ERASURE_BRIDGE sidecars
204a5a0d test(129-01): pin run() dispatch for DEFAULT_FORWARD, CTOR_DEFAULT_FORWARD and OPERATOR_ALIAS sidecars
d6810251 docs(129): fix stale 6-module count in VALIDATION's sampling rate
06d6e284 docs(129): drop stray bytecode cache from phase scripts
5133bcdd docs(129): create phase plan
```

Counts: exactly 2 `test(129-01)` commits (`204a5a0d`, `bd2319df`) and exactly 3 `refactor(129-02)` commits
(`cc2879d3`, `40920740`, `a58697b3`); the rest are `docs(129...)` planning/bookkeeping commits.
Per-commit `git diff --name-only <sha>^ <sha>` attribution:

| Commit | Files changed |
|---|---|
| `cc2879d3` | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` |
| `40920740` | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` |
| `a58697b3` | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` |
| `204a5a0d` | `.../emitter/CtorDefaultForwarderRuntimeBackingTest.kt`, `.../emitter/DefaultForwarderRuntimeBackingTest.kt`, `.../emitter/OperatorAliasRuntimeBackingTest.kt` |
| `bd2319df` | `.../emitter/classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt`, `.../emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt`, `.../emitter/classfile/ValueClassRuntimeBackingSpecTest.kt` |

Each `refactor(129-02)` commit touches exactly `RuntimeBackingPass.kt`; each `test(129-01)` commit touches
exactly its own 3 pin test files. All sanity checks hold:

- `git merge-base --is-ancestor c7e81d79 PHASE_BASE` succeeds.
- `git diff --name-only c7e81d79 PHASE_BASE -- '*/src/*' '*.gradle.kts' buildSrc gradle.properties` lists
  exactly the 6 Plan 01 pin test files (confirmed byte-for-byte against the gate-definitions list).

## Scope guard and comment-hygiene

`git diff --name-status PHASE_BASE PHASE_HEAD -- '*/src/*' '*.gradle.kts' buildSrc gradle.properties`:

```
M	kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
```

Exactly the one expected line — no other `src`/build-script file changed between PHASE_BASE and
PHASE_HEAD.

Comment-hygiene guard (`grep -cE '[A-Z][A-Z0-9]+-[0-9]{2}|[Pp]hase [0-9]+|PHASE [0-9]+|[0-9]{2}-RESEARCH'`
over added (`^+`) lines):

- `RuntimeBackingPass.kt` diff, PHASE_BASE..PHASE_HEAD: **0**
- Pin test files diff, `c7e81d79..PHASE_BASE` (`'*/src/test/*'`): **0**

## Criterion 1/2 — independently re-proven on PHASE_HEAD

Re-run inside a fresh detached worktree at PHASE_HEAD (`arm_body_check.py PHASE_BASE --all`, re-derived
independently of the 129-02 SUMMARY's own claims):

```
ARM-BODY-IDENTICAL CaseClass lines=30
ARM-BODY-IDENTICAL PlainAccessors lines=19
ARM-BODY-IDENTICAL DefaultForward lines=27
ARM-BODY-IDENTICAL OperatorAliasRoot lines=17
ARM-BODY-IDENTICAL DirectBoxBridgeRoot lines=20
ARM-BODY-IDENTICAL CtorDefaultForward lines=20
ARM-BODY-IDENTICAL EnumClass lines=16
ARM-BODY-IDENTICAL SuspendForward lines=15
ARM-BODY-IDENTICAL ValueClass lines=29
ARM-BODY-IDENTICAL ValueClassMemberBridgeRoot lines=17
ARM-BODY-IDENTICAL ValueClassErasureBridge lines=19
ARM-BODY-IDENTICAL ModuleFacade lines=44
RUN-DISPATCH-ONLY arms=12 run_lines=84 max_indent=28
```

12/12 ARM-BODY-IDENTICAL lines, `RUN-DISPATCH-ONLY arms=12` with `max_indent=28` (<= 28). `run()` holds no
`BackingResult`, `RuntimeBacking.apply`/`verify`, `Files.write`/`readAllBytes`, `addPermittedSubclass`,
`for (parent`/`for (forwarder`, or `requireNotNull` token, has exactly 12 dispatch arms, and all 12
`apply<Variant>` functions are declared after `run()` in branch order.

Every `verbatim_markers.tsv` row through `verify_verbatim_move.py PHASE_BASE RuntimeBackingPass.kt
"<start>" "<end>"`:

```
CaseClass: VERBATIM 31 hits=1
PlainAccessors: VERBATIM 19 hits=1
DefaultForward: VERBATIM 28 hits=1
OperatorAliasRoot: VERBATIM 18 hits=1
DirectBoxBridgeRoot: VERBATIM 21 hits=1
CtorDefaultForward: VERBATIM 21 hits=1
EnumClass: VERBATIM 17 hits=1
SuspendForward: VERBATIM 16 hits=1
ValueClass: VERBATIM 30 hits=1
ValueClassMemberBridgeRoot: VERBATIM 18 hits=1
ValueClassErasureBridge: VERBATIM 20 hits=1
ModuleFacade: VERBATIM 39 hits=1
```

12/12 `hits=1`.

Metrics, PHASE_BASE vs PHASE_HEAD (`git show <ref>:<file> | wc -l`, max leading-space indent, `apply`
function count, ktlint):

| Metric | PHASE_BASE | PHASE_HEAD |
|---|---|---|
| File line count | 385 | 497 |
| Max leading-space indent | 48 | 28 |
| `grep -c '^    private fun apply'` | 0 | 12 |
| `ktlint RuntimeBackingPass.kt \| grep -c 'standard:'` | — | 0 |

All figures match the 129-02 SUMMARY's own reported values exactly — re-derived independently, not copied.

## Per-module before/after table (two detached worktrees, run one after the other)

`rm -rf ~/.kettle/consumer-cache` was run before each tree's sequence; the two sequences never overlapped
(BASE first, then HEAD, per `kettle-gradle-build-hygiene`'s shared-cache rule for `kettle-gradle-plugin`'s
`DerivedJarCache`/`defaultCacheRoot`).

| Module | BASE BUILD | HEAD BUILD | tests (base/head) | failures (base/head) | skipped (base/head) | Diff verdict |
|---|---|---|---|---|---|---|
| kettle-tasty-emitter | SUCCESSFUL (1m 42s) | SUCCESSFUL (2m 2s) | 746 / 746 | 0 / 0 | 0 / 0 | identical |
| kettle-consumer | SUCCESSFUL (19s) | SUCCESSFUL (35s) | 44 / 44 | 0 / 0 | 0 / 0 | identical |
| kettle-runtime | FAILED (4s) | FAILED (15s) | 35 / 35 | 4 / 4 | 0 / 0 | identical |
| kettle-testkit | SUCCESSFUL (5m 31s) | SUCCESSFUL (7m 34s) | 371 / 371 | 0 / 0 | 1 / 1 | identical |
| kettle-compiler-plugin | SUCCESSFUL (12m 6s) | SUCCESSFUL (14m 27s) | 666 / 666 | 0 / 0 | 0 / 0 | identical |
| kettle-coroutines-runtime | SUCCESSFUL (14s) | SUCCESSFUL (15s) | 15 / 15 | 0 / 0 | 0 / 0 | identical |
| kettle-gradle-plugin | FAILED (35m 25s) | FAILED (35m 43s) | 71 / 71 | 22 / 22 | 0 / 0 | identical |

All 7 modules: `diff base-<m>.cases head-<m>.cases` is empty (byte-identical `classname#name PASS/FAIL/SKIP`
lines). All 7 `BUILD` verdicts agree between the two trees. No module produced zero XML on either side.
`kettle-runtime`'s derivation task (`deriveStdlibJar`) restored `FROM-CACHE` on BASE but ran fresh on HEAD
(Gradle's own task-output build cache missed because the upstream `kettle-tasty-emitter`/`kettle-consumer`
jar inputs changed bytes between the two SHAs) — this does not affect the per-testcase or derived-jar
comparison, both of which are byte-identical regardless of cache hit/miss.

## Pin presence counts

`grep -c '#pass integration -- RuntimeBackingPass dispatches a .* PASS$'`:

- `base-kettle-tasty-emitter.cases`: **6**
- `head-kettle-tasty-emitter.cases`: **6**

All 6 of Plan 01's GREEN-first run() pins (DefaultForward, CtorDefaultForward, OperatorAliasRoot,
DirectBoxBridgeRoot, ValueClass, ValueClassErasureBridge) are present and PASS on both trees.

## Pre-existing failures/skips by name

- **`kettle-runtime` — 4 `DoubleResumeWithTest` failures** (`failure then success keeps the failure()`, `a
  single resume logs nothing()`, `resuming and also returning a value keeps the resumed value()`, `success
  then failure from a background thread()`). Identical on BASE and HEAD; the same cluster named in Phase
  128's gate evidence. Not caused by this phase.
- **`kettle-gradle-plugin` — 22 `FAILED` testcases**, rooted in the pre-existing `DerivedJarCache.Companion`
  Scala/Kotlin mismatch at `KettleClasspathOverride.scala:56` (the same cluster Phases 126-128 found and
  reproduced identically). Named testcases span `KettleKmpGroundTruthDualTargetTest`/
  `KettleKmpGroundTruthTest` (`initializationError`, `compileKotlinJvm FAILED`), `KettleDoctorCrossToolTest`,
  `MillBspExportProbeTest`, `MillPluginArrowValidationTest`, `MillPluginCacheNoOpTest`,
  `MillPluginHostileNeighborTest` (x2), `MillPluginPurityTest` (x2), `MillPluginSubstitutionTest`,
  `SbtBspExportProbeTest`, `SbtPluginArrowValidationTest`, `SbtPluginCacheNoOpTest`,
  `SbtPluginHostileNeighborTest` (x2), `SbtPluginPurityTest` (x2), `SbtPluginSubstitutionTest`,
  `SbtZincRecompileSetProbeTest`, `ScalaCliExportMillTest`, `ScalaCliExportSbtTest`. Identical on BASE and
  HEAD (byte-for-byte via the `.cases` diff).
- **`kettle-testkit` — 1 pre-existing `SKIP`**: `ContextReuseCanaryTest#wall clock - per-compile ContextBase
  versus shared ContextBase(Path)`, the Phase 46 dotc context-reuse spike's own disabled probe (`NO-GO`
  verdict, mechanism never applied repo-wide). Identical `SKIP` on both trees.

No module shows a failure or skip present on one tree and absent on the other. Zero regressions.

## Derived-jar parity

Paths (measured, matching the plan's expected paths):
`kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar`,
`kettle-coroutines-runtime/build/kettle-derived/kotlinx-coroutines-core-jvm-derived.jar`.

| Comparison | Entries | Result |
|---|---|---|
| `diff base-std.names head-std.names` | 1584 | empty — identical |
| `diff base-co.names head-co.names` | 1088 | empty — identical |
| `diff base-std.crc head-std.crc` | 1584 | empty — identical |
| `diff base-co.crc head-co.crc` | 1088 | empty — identical |

Both derived jars carry byte-identical entry-name lists and per-entry CRC32s across PHASE_BASE and
PHASE_HEAD, despite `kettle-runtime`'s `deriveStdlibJar` task missing Gradle's build cache on HEAD (see
above) and re-deriving from scratch: the real derivation pipeline (`ConsumerMain` ->
`DerivedJarAssembler` -> `TastyAttributionPass` -> `RuntimeBackingPass.run`) produces byte-identical output
whether or not the extraction landed.

## Foreign-dirty disclosure

At gate launch, `git status --short` showed only the two untracked IDE-scratch directories (`?? .metals/`,
`?? .openidea/`), matching the plan's planning-time baseline. The two detached worktrees were built from
committed SHAs (`git worktree add --detach <dir> <sha>`), so these — and any later foreign edits to the
live working tree — were never part of either tree; the gate's result is unaffected by them.

By the time the gate's two sequential tree runs finished (roughly 2 hours of wall-clock later),
`git status --short` in the main working tree showed **20** entries: the same 2 untracked IDE-scratch
directories, 1 new untracked production file (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/
ScalaRuntimeMemberNames.kt`), and 17 modified production files (`kettle-mapper/.../{CaseClassSynthesis,
ClassDefMapping,CompanionSynthesis,EnumSynthesis,FunctionMapping,ModuleMapping,Scala3TypeMapping}.kt`,
`kettle-tasty-emitter/.../classfile/{AsmBytecodeHelpers,CaseClassRuntimeBacking,ClassFileEditor,
CompanionFieldRuntimeBacking,EnumRuntimeBacking,PlainAccessorRuntimeBacking,RuntimeBackingSpecBuilders,
ValueClassRuntimeBacking}.kt`, `kettle-util/.../{Catching,Nullable}.kt`). Their on-disk mtimes
(12:55-13:36 CET) fall inside the gate's own run window, consistent with a live, concurrent session editing
the repo while this gate ran — not this plan's own work. None of these files was touched, staged, stashed,
or reverted by this plan; this evidence file and the plan's later REQUIREMENTS/ROADMAP/STATE commits are
each staged and committed by explicit pathspec only, per `shared-worktree-foreign-dirty-files`.

## Log and `.cases` paths

All under the session scratchpad's `129/` directory (`$S`):

- Per-module Gradle console logs: `$S/base-<module>.log`, `$S/head-<module>.log` (one per gate module).
- Per-module per-testcase listings: `$S/base-<module>.cases`, `$S/head-<module>.cases`.
- Derived-jar listings: `$S/base-std.names`, `$S/base-std.crc`, `$S/base-co.names`, `$S/base-co.crc` and
  the `head-*` equivalents.
- Verbatim-move proof script: `$S/run_verbatim.sh`.
- Base/head launch scripts: `$S/run-base-129.sh`, `$S/run-head-129.sh`.

## Cleanup

`git worktree remove --force` ran for both `wt-129-base` and `wt-129-head`; `git worktree list` afterward
shows only the main working tree (0 `wt-129-*` entries remain).

## Verdict

**PHASE_129 GATE: PASS.** All 7 re-derived closure modules are byte-identical per-testcase between
PHASE_BASE and PHASE_HEAD; both derived jars (stdlib, coroutines) are byte-identical in entry names and
CRC32s; the scope guard is exactly the one expected file; both comment-hygiene counts are 0; criteria 1 and
2 are independently re-proven on PHASE_HEAD content (12/12 ARM-BODY-IDENTICAL, `RUN-DISPATCH-ONLY arms=12
max_indent=28`, 12/12 `VERBATIM ... hits=1`). Zero regressions found; every failure/skip reproduces
identically on both trees and is a named, pre-existing cluster.
