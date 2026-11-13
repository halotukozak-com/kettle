---
phase: 38-companion-surface-backing
plan: 03
subsystem: tasty-emitter
tags: [kotlin, scala3, companion-object, jvmfield, runtime-backing, asm, http4k]

# Dependency graph
requires:
  - phase: 38-companion-surface-backing
    provides: "companionFixture jar/source set + RED baseline (plan 38-01); JVM-ABI facts
      (Scala3ValDef.jvmGetterName/.jvmFieldName) threaded through the mapper (plan 38-02)"
provides:
  - "CompanionFieldRuntimeBacking: a new sibling in the *RuntimeBacking.kt family (verify/emitBody
    pair) emitting GETSTATIC <outer>.<field> <descriptor> for a getter-less, @JvmField-hoisted
    companion val, only after the real field owner's compiled bytes confirm the exact
    name+descriptor as ACC_STATIC"
  - "RuntimeBackingSpec.FieldForwarder/.fieldForwarders: a getter-less field-backed value
    (jvmGetterName == null && jvmFieldName != null) now routes to a FieldForwarder instead of an
    ordinary Forwarder; fieldOwnerInternalName resolves via companionOuterInternalName ?: host.
    render/parse gained the fieldforwarder sidecar line, backward compatible with every
    pre-Phase-38 sidecar. No new RuntimeBackingKind entry."
  - "ModuleFacadeRuntimeBacking.apply emits spec.fieldForwarders alongside the existing
    forwarders/defaultForwarders/operatorAliases loops"
  - "Rung-3 proof (both Scala 3 matrix legs): Signal.READY.code == 1, Signal.DONE.code == 2 execute
    on a real JVM from a real -Werror-compiled Scala 3 consumer; Signal.PLAIN.code == 3 (the
    ordinary-getter negative control) executes unchanged"
affects: [38-04, 38-05, 38-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A getter-less companion val is distinguished from an ordinary one purely by
      Scala3ValDef.jvmGetterName == null && jvmFieldName != null -- no new mapper/metadata work
      needed, since 38-02 already threads both facts"
    - "fieldOwnerInternalName = companionOuterInternalName ?: host: inside a companion object the
      @JvmField is hoisted onto the immediate enclosing class; a plain top-level object has no
      hoisting and the field sits on the object class itself -- the documented, stable Kotlin
      @JvmField JVM-ABI convention (38-RESEARCH.md 'Don't Hand-Roll' row 3)"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionFieldRuntimeBackingTest.kt
    - .planning/phases/38-companion-surface-backing/evidence/38-03-red-before-fix.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-03-golden-byte-movement.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-03-companion01-rung3-scala-3.9.0.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-03-companion01-rung3-scala-3.3.8.txt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt

key-decisions:
  - "No new RuntimeBackingKind entry -- a field-backed accessor always rides inside an existing
    MODULE_FACADE spec (planner decision, resolves 38-RESEARCH.md Open Question 1, restated in the
    plan's own <interfaces> block)."
  - "The rung-3 test deliberately does NOT use ConsumerJarOracle.assertRoundTrips (which
    hard-requires an empty skip list) -- the companionFixture jar also carries Envelope's
    @JvmName-renamed invoke (COMPANION-02, plan 38-04's own unrelated scope), so d.skipped is
    legitimately non-empty after this fix. compileAgainst + run are used directly, with a targeted
    assertion that no skip mentions getREADY/getDONE."
  - "resolveSuperInit (ModuleFacadeRuntimeBacking's own Query$ supertype-backing territory,
    37-04/37-07's carried-forward finding) is explicitly untouched -- confirmed via
    git diff | grep -c resolveSuperInit == 0."

patterns-established:
  - "A getter-less/field-backed member walk mirrors an ordinary forwarder walk exactly (same
    objectDef.values source, same host-resolution rule, same verify-then-emit shape as
    OperatorAliasRuntimeBacking/DefaultForwarderRuntimeBacking) -- the *RuntimeBacking.kt family
    now has four verify/emitBody siblings, all sharing the same never-emit-bytecode-that-lies
    discipline."

requirements-completed: []

# Metrics
duration: ~50min
completed: 2026-09-14
---

# Phase 38 Plan 03: Field-Backed Companion Accessor Runtime Backing (COMPANION-01) Summary

**A `@JvmField`-hoisted Kotlin companion constant (e.g. http4k's `Status.OK`) now gets a real
`GETSTATIC <outer>.<field>` accessor body on Kettle's module facade, verified against the real
compiled host class before emission, and proven end-to-end on a real JVM on both Scala 3 matrix
legs against the `companionFixture`'s `Signal.READY`/`Signal.DONE`.**

## Performance

- **Duration:** ~50 min
- **Tasks:** 3/3 completed
- **Files modified:** 3 new files (1 production, 1 test, +2 evidence at Task 1/2), 4 modified files
  (2 production, 2 test), 2 more evidence files at Task 3

## Accomplishments

- `CompanionFieldRuntimeBacking` (new sibling in the `*RuntimeBacking.kt` family): `verify()` reads
  the real field owner's compiled bytes via a dedicated ASM field-reading `ClassVisitor`
  (`ClassReader.SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES`) and returns a distinct, human-readable skip
  reason for each of: null class bytes, no field of that name, a descriptor mismatch, or a
  non-`ACC_STATIC` field. `emitBody()` emits exactly `GETSTATIC owner.field descriptor` followed by
  the correctly-typed return opcode (`Type.getType(fieldDescriptor).getOpcode(Opcodes.IRETURN)`).
- `RuntimeBackingSpec.FieldForwarder` + `fieldForwarders`: `facadeForwarders`' `objectDef.values`
  walk now splits on `value.jvmGetterName == null && value.jvmFieldName != null` -- a field-backed
  value builds a `FieldForwarder` (`fieldOwnerInternalName = companionOuterInternalName ?: host`)
  instead of an ordinary `Forwarder`; everything else keeps the unchanged FIDELITY-10 getter path
  byte-for-byte. Wired into all three `RuntimeBackingSpec(...)` construction sites that already pass
  `forwarders = facade.forwarders` (the `classDef == null` MODULE_FACADE branch, the
  `classDef.isCase` CASE_CLASS branch, and `companionFacadeSpec`). `render`/`parse` gained the
  `fieldforwarder` sidecar line; a sidecar with no such line still parses to an empty
  `fieldForwarders` list, confirmed against every pre-Phase-38 shape.
- `ModuleFacadeRuntimeBacking.apply` gained a `spec.fieldForwarders` loop, mirroring the existing
  `operatorAliases` loop exactly (verify against real host bytes, skip with a reason or emit).
  `resolveSuperInit` (the `Query$` supertype-backing territory carried forward from 37-04/37-07) is
  untouched, confirmed by a zero-match grep on the diff.
- Golden-byte-movement audit (measured via a separate `git worktree` checkout at 38-02's last
  commit, so the live-edited `MetadataModuleExtractor.kt` was never touched): `kettle-tasty-emitter`
  +1 class/+11 tests (exactly this plan's own new tests), `kettle-mapper` and
  `kettle-compiler-plugin` byte-for-byte unmoved. `UNEXPECTED: 0`.
- Rung-3 proof in `CompanionFixtureTest`: `deriveRecording` over the real `companionFixture` jar,
  hard assertion that no runtime-backing skip mentions `getREADY`/`getDONE` (the exact pre-fix skip
  shape 38-01's baseline recorded), a real `-Werror` scalac compile, and real JVM execution:
  `Signal.READY.code == 1`, `Signal.DONE.code == 2`, `Signal.PLAIN.code == 3` (negative control).
  Green on both the default (3.9.0) and LTS floor (3.3.8) Scala 3 matrix legs, evidence committed
  for both.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED tests pinning the field-backed accessor and its spec/sidecar plumbing** - `2332153` (test)
2. **Task 2: Implement CompanionFieldRuntimeBacking and its spec/emitter/sidecar wiring** - `849ee39` (feat)
3. **Task 3: Rung-3 proof -- Signal.READY/DONE derive, compile and execute on a real JVM** - `8c8cfb7` (test)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt` -
  new: `verify()`/`emitBody()` for the `GETSTATIC`-bodied field-backed accessor.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` -
  `FieldForwarder` data class, `fieldForwarders` field, `facadeForwarders`' split walk, all three
  construction-site wirings, `render`/`parse` sidecar support.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` -
  the new `spec.fieldForwarders` emission loop.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionFieldRuntimeBackingTest.kt` -
  new: 7 tests (5 `verify()` skip-reason cases, the exact `emitBody()` opcode sequence, and an
  end-to-end `ModuleFacadeRuntimeBacking.apply` proof).
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - 4 new cases:
  render/parse round-trip, backward compatibility (no `fieldforwarder` line), `allFor` routing to
  `fieldForwarders` on the outer class, and the ordinary-getter negative control.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt` - the new
  rung-3 test.
- `.planning/phases/38-companion-surface-backing/evidence/38-03-red-before-fix.txt` - Task 1's
  captured RED compile failure.
- `.planning/phases/38-companion-surface-backing/evidence/38-03-golden-byte-movement.txt` - Task 2's
  before/after counts, `UNEXPECTED: 0`.
- `.planning/phases/38-companion-surface-backing/evidence/38-03-companion01-rung3-scala-3.9.0.txt`,
  `...-scala-3.3.8.txt` - Task 3's full rung-3 records for both matrix legs.

## Decisions Made

- No new `RuntimeBackingKind` entry -- a field-backed accessor always rides inside an existing
  `MODULE_FACADE` spec, per the plan's own planner decision (resolves 38-RESEARCH.md Open Question 1).
- The rung-3 test deliberately avoids `ConsumerJarOracle.assertRoundTrips` (which hard-requires an
  empty `derived.skipped`) -- the `companionFixture` jar's `Envelope` companion still carries the
  COMPANION-02 (`@JvmName`-renamed `invoke`) gap, out of this plan's scope (plan 38-04). Used
  `compileAgainst` + `run` directly instead, with a targeted assertion that no skip mentions
  `getREADY`/`getDONE`.
- Golden-byte-movement "before" state was measured via a separate `git worktree add --detach`
  checkout at 38-02's last commit (`c9bc170`), rather than `git stash`, so the user's own
  uncommitted, in-progress `MetadataModuleExtractor.kt` edit in the main working tree was never at
  risk of being touched.

## Deviations from Plan

None -- plan executed exactly as written. Both tasks' automated verification commands and
acceptance criteria passed; the one auto-fix needed (`requireNotNull(value.jvmFieldName)` instead of
a bare smart-cast, since Kotlin cannot smart-cast a `val` declared in a different module) was a
same-task, same-commit compile-error correction, not a separate deviation.

## Issues Encountered

- Running `:kettle-testkit:test` (Task 3's own verification) regenerated 38-01's own
  `38-01-red-baseline-scala-3.9.0.txt` evidence file with fresh, non-deterministic temp-dir paths --
  the same already-logged bug class (STATE.md, 37-03, 38-02). This time the regeneration also
  carried genuinely different CONTENT (the skip list shrank from 4 to 2 entries, since COMPANION-01
  is now fixed), so the file was reverted with `git checkout` rather than left drifted. Two brand-new
  untracked 38-01 evidence files for the 3.3.8 leg (never run under that leg before this session)
  were deleted rather than committed, since they belong to plan 38-01's own scope, not this plan's.
  Neither fix attempted -- out of this plan's own scope, consistent with prior precedent.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- COMPANION-01 is proven at rung 3 on both Scala 3 matrix legs against the synthetic fixture. Plan
  38-04 (COMPANION-02, `Envelope`'s `@JvmName`-renamed `invoke`) can now proceed independently --
  `CompanionFixtureTest`'s new test already measures and records the current `Envelope.invoke` skip
  shape as a live baseline.
- `CompanionFieldRuntimeBacking`/`RuntimeBackingSpec.FieldForwarder` are available as-is for any
  future getter-less companion-constant shape; no further metadata-frontend or mapper work is
  needed (38-02 already threads the required facts).
- COMPANION-01 remains unticked in `.planning/REQUIREMENTS.md` -- confirmed zero commits in this
  plan touch that file; only plan 38-06 (the phase's closing plan) does that.
- `MetadataModuleExtractor.kt`'s user-owned, uncommitted live edit was verified untouched
  (`git status --porcelain`) before and after this plan's entire execution.
- No blockers for 38-04.

---
*Phase: 38-companion-surface-backing*
*Completed: 2026-09-14*

## Self-Check: PASSED

All 10 claimed files found on disk; all 3 task commit hashes (2332153, 849ee39, 8c8cfb7) found in git log.
