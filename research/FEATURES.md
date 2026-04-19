# Feature Research

**Domain:** Kotlin-to-Scala 3 extension generator (v2.2 gap closure)
**Researched:** 2026-04-18
**Confidence:** HIGH — all findings grounded in actual generated files and source code

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist based on v2.1 milestone promises. Missing these = milestone feels incomplete.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Arrow NEL/NSet wrapper fix | Arrow NonEmptyList is a core type in Arrow-heavy codebases; v2.1 shipped with 2 WrapperCompileFailed skips and a type alias fallback that loses type-variable binding, pruning all NEL extension methods | MEDIUM | Root cause: WrapperGenerator emits `kotlin.collections.ListIterator` references (not a valid Scala type). Fix: filter out member functions whose return/param types reference kotlin.collections namespace from the proxy object. 2 classes affected (NEL, NSet). ~10-20 NEL-specific extension methods recoverable. |
| @volatile var state refactor | parallelExecution = false is documented as "until that state is refactored" — the build comment promises this will be fixed; 198 plugin tests pay a ~2–4x serial tax | HARD | 9 @volatile vars across 3 companion objects (BytecodeVerifier: 1, CodeGenerator: 3, WrapperGenerator: 5). Cross-object dependency: CodeGenerator reads 3 maps from WrapperGenerator. Refactor path: introduce `GenerationContext` case class carrying all mutable state; pass it through the call chain from GeneratorMain. Unblocks test parallelization. |
| ULongProgression / UIntRange receiver extensions | Regular IntProgression/LongProgression get first/last/reversed/step extensions (6 methods each); ULong/UInt variants are silently absent — users who call step/reversed on unsigned ranges get no generated extension | HARD | 4 affected types: ULongProgression, ULongRange, UIntProgression, UIntRange. Kotlin stdlib has the same ~8 extensions per type as the signed variants. These are absent because referencing those types as Scala receiver types triggers a Scala 3 classfile reader crash. Fix: add to relay/unsupported map with type-alias approach, similar to how UInt/ULong scalars are handled. ~16 methods total. |

### Differentiators (Competitive Advantage)

Features that elevate the kettle Scala-side experience beyond mechanical translation.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| Operator symbol emission for non-relay operators | Scala callers write `instant + duration` instead of `instant.plus(duration)`. Already works for kotlinx.datetime (LocalDate, DateTimePeriod get `+`). The gap: Duration and unsigned types (UInt/UByte/UShort) have named operators only. | LOW for non-relay; INHERENT for relay | Non-relay gap: Duration extension (kotlin_time_extensions.scala) emits `def plus(other: Duration)` but NOT `def +` because Duration is a "conflicting class" handled by relay. Relay decision at WrapperGenerator.scala:355: "Named method only — symbolic aliases (+, -, etc.) conflict with Int/Long built-ins." This is structurally correct: Duration = Long type alias means `def +(other: Long): Long` would conflict with built-in Long.+. The named relay operators (UShort relay: 20 named methods, UInt relay: 20, UByte relay: 20) are the correct behavior. No fix needed; this is inherent. The actual gap worth fixing: verify whether any non-relay inline classes with opaque types are missing symbols. |
| Duration Scala-side UX (500.milliseconds) | Kotlin idiom `500.milliseconds` vs current kettle idiom `500L.toDuration(DurationUnit.MILLISECONDS)`. The `toDuration` method is generated but verbose. | LOW | Duration companion extension properties (Int.seconds, Long.milliseconds, etc.) are PRIVATE JVM methods (`private final long getSeconds-UwyO8pc(int)` in Duration$Companion.class). Cannot be relayed. Solution: hand-write 21 convenience extensions in runtime module: 7 time units (nanoseconds, microseconds, milliseconds, seconds, minutes, hours, days) × 3 receiver types (Int, Long, Double). Delegates to generated `toDuration(unit)`. Zero code generation changes. |

### Anti-Features (Commonly Requested, Often Problematic)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Operator symbols for relay types (Duration +, UInt +) | Users want `dur1 + dur2` syntax | `Duration = Long` type alias means `def +(other: Long): Long` conflicts with built-in `Long.+(Long): Long`. Scala compiler raises ambiguity error. UInt = Int faces same collision. WrapperGenerator correctly suppresses symbols for relay classes. | Use named methods (`dur1.plus(dur2)`) or Duration UX extensions for construction only. |
| Opaque types for Duration / UInt to enable symbols | Opaque types would allow `+` without collision | kotlin.time.Duration.class triggers a fatal Scala 3 classfile reader crash when scanned — this is why the relay/type-alias pattern exists in the first place. Switching to opaque types for Duration requires solving the classfile crash first. | Relay pattern is the correct workaround. Accept named-only operators for these types. |
| NEL as fully typed opaque type with all JVM members | Users want complete NEL proxy | NEL's JVM member methods reference `kotlin.collections.ListIterator[E]`, `kotlin.collections.MutableListIterator[E]` — types that Scala 3 cannot resolve from kotlin-stdlib without scanning the problematic kotlin.collections classfiles. Generating all members causes WrapperCompileFailed. | Fix only the wrapper GENERATION (filter kotlin.collections types from proxy body), keeping the recoverable non-kotlin.collections extension methods. |
| Automatic test parallelization via sbt settings alone | Build flag `parallelExecution := true` seems easy | The shared companion-object state is set sequentially by GeneratorMain but read/written concurrently by test suites that each call the full scan-generate pipeline. Just enabling parallel execution causes test flakiness, not a clean fix. | Proper refactor: replace 9 @volatile vars with an immutable `GenerationContext` passed through the call chain. |

## Feature Volume Estimates (Grounded in Actual Output)

### Category 1: Operator Symbol Gap

**What exists today:**
- `kotlin_time_extensions.scala`: 8 named operator methods on Duration (plus × 1, minus × 1, times × 2, div × 3, unaryMinus × 1) — NO symbol aliases
- `kotlin_interop_uShort_relay.scala`: 20 named operator methods (plus × 4, minus × 4, times × 4, div × 4, rem × 4) — NO symbol aliases
- `kotlin_interop_uInt_relay.scala`: 20 named operator methods — NO symbol aliases
- `kotlin_interop_uByte_relay.scala`: 20 named operator methods — NO symbol aliases
- `kotlinx_datetime_extensions.scala`: 3 symbol aliases (`def +`) ALREADY GENERATED correctly

**What should exist (structural analysis):**
- Duration and unsigned relay types: symbol aliases are INHERENTLY BLOCKED by type-alias collision with primitive built-ins. This is correct behavior, not a bug.
- Real actionable gap: confirm no non-relay inline class operators are missing symbols (e.g. verify kotlin.time types scanned via non-conflicting path).

**Net new methods from fixing:** 0 (for relay types — structurally blocked). Any fix is correctness verification, not emission of new methods.

### Category 2: Arrow NEL / NonEmptySet Wrappers

**What exists today:**
- `arrow_core_NonEmptyList_wrapper.scala`: `type NonEmptyList[E] = java.util.List[E]` (type alias fallback — WrapperCompileFailed)
- `arrow_core_NonEmptySet_wrapper.scala`: `type NonEmptySet[E] = java.util.Set[E]` (type alias fallback — WrapperCompileFailed)
- Zero extension methods referencing NEL/NSet in generated output (pruned by compile-test because `java.util.List[E]` with unbound E fails)

**Failure root cause (from compile-failures.txt):**
```
arrow_core_NonEmptyList_wrapper.scala: Not found: type E;
  type ListIterator is not a member of kotlin.collections
arrow_core_NonEmptySet_wrapper.scala: elements is already defined as parameter elements;
  Not found: type E
```

**What the fix enables:**
- If the opaque wrapper compiles: `opaque type NonEmptyList[E] = java.util.List[E]` with properly-scoped factory/unwrap
- Extensions on NEL receiver become available (head, tail, size, first, last, etc.)
- Methods that return NEL (like `.toNonEmptyList()`) become usable
- Estimate: ~10-20 recoverable NEL-specific extension methods; ~5-10 for NSet

**Fix scope:** WrapperGenerator must filter out member functions referencing `kotlin/collections/*` types from the proxy object body. The opaque type declaration itself is fine; only the proxy methods cause the failure.

### Category 3: ULongProgression / UIntRange Receivers

**What exists today:**
- `kotlin_ranges_extensions.scala` has: CharProgression (6 methods), CharRange (2), IntProgression (6), IntRange (2), LongProgression (6), LongRange (2) = 24 range extension methods
- Missing: ULongProgression, ULongRange, UIntProgression, UIntRange — 0 extensions generated

**Why absent:** Referencing these types as Scala receiver types triggers Scala 3 classfile reader crash. The 4 unsigned range types appear only in RETURN POSITIONS in wrapper files (16 references: 4 types × 4 unsigned scalars), which currently compile because the return type reference is less aggressive than a receiver type scan.

**Wrapper references already survive compile-test:**
- `kotlin_ULong_wrapper.scala`: `rangeTo/rangeUntil → kotlin.ranges.ULongRange` (2 methods, compiled)
- `kotlin_UInt_wrapper.scala`: `rangeTo/rangeUntil → kotlin.ranges.UIntRange` (2 methods, compiled)
- `kotlin_UByte_wrapper.scala`: `rangeTo/rangeUntil → kotlin.ranges.UIntRange` (2 methods, compiled)
- `kotlin_UShort_wrapper.scala`: `rangeTo/rangeUntil → kotlin.ranges.UIntRange` (2 methods, compiled)

**Missing methods per type (estimated from signed equivalents):**
- ULongProgression: first, firstOrNull, last, lastOrNull, reversed, step = 6
- ULongRange: random, randomOrNull = 2
- UIntProgression: first, firstOrNull, last, lastOrNull, reversed, step = 6
- UIntRange: random, randomOrNull = 2
- **Total: 16 missing extension methods**

**Fix approach:** Add these 4 types to the relay/unsupported infrastructure OR extend the conflicting-class pattern to cover them. Since their JVM classes survive compile-test as return types, a relay approach with type aliases may work. Alternative: add to `unsupportedReceiverTypes` with a note (accepting the gap) if the fix is too risky.

### Category 4: @volatile var Shared State

**What exists today:**
- 9 @volatile vars across 3 companion objects
- `build.sbt`: `Test / parallelExecution := false` with comment "until that state is refactored (v3 cleanup)"
- 15 test classes, 198 tests, all run sequentially
- 3 cross-object read dependencies: CodeGenerator reads `WrapperGenerator.conflictingClassProxyObjects`, `classesWithOpaqueWrapper`, `inlineClassPropNames`

**Fix scope:**
```
BytecodeVerifier.lastAmbiguousSkips           → return from verify() as part of result type
CodeGenerator.inlineBodies                    → pass as parameter to generateFilesFull()
CodeGenerator.verifiedTopLevelMethods         → pass as parameter
CodeGenerator.lastSkippedMethods              → return as result alongside generated files
WrapperGenerator.classesWithOpaqueWrapper     → return from generate() in WrapperResult
WrapperGenerator.conflictingClassProxyObjects → return from generate() in WrapperResult
WrapperGenerator.conflictingClassUnderlyingTypes → return from generate() in WrapperResult
WrapperGenerator.conflictingRelayObjectNames  → return from generateConflictingRelays() result
WrapperGenerator.inlineClassPropNames         → return from generate() in WrapperResult
```

**Test parallelization gain:** sbt test parallelism uses one JVM per test class by default. With 15 test classes and sequential forced execution, rough speedup from parallelization: 2-4x on a multi-core machine. The slow tests (MilestoneGateTest, ChainedCallIntegrationTest) each do multi-jar scans (~5-10s each). Parallel execution could cut total plugin test time from ~60s to ~20s.

### Category 5: Duration Scala-side UX

**What exists today:**
- Generated: `500L.toDuration(DurationUnit.MILLISECONDS)` — correct but verbose
- Kotlin native: `500.milliseconds`, `5.seconds`, `2.hours`
- Duration companion extension properties are PRIVATE JVM methods — unreachable via reflection relay

**Fix:** Add hand-written extensions to runtime module (new file: `runtime/src/main/scala/kotlin/interop/durationExtensions.scala`):

```
extension (self: Int)
  def nanoseconds: Duration = ...
  def microseconds: Duration = ...
  def milliseconds: Duration = ...
  def seconds: Duration = ...
  def minutes: Duration = ...
  def hours: Duration = ...
  def days: Duration = ...
// Same for Long and Double receivers
// Total: 7 × 3 = 21 extension methods
```

Each delegates to the already-generated `self.toDuration(DurationUnit.X)`.

**User-visible improvement:**
```scala
// Before:
500L.toDuration(DurationUnit.MILLISECONDS)
// After:
500.milliseconds
```

## Feature Dependencies

```
NEL/NSet wrapper fix
    └──enables──> NEL extension methods (head/tail/first/last)
    └──enables──> NEL-returning methods in compile-test

@volatile var refactor
    └──enables──> parallelExecution := true
    └──requires──> GenerationContext case class (new abstraction)
    └──requires──> WrapperGenerator returns WrapperResult
    └──requires──> CodeGenerator accepts context params instead of reading globals

ULongProgression receiver fix
    └──requires──> understanding of relay vs unsupportedReceiverTypes strategy
    └──enables──> 16 new extension methods on unsigned range types

Duration UX extensions
    └──requires──> runtime module (already exists)
    └──depends on──> generated toDuration (already works)
    └──independent of all other categories

Operator symbol verification
    └──independent (verification pass, not new code)
    └──may discover──> non-relay inline classes missing symbols
```

### Dependency Notes

- **NEL/NSet fix is independent:** Does not interact with state refactor, range types, or Duration UX.
- **State refactor is the most disruptive:** Touches 3 source files and all 15 test classes. Must be done in isolation from other features to avoid merge conflicts.
- **ULongProgression fix requires design decision first:** relay vs skip-with-note. If relay approach chosen, it depends on understanding of relay infrastructure (already well-understood from v2.1).
- **Duration UX is the lowest risk:** Pure addition to runtime module, zero code generation changes, no compiler interaction.

## MVP Definition

### Launch With (v2.2)

- [ ] **NEL/NSet wrapper fix** — Arrow NEL is the flagship Arrow type; the current type alias fallback is a regression from "zero compile errors" promise when NEL-related code is involved. Core to the v2.1 validation finding (KtorArrowDemo directly documents this gap).
- [ ] **@volatile var state refactor** — Documented as a prerequisite for parallelization; the build comment explicitly names v3 as the deadline but this is quality debt that blocks CI speed. Essential for test maintainability as the suite grows to 300+.
- [ ] **Duration UX extensions** — Highest user-visible improvement per implementation effort. 21 hand-written methods, no code generation risk, immediate ergonomic win.

### Add After Validation (v2.2.x)

- [ ] **ULongProgression / UIntRange receiver extensions** — Requires design decision (relay vs skip). Moderate complexity. 16 methods recovered. Lower urgency because unsigned range iteration is niche.

### Future Consideration (v3)

- [ ] **Operator symbols for Duration.+ syntax** — Blocked by type-alias collision, requires changing Duration from relay to opaque type, which requires solving the classfile crash first. This is a v3 architectural change.
- [ ] **Full operator symbol coverage audit** — Verify all non-relay inline classes with operators emit both named and symbol forms. Low priority since kotlinx.datetime already demonstrates this works.

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| Duration UX (milliseconds syntax) | HIGH — daily ergonomics | LOW — 21 hand-written methods | P1 |
| NEL/NSet wrapper fix | HIGH — Arrow users blocked | MEDIUM — filter kotlin.collections from proxy gen | P1 |
| @volatile var state refactor | MEDIUM — CI speed + correctness | HIGH — 9 vars, cross-object deps, all 15 test files | P1 |
| ULongProgression receiver fix | LOW — niche usage | MEDIUM — relay design + 16 methods | P2 |
| Operator symbol verification | LOW — mostly working already | LOW — read-only audit of generated files | P2 |

**Priority key:**
- P1: Must have for v2.2 milestone (in scope per user decision)
- P2: Should have, add within v2.2 if time permits
- P3: Defer to v3

## Sources

- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/compile-failures.txt` — actual WrapperCompileFailed error messages for NEL/NSet
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/arrow_core_NonEmptyList_wrapper.scala` — type alias fallback
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlin_time_extensions.scala` — Duration named-only operators confirmed (no `def +`)
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlin_interop_uShort_relay.scala` — relay named-only operators confirmed at line 101-120
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_datetime_extensions.scala` — symbol aliases confirmed working at lines 64, 70, 112
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` lines 310-356 — explicit "Named method only" decision for relay types
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 460-486 — `buildMethodDefs` symbol alias logic for non-relay inline class operators
- `build.sbt` lines 31-34 — `parallelExecution := false` with explicit v3 note
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala`, `CodeGenerator.scala`, `WrapperGenerator.scala` — all 9 @volatile var locations
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlin_ranges_extensions.scala` — confirms ULong/UInt range receivers absent
- `kotlin/time/Duration$Companion.class` (javap) — `getSeconds-UwyO8pc` is `private final` — confirms Duration UX properties are unreachable via relay
- `.planning/PROJECT.md` — v2.2 milestone definition and validated constraints
- `.planning/v2.1-STATS.md` — baseline skip counts, deferred gaps, gate thresholds

---
*Feature research for: kettle v2.2 Operator Symbols + Arrow Parity milestone*
*Researched: 2026-04-18*
