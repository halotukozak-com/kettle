---
phase: 2
slug: tasty-emitter-core
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-01
---

# Phase 2 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) 5.14.4, via Gradle `useJUnitPlatform()` — same as Phase 1, already wired in `kettle-tasty-emitter/build.gradle.kts` |
| **Config file** | `kettle-tasty-emitter/build.gradle.kts` (exists; `tasks.test { useJUnitPlatform() }` already present) |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*ClassPicklerTest*"` |
| **Full suite command** | `./gradlew build --continue` |
| **Estimated runtime** | ~60-120 seconds (reuses Phase 1's in-process `dotc` round-trip harness) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :kettle-tasty-emitter:test` (fast leg)
- **After every plan wave:** Run `./gradlew build --continue` (full suite, all modules, both Scala 3 matrix legs if local `-PscalaTestVersion` override is used)
- **Before `/gsd:verify-work`:** Full suite green, AND explicitly run the round-trip test against **both** the 3.3.8 LTS leg and the 3.8.4 latest leg — EMIT-03 is specifically about the LTS floor, so the 3.3.8 leg passing is the actual acceptance bar, not just whichever leg is the local default
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 02-01-01 | 01 | TBD | EMIT-03 | unit (header-byte assertion) | `./gradlew :kettle-tasty-emitter:test --tests "*TastyHeaderVersionTest*"` | ❌ W0 | ⬜ pending |
| 02-01-02 | 01 | TBD | EMIT-01 | unit/integration | `./gradlew :kettle-tasty-emitter:test --tests "*MinimalClassRoundTripTest*"` | ❌ W0 | ⬜ pending |
| 02-01-03 | 01 | TBD | EMIT-02 | unit (tasty-query lookup) + integration | `./gradlew :kettle-tasty-emitter:test --tests "*StdlibSymbolsTest*"` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact plan/wave/task breakdown TBD — filled in once gsd-planner creates PLAN.md files; this table sketches requirement→test-type mapping from research, not final task IDs.)*

---

## Wave 0 Requirements

- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt` — hardcoded `(28, 3, 0)` constants, covers EMIT-03 (must hardcode, not delegate to `tasty-core_3:3.8.4`'s baked-in `28/8/0` constants — confirmed version drift in 02-RESEARCH.md)
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt` + `QualifiedRef.kt` — local phase-scoped tree model, covers EMIT-01
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/ClassPickler.kt` + `TastyFileWriter.kt` — the actual pickler, covers EMIT-01
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt` — `tasty-query`-backed lookup wrapper, covers EMIT-02
- [ ] Empirical check (not a file, a task step): compile a real trivial `class Foo` via `dotc.Driver`, inspect actual parents via `tasty-query`, to ground the "minimal fixture" shape (extends `Any` vs `AnyRef` — open question)
- [ ] Empirical check: confirm whether Positions/Comments TASTY sections can be safely omitted
- [ ] Confirm `kettle-testkit`'s actual `ScalaOracle`/`TastyInspector` class names/signatures once Phase 1 fully lands, before writing Phase 2 task actions that call them by name — Phase 1 was executing concurrently with this research and had not yet produced these files

*This phase builds on Phase 1's scaffolding (`kettle-tasty-emitter` module, version catalog) — no from-zero Wave 0 needed for build infrastructure, only for the emitter's own source files listed above.*

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
