---
phase: 40-generic-array-vararg-support
plan: 10
subsystem: compiler-emitter
tags: [scala3, tasty, targetname, vararg, runtime-backing, kettle-tasty-emitter, kettle-testkit]

# Dependency graph
requires:
  - phase: 40-generic-array-vararg-support (plan 40-09)
    provides: "VarargOverloadDisambiguation: the one shared, deterministic collision decision
      (descriptorsOf/keyOf/targetNames), plus Scala3TreePickler's own real @scala.annotation.targetName
      TASTY annotation, proven end to end against real dotc"
provides:
  - "RuntimeBackingSpec.facadeForwarders now sources a colliding vararg forwarder's own facade-visible name
    from VarargOverloadDisambiguation.targetNames, instead of resolveVarargDescriptorCollisions reverting it
    to an array descriptor -- the TASTY half (40-09) and the runtime-backing half now agree"
  - "resolveVarargDescriptorCollisions demoted to the residual safety net for a collision the disambiguation
    declines to name -- no silently-wrong forwarder can ever ship"
  - "a permanent synthetic merge(vararg String)/merge(vararg Pair<String, Int>) varargFixture pair,
    reproducing http4k's real routes(...) collision shape, proving the whole chain LINKS and EXECUTES with
    real Scala T* syntax on a real JVM, both matrix legs"
affects: [40-11-PLAN.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "an eager, once-per-object collision-decision computation (VarargOverloadDisambiguation.targetNames)
      must wrap its own per-def descriptorsOf call in runCatching -- the pre-existing per-forwarder
      runCatching sites are not a substitute once the same descriptorsOf function is also called eagerly
      over every method up front"

key-files:
  created:
    - kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt (extended: merge(vararg String)/merge(vararg Pair<String, Int>))
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt

key-decisions:
  - "The rename decision is wired into ONLY facadeForwarders' ordinary-forwarder construction site
    (methodForwarders) -- defaultForwarders/operatorAliases/valueForwarders/fieldForwarders never consult
    VarargOverloadDisambiguation.targetNames at all, a structural (not merely tested) guarantee confirmed by
    a dedicated operator-alias immunity test rather than left as a code comment, per the plan's own explicit
    instruction."
  - "Computing targetNames EAGERLY, once per object from the FULL unfiltered member list (required so the
    pickler and this forwarder can never disagree), surfaced a real, pre-existing latent bug:
    VarargOverloadDisambiguation.descriptorsOf can throw for a method whose type is not
    descriptor-representable, and unlike the per-forwarder runCatching sites that already tolerated this,
    the new eager, whole-object call had no such guard -- broke a pre-existing negative-control test, fixed
    inline (Rule 1/3) by wrapping each descriptorsOf(def) call inside targetNames in its own runCatching.
    The identical eager call in Scala3TreePickler.pickleObject (added by 40-09) carries the SAME latent gap,
    unexercised there and NOT fixed in this plan (out of this plan's own file scope) -- named in STATE.md for
    a future plan to pick up if ever measured."
  - "VARARG-01 is deliberately NOT ticked by this plan, matching plan 40-08/40-09's own precedent -- only
    plan 40-11 (closing) makes that bookkeeping call, gated on real http4k execution actually passing."

requirements-completed: []  # VARARG-01 deliberately not ticked here -- see key-decisions

# Metrics
duration: ~55min
completed: 2026-09-16
---

# Phase 40 Plan 10: Runtime-Backing Half of @targetName Disambiguation Summary

**A colliding vararg overload pair is now emitted under two distinct, disambiguated facade names and proven to link and execute with real Scala T* syntax on a permanent synthetic fixture, both matrix legs**

## Performance

- **Duration:** ~55 min
- **Tasks:** 2 completed
- **Files modified:** 5 (2 production, 3 test/fixture) plus 2 evidence files

## Accomplishments
- `facadeForwarders`' ordinary-forwarder construction site now sources `Forwarder.name` from
  `VarargOverloadDisambiguation.targetNames(objectDef.methods)` (computed ONCE, from the full unfiltered
  member list, exactly the same call shape 40-09's pickler already makes) looked up per-def via
  `VarargOverloadDisambiguation.keyOf(def)` -- `hostName` is left completely untouched
- `resolveVarargDescriptorCollisions` survives unchanged in mechanism as the residual safety net (it now
  simply finds nothing left to revert for an already-renamed pair); only its diagnostic string is reworded
  to describe that now-residual case ("...and could not be given distinct JVM names...")
- Fixed inline (Rule 1/3, blocking): the new eager `targetNames` computation reintroduced an unguarded
  `VarargOverloadDisambiguation.descriptorsOf` call that broke a pre-existing, deliberately-throwing
  negative-control test -- `targetNames` now wraps each `descriptorsOf(def)` call in its own `runCatching`,
  restoring the pre-existing never-throw contract now that the computation runs once per object instead of
  once per forwarder
- `RuntimeBackingSpecTest` gained four cases: the pre-existing collision test re-pointed onto a
  renamed/no-diagnostic assertion (distinct element simple names), a NEW same-simple-name (`a.Box`/`b.Box`)
  decline-and-revert test preserving the original assertion shape, an `@JvmName`-renamed vararg test
  confirming `hostName` never changes, and an operator-alias immunity test
- `ModuleFacadeRuntimeBackingTest` gained a real-ASM-emitted two-overload `merge(...)` host proving both
  disambiguated forwarders really emit under their own names, both Seq-shaped, both bridging via
  `size`/`ANEWARRAY`/`copyToArray` to the real, single-named host method's own two real array descriptors
- The synthetic `varargFixture`'s `Echo.kt` gained the exact http4k `routes(...)` collision shape
  (`merge(vararg String)` / `merge(vararg Pair<String, Int>)`, the `* 10` on the second load-bearing so a
  wrong-overload dispatch produces a different, not accidentally-equal, number); a new permanent
  `VarargFixtureTest` case drives the REAL `DerivedJarAssembler`, confirms the disambiguation succeeded (no
  skip/decline mentioning `merge`), confirms the derived facade declares BOTH `merge$vararg$String` and
  `merge$vararg$Pair` (Seq-shaped, no bare `merge`), then compiles and executes THREE real-`dotc` `-Werror`
  consumer probes (direct `String*`, direct `Pair*`, version-gated spread) on a real JVM -- `3`/`10`/`3`,
  both Scala matrix legs (3.9.0, 3.3.8), evidence committed
- The pre-existing rung-3 test (`echo`/`echoPairs`/`countArray`/`plain`/`leadingVararg`) is untouched and
  stays green unchanged; its own `frontEndDiagnostics` count grows from 2 to 4 purely because the new
  `merge(Pair)` overload contributes two more of the SAME pre-existing, harmless "`kotlin/Pair` unresolved
  classifier" `MetadataDiagnostic` already emitted for `echoPairs` -- not a regression, outside that test's
  own concerning-name filter by construction, no assertion needed changing
- Frozen boundary holds: `git diff --name-only` against the pre-plan commit (`9500569b`) touches ONLY
  `VarargOverloadDisambiguation.kt`/`RuntimeBackingSpec.kt` under `*/src/main/*`, exactly the two files the
  plan's own `<interfaces>` block named

## Task Commits

Each task was committed atomically:

1. **Task 1: Emit the disambiguated facade method name instead of reverting to the array descriptor** - `99d2dd65` (feat)
2. **Task 2: Synthetic same-erasure vararg overload pair -- real derive, real T* compile, real JVM execution, both legs** - `4a5c377c` (test)

**Plan metadata:** (this commit) `docs(40-10): complete runtime-backing half of @targetName disambiguation`

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `facadeForwarders` computes and consults `varargTargetNames`; `resolveVarargDescriptorCollisions`'s diagnostic reworded for the residual case
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` - `targetNames` wraps each `descriptorsOf(def)` in `runCatching` (Rule 1/3 fix)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - renamed/no-diagnostic, same-simple-name decline+revert, `@JvmName`-renamed vararg, and operator-alias immunity tests
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` - a real-ASM two-overload `merge(...)` host case
- `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` - `merge(vararg String)` / `merge(vararg Pair<String, Int>)`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` - a new permanent rung-3 GREEN proof for the colliding pair
- `.planning/phases/40-generic-array-vararg-support/evidence/40-10-collision-rung3-scala-3.9.0.txt`, `...-scala-3.3.8.txt` - committed evidence for both matrix legs

## Decisions Made
See frontmatter `key-decisions` for the scope-of-rename decision, the latent-bug fix (and its unfixed
pickler-side twin, named for a future plan), and the VARARG-01 bookkeeping decision.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1/3 - Bug/Blocking] `VarargOverloadDisambiguation.targetNames` propagated a `descriptorsOf` exception once computed eagerly**
- **Found during:** Task 1, first full `:kettle-tasty-emitter:test` run
- **Issue:** `facadeForwarders` now calls `VarargOverloadDisambiguation.targetNames(objectDef.methods)` once, eagerly, before the per-forwarder `nullable { runCatching { ... } }` walk. `targetNames`' own `withDescriptors` computation called `descriptorsOf(def)` with no guard, so a method whose type is genuinely not descriptor-representable (a pre-existing negative-control test deliberately constructs one: a context parameter typed with a malformed `Scala3TypeRef.array`) now threw an uncaught exception that crashed the whole `facadeForwarders` call instead of safely dropping just that one forwarder.
- **Fix:** Wrapped the `descriptorsOf(def)` call inside `targetNames`' `withDescriptors` computation in its own `runCatching { }.getOrNull()`, matching the never-throw contract every other `descriptorsOf` call site in this codebase already honors.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt`
- **Verification:** `./gradlew :kettle-tasty-emitter:test` (full suite, including the negative-control test) green
- **Committed in:** `99d2dd65` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 bug/blocking)
**Impact on plan:** Necessary for correctness -- without it, any object carrying a method with an unrepresentable type alongside an ordinary member would crash derivation entirely, a regression from today's graceful per-forwarder skip. No scope creep; the identical unfixed twin in `Scala3TreePickler.pickleObject` is named, not silently ignored.

## Issues Encountered
The initial `MergePairProbe` consumer source (`kettle.vararg.merge(new kotlin.Pair("a", Integer.valueOf(1)))`, no explicit type arguments) failed to compile with a real Scala 3 overload-resolution ambiguity (`None of the overloaded alternatives... match arguments (kotlin.Pair[A, B])`) once a SECOND `merge` overload existed to resolve against -- Scala 3's overload resolution needs the argument's own type inferred to `kotlin.Pair[String, Int]` (Scala's own `Int`, not `java.lang.Integer`) before it can pick between the two vararg alternatives. Resolved by writing `new kotlin.Pair[String, Int]("a", 1)` with explicit type arguments and a Scala `Int` literal -- a pre-existing Scala 3 fact about generic-argument inference under overload resolution, unrelated to Kettle's own emission.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- **GO for plan 40-11**: the runtime-backing half of `@targetName` disambiguation is proven end to end on a permanent synthetic fixture, both matrix legs -- a colliding vararg overload pair now genuinely LINKS and EXECUTES with real Scala `T*` syntax. Plan 40-11 (CLOSING) can now flip plan 40-06's own real-http4k SC1/SC2 tests from record-only to hard-asserted real JVM execution against unmodified `http4k-core:6.58.0.0`, and make the final `VARARG-01` bookkeeping call.
- No blockers. The one open, non-blocking item: `Scala3TreePickler.pickleObject`'s own identical eager `targetNames` call carries the same latent descriptorsOf-throws-uncaught gap this plan fixed on the `RuntimeBackingSpec` side -- unexercised by any current test (no colliding-vararg-adjacent unrepresentable-type method has been measured against it), named in `STATE.md` for a future plan rather than silently left undocumented.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All 9 claimed files found on disk (2 modified production files, 2 modified test files, 1 modified fixture
file, 1 modified consumer-test file, 2 evidence files, this summary); both claimed task commit hashes
(`99d2dd65`, `4a5c377c`) found in `git log`.
