---
phase: 33
slug: multifile-class-facade-merging
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-10
---

# Phase 33 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), existing repo-wide convention |
| **Config file** | each module's own `build.gradle.kts` `tasks.test { useJUnitPlatform() }` — no new config needed |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.MetadataModuleExtractionTest"` |
| **Full suite command** | `./gradlew :kettle-metadata-frontend:test :kettle-testkit:test` (dependency-scoped; see Sampling Rate) |
| **Estimated runtime** | ~30s quick / ~5-10min full (kettle-testkit invokes real scalac via ConsumerJarOracle) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractionTest*"` (fast, no scalac invocation — pure Kettle-output unit suite per the dependency-scoped-gate rule)
- **After every plan wave:** `./gradlew :kettle-metadata-frontend:test :kettle-testkit:test`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** ~30s (quick), ~10min (full, real scalac + real JVM via ConsumerJarOracle)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 33-01-XX | 01 | 0 | MULTIFILE-01/02 | ground-truth | manual `javap`/ASM dump against real kotlinx-datetime-jvm:0.8.0 | ✅ harness proven in RESEARCH.md | ⬜ pending |
| 33-0X-XX | TBD | TBD | MULTIFILE-01 | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractionTest*"` | ✅ exists (needs edits — Pitfall 2) | ⬜ pending |
| 33-0X-XX | TBD | TBD | MULTIFILE-01 | rung-3 | new colliding-name synthetic fixture, real scalac compile, no ambiguous-import error | ❌ Wave 0 — new fixture pair | ⬜ pending |
| 33-0X-XX | TBD | TBD | MULTIFILE-02 | rung-3 | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*"` | ❌ Wave 0 — new file, mirrors `OkHttpConsumerProofTest`/`Http4kConsumerProofTest` | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Exact task IDs finalized by the planner; this table's rows are the required verification points the plan must cover.*

---

## Wave 0 Requirements

- [ ] `kotlinxDatetimeProbe` Gradle configuration in `kettle-testkit/build.gradle.kts` (mirrors `okhttpProbe`/`http4kProbe`)
- [ ] `KotlinxDatetimeEvidence.kt` (structural twin of `RequestBodyEvidence.kt`/`DataObjectEvidence.kt`)
- [ ] `.planning/phases/33-multifile-class-facade-merging/evidence/` directory
- [ ] A NEW synthetic name-colliding multi-file fixture pair (existing `UtilsA.kt`/`UtilsB.kt` do not exercise the collision — Open Question 3 from RESEARCH.md)
- [ ] `KotlinxDatetimeConsumerProofTest.kt` in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` (new file; harness already proven working in RESEARCH.md against the real jar)
- [ ] A written ground-truth doc (SC1) — real ASM/metadata dump against kotlinx-datetime-jvm:0.8.0, precedes the extraction-front-end code change

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (extraction-level unit test + rung-3 real scalac/JVM consumer proof).*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (kotlinxDatetimeProbe config, new fixture pair, new consumer-proof test, ground-truth doc)
- [ ] No watch-mode flags
- [ ] Feedback latency < 10min (bounded by real scalac/JVM rung-3 checks)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
