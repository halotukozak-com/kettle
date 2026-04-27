# Roadmap: Kettle

## Milestones

- ✅ **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- ✅ **v1.1 Inline Classes** — Phases 4-7 + 5.1 (shipped 2026-04-11)
- ✅ **v2.0 Extended Coverage** — Phases 8-10 (shipped 2026-04-12)
- ✅ **v2.1 Skip Reasons → Zero** — Phases 11-15 (shipped 2026-04-19)
- ✅ **v2.2 Operator Symbols + Arrow Parity** — Phases 16-20 (shipped 2026-04-22)
- 🔄 **v2.3 Conversion Refactor + ULR Relay** — Phases 21-24 (in progress)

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
<summary>🔄 v2.3 Conversion Refactor + ULR Relay (Phases 21-24) — IN PROGRESS</summary>

- [ ] **Phase 21: Collection Givens Removal** — 0/1 plans
- [ ] **Phase 22: KotlinScalaConversion Typeclass** — 0/2 plans
- [x] **Phase 23: ULR Relay Emission** — 2/2 plans
- [ ] **Phase 24: v2.3 Success Gate** — 0/1 plans

</details>

## Phase Details

_v2.2 phase details archived to `.planning/milestones/v2.2-ROADMAP.md`._

---

### Phase 21: Collection Givens Removal

**Goal**: Users of the runtime module no longer encounter duplicate implicit conversions for Java ↔ Scala collections — the 6 `given Conversion[...]` entries and 3 `.toScala` extension methods for `java.util.{List,Set,Map,Iterable}` are removed from `conversions.scala`, and every example/test call site is migrated to `import scala.jdk.CollectionConverters.*` with no behavioral change.

**Depends on**: Nothing (first phase of v2.3)

**Requirements**: CONV-01, CONV-02, CONV-03, CONV-04, CONV-05, CONV-06

**Success Criteria** (what must be TRUE):
  1. `grep -n "javaListToScala\|javaSetToScala\|javaMapToScala\|javaIterableToScala" runtime/src/main/scala/kotlin/interop/conversions.scala` returns no matches
  2. `grep -rn "\.toScala" example/src` returns only non-collection usages (Pair/Triple/Sequence/Range) — no `java.util.List/Set/Map` call sites remain
  3. `sbt example/compile` exits with code 0 and zero new errors
  4. `sbt example/test` passes ≥ 839 tests (v2.2 baseline), no regressions
  5. `conversions.scala` contains a documentation comment directing callers to `scala.jdk.CollectionConverters.*` for Java collection bridging

**Plans:** 1/1 plans complete

Plans:
- [ ] 21-01-PLAN.md — RED guard + remove 6 collection givens + 3 .toScala extensions; migrate ~12 call sites in example/test (CONV-01..06)

---

### Phase 22: KotlinScalaConversion Typeclass

**Goal**: A single `trait KotlinScalaConversion[Scala, Kotlin]` declaration in `KotlinScalaConversion.scala` drives both extension methods (`.toScala`/`.toKotlin`) and both implicit `Conversion[S,K]`/`Conversion[K,S]` givens for all 6 conversion families (Pair, Triple, Function0/1/2, Sequence, IntRange, LongRange) — replacing the current 4-way scatter (2 givens + 2 extensions per type) in `conversions.scala`.

**Depends on**: Phase 21 (collection givens must be removed first; smaller `conversions.scala` is the migration target)

**Requirements**: TYPECLASS-01, TYPECLASS-02, TYPECLASS-03, TYPECLASS-04, TYPECLASS-05, TYPECLASS-06, TYPECLASS-07, TYPECLASS-08, TYPECLASS-09, TYPECLASS-10

**Success Criteria** (what must be TRUE):
  1. `runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala` exists and `grep "trait KotlinScalaConversion" KotlinScalaConversion.scala` returns 1 match
  2. `summon[KotlinScalaConversion[(Int, Int), kotlin.Pair[Integer, Integer]]]` compiles in a test; both `(1, 2).toKotlin` and `kotlin.Pair(1, 2).toScala` resolve via that single given instance
  3. `val p: kotlin.Pair[Integer, Integer] = (1, 2)` compiles (implicit `Conversion[K,S]` derived from the same instance — no separate `given Conversion` entry needed)
  4. All pre-existing `KotlinConversionsTest`, `KotlinConversionsExtendedTest`, and `KotlinFunctionConversionsTest` cases pass without modification
  5. `kotlin.Unit` decision is documented explicitly in SUMMARY: either a `KotlinScalaConversion` instance exists, or a code comment explains why `unitConversions` stays as standalone givens

**Plans:** 2/2 plans complete

Plans:
- [ ] 22-01-PLAN.md — Introduce KotlinScalaConversion trait + companion derivations; migrate Pair + Triple atomically (TYPECLASS-01..04, TYPECLASS-09 partial)
- [ ] 22-02-PLAN.md — Migrate Function0/1/2 + Sequence + IntRange + LongRange; document Unit + Map.Entry exemptions; final phase gates (TYPECLASS-05..08, TYPECLASS-09 complete, TYPECLASS-10)

---

### Phase 23: ULR Relay Emission

**Goal**: `ULongProgression`, `UIntProgression`, `ULongRange`, and `UIntRange` extension methods — suppressed in v2.2 by `problematicReceivers` because the Dotty classfile reader cannot parse `kotlin.ULong`'s inline-class metadata at compile time — are reachable from generated Scala code via a relay emission path. ≥ 12 new extension methods are accessible without removing either `ULongProgression`/`UIntProgression` from `problematicReceivers` or touching `unsupportedReceiverTypes`.

**Depends on**: Phase 21 (stable runtime surface before adding new relay types)

**Hard constraint (carries from v2.2 ULR-02)**: `unsupportedReceiverTypes` in `CodeGenerator.scala` MUST NOT be modified. Adding unsigned range/progression types there caused a 194-test regression in v2.1 and is permanently off-limits.

**Requirements**: ULR-RELAY-01, ULR-RELAY-02, ULR-RELAY-03, ULR-RELAY-04, ULR-RELAY-05, ULR-RELAY-06

**Success Criteria** (what must be TRUE):
  1. `ULR-RELAY-DECISION.md` exists in the phase directory, documents the chosen relay shape (surrogate Long/Int receiver with conversion at call site, or companion object namespace, or equivalent), and explicitly contrasts with the Phase 14 Duration relay pattern
  2. `grep -cE "def (reversed|step|contains|isEmpty)" <relay-file-or-generated-file>` returns ≥ 12 matching extension method definitions reachable via the relay path
  3. `grep "unsupportedReceiverTypes" plugin/src/main/scala/kotlininterop/CodeGenerator.scala` shows no new entries vs v2.2 baseline — the hard constraint is verifiably honored
  4. `sbt "plugin/testOnly kotlininterop.KotlinMangledOperatorsTest"` passes all 32 test cases (no regression to Phase 14 UByte/UShort/UInt/ULong cross-type operator tests)
  5. `sbt example/clean example/compile` exits with 0 errors; a new `ULongRangeRelayTest` asserts at least one ULong-range-derived call site (e.g., `(1uL..10uL)` equivalent) resolves end-to-end

**Plans:** 2/2 plans complete

Plans:
- [x] 23-01-PLAN.md — Investigation spike: characterize prior-art (Phase 14/17), inventory ≥12 stdlib methods via cellar, test feasibility of options A/B/C/D, write ULR-RELAY-DECISION.md (ULR-RELAY-01)
- [x] 23-02-PLAN.md — TDD: implement chosen relay path OR record documented deferral; surgical ≤50 line plugin diff; new ULongRangeRelayTest end-to-end (ULR-RELAY-02..06)

---

### Phase 24: v2.3 Success Gate

**Goal**: The complete v2.3 milestone is validated — all 27 requirements satisfied, generated method count strictly exceeds v2.2 baseline, parallel test execution remains deterministic, and zero compile errors persist across all 4 jars on a clean build.

**Depends on**: Phases 21, 22, 23

**Requirements**: GATE-01, GATE-02, GATE-03, GATE-04, GATE-05

**Success Criteria** (what must be TRUE):
  1. `sbt test` run three consecutive times produces identical pass/fail counts each time (deterministic parallel execution — no flakiness introduced by CONV/TYPECLASS/ULR-RELAY work)
  2. `MilestoneGateTest` reports avoidable skip count ≤ 41 (v2.2 threshold holds; CONV/TYPECLASS touch runtime only, no skip impact; ULR-RELAY may only shrink the count)
  3. Total generated method count from `MilestoneGateTest` output strictly exceeds 1950 (v2.2 baseline) — ULR-RELAY contributes ≥ 12 new methods
  4. `sbt example/clean example/compile` exits with 0 errors across runtime, arrow, datetime, and example jars
  5. Total test count ≥ 839 + (new typeclass tests) + (new ULR-RELAY tests); `sbt test` exits with code 0

**Plans**: TBD

---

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
| 21. Collection Givens Removal | 1/1 | Complete    | 2026-04-27 | - |
| 22. KotlinScalaConversion Typeclass | 2/2 | Complete    | 2026-04-27 | - |
| 23. ULR Relay Emission | 2/2 | Complete    | 2026-04-27 | - |
| 24. v2.3 Success Gate | 1/1 | Complete    | 2026-04-27 | - |
