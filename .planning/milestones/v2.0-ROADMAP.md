# Roadmap: Kettle

## Milestones

- ✅ **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- ✅ **v1.1 Inline Classes** — Phases 4-7 + 5.1 (shipped 2026-04-11)
- 🚧 **v2.0 Extended Coverage** — Phases 8-10 (active)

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

### v2.0 Extended Coverage (Phases 8-10)

- [x] **Phase 8: Result<T> Support** — Generic inline class with type parameter threading
- [x] **Phase 9: Chained Call Decompilation** — Recognize and emit chained invoke bytecode patterns
- [x] **Phase 10: Comparison Conditional + Regression** — Emit comparison conditional patterns, validate full milestone (completed 2026-04-12)

## Phase Details

### Phase 8: Result<T> Support
**Goal**: Users can generate correct extension methods on `kotlin.Result<T>` receivers, with the type parameter `T` threaded through dispatch bodies and runtime-validated
**Depends on**: Phase 7 (inline class infrastructure complete)
**Requirements**: RES-01, RES-02, RES-03, RES-04
**Success Criteria** (what must be TRUE):
  1. Running the generator against kotlin-stdlib produces an `opaque type Result[T]` wrapper with factory and unwrap methods that compile cleanly
  2. Extension methods on `Result<T>` receivers in the generated output carry the `[T]` type parameter and dispatch to the correct `-impl` static method
  3. A runtime integration test calls `Result.getOrNull` and `Result.isSuccess` via the generated Scala extensions without reflection errors
  4. No new compilation errors are introduced in the existing four-jar run
**Plans:** 2 plans
Plans:
- [x] 08-01-PLAN.md — Scala 3.8.3 update + WrapperGenerator generic type support
- [x] 08-02-PLAN.md — MetadataReader/CodeGenerator type threading + runtime Result test

### Phase 9: Chained Call Decompilation
**Goal**: Users see 300+ additional generated extension methods because the inline decompiler now recognizes and emits correct Scala bodies for chained invoke bytecode patterns
**Depends on**: Phase 8
**Requirements**: CHAIN-01, CHAIN-02, CHAIN-03, CHAIN-04
**Success Criteria** (what must be TRUE):
  1. Inline functions whose bytecode consists of chained method invocations (method1().method2()) are no longer silently skipped — they appear in generated output
  2. Generated Scala bodies for chained call patterns compile cleanly through CompileTestHarness with zero new failures
  3. Total generated method count increases by at least 300 compared to the pre-Phase-9 baseline
**Plans:** 2/2 plans executed
Plans:
- [x] 09-01-PLAN.md — ChainLink visitor + ChainedCall detection + body generation
- [x] 09-02-PLAN.md — Integration test asserting method count increase and compile validation

### Phase 10: Comparison Conditional + Regression
**Goal**: Users see 100+ further generated methods from comparison conditional decompilation, and the full milestone closes with zero regressions against the v1.1 baseline
**Depends on**: Phase 9
**Requirements**: COMP-01, COMP-02, COMP-03, COMP-04, REG-01, REG-02
**Success Criteria** (what must be TRUE):
  1. Inline functions whose bytecode uses numeric comparison branches (if/else with `<`, `>`, `<=`, `>=`) are no longer skipped — they appear in generated output
  2. Generated Scala bodies for comparison conditional patterns compile cleanly through CompileTestHarness with zero new failures
  3. Total generated method count increases by at least 100 compared to the pre-Phase-10 baseline
  4. All 95 plugin tests and 538 example integration tests pass without modification
  5. Zero compilation errors across kotlin-stdlib, arrow-core, kotlinx-datetime, and kotlinx-io after all v2.0 changes
**Plans:** 2/2 plans complete
Plans:
- [ ] 10-01-PLAN.md — ComparisonConditional BodyPattern + detection + body generation + integration test
- [ ] 10-02-PLAN.md — Full milestone regression gate (sbt test across all subprojects)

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
| 10. Comparison Conditional + Regression | 2/2 | Complete    | 2026-04-12 | - |
