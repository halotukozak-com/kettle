---
phase: 96
slug: kotlinx-serialization-json-interface-delegation-member-exposure
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-21
---

# Phase 96 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle; kctfork in-process kotlinc 2.4.0 for synthetic fixtures; `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution |
| **Config file** | None dedicated; `configureKettlePluginTest()` in `kettle-compiler-plugin/build.gradle.kts:293`; the `kotlinxSerializationJsonProbe` configuration in `kettle-testkit/build.gradle.kts:954,1097` |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --tests "*FidelityReachDifferentialTest*" --rerun` / `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` |
| **Full suite command** | `./gradlew :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-coroutines-runtime:test --continue` |
| **Estimated runtime** | ~15 minutes measured by research for the full suite; `:kettle-runtime:compileTestScala` fails identically before and after (pre-existing, unrelated — do not try to fix it here) |

---

## Sampling Rate

- **After every task commit:** the quick run command for the files that task touches.
- **After every plan wave:** both quick commands, plus `:kettle-metadata-frontend:test`.
- **Before `/gsd:verify-work`:** the full-suite command above with the FINAL fix shape (research's Open Question 3 — all three fix parts: filter relaxation, `isOverride`, and return-type boxing — must be present together, not just the filter change alone, which research measured as actively regressive on its own). Expected result: only the pre-existing `:kettle-runtime:compileTestScala` failure. Then `git status --short` — a full testkit run writes untracked evidence files into the archived phase folders 38/39/40/40.1 (research's Pitfall 7); delete them before judging the tree clean.
- **Max feedback latency:** ~900s (15 min) for the full suite; no consumer-cache clear needed for these specific tests (every one calls `DerivedJarAssembler.assemble` directly, bypassing `DerivedJarCache`) — but clear `~/.kettle/consumer-cache` anyway before any Gradle-plugin-based validation run, per standing project convention.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 96-01-01 | 01 | 1 | SERFIX-02 (shared plain-fixture-jar helper; 3 migrated tests stay green) | refactor regression | `./gradlew :kettle-compiler-plugin:test --tests "*NothingErasureAcceptanceTest*" --tests "*KReflectTypeAcceptanceTest*" --tests "*JvmStaticObjectMemberAcceptanceTest*" --rerun` | ✅ tests exist; ✅ helper `support/PlainFixtureJar.kt` | ✅ green |
| 96-01-02 | 01 | 1 | SERFIX-02 (SC4 bare fixture, RED-first + GREEN controls) | integration (kctfork → derive → scalac -Werror → JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --rerun` | ✅ | ✅ green |
| 96-01-03 | 01 | 1 | SERFIX-02 (unit: keep / isOverride / own-box flag + negative controls; IR parity CachingRepo/IntRepo) | unit + differential | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataMemberExtraction*" --rerun` ; `./gradlew :kettle-compiler-plugin:test --tests "*FidelityReachDifferentialTest*" --rerun` | ✅ files exist, cases added | ✅ green |
| 96-02-01 | 02 | 1 | SERFIX-02 (SC1, SC2 real-jar JsonObject/JsonArray values; SC3 DefaultProbe unchanged) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` | ✅ tripwire flipped to value assertion | ✅ green |
| 96-02-02 | 02 | 1 | SERFIX-02 (no hidden DELEGATION drop on reach fixture) | regression | `./gradlew :kettle-testkit:test --tests "*FidelityReachProofTest*" --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` | ✅ tightened to isEmpty() | ✅ green |
| 96-03-01 | 03 | 2 | SERFIX-02 (fix parts 1+2: keep DELEGATION, isOverride) | unit + integration | `./gradlew :kettle-metadata-frontend:test --rerun` ; `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --rerun` | ✅ | ✅ green |
| 96-03-02 | 03 | 2 | SERFIX-02 (fix part 3: own-box descriptor flag) | unit + integration + differential | `./gradlew :kettle-metadata-frontend:test --rerun` ; `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --tests "*FidelityReachDifferentialTest*" --rerun` | ✅ | ✅ green |
| 96-03-03 | 03 | 2 | SERFIX-02 (ListIterator built-in cleanup; cross-module GREEN confirmation) | real-library + regression | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --tests "*FidelityReachProofTest*" --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` | ✅ | ✅ green |
| 96-04-01 | 04 | 3 | SERFIX-02 (phase gate, final fix shape, base attribution) | full suite | `./gradlew :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-coroutines-runtime:test :kettle-gradle-plugin:test --rerun-tasks --continue` | ✅ `96-GATE-EVIDENCE.md`, `PHASE96-GATE: PASS` | ✅ green |
| 96-04-02 | 04 | 3 | SERFIX-02 (docs disclosure) | doc grep | `grep -c "own Map-style element access is unreachable" docs/FEATURE_PARITY.md` (expect 0) | ✅ | ✅ green |
| 96-04-03 | 04 | 3 | SERFIX-02 (bookkeeping) | doc grep | `grep -F "[x] **SERFIX-02**" .planning/REQUIREMENTS.md` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*(Task IDs assigned by the planner: 4 plans, waves 1 (01, 02 — disjoint files; run in separate detached worktrees or sequentially), 2 (03, the fix), 3 (04, closing). The full-suite gate adds `:kettle-gradle-plugin:test` beyond research's sweep.)*

---

## Wave 0 Requirements

- [x] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt` — the SC4 bare fixture and consumers (`MapDeleg`, `ListDeleg`, `IntListDeleg`, `CharSeqDeleg`, `FnDeleg`, `UserIface` var, `Box<Int>`, plus `Comparator`/function-only-generic controls), written RED-first. Expected RED on baseline: the Map/List/CharSeq/Fn deleg cases fail to compile ("not a member"); `UserIface` fails on the JVM with `NoSuchMethodError uses_$eq`. Delivered in 96-01; all 12 shapes GREEN since 96-03, with `IntCellDeleg` pinned as a disclosed tripwire in 96-04.
- [x] Shared plain-fixture-jar helper in `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/` (per research's "Don't Hand-Roll" note) — the three existing private copies were migrated onto it.
- [x] New `MetadataMemberExtractionTest` cases for DELEGATION (keep / isOverride / box flag, including a negative control: a DELEGATION member returning a non-boxed primitive descriptor must NOT get the box flag). Delivered in 96-01 (D1-D7), all GREEN since 96-03.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Scope Decision

Items this phase's own research and fix deliberately left out of scope, each with its owner:

- `JsonObject`/`JsonArray` → `java.util.Map`/`List` assignability: the dropped built-in supertype classifier
  (`kotlin/collections/Map`/`List` have no classfile) stays unresolved; this phase makes the delegated
  MEMBERS reachable, not the upcast itself. Owner: Phase 99 / COLL-01.
- The `kotlin/CharSequence` and `kotlin/Function1` dropped supertype classifiers, the same mechanism as
  above but not in Phase 99's currently named classifier list. Disclosed in `docs/FEATURE_PARITY.md`, owner
  not yet assigned.
- Declared-override descriptor boxing over classfile-less built-ins (research Open Question 1): the
  own-box descriptor rule stays scoped to `MemberKind.DELEGATION` members; a directly declared override of
  the same primitive-bound-generic shape was not measured against it. Disclosed as an unmeasured follow-up
  in `docs/FEATURE_PARITY.md`.
- The `IntCellDeleg` residual (a delegated primitive-bound generic `var`'s setter): the getter side is fixed;
  the setter stays unboxed on the real JVM while the own-box flag necessarily also reaches it, because
  `KPropertyDecl` has one shared `type` field for both. Pinned as a tripwire in 96-04
  (`InterfaceDelegationMetadataPathAcceptanceTest`). Owner: a future `kettle-model` field split.
- The other real libraries whose derived surface grows under this fix (http4k, Arrow,
  kotlinx-collections-immutable, kotlinx-datetime, ktor, exposed-core, kotlinx-html, kotlin-logging) are
  covered by their existing proof suites in 96-GATE-EVIDENCE.md, all green; no new per-library tests were
  added this phase.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 600s (flagged above as ~900s for the full suite — acceptable per-task sampling stays under budget via quick commands)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-22
