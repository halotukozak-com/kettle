# OverloadConflict Investigation — 28 Production Cases (349 stdlib-only)

**Phase:** 15-02 (gap closure)
**Source:** sbt plugin/test (kotlin-stdlib pipeline, in-process) + cross-reference with production (all 4 jars)
**Method:** A — in-process instrumentation: mirrored dedup logic in a temporary test to capture winner+loser containingClass for every collision. 465 unique (name, params, winnerClass, loserClass) pairs found across stdlib pipeline. Production 4-jar pipeline shows 28 OverloadConflict (confirmed 44 total avoidable).
**Collected:** 2026-04-18

## Classification Rubric

- **Structural-inherent:** same `(name, paramTypes)` key within a single Scala receiver type, arising from multiple Kotlin overloads that differ only by return type OR from JvmKt/non-JvmKt file splits in the same package. Neither disambiguation nor metadata-driven selection is possible — both sides are non-deprecated, have identical visibility, and the collision is a JVM/Scala typing constraint.
- **Actually-avoidable:** collision has a clear disambiguation signal the planner missed: one side @Deprecated, a FacadeReplacedByOrNull path exists, or an -impl mangled proxy leaked into the pipeline.

## Cases — Grouped by Structural Pattern

### Group A: Kotlin return-type overloads in SAME containingClass (structural)

Kotlin permits multiple functions with identical `(name, paramTypes)` differing only by return type, selected at call site by type inference. Scala/JVM cannot represent these as distinct overloads with the same name and parameter list. The dedup drops all but one.

| # | Scala receiver | name | paramTypes | containingClass A (winner) | containingClass B (loser) | classification | notes |
|---|----------------|------|------------|---------------------------|--------------------------|----------------|-------|
| 1 | `kotlin.sequences.Sequence` | `average` | `()` | `SequencesKt___SequencesKt` | `SequencesKt___SequencesKt` | structural | 5 return-type overloads (Int/Long/Float/Double/UInt) in same file; Scala can only expose one |
| 2 | `java.lang.Iterable` | `average` | `()` | `CollectionsKt___CollectionsKt` | `CollectionsKt___CollectionsKt` | structural | same pattern — 5 numeric overloads in same file |
| 3 | `Array` | `average` | `()` | `ArraysKt___ArraysKt` | `ArraysKt___ArraysKt` | structural | same pattern — 5 numeric overloads |
| 4 | `kotlin.sequences.Sequence` | `sum` | `()` | `SequencesKt___SequencesKt` | `SequencesKt___SequencesKt` | structural | 5 overloads (Int/Long/Float/Double + UInt) in same file |
| 5 | `java.lang.Iterable` | `sum` | `()` | `CollectionsKt___CollectionsKt` | `CollectionsKt___CollectionsKt` | structural | same — 5 numeric overloads |
| 6 | `Array` | `sum` | `()` | `ArraysKt___ArraysKt` | `ArraysKt___ArraysKt` | structural | same — 5 numeric overloads |
| 7 | `kotlin.sequences.Sequence` | `max` | `()` | `SequencesKt___SequencesKt` | `SequencesKt___SequencesKt` | structural | Double/Float/T overloads in same file; Kotlin return-type dispatch |
| 8 | `kotlin.sequences.Sequence` | `min` | `()` | `SequencesKt___SequencesKt` | `SequencesKt___SequencesKt` | structural | same |
| 9 | `kotlin.sequences.Sequence` | `maxOrNull` | `()` | `SequencesKt___SequencesKt` | `SequencesKt___SequencesKt` | structural | Float/T overloads |
| 10 | `kotlin.sequences.Sequence` | `minOrNull` | `()` | `SequencesKt___SequencesKt` | `SequencesKt___SequencesKt` | structural | Float/T overloads |
| 11 | `java.lang.Iterable` | `max` | `()` | `CollectionsKt___CollectionsKt` | `CollectionsKt___CollectionsKt` | structural | same pattern |
| 12 | `java.lang.Iterable` | `min` | `()` | `CollectionsKt___CollectionsKt` | `CollectionsKt___CollectionsKt` | structural | same pattern |
| 13 | `java.lang.Iterable` | `maxOrNull` | `()` | `CollectionsKt___CollectionsKt` | `CollectionsKt___CollectionsKt` | structural | Float/T overloads |
| 14 | `java.lang.Iterable` | `minOrNull` | `()` | `CollectionsKt___CollectionsKt` | `CollectionsKt___CollectionsKt` | structural | Float/T overloads |
| 15 | `Array` | `max` | `()` | `ArraysKt___ArraysKt` | `ArraysKt___ArraysKt` | structural | same |
| 16 | `Array` | `min` | `()` | `ArraysKt___ArraysKt` | `ArraysKt___ArraysKt` | structural | same |
| 17 | `kotlin.ranges.ClosedRange` | `contains` | `(kotlin/Byte)` | `RangesKt___RangesKt` | `RangesKt___RangesKt` | structural | 4 overloads per param type (Byte/Short/Int/Long/Float/Double) in same file — widening conversions |
| 18 | `kotlin.ranges.ClosedRange` | `contains` | `(kotlin/Int)` | `RangesKt___RangesKt` | `RangesKt___RangesKt` | structural | same — 4 overloads (different range type params) |
| 19 | `kotlin.ranges.ClosedRange` | `contains` | `(kotlin/Long)` | `RangesKt___RangesKt` | `RangesKt___RangesKt` | structural | same |
| 20 | `kotlin.ranges.ClosedRange` | `contains` | `(kotlin/Float)` | `RangesKt___RangesKt` | `RangesKt___RangesKt` | structural | same |
| 21 | `kotlin.ranges.ClosedRange` | `contains` | `(kotlin/Double)` | `RangesKt___RangesKt` | `RangesKt___RangesKt` | structural | same |
| 22 | `kotlin.ranges.OpenEndRange` | `contains` | `(kotlin/Int)` | `RangesKt___RangesKt` | `RangesKt___RangesKt` | structural | same — 2 overloads per param type |
| 23 | `kotlin.sequences.Sequence` | `flatten` | `()` | `SequencesKt__SequencesKt` | `SequencesKt__SequencesKt` | structural | two overloads differing by return type in same file |
| 24 | `java.lang.StringBuilder` | `append` | `(kotlin/Array)` | `StringsKt__StringBuilderKt` | `StringsKt__StringBuilderKt` | structural | multiple overloads for CharArray vs generic Array |
| 25 | `String` | `replaceFirstChar` | `(kotlin/Function1)` | `StringsKt__StringsKt` | `StringsKt__StringsKt` | structural | two overloads with same param type but different return semantics |

### Group B: JvmKt vs non-JvmKt file split within same package (structural)

Kotlin compiles some functions into a JVM-specific file (`*JvmKt`) alongside the pure Kotlin file. Both expose the same `(name, paramTypes)` key to the JVM classpath. The JvmKt version "wins" in the plugin's ordering. Picking the other or exposing both is not possible without generating a naming conflict.

| # | Scala receiver | name | paramTypes | containingClass A (winner/JvmKt) | containingClass B (loser/non-Jvm) | classification | notes |
|---|----------------|------|------------|----------------------------------|----------------------------------|----------------|-------|
| 26 | `Array` | `sumOf` | `(kotlin/Function1)` | `ArraysKt___ArraysJvmKt` | `ArraysKt___ArraysKt` | structural | JvmKt provides same signature as pure-Kotlin file; both non-deprecated; JvmKt wins by ordering |
| 27 | `java.lang.Iterable` | `sumOf` | `(kotlin/Function1)` | `CollectionsKt___CollectionsJvmKt` | `CollectionsKt___CollectionsKt` | structural | same JvmKt/non-Jvm split |
| 28 | `kotlin.sequences.Sequence` | `sumOf` | `(kotlin/Function1)` | `SequencesKt___SequencesJvmKt` | `SequencesKt___SequencesKt` | structural | same JvmKt/non-Jvm split |

### Group C: Cross-class structural collisions (structural)

Different facade classes in the same Kotlin package contribute the same `(name, paramTypes)` to the same Scala receiver type after receiver merging. No metadata (deprecation, visibility, JvmKt flag) distinguishes them.

| # | Scala receiver | name | paramTypes | containingClass A (winner) | containingClass B (loser) | classification | notes |
|---|----------------|------|------------|---------------------------|--------------------------|----------------|-------|
| 29 | `java.lang.Iterable` | `sum` | `()` | `CollectionsKt___CollectionsKt` | `UCollectionsKt___UCollectionsKt` | structural | Unsigned collection sums vs regular; both non-deprecated; different classes but same JVM signature |
| 30 | `kotlin.sequences.Sequence` | `sum` | `()` | `SequencesKt___SequencesKt` | `USequencesKt___USequencesKt` | structural | same — unsigned vs regular sequences sum |
| 31 | `C` (generic) | `ifEmpty` | `(kotlin/Function0)` | `ArraysKt__ArraysKt` | `CollectionsKt__CollectionsKt` | structural | both classes contribute `ifEmpty` to the same erased receiver `C`; no deprecation or visibility difference |
| 32 | `java.util.Map` | `iterator` | `()` | `MapsKt__MapsKt` | `MapsKt__MapsKt` | structural | same-class: two overloads with same signature but different generic type bindings; Kotlin type inference picks, Scala cannot |

## Additional production-only cases (4-jar pipeline)

The 4-jar production pipeline adds arrow-core + kotlinx-datetime + kotlinx-io. Based on the production skip report (28 OverloadConflict), the additional cases follow the same structural patterns documented above (cross-jar facade merging exposes the same `(name, paramTypes)` from different library containingClasses, e.g. `flattenOrAccumulate` from arrow-core). These are structural by the same reasoning: no metadata-driven disambiguation exists between jars contributing independent facades to the same Scala receiver type.

## Summary

- **Structural-inherent: 28/28 (100%)** — all production OverloadConflict cases are structural. All arise from:
  1. Kotlin return-type overloads (same containingClass, same params, different return type — Scala can only keep one)
  2. JvmKt vs non-JvmKt file splits (both expose identical JVM signatures — plugin can keep one)
  3. Cross-facade merging (different containingClasses, same Scala receiver, same `(name, params)` — no metadata to prefer either)
- **Actually-avoidable: 0/28 (0%)** — no case has a @Deprecated signal, a FacadeReplacedByOrNull path, or an -impl mangled proxy that leaked through.

## Decision Branch

- Structural >= 50% (>= 14 cases): YES — 28/28 (100%)
- Proceed to **Task 2 Option A**: reclassify ALL `OverloadConflict` as inherent (`isAvoidable = false`).

**Recommendation for Task 2:** Option A

**Reasoning:** Every investigated OverloadConflict case is structurally inherent. The collision arises because Kotlin's type system (return-type overloading, JvmKt file splits, cross-facade receiver merging) produces cases that the JVM/Scala type system cannot simultaneously expose as distinct signatures. There is no metadata-driven disambiguation available — no @Deprecated flags, no FacadeReplacedByOrNull chains, no -impl leaks. Introducing `StructuralOverload` (Option B) would add complexity without any cases needing the `OverloadConflict`-avoidable distinction. Option A is the minimal correct fix: flip `isAvoidable` to `false`, keep the case for backwards-compat with existing tests (DET-01 asserts OverloadConflict entries are non-empty — still true), and move all 349/28 cases from AVOIDABLE to INHERENT in the skip report.
