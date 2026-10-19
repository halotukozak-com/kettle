---
phase: 90
slug: sweep-wave-1-json-reflective-construction
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-19
---

# Phase 90 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

> Built at planning time (2026-10-19) from `90-RESEARCH.md`'s `## Validation Architecture` and the six plans'
> `<verify><automated>` commands. Where the research was superseded by planning-time measurement (moshi-kotlin's
> factory package, exposed-core's delegated-property surface, the shared fixture source set), this file follows
> the plans, not the research. See the "Superseded by measurement" note at the top of `90-RESEARCH.md`.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Jupiter), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| **Config file** | `kettle-testkit/build.gradle.kts` (probe Configurations + `tasks.test` 3-spot wiring; no separate JUnit config file) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "*<Lib>RealLibraryConsumerProofTest*" --rerun --console=plain` |
| **Full suite command** | `./gradlew :kettle-testkit:test --rerun --console=plain` (module-scoped — NOT the full repo blanket gate, which is reserved for Phase 93's own close) |
| **Estimated runtime** | ~3-8 min per targeted proof-test run (real derivation + `scalac -Werror` + JVM); ~15-25 min for the module-scoped `:kettle-testkit:test` run |

Single Scala leg only (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`) — never add a
`-PscalaTestVersion` flag to any command this phase writes.

---

## Sampling Rate

- **After every task commit:** the targeted `--tests "*<Lib>RealLibraryConsumerProofTest*"` quick-run command
  for the library that task touches (90-01: the `reflectiveTargetFixtureJar` build + `unzip -l` check instead).
- **After every plan wave:** wave 1 (90-01, 90-02) and wave 2 (90-03, 90-04, 90-05) are each sampled by their
  own targeted proof-test runs; the module-scoped `./gradlew :kettle-testkit:test --rerun` runs once, in 90-06
  Task 2, after all four proof tests and the collision test exist.
- **Before `/gsd:verify-work`:** 90-06's cross-library collision check (`JsonReflectiveLibrariesCollisionTest`,
  ROADMAP success criterion 5) green, plus the module-scoped `:kettle-testkit:test` run with every failure
  attributed (phase regression vs reproduced on the phase base) in `90-GATE-EVIDENCE.md`.
- **Max feedback latency:** ~25 minutes (the module-scoped test run).

This phase deliberately does NOT run the full repo blanket gate (`./gradlew build --continue`) — the
milestone's grouping rationale reserves that one run for Phase 93.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 90-01-01 | 01 | 1 | COMMUNITY-03, COMMUNITY-04, COMMUNITY-05 | build (fixture source set + 3-spot wiring) | `./gradlew :kettle-testkit:reflectiveTargetFixtureJar` + `unzip -l` for `kettle/reflectivetarget/(Shape\|Circle\|Square\|Widget\|Gadget).class` + `grep -cF` for the `-Dkettle.reflectiveTargetFixture.jar=` and `inputs.files(reflectiveTargetFixtureJar)` wiring | ❌ W0 (source set created by this task) | ⬜ pending |
| 90-01-02 | 01 | 1 | COMMUNITY-04, COMMUNITY-05 | measurement / evidence | `grep -E "^FIXTURE-REFLECT-COMPAT: (COMPATIBLE\|INCOMPATIBLE)"` on `90-EVIDENCE-fixture.md` | ❌ W0 (evidence file created by this task) | ⬜ pending |
| 90-02-01 | 02 | 1 | COMMUNITY-06 | integration (real derivation, report printed before assertions) | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun --console=plain` | ❌ W0 (test class created by this task) | ⬜ pending |
| 90-02-02 | 02 | 1 | COMMUNITY-06 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML `failures="0"`/`errors="0"` + `grep -E "^EXPOSED-CORE-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `90-EVIDENCE-exposed-core.md` | ❌ W0 | ⬜ pending |
| 90-03-01 | 03 | 2 | COMMUNITY-03 | integration (real derivation, report printed before assertions) | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun --console=plain` | ❌ W0 | ⬜ pending |
| 90-03-02 | 03 | 2 | COMMUNITY-03 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML counts + `grep -E "^KOTLINX-SERIALIZATION-JSON-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `90-EVIDENCE-kotlinx-serialization-json.md` | ❌ W0 | ⬜ pending |
| 90-04-01 | 04 | 2 | COMMUNITY-04 | integration (real derivation, reified family recorded) | `./gradlew :kettle-testkit:test --tests "*JacksonModuleKotlinRealLibraryConsumerProofTest*" --rerun --console=plain` | ❌ W0 | ⬜ pending |
| 90-04-02 | 04 | 2 | COMMUNITY-04 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML counts + `grep -E "^JACKSON-MODULE-KOTLIN-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `90-EVIDENCE-jackson-module-kotlin.md` | ❌ W0 | ⬜ pending |
| 90-05-01 | 05 | 2 | COMMUNITY-05 | integration (real derivation, report printed before assertions) | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun --console=plain` | ❌ W0 | ⬜ pending |
| 90-05-02 | 05 | 2 | COMMUNITY-05 | integration (real derivation + `scalac -Werror` + JVM) | same `--tests` run + JUnit XML counts + `grep -E "^MOSHI-KOTLIN-VERDICT: (FULL PASS\|PARTIAL\|BLOCKED)$"` on `90-EVIDENCE-moshi-kotlin.md` | ❌ W0 | ⬜ pending |
| 90-06-01 | 06 | 3 | COMMUNITY-03, COMMUNITY-04, COMMUNITY-05, COMMUNITY-06 | integration (cross-library collision check) | `./gradlew :kettle-testkit:test --tests "*JsonReflectiveLibrariesCollisionTest*" --rerun --console=plain` (expects `JSON-WAVE-DUPLICATE-ENTRIES:`, `JSON-WAVE-SHARED-FACADE-PACKAGES:`, `JSON-WAVE-COMBINED-E2E:` lines) | ❌ W0 | ⬜ pending |
| 90-06-02 | 06 | 3 | COMMUNITY-03, COMMUNITY-04, COMMUNITY-05, COMMUNITY-06 | module gate + evidence | `./gradlew :kettle-testkit:test --rerun --console=plain` (failures attributed against the phase base); `grep -E "^PHASE90-GATE: "`, `grep -E "^COLLISION-CHECK: "`, `grep -c "VERDICT: "` on `90-GATE-EVIDENCE.md` | ❌ W0 (evidence file created by this task) | ⬜ pending |
| 90-06-03 | 06 | 3 | COMMUNITY-03, COMMUNITY-04, COMMUNITY-05, COMMUNITY-06 | bookkeeping / docs | grep REQUIREMENTS.md ticks + traceability rows (both `4`), ROADMAP `[x] **Phase 90:`, `jacksonTypeRef` in `docs/FEATURE_PARITY.md`, `^status: complete` in this file | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/build.gradle.kts` — one shared `reflectiveTargetFixture` plain-`kotlinc` source set +
  `Jar` task + `*Elements` configuration + 3-spot `tasks.test` wiring (`-Dkettle.reflectiveTargetFixture.jar=`),
  supplying `kettle.reflectivetarget.Shape`/`Circle`/`Square` (COMMUNITY-03) and `Widget`/`Gadget` data classes
  with a default parameter (COMMUNITY-04/05). Same mechanism as the existing `defaultBridgeFixture` precedent;
  the shared source set is a recorded departure from `89-ACCEPTANCE-TEMPLATE.md` §8.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt` — COMMUNITY-06
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` — COMMUNITY-03
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JacksonModuleKotlinRealLibraryConsumerProofTest.kt` — COMMUNITY-04
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` — COMMUNITY-05
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JsonReflectiveLibrariesCollisionTest.kt` — ROADMAP success criterion 5 (cross-library collision check)

No test framework install needed — `kettle-testkit:test` and JUnit 5 are already fully configured, and all
four probe Configurations were locked and wired by Phase 89.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Each `90-EVIDENCE-<lib>.md` verdict (FULL PASS / PARTIAL / BLOCKED) matches what the proof test actually pinned — not rounded up or down | COMMUNITY-03..06 | Judgment against the 4-way taxonomy and floor/scaling rule in `89-ACCEPTANCE-TEMPLATE.md`; the greps only confirm the verdict line exists | Read each evidence file's `## Evidence row` and `## Gaps found` against the test's JUnit XML and pinned tripwires; confirm every pinned gap has a matching `docs/FEATURE_PARITY.md` Known gap bullet |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (the fixture source set, the four proof tests, the collision test)
- [ ] No watch-mode flags
- [ ] Feedback latency < 25 min
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
