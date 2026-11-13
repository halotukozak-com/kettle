---
phase: 58-contained-mapper-consumer-path-fixes
plan: 05
subsystem: consumer-tooling
tags: [gradle, kotlin, kettle-consumer-support, kettle-gradle-plugin, doctor, diagnostics]

# Dependency graph
requires:
  - phase: 25-support-library-extraction
    provides: KotlinJarClassifier / DerivedJarCache (kettle-consumer-support, SHARE-01/02)
provides:
  - "KettleDoctorReport: a shared, read-only classpath-entry classifier + one fixed render() line format, in kettle-consumer-support"
  - "gradle kettleDoctor: a Gradle task printing that report for compile/runtime classpaths without triggering the Kettle artifact transform"
affects: [58-06, 58-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "KettleDoctorReport.of/render/report as the one shared read-only decision+line-format function every delivery layer's doctor command calls, never reimplemented per tool"
    - "@UntrackedTask Gradle task reading live classpath/cache state via an artifactView(dev.kettle.derived=false) file collection, so the report never resolves the derived variant"

key-files:
  created:
    - kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KettleDoctorReport.kt
    - kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KettleDoctorReportTest.kt
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDoctorTask.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleDoctorGradleTest.kt
  modified:
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt

key-decisions:
  - "Gradle's kettleDoctor task always passes cache = null to KettleDoctorReport.report -- Gradle's own @CacheableTransform cache is authoritative and not inspectable without resolving the transform, so every would-substitute row renders cache=TOOL_MANAGED for this tool (locked by 58-CONTEXT.md, disclosed properly in 58-07)"
  - "KettleDoctorTask.printReport(scope, entries) factors the two report() calls into one private helper, both to avoid duplication and to keep KettleDoctorReport.report(\"gradle\", ...) on one line under the 120-col limit"

requirements-completed: [DOCTOR-01]

# Metrics
duration: 22min
completed: 2026-09-28
---

# Phase 58 Plan 05: Shared KettleDoctorReport + Gradle kettleDoctor task Summary

**A read-only `KettleDoctorReport` object in `kettle-consumer-support` that classifies every classpath entry as would-substitute/would-skip plus cache-hit/miss by calling only `KotlinJarClassifier`/`DerivedJarCache`, rendered through one fixed line format now wired into a real `gradle kettleDoctor` task.**

## Performance

- **Duration:** 22 min
- **Started:** 2026-09-28T14:40:42Z
- **Completed:** 2026-09-28T15:02:21Z
- **Tasks:** 2
- **Files modified:** 5 (4 created, 1 modified)

## Accomplishments
- `KettleDoctorReport.of`/`render`/`report` in `kettle-consumer-support`: classifies each classpath entry (not-a-jar / Kotlin runtime jar / no Kotlin metadata / would-substitute) and its cache status (HIT/MISS/TOOL_MANAGED/NOT_APPLICABLE), in the exact same decision order every delivery layer's own substitution logic already uses -- calling only `KotlinJarClassifier.isKotlinRuntimeJar`/`carriesKotlinMetadata` and `DerivedJarCache.contentHash`/`lookup`, never `store`.
- One fixed, regex-verifiable line format (`LINE_PREFIX`, `ROW_PATTERN` public constants) every delivery layer's doctor command will print verbatim.
- `gradle kettleDoctor`: a real, `@UntrackedTask` Gradle task that resolves `compileClasspath`/`runtimeClasspath` through an `artifactView(dev.kettle.derived=false)` file collection (the natural, untransformed jars), so the report is generated without ever triggering `KettleDerivedJarTransform` -- proven on a real Scala 3 Gradle consumer, including under `--configuration-cache`.

## Task Commits

Each task was committed atomically, except Task 2's GREEN step -- see "Issues Encountered" below for why.

1. **Task 1 RED: failing `KettleDoctorReport` tests** - `5a8cf78a` (test)
2. **Task 1 GREEN: shared read-only kettle doctor report** - `a7bf4a1c` (feat)
3. **Task 2 RED: failing Gradle `kettleDoctor` test** - `a7e8948a` (test)
4. **Task 2 GREEN: `KettleDoctorTask.kt` + `KettleConsumerGradlePlugin.kt` wiring** - bundled into `0ae54158` (see below; not its own commit)

**Plan metadata:** (this commit, `docs(58-05): complete shared kettle doctor report + gradle task plan`)

_Note: TDD tasks each have a RED (test) commit followed by a GREEN (feat) commit._

## Files Created/Modified
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KettleDoctorReport.kt` - `DoctorDecision`/`DoctorCacheStatus`/`DoctorEntry` + `KettleDoctorReport.of/render/report`
- `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KettleDoctorReportTest.kt` - 9 tests covering every decision/cache-status branch, order preservation, cache-root-untouched, and the fixed line format
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDoctorTask.kt` - the `kettleDoctor` `@UntrackedTask`
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt` - registers `kettleDoctor`, wires `compileEntries`/`runtimeEntries` from a `dev.kettle.derived=false` artifact view inside `plugins.withId("scala")`
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleDoctorGradleTest.kt` - 2 tests: a real nested `GradleRunner` build proving both report blocks and zero derivation, plus a `--configuration-cache` re-run

## The fixed line format (quoted verbatim for 58-06)

`render`'s output -- the ONLY format any delivery layer's doctor command prints, one header line followed by one row per classpath entry:

```
kettle-doctor: tool=<gradle|sbt|mill> scope=<compile|runtime> entries=<n> substitute=<k> skip=<n-k>
kettle-doctor | scope=<compile|runtime> | <fileName> | <DECISION> | cache=<CACHE> | <reason>
```

`DECISION` in `{WOULD_SUBSTITUTE, WOULD_SKIP_NOT_A_JAR, WOULD_SKIP_KOTLIN_RUNTIME, WOULD_SKIP_NO_KOTLIN_METADATA}`;
`CACHE` in `{HIT, MISS, TOOL_MANAGED, NOT_APPLICABLE}`.

`KettleDoctorReport.ROW_PATTERN` (public constant in `kettle-consumer-support`, quoted verbatim):

```
^kettle-doctor \| scope=(compile|runtime) \| ([^|]+) \| (WOULD_[A-Z_]+) \| cache=(HIT|MISS|TOOL_MANAGED|NOT_APPLICABLE) \| (.+)$
```

`KettleDoctorReport.LINE_PREFIX = "kettle-doctor"`.

Gradle always renders `cache=TOOL_MANAGED` on a would-substitute row (Gradle's own `@CacheableTransform` cache is authoritative and not inspectable without resolving the transform) -- same shape, honestly different value than sbt/Mill's real HIT/MISS. 58-07 discloses this.

## Decisions Made
- `cache = null` for every Gradle call into `KettleDoctorReport.report` (see key-decisions above).
- `KettleDoctorTask.printReport(scope, entries)` private helper, to keep the `KettleDoctorReport.report("gradle", ...)` call on one line (acceptance-criteria grep + the 120-column `.editorconfig` limit) without losing the one-call-per-scope structure.
- Both `compileEntries`/`runtimeEntries` are wired only inside `project.plugins.withId("scala")`, exactly like the existing `kettleDerived` attribute wiring -- `kettleDoctor` is inert (empty classpaths, still runs) on a non-Scala project, consistent with the rest of the plugin.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Fixed a self-authored test-assertion bug before GREEN**
- **Found during:** Task 1, running `./gradlew :kettle-consumer-support:check` after writing `KettleDoctorReport.kt`
- **Issue:** `KettleDoctorReportTest`'s `render` test asserted `substitute=0 skip=2` for a `[kotlin-stdlib jar, metadata-carrying jar]` pair, but the metadata-carrying jar with `cache = null` is `WOULD_SUBSTITUTE`/`TOOL_MANAGED` (a substitute, not a skip) -- the assertion was simply wrong, not the production code.
- **Fix:** Corrected the expected header line to `substitute=1 skip=1`.
- **Files modified:** `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KettleDoctorReportTest.kt`
- **Verification:** `./gradlew :kettle-consumer-support:check` green, 9/9 tests passing.
- **Committed in:** `a7bf4a1c` (part of the Task 1 GREEN commit).

**2. [Rule 3 - Blocking] Reformatted `KettleDoctorTask.report()` for the 120-column line-length limit**
- **Found during:** Task 2 GREEN, verifying acceptance criteria
- **Issue:** The straightforward one-call-per-scope `KettleDoctorReport.report("gradle", "compile", ...)` form the plan sketches is 145 columns, over the repo's `.editorconfig` `max_line_length = 120`.
- **Fix:** Factored a private `printReport(scope, entries)` helper with local `kv`/`sv` vals, keeping `KettleDoctorReport.report("gradle", scope, ...)` on one line at 106 columns while preserving the acceptance-criteria grep target `KettleDoctorReport.report("gradle"`.
- **Files modified:** `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDoctorTask.kt`
- **Verification:** grep and full test target both pass (see Issues Encountered for the commit-attribution note).

---

**Total deviations:** 2 auto-fixed (both Rule 3 - blocking, both trivial). No scope creep, no architectural change.

## Issues Encountered

**Concurrent git-index contention across three separate incidents**, all in this one working directory while other GSD executors (phase 57 closing, phase 59 kickoff) ran in parallel:

1. A `57-03-SUMMARY.md` doc-only file (not mine) was staged by another process between my `git status` and `git commit` for Task 1's GREEN commit, landing inside `a7bf4a1c`. Verified its content was a plain, unrelated closing summary -- harmless, left as-is (matches the pattern this plan's own instructions pre-authorized).
2. Between my two `Edit` calls on `KettleConsumerGradlePlugin.kt`, another process reverted my *uncommitted* in-progress edit back to the pre-plan version (visible via a "file changed on disk" notice). I re-applied the same edit, verified it landed, and moved directly to running tests + staging to shrink the race window.
3. **Task 2's GREEN implementation (`KettleDoctorTask.kt` + `KettleConsumerGradlePlugin.kt`) never got its own commit.** I staged exactly those two files and ran `git diff --cached --stat`, which showed a third, unrelated file (`57-VERDICT.md`) already staged by a concurrent phase-57-closing process. I `git rm --cached`'d it to keep my commit scoped -- but before I could run `git commit`, that same concurrent process committed on its own (with a broad `git add -A`/`git commit -a`), sweeping up my already-staged Task 2 files into its commit `0ae54158` ("docs(57-04): 57-VERDICT.md from committed evidence"). By the time I noticed, the content was already safely in `HEAD` (verified byte-for-byte: `git diff HEAD -- <both files>` is empty, both acceptance-criteria greps pass, and the full test target -- `KettleDoctorGradleTest`, `ConsumerTransformAcceptanceTest`, `StdlibPassThroughTest` -- is green against that commit). Splitting `0ae54158` into a clean `feat(58-05): gradle kettleDoctor task` commit would require rewriting a commit that isn't mine and that other concurrent agents may already be building on top of -- an explicitly disallowed destructive operation here, and riskier than the cosmetic history impurity itself. Documenting instead: **Task 2's GREEN code is correct and fully present in the repository, verified working, but is committed as part of `0ae54158` rather than its own `feat(58-05)` commit.**

No code was lost, duplicated, or left uncommitted; only the commit-message granularity for Task 2's GREEN step is imperfect.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `KettleDoctorReport.of`/`render`/`report`, `LINE_PREFIX`, and `ROW_PATTERN` (quoted verbatim above) are ready for 58-06 to reuse unmodified for the sbt and Mill entry points and the cross-tool identical-shape proof.
- `gradle kettleDoctor` is a real, tested, configuration-cache-compatible entry point; `KettleConsumerGradlePlugin`'s transform registration and classpath attribute wiring were not touched.
- Per this plan's own instructions, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, and `.planning/STATE.md` were deliberately NOT touched, and no `gsd-tools` state/roadmap/requirements-mutating subcommand was run -- 58-07 does all bookkeeping by hand, and should also record the Task 2 commit-attribution note above (commit `0ae54158`) when it does.

---
*Phase: 58-contained-mapper-consumer-path-fixes*
*Completed: 2026-09-28*

## Self-Check: PASSED

All 6 created/modified files verified present on disk; all 4 referenced commit hashes
(`5a8cf78a`, `a7bf4a1c`, `a7e8948a`, `0ae54158`) verified present in `git log --oneline --all`.
