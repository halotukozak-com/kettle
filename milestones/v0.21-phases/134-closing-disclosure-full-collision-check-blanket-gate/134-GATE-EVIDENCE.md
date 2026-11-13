# Phase 134 Gate Evidence (closing plan 134-04)

All verdicts are Scala 3.9.0, single leg (a nightly leg is a separate phase). Sections 1-3 are copied from the three plan evidence files (verdict lines preserved); sections 4-5 were produced by this plan.

## Disclosure re-confirmation


All verdicts are single Scala leg (3.9.0). The phrase claiming two matrix legs is not used here.

- `PRE_PLAN_SHA`: `664e2eea2f6c76325c25330cf28118e3f537a692`
- `FEATURE_PARITY_COMMIT_SHA`: `8073785e25281780a16d9b311471baf9d09800ce` (touches only `docs/FEATURE_PARITY.md`)
- Method: edits authored on the HEAD copy in a detached worktree, landed through a temporary index
  (`git apply --cached` of the HEAD-based patch), because the main-tree copy of `docs/FEATURE_PARITY.md` carries an
  uncommitted foreign table reformat.

### Disclosure re-confirmation

Step 1: the eight pre-existing bullets, checked at `PRE_PLAN_SHA` with `git show <sha>:docs/FEATURE_PARITY.md | grep -cE '<term>'`
(content search, not line numbers). Re-run at the new HEAD gives the same count (still present).

| # | Gap | grep term | found at HEAD? |
|---|-----|-----------|----------------|
| 1 | Ktor server routing DSL: reified / vararg-not-last refused | `Ktor.s server routing` | 1 |
| 2 | MockK headline `mockk<T>()` / `mockkClass` | `MockK.s headline` | 1 |
| 3 | clikt `by argument()` / `by option()` has no Scala spelling | `clikt.s .by argument` | 1 |
| 4 | arrow-fx-coroutines `parZip` refused | `arrow-fx-coroutines. .parZip` | 1 |
| 5 | Okio primitive `vararg` `ByteString.of` | `Okio.s primitive` | 1 |
| 6 | SQLDelight generic value class `QueryResult.Value<T>` | `SQLDelight.s generic` | 1 |
| 7 | Scala class cannot implement SQLDelight `SqlDriver`/`QueryResult` | `A Scala class cannot yet usefully implement SQLDelight` | 1 |
| 8 | kotest-assertions-core reified matcher overloads | `kotest-assertions-core.s reified` | 1 |

Step 2: counts re-derived from the committed evidence files (entry lists counted per category with a script over the
printed `mapperUnsupported`/`frontEndDiagnostics` blocks; each block total cross-checked against the printed
`...-UNSUPPORTED: N` line). Terms: "entries" for refusals.

| library | category | entries | source evidence file | covered by (bullet name) |
|---------|----------|---------|----------------------|---------------------------|
| Kotest | vararg with JVM-primitive element (32 `expected`, 16 `ts`) | 48 | 133-EVIDENCE-kotest-assertions-core.md (list at line 87, total 127) | COVERED: kotest bullet ("kotest-assertions-core's reified...", library-wide sentence) and the vararg family bullet |
| Kotest | member name collision with synthesized member | 9 (2 each in bytes/ints/longs/short, 1 playback) | same | COVERED: kotest bullet |
| Kotest | default argument | 5 (2 + 1 + 1 + 1 by overload message) | same | COVERED: kotest bullet |
| Kotest | `@JvmInline value class`: suspend (SUSPEND-02) / plain (FUTURE-05) | 6 / 4 | same | COVERED: kotest bullet; suspend-with-default family bullet |
| Kotest | type alias / applied generic type / vararg-not-last | 1 / 1 / 1 | same | COVERED: kotest bullet; vararg family bullet |
| Okio | default argument (FIDELITY-01) | 12 | 133-EVIDENCE-okio.md (`mapperUnsupported (22)`, line 88; 12+7+2+1 = 22) | COVERED: Okio bullet |
| Okio | `@JvmInline value class` (FUTURE-05, `Unsigned.write*`) | 7 | same | COVERED: Okio bullet |
| Okio | sealed with unemittable child (SEALED-01: `BufferedSink`, `BufferedSource`) | 2 | same | COVERED: Okio bullet |
| Okio | front-end: extension property 9, unresolved supertype `kotlin/Cloneable`, `kotlin/Comparable` 3 | 9 + 3 | same (lines 70-75) | COVERED: Okio bullet |
| SQLDelight | suspend with default 2, SEALED-01 1, reified 1; front-end unresolved `kotlin/Throwable` 1 | 2 / 1 / 1 / 1 (of 11 total) | 133-EVIDENCE-sqldelight-runtime.md (line 88) | COVERED: first SQLDelight bullet; suspend-with-default family bullet |
| kotlinx-io | SEALED-01 `Sink`, `Source`, `files.FileSystem` | 3 | 133-EVIDENCE-kotlinx-io.md (lines 76-79, `KOTLINX-IO-UNSUPPORTED: 3`) | COVERED: new kotlinx-io bullet |
| kotlinx-io | front-end: 4 annotation classes (2 diagnostics each) + 1 `module-info` without Kotlin metadata | 9 diagnostics | same (frontEndDiagnostics (9)) | COVERED: new kotlinx-io bullet |
| Ktor | suspend with default (SUSPEND-02) | 24 | 132-GATE-EVIDENCE.md / 132-VERIFICATION.md line 55 | COVERED: suspend-with-default family bullet; Ktor bullet "entries above" now resolves |
| arrow-fx | suspend with default | "most of 44" (no per-category count in any evidence file; stated as such, not invented) | 132-04-SUMMARY.md line 31 | COVERED: suspend-with-default family bullet |
| clikt | `mapperUnsupported` count | 8 entries across 3 declarations (`CliktTesting.test` several overloads) | 132-VERIFICATION.md F1 | COVERED: clikt bullet corrected from "3" |

Measured counts equal the 134-RESEARCH.md figures; no row differs. The Kotest value-class split is 6 suspend
(SUSPEND-02: `Concurrent.shouldCompleteWithin`, `Concurrent.shouldTimeout`, `Continually.continually`,
`Eventually.eventually`, `Timeout.shouldTimeout`, `Until.until`) and 4 FUTURE-05 (`Retry.retry`,
`ExponentialIntervalFn.exponential`, `FibonacciIntervalFn.fibonacci`, `Concurrent.shouldCompleteWithin`).

### Dangling cross-reference check

`grep -n 'entries above' docs/FEATURE_PARITY.md` at the new HEAD: the Ktor and MockK bullets cite suspend-with-default,
vararg-not-last and primitive vararg; each now exists as its own bold lead sentence placed earlier in the section
("A suspend function with a default-valued parameter is refused (SUSPEND-02)", "A `vararg` that is not last, or
whose element is a JVM primitive, is refused"), and the reified family exists in the Kotest/MockK bullets.

### Counts at the new HEAD

`SUSPEND-02`: 0 at `PRE_PLAN_SHA`, greater than 0 at new HEAD. `SEALED-01`: 0 at `PRE_PLAN_SHA`, greater than 0 at new HEAD.
`both Scala 3 matrix legs` in FEATURE_PARITY.md: 3 before, 3 after (pre-existing text, not introduced here).


## Cross-library collision check


All verdicts: Scala 3.9.0, single leg. Measured in a detached worktree at `664e2eea` plus the plan's test files.

### COLLISION-CHECK: ZERO COLLISION (8 libraries, Scala 3.9.0 single leg)

Test: `dev.kettle.testkit.consumer.Community2AllEightCollisionTest` (1 test, 0 failures, 0 errors, 0 skipped).
Source of truth: `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.Community2AllEightCollisionTest.xml`.
Test wall time: 33.4 s on the first (measurement) run, 20.5 s on the final run; the Gradle invocation including
compilation took 3m03s on the first run.

Derived headline jars (real `DerivedJarAssembler`): ktor-server-core-jvm-3.6.1, mockk-jvm-1.14.11, clikt-mordant-jvm,
arrow-fx-coroutines-jvm-2.3.0, kotest-assertions-core-jvm-6.2.6, okio-jvm-3.18.2, runtime-jvm-2.4.1 (SQLDelight),
kotlinx-io-core-jvm-0.9.2.

```
COMMUNITY2-DUPLICATE-ENTRIES: []
COMMUNITY2-SHARED-FACADE-PACKAGES: []
COMMUNITY2-DERIVED-VS-SIBLING-DUPLICATES: []
combined compile result.success=true   (-Werror, compiler output empty, no "Toplevel definition")
COMMUNITY2-COMBINED-E2E: admin|hello, kettle||stubbed-value|verifyFailed=false|wrongCountFailed=true||kettle|hi|smoke||ExitCase$Completed$,Cancelled,Failure,Failure|Cancelled(exception=java.util.concurrent.CancellationException: c)|2,1,0||alpha,alpha|5,hello|Hearts,Spades|65,true
```

The E2E string equals the wave-1 string, `||`, then the wave-2 string.

### Sibling-union hazard (kotlinx-io 0.9.1 vs 0.9.2)

`COMMUNITY2-UNION-SIBLINGS-UNFILTERED` contained `kotlinx-io-core-jvm-0.9.1.jar` (Ktor's plain sibling), beside the
derived 0.9.2 headline. `COMMUNITY2-UNION-SIBLINGS` (headline artifact keys removed) no longer contains it; it keeps
`kotlinx-io-bytestring-jvm-0.9.2.jar`. The derived-vs-sibling duplicate set is empty on the filtered classpath.

### Wave-test regression

`Wave1CollisionTest` 1/1 and `KotestOkioSqldelightKotlinxIoCollisionTest` 1/1 green, both untouched (together with the
new test and the kotlinx-io proof test: `BUILD SUCCESSFUL in 1m 9s`).

### kotlinx-io mapperUnsupported gate

`KotlinxIoCoreRealLibraryConsumerProofTest`: 4/4 green (XML `tests="4" failures="0"`). The gate now asserts on the
dotted `declarationName`, gates `kotlinx.io.Buffer` / `kotlinx.io.Utf8Kt` per owner, and has a positive control
that the mapper set equals `{kotlinx.io.Sink, kotlinx.io.Source, kotlinx.io.files.FileSystem}` (the three measured
sealed-hierarchy refusals). `d.skipped` is gated per owner (`kotlinx/io/Buffer`, `kotlinx/io/Utf8Kt`) as well as per member.

Negative control (temporary, reverted): adding `kotlinx.io.Sink` to the forbidden owners failed the test with
`an unsupported entry names 'kotlinx.io.Sink': [kotlinx.io.Sink, kotlinx.io.Source, kotlinx.io.files.FileSystem]
==> expected: <true> but was: <false>` (BUILD FAILED, 1 failing test of 4); after the revert the final file lists only
Buffer and Utf8Kt and is 4/4 green.

### Older proof tests carrying the same vacuous pattern (recorded, not swept)

`mapperUnsupportedText.none { declarationNameOf(it) ... }` (the first token of `render()` is the declaration kind, not
an owner) is present in:

1. AtomicfuRealLibraryConsumerProofTest
2. ExposedCoreRealLibraryConsumerProofTest
3. KotlinLoggingRealLibraryConsumerProofTest
4. KotlinxCollectionsImmutableRealLibraryConsumerProofTest
5. KotlinxHtmlRealLibraryConsumerProofTest
6. KotlinxSerializationJsonRealLibraryConsumerProofTest
7. KtorClientCoreRealLibraryConsumerProofTest
8. SerializationCoreRealLibraryConsumerProofTest


## Blanket gate

Condensed from `134-EVIDENCE-gate.md` (the 204-row per-test attribution table stays there; it is not duplicated).

### Method deviations from the plan text (disclosed)

1. **Baseline scope widened (caller instruction).** The plan froze only `:kettle-testkit:test` (10 tests). The base
   worktree instead ran the identical blanket command `./gradlew build --continue --console=plain`, so F_base covers
   every module the blanket gate runs. The narrow 9-class testkit command from the plan was not run separately; the
   full-build testkit result (407 tests, 10 failures, 1 skipped) is the F_base_testkit set.
2. **P134_BASE = `664e2eea`** (parent of `8073785e`, the earliest 134-01/02 commit; `git log --reverse` over the plan's
   path list gives `8073785e` after the pre-134 docs commits). It already contains the first five idiom-sweep batches
   (`5a4a64f2`, `0a02419e`, `d6de2200`, `f663b4d0`, `d4b527dd`). Only `b2c754a6`, `c20e4708`, `c3bfa24b` (compiler-plugin,
   testkit and gradle-plugin batches) lie between base and HEAD besides the 134-01/02 commits.
3. **kettle-gradle-plugin has no base baseline: its tests do not compile at `664e2eea`.** See "Gradle-plugin verdict".
   A third worktree (`p134-base-gp` = `664e2eea` plus exactly one added line, `testImplementation(project(":kettle-util"))`
   in `kettle-gradle-plugin/build.gradle.kts`, the line the sweep added) ran `:kettle-gradle-plugin:test` to give a
   comparable reference.
4. **One environmental hang, resolved by killing one child process.** During the head run, `SpikeHarnessSmokeTest >
   the real mill launcher runs and reports its version` blocked for about 24 minutes reading the output pipe of
   `mill --version` (a `MillClientMain` child of my own test worker, cwd in a junit temp dir). I killed that single child
   (SIGTERM, exit 143) so the run could finish; the test is therefore recorded as failed in the head XML. It passes when
   re-run alone at HEAD (see below). No shared daemon was stopped.

### P134_BASE and HEAD

- P134_BASE: `664e2eea` (`docs(notes): record state after the second usage-limit stop`), worktree `p134-base`, clean.
- HEAD gate SHA: `c3bfa24bbd066a458e2a26357e4518f287ad1616` (`refactor(gradle-plugin): read jars through ZipFile.getBytes ...`), worktree `p134-head`, clean before launch.
- Both builds ran concurrently, with other agents' builds on the same machine (load average 14-19).

### Blanket gate

Command (both trees, bare, background): `./gradlew build --continue --console=plain`

```
$ grep -n '^BUILD' gate-base.log   (p134-base, 664e2eea)
9503:BUILD FAILED in 39m 22s
$ grep -n '^BUILD' gate-head.log   (p134-head, c3bfa24b)
13227:BUILD FAILED in 1h 25m 11s     (includes ~24 min mill hang, see deviation 4)
$ grep -n '^BUILD' gp-base.log     (p134-base-gp, 664e2eea + testImplementation(kettle-util), :kettle-gradle-plugin:test only)
BUILD FAILED in 36m 1s
```

BUILD FAILED is expected: every failing task is a failing-tests task (plus, at base only, the gradle-plugin
compileTestKotlin failure).

Failing tasks, base: `:kettle-consumer:test`, `:kettle-gradle-plugin:compileTestKotlin`, `:kettle-runtime:test`,
`:kettle-tasty-emitter:test`, `:kettle-testkit:test`, `:kettle-compiler-plugin:test`.
Failing tasks, head: `:kettle-consumer:test`, `:kettle-runtime:test`, `:kettle-tasty-emitter:test`,
`:kettle-testkit:test`, `:kettle-compiler-plugin:test`, `:kettle-gradle-plugin:test`.

`kettle-sbt-plugin` and `kettle-mill-plugin` are not Gradle projects (no task ran for them); their behaviour is covered only
through the gradle-plugin spike tests. Mapper and util test results were restored `FROM-CACHE` in the runs (valid
Gradle build-cache hits, XML present).

#### Per-module counts (tests / failures / errors / skipped)

| Module | Base 664e2eea | Head c3bfa24b |
|--------|---------------|---------------|
| kettle-compiler-plugin | 666 / 149 / 0 / 0 | 666 / 149 / 0 / 0 |
| kettle-consumer | 45 / 3 / 0 / 0 | 45 / 3 / 0 / 0 |
| kettle-consumer-support | 29 / 0 / 0 / 0 | 29 / 0 / 0 / 0 |
| kettle-coroutines-runtime | 15 / 0 / 0 / 0 | 15 / 0 / 0 / 0 |
| kettle-gradle-plugin | DOES NOT COMPILE (no tests ran) | 71 / 34 / 0 / 0 |
| kettle-mapper | 445 / 0 / 0 / 0 | 445 / 0 / 0 / 0 |
| kettle-metadata-frontend | 152 / 0 / 0 / 0 | 152 / 0 / 0 / 0 |
| kettle-model | 180 / 0 / 0 / 0 | 180 / 0 / 0 / 0 |
| kettle-runtime | 35 / 4 / 0 / 0 | 35 / 4 / 0 / 0 |
| kettle-tasty-emitter | 746 / 4 / 0 / 0 | 746 / 4 / 0 / 0 |
| kettle-testkit | 407 / 10 / 0 / 1 | 408 / 10 / 0 / 1 |
| kettle-util | 19 / 0 / 0 / 0 | 19 / 0 / 0 / 0 |
| Total | 2739 / 170 / 0 / 1 | 2811 / 204 / 0 / 1 |

The only test-count change outside gradle-plugin is kettle-testkit +1 = `Community2AllEightCollisionTest` (passes).
Reference run `p134-base-gp` (kettle-gradle-plugin only): 71 / 33 / 0 / 0.


### Gradle-plugin verdict

- **Base `664e2eea`: `:kettle-gradle-plugin:compileTestKotlin` FAILED.** `Kotlin compiler: UNRESOLVED_IMPORT ... Unresolved reference
  'util'` at `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ArrowTransformAcceptanceTest.kt:16` (the test sources import
  `dev.kettle.util` but the module has no `testImplementation(project(":kettle-util"))`). The baseline for this module is
  therefore **"does not compile"**; no test ran, so there is no base failure set, and every gradle-plugin test result at HEAD is
  strictly "not comparable to an executed baseline". This pre-existing compile break is what the sweep's one-line build change fixes.
- **Head `c3bfa24b`: compiles; 71 tests, 34 failures.** Full suite completed (the whole `:kettle-gradle-plugin:test`, not a partial
  prefix). Reference run on base plus only that one dependency line: 71 tests, 33 failures. The two failure sets are identical by
  `classname#name` for 33 tests with equal message prefixes (the two `initializationError` rows differ only in the random temp-dir
  suffix). The 34th head failure, `SpikeHarnessSmokeTest#the real mill launcher runs and reports its version`, is the killed-hang
  case (deviation 4): `mill --version` exit 143 after my SIGTERM. It **passes** when re-run alone at HEAD
  (`./gradlew :kettle-gradle-plugin:test --tests '*SpikeHarnessSmokeTest' --rerun`: 4/4 PASSED, `BUILD SUCCESSFUL in 1m 18s`) and
  passed in the reference run, so it is a transient environmental hang, not a sweep regression.
- Conclusion: the `c3bfa24b` gradle-plugin test batch introduces **no** new failing test relative to the same sources at base plus
  the dependency line. The 33 reproducing failures are the pre-existing gradle-plugin failure family (functional/sbt/mill/kmp
  tests, not caused by Phase 134 or the sweep); they are real failures that existed once the module compiled and were never
  visible before because the module did not compile.

### Sweep and engine notes (informational, not gate-blocking)

- The post-base sweep commits `b2c754a6`, `c20e4708`, `c3bfa24b` also change four non-test files
  (`kettle-compiler-plugin/.../KettleTastyPipeline.kt`, `.../ir/IrModuleExtractor.kt`, `kettle-gradle-plugin/.../KettleGradlePlugin.kt`,
  `kettle-testkit/.../ScalaOracle.kt`; 16 insertions, 22 deletions). None is in the Thread A footprint, and the blanket run shows
  no failure attributable to them (the head failure set equals the base set module by module). 134-04's path-keyed zero-engine-fix
  proof must not attribute them to Thread A.
- Thread A classes in the head failure set: none (`*RealLibraryConsumerProofTest` for the eight libraries, `Wave1CollisionTest`,
  `KotestOkioSqldelightKotlinxIoCollisionTest`, `Community2AllEightCollisionTest` all appear only as passing; the only
  `RealLibraryConsumerProofTest` rows failing are the pre-existing `KotlinLoggingRealLibraryConsumerProofTest` and
  `KotlinxSerializationJsonRealLibraryConsumerProofTest`, which fail identically at base and are not Thread A classes).

### Verdict

NEW failures versus the frozen baseline: 0 (after reproduction of the single transient mill hang). The 9 [E018]
collapsed-fixture failures and all other baseline failures are deliberately not fixed here (D-02).

BLANKET-GATE: PASS (zero regression vs frozen baseline, Scala 3.9.0 single leg)

## Zero engine fix

Run at `13adf106` (clean detached worktree; the commits after it in this plan touch only `.planning/`, which is outside
every checked pattern), `BASE=a0b8c9b7` (parent of the first Thread A commit `bcb9f651`), using the two-pass path-keyed
command from `134-RESEARCH.md` with one added path (`CollisionClasspathHelpers.kt`). Script:
`scratchpad/zef.sh`. The check reads committed history only; the dirty main tree is irrelevant.

Why not a raw diff or `--grep`: a raw `BASE..HEAD -- '*/src/main/*'` diff is non-empty by construction because Threads B and C
(idiom sweeps, helper dedup) interleave with Thread A and edit `src/main` and `*.gradle.kts`; `--grep` on `(131-`..`(134-`
misses untagged Thread A test commits. The proof is therefore keyed on the Thread A footprint paths (phase directories 131-134,
the eight library proof tests, `Wave1CollisionTest`, `KotestOkio*`, `Community2*`, `CollisionClasspathHelpers.kt`,
`kettle-testkit/src/ktorGlueFixture`, `docs/FEATURE_PARITY.md`).

### Path-keyed commit set

The raw path-keyed set is 70 commits. It contains one commit that is NOT Thread A: `c20e4708`
(Thread B/C idiom sweep, `refactor(testkit): read zip entries with ZipFile.getBytes ...`), which enters the set only because it
also rewrites two footprint-named files (`KtorClientCoreRealLibraryConsumerProofTest.kt`, `Wave1CollisionTest.kt`). It is
excluded from the Thread A set by SHA and listed below. The other two sweep commits (`b2c754a6`, `c3bfa24b`) match no
footprint path. **Thread A commits checked: 69.**

```
Pass 1  (git diff-tree names matching /src/main/|^buildSrc/|\.gradle\.kts$|^gradle, Thread A set):
eb929de9 kettle-testkit/build.gradle.kts

Pass 2  (every touched file outside the allow-list, Thread A set):
eb929de9 OTHER kettle-testkit/build.gradle.kts

kettle-testkit/src/main in the Thread A set: none (harness, reported separately; empty)
```

`eb929de9` (`build(testkit): add Ktor glue fixture for the routing smoke test`: `kettle-testkit/build.gradle.kts` +30 and
`kettle-testkit/src/ktorGlueFixture/.../KtorGlue.kt` +32) is the one allowed build-file change: it adds the `ktorGlueFixture`
source set, i.e. test-harness wiring, with the same justification Phase 132 used (`132-VERIFICATION` D1). It is the only
Thread A `*.gradle.kts` touch.

### Not attributed to this phase (listed, not excluded silently)

Three Thread B/C sweep commits lie in the Phase 134 range and edit non-test files. They are NOT Thread A. Together they change
four non-test source files (16 insertions, 22 deletions; idiom cleanups, verified by identical test parity in the blanket gate:
head failure set equals base set module by module):

| Commit | Non-test paths touched | Note |
|--------|------------------------|------|
| `b2c754a6` | `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt`, `.../ir/IrModuleExtractor.kt` | compiler-plugin test idiom batch |
| `c20e4708` | `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` (9+/9-) | testkit batch; in the raw path set via two footprint-named test files; harness, not engine |
| `c3bfa24b` | `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` (2 lines); also `kettle-gradle-plugin/build.gradle.kts` (the `testImplementation(project(":kettle-util"))` line that makes that module's tests compile) | gradle-plugin batch |

ZERO-ENGINE-FIX: PASS (69 Thread A commits; pass-2 residue is exactly `eb929de9 OTHER kettle-testkit/build.gradle.kts`; Scala 3.9.0 single leg)


## Gap pool for the next fix milestone

Ranked by number of distinct libraries blocked across v0.21's eight plus the still-open v0.15 pool. This section is the
record of the pool (D-04); it is deliberately not in `docs/FEATURE_PARITY.md`. Counts are refused declarations ("entries")
unless a library count is stated. Ktor, MockK, clikt and arrow-fx figures are taken from `132-VERIFICATION.md` /
`132-0x-SUMMARY.md` (their printed lists are not committed); Kotest, Okio, SQLDelight and kotlinx-io figures were re-derived
from the committed `133-EVIDENCE-*.md` totals (127, 22, 11, 3 mapperUnsupported; 5, 14, 1, 9 front-end diagnostics) and the
134-01 coverage matrix. The "earlier open libs" column is taken from `FEATURE_PARITY.md` / `PROJECT.md` text, not re-measured.

| Rank | Gap (tracker) | v0.21 libs blocked | Earlier open libs | Total | Call-site blocker? |
|------|---------------|--------------------|-------------------|-------|--------------------|
| -- | Reified type parameter (FUTURE-01), PERMANENT boundary, not a fix candidate | Ktor 25, Kotest 52, MockK (`mockk<T>`, `internalMockk`), SQLDelight 1 = 4 | jackson-module-kotlin 19, koin-core 7 | 6 | yes (MockK `mockk<T>`, Kotest `shouldBeInstanceOf<T>`) |
| 1 | Extension property refused by the metadata front-end ("has a receiver type") | Ktor 31, clikt 7, Okio 9, arrow-fx 1 = 4 | ktor-client-core | 5 | no |
| 2 (tie) | Default-argument omission collides with another overload (FIDELITY-01) | Ktor 7, MockK (`verify`/`internalVerify`), Kotest 5, Okio 12 = 4 | -- | 4 | no (MockK worked around) |
| 2 (tie) | `vararg` not last (v1 limit) | Ktor 6, MockK `mockkClass`, SQLDelight 4 (incl. `LogSqliteDriver`), Kotest 1 = 4 | -- | 4 | yes (SQLDelight `addListener`/`removeListener`, MockK `mockkClass`) |
| 2 (tie) | `@JvmInline value class` family (FUTURE-05, incl. SUSPEND-02-compounding) | Kotest 4+6, Okio 7, SQLDelight 3, arrow-fx (`NonEmptyList`) = 4 | -- | 4 | yes (SQLDelight `QueryResult.Value`) |
| 2 (tie) | Suspend function with default-valued parameter (SUSPEND-02) | Ktor 24, arrow-fx (most of 44, all 8 `parZip`), SQLDelight 2, Kotest value-class variant 6 = 4 | -- | 4 | yes (arrow-fx `parZip`, reached via plain Java `ParZipKt`) |
| 6 | Sealed hierarchy with unemittable child (SEALED-01) | kotlinx-io 3, Okio 2, SQLDelight 1 = 3 | exposed-core `ForUpdateOption` | 4 | no |
| 7 (tie) | Unresolved supertype classifier on the classpath (`kotlin/Throwable`, `Cloneable`, `Comparable`) | Okio 3, Kotest 1, SQLDelight 1 = 3 | -- | 3 | no |
| 7 (tie) | Type alias / generic type alias needing a type lambda | Ktor 3, arrow-fx 2, Kotest 1 = 3 | -- | 3 | no |
| 9 (tie) | Primitive-element `vararg` (v1 limit) | Kotest 48, Okio 1 = 2 | -- | 2 | yes (Okio `ByteString.of`) |
| 9 (tie) | Generic `@JvmInline value class` box/unbox ABI (FUTURE-05 subset) | SQLDelight, arrow-fx = 2 | -- | 2 | yes |
| 11 (tie) | Kotlin interface abstract `val` implemented from Scala gives `$init$` NoSuchMethodError | SQLDelight (`QueryResult`) | v0.14 "abstract-member defaults" pool | 1+ | yes |
| 11 (tie) | Interface `vararg` has no Seq-to-array runtime forwarder | SQLDelight (`notifyListeners`) | -- | 1 | yes |
| 11 (tie) | Cross-file toplevel same-erased-signature collision ("member name collision") | Kotest 9 | -- | 1 | no |
| 11 (tie) | Nested class / nested-class type reference; class-level applied f-bound (BOUNDS-02 residual) | Ktor 2+1; Ktor 1 | exposed-core nested enums | 1-2 | no |

Permanent boundaries (un-ranked): reified type parameters (FUTURE-01, first row); class-level applied f-bound / BOUNDS-02, which is
blocked upstream at scala/scala3#27176 (wait for upstream, no workaround facade).

Not engine gaps (do not rank): clikt `by argument()` / `by option()` delegation has no Scala spelling; Okio `ByteString` `[size]`
runtime-backing skip logs but reads correctly; MockK JDK 21 self-attach prints a warning only; sibling version skew (coroutines
1.10.2 vs 1.11.0, kotlin-reflect 2.2.21 vs 2.3.21, kotlinx-io 0.9.1 vs 0.9.2) is observed, not a collision.

MockK's 56 headline front-end diagnostics: the committed evidence (`132-02-SUMMARY.md`, `132-VERIFICATION.md`) records only the
count, not the printed list, so they cannot be classified from committed files. By analogy with Ktor (31 of 34) and clikt/Okio
they are plausibly dominated by the extension-property refusal (rank 1), but that is unverified; the next milestone's planner
should re-print and classify them before ranking.

The 8 older proof tests carrying the vacuous `declarationNameOf(render())` gate pattern (recorded, not swept, D-06):
`AtomicfuRealLibraryConsumerProofTest`, `ExposedCoreRealLibraryConsumerProofTest`, `KotlinLoggingRealLibraryConsumerProofTest`,
`KotlinxCollectionsImmutableRealLibraryConsumerProofTest`, `KotlinxHtmlRealLibraryConsumerProofTest`,
`KotlinxSerializationJsonRealLibraryConsumerProofTest`, `KtorClientCoreRealLibraryConsumerProofTest`,
`SerializationCoreRealLibraryConsumerProofTest`.

### Carry-forward items

- The kotlinx-io `mapperUnsupported` gate fix landed in 134-02 (dotted-name assertions, positive control, negative control shown to fail).
- Open decision (D-07): COMMUNITY2-05/07/08 were ticked `[x]` as "Complete (measured PARTIAL)" against 132-05-PLAN's own rule (tick only on FULL PASS); COMMUNITY2-10 follows the same convention. The user has not yet decided whether PARTIAL libraries (arrow-fx-coroutines, Okio, SQLDelight) should tick `[x]`.
- The 145 collapsed-fixture `[E018]` failures are baseline failures; their fix is deferred to the last project phase.
- A Scala nightly leg is a separate phase (145); TESTUTIL-03 (Phase 144) and the braces task (Phase 146) are untouched here.
- The 33 pre-existing kettle-gradle-plugin failures were invisible until the sweep fixed that module's test compile; they are a candidate for the fix milestone (not engine-gap related).


## Verdict

COLLISION-CHECK: ZERO COLLISION (8 libraries, Scala 3.9.0 single leg)
BLANKET-GATE: PASS (zero regression vs frozen baseline, Scala 3.9.0 single leg)
ZERO-ENGINE-FIX: PASS (69 Thread A commits; sole build-file touch is eb929de9 harness wiring)

PHASE134-GATE: PASS (disclosure matrix clean, collision check recorded, blanket gate zero regression, zero engine fix; Scala 3.9.0 single leg)
