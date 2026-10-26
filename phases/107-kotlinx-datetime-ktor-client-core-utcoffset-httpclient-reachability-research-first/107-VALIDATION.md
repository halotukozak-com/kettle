---
phase: 107
slug: kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-26
---

# Phase 107 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle |
| **Config file** | `kettle-testkit/build.gradle.kts` (test task wiring; `kotlinxDatetimeProbe`/`ktorClientCoreProbe` Configurations already declared and wired — no new Gradle edit needed) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --tests "*KtorClientCoreRealLibraryConsumerProofTest*" --rerun` |
| **Full suite command** | `./gradlew build --continue` (single Scala leg; `kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`) |
| **Estimated runtime** | ~1-2 minutes targeted; ~50-60 minutes full gate |

---

## Sampling Rate

- **After every task commit:** Run the quick run command above, targeted `--tests` on the touched file(s), `--rerun`
- **After every plan wave:** Full `KotlinxDatetimeConsumerProofTest`/`KtorClientCoreRealLibraryConsumerProofTest` runs plus the broader KMP-related suite sweep (`*ExpectActual*`, `*AtomicfuRealLibraryConsumerProofTest*`, `*SerializationCoreRealLibraryConsumerProofTest*`)
- **Before `/gsd:verify-work`:** Full `:kettle-testkit:test --rerun` module gate in a clean detached worktree, every failure reproduced on base `a0f06d13` (Phase 107 changes only `kettle-testkit/src/test/**`, `docs/`, `.planning/`, so no other module's inputs change; see 107-02's gate-scope Scope Decision)
- **Max feedback latency:** ~120 seconds for the quick run

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 107-01-01 | 01 | 1 | DATETIME-01 | integration (GREEN-first fixture + skip-list pin) | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxDatetimeConsumerProofTest*" --rerun` | ❌ W0 — new folder `kotlinx-datetime-utcoffset-factory-arities` + new method | ⬜ pending |
| 107-01-02 | 01 | 1 | DATETIME-01 | integration (GREEN-first fixture + 2 tripwires) | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ❌ W0 — three new `ktor-client-core-httpclient-*` folders | ⬜ pending |
| 107-02-01 | 02 | 2 | DATETIME-01 | integration (regression sweep + testkit module gate, base attribution) | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --tests "*KtorClientCoreRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --tests "*ExpectActual*" --tests "*AtomicfuRealLibraryConsumerProofTest*" --tests "*SerializationCoreRealLibraryConsumerProofTest*" --rerun` then `./gradlew :kettle-testkit:test --rerun --continue` (clean detached worktree) | ✅ existing + 107-01 files | ⬜ pending |
| 107-02-02 | 02 | 2 | DATETIME-01 | docs/bookkeeping (git checks) | `grep -nF "[x] **DATETIME-01**" .planning/REQUIREMENTS.md && git log --oneline a0f06d13..HEAD -- '*/src/main/*' \| grep -c 107` (must print 0) | n/a | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `consumerFixtures/kotlinx-datetime-utcoffset-factory-arities/` (fixture folder) plus one skip-list pin method and the appended KDoc note in `KotlinxDatetimeConsumerProofTest.kt` — pinning the measured `UtcOffset()`/`UtcOffset(Int)`/`UtcOffset(Int,Int)`/`UtcOffset(Int,Int,Int)` round trip against the real `kotlinx-datetime-jvm:0.8.0` jar (GREEN-first — proving already-working behavior per Phase 106's side effect, not fixing a bug), plus a dated correction appended to the class KDoc noting the old cross-facade collision finding no longer reproduces
- [ ] (planned as fixture folders per the project's consumer-fixture convention: `consumerFixtures/ktor-client-core-httpclient-engine-factory-overload/`, `-engine-block-star-projection-gap/`, `-block-only-overload-gap/`; `KtorClientCoreRealLibraryConsumerProofTest.kt` is not edited) — new permanent coverage for the working `HttpClient(engineFactory){ block }` generic overload against the real `ktor-client-core-jvm:3.6.0` jar, plus a named tripwire (never `@Disabled`) for the two star-projection-blocked overloads citing the exact measured `scalac` fragment (`Missing type parameter for io.ktor.client.HttpClientConfig`)

*No Gradle/framework install needed — both probe Configurations already exist.*

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
