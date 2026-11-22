# Phase 212: Sealed Child Declared Inside Another Class - Context

**Gathered:** 2026-11-15 (draft); measured and re-planned 2026-11-22 (planning only; nothing executed)
**Requirements:** ARROW-08
**Depends on:** Phase 206 (done). The roadmap names plans 151-22 and 151-45 as the closest; this phase's measurement shows they do NOT cover the census shape (see "What the measurement says" 2).

## Goal

`arrow.core.raise.RaiseAccumulate.Value` (children `RaiseAccumulate.Error` and `RaiseAccumulate.Ok`) is emitted as a real sealed type, so Scala 3 exhaustiveness applies; the same for the other four census declarations of the same shape.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census (`~/gsd-dashboard/arrow-failures.json`) is the ratchet source.
- Existing Phase 151 plans are referenced, never copied or edited.
- Intended negatives need the user's approval entry by entry (see "Decisions needed" below: none is requested for the census surface; two are proposed for shapes the census does not contain).
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## What the measurement says (census 2026-11-22 10:36, `origin/main` 35f4d7ae2, file `arrow-failures-207-05.json`)

1. Cause `sealed-child` (title "Sealed z dzieckiem zadeklarowanym wewnatrz innej klasy"): 6 rows, 5 distinct declarations. Every row is a diagnostic of kind `SEALED_HIERARCHY_NOT_EMITTABLE` with the text "its subclass(es) ... are declared inside another class body, which Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3 exhaustiveness checking will not apply to it". It is a degradation, not a failure: the parent and the children are emitted, only `sealed` and the `@Child` annotations are dropped.

   | Lane | Sealed type (jar class) | Kotlin shape | Children (jar classes) |
   |---|---|---|---|
   | consumer-arrow-core (1) and plugin-source (1, same declaration) | `RaiseAccumulate$Value<out A>` (public sealed class nested in the generic class `RaiseAccumulate<Error>`) | sealed class nested in a class, children are SIBLINGS in the same outer | `RaiseAccumulate$Error` (internal, `@PublishedApi`, primary ctor `() -> Nothing`), `RaiseAccumulate$Ok<out A>` (internal, `@PublishedApi`) |
   | consumer-arrow-optics-ksp-plugin (1) | `Target$TargetWithFoci` (sealed, private ctor, itself a child of the sealed top-level `Target`) | nested sealed NODE, children are siblings in `Target` | `Target$DataClassDsl`, `$Iso`, `$Lens`, `$Prism`, `$SealedClassDsl`, `$ValueClassDsl` (6, public data classes with `List<Focus>`) |
   | consumer-arrow-resilience (3) | `CircuitBreaker$State` | sealed class nested in a class, children nested in the sealed class ITSELF | `$State$Closed`, `$HalfOpen`, `$Open` |
   | | `CircuitBreaker$OpeningStrategy` | same | `$OpeningStrategy$Count`, `$SlidingWindow` (each with a `Companion`) |
   | | `Schedule$Decision<Input, Output>` | sealed INTERFACE nested in a class, generic, children nested in it | `$Decision$Continue`, `$Decision$Done` (data classes, `Continue` has a private ctor and a `kotlin.time.Duration` property) |

   Jar facts (javap, 2.3.0): none of the five carries a `PermittedSubclasses` attribute (Kotlin 2.x emits JVM 8 bytecode), so the metadata-versus-bytecode disagreement refusal does not apply. All children are JVM-public; the two `RaiseAccumulate` children are Kotlin `internal`, which `isJvmPubliclyVisible()` already admits for classes.

2. The cause is NOT "a child declared inside another class" in the sense the roadmap gives (a child nested in a class that is unrelated to the sealed parent). In all 5 declarations the SEALED TYPE ITSELF is a hosted nested class (it is mapped by `mapHostedClass`), never a top-level class. Plans 151-22 and 151-45 host non-public children of a TOP-LEVEL sealed class (`hostHiddenChildren`, reached only from `buildCompanionObjectDef`); they never run for a hosted sealed class, and none of the 6 rows has a non-public child. The roadmap line "reuse 151-22/45 where they apply" therefore applies only to the hosting primitives (`mapHiddenSealedNode`, `ParentRewrite`), not to a plan.
   The shape "top-level sealed parent, child nested in an unrelated class" occurs 0 times in the Arrow census (0 of 6 rows).

3. Refusal site and message (read on `origin/main` 89a371a63):
   - `kettle-mapper/.../NestedClassRouting.kt` `KClassDecl.mapHostedClass` (line 213): `mapClassDef(pkg, owner = ownerRef)` is called with the DEFAULT `childIsEmittable = { it.isTopLevel }` (`ClassDefMapping.kt` line 41). A nested child has `isTopLevel == false` (`IrModuleExtractor.toKSealedSubclass`: `subclass.parent is IrFile`; `MetadataClassExtractor.toKSealedSubclass`: `AsmClassFacts.nestingOf(it) == null`), so EVERY hosted sealed class with at least one nested child is refused, whatever the children are.
   - `ClassDefMapping.kt` line 115 calls `computeSealedAnnotations`; `ClassDefMappingSealed.kt` line 39 raises `mapper.refuse(UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE, "sealed class"|"sealed interface", fullName, reason)`; the reason text comes from `SealedHierarchySynthesis.unrepresentableReason` (the `notEmittable.isNotEmpty()` branch, line 106) and lists the children for which the predicate returned false.
   - For a TOP-LEVEL class the predicate is the one in `buildCompanionObjectDef` (line 505): a child is emittable when top-level, or when its dotted name starts with `"<own simpleName>."` and its bare name is in the companion's `nestedClasses` or `nestedObjects`. That predicate cannot express either census family: the child's path prefix is the OUTER's path (siblings, family A) or the hosted node's FULL path (`CircuitBreaker.State.`, family B), and for a hosted class the children are mapped AFTER the class (`mapHostedClass` maps `classDef` first, then `emittableNestedDecls()`), so there is nothing to look at yet.

4. What the Scala 3 side has to express (nothing new in the model, a different order and path in the mapper):
   ```scala
   object RaiseAccumulate:
     sealed abstract class Value[+A] { def value: A }
     final class Error extends Value[Nothing]
     final class Ok[+A](val value: A) extends Value[A]
   ```
   TASTY: the hosted class already exists as a `TYPEDEF` inside the companion module class; sealing adds the `SEALED` flag and one `@scala.annotation.internal.Child[T]` per child on that `TYPEDEF`, where `T` is `Scala3TypeRef` built by `Scala3TypeMapping.ownerQualified(pkg, "RaiseAccumulate.Error")` (owner chain, pickled through the existing `ref.owner != null` branch of `Scala3TreePickler.typeRef`). A hosted object child uses `TermOwnerArg`. Scala requires the children of a sealed class to be in the same compilation unit when typing SOURCE, but scalac does not re-check it when the `@Child` list is read from TASTY; here parent and children are in one unit anyway (same outer companion). The Scala 3 side needs no new construct; the unmeasured part is only `@Child` with an owner chain of depth 2 (family B, `CircuitBreaker.State.Closed`) and a hosted sealed NODE that is itself a `@Child` of its sealed parent (`Target.TargetWithFoci`). Plan 01 measures both with hand-written Scala 3 and a real scalac run before any production edit.

5. What stays true after the fix (non-goals, kept refusals): a sealed type whose children cannot be hosted still ships open (the same graceful degrade as today); `PermittedSubclasses` disagreement refusal unchanged; non-public (`private`/`protected`) children of a HOSTED sealed class stay refused (0 census rows); the "child nested in an unrelated class" shape stays refused (0 census rows) unless the user decides otherwise (decision D-1).

## Plan list (sized by the measurement; one pull request per code plan)

| Plan | Wave | What | PR | Needs user decision |
|---|---|---|---|---|
| 212-01 | 1 | Measurement: mapper dump of the 5 declarations on `origin/main`, handwritten Scala 3 TASTY probe, child-mapping check, design choice | none (files in the phase dir) | no |
| 212-02 | 2 | Hosted sealed class whose children are nested in itself (family B: State, OpeningStrategy, Decision); mapper reorder + full-path predicate | yes | no |
| 212-03 | 3 | Hosted sealed class whose children are siblings in the same outer, including a sealed node that is itself a child (family A: Value, TargetWithFoci) | yes | no |
| 212-04 | 4 | Closure: real-jar smoke fixture over the Arrow shapes, docs, baseline ratchet, census re-measurement | yes | no |
| 212-05 | conditional | Child nested in an UNRELATED class (and hidden children of a hosted sealed class): default is NOT planned | only if D-1 is answered "yes" | YES (D-1, D-2) |

## Decisions needed from the user (each with a recommended default)

- **D-1 (applies to 212-05): the shape "top-level sealed parent, child nested in an unrelated class".** It occurs 0 times in the Arrow census, so it is not needed for ARROW-08. Option "mechanism": generalize the predicate to a module-wide registry of hosted nested paths and map units so that the child's unit is mapped first (cross-unit ordering; needs a TASTY probe for a `@Child` that points into another unit). Option "intended negative": keep the refusal, document it with the exact text in `unsupported-constructs.md`. Recommended default: intended negative (documented, pinned by the existing mapper test), because no real library needs it and the cross-unit ordering is a new mapper invariant. Needs the user's entry-by-entry approval as an intended negative; until then 212-05 is not written and 212-04 lists the shape under "deferred".
- **D-2 (applies to 212-05): non-public children of a hosted sealed class** (a `private class X : Sealed()` nested in an outer). 0 census rows. Recommended default: intended negative, same reasoning; the top-level analogue is already solved by 151-22/45 and could be extended later with the same `hostHiddenChildren` machinery.
- **D-3 (informational, no action unless measurement says so): children that do not map.** If plan 01 shows that a census child itself fails to map (for example `RaiseAccumulate.Error` with its `() -> Nothing` primary constructor parameter, or the `Duration` property of `Schedule.Decision.Continue`), the parent stays open by the existing graceful rule and the row stays in the census under a new, named cause. Recommended default: do not widen this phase; record the child cause in 212-01 and let Phase 214 (new causes) or a later plan own it. The phase success criterion 1 (cause `sealed-child` is 0) can still be met because the cause is renamed, but the user should know that "Value is sealed" depends on its two children mapping.

No decision is needed to start 212-01..04; they are all mechanisms, none is an intended negative.

## Open

The depth-2 `@Child` pickling and the sealed-node-as-child shape are unmeasured (212-01). Whether the real `RaiseAccumulate.Error` and the ksp-plugin children map without a diagnostic of their own is unmeasured (212-01 reads the mapper dump; the census rows for those classes do not name any diagnostic of their own, which is weak evidence that they map).
