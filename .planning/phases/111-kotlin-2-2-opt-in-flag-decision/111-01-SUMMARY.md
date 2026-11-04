---
phase: 111-kotlin-2-2-opt-in-flag-decision
plan: 01
subsystem: testing
tags: [kotlin, gradle, kctfork, compiler-plugin, version-matrix, opt-in]

requires:
  - phase: 110-kotlin-2-1-gradle-wiring-parametrization
    provides: "registerKotlinLineTestTask shared helper (line, compatSeamDirs, mainOptIns, testOptIns,
      embeddableCompilerOnlyAtTestRuntime) and the per-line classpath-collision fix pattern"
provides:
  - "testKt22 Gradle task wired as the fifth representative Kotlin compiler line (2.2.21 + kctfork 0.9.0)"
  - "Fresh default-test baseline (tests=666 failures=0), none existed before this phase"
  - "Re-measured jar-shape/kctfork-pairing evidence and a flag-off testKt22 run classified CTXFLAG vs OTHER,
    the input plan 02's -Xcontext-parameters decision depends on"
affects: [111-02-flag-threading, 111-03-phase-close]

tech-stack:
  added: []
  patterns:
    - "Fifth per-line registerKotlinLineTestTask call site, reusing compatPre22+compatKt20"
    - "A line can need one more already-existing JetBrains opt-in marker beyond the neighbouring line's set,
      discovered only by a real compile, not by the jar-entry/javap checks alone"

key-files:
  created:
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/kt22-jar-probe.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/context-parameters-flag-smoke.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/test-default-pre.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/kt22-wiring-neutrality.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/kt22-classpath-fix.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/testKt22-first-run.txt
    - kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt
  modified:
    - gradle.properties
    - gradle/libs.versions.toml
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/RegistrarCompat.kt
    - kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt
    - kettle-compiler-plugin/src/compatKt20/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt

key-decisions:
  - "mainKt22 opts into one additional JetBrains marker (org.jetbrains.kotlin.DeprecatedForRemovalCompilerApi)
    beyond unsafeDuringIrConstructionOptIn, since the real 2.2.21 jar escalates compatPre22's old-accessor
    IrFunction members from a warning (still true at 2.1.21) to an opt-in-required error -- confirmed by
    decompiling both jars, not assumed from the research's 'zero new opt-in markers' prediction"
  - "testKt22 needed embeddableCompilerOnlyAtTestRuntime = true, the same classpath-collision fix Phase 110
    applied to line 21, confirmed by the same classpath-order diagnostic before applying it"

requirements-completed: []

duration: ~55min
completed: 2026-11-04
---

# Phase 111 Plan 01: Kotlin 2.2.x Line Wiring + Wave-0 Measurements Summary

**Wired testKt22 (Kotlin 2.2.21 + kctfork 0.9.0) as the fifth compiler-line Gradle task, fixed the same
classpath-collision class of bug Phase 110 found on 2.1.x, and measured a real flag-off first run: 32
failures are the `-Xcontext-parameters` family (CTXFLAG) plan 02 controls, 36 are unrelated (3 known
K1-BEHAVIOURAL ground-truth plus 33 Arrow failures gated by a completely different, undocumented-by-research
compiler flag, `-Xallow-holdsin-contract`).**

## Performance

- **Duration:** ~55 min
- **Completed:** 2026-11-04
- **Tasks:** 3 (plus one disclosed mid-task deviation requiring a second compile-gate attempt)
- **Files modified:** 13 (7 created, 6 modified)

## Accomplishments

- Re-measured (not assumed) the 2.2.21 jar's compat-seam/opt-in shape, kctfork 0.9.0's bundled compiler
  version, and the `-Xcontext-parameters` flag's behavior on 2.2.21/2.4.21/2.5.0-Beta2
- Captured the first-ever default-`test` baseline (tests=666 failures=0 errors=0 skipped=0) -- none existed
  before this phase
- Wired testKt22 as the fifth `registerKotlinLineTestTask` call site, with the other four lines' and
  default test's resolved runtime classpaths proven byte-identical before/after (twice, re-verified after
  the opt-in and classpath fixes)
- Diagnosed and fixed the same classpath-order `AbstractMethodError` collision Phase 110 found on line 21
- Ran testKt22 for real (flag off) and classified every one of 68 failures from its own compiler/assertion
  diagnostic: CTXFLAG=32, OTHER=36

## Task Commits

Each task was committed atomically:

1. **Task 1: Pre-change measurements** - `14e703da` (test)
2. **Task 2: Wire testKt22 (incl. the opt-in-marker deviation)** - `2db1fe13` (feat)
3. **Task 3a: Classpath-collision fix** - `1c869946` (fix)
3. **Task 3b: First real testKt22 run, classified** - `7e240d11` (test)

No separate plan-metadata commit beyond this SUMMARY's own.

## Files Created/Modified

- `gradle.properties` - `kettleKotlinLine22Version=2.2.21`
- `gradle/libs.versions.toml` - `kctfork-core-kt22 = 0.9.0`
- `kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` - header-only ledger (plan 02 populates it)
- `kettle-compiler-plugin/build.gradle.kts` - fifth `registerKotlinLineTestTask(line = "22", ...)` call,
  a new `deprecatedForRemovalCompilerApiOptIn` val, `embeddableCompilerOnlyAtTestRuntime = true`
- `kettle-compiler-plugin/src/compatPre22/.../RegistrarCompat.kt`,
  `.../ir/IrCompat.kt`, `kettle-compiler-plugin/src/compatKt20/.../MessageCollectorCompat.kt` - range
  comments widened `-2.1.x` -> `-2.2.x` (no code change)
- `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/*.txt` - six new evidence files (listed in
  frontmatter)

## Decisions Made

- Added `deprecatedForRemovalCompilerApiOptIn` to mainKt22's `mainOptIns` only (not testOptIns) -- the
  compat-seam file needing it is main-source-set-only; test code only calls its already-wrapped helpers.
- Set `embeddableCompilerOnlyAtTestRuntime = true` for line 22, only after the classpath-order diagnostic
  confirmed the same collision kt21 had, per the onboarding skill's own rule (never pre-emptively).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking issue] mainKt22 needed a second, new opt-in marker beyond what research predicted**

- **Found during:** Task 2's compile gate
- **Issue:** `compileMainKt22Kotlin` failed with 5 `[OPT_IN_USAGE_ERROR]` compile errors in
  compatPre22's `IrCompat.kt`, at every direct use of `IrFunction.valueParameters`/
  `contextReceiverParametersCount`/`extensionReceiverParameter`. Decompiling the real 2.2.21 jar showed these
  three members now carry `org.jetbrains.kotlin.DeprecatedForRemovalCompilerApi(deprecatedSince=_2_1_20)`
  (itself a `kotlin.RequiresOptIn` marker); the same class exists in the 2.1.21 jar, but the matching getters
  there carry only the plain `Deprecated: true` JVM flag with no such annotation -- the marker was escalated
  from warning to opt-in-required error between 2.1.21 and 2.2.21. 111-RESEARCH.md's Pattern 1/Code Examples
  and this plan's own acceptance criteria assumed "zero new opt-in markers" for mainKt22.
- **Fix:** Added one more entry to mainKt22's `mainOptIns` list (the exact mechanism this function already
  provides for this purpose) -- `deprecatedForRemovalCompilerApiOptIn =
  "org.jetbrains.kotlin.DeprecatedForRemovalCompilerApi"`. No new compat-seam directory, no new Kettle-defined
  marker, and no adoption of the new `parameters`/`IrParameterKind` API (which this plan's scope guard
  forbids and which kt24's own compat seam already migrated to, explaining why kt24 never hit this).
- **Files modified:** `kettle-compiler-plugin/build.gradle.kts` (within the same Task 2 commit)
- **Verification:** `compileMainKt22Kotlin`/`compileTestKt22Kotlin` went from `BUILD FAILED` (5 errors) to
  `BUILD SUCCESSFUL` with zero `^e: ` lines; the dry-run stayed configuration-cache-clean; all five other
  configurations' dependency trees were re-diffed and stayed EMPTY after the fix.
- **Committed in:** `2db1fe13` (Task 2 commit)

**2. [Rule 3 - Blocking issue, anticipated by the plan] testKt22's first run hit the known classpath collision**

- **Found during:** Task 3, first `testKt22 --rerun`
- **Issue:** 272/278 reported testcases failed with `AbstractMethodError`; the classpath-order diagnostic
  (reusing Phase 110's exact method) showed plain `kotlin-compiler-2.2.21.jar` resolving before
  `kotlin-compiler-embeddable-2.2.21.jar` on `testKt22RuntimeClasspath` -- the same collision class
  Phase 110 found and fixed on line 21.
- **Fix:** Added `embeddableCompilerOnlyAtTestRuntime = true,` to the `line = "22"` call site, the existing
  per-line knob Phase 110 built for exactly this.
- **Files modified:** `kettle-compiler-plugin/build.gradle.kts`
- **Verification:** Dry-run stayed cache-clean; the five other configurations' dependency trees re-diffed
  EMPTY; the re-run (`kt22-first-postfix-111.log`) showed zero `AbstractMethodError` and 68 real failures.
- **Committed in:** `1c869946`

---

**Total deviations:** 2 auto-fixed (both Rule 3 -- blocking compile/classpath issues, neither architectural)
**Impact on plan:** Both fixes reuse mechanisms this plan's own shared function already provides (the
opt-in list parameter, the `embeddableCompilerOnlyAtTestRuntime` knob). No new abstraction, no scope creep.
The opt-in-marker deviation corrects a factual claim in 111-RESEARCH.md ("zero new opt-in markers") that
plan 02/03 should not repeat.

## Disclosed Finding (informational, not fixed here)

testKt22's flag-off run surfaced 33 Arrow-family failures (`ArrowEitherAcceptanceTest`,
`ArrowExtensionFunctionAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowModuleCompileSmokeTest`,
`ArrowOptionAcceptanceTest`, `ArrowSourceFixtureTest`, `support.ArrowEmittedClasspathSmokeTest`) that
111-RESEARCH.md's Pattern 4 predicted would disappear "unconditionally, independent of the
`-Xcontext-parameters` decision" once kotlin-stdlib is forced to 2.2.21. They did not: every one fails with
`Error in contract description: 'kotlin/contracts/ContractBuilder.holdsIn' is not part of the contracts
DSL`, which `kotlinc -X` on the real 2.2.21 compiler shows is gated by a completely different, separate flag
(`-Xallow-holdsin-contract`) -- unrelated to `-Xcontext-parameters` and out of this phase's and plan 02's own
decision scope. Classified `OTHER-HOLDSIN-CONTRACT-FLAG` in `testKt22-first-run.txt`, not fixed here; a
later plan or phase must decide whether to thread this second flag too.

## Issues Encountered

None beyond the two disclosed deviations above.

## Next Phase Readiness

- testKt22 exists, runs the full shared suite, and is proven classpath-neutral with respect to the other
  four lines and default `test`.
- `kt22.txt` is still header-only, as required -- plan 02 populates it from the flag-on run.
- Plan 02 now has a real, measured CTXFLAG/OTHER split (32/36) to thread `-Xcontext-parameters` against,
  plus the disclosed `holdsin-contract` finding to account for separately when predicting the final ledger
  shape (do not expect all 36 OTHER entries to vanish, and do not conflate the holdsIn family with the
  context-parameter family).
- KTMATRIX-03 is NOT ticked by this plan, per its own `<output>` instruction; only 111-03 (the phase's
  closing plan) ticks it.

---
*Phase: 111-kotlin-2-2-opt-in-flag-decision*
*Completed: 2026-11-04*

## Self-Check: PASSED

All four cited commits (`14e703da`, `2db1fe13`, `1c869946`, `7e240d11`) resolve in `git log`/`git cat-file -e`.
All ten cited key files exist on disk at HEAD. `grep -E '^(CTXFLAG|OTHER)='` on `testKt22-first-run.txt`
confirms `CTXFLAG=32`/`OTHER=36` (sum 68, matching the TOTAL line's `failures=68 errors=0`). `kt22.txt` has
zero non-comment lines. `git diff --stat cc51b883..HEAD -- .planning/STATE.md .planning/ROADMAP.md
.planning/REQUIREMENTS.md` is empty.
