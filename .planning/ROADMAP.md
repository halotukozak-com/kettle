# Roadmap: Kettle

## Milestones

- ✅ **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- ✅ **v1.1 Inline Classes** — Phases 4-7 + 5.1 (shipped 2026-04-11)
- ✅ **v2.0 Extended Coverage** — Phases 8-10 (shipped 2026-04-12)
- ✅ **v2.1 Skip Reasons → Zero** — Phases 11-15 (shipped 2026-04-19)
- ✅ **v2.2 Operator Symbols + Arrow Parity** — Phases 16-20 (shipped 2026-04-22)
- ✅ **v2.3 Conversion Refactor + ULR Relay** — Phases 21-24 (shipped 2026-04-27)
- ✅ **v2.4 Code Quality & Cleanup** — Phases 25-28 (shipped 2026-04-28)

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

<details>
<summary>✅ v2.2 Operator Symbols + Arrow Parity (Phases 16-20) — SHIPPED 2026-04-22</summary>

- [x] Phase 16: Operator Symbol Verification (1/1 plan) — completed 2026-04-19
- [x] Phase 17: Duration Scala-side UX (1/1 plan) — completed 2026-04-19
- [x] Phase 18: Arrow NEL/NSet Wrapper Fix (2/2 plans) — completed 2026-04-19
- [x] Phase 19: ULong/UInt Range Receiver Extensions (2/2 plans) — completed 2026-04-19
- [x] Phase 19.1: Skip Reason Reduction (4/4 plans, INSERTED mid-milestone) — completed 2026-04-19
- [x] Phase 20: @volatile Refactor + Success Gate (3/3 plans) — completed 2026-04-22

See: `.planning/milestones/v2.2-ROADMAP.md` for full details.

</details>

<details>
<summary>✅ v2.3 Conversion Refactor + ULR Relay (Phases 21-24) — SHIPPED 2026-04-27</summary>

- [x] Phase 21: Collection Givens Removal (1/1 plan) — completed 2026-04-27
- [x] Phase 22: KotlinScalaConversion Typeclass (2/2 plans) — completed 2026-04-27
- [x] Phase 23: ULR Relay Emission (2/2 plans) — completed 2026-04-27
- [x] Phase 24: v2.3 Success Gate (1/1 plan) — completed 2026-04-27

See: `.planning/milestones/v2.3-ROADMAP.md` for full details.

</details>

**v2.4 Code Quality & Cleanup (Phases 25-28) — SHIPPED 2026-04-28**

- [x] **Phase 25: TypeMapper classNameMap Rule** — 1 plan (completed 2026-04-27)
- [x] **Phase 26: Boxing Ceremony Removal** — 1 plan (completed 2026-04-28)
- [x] **Phase 27: Using.resource Refactor** — 1 plan (completed 2026-04-28)
- [x] **Phase 28: v2.4 Success Gate** — 1 plan (completed 2026-04-28)

## Phase Details

_All v2.3 phase details archived to `.planning/milestones/v2.3-ROADMAP.md`._

### Phase 25: TypeMapper classNameMap Rule
**Goal**: TypeMapper derives kotlin/collections/* → java.util.* and kotlin/{Throwable,Exception,Error} → java.lang.* mappings via a package-translation function rather than hardcoded enumeration; classNameMap shrinks to ~25 language-primitive entries only
**Depends on**: Nothing (first v2.4 phase; TypeMapper is self-contained)
**Requirements**: CLEAN-CNM-01, CLEAN-CNM-02, CLEAN-CNM-03, CLEAN-CNM-04, CLEAN-CNM-05, CLEAN-CNM-06
**Success Criteria** (what must be TRUE):
  1. `grep -n "deriveCollectionMapping" plugin/src/main/scala/kotlininterop/TypeMapper.scala` returns a private def that covers kotlin/collections/* and kotlin/{Throwable,Exception,Error}
  2. `grep -c "kotlin/collections/" plugin/src/main/scala/kotlininterop/TypeMapper.scala` returns ≤ 3 (only comment/override entries remain, not the ~16 previously hardcoded mappings)
  3. `TypeMapperCollectionRuleTest` exercises the derive function: positive cases (kotlin/collections/List, MutableSet, Iterable, kotlin/Throwable) and negative cases (kotlin/Int must NOT match the rule) — all pass
  4. All pre-existing TypeMapperTest cases pass byte-identical to v2.3 baseline (rule is semantically equivalent for every migrated entry)
  5. `sbt example/clean example/compile` exits 0 and generated method count is unchanged vs v2.3 baseline
**Plans**: TBD

### Phase 26: Boxing Ceremony Removal
**Goal**: All unnecessary `Integer.valueOf` / explicit `.longValue()` / `.intValue()` / `.booleanValue()` unboxing patterns removed from plugin metadata visitors and runtime ULR relay; Scala 3 auto-boxing/unboxing relied upon at every affected site
**Depends on**: Phase 25 (shares plugin source; safer to refactor after TypeMapper stabilizes)
**Requirements**: CLEAN-BOX-01, CLEAN-BOX-02, CLEAN-BOX-03, CLEAN-BOX-04, CLEAN-BOX-05
**Success Criteria** (what must be TRUE):
  1. `grep -rn "Integer\.valueOf\|Long\.valueOf" plugin/src/main/scala/` returns 0 results
  2. `grep -n "asInstanceOf\[java\.lang\.Long\]\.longValue\(\)\|asInstanceOf\[java\.lang\.Integer\]\.intValue\(\)\|asInstanceOf\[java\.lang\.Boolean\]\.booleanValue\(\)" runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` returns 0 results (replaced with bare `.asInstanceOf[Long]`, `.asInstanceOf[Int]`, `.asInstanceOf[Boolean]`)
  3. `grep -rn "Integer\.valueOf" plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala` returns 0 results (verifies pre-v2.4 commit e23ffd0 work is present and no regression)
  4. All 986+ tests pass (`sbt test`) — no behavior change from boxing cleanup
**Plans**: TBD

### Phase 27: Using.resource Refactor
**Goal**: All 12 `try/finally x.close()` resource-management sites in the plugin replaced with `scala.util.Using.resource`; suppressed-exception safety guaranteed at every site
**Depends on**: Phase 25, Phase 26 (complete plugin source stabilization before structural refactor)
**Requirements**: CLEAN-RES-01, CLEAN-RES-02, CLEAN-RES-03, CLEAN-RES-04, CLEAN-RES-05, CLEAN-RES-06, CLEAN-RES-07, CLEAN-RES-08
**Success Criteria** (what must be TRUE):
  1. `grep -rn "finally" plugin/src/main/scala/` returns 0 results (no remaining try/finally close patterns)
  2. `grep -rn "Using\.resource\|scala\.util\.Using" plugin/src/main/scala/` returns ≥ 12 results (one per replaced site)
  3. `grep -rn "import scala\.util\.Using\|import scala\.util\.\*" plugin/src/main/scala/` confirms Using is imported (not just fully qualified) in all 6 affected files, OR all call sites use qualified `scala.util.Using.resource`
  4. `sbt plugin/compile` exits 0 with no warnings about unused imports or missing members
  5. All 986+ tests pass (`sbt test`) — Using.resource is semantically equivalent to try/finally for the resource-close path; no behavior change
**Plans**: TBD

### Phase 28: v2.4 Success Gate
**Goal**: All v2.4 cleanup requirements verified green; 3 deterministic parallel runs confirm no flakiness introduced; v2.4 milestone declared complete
**Depends on**: Phase 25, Phase 26, Phase 27
**Requirements**: GATE-01, GATE-02, GATE-03, GATE-04, GATE-05
**Success Criteria** (what must be TRUE):
  1. Three consecutive `sbt plugin/test` runs (with `parallelExecution := true`) each exit 0 and report the same test counts — confirms determinism preserved after all refactors
  2. Test count ≥ 996 (986 v2.3 baseline + ≥ 10 new TypeMapperCollectionRuleTest cases) — GATE-01 satisfied
  3. MilestoneGateTest avoidable skip count ≤ 41 — GATE-02 satisfied (pure refactor must not change skip behavior)
  4. Generated method count reported by MilestoneGateTest is unchanged vs v2.3 baseline (≥ 1950) — GATE-03 satisfied
  5. `sbt clean compile` across all 4 jars (plugin, runtime, arrow, datetime) exits 0 with zero compilation errors — GATE-05 satisfied
**Plans**: TBD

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
| 16. Operator Symbol Verification | v2.2 | 1/1 | Complete | 2026-04-19 |
| 17. Duration Scala-side UX | v2.2 | 1/1 | Complete | 2026-04-19 |
| 18. Arrow NEL/NSet Wrapper Fix | v2.2 | 2/2 | Complete | 2026-04-19 |
| 19. ULong/UInt Range Receiver Extensions | v2.2 | 2/2 | Complete | 2026-04-19 |
| 19.1. Skip Reason Reduction | v2.2 | 4/4 | Complete | 2026-04-19 |
| 20. @volatile Refactor + Success Gate | v2.2 | 3/3 | Complete | 2026-04-22 |
| 21. Collection Givens Removal | v2.3 | 1/1 | Complete | 2026-04-27 |
| 22. KotlinScalaConversion Typeclass | v2.3 | 2/2 | Complete | 2026-04-27 |
| 23. ULR Relay Emission | v2.3 | 2/2 | Complete | 2026-04-27 |
| 24. v2.3 Success Gate | v2.3 | 1/1 | Complete | 2026-04-27 |
| 25. TypeMapper classNameMap Rule | v2.4 | 1/1 | Complete | 2026-04-27 |
| 26. Boxing Ceremony Removal | v2.4 | 1/1 | Complete | 2026-04-28 |
| 27. Using.resource Refactor | v2.4 | 1/1 | Complete | 2026-04-28 |
| 28. v2.4 Success Gate | 1/1 | Complete    | 2026-04-28 | 2026-04-28 |
