---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 22
subsystem: mapper
tags: [sealed, non-public-child, SEALED_HIERARCHY_NOT_EMITTABLE, private-class, companion-hosting]
requires:
  - phase: 151
    provides: companion hosting of nested declarations (plans 19 and 21), SPIKE-C sealed verdicts
provides:
  - a sealed type with a non-public class or interface implementor stays sealed, the hidden implementor hosted as a private class in the companion
  - Scala3ClassDef.isPrivate and the PRIVATE LOCAL class flags in the pickler
affects: [151-23 closing plan (SEALED_HIERARCHY_NOT_EMITTABLE retained for object/enum/sealed hidden children and the PermittedSubclasses disagreement)]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SealedHiddenChildMappingTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-22-*/ (15 folders)
completed: 2026-11-12
---

# Phase 151 Plan 22: Non-public sealed child lift Summary

A Kotlin sealed interface or class whose implementor is `internal` or `private` (top-level or nested) now keeps `sealed`. The hidden implementor is emitted as a private, member-less class in the sealed type's companion and listed in the `@Child` annotations, so a Scala client matching only the visible children gets scalac's own exhaustivity warning, and naming the hidden class is a compile error.

## Design as built (deviation from the plan text: no JVM facade class)

The plan describes a private nested class "plus a facade added to `PermittedSubclasses`". The hidden class is TASTY-only: it exists so the Scala compiler counts the hidden case, and no client can name or construct it, so it needs no JVM class. For a top-level Kotlin child the real JVM class is `kettle/sample/Hidden`, which Kettle never touches; the hosted TASTY class is `Shape.Hidden` (owner `Shape$`). For a private nested child the real class `Tree$Hidden` exists and the TASTY name matches it. Consequently `ClassFileEditor.addPermittedSubclass` is not used: Kettle writes no class that extends the Kotlin sealed parent, so the parent's `PermittedSubclasses` stays exactly what kotlinc wrote. The end-to-end fixtures (both modes) compile and run a Scala match against real hidden instances, which is the evidence the design holds.

- Model: `Scala3ClassDef.isPrivate` (requires an owner).
- Pickler: `PRIVATE`, `LOCAL` after the other class flags, exactly the flag set scalac writes for `private class Priv` in an object (dumped from scalac 3.9.0 `-print-tasty`).
- Mapper: `hostHiddenChildren` (NestedClassRouting.kt) finds non-public children (`hiddenChildDecl`), `mapHiddenSealedChild` (ClassDefMapping.kt) maps one to the member-less private class (type parameters, super class, super interfaces kept; members and constructor dropped), and `computeSealedAnnotations` treats a hosted child as emittable and rewrites its `@Child` argument to the owner-qualified name. The PermittedSubclasses disagreement check still runs over the unmodified Kotlin names.

## Per-shape final class

| Shape | Final | Evidence |
|---|---|---|
| non-public top-level class or interface child (`internal`/`private`), incl. generic and sealed-class parent | lifted | fixtures `unsup151-22-hidden-child-run`, `-private-run`, `-sealed-class-run` (+ `-jar`), mapper tests |
| non-public nested class child (`private` in the sealed parent's body) | lifted | `unsup151-22-nested-private-child-run` (+ `-jar`), `-compile-error` (moved from the pre-existing refusal fixture), mapper test |
| `PermittedSubclasses` versus `@Metadata` disagreement | (c) retained, defensive | mapper control `a metadata versus PermittedSubclasses disagreement still refuses with a hidden child present`; existing `PermittedSubclassesDisagreementTest` and `PermittedSubclassesPrecedenceTest` unchanged and green. SPIKE-C: kotlinc never produces the disagreement, only ASM-patched jars do. CI-confirm for a no-refusal row on a private child is covered by the new `-run` fixtures asserting `no-kettle-warnings` |
| non-public `object` / `data object` child | UNLIFTED, class (b) | see "Left unlifted" |
| non-public `enum class` child | UNLIFTED | see "Left unlifted" |
| non-public child that is itself `sealed`, `inner` or a value class | UNLIFTED | see "Left unlifted" |

## Left unlifted (RULES section 6: reported, not retained as (c))

All of these keep today's behaviour (the parent is emitted open with the SEALED_HIERARCHY_NOT_EMITTABLE refusal); each is a (b) candidate, none has a (c) proof:

1. **Non-public object child** (`internal object X : Sealed`, the shape that kotlinx-io `FileSystem`/okio-style hierarchies are likely to use). Liftable the same way (private nested object in the companion, term-shaped `@Child`), but it needs a private flag on `Scala3ObjectDef` with the module-class PRIVATE flags, and the runtime-backing walk must not emit a `ModuleFacade` spec for a hosted object whose JVM class (`Shape$X`) does not exist for a top-level Kotlin object. Control fixture `unsup151-22-control-hidden-object-child` pins the current refusal. The orchestrator should insert a lift plan for it before 151-23 closes.
2. **Non-public enum class child.** Needs enum-root hosting without a real nested class; unmeasured.
3. **Non-public child that is itself sealed** (an internal intermediate node with its own children). Needs recursive hosting of the intermediate node's hidden subtree; mapper control test pins the refusal.
4. Non-public inner class and value class: not meaningful implementors of a public sealed type in practice (inner is rejected by kotlinc for a sealed parent's direct subclass; a value class cannot extend a sealed class and as an interface implementor is covered by plan 151-15's value-class lane); left as refusals.
5. A hidden child whose bare name equals another nested declaration of the parent, or whose supertype or type parameter is unrepresentable: stays refused with the existing text (no silent change).

## TDD evidence

RED (worktree at master 1d239ac7, no main change; logs `p151-22-red-mapper.log`, `p151-22-red-fixtures.log`):
- mapper: 5 of the 11 new tests failed on the refusal, e.g. `its subclass kettle.sample.Hidden cannot itself be mapped to Scala 3 (kettle.sample.Hidden is not public)` for the PermittedSubclasses-control test, and the other four on `List should be empty but has 1 elements` over `result.unsupported` (the SEALED_HIERARCHY_NOT_EMITTABLE refusal). The six controls and the no-extra-unit test passed on RED.
- fixtures: the 12 lift fixtures failed on the refusal (`expected no Kettle warnings; got: [... its subclass kettle.sample.Hidden cannot itself be mapped to Scala 3 (kettle.sample.Hidden is not public) ...]` in plugin mode). Two RED failures were fixture mistakes and were corrected before GREEN (the control's `expected.warnings` text, and `no-kettle-warnings` which derived-jar mode does not expose); the jar-mode twins therefore went RED on that harness message rather than the refusal, and their GREEN pass is the evidence.

GREEN: targeted mapper tests, then the full 15 fixture folders through `PluginDeriveFixtureFactoryTest` (scoped worktree holding only the `unsup151-22-*` folders), all pass (log `p151-22-fixtures-final.log`). The partial-match fixture's compiler output reads `It would fail on pattern case: _: kettle.sample.Shape.Hidden`; the naming fixtures read `... cannot be accessed as a member of kettle.sample.Shape.type`.

## Tests added or changed

- Fixtures (`unsup151-22-*`, plugin and derived-jar twins unless noted): `hidden-child-run` (internal class, `circle,other`), `hidden-child-private-run` (private top-level class), `hidden-child-sealed-class-run` (sealed class with a generic internal subclass, `num3,other`), `hidden-child-partial-match` (compile-error: `match may not be exhaustive`), `hidden-child-named-by-client` (compile-error: `cannot be accessed`), `nested-private-child-run` (private nested class, `leaf,other`), `nested-private-child-compile-error` (plugin mode only; `git mv` of the pre-existing `sealed-a-hierarchy-with-a-nested-subclass-is-emitted` with its `expected.warnings` removed, flipped from "Tree is not a member" to "cannot be accessed"), negative control `control-hidden-object-child` (still refuses, `expected.warnings` pins the refusal).
- Mapper: new `SealedHiddenChildMappingTest` (11 tests: internal and private top-level class, private nested class, generic child, only-one-unit, privacy flag, and the controls: object child, sealed child, unrepresentable supertype, PermittedSubclasses disagreement, absent child).
- Model: `Scala3TreeTest` (2 tests: private requires an owner; valid private class).
- Emitter: `Scala3TreePicklerTest` (1 test: a private nested class pickles `PRIVATE`, `LOCAL`).
- `SealedRefusalTest` was not changed: it exercises a missing jar entry, not a non-public child, and has no non-public-child assertion to flip; the real end-to-end proof is the fixture set.

## Parity (measured, per module, same filters before and after)

| Module | Base 1d239ac7 | After (same base) | Final tree 2da53a48 |
|---|---|---|---|
| kettle-mapper (full) | 477 tests, 0 failures, 0 errors, 0 skipped | 488 (+11 new class `SealedHiddenChildMappingTest`), 0/0/0 | 490, 0/0/0 |
| kettle-model (full) | 244, 0/0/0 | 246 (+2 new), 0/0/0 | 246, 0/0/0 |
| kettle-tasty-emitter (`*Scala3TreePicklerTest*`, `*SealedGroundTruthTest*`) | 68, 0/0/0 | 69 (+1 new), 0/0/0 | 69, 0/0/0 |
| kettle-consumer (`*SealedRefusalTest*`, `*PermittedSubclasses*`) | 8, 0/0/0 | 8, 0/0/0 | not re-run |

`test-counts.py compare` printed no per-case difference other than the added cases. `kettle-compiler-plugin`, `kettle-consumer` and `kettle-testkit` test sources compile (`compileTestKotlin` BUILD SUCCESSFUL). The 2da53a48 column is the same patch applied to current master before commit.

## Real-library evidence

CI-PENDING (heavy consumer proofs need Maven Central and a cleared consumer cache; confirmed in CI by the orchestrator). Predictions, not measurements:
- kotlinx-io: `Sink` and `Source` (impl classes `RealSink`/`RealSource`) should drop out of SEALED_HIERARCHY_NOT_EMITTABLE; `FileSystem` only if its non-public implementor is a class, not an `object` (see "Left unlifted" item 1).
- okio and exposed-core `ForUpdateOption`: same condition per hidden-child kind.
- sqldelight `QueryResult`: its remaining refusal is probably caused by the generic `@JvmInline value class Value` child (pinned in `SqldelightRuntimeRealLibraryConsumerProofTest`), not by a non-public child; if so it stays and that pinned assertion stays valid. The CI run decides.
- `DataObjectFixtureTest`, `Http4kConsumerProofTest` assertions about sealed refusals stay valid as written (they assert absence/presence for shapes this plan does not touch).
CI confirmation (RULES section 5): the 15 fixture folders are the committed CI-confirm rows for the SPIKE-C facts about private children (E029 text, E173-class access error, scalac-written `PRIVATE LOCAL`); they run on the pinned compilers in CI.

## What still fails after this lands

- Non-public object, enum, sealed-intermediate children: sealed hierarchy emitted open with the existing refusal (see above). SEALED_HIERARCHY_NOT_EMITTABLE therefore cannot be retired by plan 23 until the object lift exists.
- The PermittedSubclasses disagreement refusal stays by design.
- A hidden class appears to Scala as a member-less private class: a client in the same module cannot use hidden members (they were never public).
- A sealed intermediate node (hosted through `mapHostedClass`) does not host its own hidden children.

## Deviations from Plan

- [Design] The hidden child is TASTY-only; no facade class and no `PermittedSubclasses` patch (see "Design as built"). The plan's key link `ClassFileEditor.addPermittedSubclass` is not used.
- `kettle-consumer/.../SealedRefusalTest.kt` unchanged (no non-public-child assertion exists there to flip).
- `Scala3ClassDef.isPrivate`, a model field, and a pickler flag were required although the plan listed only the mapper and pickler.
- RED and GREEN are one commit (the invoking instructions require a single commit); RED evidence is above.
- `kettle-model` and the test-only files `Scala3TreeTest.kt`, `Scala3TreePicklerTest.kt` were edited outside `files_modified`; checked against concurrent plans 151-18 and 151-43: no overlap.

## Self-Check

Files and fixture folders listed above exist in the commit; the commit hash is in the hand-back.
