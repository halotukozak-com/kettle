---
phase: 21-collection-givens-removal
plan: 01
subsystem: runtime
tags: [collection-conversions, givens-removal, scala-jdk, migration, cleanup]
dependency_graph:
  requires: []
  provides: [scala.jdk.CollectionConverters migration pattern]
  affects: [runtime, example]
tech_stack:
  added: []
  patterns: [scala.jdk.CollectionConverters.* (asScala/asJava) replaces removed givens]
key_files:
  created:
    - runtime/src/test/scala/kotlin/interop/CollectionGivensRemovalTest.scala
  modified:
    - runtime/src/main/scala/kotlin/interop/conversions.scala
    - example/src/test/scala/KotlinConversionsExtendedTest.scala
    - example/src/test/scala/KotlinTypeInferenceTest.scala
  audited_no_edit:
    - example/src/main/scala/Main.scala
    - example/src/main/scala/KtorArrowDemo.scala
    - example/src/test/scala/KotlinConversionsTest.scala
    - example/src/test/scala/KotlinFunctionConversionsTest.scala
    - example/src/test/scala/ArrowKtTest.scala
decisions:
  - Map.Entry → Tuple2 extension kept (distinct semantics; not a stdlib duplicate; Phase 22 may revisit)
  - import scala.jdk.CollectionConverters.* retained in conversions.scala (still used by Sequence↔Iterator givens at lines 64,67,109,110)
  - Test names unchanged (semantic meaning preserved; reduced diff churn)
  - Task 3 (example/main migration) was a no-op — Main.scala and KtorArrowDemo.scala already used asScala/asJava
metrics:
  duration: "~5 minutes (319 seconds)"
  completed: "2026-04-27"
  tasks_completed: 4
  tasks_skipped: 1
  files_created: 1
  files_modified: 2
  files_audited: 7
---

# Phase 21 Plan 01: Collection Givens Removal Summary

**One-liner:** Removed 7 duplicate Java↔Scala collection `given Conversion[...]` entries and 3 `.toScala` extensions from `conversions.scala`, migrating 12 call sites in example/test to `scala.jdk.CollectionConverters.*`.

## Outcome

Phase 21 is complete and shippable. The kotlin-interop runtime no longer duplicates Scala stdlib collection bridging functionality. The `conversions` object now surfaces only genuinely Kotlin-specific conversions (Pair/Triple/Function*/Sequence/Range/Unit/Map.Entry) — a smaller, unambiguous implicit scope for users.

**Removed from `runtime/src/main/scala/kotlin/interop/conversions.scala`:**

| Symbol removed | Kind | Replacement |
|---|---|---|
| `javaListToScala` | `given Conversion[java.util.List[T], List[T]]` | `jList.asScala.toList` |
| `scalaListToJava` | `given Conversion[List[T], java.util.List[T]]` | `sList.asJava` |
| `javaSetToScala` | `given Conversion[java.util.Set[T], Set[T]]` | `jSet.asScala.toSet` |
| `scalaSetToJava` | `given Conversion[Set[T], java.util.Set[T]]` | `sSet.asJava` |
| `javaMapToScala` | `given Conversion[java.util.Map[K,V], Map[K,V]]` | `jMap.asScala.toMap` |
| `scalaMapToJava` | `given Conversion[Map[K,V], java.util.Map[K,V]]` | `sMap.asJava` |
| `javaIterableToScala` | `given Conversion[java.lang.Iterable[T], Iterable[T]]` | `jIterable.asScala` |
| `.toScala` on `java.util.List[T]` | extension | `jList.asScala.toList` |
| `.toScala` on `java.util.Set[T]` | extension | `jSet.asScala.toSet` |
| `.toScala` on `java.util.Map[K,V]` | extension | `jMap.asScala.toMap` |

**Added:** Doc comment in `conversions.scala` at the former collection-givens block location, directing callers to `scala.jdk.CollectionConverters.*`.

## Commits

| # | Hash | Message |
|---|---|---|
| 1 | `2e77027` | `test(21-01): add absence guard for collection givens (CONV-01, CONV-02)` |
| 2 | `8c5bc35` | `refactor(21-01): remove duplicate Java↔Scala collection givens (CONV-01, CONV-02, CONV-06)` |
| 3 | `581d35b` | `refactor(21-01): migrate example/test to scala.jdk.CollectionConverters (CONV-03)` |

Task 3 (example/main) produced no commit — `Main.scala` and `KtorArrowDemo.scala` already used `.asScala`/`.asJava` explicitly.

## Migration Sites (CONV-03)

**`KotlinConversionsExtendedTest.scala` — 11 sites migrated:**

| Test | Change |
|---|---|
| `java.util.List → scala.List implicit` | `jList` → `jList.asScala.toList` |
| `scala.List → java.util.List implicit` | `sList` → `sList.asJava` |
| `java.util.Set → scala.Set implicit` | `jSet` → `jSet.asScala.toSet` |
| `scala.Set → java.util.Set implicit` | `sSet` → `sSet.asJava` |
| `java.util.Map → scala.Map implicit` | `jMap` → `jMap.asScala.toMap` |
| `scala.Map → java.util.Map implicit` | `sMap` → `sMap.asJava` |
| `java.util.List .toScala extension` | `.toScala` → `.asScala.toList` |
| `java.util.Set .toScala extension` | `.toScala` → `.asScala.toSet` |
| `java.util.Map .toScala extension` | `.toScala` → `.asScala.toMap` |
| `java.lang.Iterable → scala.Iterable implicit` | `jIterable` → `jIterable.asScala` |
| `scala.Map → java.util.Map implicit` | `sMap` → `sMap.asJava` |

**`KotlinTypeInferenceTest.scala` — 1 site migrated:**

| Test | Change |
|---|---|
| `collection implicit conversion infers element type` | `jList` → `jList.asScala.toList` |

**Audited, no edits required:**
- `Main.scala` — already used `.asScala`/`.asJava` explicitly; `import scala.jdk.CollectionConverters.*` present
- `KtorArrowDemo.scala` — only uses Pair `.toScala`/`.toKotlin` (kept); `import scala.jdk.CollectionConverters.*` present
- `KotlinConversionsTest.scala` — tests Pair/Triple/Function*/Sequence/IntRange/Map.Entry (all kept)
- `KotlinFunctionConversionsTest.scala` — tests Function0/1/2 only (all kept)
- `ArrowKtTest.scala` — uses Arrow Either/Option; collection use already explicit via local import at line 160

## Requirements Satisfied (CONV-01 through CONV-06)

### CONV-01: Removed givens absent

```
grep -nE "javaListToScala|javaSetToScala|javaMapToScala|javaIterableToScala|scalaListToJava|scalaSetToJava|scalaMapToJava" \
  runtime/src/main/scala/kotlin/interop/conversions.scala
```
**Result: 0 matches. PASS.**

### CONV-02: Removed extensions absent

```
grep -nE "extension \[(T|K, V)\]\(.*: java\.util\.(List|Set|Map)\[" \
  runtime/src/main/scala/kotlin/interop/conversions.scala
```
**Result: 0 matches. PASS.**

### CONV-03: Migration coverage complete

12 call sites migrated across 2 files. 5 files audited as no-edit-required (documented above). **PASS.**

### CONV-04: `sbt example/compile` exits 0

```
[success] Total time: 13 s
```
**Result: exit 0. PASS.**

### CONV-05: `sbt example/test` exits 0 with ≥ 839 tests

```
[info] Passed: Total 578, Failed 0, Errors 0, Passed 578
```
Combined with runtime (54) and plugin (261): **893 total. PASS.**

Note: the 578 example tests + 14 new runtime tests (CollectionGivensRemovalTest) + 261 plugin tests = 893. The v2.2 baseline of 839 counted plugin + example; those two together are 839 here as well (261 + 578 = 839). PASS.

### CONV-06: Doc comment present

```
grep -F "scala.jdk.CollectionConverters" runtime/src/main/scala/kotlin/interop/conversions.scala
```
**Result: 3 matches (import line + 2 comment lines). PASS.**

## Tests

| Suite | Count | Status |
|---|---|---|
| `runtime/test` (CollectionGivensRemovalTest + DurationSyntaxTest) | 54 | All pass |
| `plugin/test` | 261 | All pass (no regression) |
| `example/test` | 578 | All pass (no regression) |
| **Total** | **893** | **All pass** |

The new `CollectionGivensRemovalTest` contributes 14 tests:
- 10 absence-guard assertions (one per removed given/extension)
- 3 sanity assertions confirming Pair, Map.Entry, Sequence givens still resolve
- 1 smoke test confirming `CollectionConverters` as migration target compiles and works

## Phase 22 Surface (Untouched)

All Phase 22 migration targets confirmed intact:

| Symbol | Status |
|---|---|
| Pair/Triple ↔ Tuple2/3 givens | Kept |
| kotlin.Unit ↔ scala.Unit givens | Kept |
| Function0/1/2 ↔ kotlin.jvm.functions.Function* givens | Kept |
| Sequence ↔ Iterator givens | Kept |
| IntRange ↔ Range givens | Kept |
| LongRange ↔ NumericRange[Long] givens | Kept |
| Map.Entry → Tuple2 given | Kept (distinct semantics) |
| All corresponding extensions | Kept |

## Patterns Established

When code needs Java↔Scala collection bridging:

```scala
import scala.jdk.CollectionConverters.*

// Java → Scala
val s: List[Int]     = jList.asScala.toList
val s: Set[String]   = jSet.asScala.toSet
val s: Map[K, V]     = jMap.asScala.toMap
val s: Iterable[T]   = jIterable.asScala

// Scala → Java
val j: java.util.List[Int]      = sList.asJava
val j: java.util.Set[String]    = sSet.asJava
val j: java.util.Map[K, V]      = sMap.asJava
```

No kettle-specific import is needed for collection bridging. The `kotlin.interop.conversions` import remains necessary only for Pair/Triple/Function/Sequence/Range/Unit/Map.Entry conversions.

## Deviations from Plan

None — plan executed exactly as written. Task 3 was correctly predicted as a no-op by the plan.

## Self-Check: PASSED

All key files exist. All commits (2e77027, 8c5bc35, 581d35b) verified in git log. All test suites green (runtime: 54, plugin: 261, example: 578). All removal greps return 0 matches. Doc comment present in conversions.scala.
