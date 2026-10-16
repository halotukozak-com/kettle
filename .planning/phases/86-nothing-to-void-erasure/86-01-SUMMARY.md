---
phase: 86-nothing-to-void-erasure
plan: 01
subsystem: emitter
tags: [kotlinc-erasure, scalac-erasure, jvm-descriptors, runtime-backing, checkcast, kettle-backing-sidecar]

# Dependency graph
requires:
  - phase: 85
    provides: JvmDescriptors/JvmErasure bounded-type-parameter erasure fix and its table-agreement discipline
provides:
  - "kotlincHost erasure mode in JvmDescriptors (scala.Nothing -> java.lang.Void, emitter-only)"
  - "host/facade descriptor split in VarargOverloadDisambiguation.descriptorsOf"
  - "CHECKCAST bridge in ModuleFacadeRuntimeBacking forwarder bodies"
  - "a new .kettle-backing sidecar token (hostdesc) carrying a non-vararg, non-suspend hostDescriptor divergence"
  - "real end-to-end proof: a Nothing-returning top-level/extension/object member and a Nothing? parameter link and execute from a real Scala 3 caller"
affects: [86-02, erasure-descriptor-divergence-pattern]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Split scalac-side (facade, what a Scala call site links against) vs kotlinc-side (real host) erasure modes behind one flag, defaulted to the scalac shape every existing caller already assumed"
    - "A sidecar text format needs an explicit token per hostDescriptor-divergence CAUSE; a new divergence cause needs a new token, not reuse of an unrelated one's token"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ErasureTableAgreementTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt

key-decisions:
  - "Kept both REFERENCE_ALIASES tables (JvmDescriptors, JvmErasure) byte-identical -- scalac 3.9.0 always links a Scala call site against scala.runtime.Nothing$, javap-measured on the real scala-library-3.9.0 jar, confirmed independently by reproducing the planner's own NoSuchMethodError counterfactual"
  - "Put the new kotlinc host-only Nothing->Void mapping in a separate, emitter-only KOTLINC_HOST_ALIASES table rather than editing the shared one, since kettle-mapper's JvmErasure models the facade's own (scalac-side) overload identity and must never see it"
  - "Fixed the .kettle-backing sidecar round-trip gap in-band (deviation, not scope creep): it directly blocked this plan's own end-to-end proof, and the fix is a narrow additive token, not a structural change"

requirements-completed: []  # Interim plan -- ERASURE-02 stays Pending; plan 86-02 is the closing plan and owns the tick.

# Metrics
duration: ~1h (two sessions; a provider rate-limit pause landed mid-Task-2 verification and resumed per the coordinator's resume instruction, with no rework needed)
completed: 2026-10-16
---

# Phase 86 Plan 1: Nothing-to-Void Erasure (host/facade split) Summary

**Split JvmDescriptors' erasure into a scalac-side default (unchanged) and a new kotlinc-host mode where `scala.Nothing` erases to `java.lang.Void`, threaded through the module-facade forwarder's host descriptor and bridged with a `CHECKCAST`, proven end to end against a real kotlinc fixture and a real `-Werror` Scala 3 consumer on a real JVM.**

## Performance

- **Duration:** ~1h of active work across two sessions (a provider rate-limit pause interrupted mid-Task-2 verification; resumed cleanly from the coordinator's status report with zero rework)
- **Tasks:** 3 (RED unit tests, GREEN implementation, end-to-end acceptance proof) plus one in-flight deviation fix found while proving Task 3
- **Files modified:** 11 (5 test files + 1 new test file in Task 1/3, 5 main files + 1 extra main file in Task 2/deviation)

## Research premise this plan corrects

86-RESEARCH.md recommended flipping `REFERENCE_ALIASES["scala.Nothing"]` to `"Ljava/lang/Void;"` in both tables. The planner measured that this flip makes the pre-existing skip disappear but the real Scala call still fails, because **scalac 3.9.0 always links a Scala call site against `scala.runtime.Nothing$`**, independent of what the derived facade declares (javap-measured against the real `scala-library-3.9.0.jar`: `Predef$.$qmark$qmark$qmark()` has descriptor `()Lscala/runtime/Nothing$;`). Both existing `REFERENCE_ALIASES` rows were already correct for what they compute (the facade's own scalac-side erasure); the real defect was that `VarargOverloadDisambiguation.descriptorsOf` computed the HOST descriptor with that same scalac-side table instead of kotlinc's real one.

This plan re-reproduced both halves of that measurement itself, on top of the real fix:

- **Counterfactual** (flip `REFERENCE_ALIASES["scala.Nothing"]` on top of this plan's own HEAD, re-run): reproduces the identical `NoSuchMethodError: 'scala.runtime.Nothing$ kettle.nothing.NothingShapes$package$.boom(java.lang.String)'` the planner measured.
- **End-to-end RED** (revert Task 2's five files to their pre-fix parent commit, clear the consumer cache, re-derive): reproduces the exact pre-fix skip text, naming `boom`/`failInto`/`now`/`pick`/`pickInt` and the real host's `Void`-shaped declarations.

## Accomplishments

- `JvmDescriptors.descriptorOf`/`methodDescriptor` gained a `kotlincHost: Boolean = false` parameter, forwarded through every recursive call site (alias expansion, type-param bound, Array element, applied-type raw-head fallback), and a new, emitter-only `KOTLINC_HOST_ALIASES` table (`scala.Nothing -> java.lang.Void`). Both `REFERENCE_ALIASES` tables (here and `kettle-mapper`'s `JvmErasure`) stay byte-identical.
- `VarargOverloadDisambiguation.descriptorsOf` now computes the facade descriptor in scalac mode and the host descriptor in `kotlincHost = true` mode; the vararg Seq/Array split stays unchanged (Kotlin forbids `Array<Nothing>`, so no vararg element can ever be `Nothing`).
- `RuntimeBackingSpec.Forwarder.init`'s invariant now also accepts a `hostDescriptor`/`descriptor` divergence explained by the Nothing/Void erasure split, alongside the pre-existing vararg and suspend direct-bridge explanations.
- `ModuleFacadeRuntimeBacking` bridges the divergence with a `CHECKCAST` at each diverging parameter (`castNothingArg`) and at a diverging return (`castNothingReturn`), wired into both the ordinary `forwarders` loop (covering the transplant path's return too) and the `suspendForwarders` loop.
- A new `ErasureTableAgreementTest` reflects into `kettle-mapper`'s `internal` `JvmErasure` to pin that the two hand-synced erasure tables still agree row for row, and that the kotlinc host-only mapping stays emitter-only.
- A real kotlinc fixture (`NothingShapes.kt`: a `Nothing`-returning top-level function, an extension function, an object member, and a `Nothing?`-parameter pair) derives with **zero skips** on both the IR-plugin and metadata paths, and a real `-Werror` Scala 3 consumer calls each, catching the thrown `IllegalStateException` and returning its message — proven on a real JVM (`NothingErasureAcceptanceTest`).
- The `Nothing?`-parameter forwarders (`pick`/`pickInt`) are backed and execute via reflection across a real `URLClassLoader` (a Scala caller cannot pass `null` to a `Nothing`-typed parameter directly — measured `Found: Null, Required: Nothing` — so this is the proof route the plan specified).

## Task Commits

1. **Task 1: RED — pin scalac-side vs kotlinc-host Nothing erasure, table agreement, descriptorsOf split, Forwarder invariant** - `5d915cfa` (test)
2. **Task 2: GREEN — kotlinc host-erasure mode, descriptorsOf host/facade split, Forwarder invariant, CHECKCAST bridge** - `16564ba7` (fix)
3. **Deviation fix found while proving Task 3 end to end: `.kettle-backing` sidecar round-trip gap** - `81aabc5e` (fix)
4. **Task 3: End-to-end — real kotlinc fixture, real derivation, real -Werror Scala call and reflective param-position call on a real JVM** - `1904a65d` (test)

**Plan metadata:** (this commit, immediately following)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — `kotlincHost` flag + `KOTLINC_HOST_ALIASES`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` — host/facade descriptor split
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — relaxed `Forwarder.init` invariant
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` — `CHECKCAST` bridge (`castNothingArg`/`castNothingReturn`, `loadArgsBridgingNothing`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt` — new `hostdesc` sidecar token (deviation fix, not in the original plan's file list)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` — KDoc-only
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/{JvmDescriptorsTest,VarargOverloadDisambiguationTest,RuntimeBackingSpecTest}.kt`, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt` — RED-first unit cases
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ErasureTableAgreementTest.kt` — new, reflective cross-module table-agreement pin
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt` — new, real end-to-end acceptance proof

## Decisions Made

See `key-decisions` in the frontmatter above. In short: keep both scalac-side erasure tables untouched and correct, add a separate emitter-only host-mode table, and bridge the two with a `CHECKCAST` rather than changing what either side declares.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `.kettle-backing` sidecar text format had no token for a Nothing/Void-only `hostDescriptor` divergence**
- **Found during:** Task 3, while proving the Task 2 fix end to end. The first real derivation run still produced the exact pre-fix skip (`expected ...Lscala/runtime/Nothing$;, but that host declares ...Ljava/lang/Void;`) even with Task 2's fix in place and fully unit-tested.
- **Issue:** `RuntimeBackingSpec.render`/`RuntimeBackingSpec.parse` round-trip every `Forwarder` through a `.kettle-backing` sidecar text file (the IR-plugin and metadata derivation pipelines both do this before `ModuleFacadeRuntimeBacking` ever reads the spec). `forwarderLine`/`parseForwarder` only had a `hostDescriptor`-carrying suffix for a vararg divergence or a suspend direct-bridge divergence. A forwarder whose `hostDescriptor` diverges from its facade `descriptor` ONLY on the new Nothing/Void erasure split had neither suffix, so `parseForwarder` silently defaulted `hostDescriptor` back to the facade's own `descriptor` — losing the fix on every real round-trip while every hand-built in-memory unit test (which never serializes through the sidecar) stayed green.
- **Fix:** Added a new, additive `"hostdesc <hostDescriptor>"` sidecar token, emitted only when neither the vararg nor the direct-bridge suffix already carries a `hostDescriptor`. Every pre-existing sidecar line is byte-identical (the new token is mutually exclusive with the other two and only appears for this new divergence shape).
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt`, plus one new regression test in `RuntimeBackingSpecTest.kt`.
- **Verification:** RED confirmed via `git stash` of the fix file alone (same test, same wrong value: rendered line had no `hostdesc` token, `parse` recovered the facade descriptor instead of the host one). Restored, GREEN confirmed. Full `kettle-mapper`/`kettle-tasty-emitter` suites stayed green after the fix. The real acceptance test (`NothingErasureAcceptanceTest`) then passed with zero derivation skips on both the IR-plugin and metadata paths.
- **Committed in:** `81aabc5e`

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Necessary to make Task 3's own end-to-end proof real rather than vacuous — without it, every real derivation (IR-plugin or metadata) would have kept skipping the fixture, and the acceptance test would never have gone GREEN. No scope creep: the fix is a narrow, additive sidecar-format token, not a structural change, and stays inside this plan's own subject (Nothing/Void hostDescriptor divergence).

## Issues Encountered

- First diagnosed as a possible stale-build/classloading issue (compiled bytecode was checked with `javap` and confirmed correct; a throwaway diagnostic test calling `RuntimeBackingSpec.allFor` directly, bypassing the sidecar, showed the correct `hostDescriptor`). The sidecar round-trip was the actual cause, found by tracing `RuntimeBackingSidecarFormat.kt`'s `forwarderLine`/`parseForwarder` functions. The throwaway diagnostic test was deleted before committing anything (`git status --short` confirmed no scratch file survived).
- `ScalaOracle` exposes `scala3LibraryJar` (`scala3-library_3`) but `scala.runtime.Nothing$` actually lives in the plain `scala-library` jar (the Scala 2-heritage runtime support classes Scala 3 still depends on) — resolved by filtering `ScalaOracle.classpathEntries` for the `scala-library-` prefix directly in the acceptance test, rather than adding a new public accessor to `ScalaOracle` (out of this plan's file list).

## Residuals (measured, not fixed, named per this plan's own scope guards)

- A Scala caller cannot supply a value for a `Nothing`-typed parameter directly — Kettle types a Kotlin `Nothing?` parameter as Scala `Nothing`, so `pick("v", null)` fails to compile (`Found: Null, Required: Nothing`), and `null.asInstanceOf[Nothing]` makes scalac emit a `ClassCastException` before the call. Parameter position is proven here by reflection on a real JVM instead.
- A `Nothing`-returning CLASS member (not a package-facade/object member) has no forwarder at all — Scala calls the real Kotlin class directly and gets `NoSuchMethodError`. Interface members (Arrow's own `Raise.raise`) are in the same family. Owned by Phase 86's own Known-gaps list; not touched here.
- The transplant path (`transplantOps != null`) and the trailing-vararg path do not cast a Nothing parameter — no measured shape needs either one (Kotlin forbids `Array<Nothing>`, and no measured transplant target has a `Nothing` parameter).
- `Nothing?`-as-facade-typing (the parameter is typed Scala `Nothing`, not `Null`) is unchanged — out of scope, owned by `Scala3TypeMapping.kt`, untouched here per the plan's own scope guard.
- The IR-plugin-path generality probe (`NothingErasureAcceptanceTest`'s third test) is GREEN — no IR-path-specific gap was found, so it was kept rather than removed.

ERASURE-02 is explicitly **left Pending**. Arrow re-measurement, the glue `Raise` helper, docs correction and the requirement tick are plan 86-02's own closing work — nothing about Arrow is asserted by this plan. `ArrowConsumerProofTest` and the Arrow glue fixture are untouched.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 86-02 can proceed directly: the host/facade split and the CHECKCAST bridge are proven end to end on a non-Arrow fixture, and the `.kettle-backing` sidecar round-trip gap that would otherwise silently swallow the fix in any real derivation is already closed.
- `REFERENCE_ALIASES` in both `JvmDescriptors.kt` and `JvmErasure.kt` are untouched and confirmed correct — 86-02 does not need to revisit them.
- No blockers. `git status --short` at close shows only the pre-existing untracked `.planning/phases/{38,39,40,40.1,57}-*` directories.

---
*Phase: 86-nothing-to-void-erasure*
*Completed: 2026-10-16*

## Self-Check: PASSED

All four cited commits (`5d915cfa`, `16564ba7`, `81aabc5e`, `1904a65d`) resolve in `git log --oneline --all`.
Every cited key file exists on disk, confirmed in this session.
