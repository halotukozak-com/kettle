# Phase 26: Boxing Ceremony Removal - Context

**Gathered:** 2026-04-27 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Remove ~25 unnecessary boxing/unboxing patterns:
- `Integer.valueOf(mv.k)` / `Integer.valueOf(mv.xi)` in `MetadataReader.scala:120,126` + `DataClassGenerator.scala:168,174` — bare value auto-boxes at expected-type position
- `.invoke(...).asInstanceOf[java.lang.Long].longValue()` (and Integer/Boolean variants) in `runtime/.../ulr/ULongRangeSyntax.scala` — ~18 sites — Scala auto-unboxes on cast to value type

Pure refactor. Pre-v2.4 cleanup commit `e23ffd0` already did SealedClassGenerator.

</domain>

<decisions>
## Implementation Decisions

### Single plan
- 26-01: bulk grep-replace + verify all tests still pass.

### Plugin sites (4 total)
- `MetadataReader.scala:120` — `Integer.valueOf(mv.k)` → `mv.k`
- `MetadataReader.scala:126` — `Integer.valueOf(mv.xi)` → `mv.xi`
- `DataClassGenerator.scala:168` — same
- `DataClassGenerator.scala:174` — same

### Runtime ULR sites (~18)
Pattern in `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`:
- `.invoke(self).asInstanceOf[java.lang.Long].longValue()` → `.invoke(self).asInstanceOf[Long]`
- `.invoke(self).asInstanceOf[java.lang.Integer].intValue()` → `.invoke(self).asInstanceOf[Int]`
- `.invoke(self).asInstanceOf[java.lang.Boolean].booleanValue()` → `.invoke(self).asInstanceOf[Boolean]`

Caveat: Scala 3 auto-unboxing on `asInstanceOf[Long]` works because the runtime value IS a `java.lang.Long`. Confirm via test — if tests fail, the auto-unbox cast must be expressed differently (e.g., `.asInstanceOf[java.lang.Long]: Long`).

### Run scalafmt after edits
Per recent user flag — every commit must be scalafmt-clean. Run `sbt scalafmtAll` before each commit.

### Claude's Discretion
- Whether to remove import of `java.lang.Long` etc if no longer needed (probably yes).

</decisions>

<code_context>
## Existing Code Insights

### Files
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala`
- `plugin/src/main/scala/kotlininterop/DataClassGenerator.scala`
- `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`
- `plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala` (verify-only — `e23ffd0` already cleaned)

</code_context>

<specifics>
## Specific Ideas

```scala
// Before
val header = KotlinClassHeader(
  if mv.k == 0 then null else Integer.valueOf(mv.k),
  ...
  if mv.xi == 0 then null else Integer.valueOf(mv.xi),
)

// After
val header = KotlinClassHeader(
  if mv.k == 0 then null else mv.k,
  ...
  if mv.xi == 0 then null else mv.xi,
)
```

```scala
// Before
.invoke(self).asInstanceOf[java.lang.Long].longValue()

// After
.invoke(self).asInstanceOf[Long]
```

</specifics>

<deferred>
## Deferred Ideas

None.

</deferred>
