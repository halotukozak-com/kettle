# Phase 25: TypeMapper classNameMap Rule - Context

**Gathered:** 2026-04-27 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Replace ~16 hardcoded `kotlin/collections/X → java.util.X` entries in `TypeMapper.classNameMap` with a `deriveCollectionMapping(klass: String): Option[String]` rule. Same rule handles `kotlin/{Throwable,Exception,Error}` → `java.lang.X`. Keep ~25 language-primitive entries hardcoded.

</domain>

<decisions>
## Implementation Decisions

### Single plan, mechanical refactor
- 25-01: write rule + new tests + remove redundant entries + verify byte-identical generated output.

### Rule shape (locked)

```scala
private def deriveCollectionMapping(klass: String): Option[String] =
  if klass.startsWith("kotlin/collections/") then
    val rest = klass.stripPrefix("kotlin/collections/").stripPrefix("Mutable")
    val pkg = if rest == "Iterable" then "java.lang" else "java.util"
    Some(s"$pkg.$rest")
  else if klass == "kotlin/Throwable" || klass == "kotlin/Exception" || klass == "kotlin/Error" then
    Some(s"java.lang.${klass.stripPrefix("kotlin/")}")
  else None
```

Note: `kotlin/collections/Map.Entry` requires special handling — strip prefix produces `Map.Entry`, prepend gives `java.util.Map.Entry`. Works.

### Lookup order
- `classNameMap.get(name)` first (preserves explicit overrides)
- `deriveCollectionMapping(name)` fallback
- Existing fallback chain after that

### Entries to remove from classNameMap (16):
- `kotlin/collections/{List, MutableList, Set, MutableSet, Map, MutableMap, Iterable, MutableIterable, Collection, MutableCollection, Iterator, ListIterator, MutableListIterator, Map.Entry}` (14)
- `kotlin/{Throwable, Exception}` (2)

### Entries to keep (~25):
- All `kotlin/{primitive}` (Int, Long, etc.)
- `kotlin/{Any, Unit, Nothing, CharSequence, Number, Comparable, Array}`
- All `kotlin/*Array` types (CharArray, IntArray, etc.)

### Testing
- New `TypeMapperCollectionRuleTest`: positive (List, MutableSet, Iterable, Throwable) + negative (kotlin/Int, kotlin/foo).
- Existing `TypeMapperTest` cases pass byte-identical.
- Generated method count vs v2.3 baseline unchanged (rule semantically equivalent).

### Claude's Discretion
- Whether `MutableIterator` → `java.util.Iterator` works under the rule (strip Mutable from "MutableIterator" → "Iterator", prepend java.util → java.util.Iterator). Yes — covered by rule.
- Whether to delete `kotlin/Error` if it's not currently in classNameMap (rule includes it for consistency; if absent from baseline, no behavior change).

</decisions>

<code_context>
## Existing Code Insights

### Files
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` (classNameMap line 106-149; toScala/toScalaType usage)
- `plugin/src/test/scala/kotlininterop/TypeMapperTest.scala` (existing test patterns)

</code_context>

<specifics>
## Specific Ideas

Migration:
```scala
// Before
private val classNameMap: Map[String, String] = Map(
  "kotlin/String" -> "String",
  ...
  "kotlin/collections/List" -> "java.util.List",
  "kotlin/collections/MutableList" -> "java.util.List",
  ... 14 more ...
  "kotlin/Throwable" -> "java.lang.Throwable",
  "kotlin/Exception" -> "java.lang.Exception",
)

// After
private val classNameMap: Map[String, String] = Map(
  "kotlin/String" -> "String",
  ... ~25 primitives + base types ...
)

private def deriveCollectionMapping(klass: String): Option[String] = ...

// In toScalaType lookup chain:
classNameMap.get(name).orElse(deriveCollectionMapping(name)).orElse(...)
```

</specifics>

<deferred>
## Deferred Ideas

None.

</deferred>
