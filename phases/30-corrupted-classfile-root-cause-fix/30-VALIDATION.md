---
phase: 30
slug: corrupted-classfile-root-cause-fix
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-09
---

# Phase 30 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter`), via Gradle `useJUnitPlatform()` |
| **Config file** | `kettle-testkit/build.gradle.kts` (test task wiring; `arrowCoreProbe`-style resolved-file-list injection via `-D` system properties) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"` |
| **Full suite command** | `./gradlew :kettle-testkit:test` (run once per matrix leg — `-PscalaTestVersion=3.3.8` and the default `3.8.4` — strictly sequentially, never concurrently) |
| **Estimated runtime** | ~90s per matrix leg (real Maven resolution of okhttp-jvm/okio-jvm + real scalac invocations) |

---

## Sampling Rate

- **After every task commit:** Run the quick command (`--tests` scoped to the new/changed test method).
- **After every plan wave:** Run `./gradlew :kettle-testkit:test` (default matrix leg).
- **Before `/gsd:verify-work`:** Full suite green on BOTH matrix legs (3.3.8 and 3.8.4), run sequentially.
- **Max feedback latency:** ~90 seconds (one matrix-leg run).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 30-01-0x | 01 | 0 | CORRUPT-01 | integration | `./gradlew :kettle-testkit:test --tests "*CorruptedClassfileFixtureTest*"` | ❌ W0 | ⬜ pending |
| 30-01-0x | 01 | 0 | CORRUPT-02 | integration | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"` | ❌ W0 | ⬜ pending |
| 30-0x-0x | TBD | 1+ | CORRUPT-01/02 | integration | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"` | ✅ (post-W0) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*Exact task IDs assigned by the planner; this row set is a placeholder mapping requirements to the commands that will verify them.*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/build.gradle.kts` — add an `okhttpProbe` resolvable configuration for `com.squareup.okhttp3:okhttp-jvm` (+ transitive `com.squareup.okio:okio-jvm`), mirroring the existing `arrowCoreProbe` configuration verbatim in shape; inject its resolved file list via `-Dkettle.okhttpJvm.files=...`.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt` — new file, mirroring `ArrowConsumerProofTest.kt`'s shape: derives real okhttp-jvm via the real `DerivedJarAssembler`, asserts `OkHttpClient.Builder().build()` compiles+executes via the real scalac oracle, PLUS a whole-jar sweep asserting every derived `.tasty` loads without a classfile-reader crash (CORRUPT-01 SC4).
- [ ] A new minimal synthetic Kotlin fixture (exact location TBD by the planner, likely alongside `kettle-testkit`'s other fixture sources) reproducing the minimal triggering shape (abstract class, no companion, pickled tree ending on the `ABSTRACT` tag) — the synthetic-fixture half of CORRUPT-01's regression bar.

---

## Manual-Only Verifications

*None: all phase behaviors (root-cause fix correctness, whole-jar sweep, real okhttp-jvm re-run) have automated verification via the integration tests above.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify (single-wave-0-then-fix shape)
- [x] Wave 0 covers all MISSING references (new build config, new test file, new fixture)
- [x] No watch-mode flags
- [x] Feedback latency < 90s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-09
