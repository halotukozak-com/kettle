# Phase 21: Collection Givens Removal - Context

**Gathered:** 2026-04-22 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Drop the 6 `given Conversion[java.util.{List,Set,Map,Iterable}, Scala-equivalent]` block from `runtime/src/main/scala/kotlin/interop/conversions.scala:44-66` and the 3 `.toScala` extensions on `java.util.{List,Set,Map}` at `:130-136`. Migrate every example/test consumer to `import scala.jdk.CollectionConverters.*` (`asScala`/`asJava`). Zero behavioral change; smaller runtime API surface.

</domain>

<decisions>
## Implementation Decisions

### Single plan, mechanical sweep
- Phase 21 is one plan (`21-01`). RED test confirms baseline tests still pass; GREEN deletes the givens + extensions and migrates call sites in one atomic commit per file group (runtime change, then example/main, then example/test).

### Per-file commit strategy
- Commit 1: delete givens + extensions in `runtime/src/main/scala/kotlin/interop/conversions.scala`, add doc comment pointing to `scala.jdk.CollectionConverters.*`.
- Commit 2: migrate `example/src/main/scala/{Main.scala, KtorArrowDemo.scala}` — add `import scala.jdk.CollectionConverters.*` if missing, rewrite call sites that relied on the implicit Conversion or `.toScala` extensions.
- Commit 3: migrate `example/src/test/scala/*` — same pattern. 5 test files touched (KotlinConversionsTest, KotlinConversionsExtendedTest, KotlinFunctionConversionsTest, KotlinTypeInferenceTest, ArrowKtTest).
- Commit 4 (optional): `KotlinReifiedTest` / `KotlinAutoImportTest` only if they touched collection conversions — confirm via grep before assuming.

### Migration mechanics
- Where the implicit `Conversion[List[T], java.util.List[T]]` was triggered by ascription (e.g. `val x: java.util.List[String] = scalaList`), replace with explicit `.asJava`.
- Where `.toScala` was called on `java.util.List` value, replace with `.asScala.toList`.
- For `java.util.Map.Entry[K, V] → (K, V)` extension at line 96 — KEEP. Not in scope (single extension, distinct semantics — entries don't have an `asScala` equivalent).
- For `Sequence ↔ Iterator` at `:71-74` — KEEP. Different namespace (`kotlin.sequences.Sequence`), no stdlib duplicate.
- For `IntRange ↔ Range`, `LongRange ↔ NumericRange` — KEEP. v2.3 Phase 22 will migrate these via typeclass — leave alone here.

### Tests
- New `runtime/src/test/scala/kotlin/interop/CollectionGivensRemovalTest.scala` (or sibling existing test extension) asserts ABSENCE: `summon[Conversion[List[Int], java.util.List[Int]]]` should NOT compile (use `compileErrors` macro from munit if available, else just `// @nowarn` + try-compile in a separate fixture).
- Migration tests: existing 839+ tests stay green.

### Claude's Discretion
- Whether to delete `import scala.jdk.CollectionConverters.*` line from `conversions.scala` if no longer used internally — yes if all internal users removed.
- Whether `Map.Entry → Tuple2` at line 96 stays under "Map.Entry → Tuple2" comment or moves to typeclass in Phase 22.

</decisions>

<code_context>
## Existing Code Insights

### Files to modify
- `runtime/src/main/scala/kotlin/interop/conversions.scala` (lines 44-66 + 130-136)
- `example/src/main/scala/Main.scala`
- `example/src/main/scala/KtorArrowDemo.scala`
- `example/src/test/scala/{KotlinConversionsTest, KotlinConversionsExtendedTest, KotlinFunctionConversionsTest, KotlinTypeInferenceTest, ArrowKtTest}.scala`

### Reusable Assets
- `scala.jdk.CollectionConverters.*` — Scala stdlib, already on classpath (no dependency change).

### Established Patterns
- Existing `import scala.jdk.CollectionConverters.*` already present in some test files; reuse pattern.

</code_context>

<specifics>
## Specific Ideas

Migration template:
```scala
// Before:
import kotlin.interop.conversions.{*, given}
val javaList: java.util.List[Int] = scalaList // implicit Conversion[List, java.util.List]
val backToScala: List[Int] = javaList.toScala  // .toScala extension

// After:
import kotlin.interop.conversions.{*, given}
import scala.jdk.CollectionConverters.*
val javaList: java.util.List[Int] = scalaList.asJava
val backToScala: List[Int] = javaList.asScala.toList
```

</specifics>

<deferred>
## Deferred Ideas

- IntRange/LongRange migration to typeclass — Phase 22 scope.
- `Map.Entry → Tuple2` typeclass-ification — Phase 22 maybe; v3 otherwise.
- Removing `.toKotlin` extensions on `(A,B)/(A,B,C)` — Phase 22 (typeclass migrates Pair/Triple).

</deferred>
