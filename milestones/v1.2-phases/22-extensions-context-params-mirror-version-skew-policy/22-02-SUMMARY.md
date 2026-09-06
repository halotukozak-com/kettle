---
phase: 22-extensions-context-params-mirror-version-skew-policy
plan: 02
subsystem: infra
tags: [kotlin-metadata, mapper, tasty-emitter, operator-overload, extension-function, runtime-backing, both-legs]

# Dependency graph
requires:
  - phase: 22-extensions-context-params-mirror-version-skew-policy
    provides: "22-01's extContextFixture jar + ExtensionContextParamProofTest, whose test 5 measured and
      quoted (byte-identical both legs) the exact gap this plan closes: `p1 + p2` failing to compile
      with 'value + is not a member of kettle.extctx.Point'"
provides:
  - "KotlinToScala3Mapper.mapFunction relaxation: the operator-alias-building block (FIDELITY-02) now
    also runs for an extension-shaped operator function (receiverParam != null), scoped exactly to
    isAbstract/no-context-parameter; FIDELITY-01's default-value forwarders stay gated on
    receiverParam == null, unchanged scope"
  - "RuntimeBackingSpec.facadeForwarders composition change: a def.operatorAlias != null &&
    def.receiverParam != null entry now builds an ordinary Forwarder (INVOKESTATIC,
    contextParams+receiverParam+params descriptor), not an OperatorAlias -- landing in spec.forwarders,
    never spec.operatorAliases. Zero new DefaultReceiverSource variant; OperatorAliasRuntimeBacking.kt
    and ModuleFacadeRuntimeBacking.kt are unmodified (src/main byte-unchanged for both)"
  - "rung-3 proof, both legs: (Point(1,1) + Point(2,2)).x == 3 via the REAL kettle-consumer
    DerivedJarAssembler, derived.skipped empty, and the dependency jar's real PointKt.class/
    WeighingKt.class are SHA-256-identical before and after assembly"
affects: [22-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "An extension operator's symbolic alias reuses the ORDINARY Forwarder shape (INVOKESTATIC, full
      receiver-inclusive descriptor), not the class-member OperatorAlias/OperatorAliasRuntimeBacking
      path -- the real host method is already static with the receiver as an ordinary leading
      parameter, structurally identical to what an ordinary top-level function's own dot-syntax
      forwarder already targets. This needed a RuntimeBackingSpec-level composition change only, zero
      new runtime-backing enum/data-class surface."
    - "A throwaway measurement probe (written, run, deleted, findings recorded in the mapper test's own
      KDoc + this SUMMARY) is the right tool BEFORE committing a fix design when two designs are
      genuinely viable and only real emitted bytes can settle which needs less new surface -- mirrors
      this project's established 'measured, not assumed' discipline at the mapper/emitter boundary,
      not just at the metadata-version-skew boundary."

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionOperatorAliasMapperTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBackingSpecTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionOperatorAliasProofTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionContextParamProofTest.kt

key-decisions:
  - "FIX DESIGN: (b) -- reuse RuntimeBackingSpec.Forwarder, not a new DefaultReceiverSource variant.
    Measured via a throwaway probe (kettle-consumer test, deleted before commit) against 22-01's real
    extContextFixtureJar: the extension operator's real host method (PointKt.plus(Point,Point):Point)
    is STATIC with the receiver as an ordinary leading parameter -- IDENTICAL in shape to the
    ALREADY-PROVEN-WORKING dot-syntax Forwarder the SAME function already gets (22-01's own rung-3
    evidence). Design (a)'s LEADING_PARAMETER DefaultReceiverSource variant + verify/emitBody changes
    would have duplicated machinery Forwarder/ModuleFacadeRuntimeBacking already has."
  - "The SAME probe measured (and corrected) 22-RESEARCH.md's Pattern 2 claim that a plain extension
    function needs NO runtime-backing forwarder at all: doubled() DOES get a real Forwarder on
    Point$package$ (INVOKESTATIC to PointKt.doubled) -- Pattern 2 conflated 'the real method's own JVM
    shape is static-with-receiver' with 'no facade needed at all', which is false: Kettle's chosen
    Scala-visible package-object name (Point$package) is never the same real class kotlinc compiled
    (PointKt), so a facade forwarder is still needed for the TASTY-declared owner to resolve. This
    correction does not change this plan's own scope -- the operator-alias gap Pattern 3 identified was
    real regardless, and is now closed."
  - "ExtensionContextParamProofTest's test 5 (22-01's stale negative control) was updated IN PLACE --
    not superseded by a duplicate test in the new class -- to assertRoundtrips(...) == 3, per the plan's
    own instruction that a control which used to correctly fail must never silently stop detecting a
    real regression."

patterns-established:
  - "kettle-tasty-emitter/build.gradle.kts now carries a TEST-ONLY dependency on kettle-mapper +
    kettle-metadata-frontend plus its own extContextFixture resolvable configuration (mirroring
    kettle-consumer's identical, pre-existing wiring) -- lets an emitter-level spec test drive
    RuntimeBackingSpec.allFor from a REAL MetadataModuleExtractor-extracted + KotlinToScala3Mapper-
    mapped unit, never a hand-built Scala3DefDef in isolation, without touching kettle-tasty-emitter's
    OWN production dependency graph (which stays decoupled from the mapper/front-end, downstream only)."

requirements-completed: []

# Metrics
duration: ~45min
completed: 2026-09-05
---

# Phase 22 Plan 02: Extension-Operator Alias (Mapper + Emitter) Summary

**A Kotlin `operator fun Point.plus(other: Point): Point` now resolves via Scala 3 symbolic syntax (`p1 + p2`) through a Kettle-authored facade `Forwarder` — the SAME INVOKESTATIC composition an ordinary top-level function's dot-syntax forwarder already uses — with zero new runtime-backing enum/data-class surface and the dependency jar's real compiled classes proven byte-unchanged, both Scala 3 matrix legs.**

## Performance

- **Duration:** ~45 min
- **Tasks:** 3/3 complete
- **Files modified:** 7 (3 created, 4 modified)

## Accomplishments

- **Task 1 measurement (genuine, not assumed):** a throwaway probe test (written in `kettle-consumer`,
  run once, deleted before commit — findings recorded verbatim below and in the new mapper test's
  KDoc) against 22-01's real `extContextFixtureJar` confirmed:
  - `doubled()` (plain, non-operator extension function) DOES get a real Kettle-authored `Forwarder` on
    `Point$package$` (`INVOKESTATIC kettle/extctx/PointKt.doubled(Point)Point`) — correcting
    22-RESEARCH.md's Pattern 2 claim of "no forwarder needed at all."
  - With ONLY Task 1's mapper relaxation applied (no emitter change yet), the pre-existing
    `operatorAliases` builder reached the new alias `def` and computed a WRONG, receiver-less
    descriptor (`(Lkettle/extctx/Point;)Lkettle/extctx/Point;`, 1 arg) against the REAL 2-arg host
    method — exactly 22-RESEARCH.md Finding 3's predicted gap, now directly confirmed.
  - The ALREADY-PROVEN-WORKING dot-syntax `Forwarder` for `plus` has the CORRECT, receiver-inclusive
    descriptor (`(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;`), because
    `methodForwarders`'s descriptor computation is `contextParams + receiverParam + params`, unlike
    `buildOperatorAlias`'s `params`-only computation.
- **Task 1 (mapper):** `KotlinToScala3Mapper.mapFunction`'s early-return relaxed from
  `fn.isAbstract || receiverParam != null || contextParams.isNotEmpty()` to
  `fn.isAbstract || contextParams.isNotEmpty()` — FIDELITY-01's default-value forwarders (trailing-run +
  DEFARG-02 single-drop) stay gated on `receiverParam == null` inside a nested block, unchanged scope;
  FIDELITY-02's operator-alias block is now reachable for an extension receiver.
  `ExtensionOperatorAliasMapperTest` (4 tests): a top-level extension operator gets an `operatorAlias`
  `Scala3DefDef` carrying the SAME receiver clause as its primary; a plain extension function is
  unaffected; an extension operator with a context parameter is STILL refused entirely; an (otherwise
  unreachable) abstract extension operator still returns only the primary.
- **Task 2 (emitter composition):** `RuntimeBackingSpec.facadeForwarders`'s `operatorAliases` builder now
  excludes `def.receiverParam != null` (routed to a NEW `extensionOperatorAliasForwarders` list instead,
  merged into `spec.forwarders`), building an ordinary `Forwarder(name = scalaJvmOperatorName(def.name),
  hostName = <real Kotlin name>, descriptor = contextParams+receiverParam+params)`. Zero changes to
  `OperatorAliasRuntimeBacking.kt`/`ModuleFacadeRuntimeBacking.kt` — `ModuleFacadeRuntimeBacking.apply`'s
  existing `Forwarder`-processing loop already verifies-against-real-bytes and emits the exact
  INVOKESTATIC shape needed. `OperatorAliasRuntimeBackingSpecTest` (5 tests, driven from a REAL mapped
  unit via `MetadataModuleExtractor.extractFrom` + `KotlinToScala3Mapper`, never a hand-built
  `Scala3DefDef`): the extension operator gets a `Forwarder` (not an `OperatorAlias`) with the real,
  receiver-inclusive descriptor read via ASM off the fixture's own compiled `PointKt.class`;
  `ModuleFacadeRuntimeBacking` verifies+emits byte-identical INVOKESTATIC bytecode to the already-proven
  dot-syntax forwarder; a deliberately mismatched descriptor is safely skipped (DESCRIPTOR SAFETY
  negative control); a receiverless companion-object operator member still builds an `OperatorAlias`
  exactly as before (byte-for-byte confirmed via a temporary before/after comparison, see below); the
  plain `doubled()` extension function is unaffected.
- **Task 3 (rung-3, both legs):** `ExtensionOperatorAliasProofTest` (new): `(Point(1,1) + Point(2,2)).x
  == 3` via `ConsumerJarOracle.assertRoundTrips`, `derived.skipped` empty, and the SHA-256 of
  `kettle/extctx/PointKt.class`/`kettle/extctx/WeighingKt.class` (the real classes declaring
  `plus`/`doubled`/`weight`) identical before and after assembly — the new `$plus` alias landed entirely
  on `Point$package$.class`, a class genuinely absent from the original jar.
  `ExtensionContextParamProofTest`'s test 5 (22-01's own negative control) flipped in place to
  `assertRoundTrips`, both legs green.

## Task Commits

1. **Task 1: measure how a plain extension function's real backing symbol reaches TASTY, then design the alias route** - `4cf9ed4` (test)
2. **Task 2: the emitter-side runtime-backing composition, verified against real compiled bytes** - `37e3c3c` (feat)
3. **Task 3: rung-3 proof — p1 + p2 executes via the derived jar, both legs, dependency jar untouched** - `8e9914e` (test)

**Plan metadata:** commit for this SUMMARY/STATE update follows separately.

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - relaxed `mapFunction`'s
  early-return; FIDELITY-01's default-value forwarder blocks now gated in a `if (receiverParam == null)`
  block.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionOperatorAliasMapperTest.kt` - new, 4 tests,
  including the measured FIX DESIGN narrative in its own class KDoc.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` -
  `facadeForwarders`'s `operatorAliases`/new `extensionOperatorAliasForwarders` composition change.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBackingSpecTest.kt` -
  new, 5 tests.
- `kettle-tasty-emitter/build.gradle.kts` - test-only `kettle-mapper`/`kettle-metadata-frontend`
  dependency + `extContextFixture` resolvable configuration (mirrors `kettle-consumer`'s identical
  wiring).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionOperatorAliasProofTest.kt` - new,
  2 tests, both legs.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionContextParamProofTest.kt` - test 5
  flipped from a negative control to `assertRoundTrips`; class KDoc updated to match.

## Measured Evidence (recorded verbatim per this plan's own output spec)

### FIX DESIGN

**(b) — reuse `RuntimeBackingSpec.Forwarder`.** Measured (throwaway probe, deleted before commit) real
`RuntimeBackingSpec.allFor` output for the 22-01 fixture's `Point.kt` unit, WITH Task 1's mapper fix
applied but BEFORE any Task 2 emitter change:

```
=== objectDef.jvmFacadeInternalName = kettle/extctx/PointKt
=== method name=doubled operatorAlias=null receiverParam=Scala3Param(name=self, type=kettle.extctx.Point) jvmOwnerIsStatic=true
=== method name=plus     operatorAlias=null receiverParam=Scala3Param(name=self, type=kettle.extctx.Point) jvmOwnerIsStatic=true
=== method name=+        operatorAlias=plus receiverParam=Scala3Param(name=self, type=kettle.extctx.Point) jvmOwnerIsStatic=true
=== SPEC kind=MODULE_FACADE root=kettle/extctx/Point$package module=kettle/extctx/Point$package$
    FORWARDER name=doubled host=kettle/extctx/PointKt hostIsStatic=true descriptor=(Lkettle/extctx/Point;)Lkettle/extctx/Point;
    FORWARDER name=plus    host=kettle/extctx/PointKt hostIsStatic=true descriptor=(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;
    OPALIAS   name=$plus   host=kettle/extctx/PointKt real=plus receiverSource=NONE descriptor=(Lkettle/extctx/Point;)Lkettle/extctx/Point;
```

The pre-existing `buildOperatorAlias` path computed `$plus`'s descriptor as `(Point;)Point;` (1 arg,
receiver-less) — WRONG against the real `PointKt.plus(Point,Point):Point` (2 args). The ALREADY-WORKING
`plus` dot-syntax `Forwarder` has the CORRECT descriptor (2 args, receiver included), because
`methodForwarders`'s descriptor computation is `contextParams + receiverParam + params`. Reusing
`Forwarder` for the alias too — same descriptor computation, `hostName = "plus"`, `name = "$plus"` —
needed zero new `DefaultReceiverSource` variant and zero `OperatorAliasRuntimeBacking`/
`ModuleFacadeRuntimeBacking` changes, since `ModuleFacadeRuntimeBacking.apply`'s existing
`Forwarder`-processing loop already handles a static host with a full descriptor correctly (confirmed
by reading its `hostIsStatic -> INVOKESTATIC` branch before deciding, per the plan's own instruction).

### Byte-for-byte regression check (class-member/companion-object operator alias)

Verified by TEMPORARILY reverting `RuntimeBackingSpec.kt` to its pre-Task-2 state (`git show
HEAD:...RuntimeBackingSpec.kt`, HEAD == the Task 1 commit) and re-running
`OperatorAliasRuntimeBackingSpecTest`'s companion-object test against the OLD code:

```
OperatorAliasRuntimeBackingSpecTest > a companion-object operator member (receiverless, NOT an
extension) still builds an OperatorAlias exactly as before -- zero regression() PASSED
```

— identical PASS, asserting the exact same `OperatorAlias(name="$plus", realMethodName="plus",
receiverSource=GETSTATIC_INSTANCE, descriptor="(I)I")` shape, both before and after the Task 2 change.
The file was then restored to its Task 2 state and the full suite re-verified green. The full,
pre-existing `OperatorAliasRuntimeBackingTest.kt` (8 tests, class-member + facade/companion cases,
hand-built ASM fixtures, unrelated to `RuntimeBackingSpec.kt`'s own composition) also passed unmodified
throughout — `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt`
and `ModuleFacadeRuntimeBacking.kt` are byte-unchanged for this whole plan (confirmed by `git status`).

### Both legs' executed value and dependency-jar-untouched SHA-256 (Task 3)

| Leg | `(Point(1,1) + Point(2,2)).x` | `derived.skipped` | `PointKt.class` SHA-256 (before == after) | `WeighingKt.class` SHA-256 (before == after) |
|---|---|---|---|---|
| 3.3.8 | `3` | `[]` | `b2249948653856b98833323ee719a1cc17f31d54898973d4d832f474e91dffc2` | `f4481d0dfa9ce3bf8d2a455f0ffbee23b577cc74869900bde1576012cea9c7cc` |
| 3.8.4 | `3` | `[]` | `b2249948653856b98833323ee719a1cc17f31d54898973d4d832f474e91dffc2` (identical to 3.3.8) | `f4481d0dfa9ce3bf8d2a455f0ffbee23b577cc74869900bde1576012cea9c7cc` (identical to 3.3.8) |

(Full 64-hex-char digests recorded verbatim in the test's own `system-out`; both legs produced
byte-identical digests to each other and to their own "before" state, confirming the fixture jar itself
is deterministic across legs and the assembler never touches it.)

## Decisions Made

See `key-decisions` in frontmatter — FIX DESIGN (b), the Pattern 2 correction, and the in-place test-5
flip.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `kettle-tasty-emitter/build.gradle.kts` needed a test-only dependency + fixture wiring to write `OperatorAliasRuntimeBackingSpecTest` as the plan specified**
- **Found during:** Task 2, before writing the test file.
- **Issue:** The plan's own Task 2 action requires driving `RuntimeBackingSpec.allFor` "from a REAL
  mapped unit ... extracted the SAME way `DerivedJarAssembler` does" — but `kettle-tasty-emitter`'s
  `build.gradle.kts` had no dependency on `kettle-mapper`/`kettle-metadata-frontend`, and no
  `extContextFixture` jar wired in, so the test as specified could not compile or run.
- **Fix:** Added `testImplementation(project(":kettle-mapper"))`,
  `testImplementation(project(":kettle-metadata-frontend"))`, and an `extContextFixture`
  resolvable/non-consumable/non-transitive configuration pointing at
  `:kettle-testkit:extContextFixtureElements`, mirroring `kettle-consumer`'s own pre-existing, identical
  wiring verbatim. `kettle-tasty-emitter`'s own MAIN source set is unaffected — this is test-scope only.
- **Files modified:** `kettle-tasty-emitter/build.gradle.kts`.
- **Verification:** `./gradlew :kettle-tasty-emitter:test --tests "...OperatorAliasRuntimeBackingSpecTest"` green; full suite re-run green.
- **Committed in:** `37e3c3c` (Task 2 commit).

---

**Total deviations:** 1 auto-fixed (Rule 3, a genuinely blocking missing dependency to write the test the plan itself specified).
**Impact on plan:** Test-scope-only build wiring; no production code or dependency direction affected. No scope creep.

## Issues Encountered

None beyond the one auto-fixed build-wiring gap above.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- CPARITY-04's operator-alias clause now has concrete, both-legs rung-3 evidence via the REAL
  `kettle-consumer` production assembler, closing the exact gap 22-01 measured and recorded — ready for
  22-07 (the phase's closing plan) to cite alongside 22-01 and 22-03 through 22-06's own evidence when
  it ticks EXTRACT-04/DJAR-04/CPARITY-04/CPARITY-05 together.
- This plan ticks NO requirement IDs (`requirements: []`, confirmed by
  `git diff --exit-code -- .planning/REQUIREMENTS.md` returning clean).
- `git status --porcelain -- 'kettle-model/src/main/*'` confirmed empty throughout every task.
  `kettle-mapper/src/main/*` and `kettle-tasty-emitter/src/main/*` WERE deliberately touched — this
  phase's one pre-blessed exception (22-CONTEXT.md/22-RESEARCH.md), never `kettle-model`.
  `OperatorAliasRuntimeBacking.kt`/`ModuleFacadeRuntimeBacking.kt` (also inside the blessed module) ended
  up byte-unchanged in practice, since design (b) needed no changes there.
- No blockers identified. 22-03 (next wave) is unblocked.

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Completed: 2026-09-05*

## Self-Check: PASSED

All 4 created/output files found on disk (ExtensionOperatorAliasMapperTest.kt,
OperatorAliasRuntimeBackingSpecTest.kt, ExtensionOperatorAliasProofTest.kt, this SUMMARY.md); all 3 task
commits (`4cf9ed4`, `37e3c3c`, `8e9914e`) found in git history.
