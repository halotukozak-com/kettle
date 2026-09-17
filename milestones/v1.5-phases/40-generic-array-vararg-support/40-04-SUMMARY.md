---
phase: 40-generic-array-vararg-support
plan: 04
subsystem: engine
tags: [tasty-pickler, scala3, vararg, kotlin-mapper, jvm-descriptors]

# Dependency graph
requires:
  - phase: 40-02
    provides: "kotlin.Array<T> -> scala.Array[element] representability in Scala3TypeMapping"
  - phase: 40-03
    provides: "KValueParam.varargElementType/isVararg plumbed from both extraction frontends"
provides:
  - "Scala3TypeRef.repeated(element) -- the scala.<repeated>[T] signature-only type T* call syntax is gated on"
  - "Scala3TypeRef.SCALA_IMMUTABLE_SEQ -- the Seq-shaped descriptor dotc's own erasure produces, for plan 40-05's forwarder"
  - "Scala3Param.isVararg, and the pickler's tpt swap that only fires when it is set"
  - "a hard JvmDescriptors guard against scala.<repeated> ever reaching a JVM descriptor"
  - "mapper-level last-parameter vararg marking, plus refusals for non-last and primitive-element varargs"
  - "real-scalac proof (compile-only) that T* call syntax typechecks against a Kettle-emitted repeated parameter"
affects: [40-05, 40-06, 40-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "signature-only pickled type vs. real host descriptor type deliberately diverge for one parameter (scala.<repeated>[T] pickled, scala.Array[T] descriptor) -- the pattern 40-05's forwarder Seq->Array bridge builds on"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RepeatedParamShapeAcceptanceTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt

key-decisions:
  - "Reused UnsupportedConstruct.OTHER for both the non-last-vararg and primitive-element-vararg refusals -- no existing category names either shape, and OTHER is already precedented for exactly this kind of one-off mapper refusal elsewhere in this file"
  - "The two primary-constructor-parameter Scala3Param(name, type.toScala3()) call sites (mapClassDef ~line 693, mapEnumClass ~line 429) are deliberately left untouched -- a vararg PRIMARY CONSTRUCTOR parameter is unmeasured and no ROADMAP success criterion needs it"
  - "The spread-call acceptance test picks xs* vs xs: _* via ScalaVersions.atLeast(_, 3, 4) instead of hardcoding one form -- measured, not assumed: xs: _* is a hard -Werror failure on the resolved 3.9.0 leg (deprecation warning promoted to error), so a single hardcoded form would not survive both matrix legs"
  - "VARARG-01 deliberately NOT ticked -- this plan proves only the TASTY/signature-side typecheck against hand-built units; the requirement's own acceptance bar (real org.http4k.routing.routes(vararg ...) fixed) needs plan 40-05's forwarder bridge and plan 40-06's real-http4k proof"

patterns-established:
  - "A Scala3Param can carry a pickled type that structurally diverges from its own real-host-descriptor type (isVararg swaps ONLY the pickled tpt, never Scala3Param.type itself) -- the mechanism plan 40-05's forwarder-side Seq<->Array bridge extends"

requirements-completed: []

# Metrics
duration: 55min
completed: 2026-09-16
---

# Phase 40 Plan 04: Repeated-Parameter TASTY Pickling + Mapper Marking Summary

**`scala.<repeated>[T]` pickling wired end-to-end from Kotlin `vararg` through the mapper to the TASTY pickler, proven to TYPECHECK Scala 3's `T*` call syntax through a real scalac (compile-only, per VERDICT C).**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-09-16T16:00:00Z (approx, continuing same session as 40-01..40-03)
- **Completed:** 2026-09-16
- **Tasks:** 3 (all TDD: RED then GREEN)
- **Files modified:** 4 main + 3 test (2 new test files, 1 test file extended)

## Accomplishments

- `Scala3TypeRef.repeated(element)` and `Scala3TypeRef.SCALA_IMMUTABLE_SEQ` added to `kettle-model`;
  `Scala3Param` gained a defaulted `isVararg` flag with every existing positional construction unaffected.
- `JvmDescriptors.descriptorOf` hard-guards against `scala.<repeated>` ever reaching a JVM descriptor —
  turns the exact conflation `40-RESEARCH.md`'s Anti-Pattern warns about into a loud `IllegalArgumentException`.
- `Scala3TreePickler.defDef`'s own-parameter clause swaps a repeated parameter's PICKLED type tree to
  `scala.<repeated>[T]` while leaving its host-descriptor-bearing `Scala3Param.type` (the real `scala.Array[T]`
  mapping) untouched — two `require`s guard malformed input (wrong own-type shape, not-last position).
- A real scalac, driven through `ScalaOracle` against hand-built `Scala3SourceUnit`s, TYPECHECKS: a direct
  `T*` call (`echo("a","b","c")`), a spread call (version-gated `xs*`/`xs: _*`), and an applied-element
  repeated parameter (`java.util.List[String]*`) — all under `-Werror`. A negative control (`countArray`,
  `isVararg = false`) proves the assertion is not vacuous.
- `KotlinToScala3Mapper.mapFunction`'s value-parameter block now reads the whole `KValueParam`, marking the
  last vararg parameter `isVararg = true` and refusing (with located diagnostics) a non-last vararg, a
  value-class-erased vararg, and a primitive-element vararg (`kotlin.IntArray` etc. — `ANEWARRAY`, the
  instruction plan 40-05's forwarder adapter uses to rebuild the array from a `Seq`, only builds REFERENCE
  arrays).

## Task Commits

Each task was committed atomically, TDD (RED then GREEN):

1. **Task 1: Add Scala3TypeRef.repeated + SCALA_IMMUTABLE_SEQ, Scala3Param.isVararg, JvmDescriptors guard**
   - `c66f3ee4` (test, RED)
   - `9abcda5f` (feat, GREEN)
2. **Task 2: Pickle scala.<repeated>[T], proven to TYPECHECK through a real scalac**
   - `84de467a` (test, RED)
   - `b8023b72` (feat, GREEN)
3. **Task 3: Mark the last Kotlin vararg parameter in the mapper; refuse non-last/primitive-element varargs**
   - `148a3b42` (test, RED)
   - `3f01dfcd` (feat, GREEN)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3TypeRef.repeated`,
  `Scala3TypeRef.SCALA_IMMUTABLE_SEQ`, `Scala3Param.isVararg` (defaulted, backward-compatible)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — hard guard against
  `scala.<repeated>` reaching `descriptorOf`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `defDef`'s
  own-parameter clause swaps the pickled tpt for a repeated parameter, with two `require`s
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — last-parameter vararg marking
  plus the two refusals, a `SCALA_PRIMITIVE_NAMES` companion constant
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RepeatedParamShapeAcceptanceTest.kt` (new) —
  real-scalac compile-only proof
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt` (new) — mapper-level marking/refusal
  coverage
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt`,
  `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` — unit coverage for the new
  model/descriptor primitives

## Decisions Made

- Reused `UnsupportedConstruct.OTHER` for both mapper refusals (non-last vararg, primitive-element vararg) —
  no existing category names either shape; `OTHER` is already used elsewhere in this file for equally
  one-off refusals (enum-with-no-entries, enum-entry-body-override), so this follows precedent rather than
  minting a new enum row `UnsupportedFeatureRegistryTest` does not require.
- Left the two primary-constructor-parameter `Scala3Param` construction sites untouched (documented in the
  plan's own action steps) — a vararg Kotlin primary constructor parameter is legal Kotlin but unmeasured
  and no ROADMAP success criterion needs it.
- The spread-call consumer in `RepeatedParamShapeAcceptanceTest` picks its splice syntax
  (`xs*` vs `xs: _*`) via `ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)` rather than a single
  hardcoded form — measured directly: `xs: _*` fails to compile under `-Werror` on the resolved 3.9.0 leg
  with `"The syntax \`x: _*\` is no longer supported for vararg splices; use \`x*\` instead"` (a deprecation
  warning promoted to a hard error). `3, 4` was chosen to match this project's own existing SIP-54 gating
  precedent (`ExtensionAmbiguityAcceptanceTest`'s `floorMajor`/`floorMinor`), not independently verified
  against Scala 3's own changelog for this specific syntax's stabilization version — if a future matrix leg
  below 3.4 fails this specific assertion, the floor may need adjusting, but both currently configured legs
  (3.3.8 LTS, 3.9.0 latest) pass.

## Deviations from Plan

None — plan executed exactly as written. All three tasks' `<behavior>` bullets are covered by tests, all
acceptance-criteria greps pass, and the frozen boundary (`RuntimeBackingSpec.kt`/`ModuleFacadeRuntimeBacking.kt`
untouched, no `*GroundTruthTest` expectation changed) holds across every commit.

## Issues Encountered

- The first draft of the spread-call test hardcoded `xs: _*`, which compiled fine in earlier local reasoning
  but failed for real once run against the actual resolved 3.9.0 oracle leg (a genuine, measured Scala 3
  deprecation, not a Kettle bug) — fixed inline (Rule 1) by making the syntax choice version-gated, per the
  plan's own explicit instruction to do exactly this if `xs*` "does not parse on the resolved matrix leg."
  No production code was affected; only the test's own consumer-source string changed.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Plan 40-05 (forwarder `ACC_VARARGS` + Seq->Array bridge, synthetic rung-3 GREEN proof) can now build
  directly on `Scala3TypeRef.SCALA_IMMUTABLE_SEQ` and `Scala3Param.isVararg`, both proven correct here.
- No blockers. `VARARG-01` remains correctly Pending — its own acceptance bar (real http4k `routes(vararg
  ...)` execution) is plans 40-05/40-06's job, not this one's.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All 7 claimed files confirmed present on disk; all 6 claimed commit hashes confirmed present in `git log --all`.
