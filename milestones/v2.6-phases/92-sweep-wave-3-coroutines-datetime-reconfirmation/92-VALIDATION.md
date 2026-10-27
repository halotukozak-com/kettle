---
phase: 92
slug: sweep-wave-3-coroutines-datetime-reconfirmation
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-20
---

# Phase 92 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

> Built at planning time (2026-10-20) from `92-RESEARCH.md`'s `## Validation Architecture` and the three
> plans' `<verify><automated>` commands. Unlike Phases 90/91, both libraries start from already-shipped,
> already-real-value-asserted coverage -- this is a re-confirmation phase, not a from-scratch sweep, so each
> plan is sized smaller and the validation surface below is correspondingly narrower.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Jupiter), via TWO separate Gradle modules: `kettle-testkit:test` (datetime + the cross-library collision check) and `kettle-coroutines-runtime:test` (coroutines, its own dedicated module) |
| **Config file** | `gradle/libs.versions.toml` (92-01's one-line version-reconciliation edit); `kettle-testkit/build.gradle.kts` (probe Configurations + `tasks.test` wiring, unchanged by this phase); `kettle-coroutines-runtime/build.gradle.kts` (its own `DeriveKettleJar` task + `tasks.test` wiring, unchanged by this phase) |
| **Quick run command** | `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain` (coroutines, whole module -- already small, 5 files); `./gradlew :kettle-testkit:test --tests "*KotlinxDatetime*" --rerun --console=plain` (datetime) |
| **Full suite command** | `./gradlew :kettle-testkit:test --rerun --console=plain` AND `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain` (both module-scoped -- NOT the full repo blanket gate, which is reserved for Phase 93's own close) |
| **Estimated runtime** | ~5-10 min for the coroutines module's full suite re-run (real derivation + JVM, 5 small files); ~10-20 min for the targeted datetime proof-test run (real derivation + `scalac -Werror` + JVM, 9 methods); ~15-25 min per module for the two full module-scoped gates in 92-03 |

Single Scala leg only (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`) — never add a
`-PscalaTestVersion` flag to any command this phase writes.

---

## Sampling Rate

- **After every task commit:** the targeted quick-run command for whichever module that task touches
  (92-01's Task 1/2: `:kettle-coroutines-runtime:test --rerun`; 92-02's Task 1/2:
  `:kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --rerun`).
- **After every plan wave:** wave 1 (92-01, 92-02 — independent, disjoint files) is sampled by each plan's
  own targeted runs; both module-scoped full-suite commands run once, in 92-03 Task 2, after the collision
  test exists and both per-library plans have landed.
- **Before `/gsd:verify-work`:** 92-03's cross-library collision check (`CoroutinesDatetimeCollisionTest`,
  ROADMAP success criterion 3) green, plus both module-scoped gate runs with every failure attributed (phase
  regression vs. reproduced on the phase base) in `92-GATE-EVIDENCE.md`.
- **Max feedback latency:** ~25 minutes (the slower of the two module-scoped full-suite runs).

This phase deliberately does NOT run the full repo blanket gate (`./gradlew build --continue`) — the
milestone's grouping rationale reserves that one run for Phase 93.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 92-01-01 | 01 | 1 | COMMUNITY-11 | integration (baseline + post-bump re-run of the existing 5-file real-value-asserted suite) | `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain` | ✅ | ✅ green |
| 92-01-02 | 01 | 1 | COMMUNITY-11 | bookkeeping / evidence | `grep -E "^KOTLINX-COROUTINES-CORE-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `92-EVIDENCE-kotlinx-coroutines-core.md` | ✅ | ✅ green |
| 92-02-01 | 02 | 1 | COMMUNITY-12 | integration (real derivation + `scalac -Werror` + JVM, extending the existing file with 2 new methods) | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --rerun --console=plain` | ✅ | ✅ green |
| 92-02-02 | 02 | 1 | COMMUNITY-12 | bookkeeping / evidence | `grep -E "^KOTLINX-DATETIME-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `92-EVIDENCE-kotlinx-datetime.md` | ✅ | ✅ green |
| 92-03-01 | 03 | 2 | COMMUNITY-11, COMMUNITY-12 | integration (cross-library collision check) | `./gradlew :kettle-testkit:test --tests "*CoroutinesDatetimeCollisionTest*" --rerun --console=plain` (expects `WAVE3-DUPLICATE-ENTRIES:`, `WAVE3-SHARED-FACADE-PACKAGES:`, `WAVE3-COMBINED-E2E:` lines) | ✅ | ✅ green |
| 92-03-02 | 03 | 2 | COMMUNITY-11, COMMUNITY-12 | dual module gate + evidence | `./gradlew :kettle-testkit:test --rerun --console=plain` AND `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain` (failures attributed against the phase base); `grep -E "^PHASE92-GATE: "`, `grep -E "^COLLISION-CHECK: "`, `grep -c "VERDICT: "` on `92-GATE-EVIDENCE.md` | ✅ | ✅ green |
| 92-03-03 | 03 | 2 | COMMUNITY-11, COMMUNITY-12 | bookkeeping / docs | grep REQUIREMENTS.md ticks + traceability rows (both `2`), ROADMAP `[x] **Phase 92:`, `docs/FEATURE_PARITY.md` disclosure or no-new-gaps statement, `^status: complete` in this file | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `gradle/libs.versions.toml` — one-line `kotlinxCoroutinesCore` pin bump (1.8.0 → 1.11.0), the sole
  Gradle-touching change in this phase, scoped to 92-01 only — COMMUNITY-11
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` — 2 new
  methods extending the existing 7, exercising `kotlin.time.Instant`/`Clock` — COMMUNITY-12
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoroutinesDatetimeCollisionTest.kt` — ROADMAP
  success criterion 3 (cross-library collision check)

No test framework install needed — `kettle-testkit:test`, `kettle-coroutines-runtime:test`, and JUnit 5 are
already fully configured, and both probe Configurations need zero further Gradle wiring (already locked and
wired by Phase 89); only `gradle/libs.versions.toml`'s own catalog entry changes, and only its value, not its
shape.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Each `92-EVIDENCE-<lib>.md` verdict (FULL PASS / PARTIAL / BLOCKED) matches what the plan actually measured — not rounded up or down, and the mangled-method reachability finding (reachable or not) is recognized as a disclosed measurement outcome rather than a defect in either direction | COMMUNITY-11, COMMUNITY-12 | Judgment against the 4-way taxonomy and floor/scaling rule in `89-ACCEPTANCE-TEMPLATE.md`; the greps only confirm the verdict line exists | Read each evidence file's `## Evidence row` and `## Gaps found` against the test's JUnit XML and pinned tripwires; confirm every pinned gap (including any `ConsumerJarOracle.kotlinStdlibJar` third occurrence) has a matching `docs/FEATURE_PARITY.md` Known gap bullet or an explicit no-new-gaps statement |

---

## Scope Decision

Scope Decisions locked by `92-RESEARCH.md`/`89-ACCEPTANCE-TEMPLATE.md`, to be confirmed as applied (not
re-derived) once execution completes:

- **`exposed-core`'s own classpath-only `kotlinx-datetime-jvm:0.7.1-0.6.x-compat` sibling (divergence (a)) is
  out of scope for any re-derivation or re-smoke-testing** — it remains Phase 90's own already-closed
  classpath-only entry; this phase only records, in one sentence, that no reconciliation is needed.
- **`koin-core`'s three Touchlab `stately-*-jvm` siblings (divergence (c)) are out of scope** — already fully
  resolved by Phase 91; nothing in this phase's own two libraries touches `koin-core`.
- **`kotlin.time.Duration`'s own full public surface (beyond what is needed to construct one argument for a
  single `Instant` arithmetic call) is out of scope** — this phase measures ONE representative
  `kotlin.time.Instant`/`Clock` round trip, not an exhaustive sweep of every `kotlin.time` type.
- **Any new, never-before-measured `kotlinx-coroutines-core` API surface introduced strictly between `1.8.0`
  and `1.11.0` that none of the existing 5 test files already probes is out of scope for a brand-new
  assertion**, unless the re-run itself surfaces a regression that specifically requires one to characterize
  precisely.
- **`ConsumerJarOracle.kotlinStdlibJar`'s own shared-infrastructure bug is out of scope to fix** — any
  recurrence this phase hits is disclosed as a third confirmed occurrence (after `90-03`/`d13aa809` and
  `91-04`/`981a26fb`), worked around locally in the one new test method only.
- **`scope.coroutineContext`'s known `IncompatibleClassChangeError` (already disclosed, cited in
  `CoroutineTypesTest.scala`'s own test name, referencing `65-GATE-EVIDENCE.md`) is out of scope to
  re-investigate or fix** — this phase re-confirms the existing suite still passes as a whole, including this
  test's own typecheck-only, never-execute design; it does not reopen this pre-existing, already-disclosed
  defect.

**Confirmed as applied** (92-03 Task 3 finalization, 2026-10-20):

- `exposed-core`'s own classpath-only `kotlinx-datetime-jvm:0.7.1-0.6.x-compat` sibling (divergence (a)) was
  not re-derived or re-smoke-tested by this phase -- confirmed closed by 92-02's own "Divergence (a) closed"
  section: the sibling remains Phase 90's own already-closed classpath-only entry, and `kotlinxDatetimeProbe`'s
  independent `0.8.0` pin is the only version this phase derives/smoke-tests as "kotlinx-datetime."
- `koin-core`'s three Touchlab `stately-*-jvm` siblings (divergence (c)) were not touched -- neither of this
  phase's two libraries interacts with `koin-core`, already fully resolved by Phase 91.
- `kotlin.time.Duration`'s own full public surface was not exhaustively swept -- 92-02 measured exactly one
  representative `kotlin.time.Instant`/`Clock` round trip (Method 8) plus the one mangled-member reachability
  probe (Method 9), not every `kotlin.time` type.
- No new, never-before-measured `kotlinx-coroutines-core` API surface strictly between `1.8.0` and `1.11.0`
  was given a brand-new assertion -- the re-run surfaced zero regression, so no new characterization was
  required.
- `ConsumerJarOracle.kotlinStdlibJar`'s own shared-infrastructure bug was not fixed -- 92-02 confirmed it did
  NOT recur on this call site (a third confirmed-absent check, after `90-03`/`d13aa809` and `91-04`/`981a26fb`).
- `scope.coroutineContext`'s known `IncompatibleClassChangeError` (already disclosed, cited in
  `CoroutineTypesTest.scala`'s own test name, referencing `65-GATE-EVIDENCE.md`) was not re-investigated --
  92-01 re-confirmed the existing suite passes as a whole, including this test's own typecheck-only,
  never-execute design, without reopening the pre-existing, already-disclosed defect.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the version-catalog bump, the extended datetime proof test, the collision test)
- [x] No watch-mode flags
- [x] Feedback latency < 25 min
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-20
