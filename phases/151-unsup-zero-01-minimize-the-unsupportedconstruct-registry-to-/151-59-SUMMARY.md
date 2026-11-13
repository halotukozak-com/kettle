---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 59
subsystem: mapper, emitter
tags: [suspend, value-class, box-impl, unsupported-construct]
requires: [151-49, 151-55]
provides:
  - a suspend function or member returning a value class over a reference type derives and runs on the immediate and the suspended path
affects: [151-13]
completed: 2026-11-13
---

# Phase 151 Plan 59: suspend return of a reference-underlying value class Summary

Every sub-shape is class (b) and lifted; `SUSPEND_VALUE_CLASS_COMPOUNDING` is deleted, no class (c) branch needed.
UNSUP-ZERO-01 is NOT complete and was NOT ticked in REQUIREMENTS.md (multi-plan requirement; only the phase closing
plan may complete it).

## Design

After the host call the suspend forwarder returns `COROUTINE_SUSPENDED` unchanged, returns an instance of the box
unchanged, returns `null` unchanged when the declared return is nullable, and otherwise boxes the bare value with the
value class's real static `box-impl(<root>)`. The marker (`SuspendBoxedReturn(rootUnderlying, nullableReturn)`) rides on
`SuspendClause.boxedReturn`, set by `FunctionMapping`, and becomes `RuntimeBackingSpec.BoxedReturn` on three forwarder
kinds through an additive sidecar token `boxreturn <box> <rootDescriptor> <0|1>`: facade/object suspend forwarders,
`ValueClassErasureForwarder` (class members, mangled host), `DefaultForwarder` (reduced-arity overload). One shared
emitter `SuspendRuntimeBacking.emitBoxedValueClassReturn`. No new mangling or name resolution.

## Measurements (local kotlinc 2.0.21 spike plus committed fixtures on the pinned compilers, plugin and -jar)

| Shape | kotlinc immediate result | Fixture result |
|---|---|---|
| `suspend fun userOf(String): UserId` | bare `String` | `a!` immediate, `b?` after real suspension, equal to Kotlin-direct |
| `UserId?` return | bare `String` or `null` | present `c`, absent |
| `value class MaybeRaw(String?)`, non-null return | bare `String?` (raw null is the boxed null, unambiguous as the return is non-null) | `present:d`, `present:null` |
| `MaybeRaw?` return | kotlinc itself calls `box-impl`, `null` is absent | `present:e`, `absent` (no class (c) needed) |
| nested `AccountId(UserId(String))` | bare root `String`; `box-impl(String)` of the outer class | toString equal to Kotlin |
| class member / object member | mangled host (`userOf-Ecf0uAc`), bare result | equal to Kotlin-direct, immediate and resumed |
| suspend + defaulted parameter, top-level and member | `$default` returns bare | `a!`, `a?`, `r:b!`, `r:b?`; CCE `String cannot be cast to UserId` reproduced before the DefaultForwarder change |

## Commits

- e1a652fae test (RED: 10 tests, 3 failed at the refusal)
- b30c421c8 feat (GREEN)
- 1f25515ae refactor (constant, docs row, count line, section deleted; `git grep -nw SUSPEND_VALUE_CLASS_COMPOUNDING` empty)

## Verification

- `:kettle-mapper:test` 553 tests 0 failures; `:kettle-model:test` 256, 0 failures. Parity derived from the diff (only SuspendValueClassReturnMappingTest changed, 8 to 11), NOT a base-worktree run.
- `:kettle-tasty-emitter:test` filtered (`*RuntimeBacking*`, `*Suspend*`, `*Codec*`, `*Sidecar*`, `*ValueClass*`, `*DefaultForward*`): 334 tests, 0 failures, 2 skipped (pre-existing). New SuspendBoxedReturnRuntimeBackingTest: 8 tests.
- PluginDeriveFixtureFactoryTest on the 79 suspend/coroutine fixtures (others removed from build/resources only): 79 tests, 0 failures, including six new `unsup151-59-*` and the plan 11/49/55 controls.
- ktlintCheck (root) green; compileKotlin/compileTestKotlin all modules green.

## Deviations from Plan

1. [Rule 3] Files outside files_modified: Scala3Tree.kt (SuspendBoxedReturn, SuspendClause.boxedReturn), RuntimeBackingSidecarFormat.kt, ModuleFacadeRuntimeBacking.kt, ValueClassErasureBridgeRuntimeBacking.kt, DefaultForwarderRuntimeBacking.kt. Wave 23 has only plans 23 and 59; plan 23 lists none of them. Class members and defaulted overloads use ValueClassErasureForwarder and DefaultForwarder, which returned the bare value too.
2. Nested chain fixture reads `toString` instead of `.user.raw` (pre-existing gap: `AccountId.user()` NoSuchMethodError from Scala). Fixed in the GREEN commit; RED commit still has the old form.
3. `FunctionMapping.refuseCompoundingShapes` held only this refusal; function and call removed.
4. Added `-default` fixture pair (not in plan).

## Disclosed, not fixed

- Suspend `operator fun` (plus, invoke) gets no working operator alias for any return type (measured with Int); the value-class return through an alias is unreachable and untested.
- Accessor of a value-class-typed property of a value class missing at runtime.
- Interface default/abstract suspend members and `@JvmStatic` object members returning such a value class: not measured.

## Leftover for plan 13

Registry entry gone. Remaining SUSPEND-02 text is doc-only: UNSUPPORTED_CONSTRUCTS.md "Suspend with default argument" diagnostic line, FEATURE_PARITY.md lines ~519, 562, 567 (historical measurements). The label SUSPEND-02 no longer exists in UnsupportedFeature.kt.

## Real libraries

CI-PENDING, prediction only (kotest 6, arrow-fx NonEmptyList suspend users).
