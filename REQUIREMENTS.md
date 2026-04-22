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

- [x] **DUR-01**: `Long.milliseconds` / `Long.seconds` / `Long.minutes` / `Long.hours` / `Long.days` / `Long.microseconds` / `Long.nanoseconds` extensions
- [x] **DUR-02**: Same 7 extensions for `Int` receiver
- [x] **DUR-03**: Same 7 extensions for `Double` receiver
- [x] **DUR-04**: Extensions live in `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` (or similar), delegate to generated `toDuration(DurationUnit.X)`
- [x] **DUR-05**: Usage test in `runtime/src/test` asserts `500.milliseconds` returns a valid `Duration` relay value (Long underlying)

### Arrow NEL/NSet Wrapper Fix (NEL)

> Root cause: `kotlin/collections/ListIterator` + `MutableListIterator` missing from TypeMapper.classNameMap → Scala can't resolve type. Plus `usesTypeParam` scoping bug for generic inline classes.

- [x] **NEL-01**: `TypeMapper.classNameMap` gains entries: `"kotlin/collections/ListIterator"` → `"java.util.ListIterator"`, `"kotlin/collections/MutableListIterator"` → `"java.util.ListIterator"`
- [x] **NEL-02**: `renderWrapper` in WrapperGenerator correctly threads `[E]` type param into proxy methods that reference it; investigation confirmed referencesTypeParam was already correct (Plan 18-02)
- [x] **NEL-03**: `arrow.core.NonEmptyList` wrapper compiles successfully via CompileTestHarness Pass 1 (no more WrapperCompileFailed fallback to type alias) — verified NEL-A test
- [x] **NEL-04**: `arrow.core.NonEmptySet` wrapper compiles successfully — verified NEL-C test
- [x] **NEL-05**: Generated proxy method [E] threading verified for ≥3 proxy methods at different nesting depths (NEL-D test); end-to-end coverage confirmed via MilestoneGateTest (Plan 18-02)
- [x] **NEL-06**: `Result[T]` wrapper regression guard passes (NEL-E test + all existing Result[T] tests) — Plan 18-02

### ULong/UInt Range Receiver Extensions (ULR)

> 16 extensions absent (not crashed) — `kotlin.ranges.ULongProgression`, `UIntProgression`, `ULongRange`, `UIntRange` as receiver types. Fix axis: return/param type, NOT receiver (unsupportedReceiverTypes caused 194-test regression).

- [x] **ULR-01**: Investigation spike — compare TypeMapper deflection vs `hasConflictingKotlinClassfile` extension; document decision in ULR-decision.md
- [x] **ULR-02**: Implement chosen approach — NEVER add to `unsupportedReceiverTypes` directly (proven regression) — DONE: added ULongProgression+UIntProgression to `problematicReceivers` (CodeGenerator.scala:51); 0 compile errors on clean build; `unsupportedReceiverTypes` unchanged
- [ ] **ULR-03**: ~~16 receiver-type extensions on unsigned range/progression types generate successfully~~ — DEFERRED (Plan 19-02 finding): Both ULongProgression and UIntProgression trigger Dotty cyclic-reference on clean compile. Both suppressed via `problematicReceivers`. UIntRange/ULongRange never generated (no scanned extension fns). Relay-emission path needed for follow-on plan.
- [x] **ULR-04**: KotlinMangledOperatorsTest 32/32 still passes — DONE: 226/226 plugin tests pass including 133 mangled-operator tests; GATE-03 ≥1850 satisfied
- [ ] **ULR-05**: ~~Generated count increases by ≥12 methods~~ — DEFERRED with ULR-03: suppression removes methods (4→0), relay emission path required

### Skip Reason Reduction (SKIP)

> Inserted via user request after Phase 16 — the sbt post-Phase-16 clean build showed 16 avoidable + 10 mechanically-implementable skips. Reduce avoidable to 0; promote `DeprecatedRemoved` and `FacadeReplacedByOrNull` from inherent to generated via `@deprecated` redirection. Independent of Phases 17/18/19 — touches MetadataReader facade discovery + WrapperGenerator emission, not the receiver/wrapper paths above.

- [x] **SKIP-01**: `MissingFacadeClass` skips → 0. Investigate the 6 cases (StringsKt___StringsJvmKt and similar); add to facade discovery in MetadataReader or document why each is genuinely unreachable (if 0 not achievable, reclassify specific cases to a new inherent subtype with rationale)
- [x] **SKIP-02**: `MissingFacadeMethod` skips → 0. Investigate 4 cases (zip, zipWithNext, inputStream); either generate via Function2 bridge (zip cases — overlaps with STRETCH-05 deferral if genuinely impossible) or document structural block per case
- [x] **SKIP-03**: `OperatorName` skips → 0. Investigate 4 cases (get-impl, set-impl); mangled operator leakage fix (Phase 14 complementary), or reclassify with rationale
- [x] **SKIP-04**: `NullableReceiver` skips → 0 (or documented deferral). 2 cases (contentEquals). Current CONTEXT.md deferral stays valid, but explicit rationale written if we keep them. If implementing: handle `T?` receiver via Option sugar
- [x] **SKIP-05**: `DeprecatedRemoved` → generated extensions. Emit `@deprecated` method for each removed method delegating to its `replacement`. 8 cases (e.g., `max` → `maxOrNull`). Update `SkipReason.isAvoidable` for `DeprecatedRemoved` to reflect new generator behavior
- [x] **SKIP-06**: `FacadeReplacedByOrNull` → generated extensions. Emit delegating extension pointing at `*OrNull` variant. 2 cases (maxWith, minWith). Same enum update as SKIP-05
- [x] **SKIP-07**: New test `SkipReductionTest` asserts generated output contains the new `@deprecated` methods (at least 1 for each of SKIP-05/SKIP-06) and that the avoidable skip count is 0 after the fixes above
- [x] **SKIP-08**: MilestoneGateTest avoidable threshold tightens from ≤44 to ≤0 (or the post-investigation minimum if any of SKIP-01..04 documents a structural block); generated method count baseline increases by ≥10 (from DeprecatedRemoved + FacadeReplacedByOrNull emission)

### @volatile State Refactor (STATE)

> 9 @volatile vars across WrapperGenerator (5) + BytecodeVerifier (1) + CodeGenerator (3). Mechanical refactor to return values / context threading. Enables parallel test execution.

- [x] **STATE-01**: Introduce `WrapperResult` case class returned from `WrapperGenerator.generate()` carrying {wrapperFiles, conflictingClassProxyObjects, inlineClassPropNames, typeAliasFallback, ...}
- [x] **STATE-02**: Introduce `GenerationContext` threaded through `CodeGenerator.generateFilesFull` carrying {skippedMethods, wrapperResult, ambiguousSkips}
- [x] **STATE-03**: `BytecodeVerifier.verify` returns `VerificationResult` with ambiguous skips; no shared var
- [x] **STATE-04**: All 9 `@volatile var` fields removed; `private` visibility enforced until deletion for compiler-aided callsite discovery
- [x] **STATE-05**: All 15 test files updated to new API; `lazy val fullPipelineSkipped` pattern migrates to context-based accessor
- [x] **STATE-06**: `Test / parallelExecution := false` removed from build.sbt
- [x] **STATE-07**: Plugin test runtime measurably decreases under parallel execution (≥2x speedup documented)

### Success Gate (GATE)

- [x] **GATE-01**: All 776 previously-passing tests still pass (261 plugin + 578 example = 839 total, 0 failed)
- [x] **GATE-02**: MilestoneGateTest thresholds preserved (avoidable ≤ 41 post-19.1 tightening; Reduction ≥ 90%; MissingFacadeClass == 0)
- [x] **GATE-03**: Zero new Scala compilation errors across all 4 jars (sbt example/compile exits 0)
- [x] **GATE-04**: `sbt plugin/test` runs with `parallelExecution := true` and passes consistently (3 consecutive runs: 6s/8s/6s, all 261 passed, 0 failed)
- [x] **GATE-05**: Generated method count ≥ 1950 (verified by MilestoneGateTest GATE-03 + DeprecatedRedirectEmissionTest GATE-05)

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
| DUR-01 | Phase 17 | Complete |
| DUR-02 | Phase 17 | Complete |
| DUR-03 | Phase 17 | Complete |
| DUR-04 | Phase 17 | Complete |
| DUR-05 | Phase 17 | Complete |
| NEL-01 | Phase 18 | Complete |
| NEL-02 | Phase 18 | Complete |
| NEL-03 | Phase 18 | Complete |
| NEL-04 | Phase 18 | Complete |
| NEL-05 | Phase 18 | Complete |
| NEL-06 | Phase 18 | Complete |
| ULR-01 | Phase 19 | Complete |
| ULR-02 | Phase 19 | Complete |
| ULR-03 | Phase 19 | Deferred — relay emission path needed; suppression proved both UInt/ULong fail Dotty classfile reader |
| ULR-04 | Phase 19 | Complete |
| ULR-05 | Phase 19 | Deferred with ULR-03 |
| SKIP-01 | Phase 19.1 | Complete |
| SKIP-02 | Phase 19.1 | Complete |
| SKIP-03 | Phase 19.1 | Complete |
| SKIP-04 | Phase 19.1 | Complete |
| SKIP-05 | Phase 19.1 | Complete |
| SKIP-06 | Phase 19.1 | Complete |
| SKIP-07 | Phase 19.1 | Complete |
| SKIP-08 | Phase 19.1 | Complete |
| STATE-01 | Phase 20 | Complete (20-01) |
| STATE-02 | Phase 20 | Complete (20-02) |
| STATE-03 | Phase 20 | Complete (20-02) |
| STATE-04 | Phase 20 | Complete (20-02) |
| STATE-05 | Phase 20 | Complete (20-02) |
| STATE-06 | Phase 20 | Complete (20-03) |
| STATE-07 | Phase 20 | Complete (20-03) |
| GATE-01 | Phase 20 | Complete (20-03) |
| GATE-02 | Phase 20 | Complete (20-03) |
| GATE-03 | Phase 20 | Complete (20-03) |
| GATE-04 | Phase 20 | Complete (20-03) |
| GATE-05 | Phase 20 | Complete (20-03) |

**Coverage:**
- v2.2 requirements: 31 total
- Mapped to phases: 31
- Unmapped: 0

---
*Requirements defined: 2026-04-19*
