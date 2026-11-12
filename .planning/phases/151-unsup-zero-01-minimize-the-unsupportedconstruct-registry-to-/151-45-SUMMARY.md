---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 45
subsystem: mapper
tags: [sealed, non-public-child, object, enum, sealed-node, companion-hosting, SEALED_HIERARCHY_NOT_EMITTABLE]
requires:
  - phase: 151
    provides: plan 22 private-class hosting of hidden sealed children, plan 19 enum hosting, plan 46 nested hosting
provides:
  - a sealed type whose non-public implementor is an object, data object, enum class or sealed class/interface stays sealed
  - Scala3ObjectDef.isPrivate and the PRIVATE OBJECT LOCAL module flags in the pickler
affects: [151-23 closing plan (SEALED_HIERARCHY_NOT_EMITTABLE now retained only for the PermittedSubclasses disagreement and unrepresentable supertypes or type parameters)]
key-files:
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SealedHiddenChildMappingTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-45-*/ (18 folders, 9 shapes x plugin and -jar twin)
completed: 2026-11-12
---

# Phase 151 Plan 45: Hidden object, enum and sealed-node children Summary

A Kotlin sealed type whose implementor is a non-public `object`, `data object`, `enum class`, or `sealed class`/`interface` now keeps `sealed`. Each hidden child is emitted as a private, member-less declaration in the sealed type's companion and listed in the parent's `@Child` annotations; a client matching only the visible children gets scalac's own exhaustivity warning, and naming a hidden child is a compile error.

## Design as built

- Model: `Scala3ObjectDef.isPrivate` (default false). Objects carry no owner field, so the "private needs an owner" invariant is enforced where the owner is known: the pickler rejects a private top-level object; the model rejects a private synthetic facade.
- Pickler: a private member object writes `PRIVATE OBJECT LOCAL` on both its `VALDEF` and its module-class `TYPEDEF` (flag set taken from a scalac 3.9.0 `-print-tasty` dump of `object Shape { private object P extends Shape }`; both nodes read `PRIVATE, OBJECT, LOCAL`; the private class `C` in the same dump reads `PRIVATE, LOCAL` after the class flags, as plan 22 recorded). Also threaded the owning reference into `nestedObjectMembersFunction`, so a standalone object nested in a nested companion (needed for an object child of a hosted sealed node) is qualified by its real owner chain instead of a flat `pkg.Name`.
- Mapper (`NestedClassRouting.hostHiddenChildren`, generalised from class to every kind): object and data object -> `Scala3ObjectDef(private)` with a term-shaped `@Child` (`TermOwnerArg`); enum -> the enum root and its companion mapped from a member-less copy of the declaration (so nothing a client cannot name is mapped or refused) and both marked private; sealed node -> a private sealed class (`mapHiddenSealedChild` now keeps `sealed` and its `@Child` list) plus a private companion that hosts the node's own hidden children one level deeper through the same function, with `ParentRewrite` pointing each child's parent at the hosted node instead of the never-emitted top-level Kotlin class. Hosted children of a node are always rewritten to their full hosted path (`Shape.Mid.SubA`), so the `@Child` argument qualifies through the whole owner chain. A hidden node whose own children cannot all be hosted is not hosted (parent stays refused).
- Emitter backing (`RuntimeBackingSpecBuilders`): neither spec walk writes a spec for a private nested class or object, or for anything hosted beneath one. Deviation from the plan text, which kept the facade wiring for a private nested object whose `Outer$Hidden` class exists: no client can name or reach the hosted object, so there is nothing to back, and not touching the Kotlin-compiled class is strictly safer. The disagreement check keeps running over the unmodified Kotlin names; the parent's `PermittedSubclasses` is untouched.

## Per-shape final class

| Shape | Final | Evidence |
|---|---|---|
| non-public top-level `object` child (sealed interface and sealed class parent) | lifted (b) | fixtures `unsup151-45-hidden-object-child-run`, `-hidden-data-object-run`, `-hidden-object-partial-match`, `-hidden-object-named-by-client` (each plus `-jar`); mapper tests |
| non-public `data object` child | lifted (b) | `unsup151-45-hidden-data-object-run` (+jar); mapper test |
| `private object` nested in the sealed parent | lifted (b) | `unsup151-45-nested-private-object-run` (+jar); mapper test |
| non-public `enum class` child | lifted (b) | `unsup151-45-hidden-enum-run`, `-hidden-enum-partial-match` (+jar); mapper test |
| non-public child that is itself `sealed` (with its own hidden subtree) | lifted (b) | `unsup151-45-hidden-sealed-node-run`, `-hidden-sealed-node-partial-match` (+jar); mapper test |
| `PermittedSubclasses` versus `@Metadata` disagreement | (c) retained | mapper control `a metadata versus PermittedSubclasses disagreement still refuses with a hidden child present` (plan 22) unchanged and green; CI-confirm is the plan 22 / SPIKE-C measurement, not re-measured here |
| hidden child with an unrepresentable supertype or type parameter | (c) retained | controls `a hidden child with an unrepresentable supertype keeps the refusal` (class), `a hidden object child with an unrepresentable supertype keeps the refusal`, `a hidden sealed child whose own child is unrepresentable keeps the refusal` |

## TDD evidence

RED (worktree at master 45d8f7af, model field added so the tests compile; log `p151-45-red.log`): 5 of the 16 `SealedHiddenChildMappingTest` tests failed, all on `List should be empty but has 1 elements, first being: UnsupportedFeature` over `result.unsupported`, i.e. the SEALED_HIERARCHY_NOT_EMITTABLE refusal (object, data object, nested private object, enum, sealed node). The controls passed on RED. GREEN: all 16 pass.

Fixtures: the plan-22 object control (`unsup151-22-control-hidden-object-child` and `-jar`) was flipped by `git mv` into `unsup151-45-hidden-object-child-run` and `-jar` with `expected.warnings` removed. RED and GREEN are one commit (invoking instructions), so the fixture RED run was not committed separately; the fixtures' RED state is the pre-change refusal text carried by the removed `expected.warnings`.

GREEN fixtures: a scoped worktree holding only the 18 `unsup151-45-*` folders ran through `PluginDeriveFixtureFactoryTest` (kettle-compiler-plugin, offline, force36): 18 tests, 0 failures, 0 skipped (log `p151-45-fx1.log`). This includes real runs of the derived output against hidden instances (internal object, data object, private nested object, enum constant, sealed-node leaf), and the compile-error fixtures reading `match may not be exhaustive` and `cannot be accessed`. `expected.check` values (`circle,other`, `leaf,other`) are hand-derived from the Kotlin semantics, not from a separate Kotlin-direct run; the fixture runner compares them against the JVM run of the derived output.

## Parity (measured, same filters before and after, base worktree at 45d8f7af)

| Module | Base | After | `test-counts.py compare` |
|---|---|---|---|
| kettle-model (full) | 246, 0/0/0 | 247, 0/0/0 | only-after: `Scala3TreeTest#the synthetic file facade cannot be private` |
| kettle-mapper (full) | 504, 0/0/0 | 509, 0/0/0 | only-after: 7 new `SealedHiddenChildMappingTest` cases; only-before: the two controls `a hidden object child keeps the refusal` and `a hidden child that is itself sealed keeps the refusal`, flipped to positive tests as the plan prescribes |
| kettle-tasty-emitter (`*Scala3TreePicklerTest*`, `*SealedGroundTruthTest*`) | 69, 0/0/0 | 71, 0/0/0 | only-after: 2 new pickler tests (`a private nested object pickles PRIVATE OBJECT LOCAL ...`, `a private object that is not a member of an owner is rejected`) |

The compare tool exits 1 in each module only because of the added cases (and the two flipped controls); no other per-case difference. `kettle-consumer`, `kettle-testkit` and `kettle-compiler-plugin` test sources compile offline (`p151-45-compile.log`).

## Tests added or changed

- Mapper (`SealedHiddenChildMappingTest`): object, data object, private nested object, enum, sealed node (positive); object with unrepresentable supertype, sealed node with an unhostable child (controls); the two flipped controls removed.
- Model: `Scala3TreeTest` (private synthetic object rejected). Emitter: `Scala3TreePicklerTest` (flags; top-level private object rejected).
- Fixtures: see the table above (18 folders).

## Real-library evidence

CI-PENDING (GitHub Actions is blocked by a billing limit; heavy consumer proofs also need a cleared consumer cache). Predictions only: kotlinx-io `FileSystem`, okio and exposed-core `ForUpdateOption` leave SEALED_HIERARCHY_NOT_EMITTABLE; no other category should move. The 18 fixture folders are the CI-confirm rows (RULES section 5) and ran green locally on the local toolchain; the CI run on the pinned compilers resolves them.

## Enum-entry audit

`git grep -nw SEALED_HIERARCHY_NOT_EMITTABLE -- '*/src/main/*'` still shows `UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE` raised in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` (the disagreement and unrepresentable-child raise, still reachable) plus the definition in `UnsupportedFeature.kt`. Nothing deleted from the registry.

## What still fails after this lands

- The `PermittedSubclasses` versus `@Metadata` disagreement (only reachable through ASM-patched jars) and any hidden child with an unrepresentable supertype or type parameter: sealed type emitted open with the refusal.
- A hidden sealed node with a child that is not hosted (name collision with another nested declaration, or an unhostable grandchild): parent stays refused.
- A hidden enum or node is Scala-view only; its members are not mapped (never nameable by a client).
- Non-public `inner` or value-class implementors (plan 22 item 4): unchanged refusals.
- An object child of a hidden sealed node is hosted but not covered by a run fixture (class children are).

## Deviations from Plan

- [File lock] `RuntimeBackingSpecBuilders.kt` is outside `files_modified` (the plan named `Scala3TastyEmitter.kt`, which does not contain the spec walk); no plan of wave 11 lists it (plans 28, 45, 48 only), so it was edited.
- [Design] Private nested objects with a real Kotlin class are skipped by the backing walk too (see Design as built), not given a facade as the plan text says.
- [Design] `Scala3ObjectDef.isPrivate` has no owner invariant in the model (objects carry no owner); enforced in the pickler instead.
- [Scope] The pickler owner threading (`nestedObjectMembersFunction`) was needed for object children of hosted sealed nodes.
- RED and GREEN are one commit (invoking instructions).
- `kettle-model` and the two test-only files `Scala3TreeTest.kt`, `Scala3TreePicklerTest.kt` were edited as in plan 22.

## Self-Check

Files and fixture folders listed above exist in the commit; the commit hash is in the hand-back.
