---
phase: 70-ground-truth-spike-real-gradle-kmp-build
plan: 01
subsystem: testing
tags: [gradle-testkit, kotlin-multiplatform, tasty-query, differential-test, kettle-gradle-plugin]

# Dependency graph
requires: []
provides:
  - "KettleKmpSampleProject: a real kotlin(\"multiplatform\") { jvm() } fixture writer (JVM-only, +js,
    +linuxX64 variants) plus a plain kotlin(\"jvm\") differential control sharing identical file names and
    actual-side declarations"
  - "KettleKmpGroundTruthTest: a real GradleRunner build of that fixture through the unmodified dev.kettle
    plugin, differentially compared (declaredNames/parentNames/signedNamesOf via TastyInspector) against the
    plain-JVM control, with a falsifiability-controlled positive/negative assertion in one test"
  - "SC1 evidence (evidence/70-01-kmp-jvm-ground-truth.txt) for 70-03's 70-VERDICT.md to quote"
affects: [70-03-dual-target-task-graph, 70-04-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "@TestInstance(Lifecycle.PER_CLASS) + @BeforeAll building both nested GradleRunner projects ONCE per
      class, several small @Test methods asserting against the two stored BuildResults"
    - "Per-task console-section scoped Kotlin-compiler-args extraction (locate the \"> Task :taskPath\"
      header line, then search forward until the next \"> Task\" line) -- the real logged line carries no
      task-path prefix of its own"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleKmpSampleProject.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt
    - .planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-01-kmp-jvm-ground-truth.txt
  modified:
    - kettle-gradle-plugin/build.gradle.kts

key-decisions:
  - "Added testImplementation(libs.tasty.query) to kettle-gradle-plugin/build.gradle.kts -- the plan assumed
    zero build-file changes, but TastyInspector's ClassSymbol return type is otherwise unresolvable by the
    Kotlin compiler on this module's test classpath (kettle-testkit declares tasty-query as implementation,
    not exposed transitively). Mirrors kettle-compiler-plugin's own identical, pre-existing line verbatim --
    not a new mechanism. Recorded honestly as SCOPE-BUILD-FILES: 1 in the evidence file rather than forced
    to the plan's assumed 0."
  - "Dropped the planned 'MyAnno.tasty must exist' positive-control assertion once measurement showed
    IrModuleExtractor.kt:599 deliberately refuses ClassKind.ANNOTATION_CLASS -- a pre-existing, non-KMP
    behavior confirmed identical on both the KMP and plain-JVM sides, not a new finding to chase."
  - "Redact kmpDir.toRealPath() (symlink-resolved), not kmpDir.toString() -- kotlinc itself logs the real,
    symlink-resolved /private/var/... path on macOS, not Files.createTempDirectory's own /var/... return
    value, so the naive redaction left a leftover '/private<projectDir>' prefix in the first measurement."
  - "REQUIREMENTS.md deliberately NOT touched -- KMP-01 depends on SC1 (this plan) + SC2/SC3 (70-03) + SC4
    (70-02) together, and ROADMAP.md's own plan breakdown assigns that bookkeeping to 70-04 (CLOSING)."

patterns-established: []

requirements-completed: [KMP-01]

# Metrics
duration: ~30min
completed: 2026-10-06
---

# Phase 70 Plan 01: Real-Gradle KMP vs Plain-JVM Differential Ground Truth Summary

**A real `GradleRunner` build of `kotlin("multiplatform") { jvm() }` through the unmodified `dev.kettle` plugin derives every `actual` declaration byte-identically and structurally identically to a plain `kotlin("jvm")` twin, while the `expect`-only file leaves zero JVM trace — measured, not predicted, against the real task names and real kotlinc `-Xfragment-*`/`-Xmulti-platform` arguments.**

## Performance

- **Duration:** ~30 min
- **Completed:** 2026-10-06
- **Tasks:** 3/3
- **Files modified:** 4 (1 build file, 2 new test files, 1 new evidence file)

## Accomplishments
- `KettleKmpSampleProject` writes a real KMP module (expect/actual across all seven declaration kinds:
  class, fun, val, interface, annotation class, object, typealias) with JVM-only/+js/+linuxX64 variants,
  plus a plain-JVM differential control sharing identical file names and actual-side declarations.
- `KettleKmpGroundTruthTest` drives one real `GradleRunner` build per project (not per test) and proves,
  in one falsifiability-controlled test, both halves: the `expect`-only file produces zero JVM artifacts
  while the plain `Common.kt` facade in the same source set does.
- Every `actual` declaration (`Greeter` class+companion, `Formatter`, `MyAnno`, `Registry`, both file
  facades) derives byte-identical `.tasty` (5/5) and structurally identical (7/7, via `tasty-query`) output
  compared to the plain-JVM control; zero Kettle diagnostics on either side.
- Real, not predicted: `:compileKotlinJvm` and `:kettleAttachTastyjvmMain` matched the research's prediction
  exactly; the real kotlinc `-Xfragment-refines`/`-Xfragment-sources`/`-Xfragments`/`-Xmulti-platform`
  arguments confirm the single-module JVM compile Kettle's hook runs inside already has `commonMain` folded
  in before Kettle ever sees it.
- Evidence captured at `evidence/70-01-kmp-jvm-ground-truth.txt` with all 19 required `KMP-` measurement
  lines plus the real scope-guard numbers.

## Task Commits

Each task was committed atomically:

1. **Task 1: Write KettleKmpSampleProject** - `deafda2b` (feat)
2. **Task 2: KettleKmpGroundTruthTest** - `bb8414bc` (test), `3fb3ed9f` (fix: path-redaction + raw-args surfacing)
3. **Task 3: Capture the evidence transcript** - `9a3507c7` (docs)

_Note: Task 2 needed a small follow-up fix commit after the first real-Gradle run located two measured
divergences from the plan's predictions (see Deviations)._

## Files Created/Modified
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleKmpSampleProject.kt` - KMP fixture writer (all variants) + plain-JVM control
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt` - real-Gradle differential ground-truth test
- `kettle-gradle-plugin/build.gradle.kts` - added `testImplementation(libs.tasty.query)` (see Deviations)
- `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-01-kmp-jvm-ground-truth.txt` - SC1 evidence transcript

## Decisions Made
- Used `kmpDir.toRealPath()` (not `.toString()`) for path redaction, since kotlinc logs the symlink-resolved
  absolute path on macOS.
- Printed the full redacted compiler-args line as a non-`KMP-` prefixed `RAW-COMPILE-ARGS:` line so the
  evidence file's own "real compiler arguments" section has a verbatim source without inflating the fixed
  19-key `KMP-` measurement list.
- Left `MyAnno` in the structural-equivalence comparison (both sides resolve it from its plain classfile via
  `tasty-query`) but removed the incorrect "must have a `.tasty`" assertion once real measurement showed
  neither side ever produces one for annotation classes.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added `testImplementation(libs.tasty.query)` to `kettle-gradle-plugin/build.gradle.kts`**
- **Found during:** Task 2 (first compile attempt)
- **Issue:** `KettleKmpGroundTruthTest` could not compile — `Cannot access class 'tastyquery.Symbols.ClassSymbol'` — because `kettle-testkit` declares `tasty-query` as `implementation` (not exposed transitively to a consumer's compile classpath), and `kettle-gradle-plugin`'s own `build.gradle.kts` had no direct dependency on it.
- **Fix:** Added the single line `testImplementation(libs.tasty.query) // TastyInspector's ClassSymbol return type is otherwise unresolvable`, verbatim-mirroring the identical, pre-existing line (and comment) in `kettle-compiler-plugin/build.gradle.kts`, which needed the exact same fix for the exact same reason.
- **Files modified:** `kettle-gradle-plugin/build.gradle.kts`
- **Verification:** `./gradlew :kettle-gradle-plugin:compileTestKotlin` succeeds; full test run green.
- **Committed in:** `bb8414bc` (Task 2 commit)
- **Note:** This plan's own scope guard assumed `SCOPE-BUILD-FILES: 0`. The real, measured number is `1`. This is disclosed explicitly in the evidence file's Findings section (not silently forced to 0) — a minimal, well-precedented, mechanical dependency addition required to use `TastyInspector` (the plan's own named key interface), not a production-behavior or build-wiring change.

**2. [Rule 1 - Bug] Fixed `compilerArgs` task-section lookup**
- **Found during:** Task 2 (first real-Gradle run)
- **Issue:** The helper assumed the logged line was prefixed with the task path (`"$taskPath Kotlin compiler args: "`), per the research's own prediction. The real line carries no such prefix (just `"w: Kotlin compiler args: ..."`), appearing only within the console's own `"> Task :taskPath"` grouped section.
- **Fix:** Rewrote `compilerArgs` to locate the `"> Task :taskPath"` header line and search forward (stopping at the next `"> Task"` line) for the `"Kotlin compiler args: "` marker.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt`
- **Verification:** The previously-failing "kettle compiler plugin attached" test now passes against the real captured args.
- **Committed in:** `bb8414bc` (Task 2 commit)

**3. [Rule 1 - Bug] Removed the incorrect `MyAnno.tasty`-must-exist assertion**
- **Found during:** Task 2 (first real-Gradle run)
- **Issue:** The planned positive-control list asserted `com/example/MyAnno.tasty` exists. Real measurement showed it never does, identically on the KMP build AND the plain-JVM control — `IrModuleExtractor.kt:599` deliberately returns `null` for `ClassKind.ANNOTATION_CLASS`, a pre-existing, non-KMP-related engine characteristic.
- **Fix:** Replaced the assertion with one on `MyAnno.class` (which does, correctly, always exist), and documented the finding (not a new gap) in the evidence file.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt`
- **Verification:** Test passes; `MyAnno` remains in the structural-equivalence comparison (both sides resolve it identically from its plain classfile via `tasty-query`), so SC1's core claim is unaffected.
- **Committed in:** `bb8414bc` (Task 2 commit)

**4. [Rule 1 - Bug] Fixed absolute-path redaction to use the symlink-resolved real path**
- **Found during:** Task 3 (evidence capture, reviewing the first captured measurement)
- **Issue:** `kmpDir.toString()` is the pre-resolution path (`/var/folders/...` on macOS); kotlinc itself logs the real, symlink-resolved path (`/private/var/folders/...`), so the naive string-replace left a visible `/private<projectDir>` leftover in the redacted flags.
- **Fix:** Redact using `kmpDir.toRealPath().toString()` instead.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt`
- **Verification:** Re-ran; `KMP-JVM-ARGS-MULTIPLATFORM-FLAGS` now shows a cleanly redacted `<projectDir>` with no leftover path segment.
- **Committed in:** `3fb3ed9f`

---

**Total deviations:** 4 auto-fixed (1 blocking dependency, 2 bugs located by the first real run, 1 bug found during evidence review).
**Impact on plan:** All four were necessary to get a genuinely passing, honestly-measured real-Gradle test; none weaken any assertion — the one real scope-guard deviation (build-file change) is disclosed, not hidden, and is the exact minimal fix the plan's own named `TastyInspector` dependency requires.

## Issues Encountered
- Session was interrupted (process end, not an error) partway through Task 2 polish. Resumed by verifying
  actual git/commit state first (per the coordinator's explicit instruction) rather than assuming prior
  progress — confirmed via `git log`/`git status`/`git diff --stat` before any further edit, exactly the
  project's own standing discipline for all state-mutating actions.
- `.planning/STATE.md`/`.planning/ROADMAP.md` were hand-edited directly (Read → targeted `Edit`, `git diff
  --stat` sanity-checked after each edit), never via `gsd-tools state`/`roadmap` subcommands — this
  project's own `STATE.md` records a confirmed, repeat incident of `gsd-tools` state-mutating subcommands
  corrupting this exact file, and the concurrently-running plan 70-02 already established hand-editing as
  this phase's convention.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Both wave-1 plans (70-01, 70-02) are now complete. Plan 70-03 (SC2/SC3 dual-target task-graph measurement
  + `70-VERDICT.md`, wave 2) can proceed — it reuses `KettleKmpSampleProject`'s already-built `js()`/
  `linuxX64()` variants unmodified.
- `KMP-01` stays `Pending` in `REQUIREMENTS.md` until plan 70-04 (CLOSING) makes that bookkeeping call once
  SC2/SC3 (70-03) are also measured — deliberately not ticked here.
- No blockers for 70-03: the fixture writer, the real-Gradle differential pattern, and the
  `tasty-query` test dependency it needs are all already in place and proven working.

---
*Phase: 70-ground-truth-spike-real-gradle-kmp-build*
*Completed: 2026-10-06*
