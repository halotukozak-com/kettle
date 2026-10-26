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
- **Before `/gsd:verify-work`:** Full suite must be green (or only the standing, independently-reproduced pre-existing failure clusters named in the `kettle-gradle-build-hygiene` skill)
- **Max feedback latency:** ~120 seconds for the quick run

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 107-01-01 | 01 | 0 | DATETIME-01 | integration | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --rerun` | ❌ W0 — new permanent test method(s) | ⬜ pending |
| 107-01-02 | 01 | 0 | DATETIME-01 | integration | `./gradlew :kettle-testkit:test --tests "*KtorClientCoreRealLibraryConsumerProofTest*" --rerun` | ❌ W0 — new permanent test method(s) + tripwire | ⬜ pending |
| 107-01-03 | 01 | 0 | DATETIME-01 | integration (regression sweep) | `./gradlew :kettle-testkit:test --tests "*ExpectActual*" --tests "*AtomicfuRealLibraryConsumerProofTest*" --tests "*SerializationCoreRealLibraryConsumerProofTest*" --rerun` | ✅ existing files, fresh run only | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` — new permanent test method(s) pinning the measured `UtcOffset()`/`UtcOffset(Int)`/`UtcOffset(Int,Int)`/`UtcOffset(Int,Int,Int)` round trip against the real `kotlinx-datetime-jvm:0.8.0` jar (GREEN-first — proving already-working behavior per Phase 106's side effect, not fixing a bug), plus a dated correction appended to the class KDoc noting the old cross-facade collision finding no longer reproduces
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorClientCoreRealLibraryConsumerProofTest.kt` — new permanent test method(s) for the working `HttpClient(engineFactory){ block }` generic overload against the real `ktor-client-core-jvm:3.6.0` jar, plus a named tripwire (never `@Disabled`) for the two star-projection-blocked overloads citing the exact measured `scalac` fragment (`Missing type parameter for io.ktor.client.HttpClientConfig`)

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
