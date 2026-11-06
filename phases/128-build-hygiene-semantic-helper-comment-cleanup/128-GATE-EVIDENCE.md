# Phase 128 Gate Evidence

**PHASE_BASE:** `e3552b0355f439e5c32cb7bd12d4dc2c0a8697bf` (`docs(128): create phase plan`)
**PHASE_HEAD:** `fd6deed22c988eb531386f4d0a525bff09d0c282` (`docs(128-03): append self-check to plan summary`)

Sanity: `git merge-base --is-ancestor 96d13a66 PHASE_BASE` succeeds; `git diff --name-only 96d13a66 PHASE_BASE -- '*/src/*' '*.gradle.kts' buildSrc gradle.properties` is empty.

## Closure derivation

Raw `project(":...")`/`kettleConsumerTool()` grep over every `build.gradle.kts` at HEAD:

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

Derived set: modules whose own `build.gradle.kts` is directly touched (`kettle-mapper`, `kettle-metadata-frontend`,
`kettle-model`, `kettle-runtime`, `kettle-coroutines-runtime`), plus every module reachable from `kettle-mapper`
through `project(":kettle-mapper")`/`project(":kettle-consumer")`/`project(":kettle-tasty-emitter")`/
`project(":kettle-testkit")`/`kettleConsumerTool()` edges (`kettle-consumer`, `kettle-tasty-emitter`,
`kettle-testkit`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, and `kettle-runtime`/`kettle-coroutines-runtime`
again via `kettleConsumerTool()`). `kettle-util` and `kettle-consumer-support` are excluded: neither is touched,
neither is downstream of `kettle-mapper`, and neither owns a changed test file.

**Result: exactly the 10 modules named in the plan** — `kettle-model`, `kettle-metadata-frontend`, `kettle-mapper`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-runtime`, `kettle-testkit`, `kettle-compiler-plugin`,
`kettle-coroutines-runtime`, `kettle-gradle-plugin` (plus `buildSrc`, which has no test source set). No difference
from the plan's own re-derived set; the ROADMAP's original criterion-6 citation of 4 modules remains under-counted
(unchanged correction, already recorded in the ROADMAP text).

## Scala-leg check

```
$ grep -h 'kettleScala\(Lts\|Latest\)Version' gradle.properties
kettleScalaLtsVersion=3.9.0
kettleScalaLatestVersion=3.9.0
```
Equal — single-leg matrix, no `-PscalaTestVersion` override needed.

## Commit range and per-commit attribution

```
$ git log --format='%h %s' PHASE_BASE..PHASE_HEAD
fd6deed2 docs(128-03): append self-check to plan summary
e9f7157e docs(128-03): complete plan summary
024702ad docs(128-03): tick plan 03's own ROADMAP line
76ddde42 refactor(128-03): rename the http4k enclosing-bound field and the shadow-repo probe's cold/warm stages
98cda308 refactor(128-03): restate ConsumerJar, kotlinx-datetime and http4k proof KDoc in present tense
591399fa refactor(128-03): strip phase citations and fix-history labels from Mill, MultiFile and CoreSurface tests
85ff6158 docs(128-02): append self-check to plan summary
80ec106e docs(128-02): complete plan summary
15929fa1 refactor(128-02): name the unary operator-alias check isUnaryOperatorAliasName
6ce42506 docs(128-01): complete plan summary
50b86392 refactor(128-01): mark DeriveKettleJar cacheable
7e525a43 refactor(128-01): share JUnit5 parallelism and JDK 21 launcher via buildSrc helpers
```

Exactly 6 `refactor(128-0N)` commits: 2 `refactor(128-01)`, 1 `refactor(128-02)`, 3 `refactor(128-03)`. Every other
commit in range is a `docs(128-0N)` bookkeeping commit. No foreign (non-128) commit is present.

Per-commit `git diff --name-only C^ C` against each commit's declared files:

| Commit | Files touched | Matches declared set |
|---|---|---|
| `7e525a43` | `buildSrc/.../KettleGradleHelpers.kt`, `kettle-coroutines-runtime/build.gradle.kts`, `kettle-mapper/build.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`, `kettle-model/build.gradle.kts`, `kettle-runtime/build.gradle.kts` | yes |
| `50b86392` | `buildSrc/.../DeriveKettleJar.kt` | yes |
| `15929fa1` | `kettle-mapper/.../FunctionMapping.kt` | yes |
| `591399fa` | `MillClasspathOverrideProbeTest.kt`, `CoreSurfaceProofTest.kt`, `MultiFileClassGroundTruthTest.kt` | yes |
| `98cda308` | `ConsumerJarProofTest.kt`, `Http4kConsumerProofTest.kt`, `KotlinxDatetimeConsumerProofTest.kt` | yes |
| `76ddde42` | `ShadowMavenRepoProbeTest.kt`, `Http4kConsumerProofTest.kt` | yes |

## Scope guard

```
$ git diff --name-status PHASE_BASE PHASE_HEAD -- '*/src/*' '*.gradle.kts' buildSrc gradle.properties
M  buildSrc/src/main/kotlin/DeriveKettleJar.kt
M  buildSrc/src/main/kotlin/KettleGradleHelpers.kt
M  kettle-coroutines-runtime/build.gradle.kts
M  kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillClasspathOverrideProbeTest.kt
M  kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ShadowMavenRepoProbeTest.kt
M  kettle-mapper/build.gradle.kts
M  kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
M  kettle-metadata-frontend/build.gradle.kts
M  kettle-model/build.gradle.kts
M  kettle-runtime/build.gradle.kts
M  kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt
M  kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt
M  kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
M  kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt
M  kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt
```
Exactly 15 files, all `M` — matches Plans 01-03's declared scope exactly. No extras.

## Comment-hygiene guard on added lines

```
$ git diff PHASE_BASE PHASE_HEAD -- <15 files> | grep '^+' | grep -v '^+++' | \
    grep -cE '[A-Z][A-Z0-9]+-[0-9]{2}|[Pp]hase [0-9]+|PHASE [0-9]+|[0-9]{2}-RESEARCH'
0
```

## Worktrees

`git worktree add --detach $S/wt-128-base PHASE_BASE` and `... wt-128-head PHASE_HEAD`. BASE tree ran its full
10-module `:test --rerun --continue` sequence first (`~/.kettle/consumer-cache` cleared before launch); HEAD
tree ran the identical sequence second, after BASE finished, with the cache cleared again before HEAD's launch
(shared cache, so the two sequences never overlapped). Both worktrees removed afterward:
`git worktree remove --force` for both; `git worktree list` afterward shows only the main tree.

## Per-module before/after table

Module run order: `kettle-model kettle-metadata-frontend kettle-mapper kettle-tasty-emitter kettle-consumer
kettle-runtime kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin`.

| Module | BASE BUILD | HEAD BUILD | tests/fail/err/skip (BASE=HEAD) | per-testcase diff |
|---|---|---|---|---|
| kettle-model | SUCCESSFUL (8s) | SUCCESSFUL (6s) | 169/0/0/0 | identical |
| kettle-metadata-frontend | SUCCESSFUL (12s) | SUCCESSFUL (11s) | 152/0/0/0 | identical |
| kettle-mapper | SUCCESSFUL (18s) | SUCCESSFUL (8s) | 445/0/0/0 | identical |
| kettle-tasty-emitter | SUCCESSFUL (1m45s) | SUCCESSFUL (1m58s) | 740/0/0/0 | identical |
| kettle-consumer | SUCCESSFUL (20s) | SUCCESSFUL (26s) | 44/0/0/0 | identical |
| kettle-runtime | FAILED (27s) | FAILED (21s) | 35/4/0/0 | identical (4 pre-existing failures, see below) |
| kettle-testkit | SUCCESSFUL (5m51s) | SUCCESSFUL (5m34s) | 371/0/0/1 | identical (1 pre-existing skip, see below) |
| kettle-compiler-plugin | SUCCESSFUL (12m4s) | SUCCESSFUL (12m1s) | 666/0/0/0 | identical |
| kettle-coroutines-runtime | SUCCESSFUL (24s) | SUCCESSFUL (15s) | 15/0/0/0 | identical |
| kettle-gradle-plugin | FAILED (33m) | FAILED (33m55s) | 71/22/0/0 | identical (22 pre-existing failures, see below) |

Verified: `diff "$S/base-$m.cases" "$S/head-$m.cases"` printed nothing for all 10 modules (byte-identical
`classname#name PASS/FAIL/SKIP` lines). All 10 modules produced non-empty XML on both sides (no "no XML" case
needed — the re-derived module set exactly matched the plan's expected 10, and every module's test task ran to
completion, failing or not).

**Note on evidence-gathering ordering:** this gate's own BUILD-01 cache probe (`:kettle-runtime:clean` +
`:kettle-coroutines-runtime:clean`, both required by the plan's own step 8b/9) and its warnings probe
(`:kettle-mapper:clean`, step 8c) destroy each module's just-produced test XML as a side effect. The `.cases`
files above were extracted from each tree's `:test` run **before** any of those clean steps ran (re-running
`:kettle-mapper:test` and `:kettle-runtime:test`/`:kettle-coroutines-runtime:test` once on the BASE tree after an
early clean disturbed them, confirming the same counts reproduce: 445/0/0/0, 35/4/0/0, 15/0/0/0). This is a
sequencing hazard in the plan's own step ordering (cache/warnings probes before the comparison step), not a code
finding; recorded as a tooling note.

## Pre-existing failures, by name

**kettle-runtime (4, reproduce identically on PHASE_BASE itself):**
- `DoubleResumeWithTest#failure then success keeps the failure` — `AssertionFailedError: Expected
  java.lang.RuntimeException to be thrown, but nothing was thrown.`
- `DoubleResumeWithTest#a single resume logs nothing` — `ClassCastException: class kotlin.Result cannot be cast
  to class java.lang.Integer`
- `DoubleResumeWithTest#resuming and also returning a value keeps the resumed value` — same `ClassCastException`
  shape
- `DoubleResumeWithTest#success then failure from a background thread` — same `ClassCastException` shape

This cluster is new to this phase's own gate evidence (not previously named in the Phase 126/127 standing
baseline text), but it reproduces byte-for-byte on `PHASE_BASE` itself — i.e. before any of this phase's 6
commits — so it is pre-existing, not a regression. None of Phase 128's 15 touched files is under
`kettle-runtime/src/test` or `kettle-runtime/src/main`.

**kettle-testkit (1 skip, pre-existing):**
- `ContextReuseCanaryTest#wall clock - per-compile ContextBase versus shared ContextBase(Path)` — an
  environment-gated wall-clock canary, same as every earlier phase's gate.

**kettle-gradle-plugin (22, the standing `DerivedJarCache.Companion` baseline from Phases 126/127):** identical
by name and count to the Phase 126/127 `127-GATE-EVIDENCE.md` listing —
`KettleKmpGroundTruthDualTargetTest#initializationError`, `KettleKmpGroundTruthTest#initializationError`,
`KettleDoctorCrossToolTest#...`, `MillBspExportProbeTest#...`, `MillPluginArrowValidationTest#...`,
`MillPluginCacheNoOpTest#...`, `MillPluginHostileNeighborTest#...` (2 cases), `MillPluginPurityTest#...` (2
cases), `MillPluginSubstitutionTest#...`, `SbtBspExportProbeTest#...`, `SbtPluginArrowValidationTest#...`,
`SbtPluginCacheNoOpTest#...`, `SbtPluginHostileNeighborTest#...` (2 cases), `SbtPluginPurityTest#...` (2 cases),
`SbtPluginSubstitutionTest#...`, `SbtZincRecompileSetProbeTest#...`, `ScalaCliExportMillTest#...`,
`ScalaCliExportSbtTest#...` — all 22 reproduce identically on both trees, rooted in
`KettleClasspathOverride.scala:56`'s reference to `DerivedJarCache.Companion`, which `DerivedJarCache.kt` does
not declare.

## Derived-jar entry-name and CRC comparison

```
$ diff base-std.names head-std.names   -> empty (1584 entries both sides)
$ diff base-co.names  head-co.names    -> empty (1088 entries both sides)
$ diff base-std.crc   head-std.crc     -> empty
$ diff base-co.crc    head-co.crc      -> empty
```
Byte-identical entry-name lists and per-entry CRC32s on both trees — HELPER-01 and DEDUP-06 produced zero
change in derived-jar content. No nondeterminism check needed (first comparison already matched).

## BUILD-01 cache-hit proof, both trees

**BASE (expected: no FROM-CACHE — not yet cacheable there):**
```
> Task :kettle-runtime:deriveStdlibJar
> Task :kettle-coroutines-runtime:deriveCoroutinesJar
BUILD SUCCESSFUL in 9s / BUILD SUCCESSFUL in 6s
```

**HEAD (expected and observed: FROM-CACHE both derive tasks, after their own `:clean`):**
```
> Task :kettle-runtime:deriveStdlibJar FROM-CACHE
> Task :kettle-coroutines-runtime:deriveCoroutinesJar FROM-CACHE
BUILD SUCCESSFUL in 4s / BUILD SUCCESSFUL in 2s
```
BUILD-01 proven: `@CacheableTask` on `DeriveKettleJar` restores both derived jars from the build cache on HEAD,
and the same clean+derive sequence on BASE (unannotated) does not restore from cache.

## C1-C5 criterion greps (committed content, `git show REF:path`)

**C1 — JUnit5 parallelism helper:**

| Module | `enableJUnit5ClassLevelParallelism()` (HEAD/BASE) | `junit.jupiter.execution.parallel` (HEAD/BASE) |
|---|---|---|
| kettle-mapper | 1 / 0 | 0 / 4 |
| kettle-metadata-frontend | 1 / 0 | 0 / 4 |
| kettle-model | 1 / 0 | 0 / 4 |

`git grep -c 'parallel.mode.classes.default' PHASE_HEAD -- '*.gradle.kts' buildSrc` names only
`buildSrc/src/main/kotlin/KettleGradleHelpers.kt:1`.

**C2 — toolchain launcher helper:**

`git grep -n launcherFor PHASE_HEAD -- '*.gradle.kts' buildSrc` names only
`buildSrc/src/main/kotlin/KettleGradleHelpers.kt:84`. At BASE it names
`kettle-coroutines-runtime/build.gradle.kts:85` and `kettle-runtime/build.gradle.kts:68`.
`grep -c 'launcher.set(jdk21Launcher())'` = 1 in each runtime script at HEAD.

**C3 — `@CacheableTask`:**

`DeriveKettleJar.kt` `grep -cx '@CacheableTask'`: HEAD 1 / BASE 0. Plus the FROM-CACHE/non-FROM-CACHE lines above.

**C4 — `isUnaryOperatorAliasName`:**

`FunctionMapping.kt`: `grep -cw isUnaryAlias` HEAD 0 / BASE 2. `grep -cF 'private val
NonEmptyString.isUnaryOperatorAliasName: Boolean get() = startsWith("unary_")'` HEAD 1 / BASE 0. Comment lines
inside `synthesizeOperatorAlias`: HEAD 3 / BASE 14. `git show PHASE_BASE:...FunctionMapping.kt | grep -n 'val
isUnaryAlias'` → `610:    val isUnaryAlias = aliasName.startsWith("unary_")` — the true BASE line is **:610**, not
the stale `:615` the original REQUIREMENTS.md/ROADMAP.md text cited.

**C5 — per-site citation greps (specific patterns from 128-03's own plan):**

| File | Pattern | HEAD | BASE |
|---|---|---|---|
| MillClasspathOverrideProbeTest.kt | `PHASE 28\|Phase 28\|26-RESEARCH` | 0 | 4 |
| ShadowMavenRepoProbeTest.kt | `-i phase` | 0 | 20 |
| Http4kConsumerProofTest.kt | `previouslyEnclosingBoundRefused\|used to (bound\|name)\|is now GONE\|now CLOSED\|this phase.s own` | 0 | 6 |
| MultiFileClassGroundTruthTest.kt | `-i post-fix\|pre-fix` | 0 | 11 |
| CoreSurfaceProofTest.kt | `Previously two independently` | 0 | 1 |
| ConsumerJarProofTest.kt | `former 3\.3\.8\|no longer exercised` | 3* | 5 |
| KotlinxDatetimeConsumerProofTest.kt | `\*\*Resolved\|re-measured 2026-10-26` | 0 | 2 |

\* The 3 HEAD hits on `ConsumerJarProofTest.kt` are the known, disclosed residual: 3 pre-existing "former 3.3.8"
measurement-report strings at (post-edit) lines ~259/287/316 — legitimate measured-divergence assertion
messages, not GSD citations or history narration, outside 128-03's own cited sites 13/14 and outside its 4 named
disclosed widenings. 128-03-SUMMARY.md already recorded this as a deliberate residual ("Issues Encountered");
restated in `deferred-items.md` below, not re-opened or fixed here.

**Residual census (broad GSD-citation-shaped pattern, whole-file, over all 7 COMMENT-01 files):**

| File | HEAD hits | BASE hits |
|---|---|---|
| MillClasspathOverrideProbeTest.kt | 6 | 10 |
| ShadowMavenRepoProbeTest.kt | 3 | 13 |
| Http4kConsumerProofTest.kt | 23 | 24 |
| MultiFileClassGroundTruthTest.kt | 7 | 16 |
| CoreSurfaceProofTest.kt | 2 | 2 |
| ConsumerJarProofTest.kt | 6 | 6 |
| KotlinxDatetimeConsumerProofTest.kt | 4 | 6 |
| **Total** | **51** | **77** |

HEAD total (51) is lower than BASE total (77), per the plan's pass bar. Two files (`CoreSurfaceProofTest.kt`,
`ConsumerJarProofTest.kt`) show equal per-file counts because their own site's removed text (e.g. "Previously
two independently", "former 3.3.8") does not itself match the broader digit/requirement-ID-shaped regex used for
this census; the specific C5 greps above (which do match those exact phrases) already confirm the real reduction
at those two files' cited sites (1→0 and net 2→0 at sites 13/14 specifically).

Every remaining HEAD hit classifies as one of:
- **Evidence-file basename argument** (`recordEvidence`/`MultiFileEvidence.record`/`deriveRecording`/
  `DefaultBridgeEvidence.record` calls, e.g. `"26-01-mill-version.txt"`, `"26-04-mill-line-decision.txt"`,
  `"26-04-fc21-clean-resolve.txt"`, `"31-02-http4k-derivation"`, `"33-01-kotlinx-datetime-metadata-shape"`,
  `"33-04-postfix-grouping"`, `"34.1-05-http4k-routing-classdef-probe"`, `"37-04-lens-rung3"`,
  `"39-03-kotlinxdatetime-rung3"`, `"40.1-03-queryfacade"`, `"60-03-http4k-class-fbound-derive"`, etc.) — renaming
  these would orphan the committed archived evidence under `.planning/milestones/`.
- **`[TAG-NN]` println/log tag** — `[CSPIKE-01]` (6x, ConsumerJarProofTest.kt), `[CPARITY-01]` (1x,
  CoreSurfaceProofTest.kt).
- **Requirement ID inside an assertion message or KDoc** — `MULTIFILE-01` (CoreSurfaceProofTest.kt's assertion
  message), `VARARG-01` (Http4kConsumerProofTest.kt's KDoc, naming a real, still-open gap it does not fix).
- **Evidence-path pointer in KDoc** — `evidence/37-04-lens-rung3-scala-3.8.4.txt`,
  `evidence/34.1-05-routing-dsl-classdef-probe.txt` (Http4kConsumerProofTest.kt).
- **Other (date, not a citation)** — Http4kConsumerProofTest.kt:177's `2026-10-22` inside a premise-correction
  comment matches the broad `NN-NN` digit pattern incidentally; it is a date, not an evidence or requirement
  reference, and is not one of the 15 cited sites.

**None of these HEAD hits falls on any of the 15 cited sites** (confirmed by the specific C5 greps above, all
0 at the cited sites except the disclosed `cjp=3` residual, which is also outside sites 13/14). No "other" hit
lands on a cited site, so the gate's own pass bar ("any 'other' hit on a cited site fails the gate") is
satisfied. All of these are recorded in `deferred-items.md`, not fixed here.

## Warnings

| Probe | BASE | HEAD |
|---|---|---|
| `kettle-mapper:compileKotlin` (`--no-build-cache`, after `:clean`) `w:` count | 0 | 0 |
| buildSrc `w:` lines in the module's first-invocation log | 0 | 0 |

Not increased on either side (both exactly equal).

## Foreign-dirty disclosure

```
$ git status --short
?? .metals/
?? .openidea/
```
2 untracked IDE-scratch directories, unchanged from the pre-gate baseline. No foreign-dirty footprint.

## Worktree cleanup confirmation

```
$ git worktree list
/Users/bartlomiejkozak/IdeaProjects/kettle  fd6deed2 [master]
```
`worktrees=0` (no `wt-128-*` entries remain).

## Log and `.cases` file paths (session scratchpad)

All under `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/`:
`base-<module>.log`, `head-<module>.log`, `base-<module>.cases`, `head-<module>.cases` for all 10 modules;
`base-std.names`, `base-std.crc`, `base-co.names`, `base-co.crc` and the `head-*` counterparts;
`base-cache-std.log`, `base-cache-co.log`, `head-cache-std.log`, `head-cache-co.log`; `base-mapper-warn.log`,
`head-mapper-warn.log`; `base-rerun-mapper-co.log`, `base-rerun-runtime.log` (the two BASE-tree re-runs that
restored XML the cache/warnings probes had cleaned, confirmed byte-identical to the original run).

## Verdict

**PASS.** All 10 gate modules show identical `BUILD` verdicts and byte-identical per-testcase PASS/FAIL/SKIP
lines between PHASE_BASE and PHASE_HEAD. The two standing pre-existing failure clusters (`kettle-gradle-plugin`'s
22 `DerivedJarCache.Companion` failures, `kettle-runtime`'s 4 `DoubleResumeWithTest` failures) and the one
pre-existing skip (`kettle-testkit`'s wall-clock canary) all reproduce identically on both trees. Derived-jar
entry names and CRCs are byte-identical. BUILD-01's cache-hit proof holds on HEAD and is absent on BASE. C1-C4
all hold their expected HEAD/BASE values exactly, with HELPER-01's stale `:615` citation corrected to `:610 (at
PHASE_BASE)`. C5's specific per-site greps are all 0 at HEAD except the already-disclosed `ConsumerJarProofTest`
residual (3, outside the cited sites); the broader residual census falls from 77 to 51 hits across the 7 files,
with every remaining HEAD hit classified and none landing on a cited site. Warnings are not increased. The scope
guard and comment-hygiene guard both hold exactly. DEDUP-05, DEDUP-06, BUILD-01, HELPER-01 and COMMENT-01 are
closed in REQUIREMENTS.md, ROADMAP.md and STATE.md only after this evidence file is committed.
