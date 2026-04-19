# Requirements: Kettle v2.2

**Defined:** 2026-04-19
**Core Value:** Generator NEVER produces code that doesn't compile — and now: close v2.1 gaps discovered during real-world Ktor+Arrow validation; Scala users get idiomatic API surface for Kotlin inline classes.

## v2.2 Requirements

### Operator Symbol Investigation (SYM)

> Empirically resolve researcher contradiction: Stack says bug, Architecture blames MetadataReader, Pitfalls says widen guard, Features says structural. Run diagnostic BEFORE writing code.

- [x] **SYM-01**: Empirical `isOperator` flag diagnostic run against kotlin-stdlib — count how many mangled operators have `fn.isOperator = true` vs `false`
- [x] **SYM-02**: Decision recorded in SUMMARY.md: structural (close) OR bug (identify fix site)
- [x] **SYM-03**: If bug: implement fix + add test that greps generated source for `def \+` on at least one non-relay inline class

### Duration Scala-side UX (DUR)

> Zero generator changes. Hand-written extensions in `runtime/` module delegate to already-generated `toDuration(DurationUnit)`.

- [ ] **DUR-01**: `Long.milliseconds` / `Long.seconds` / `Long.minutes` / `Long.hours` / `Long.days` / `Long.microseconds` / `Long.nanoseconds` extensions
- [ ] **DUR-02**: Same 7 extensions for `Int` receiver
- [ ] **DUR-03**: Same 7 extensions for `Double` receiver
- [ ] **DUR-04**: Extensions live in `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` (or similar), delegate to generated `toDuration(DurationUnit.X)`
- [ ] **DUR-05**: Usage test in `runtime/src/test` asserts `500.milliseconds` returns a valid `Duration` relay value (Long underlying)

### Arrow NEL/NSet Wrapper Fix (NEL)

> Root cause: `kotlin/collections/ListIterator` + `MutableListIterator` missing from TypeMapper.classNameMap → Scala can't resolve type. Plus `usesTypeParam` scoping bug for generic inline classes.

- [ ] **NEL-01**: `TypeMapper.classNameMap` gains entries: `"kotlin/collections/ListIterator"` → `"java.util.ListIterator"`, `"kotlin/collections/MutableListIterator"` → `"java.util.ListIterator"`
- [ ] **NEL-02**: `renderWrapper` in WrapperGenerator correctly threads `[E]` type param into proxy methods that reference it; `usesTypeParam` check at line 554 investigated and fixed if conservative
- [ ] **NEL-03**: `arrow.core.NonEmptyList` wrapper compiles successfully via CompileTestHarness Pass 1 (no more WrapperCompileFailed fallback to type alias)
- [ ] **NEL-04**: `arrow.core.NonEmptySet` wrapper compiles successfully
- [ ] **NEL-05**: Generated output contains ≥10 additional NEL-specific extension methods (currently pruned by compile-test)
- [ ] **NEL-06**: `Result[T]` wrapper continues passing its existing KotlinResultTest — any renderWrapper change must not regress it

### ULong/UInt Range Receiver Extensions (ULR)

> 16 extensions absent (not crashed) — `kotlin.ranges.ULongProgression`, `UIntProgression`, `ULongRange`, `UIntRange` as receiver types. Fix axis: return/param type, NOT receiver (unsupportedReceiverTypes caused 194-test regression).

- [ ] **ULR-01**: Investigation spike — compare TypeMapper deflection vs `hasConflictingKotlinClassfile` extension; document decision in ULR-decision.md
- [ ] **ULR-02**: Implement chosen approach — NEVER add to `unsupportedReceiverTypes` directly (proven regression)
- [ ] **ULR-03**: 16 receiver-type extensions on unsigned range/progression types generate successfully in kotlin_ranges_extensions.scala
- [ ] **ULR-04**: KotlinMangledOperatorsTest 32/32 still passes (no Phase 14 UByte/UShort/UInt/ULong cross-type regression)
- [ ] **ULR-05**: Generated count increases by ≥12 methods (conservative; actual target 16)

### @volatile State Refactor (STATE)

> 9 @volatile vars across WrapperGenerator (5) + BytecodeVerifier (1) + CodeGenerator (3). Mechanical refactor to return values / context threading. Enables parallel test execution.

- [ ] **STATE-01**: Introduce `WrapperResult` case class returned from `WrapperGenerator.generate()` carrying {wrapperFiles, conflictingClassProxyObjects, inlineClassPropNames, typeAliasFallback, ...}
- [ ] **STATE-02**: Introduce `GenerationContext` threaded through `CodeGenerator.generateFilesFull` carrying {skippedMethods, wrapperResult, ambiguousSkips}
- [ ] **STATE-03**: `BytecodeVerifier.verify` returns `VerificationResult` with ambiguous skips; no shared var
- [ ] **STATE-04**: All 9 `@volatile var` fields removed; `private` visibility enforced until deletion for compiler-aided callsite discovery
- [ ] **STATE-05**: All 15 test files updated to new API; `lazy val fullPipelineSkipped` pattern migrates to context-based accessor
- [ ] **STATE-06**: `Test / parallelExecution := false` removed from build.sbt
- [ ] **STATE-07**: Plugin test runtime measurably decreases under parallel execution (≥2x speedup documented)

### Success Gate (GATE)

- [ ] **GATE-01**: All 776 previously-passing tests still pass (198 plugin + 578 example)
- [ ] **GATE-02**: MilestoneGateTest thresholds preserved (avoidable count ≤ 44; may tighten to ≤ 30 if NEL fix recovers methods)
- [ ] **GATE-03**: Zero new Scala compilation errors across all 4 jars
- [ ] **GATE-04**: `sbt plugin/test` runs with `parallelExecution := true` and passes consistently (3 consecutive runs)
- [ ] **GATE-05**: Generated method count ≥ 1950 (current 1940 + ≥10 NEL recoveries + ≥12 ULong range receivers)

## v3 Requirements

### Deferred / Stretch

- **STRETCH-01**: Suspend function support (Continuation bridge) — unlocks Ktor routing, kotlinx-coroutines
- **STRETCH-02**: kotlinx-serialization plugin support
- **STRETCH-03**: Sealed Mirror types with generic type params (P, Q) — blocks some coroutines classes
- **STRETCH-04**: Maven Central publishing
- **STRETCH-05**: zip/zipWithNext Function2 bridge (2 methods)

## Out of Scope

| Feature | Reason |
|---------|--------|
| Operator symbols for relay types (Duration, unsigned scalars) | Structural collision with Int/Long built-ins — documented at WrapperGenerator.scala:355 |
| `unsupportedReceiverTypes` for ULongProgression | Proven 194-test regression; use TypeMapper deflection instead |
| New kotlin.time.Duration type-safe wrapper (not relay) | Scala 3 Dotty classfile reader limitation; relay remains the correct pattern |
| kotlin-reflect jar on classpath | Bloat; java.lang.reflect covers all needs |
| Ktor suspend routing | v3 scope — requires Continuation bridge architecture |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| SYM-01 | Phase 16 | Complete |
| SYM-02 | Phase 16 | Complete |
| SYM-03 | Phase 16 | Complete |
| DUR-01 | Phase 17 | Pending |
| DUR-02 | Phase 17 | Pending |
| DUR-03 | Phase 17 | Pending |
| DUR-04 | Phase 17 | Pending |
| DUR-05 | Phase 17 | Pending |
| NEL-01 | Phase 18 | Pending |
| NEL-02 | Phase 18 | Pending |
| NEL-03 | Phase 18 | Pending |
| NEL-04 | Phase 18 | Pending |
| NEL-05 | Phase 18 | Pending |
| NEL-06 | Phase 18 | Pending |
| ULR-01 | Phase 19 | Pending |
| ULR-02 | Phase 19 | Pending |
| ULR-03 | Phase 19 | Pending |
| ULR-04 | Phase 19 | Pending |
| ULR-05 | Phase 19 | Pending |
| STATE-01 | Phase 20 | Pending |
| STATE-02 | Phase 20 | Pending |
| STATE-03 | Phase 20 | Pending |
| STATE-04 | Phase 20 | Pending |
| STATE-05 | Phase 20 | Pending |
| STATE-06 | Phase 20 | Pending |
| STATE-07 | Phase 20 | Pending |
| GATE-01 | Phase 20 | Pending |
| GATE-02 | Phase 20 | Pending |
| GATE-03 | Phase 20 | Pending |
| GATE-04 | Phase 20 | Pending |
| GATE-05 | Phase 20 | Pending |

**Coverage:**
- v2.2 requirements: 31 total
- Mapped to phases: 31
- Unmapped: 0

---
*Requirements defined: 2026-04-19*
