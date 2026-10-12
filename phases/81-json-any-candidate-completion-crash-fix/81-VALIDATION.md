---
phase: 81
slug: json-any-candidate-completion-crash-fix
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-12
---

# Phase 81 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter (`libs.junit.jupiter`), via Gradle `useJUnitPlatform()` — already wired repo-wide |
| **Config file** | `kettle-mapper/build.gradle.kts` / `kettle-testkit/build.gradle.kts` (module-local `dependencies`/`tasks.test` blocks); no separate JUnit config file |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (both Scala 3 matrix legs for `kettle-testkit` via `-Dkettle.scalaOracle.version=<3.9.0\|3.3.8>`) |
| **Estimated runtime** | ~5-10 minutes per full suite run |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"`
- **After every plan wave:** Run `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (both Scala 3 matrix legs)
- **Before `/gsd:verify-work`:** Full suite must be green, both matrix legs
- **Max feedback latency:** ~120 seconds (quick command)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 81-W0-01 | 00 | 0 | JSONCOMPLETION-01 | infra | new `http4kFormatJacksonProbe`/`http4kRealtimeCoreProbe`/`jacksonModuleKotlinProbe` Gradle configs in `kettle-testkit/build.gradle.kts` | ❌ W0 | ⬜ pending |
| 81-W0-02 | 00 | 0 | JSONCOMPLETION-01 | spike | isolated two-unit TASTY spike proving the cross-unit module-type-reference shape against a real `dotc` compile+execute cycle | ❌ W0 | ⬜ pending |
| 81-01 | 01 | 1 | JSONCOMPLETION-01 | unit | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` (new case: `.Companion`-suffix redirect, with `Either.Left`/`Ior.Both` regression pin) | ❌ W0 | ⬜ pending |
| 81-02 | 02 | 2 | JSONCOMPLETION-01 | smoke / real-JVM acceptance | new `kettle-testkit` consumer-proof test (modeled on `RequestBodyConsumerProofTest.kt`/`Http4kConsumerProofTest.kt`), RED-before/GREEN-after `Jackson.json(org.http4k.core.Body, ...)` | ❌ W0 | ⬜ pending |
| 81-03 (regression) | 02 | 2 | JSONCOMPLETION-01 | smoke | `./gradlew :kettle-testkit:test --tests "*ArrowConsumerProofTest*"` (`Either.Left`/`Ior.Both` unregressed) | ✅ exists | ⬜ pending |
| 81-04 (regression) | 02 | 2 | JSONCOMPLETION-01 | smoke | `./gradlew :kettle-testkit:test --tests "*RequestBodyConsumerProofTest*"` (BYTEARRAY-01/02 fix unregressed) | ✅ exists | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/build.gradle.kts` — add `http4kFormatJacksonProbe`/`http4kRealtimeCoreProbe`/
      `jacksonModuleKotlinProbe` Gradle configurations, mirroring the existing `okhttpProbe` pattern exactly.
      None of these four real jars (`http4k-format-jackson`, `http4k-format-core`, `http4k-realtime-core`,
      `jackson-module-kotlin`, all 6.58.0.0) are resolved by any existing configuration today.
- [ ] Isolated two-unit TASTY spike (synthetic fixture + real `dotc` round-trip) proving the exact cross-unit
      module-type-reference shape for an EXTERNAL reference to a companion's module type, BEFORE wiring any
      fix into `Scala3TypeMapping`/`Scala3TreePickler` production code.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-12
