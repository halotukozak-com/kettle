# Roadmap: Kettle

## Milestones

- ✅ **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- ✅ **v1.1 Inline Classes** — Phases 4-7 + 5.1 (shipped 2026-04-11)
- ✅ **v2.0 Extended Coverage** — Phases 8-10 (shipped 2026-04-12)
- ✅ **v2.1 Skip Reasons → Zero** — Phases 11-15 (shipped 2026-04-19)
- ✅ **v2.2 Operator Symbols + Arrow Parity** — Phases 16-20 (shipped 2026-04-22)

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

<details>
<summary>✅ v2.1 Skip Reasons → Zero (Phases 11-15) — SHIPPED 2026-04-19</summary>

- [x] Phase 11: Foundation (4/4 plans) — completed 2026-04-14
- [x] Phase 12: Type System Boxing (1/1 plan) — completed 2026-04-15
- [x] Phase 13: Facade Closure + Detection Wiring (2/2 plans) — completed 2026-04-15
- [x] Phase 14: InlineClassMangledMethod Proxy (1/1 plan) — completed 2026-04-18
- [x] Phase 15: Success Gate (2/2 plans, 1 gap-closure) — completed 2026-04-18

See: `.planning/milestones/v2.1-ROADMAP.md` for full details.

</details>

### v2.2 Operator Symbols + Arrow Parity (Phases 16-20)

- [x] **Phase 16: Operator Symbol Verification** — Empirical investigation: does `isOperator` flag propagate correctly for mangled methods? Structural or fixable? (completed 2026-04-19)
- [x] **Phase 17: Duration Scala-side UX** — Hand-written runtime extensions enabling `500.milliseconds` / `5.seconds` / `2.hours` syntax (completed 2026-04-19)
- [x] **Phase 18: Arrow NEL/NSet Wrapper Fix** — TypeMapper classname entries + renderWrapper type-param scoping so NonEmptyList[E] wrapper compiles (completed 2026-04-19)
- [x] **Phase 19: ULong/UInt Range Receiver Extensions** — Investigation spike + safe implementation (TypeMapper deflection, never unsupportedReceiverTypes) (completed 2026-04-19)
- [x] **Phase 19.1: Skip Reason Reduction** — Inserted mid-milestone: drive avoidable skips to 0 (MissingFacadeClass/Method, OperatorName, NullableReceiver) and promote `DeprecatedRemoved` + `FacadeReplacedByOrNull` from inherent to generated `@deprecated` redirections (completed 2026-04-19)
- [x] **Phase 20: @volatile Refactor + Success Gate** — Cross-cutting state refactor enabling parallel test execution; milestone gate validates all 31 requirements (completed 2026-04-22)

## Phase Details

### Phase 16: Operator Symbol Verification
**Goal**: Empirically determine whether operator symbol aliases (+, -, *, /, %) are absent due to a fixable `isOperator` metadata flag bug or a structural relay constraint; either close the gap or implement the fix
**Depends on**: Nothing (investigation-first; self-contained)
**Requirements**: SYM-01, SYM-02, SYM-03
**Success Criteria** (what must be TRUE):
  1. A diagnostic has been run against kotlin-stdlib counting how many mangled operators have `fn.isOperator = true` vs `false` — the count is recorded
  2. A written decision exists in the planning record: either "structural — relay receivers cannot safely carry symbols without built-in collision" (closes the gap) or "bug — isOperator not propagated in MetadataReader for mangled member functions"
  3. If the decision is "bug": a fix is implemented and a test explicitly greps generated source for `def \+` on at least one non-relay inline class receiver, passing
  4. If the decision is "structural": the decision is documented and SYM-03 is marked N/A with rationale
**Plans**: 1 plan — investigation+branching verdict

Plans:
- [ ] 16-01-PLAN.md — Operator symbol verification (diagnostic → verdict → branch: structural docs OR bug fix in MetadataReader)

### Phase 17: Duration Scala-side UX
**Goal**: Scala callers can construct kotlin.time.Duration values using idiomatic numeric literals (`500.milliseconds`, `5.seconds`, `2.hours`) without touching the code generator
**Depends on**: Nothing (pure runtime module addition, no generator changes)
**Requirements**: DUR-01, DUR-02, DUR-03, DUR-04, DUR-05
**Success Criteria** (what must be TRUE):
  1. `500.milliseconds`, `5L.seconds`, `2.0.hours` all compile and return a Long-backed Duration relay value — verified by a runtime test
  2. All 7 unit extensions (nanoseconds, microseconds, milliseconds, seconds, minutes, hours, days) exist for Int, Long, and Double receivers (21 total methods)
  3. The new extensions live in `runtime/` under `kotlin/time/` or `kotlin/interop/` and delegate to the already-generated `toDuration(DurationUnit.X)` — no changes to WrapperGenerator or CodeGenerator
  4. The relay file (`kotlin_interop_duration_relay.scala`) contains no new references to `kotlin.time.*` types in any annotation or type position — verified by string search
  5. `sbt "example/compile"` passes with zero errors after the runtime additions
**Plans**: 1 plan — all 21 extensions + generous munit suite in one atomic plan (runtime-only, no generator changes)

Plans:
- [ ] 17-01-PLAN.md — Duration Scala-side UX: 21 extensions (Long/Int/Double × 7 units) + munit test suite + regression gate

### Phase 18: Arrow NEL/NSet Wrapper Fix
**Goal**: `arrow.core.NonEmptyList` and `arrow.core.NonEmptySet` produce compilable opaque type wrappers (not type alias fallbacks), unlocking the full set of their extension methods for Scala callers
**Depends on**: Nothing (isolated to TypeMapper + WrapperGenerator; independent of Phases 17, 19)
**Requirements**: NEL-01, NEL-02, NEL-03, NEL-04, NEL-05, NEL-06
**Success Criteria** (what must be TRUE):
  1. `TypeMapper.classNameMap` contains entries mapping `kotlin/collections/ListIterator` and `kotlin/collections/MutableListIterator` to `java.util.ListIterator`
  2. `arrow.core.NonEmptyList` wrapper compiles in CompileTestHarness Pass 1 — `WrapperCompileFailed` count for NonEmptyList is 0
  3. `arrow.core.NonEmptySet` wrapper compiles in CompileTestHarness Pass 1 — `WrapperCompileFailed` count for NonEmptySet is 0
  4. Generated output contains at least 10 additional NEL-specific extension methods that were previously pruned by the type alias fallback path
  5. `KotlinResultTest` still passes — `kotlin.Result[T]` wrapper continues to compile with zero `WrapperCompileFailed` entries (no renderWrapper regression)
**Plans**: 2 plans — (1) TypeMapper classNameMap addition + tests; (2) renderWrapper usesTypeParam investigation + fix with NEL/NSet/Result[T] test coverage

Plans:
- [x] 18-01-PLAN.md — TypeMapper classNameMap: add ListIterator + MutableListIterator → java.util.ListIterator entries + unit tests (NEL-01)
- [x] 18-02-PLAN.md — WrapperGenerator renderWrapper type-param scoping investigation + NEL/NSet compile-harness tests + Result[T] regression guard (NEL-02..06)

### Phase 19: ULong/UInt Range Receiver Extensions
**Goal**: Extension methods on `ULongProgression`, `ULongRange`, `UIntProgression`, and `UIntRange` receivers generate successfully without triggering the Scala 3 classfile reader crash and without regressing any existing unsigned-type operator tests
**Depends on**: Nothing (isolated to WrapperGenerator/TypeMapper receiver handling; independent of Phases 17-18)
**Requirements**: ULR-01, ULR-02, ULR-03, ULR-04, ULR-05
**Success Criteria** (what must be TRUE):
  1. An investigation spike produces a written decision: TypeMapper deflection approach OR `hasConflictingKotlinClassfile` extension — documented in ULR-decision.md; `unsupportedReceiverTypes` is explicitly NOT used
  2. `kotlin_ranges_extensions.scala` contains ≥12 new extension methods on unsigned range/progression receiver types (target 16: ~6 per Progression, ~2 per Range type)
  3. `KotlinMangledOperatorsTest` still passes all 32 tests — UByte/UShort/UInt/ULong cross-type operators are not regressed
  4. `sbt "plugin/test"` completes with zero new `InternalOrUnsupported` or `InlineClassMangledMethod` skip increases attributable to this change
**Plans**: 2 plans — (1) investigation spike + ULR-DECISION.md; (2) implement chosen option with TDD RED→GREEN + 32-test regression gate

Plans:
- [ ] 19-01-PLAN.md — Investigation spike: reproduce 3 ULongProgression compile errors, classfile probe, select option A/B/C, write ULR-DECISION.md (ULR-01)
- [ ] 19-02-PLAN.md — Implement chosen option with TDD RED→GREEN; ≥12 new receiver extensions; 32+ mangled-operator regression gate; example/compile 0 errors (ULR-02..05)

### Phase 19.1: Skip Reason Reduction
**Goal**: Avoidable skip count drops from 16 to 0 (or documented structural blockers per case), and `DeprecatedRemoved` + `FacadeReplacedByOrNull` reasons become generated `@deprecated` extensions instead of dropped methods, unlocking ~10 previously-lost methods
**Depends on**: Phase 19 (to avoid contention on receiver emission paths with ULR fixes); independent of 17/18
**Requirements**: SKIP-01, SKIP-02, SKIP-03, SKIP-04, SKIP-05, SKIP-06, SKIP-07, SKIP-08
**Success Criteria** (what must be TRUE):
  1. `AVOIDABLE SKIPS` count in the sbt-build skip summary is 0 (or each remaining non-zero bucket has a written rationale in a new `SKIP-INVESTIGATION.md`)
  2. Generated output contains ≥ 8 new `@deprecated` methods redirecting `DeprecatedRemoved` cases (e.g., `@deprecated def max(...) = maxOrNull(...).get`), and ≥ 2 methods for `FacadeReplacedByOrNull`
  3. `SkipReason.isAvoidable` semantics updated: `DeprecatedRemoved` and `FacadeReplacedByOrNull` flip from `false` → `true` AND the emission path now handles them (so they stop appearing in the skip report entirely, not just recategorized)
  4. New `SkipReductionTest` asserts generated source for at least 1 `DeprecatedRemoved` case and 1 `FacadeReplacedByOrNull` case contains the expected `@deprecated` wrapper
  5. `sbt "plugin/test" "example/compile"` passes with no new compile errors; generated method count increases by ≥ 10 vs. the post-Phase-19 baseline
**Plans**: 4 plans — (1) investigation; (2) avoidable-skip implementation; (3) DeprecatedRemoved + FacadeReplacedByOrNull emission (TDD); (4) SkipReductionTest + MilestoneGateTest threshold update

Plans:
- [ ] 19.1-01-PLAN.md — Avoidable-skip investigation producing SKIP-INVESTIGATION.md (SKIP-01..04 investigation)
- [ ] 19.1-02-PLAN.md — Avoidable-skip implementation: fix-in-place patches + isAvoidable flips per investigation (SKIP-01..04 implementation)
- [ ] 19.1-03-PLAN.md — DeprecatedRemoved + FacadeReplacedByOrNull @deprecated emission, TDD RED→GREEN (SKIP-05, SKIP-06)
- [ ] 19.1-04-PLAN.md — SkipReductionTest + MilestoneGateTest threshold tightening (SKIP-07, SKIP-08)

### Phase 20: @volatile Refactor + Success Gate
**Goal**: All 9 shared `@volatile var` singletons replaced by explicit return values and context parameters; plugin tests run with `parallelExecution := true` and pass consistently; v2.2 milestone gate validates all capability gains
**Depends on**: Phases 16, 17, 18, 19, 19.1 (state refactor must not be rebased over in-flight functional changes; gate validates everything including SKIP reductions)
**Requirements**: STATE-01, STATE-02, STATE-03, STATE-04, STATE-05, STATE-06, STATE-07, GATE-01, GATE-02, GATE-03, GATE-04, GATE-05
**Success Criteria** (what must be TRUE):
  1. `WrapperGenerator.generate()` returns a `WrapperResult` (or `WrapperContext`) carrying all 5 previously-`@volatile` maps; no `@volatile var` fields remain in `WrapperGenerator`
  2. `BytecodeVerifier.verify()` returns ambiguous skips as part of its result type; `lastAmbiguousSkips` var is deleted
  3. `CodeGenerator.generateFilesFull()` accepts `inlineBodies`, `verifiedTopLevelMethods`, and `WrapperContext` as explicit parameters and returns skipped methods alongside generated files; `lastSkippedMethods` var is deleted
  4. `Test / parallelExecution := false` is removed from `build.sbt`; `sbt "plugin/test"` with parallelism enabled passes 3 consecutive runs with identical results
  5. All 776 previously-passing tests still pass; generated method count is ≥ 1950; avoidable skip count remains ≤ 44
**Plans**: 3 plans — (1) WrapperResult + migrate WrapperGenerator @volatile vars; (2) GenerationResult + VerificationResult + migrate CodeGenerator + BytecodeVerifier @volatile vars; (3) parallel execution + v2.2 milestone gate

Plans:
- [x] 20-01-PLAN.md — WrapperResult + migrate 5 WrapperGenerator @volatile vars (STATE-01, STATE-04 partial)
- [ ] 20-02-PLAN.md — GenerationResult + VerificationResult + migrate CodeGenerator + BytecodeVerifier @volatile vars; 15+ test files updated (STATE-02, STATE-03, STATE-04 completion, STATE-05)
- [ ] 20-03-PLAN.md — Remove parallelExecution := false + 3 parallel runs + v2.2 milestone gate (STATE-06, STATE-07, GATE-01..05)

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
| 11. Foundation | v2.1 | 4/4 | Complete | 2026-04-14 |
| 12. Type System Boxing | v2.1 | 1/1 | Complete | 2026-04-15 |
| 13. Facade Closure + Detection Wiring | v2.1 | 2/2 | Complete | 2026-04-15 |
| 14. InlineClassMangledMethod Proxy | v2.1 | 1/1 | Complete | 2026-04-18 |
| 15. Success Gate | v2.1 | 2/2 | Complete | 2026-04-18 |
| 16. Operator Symbol Verification | 1/1 | Complete    | 2026-04-19 | — |
| 17. Duration Scala-side UX | 1/1 | Complete    | 2026-04-19 | — |
| 18. Arrow NEL/NSet Wrapper Fix | 1/2 | Complete    | 2026-04-19 | — |
| 19. ULong/UInt Range Receiver Extensions | 2/2 | Complete   | 2026-04-19 | — |
| 20. @volatile Refactor + Success Gate | v2.2 | Complete    | 2026-04-22 | 2026-04-22 |
