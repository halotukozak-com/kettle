# Phase 17: Duration Scala-side UX - Context

**Gathered:** 2026-04-19 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Add hand-written Scala extension methods in the `runtime` module that let Scala callers write `500.milliseconds`, `5.seconds`, `2.hours` and get back a `kotlin.time.Duration` relay value. Zero generator changes — extensions delegate to the already-generated `toDuration(DurationUnit.X)` methods emitted in `kotlin_time_extensions.scala` for `Long`, `Int`, and `Double` receivers.

</domain>

<decisions>
## Implementation Decisions

### File Location
- New file `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` (matches DUR-04 preference).
- Package `kotlin.time` to avoid needing extra imports beyond `import kotlin.time.DurationSyntax.*` (or an `export given` re-export in `kotlin.interop.conversions` if that pattern is already the convention — to be decided by planner based on actual module layout).

### API Shape
- 7 unit names per receiver: `nanoseconds`, `microseconds`, `milliseconds`, `seconds`, `minutes`, `hours`, `days`.
- 3 receivers: `Long`, `Int`, `Double`. Total: 21 extensions.
- Each extension is a single-line delegation: `extension (self: Long) def milliseconds: kotlin.time.Duration = self.toDuration(kotlin.time.DurationUnit.MILLISECONDS)` — using colon-lambda formatting throughout (no braces).
- Use parameterless `def` (not `val`) to match `500.milliseconds` literal-call syntax.

### Dependency on generated Pass 1 output
- The generated `kotlin_time_extensions.scala` in `example/target/.../src_managed` already emits the `toDuration(unit)` delegations wrapped in `object _ktInterop { extension (self: Long) def toDuration(...) = DurationKt.toDuration(self, unit) }`.
- Runtime module cannot `import` that generated output (it's in `example`, not `runtime`). **Decision:** runtime extensions call `kotlin.time.DurationKt.toDuration(self, DurationUnit.X)` directly (the same Kotlin stdlib static facade), bypassing the `example`-generated middle layer. This is zero-cost — `DurationKt` is on `runtime`'s classpath via the `kotlin-stdlib` dep it already transitively has.
- If `DurationKt` is NOT already on `runtime`'s classpath, add `kotlin-stdlib` as a direct runtime dep (trivial).

### Test Location
- `runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala`.
- Positive tests for all 3 receivers × 7 units = 21 sanity assertions using `munit` (already the project test framework).
- Round-trip: `500L.milliseconds.toLong(DurationUnit.MILLISECONDS) == 500L` (where `Duration.toLong` is `DurationKt.toLong`).

### Claude's Discretion
- Exact naming of the enclosing object/package (module layout) — planner picks based on what's cleanest given `runtime/src/main/scala/kotlin/interop/conversions.scala` precedent.
- Whether to also expose `given`-based implicit construction (e.g., `val d: Duration = 500L` via `Conversion[Long, Duration]`) — **out of scope** unless it's free; DUR requirements only specify the dotted extensions.
- Whether `Int` extensions should widen to `Long` first or go through `Int.toDuration` directly — the generator already emits all 3 paths, use the native one per receiver.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `runtime/src/main/scala/kotlin/interop/conversions.scala` — established location and package convention for hand-written runtime helpers; existing file uses colon-lambda syntax and `given Conversion` / `extension` mix.
- Generated `kotlin_time_extensions.scala` (in example/src_managed) proves that `Long/Int/Double.toDuration(unit)` delegates compile correctly via `DurationKt.toDuration(self, unit)`.

### Established Patterns
- Extensions in `runtime` already use colon-lambda and standalone `def` / `given` declarations.
- Tests under `runtime/src/test/scala/` use `munit.FunSuite`.
- Naming convention: new file named after its concern (`conversions.scala`, `datetimeConversions.scala`) — `DurationSyntax.scala` fits.

### Integration Points
- Callers add `import kotlin.time.DurationSyntax.*` (or whatever import path the planner picks) alongside existing `import kotlin.interop.conversions.{*, given}`.

</code_context>

<specifics>
## Specific Ideas

Example usage the phase must enable:
```scala
import kotlin.time.DurationSyntax.*

val timeout: kotlin.time.Duration = 500.milliseconds
val refresh: kotlin.time.Duration = 2.hours
val tiny:    kotlin.time.Duration = 10L.nanoseconds
val slow:    kotlin.time.Duration = 2.5.seconds
```

All four must compile and return correct Duration values.

</specifics>

<deferred>
## Deferred Ideas

- `given Conversion[Long, Duration]` for implicit literal promotion — not in DUR-01..05 scope; v3 candidate.
- `Int.milliseconds(ZoneOffset)` or other zone-aware constructors — kotlinx.datetime territory, not v2.2.
- `DurationSyntax` export from `conversions` — optional convenience; planner decides whether to add or not.

</deferred>
