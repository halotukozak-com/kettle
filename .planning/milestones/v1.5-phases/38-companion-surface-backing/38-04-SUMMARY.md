---
phase: 38-companion-surface-backing
plan: 04
subsystem: mapper+tasty-emitter
tags: [kotlin-metadata, jvm-abi, jvmname, operator-alias, companion-object, mapper, runtime-backing, http4k]

# Dependency graph
requires:
  - phase: 38-companion-surface-backing
    provides: "companionFixture jar/source set + RED baseline (plan 38-01); JVM-ABI facts
      (Scala3DefDef.jvmMethodName) threaded through the mapper (plan 38-02); field-backed
      companion accessor runtime backing precedent (plan 38-03)"
provides:
  - "KotlinToScala3Mapper.mapFunction emits an ADDITIONAL, ordinarily-named Scala3DefDef under a
    declaration's real @JvmName-compiled method name (fn.jvmMethodName), alongside the existing
    FIDELITY-02 operator alias -- not gated on isOperator"
  - "RuntimeBackingSpec.facadeForwarders' Forwarder.hostName and buildOperatorAlias's
    OperatorAlias.realMethodName both target def.jvmMethodName, falling back to the Kotlin
    source/operator name for every non-diverging member"
  - "Rung-3 proof (both Scala 3 matrix legs): Envelope(\"a\", 1) (invoke-sugar) and
    Envelope.create(\"b\", 2) (the real JvmName) both compile -Werror and execute on a real JVM;
    Envelope.plainFactory(\"c\") (negative control) is unaffected"
  - "deferred-items.md naming the three residual COMPANION-02-adjacent findings this plan does not
    fix: the metadata-invisible 1-arg create(Status) overload, the Query$ super_class defect, and
    the IR-path jvmMethodName asymmetry"
affects: [38-05, 38-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "An @JvmName-renamed declaration's real bytecode name is exposed as a THIRD Scala-callable
      member (primary.copy(name = realJvmName), operatorAlias left null) rather than folded into
      the existing FIDELITY-02 alias -- the alias's own job (Scala-operator-convention naming) and
      the alternate-name member's job (real-JVM-ABI-name exposure) are orthogonal and can compose
      on the same declaration"
    - "hostName/realMethodName's existing name-vs-real-target split (FIDELITY-10 getters, 22-02
      extension-operator aliases) absorbs COMPANION-02's fix with a one-line `?: <fallback>` each --
      no new Forwarder/OperatorAlias field needed"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmNameAlternateMemberTest.kt
    - .planning/phases/38-companion-surface-backing/deferred-items.md
    - .planning/phases/38-companion-surface-backing/evidence/38-04-red-before-fix.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-04-golden-byte-movement.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-04-companion02-rung3-scala-3.9.0.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-04-companion02-rung3-scala-3.3.8.txt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt

key-decisions:
  - "The alternate-name member is added via `fn.jvmMethodName?.let { forwarders += primary.copy(name = it) }`
    immediately after the FIDELITY-02 operator-alias block and before resolveDefaultOverloadCollisions --
    deliberately NOT gated on fn.isOperator, since @JvmName divergence is independent of the operator
    modifier (proven by NEGATIVE CONTROL C: a non-operator sourceName/realName pair still gets two members)."
  - "The new member's operatorAlias stays null (it is a real, ordinarily-named member) so
    resolveOperatorAliasCollisions -- which only ever drops entries with operatorAlias != null --
    never touches it."
  - "grep -c jvmMethodName RuntimeBackingSpec.kt == 2 confirmed: no speculative widening into
    buildDefaultForwarder/buildCtorDefaultForwarder (kotlinc's own $default/<init>$default bridge
    names are not @JvmName-renameable)."
  - "The rung-3 test follows 38-03's own precedent: compileAgainst + run directly (not
    ConsumerJarOracle.assertRoundTrips, which hard-requires an empty skip list) since the
    companionFixture jar's Signal.PLAIN's own getter-backed path is unrelated but still present in
    d.skipped noise from unrelated derivation edge cases is not guaranteed empty."

requirements-completed: []

# Metrics
duration: ~70min
completed: 2026-09-14
---

# Phase 38 Plan 04: JvmName Alternate-Name Member + Real-Name Forwarder Targeting (COMPANION-02) Summary

**An `@JvmName`-renamed Kotlin companion factory (http4k's `@JvmName("create") operator fun invoke`) is now
reachable from Scala under BOTH its Kotlin invoke-sugar form and its real compiled JVM name, both executing
on a real JVM -- proven end-to-end against the synthetic `companionFixture`'s `Envelope` on both Scala 3
matrix legs.**

## Performance

- **Duration:** ~70 min
- **Tasks:** 3/3 completed
- **Files modified:** 2 new test files + 1 new deferred-items.md + 4 evidence files, 2 production files
  modified, 2 existing test files extended

## Accomplishments

- `KotlinToScala3Mapper.mapFunction` gained a one-block addition, right after the FIDELITY-02
  operator-alias block: `fn.jvmMethodName?.let { forwarders += primary.copy(name = it) }`. A
  declaration whose real compiled JVM name diverges from its Kotlin source name now produces an
  ADDITIONAL, ordinarily-named `Scala3DefDef` under that real name -- alongside the primary (Kotlin
  source name) and, for operator functions, the FIDELITY-02 alias. `jvmMethodName` is inherited
  automatically by every member via `primary.copy(...)`, matching plan 38-02's own established pattern.
- `RuntimeBackingSpec.facadeForwarders`'s `methodForwarders` block now sets
  `hostName = def.jvmMethodName ?: def.name` on every `Forwarder` -- the ordinary-forwarder path
  (covering BOTH the primary `invoke` member and the new `create` member) now targets the real
  compiled method.
- `RuntimeBackingSpec.buildOperatorAlias` now sets `realMethodName = def.jvmMethodName ?: realName` --
  the `apply` alias forwarder now targets `create`, not the fictitious `invoke`.
- `resolveDefaultOverloadCollisions`'s pre-existing DEFARG-02 signature-collision guard runs
  unmodified over `[primary] + forwarders` -- the new `create` member occupies its own distinct
  `JvmErasure.overloadKey` and is never dropped; a genuine user-declared `create` clash would still
  fall through to the existing collision machinery.
- Golden-byte-movement audit (measured via a separate `git worktree` checkout at 38-03's last
  commit, so the live-edited `MetadataModuleExtractor.kt` was never at risk): `kettle-mapper` +1
  class/+4 tests, `kettle-tasty-emitter` +0 classes/+4 tests, `kettle-compiler-plugin` byte-for-byte
  unmoved. `UNEXPECTED: 0`.
- Rung-3 proof in `CompanionFixtureTest`: a real `derive` -> real `-Werror` scalac compile -> real
  JVM execution against `companionFixture`'s `Envelope`. Hard assertions: no skip mentions
  `Envelope$Companion.invoke` (the exact pre-fix skip shape); the derived `Envelope.tasty` raw bytes
  contain the ASCII name `create` (the compile-time half COMPANION-02 needed); `viaInvokeSugar()`
  returns `"a"`, `viaRealJvmName()` returns `"b"`, `viaPlainFactory()` (negative control, no
  `@JvmName` divergence) returns `"c"`. Green on both the default (3.9.0) and LTS floor (3.3.8) Scala
  3 matrix legs, evidence committed for both.
- `deferred-items.md` created, naming three residual findings this plan deliberately does not fix:
  the metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload (routed to
  Phase 39/DEFAULTBRIDGE-01), the `Query$` module-facade `super_class` defect (Phase 37's own,
  structurally unrelated finding, routed to Phase 41), and the IR-path
  `jvmGetterName`/`jvmFieldName`/`jvmMethodName` asymmetry (deliberate, metadata-path-only per
  38-RESEARCH.md Open Question 2).
- The plan's own closing `<verification>` block (6 steps, strictly sequential, no `--rerun-tasks`)
  all passed: `kettle-mapper:test`, `kettle-tasty-emitter:test`, `kettle-compiler-plugin:test`,
  `kettle-consumer:test`, `kettle-testkit:test` (`CompanionFixtureTest`) on both matrix legs.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED tests for the alternate-name member and real-JVM-name forwarder targets** - `0dd6f42` (test)
2. **Task 2: Emit the alternate-name member and target the real JVM name in both forwarder paths** - `6947c24` (feat)
3. **Task 3: Rung-3 proof for both COMPANION-02 halves, plus the residual-findings log** - `12d71eb` (test)

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmNameAlternateMemberTest.kt` - new: RED-then-GREEN
  proof (4 tests: the 3-member positive case, plus negative controls A/B/C).
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - 4 new
  `COMPANION-02` test methods added to the existing class.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - the alternate-name-member
  emission block in `mapFunction`.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` -
  `hostName`/`realMethodName` real-JvmName targeting in `methodForwarders`/`buildOperatorAlias`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt` - the new
  COMPANION-02 rung-3 test.
- `.planning/phases/38-companion-surface-backing/deferred-items.md` - new: the three residual findings.
- `.planning/phases/38-companion-surface-backing/evidence/38-04-red-before-fix.txt` - Task 1's captured
  RED assertion-failure output (mapper + emitter).
- `.planning/phases/38-companion-surface-backing/evidence/38-04-golden-byte-movement.txt` - Task 2's
  before/after counts, `UNEXPECTED: 0`.
- `.planning/phases/38-companion-surface-backing/evidence/38-04-companion02-rung3-scala-3.9.0.txt`,
  `...-scala-3.3.8.txt` - Task 3's full rung-3 records for both matrix legs.

## Decisions Made

- The alternate-name member is deliberately NOT gated on `fn.isOperator` -- `@JvmName` divergence is
  independent of the operator modifier (NEGATIVE CONTROL C in `JvmNameAlternateMemberTest` pins a
  non-operator `sourceName`/`realName` pair also getting the alternate-name member).
- No new `Forwarder`/`OperatorAlias` field was added -- both already had a `name`/real-target split
  (`hostName`, `realMethodName`) from FIDELITY-10/22-02; COMPANION-02's fix is a one-line `?: <fallback>`
  on each.
- `buildDefaultForwarder`/`buildCtorDefaultForwarder` deliberately untouched (`grep -c jvmMethodName
  RuntimeBackingSpec.kt == 2`) -- kotlinc's own `$default`/`<init>$default` bridge names are not
  `@JvmName`-renameable; widening there would be the exact anti-pattern 37-05 documented and avoided.
- `resolveSuperInit`/`ModuleFacadeRuntimeBacking.kt` untouched -- the `Query$` defect stays routed to
  Phase 41 per 38-RESEARCH.md's own Open Question 4 finding, confirmed a structurally different root
  cause from COMPANION-02's own "wrong target name from source-level info" pattern.

## Deviations from Plan

None -- plan executed exactly as written. Both tasks' automated verification commands and acceptance
criteria passed on the first implementation attempt; no auto-fixes were needed.

## Issues Encountered

- The already-logged stale-evidence-dir regeneration bug (STATE.md, 37-03/38-02/38-03) recurred: running
  `:kettle-testkit:test` (Task 3's own verification, both matrix legs) rewrote 38-01's own
  `38-01-red-baseline-scala-3.9.0.txt`/`38-03-companion01-rung3-scala-{3.9.0,3.3.8}.txt` evidence with
  fresh, non-deterministic temp-dir paths (content otherwise unchanged), and generated two brand-new
  untracked 38-01 evidence files for the 3.3.8 leg. Reverted the three modified files with
  `git checkout --`; deleted the two new stray 38-01 files (they belong to plan 38-01's own scope, not
  this plan's) -- exact same mitigation as 38-03's own precedent. Not fixed -- out of this plan's scope.
- An unrelated, pre-existing untracked directory (`examples/epfl-application/`, containing its own
  nested `.git` repo and unrelated personal-project files) was observed in `git status` throughout this
  plan's execution. Not created by this plan, not touched, not staged.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- COMPANION-02 is proven at rung 3 on both Scala 3 matrix legs against the synthetic fixture, matching
  COMPANION-01's own 38-03 precedent exactly.
- Both COMPANION-01 (38-03) and COMPANION-02 (this plan) are now fully implemented and rung-3-proven;
  plan 38-05 (the real-http4k rung-3 convergence, per 38-02-SUMMARY.md's own Next Phase Readiness note)
  and plan 38-06 (CLOSING: full blanket gate, `38-GATE-EVIDENCE.md`, COMPANION-01/02 tick in
  REQUIREMENTS.md) can now proceed.
- `deferred-items.md` carries forward three residuals for later phases: the 1-arg `create(Status)`
  overload (Phase 39/DEFAULTBRIDGE-01), the `Query$` `super_class` defect (Phase 41), and the IR-path
  `jvmMethodName` asymmetry (a future fixture-parity task, unscoped).
- COMPANION-02 remains unticked in `.planning/REQUIREMENTS.md` -- confirmed zero commits in this plan
  touch that file; only plan 38-06 (the phase's closing plan) does that.
- `MetadataModuleExtractor.kt`'s user-owned, uncommitted live edit was verified untouched
  (`git status --porcelain`, `md5sum`) before and after this plan's entire execution.
- No blockers for 38-05/38-06.

---
*Phase: 38-companion-surface-backing*
*Completed: 2026-09-14*

## Self-Check: PASSED

All 10 claimed files found on disk; all 3 task commit hashes (0dd6f42, 6947c24, 12d71eb) found in git log.
