---
phase: 97
slug: exposed-core-dangling-nested-type-reference-fixes
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-22
---

# Phase 97 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle; kctfork in-process kotlinc for synthetic mapper/metadata-frontend fixtures; `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the exposed-core real-library proof |
| **Config file** | None dedicated; `configureKettlePluginTest()` in `kettle-compiler-plugin/build.gradle.kts:293`; the `exposedCoreProbe` configuration in `kettle-testkit/build.gradle.kts:969-970,1103-1104` |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*" --tests "*NestedClass*" --rerun` (Fix 1) / `./gradlew :kettle-mapper:test --tests "*NestedClass*" --tests "*Visibility*" --rerun` (Fix 2) / `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` (both, real-jar proof) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick commands: a few minutes each. Full suite: comparable to Phase 95/96's measured ~15 minutes. |

---

## Sampling Rate

- **After every task commit:** Run the quick run command for the fix the task touches.
- **After every plan wave:** Run both quick commands, plus `:kettle-mapper:test` in full.
- **Before `/gsd:verify-work`:** Full suite (fresh/cache-cleared `~/.kettle/consumer-cache`) must be green.
- **Max feedback latency:** ~900 seconds (full suite).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 97-01-xx | 01 | 0 | EXPOSED-01 | unit | `./gradlew :kettle-mapper:test --tests "*NestedClassReferenceRefusal*"` | ❌ W0 | ⬜ pending |
| 97-01-xx | 01 | 0 | EXPOSED-02 | unit | `./gradlew :kettle-mapper:test --tests "*InternalNestedInterface*"` | ❌ W0 | ⬜ pending |
| 97-0x-xx | — | — | EXPOSED-01 | integration | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ✅ (flip pinned-gap test) | ⬜ pending |
| 97-0x-xx | — | — | EXPOSED-02 | integration | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ✅ (flip pinned-gap test) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact task IDs assigned by gsd-planner; this table mirrors 97-RESEARCH.md's "Phase Requirements → Test Map" and "Wave 0 Gaps" sections.)*

---

## Wave 0 Requirements

- [ ] New `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` test class (e.g. `NestedTypeReferenceRefusalAcceptanceTest.kt`) — Fix 1's RED-first contract: a same-class synthetic fixture with a refused nested enum referenced by one sibling function's parameter; asserts the whole referencing function is refused while an unrelated sibling function stays mapped.
- [ ] New `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` test class (e.g. `InternalNestedInterfaceAcceptanceTest.kt`) — Fix 2's RED-first contract: an internal nested interface implemented by a public sibling class maps cleanly (positive case); an internal nested `object` stays excluded (negative control, mirroring `Op.NULL`).

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 900s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-22 (research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`)
