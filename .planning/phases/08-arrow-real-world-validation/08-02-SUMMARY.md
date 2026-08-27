---
phase: 08-arrow-real-world-validation
plan: 02
subsystem: testing
tags: [kotlinc, jvm-bytecode, asm, facade-naming, extension-functions, objects, arrow]

# Dependency graph
requires:
  - phase: 06-extension-functions-objects
    provides: Kettle's own IrGenerationExtension writing per-file `$package`/`$package$` module facades
provides:
  - "FacadeJvmGroundTruthTest: frozen, measured real-kotlinc-2.4.0 facts for plain/JvmName/JvmMultifileClass file-facade naming, extension-function receiver-as-parameter-0 descriptors, and Kotlin object Solo.class/INSTANCE shape"
affects: [08-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "compiledMembers(tmp, vararg sources) helper: KettleCompilation.compile -> walk output dir for *.class -> ASM ClassReader (SKIP_CODE/SKIP_DEBUG/SKIP_FRAMES) -> Map<internalName, ClassMembers(methods, fields, staticMethods)>, reusable by any future JVM-shape ground-truth test in kettle-compiler-plugin"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FacadeJvmGroundTruthTest.kt
  modified: []

key-decisions:
  - "Measurement wins over plan expectation (per this plan's own explicit rule) on two points: multifile part-class names carry a trailing 'Kt' (EitherKt__EitherAKt/EitherKt__EitherBKt, not EitherKt__EitherA/EitherKt__EitherB), and Solo$.class already exists in KettleCompilation's output today -- but as Kettle's OWN empty placeholder (0 methods, 0 fields), not something kotlinc authors. Constants and assertions were corrected to the measured facts rather than bent to match the plan's original expectation."
  - "ARROW-01 deliberately left [ ] Pending in REQUIREMENTS.md -- this plan is measurement-only (Plan 2 of 11 in Phase 8); only a later closing plan may mark it complete, mirroring this project's established multi-plan-requirements bookkeeping discipline (Phase 4/5/6/7 precedent)."

patterns-established:
  - "JVM facade/descriptor ground truth for Kettle-plugin-attached compilation is measured through KettleCompilation.compile (which always runs the real KettlePluginRegistrar), not a hypothetical 'raw kotlinc only' path -- so any class Kettle itself authors (e.g. empty module-facade placeholders) is visible in the same measured map as kotlinc's own classes, and must be told apart by content (0 methods/0 fields) rather than by absence."

requirements-completed: [ARROW-01]

# Metrics
duration: 25min
completed: 2026-08-27
---

# Phase 8 Plan 2: Facade JVM Ground Truth Summary

**FacadeJvmGroundTruthTest freezes, from a real pinned kotlinc 2.4.0, the exact JVM facade class names and static-method descriptors that 08-05's `INVOKESTATIC`/`INVOKEVIRTUAL` forwarding bodies must target -- including the `@file:JvmMultifileClass`+`@file:JvmName` shape real `arrow/core/Either.kt` uses, where two of five measurements corrected this plan's own prior expectations.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-08-27T15:35:00Z (approx)
- **Completed:** 2026-08-27T16:00:00Z
- **Tasks:** 2 completed
- **Files modified:** 1 (new test file) + 1 new SUMMARY

## Accomplishments

- `FacadeJvmGroundTruthTest` (5 tests) measures, against the real pinned kotlinc via `KettleCompilation` +
  ASM read-back, the JVM shapes of: a plain top-level-function file facade, a `@file:JvmName`-renamed
  facade, a `@file:JvmMultifileClass`+`@file:JvmName` facade with its part classes, an extension function's
  receiver-as-parameter-0 static descriptor, and a Kotlin `object`'s `Name.class`/`INSTANCE` shape.
- Both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`) green, all 5 tests passing on each.
- Zero production code changed: `git diff --stat` for this plan's commit shows exactly one new test file
  under `src/test/`.
- Two real measurement/expectation contradictions surfaced and were resolved in favor of the measurement
  (see Measured Facts and Deviations below) -- exactly the scenario this plan's own "MEASUREMENT wins" rule
  anticipated.

## Task Commits

Each task was committed atomically:

1. **Task 1: FacadeJvmGroundTruthTest -- measure and freeze the four file-facade naming cases** - `d5636b6` (test)
2. **Task 2: Record the measured facts in the plan SUMMARY** - (this file; committed as plan metadata below)

## Measured Facts

The constants below are frozen (as `const val`/`val` in `FacadeJvmGroundTruthTest`'s companion object) and
are the literal contract 08-05's forwarding bytecode must be built against.

| Constant | Measured value | Consumed by |
|---|---|---|
| `PLAIN_FACADE_CLASS_NAME` | `kettle/sample/TopsKt` | 08-05 (plain top-level function facade) |
| `PLAIN_FACADE_GREET_MEMBER` | `greet (Ljava/lang/String;)Ljava/lang/String;` | 08-05 |
| `JVMNAME_FACADE_CLASS_NAME` | `kettle/sample/Custom` | 08-05 (`@file:JvmName`-renamed facade) |
| `MULTIFILE_FACADE_CLASS_NAME` | `kettle/sample/EitherKt` | 08-05 -- **the facade class real `arrow/core/Either.kt` compiles down to; carries the public static forwarders directly, not a part class** |
| `MULTIFILE_FACADE_STATIC_MEMBERS` | `[alpha ()Ljava/lang/String;, beta ()Ljava/lang/String;]` | 08-05 |
| `MULTIFILE_PART_CLASS_NAME_PREFIX` | `kettle/sample/EitherKt__` | 08-05 |
| `MULTIFILE_PART_CLASS_NAMES` | `[kettle/sample/EitherKt__EitherAKt, kettle/sample/EitherKt__EitherBKt]` | 08-05 -- **corrected from plan expectation, see Deviations** |
| `EXTENSION_FACADE_CLASS_NAME` | `kettle/sample/ExtKt` | 08-05 (extension-function facade) |
| `EXTENSION_NO_ARG_MEMBER` | `shout (Ljava/lang/String;)Ljava/lang/String;` | 08-05 -- receiver is parameter 0 |
| `EXTENSION_ONE_ARG_MEMBER` | `repeatTimes (Ljava/lang/String;I)Ljava/lang/String;` | 08-05 -- receiver stays parameter 0, own params follow |
| `OBJECT_CLASS_NAME` | `kettle/sample/Solo` | 08-05 (`object` shape) |
| `OBJECT_INSTANCE_FIELD_MEMBER` | `INSTANCE Lkettle/sample/Solo;` | 08-05 |
| `OBJECT_METHOD_MEMBER` | `hi ()Ljava/lang/String;` | 08-05 -- an INSTANCE method, never static |
| `OBJECT_METHOD_IS_INSTANCE_NOT_STATIC` | `true` | 08-05 -- forwarder must `GETSTATIC INSTANCE; INVOKEVIRTUAL`, not `INVOKESTATIC` |
| `OBJECT_MODULE_FACADE_CLASS_NAME` | `kettle/sample/Solo$` | 08-05 -- **new constant, replaces the plan's original "must not exist" expectation, see Deviations** |

### The load-bearing `@file:JvmMultifileClass` finding

Real kotlinc genuinely puts the public static forwarders on the FACADE class
(`kettle/sample/EitherKt`), not only on the part classes. `arrow/core/Either.kt` opens with exactly this
annotation pair, so 08-05's `INVOKESTATIC` forwarding bodies for any Arrow extension function extracted
from `Either.kt` must target `arrow/core/EitherKt` (the facade), not
`arrow/core/EitherKt__Either` (a part class) -- confirming 08-RESEARCH.md's own recommendation to verify
this by measurement rather than trust the "HIGH confidence, not independently re-verified" rating it
carried into this plan.

### Contradictions of this plan's own `<measured_expectations>` (MEASUREMENT wins)

1. **Multifile part-class names carry a trailing `Kt`.** The plan expected
   `kettle/sample/EitherKt__EitherA` / `kettle/sample/EitherKt__EitherB` (facade prefix + bare file base
   name). Real kotlinc 2.4.0 instead appends `Kt` to each file's own base name too -- the measured names
   are `kettle/sample/EitherKt__EitherAKt` / `kettle/sample/EitherKt__EitherBKt`. 08-05 must use the
   `Kt`-suffixed names if it ever needs to reference a part class directly (it should not need to, given
   the facade finding above, but the constant is frozen correctly either way).
2. **`Solo$.class` already exists in the measured output -- but it is Kettle's own, not kotlinc's.** The
   plan expected asserting NO key equal to `kettle/sample/Solo$` in the compiled-classes map, reasoning
   from what kotlinc alone emits for `object Solo`. The only compilation path available to this test (and to
   08-05's real pipeline) is `KettleCompilation.compile`, which always attaches the real
   `KettlePluginRegistrar` -- and Kettle's own `IrGenerationExtension` already writes a bare
   `Solo$.class` today (`KettleClassFileWriter.emptyClass()`, landed before this plan, tracked in
   `STATE.md` as the "carried-forward Phase 8 risk"). The test was corrected to assert what is actually
   true and useful: `Solo$` is present, but with exactly zero methods and zero fields, proving it is
   Kettle's bare placeholder rather than anything kotlinc compiled. This is a materially BETTER fact for
   08-05 than the plan's original framing: 08-05 does not need to CREATE `Solo$.class` -- it needs to
   AUGMENT an already-existing, already-correctly-named, empty class with real `MODULE$` and forwarder
   bytecode (the same `ClassFileEditor.augment()` idiom `CaseClassRuntimeBacking`/`EnumRuntimeBacking`
   already use for `Point`/`Color`).

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FacadeJvmGroundTruthTest.kt` - 5 measurement
  tests plus a `compiledMembers(tmp, vararg sources)` helper (`KettleCompilation.compile` + ASM
  `ClassReader`/`ClassVisitor` with `SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES`) that any future JVM-shape
  ground-truth test in this module can reuse.

## Decisions Made

- Both deviations documented above under "Contradictions" were resolved by trusting the measurement, per
  this plan's own explicit instruction ("If a measurement contradicts this plan's expectation, the
  MEASUREMENT wins... do not bend the fixture until it produces the expected answer"). No fixture was bent;
  the frozen constants and assertions were corrected instead.
- `ARROW-01` was left `[ ]` Pending in `REQUIREMENTS.md` -- this plan is one of 11 in Phase 8 and is
  measurement-only by its own `<must_haves>` truths; only a later closing plan (not yet identified by
  number) should mark it complete, per this project's standing multi-plan-requirements bookkeeping
  discipline (explicitly tracked as a recurring risk in project memory).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `MULTIFILE_PART_CLASS_NAMES` constant corrected to the real, `Kt`-suffixed measured names**
- **Found during:** Task 1 (first test run, `-PscalaTestVersion=3.3.8`)
- **Issue:** Plan's expected values (`kettle/sample/EitherKt__EitherA`/`...EitherB`) did not match what
  real kotlinc emits (`...EitherAKt`/`...EitherBKt`)
- **Fix:** Updated the constant and its KDoc to the measured values; test passes against real kotlinc
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FacadeJvmGroundTruthTest.kt`
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.FacadeJvmGroundTruthTest"` green on both matrix legs
- **Committed in:** `d5636b6` (Task 1 commit)

**2. [Rule 1 - Bug] `object Solo` assertion corrected from "Solo$ must not exist" to "Solo$ exists but is Kettle's own empty placeholder"**
- **Found during:** Task 1 (first test run, `-PscalaTestVersion=3.3.8`)
- **Issue:** The plan's expectation was framed around what kotlinc alone emits, but the only available
  compilation path (`KettleCompilation.compile`) always also runs Kettle's own plugin, which already
  writes an empty `Solo$.class` today
- **Fix:** Replaced the `assertFalse(containsKey("kettle/sample/Solo$"))` assertion with a new
  `OBJECT_MODULE_FACADE_CLASS_NAME` constant and assertions that it exists with zero methods and zero
  fields -- the true, more useful measured fact
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FacadeJvmGroundTruthTest.kt`
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.FacadeJvmGroundTruthTest"` green on both matrix legs
- **Committed in:** `d5636b6` (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 - measurement corrected the plan's expectation, per the
plan's own explicit "MEASUREMENT wins" rule; neither is scope creep, both were required for the test to
measure real kotlinc output truthfully).
**Impact on plan:** Both corrections strengthen 08-05's forthcoming contract rather than weaken it -- 08-05
now has the exact real part-class names AND the (better) fact that `Solo$` needs augmenting, not creating.

## Issues Encountered

None beyond the two deviations above, both resolved within Task 1 before its commit.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Zero production files touched by this plan: `git diff --stat` for commit `d5636b6` shows exactly
  `FacadeJvmGroundTruthTest.kt`, no changes under any `src/main/` tree.
- `ARROW-01` deliberately left `[ ]` Pending in `.planning/REQUIREMENTS.md`, consistent with this project's
  established bookkeeping discipline for multi-plan requirements.
- 08-05 (forwarding bytecode) can now read the Measured Facts table above directly instead of re-running
  this measurement -- in particular, the `@file:JvmMultifileClass` facade-carries-the-statics finding and
  the `Solo$`-already-exists-as-an-empty-placeholder finding are both load-bearing for how 08-05 is
  implemented.
- No blockers or concerns carried forward.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-27*
