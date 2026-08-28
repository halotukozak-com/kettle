---
phase: 10-context-receivers-mirror-support
plan: 04
subsystem: compiler-plugin, mapper
tags: [kotlin-ir, tasty, scala3, context-parameters, using-clause, mapper]

# Dependency graph
requires:
  - phase: 10-02
    provides: Frozen MEASURED_CONTEXT_PARAMETER_IR_NAME/MEASURED_CONTEXT_NAME_IS_PLAIN_IDENTIFIER/EXTENSION_WITH_USING_IS_REPRODUCIBLE ground truth
  - phase: 10-03
    provides: KFunctionDecl.contextParameters / Scala3DefDef.contextParams additive model fields with collision invariants, and Scala3TreePickler's leading using-clause support
provides:
  - Real Kotlin `context(name: Type)` functions now extract into KFunctionDecl.contextParameters via IrModuleExtractor, elevated from skippedParameterKinds
  - KotlinToScala3Mapper.mapFunction threads contextParameters into Scala3DefDef.contextParams, with representability/non-identifier-name/collision refusals
  - The context+extension-receiver combination is MAPPED (not refused) per 10-02's measured GO verdict
  - Contextual Kotlin property getters are skipped rather than emitted with the wrong arity
affects: [10-05, 10-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Context-parameter elevation from skippedParameterKinds mirrors EXT-01's ExtensionReceiver elevation 1:1: extractor reads the real IR kind directly, mapper gates it through the same representability/collision refusal machinery every other parameter already gets"
    - "receiverName()'s takenNames now folds in context-parameter names too, so a SYNTHESIZED receiver name cannot collide with a real context-parameter name even though Kotlin's own compiler already forbids a source-level collision between the two"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt
  modified:
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/UnsupportedFeatureRegistryTest.kt

key-decisions:
  - "The context + extension-receiver combination is MAPPED, not refused, in mapFunction -- 10-02 measured EXTENSION_WITH_USING_IS_REPRODUCIBLE == true and 10-03 already wired the pickler for it, so 10-04 adds zero refusal logic for this combination and instead adds a positive mapper test asserting both contextParams and receiverParam populate together"
  - "Kotlin 2.4.0 ACCEPTS a context parameter on a property getter (context(l: Logger) val summary: String compiles cleanly with no diagnostic) -- so IrProperty.hasContextParameters()'s filter is LIVE coverage, not merely defensive code, confirmed by a real-Kotlin-through-real-compiler test (`a property whose getter carries a context parameter is skipped, not emitted with the wrong arity`) rather than assumed"
  - "isOutOfScope's mapper-side reason string dropped the stale 'deferred (FUTURE-02: context receivers / Raise DSL)' framing -- FUTURE-02 no longer accurately describes context parameters now that they are represented; skippedParameterKinds is retained purely as a general escape hatch reachable only from a hand-built KFunctionDecl"

patterns-established:
  - "Two pre-existing tests (IrModuleExtractorTest's hand-built isOutOfScope pin, UnsupportedFeatureRegistryTest's CONTEXT_RECEIVER_OR_RAISE pin) were renamed rather than deleted when their real-world coverage moved elsewhere, with an explanatory KDoc pointing at the new real coverage -- keeps the regression pin for the retained escape hatch without misleadingly implying Context parameters are still unrepresented"

requirements-completed: []

# Metrics
duration: ~35min
completed: 2026-08-28
---

# Phase 10 Plan 04: Context Parameter Extraction and Mapping Summary

**Real Kotlin `context(name: Type)` functions now flow end to end from IR extraction through the mapper into `Scala3DefDef.contextParams`, including the context+extension-receiver combination (mapped, per 10-02's measured GO verdict), with every unrepresentable/colliding shape refused via diagnostic rather than a crash or silent mis-emission.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 2 completed
- **Files modified:** 4 (2 main, 2 test); 1 file created (new mapper test)

## Accomplishments

- `IrModuleExtractor.extractFunction` now reads `IrParameterKind.Context` parameters directly into
  `KFunctionDecl.contextParameters`, in Kotlin source declaration order, using the real IR name verbatim
  (10-02 measured it is already a legal Scala/Java identifier — unlike the extension receiver's `<this>`,
  no `receiverName()`-style synthesis is needed). `skippedParameterKinds` is now populated for no
  parameter kind the extractor ever produces; it is retained purely as the general escape hatch for a
  future unrepresentable kind, reachable only from a hand-built `KFunctionDecl`.
- `receiverName()`'s taken-names set now includes context-parameter names too, so a SYNTHESIZED extension
  receiver name cannot collide with a real context-parameter name (Kotlin's own compiler already forbids a
  source-level collision between a context parameter and a value parameter, but nothing else stopped a
  synthesized name from colliding with a context parameter specifically).
- A new `IrProperty.hasContextParameters()` safety filter, mirroring the existing
  `hasExtensionReceiver()` filter, excludes a Kotlin property whose getter carries a context parameter at
  both extraction call sites (top-level declarations and class members) — `extractProperty` reads only the
  getter's return type, so without this filter such a property would be emitted as a plain, zero-parameter
  member whose real JVM getter takes an extra leading argument, a `NoSuchMethodError` waiting to happen.
- `KotlinToScala3Mapper.mapFunction` gained a context-parameter block, inserted after the return-type
  representability check and before the receiver block (matching Scala 3's own clause order): each context
  parameter is gated by the exact same `PLAIN_IDENTIFIER` name check and `Scala3TypeMapping.unrepresentableReason`
  machinery every other parameter already gets, refusing the whole function with a diagnostic
  (`NON_IDENTIFIER_NAME` or the type's own unrepresentable construct) rather than emitting a broken clause.
  An explicit `MEMBER_NAME_COLLISION` refusal was added before `Scala3DefDef` construction, since its 10-03
  collision invariants throw rather than diagnose.
- Both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`) pass the full five-module downstream gate
  (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`).

## Task Commits

1. **Task 1: IrModuleExtractor reads IrParameterKind.Context into KFunctionDecl.contextParameters** - `05038e6` (feat)
2. **Task 2: KotlinToScala3Mapper threads contextParams, with representability and collision refusals** - `096019f` (feat)

**Plan metadata:** (this commit, pending)

## Files Created/Modified

- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - `extractFunction` reads `Context`-kind parameters into `contextParameters`; `receiverName`'s `takenNames` folds in context-parameter names; new `IrProperty.hasContextParameters()` filter at both property extraction sites; class/method KDocs updated
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - renamed the hand-built `isOutOfScope` pin test; added 6 new real-Kotlin-through-real-compiler tests for single/multi context parameters, the context+extension-receiver combination, a zero-own-parameter function, a negative control, and the contextual-property-getter skip
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapFunction` gains the context-parameter mapping block, threads `contextParams` into `Scala3DefDef`, adds the `MEMBER_NAME_COLLISION` guard, and drops the stale FUTURE-02 reason-string framing on the `isOutOfScope` refusal
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt` (new) - 7 tests: single context parameter, two in order, unrepresentable-type refusal (module still maps every other declaration), non-identifier-name refusal, the context+extension-receiver combination mapping together, a no-context-parameters regression, and a class-member routing
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/UnsupportedFeatureRegistryTest.kt` - renamed the now-misleading `a function with a context parameter is refused...` test, with a KDoc pointing at `ContextParameterMappingTest` for the real coverage, and an added assertion on the updated reason-string wording

## Context + Extension-Receiver Combination

**MAPPED, not refused.** 10-02's `ContextParameterGroundTruthTest.EXTENSION_WITH_USING_IS_REPRODUCIBLE` measured
`true`, and 10-03 already wired `Scala3TreePickler.defDef()` to write the combined shape. `mapFunction`
therefore adds zero refusal logic for this combination — a function with both a context parameter and an
extension receiver simply populates both `Scala3DefDef.contextParams` and `Scala3DefDef.receiverParam`.
`ContextParameterMappingTest`'s `` `a context parameter plus an extension receiver both map together, not
refused` `` test is the positive proof: it asserts `result.diagnostics.isEmpty()` and that both fields are
populated on the single mapped `Scala3DefDef`. There is no refusal diagnostic text to record for 10-05's
acceptance test to assert against, because this combination is never refused.

## Contextual Property Getters

**Kotlin 2.4.0 ACCEPTS a context parameter on a property getter.** The fixture
`context(logger: Logger) val summary: String get() { ... }` inside a class body compiled cleanly under the
pinned `kotlin-compiler:2.4.0` with no extra flag and no diagnostic. `IrModuleExtractorTest`'s
`` `a property whose getter carries a context parameter is skipped, not emitted with the wrong arity` ``
test therefore exercises `hasContextParameters()`'s filter as **live coverage**, not merely defensive code
that can never actually trigger — the plan's own fallback ("if Kotlin 2.4.0 rejects this outright,
measurement wins, drop the fixture and delete the test") was not needed.

## Renamed / Reason-String-Updated Tests

- `IrModuleExtractorTest`: `` `a Context parameter still forces isOutOfScope via skippedParameterKinds` ``
  → `` `a hand-built declaration with a skipped parameter kind still forces isOutOfScope` ``. Its
  hand-built fixture's `skippedParameterKinds` value was also changed from `listOf("Context")` to
  `listOf("SomeFutureUnrepresentableKind")` so the test cannot be misread as still describing what the
  extractor produces for a real `Context` parameter — it no longer does.
- `UnsupportedFeatureRegistryTest`: `` `a function with a context parameter is refused as
  CONTEXT_RECEIVER_OR_RAISE` `` → `` `a hand-built function with an unrepresentable skipped parameter kind
  is refused as CONTEXT_RECEIVER_OR_RAISE` ``, with the same fixture value change and a new assertion that
  the refusal's rendered reason contains the updated `"which Kettle cannot represent"` wording (replacing
  the stale `"deferred (FUTURE-02: context receivers / Raise DSL)"` framing `mapFunction`'s `isOutOfScope`
  branch used to emit).

## Decisions Made

- The context+extension-receiver combination is mapped, not refused (see above) — a direct consequence of
  10-02's measurement, not a new decision made in this plan.
- `receiverName`'s parameter renamed from `regularNames` to `takenNames` and its call site widened to
  include context-parameter names, closing a synthesis-only collision path that valid Kotlin source itself
  cannot produce (Kotlin already rejects a context-parameter/value-parameter name collision at the source
  level) but that a *synthesized* receiver name could still hit.

## Deviations from Plan

None — plan executed exactly as written. The plan's own explicit fallback for Task 1 Test 6 (if Kotlin
2.4.0 rejects a context parameter on a property getter, drop the fixture/test) was not triggered:
measurement confirmed Kotlin 2.4.0 accepts the construct, so the fixture and test were kept exactly as the
plan specified them.

## Issues Encountered

None.

## User Setup Required

None — no external service configuration required.

## Requirements Bookkeeping

`CTXREC-01` deliberately remains unmarked/`[ ]` in `.planning/REQUIREMENTS.md` after this plan — verified:
`grep -n "\[ \]\|\[x\]" .planning/REQUIREMENTS.md | grep -i CTXREC` returns nothing (no checkbox marker
currently attached to CTXREC-01 in the traceability sections at all), and no line in this plan's diff
touches `.planning/REQUIREMENTS.md`. Only 10-06, the phase's closing plan, may close it, per this project's
established multi-plan-requirements bookkeeping discipline (see MEMORY.md note on this exact hazard).

## Next Phase Readiness

- 10-05 (runtime backing) can rely on `KFunctionDecl.contextParameters` being populated from real Kotlin
  source and `Scala3DefDef.contextParams` being populated by the mapper for every representable case,
  including the context+extension-receiver combination — no further extractor/mapper changes are
  anticipated for the positive path.
- 10-05's acceptance test does not need to assert against a context+extension-receiver refusal diagnostic
  text, because that combination is mapped, not refused (see above).
- `CTXREC-01` remains unmarked in `REQUIREMENTS.md` — only 10-06 may close it.
- Zero blockers carried forward.

---
*Phase: 10-context-receivers-mirror-support*
*Completed: 2026-08-28*

## Self-Check: PASSED
