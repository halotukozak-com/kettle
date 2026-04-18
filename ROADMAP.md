# Roadmap: Kettle

## Milestones

- ✅ **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- ✅ **v1.1 Inline Classes** — Phases 4-7 + 5.1 (shipped 2026-04-11)
- ✅ **v2.0 Extended Coverage** — Phases 8-10 (shipped 2026-04-12)
- 🔵 **v2.1 Skip Reasons → Zero** — Phases 11-15 (active)

## Phases

<details>
<summary>✅ v1.0 Universal Generator (Phases 1-3) — SHIPPED 2026-04-10</summary>

- [x] Phase 1: Type Safety (2/2 plans) — completed 2026-04-09
- [x] Phase 2: Validation + Architecture (2/2 plans) — completed 2026-04-09
- [x] Phase 3: Universal Coverage (2/2 plans) — completed 2026-04-10

See: `.planning/milestones/v1.0-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v1.1 Inline Classes (Phases 4-7) — SHIPPED 2026-04-11</summary>

- [x] Phase 4: Detection + Registry (2/2 plans) — completed 2026-04-10
- [x] Phase 5: Wrapper Generation (2/2 plans) — completed 2026-04-10
- [x] Phase 5.1: Code Quality Review (5/5 plans) — completed 2026-04-11
- [x] Phase 6: Extension Generation (2/2 plans) — completed 2026-04-11
- [x] Phase 7: Coverage + Validation (2/2 plans) — completed 2026-04-11

See: `.planning/milestones/v1.1-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v2.0 Extended Coverage (Phases 8-10) — SHIPPED 2026-04-12</summary>

- [x] Phase 8: Result<T> Support (2/2 plans) — completed 2026-04-12
- [x] Phase 9: Chained Call Decompilation (2/2 plans) — completed 2026-04-12
- [x] Phase 10: Comparison Conditional + Regression (2/2 plans) — completed 2026-04-12

See: `.planning/milestones/v2.0-ROADMAP.md` for full details.

</details>

**v2.1 Skip Reasons → Zero (Phases 11-15):**

- [x] **Phase 11: Foundation** — ScalaBuiltinShadow wiring + DeprecatedOverload / NullableReceiver / OperatorName generation (completed 2026-04-13)
- [x] **Phase 12: Type System Boxing** — BoxingMismatch and ComparatorParam root-cause fixes (completed 2026-04-15)
- [x] **Phase 13: Facade Closure + Detection Wiring** — MissingFacadeMethod audit and OverloadConflict / PrimitiveArrayAmbiguity detection (completed 2026-04-15)
- [x] **Phase 14: InlineClassMangledMethod Proxy** — hash-mangled operator generation via reflection proxy extension (completed 2026-04-18)
- [x] **Phase 15: Success Gate** — zero avoidable skips confirmed, inherent skips documented, method count validated (completed 2026-04-18)

## Phase Details

### Phase 11: Foundation
**Goal**: The filter chain is hardened against false positives, and three independent skip categories (DeprecatedOverload, NullableReceiver, OperatorName/componentN) are converted to generated methods — eliminating ~163 avoidable skips.
**Depends on**: Phase 10 (v2.0 complete)
**Requirements**: FOUND-01, FOUND-02, FOUND-03, ANNO-01, ANNO-02, ANNO-03, NULL-01, NULL-02, NULL-03, OPER-01, OPER-02
**Success Criteria** (what must be TRUE):
  1. Skip report shows a `ScalaBuiltinShadow` category with non-zero count for Int-family receiver collisions (e.g. `toInt` on AnyVal-mapped receivers), and zero false positives on unrelated methods (e.g. `toString` on non-String receivers)
  2. Kotlin `@Deprecated` methods appear in generated output as Scala extension methods annotated `@deprecated(message, since)` — verified by searching generated source for at least one known deprecated stdlib method
  3. DeprecatedOverload count in skip report = 0 (down from ~41)
  4. No-arg extension methods on nullable receivers appear as `extension (self: ReceiverType | Null)` blocks in generated source — verified for at least one known nullable receiver
  5. NullableReceiver skip count = 0 for no-arg methods (~42 eliminated); `componentN` methods (Pair/Triple) appear in generated output; OperatorName skip count drops from ~77 toward 0 for component-related entries
**Plans:** 4/4 plans complete

Plans:
- [ ] 11-01-PLAN.md — ScalaBuiltinShadow SkipReason + filter wiring + two-section skip report
- [ ] 11-02-PLAN.md — DeprecatedOverload generation with @deprecated annotation
- [ ] 11-03-PLAN.md — NullableReceiver no-arg generation with T | Null extension blocks
- [ ] 11-04-PLAN.md — componentN generation via narrowed hasOperatorName predicate

### Phase 12: Type System Boxing
**Goal**: BoxingMismatch and ComparatorParam skips are eliminated by fixing the root cause in TypeMapper's `javaGenericContainers` set — no compilation errors are introduced and all existing tests continue to pass.
**Depends on**: Phase 11
**Requirements**: BOX-01, BOX-02, BOX-03
**Success Criteria** (what must be TRUE):
  1. BoxingMismatch skip count = 0 (down from ~4); `ClosedFloatingPointRange` and `OpenEndRange` extension methods appear in generated output
  2. ComparatorParam skip count = 0 (down from ~40); methods with `java.util.Comparator` parameters appear in generated output with correct boxed type signatures
  3. All 658 existing tests pass with zero compilation errors — no previously-stable method signatures have changed
**Plans:** 1/1 plans complete

Plans:
- [ ] 12-01-PLAN.md — Extend javaGenericContainers + remove BoxingMismatch/ComparatorParam dead filters (TDD)

### Phase 13: Facade Closure + Detection Wiring
**Goal**: MissingFacadeMethod avoidable count is reduced from ~46 to fewer than 5 via targeted JVM name mappings and inherent-skip reclassification; OverloadConflict and PrimitiveArrayAmbiguity detectors are wired so skip report shows accurate non-zero counts.
**Depends on**: Phase 12
**Requirements**: FAC-01, FAC-02, FAC-03, FAC-04, DET-01, DET-02, DET-03
**Success Criteria** (what must be TRUE):
  1. `find` and `findLast` extension methods appear in generated output (MissingFacadeMethod count drops by ~18)
  2. `maxWith` and `minWith` extension methods appear in generated output using `*OrNull` JVM variants (~4 additional methods)
  3. MissingFacadeMethod avoidable count in skip report is < 5 (down from ~46); confirmed-absent entries appear under an inherent skip category
  4. Skip report shows non-zero counts for OverloadConflict and PrimitiveArrayAmbiguity (detectors wired and emitting; true scope now visible before Phase 14 generates 238 new methods)
**Plans:** 2/2 plans complete

Plans:
- [ ] 13-01-PLAN.md — Facade closure: DeprecatedRemoved + FacadeReplacedByOrNull SkipReason cases, deprecatedRemovedMethods map extraction, find/findLast unblocked
- [ ] 13-02-PLAN.md — Detection wiring: OverloadConflict emission from dedup, PrimitiveArrayAmbiguity from BytecodeVerifier, skip report integration

### Phase 14: InlineClassMangledMethod Proxy
**Goal**: All hash-mangled operator methods on inline classes (UInt, ULong, UShort, UByte, Duration and related families) generate as Scala extension methods via runtime reflection proxy — InlineClassMangledMethod skip count drops from ~238 to 0.
**Depends on**: Phase 13
**Requirements**: MANG-01, MANG-02, MANG-03, MANG-04, MANG-05
**Success Criteria** (what must be TRUE):
  1. Hash-mangled operator names (e.g. `plus-LRDsOJo`, `minus-LRDsOJo`) appear in WrapperGenerator proxy blocks alongside `-impl` proxies — verified in generated source for at least UInt and Duration families
  2. Runtime integration tests assert correct return values for at least 3 mangled operators per inline class family (UInt, ULong, UShort, UByte, Duration) — not just compile-time presence
  3. InlineClassMangledMethod skip count = 0 (or limited to documented inherent cases); reflection lookup uses literal JVM method names (not Scala `$minus`-encoded form) and `1 + fn.parameters.size` arity offset
  4. All generated mangled-operator methods pass compile-test with zero new compilation errors
**Plans:** 1/1 plans complete

Plans:
- [ ] 14-01-PLAN.md — InlineClassMangledMethod proxy generation: widen GeneratorMain predicate, extend WrapperGenerator proxies for mangled non-impl methods, emit Scala operator symbols + Ordering givens, remove dead filter (TDD, atomic landing)

### Phase 15: Success Gate
**Goal**: Total avoidable skip count across all 4 jars = 0; every remaining skip is explicitly categorized as inherent with documented reason; generated method count meets or exceeds 1850.
**Depends on**: Phase 14
**Requirements**: GATE-01, GATE-02, GATE-03
**Success Criteria** (what must be TRUE):
  1. Skip report shows zero avoidable skips across kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io — all remaining skips appear under documented inherent categories (RawGeneric, NothingType, ObjectMethod, LambdaInnerClass, UnboundTypeParam, InternalOrUnsupported, CompileTestFailure)
  2. All 658+ existing tests pass; zero compilation errors across all 4 jars; no previously-generated methods have regressed
  3. Generated method count ≥ 1850 (verifiable from plugin stdout or test count)
**Plans:** 1/2 plans complete (15-02 gap closure pending)

Plans:
- [x] 15-01-PLAN.md — Milestone success gate: MilestoneGateTest + v2.1-STATS.md archive
- [ ] 15-02-PLAN.md — Gap closure: reclassify structural OverloadConflict + align gate test to production pipeline scope

## Progress

| Phase | Milestone | Plans Complete | Status | Completed |
|-------|-----------|----------------|--------|-----------|
| 1. Type Safety | v1.0 | 2/2 | Complete | 2026-04-09 |
| 2. Validation + Architecture | v1.0 | 2/2 | Complete | 2026-04-09 |
| 3. Universal Coverage | v1.0 | 2/2 | Complete | 2026-04-10 |
| 4. Detection + Registry | v1.1 | 2/2 | Complete | 2026-04-10 |
| 5. Wrapper Generation | v1.1 | 2/2 | Complete | 2026-04-10 |
| 5.1. Code Quality Review | v1.1 | 5/5 | Complete | 2026-04-11 |
| 6. Extension Generation | v1.1 | 2/2 | Complete | 2026-04-11 |
| 7. Coverage + Validation | v1.1 | 2/2 | Complete | 2026-04-11 |
| 8. Result<T> Support | v2.0 | 2/2 | Complete | 2026-04-12 |
| 9. Chained Call Decompilation | v2.0 | 2/2 | Complete | 2026-04-12 |
| 10. Comparison Conditional + Regression | v2.0 | 2/2 | Complete | 2026-04-12 |
| 11. Foundation | 4/4 | Complete    | 2026-04-14 | - |
| 12. Type System Boxing | 1/1 | Complete    | 2026-04-15 | - |
| 13. Facade Closure + Detection Wiring | 2/2 | Complete    | 2026-04-15 | - |
| 14. InlineClassMangledMethod Proxy | v2.1 | Complete    | 2026-04-18 | - |
| 15. Success Gate | 1/2 | Gap Closure | 2026-04-18 | - |
