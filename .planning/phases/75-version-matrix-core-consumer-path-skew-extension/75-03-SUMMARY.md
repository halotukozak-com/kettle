---
phase: 75-version-matrix-core-consumer-path-skew-extension
plan: 03
subsystem: testing
tags: [kotlin, multiplatform, value-class, suspend, expect-actual, version-skew, kettle-mapper]

requires:
  - phase: 75-02
    provides: "registerRealKotlincSkewBuild(label, compiler, stdlib, kotlinVersion) shared helper and the three-line (kt24/kt20/kt19) skew jar matrix"
provides:
  - "All seven KOTVER-06 construct categories (data class, enum, generics, sealed hierarchy, suspend fn, value class, KMP expect/actual) curated in the kettle.skew.* fixture and proven on every Kotlin-matrix line"
  - "registerRealKotlincSkewBuild extended to real multiplatform compilation (-Xmulti-platform -Xexpect-actual-classes -Xcommon-sources), with an optional languageVersion parameter"
  - "The pinned-line skew jar (kt24) moved off the KGP kotlin(\"jvm\") sourceSet onto the same real-kotlinc helper as kt20/kt19 -- all three lines now share one out-of-process kotlinc route"
  - "A genuine pre-existing KotlinToScala3Mapper bug fixed: a redundant, never-resolving jvmMethodName-aliased forwarder was synthesized for every value-class-parameter-erased function; render/twice in the already-shipped kettle.reach fixture now actually execute through Scala instead of silently falling back"
affects: [75-04]

tech-stack:
  added: []
  patterns: ["registerRealKotlincSkewBuild(label, compiler, stdlib, kotlinVersion, languageVersion) extended with a nullable languageVersion and shared common+platform multiplatform JavaExec shape, reused by all three skew lines"]

key-files:
  created:
    - kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewValue.kt
    - kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSuspend.kt
    - kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewActual.kt
    - kettle-testkit/src/skewFixture/common/kettle/skew/SkewExpect.kt
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/evidence/75-03-construct-coverage.txt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "All three kotlinc lines compiled the new multiplatform shape on the FIRST real attempt -- no fallback to -Xfragments or a dropped -Xexpect-actual-classes was needed on kt20 or kt19"
  - "Fixed the redundant jvmMethodName-alias mapper bug rather than working around it by reshaping metersRaw -- there is no 'shipped' param-position value-class shape that avoids it (render/twice already hit the identical bug), so reshaping would not have helped; the one-line guard fix (adding `&& !realHostNameMangled`) mirrors the exact exclusion already applied to the sibling operator-alias block"

patterns-established:
  - "One shared out-of-process multiplatform kotlinc route (common+platform source dirs, -Xcommon-sources with explicit file paths) now serves all three Kotlin-matrix skew lines, not just the pinned line's actual-typealias fixtures"

requirements-completed: []  # 75-04 (closing plan) owns KOTVER-06/KSKEW-01 bookkeeping

duration: ~2h (including root-cause investigation of a genuine pre-existing mapper bug)
completed: 2026-10-09
---

# Phase 75 Plan 03: Suspend, Value Class and Expect/Actual in the Version-Skew Fixture Summary

**Grew the `kettle.skew.*` consumer-path fixture from four to all seven KOTVER-06 construct categories (added `@JvmInline value class Meters`, top-level `suspend fun answerLater`, and a KMP `expect`/`actual` `Tally`/`platformTag` pair), moved all three Kotlin-matrix lines onto one shared real-multiplatform-kotlinc route, and fixed a genuine pre-existing `KotlinToScala3Mapper` bug the new stricter consumer assertion surfaced.**

## Performance

- **Duration:** ~2h (test-writing and build-file work was straightforward; most of the time went into root-causing a 3-line consumer-test failure that turned out to be a genuine, previously-masked mapper bug, not a skew-specific gap)
- **Tasks:** 2/2 completed (RED in Task 1, GREEN + root-cause fix + whole-module + LTS-leg verification + commit in Task 2)
- **Files modified:** 10 (committed together, per the plan's own Task 2 instruction to commit both tasks' files in one commit)

## Accomplishments

- `kettle.skew.*` now carries one curated fixture per all seven categories (data class, enum, generics, sealed hierarchy, suspend fn, value class, KMP expect/actual) -- `SkewFixtureHygieneTest`'s new `constructCategories` map asserts every category's class entries are present in every one of the three jars, plus a dedicated ASM descriptor check proving `answerLater` is compiled as a real suspend function (`Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`) on every line.
- `registerRealKotlincSkewBuild` extended to genuine multiplatform compilation: common+platform source dirs, `-Xmulti-platform -Xexpect-actual-classes -Xcommon-sources=<explicit file paths>`, and a new nullable `languageVersion` parameter (null for the pinned line -- compiler default, exactly what the old KGP build used; the derived major.minor for kt20/kt19, as before).
- The pinned-line skew jar (`skewFixtureKt24Jar`) moved off the KGP `kotlin("jvm")` sourceSet onto the same helper as kt20/kt19, reusing the already-declared `kotlinPinnedCompiler`/`kotlinPinnedStdlib` configurations (moved above the skew section, since the actual-typealias fixtures further down still need them too). The `kettle.skewFixture.kt24.jar` system property name is unchanged.
- All three lines compiled the new multiplatform shape on the first real attempt -- no fallback shape was needed on any line (`KMP-CLI-kt24`/`kt20`/`kt19` all recorded in evidence). Configuration cache verified clean across two successive runs on all three jar tasks.
- `VersionSkewConsumerProofTest`'s `skewConsumerSrc` extended to execute the value-class (`metersRaw(meters(6))`) and expect/actual (`new Tally(4).next()`, `platformTag()`) constructs through a real Scala 3 consumer, `-Werror` and `-Ycheck:all` clean, expected output `2|2|7|A3|By|6|5|jvm` on all three lines. A new hard assertion (holding on BOTH the "consumed correctly" and "cleanly skipped" outcomes) checks that none of the new construct names ever appear in `skipped`/`frontEndDiagnostics`/`mapperUnsupported`.
- That new hard assertion immediately caught a genuine, previously-invisible bug: `KotlinToScala3Mapper` unconditionally synthesizes a redundant, `jvmMethodName`-named alias forwarder for ANY function whose own parameter directly erases to a `@JvmInline value class` underlying type -- intended only for a real author `@JvmName` divergence, but kotlinc's own ABI-mangle hash (e.g. `metersRaw-ViiYUSw`) triggers the identical condition. That redundant forwarder's own `KOTLIN_VALUE_CLASS_MANGLED` resolution then scans for a FURTHER mangle suffix beyond the already-mangled name, which never exists, so it always lands in `d.skipped` -- harmlessly for the fixture's PRIMARY forwarder (which resolves fine independently), but confirmed to be the EXACT reason the already-shipped `kettle.reach` fixture's `render`/`twice` tests were silently taking the "cleanly skipped" fallback branch instead of ever actually executing through a real Scala consumer (their own marker-substring filtering absorbed the redundant skip without flagging it). Fixed with a one-line guard addition (`&& !realHostNameMangled`) mirroring the identical exclusion already applied to the sibling operator-alias block a few lines above. Verified via a full, clean (`--rerun-tasks`) `:kettle-mapper:test` + `:kettle-tasty-emitter:test` run (zero regressions) and confirmed `render`/`twice` now genuinely execute and assert their real values (`"user-42"`, `42`) instead of silently falling back.
- Whole-module check (`./gradlew :kettle-testkit:test --continue`): 271 tests, 2 failures (both pre-existing and already documented -- `DataObjectFixtureTest`, `RequestBodyFixtureTest`), zero new failures. LTS leg (`-PscalaTestVersion=3.9.0`) of the skew tests green too.

## Task Commits

1. **Task 1 (RED) + Task 2 (GREEN, mapper fix, whole-module + LTS verification, commit)** - `3c9092e3` (test) -- committed together per the plan's own Task 2 instruction (Task 1's action explicitly says "No commit yet").

## Files Created/Modified

- `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewValue.kt` - `@JvmInline value class Meters` + `meters`/`metersRaw` top-level funs
- `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSuspend.kt` - top-level `suspend fun answerLater`
- `kettle-testkit/src/skewFixture/common/kettle/skew/SkewExpect.kt` - `expect class Tally` + `expect fun platformTag` (common KMP source)
- `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewActual.kt` - the JVM `actual` half of the pair
- `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt` - KDoc updated to describe the now-shared multiplatform route across all categories, version-free
- `kettle-testkit/build.gradle.kts` - `registerRealKotlincSkewBuild` extended to multiplatform mode with a nullable `languageVersion`; `kotlinPinnedCompiler`/`kotlinPinnedStdlib` moved above the skew section; the KGP pinned-line sourceSet/Jar/Elements/dependency removed and replaced with `skewFixtureKt24Jar` via the shared helper; `tasks.test` wiring renamed accordingly (system property name unchanged)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` - `constructCategories` map (7 categories) asserted per jar; new suspend-descriptor ASM check
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` - consumer source extended to execute the value-class and expect/actual constructs; new hard "never skipped/diagnosed/refused" assertion for the new constructs, holding on both outcomes
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - one-line guard fix (`&& !realHostNameMangled`) excluding a value-class-parameter-mangled function from the redundant `jvmMethodName`-alias forwarder, mirroring the sibling operator-alias exclusion
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/evidence/75-03-construct-coverage.txt` - RED transcript, GREEN transcript, the mapper-bug root-cause writeup, the 7x3 outcome table, and all required `COVERAGE-*` machine markers

## Decisions Made

- **No fallback shape needed on any line:** all three kotlinc lines (kt24/kt20/kt19) compiled the new multiplatform CLI shape on the first real attempt. The plan's own pre-authorized fallbacks (dropping `-Xexpect-actual-classes`, or K2 fragment flags) were never invoked.
- **Fixed the mapper bug rather than reshaping the fixture:** the plan's own fallback instruction ("if it fails on all lines, swap to the nearest shipped shape") assumes some param-position value-class shape avoids the bug -- but none does; `render` (Long-underlying) already hit the identical bug, previously masked only by a test-filtering artifact. Fixing the one-line root cause was the only option that actually proves the category works, and it also correctly upgrades two already-shipped (but silently-not-actually-executing) `ValueClassConsumerProofTest` cases from a masked "cleanly skipped" to a genuine "SHIPPED" outcome.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug, found while completing this task's own GREEN] Fixed a redundant, never-resolving `jvmMethodName`-aliased forwarder for any value-class-parameter-erased function**
- **Found during:** Task 2 (GREEN) -- the new `metersRaw(meters(6))` consumer assertion failed identically on all three lines (kt24/kt20/kt19), which per the plan's own guidance ("fails on all lines including pinned = pre-existing Kettle limit") meant a root-cause investigation rather than a per-line exclusion.
- **Issue:** `KotlinToScala3Mapper.kt`'s `@JvmName`-alias block (`if (!isAbstract && !valueClassMemberBridge) { jvmMethodName?.let { ... forwarders += primary.copy(name = realJvmName) } }`) did not exclude `realHostNameMangled` (a parameter-position value-class erasure), so it synthesized a redundant forwarder named after kotlinc's own ABI-mangle hash (e.g. `metersRaw-ViiYUSw`) for every such function. That redundant forwarder's `KOTLIN_VALUE_CLASS_MANGLED` resolution then searched for a further mangle suffix beyond the already-mangled name, which never exists, landing it in `d.skipped` on every real derive. This bug pre-dated this plan and already silently affected the shipped `kettle.reach` fixture's `render`/`twice` functions -- confirmed via a scratch probe -- but was invisible because `ValueClassConsumerProofTest`'s own substring-based marker filtering absorbed the redundant skip message (which contains the construct's plain name as a substring of its own mangled name) into the "cleanly skipped" branch rather than flagging it, so those tests were silently falling back instead of ever actually executing Scala code.
- **Fix:** Added `&& !realHostNameMangled` to the existing guard condition, mirroring the identical exclusion the sibling operator-alias block (a few lines above) already applies for the same reason.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Verification:** Full clean (`--rerun-tasks`) `:kettle-mapper:test` and `:kettle-tasty-emitter:test` runs both GREEN (zero regressions). `ValueClassConsumerProofTest`'s `render`/`twice` tests confirmed to now take the "SHIPPED" branch and execute their real values (`"user-42"`, `42`) via a real Scala consumer, instead of the previously-masked "LOCATED SKIP" fallback. The new skew consumer test (`metersRaw(meters(6))`) now passes on all three lines.
- **Committed in:** `3c9092e3` (part of the Task 1+2 combined commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug blocking this task's own GREEN completion, in a module outside this plan's declared `files_modified` list but squarely the root cause)
**Impact on plan:** Necessary for correctness -- there was no way to prove the value-class category's param-position round-trip without this fix, since every param-position value-class shape (not just `metersRaw`) hits the identical bug. No scope creep beyond the one-line guard; verified with a full clean regression run of both affected modules.

## Issues Encountered

Diagnosing the mapper bug required tracing through `KotlinToScala3Mapper`/`RuntimeBackingSpec`/`ModuleFacadeRuntimeBacking` and a scratch (never-committed) debug probe to confirm the exact mechanism, since the printed skip message's "name" field was initially confusing (it comes from a SECOND, redundant `Forwarder` entry, not the primary one). All scratch debug code (a temporary test file and a temporary `System.err.println`) was removed before the final commit; `git show --stat HEAD` confirms only the 10 intended files landed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- KOTVER-06 (all seven construct categories, proven per Kotlin-matrix line on the consumer path) and KSKEW-01 (three jars sharing one real-kotlinc route) are both code-complete and green, but **not yet ticked in REQUIREMENTS.md** -- per this plan's own explicit instruction, 75-04 (the closing plan) owns all REQUIREMENTS.md/ROADMAP.md/STATE.md bookkeeping for this phase. `requirements-completed` is deliberately left empty above for that reason.
- The mapper fix is a genuine, standalone correctness improvement independent of this phase's own version-matrix scope -- it also retroactively corrects two previously-mischaracterized `ValueClassConsumerProofTest` cases (`render`, `twice`) from a masked skip to a real, verified SHIPPED execution. No further action needed; it is already covered by this plan's own commit and verified against both affected modules' full test suites.
- No new blockers introduced. The pre-existing `kettle-compiler-plugin/src/main` bump-regression and `DataObjectFixtureTest`/`RequestBodyFixtureTest` failures (documented in 75-01-SUMMARY.md) remain unfixed and un-widened-into, exactly as scoped.

---
*Phase: 75-version-matrix-core-consumer-path-skew-extension*
*Completed: 2026-10-09*

## Self-Check: PASSED

All 10 claimed created/modified files confirmed present on disk; claimed commit hash (`3c9092e3`) confirmed present in `git log --oneline --all`; both temporary scratch artifacts (the debug test file and the debug print statement) confirmed removed before commit; `git show --stat HEAD` confirmed to list exactly the 10 intended paths; `docs/FEATURE_PARITY.md` confirmed untouched and unstaged throughout.
