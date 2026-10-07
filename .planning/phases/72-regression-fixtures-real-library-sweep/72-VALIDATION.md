---
phase: 72
slug: regression-fixtures-real-library-sweep
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-07
---

# Phase 72 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module — same framework every existing Kettle test class uses |
| **Config file** | Module-level `build.gradle.kts` (`kettle-compiler-plugin`, `kettle-testkit`, `kettle-metadata-frontend`) — no new framework config needed |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<NewClass>"` / `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.<NewClass>"` |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test :kettle-metadata-frontend:test` (per-module); `scripts/blanket-gate.sh` for both-legs closing-plan gate |
| **Estimated runtime** | ~30-90s single targeted test; real-jar-resolution+derivation+scalac+JVM round trips slower than kctfork compiles — budget accordingly; full gate ~50-60 min/leg per Phase 70/71 precedent |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` filter on the new/modified class only.
- **After every plan wave:** full module suite (`:kettle-compiler-plugin:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test`).
- **Before `/gsd:verify-work`:** both-legs `scripts/blanket-gate.sh`, per Phases 70/71's own closing-plan precedent — budget for the same `--continue`-less gate-scheduler gap Phase 71 hit (supplement with direct module `test` runs per the `kettle-gate-incomplete-verification` skill if a pre-existing failure blanks out unrelated modules' JUnit XML).
- **Max feedback latency:** ~90 seconds (single targeted test).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 72-0x-* | TBD | 0/1 | KMP-02 | acceptance (compiler-plugin path, real scalac + real JVM) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.*ActualDeclarationKind*"` | ❌ W0 — new fixture class(es); harness (`KettleEmittedClasspath`/`ScalaOracle`) already exists | ⬜ pending |
| 72-0x-* | TBD | 0/1 | KMP-03 | acceptance (both paths) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.*ActualTypeAlias*"` + `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.*ActualTypeAlias*"` | ❌ W0 — compiler-plugin-path fixture new; consumer-path needs its OWN monomorphic-shape fixture (distinct from KMP-05's generic-alias fixture) | ⬜ pending |
| 72-0x-* | TBD | 0/1 | KMP-06 (SC3) | acceptance (consumer path, real JVM) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.*RealLibrary*"` | ❌ W0 — new Gradle probe configuration + new test class(es); harness (`DerivedJarAssembler`/`ConsumerJarOracle`) already exists | ⬜ pending |
| 72-0x-* | TBD | 0/1 | KMP-06 (SC4) | acceptance/regression (consumer path) | extends `KotlinxDatetimeConsumerProofTest`; coroutines may need new test — confirm via `find kettle-coroutines-runtime -iname "*Test*"` before assuming a gap | ⚠ Partial — confirm in Wave 0 | ⬜ pending |
| 72-0x-* | closing | final | KMP-02/03/06 | full gate | `./scripts/blanket-gate.sh` both legs; evidence doc written; requirement ticks | derived | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] New compiler-plugin-path fixture class(es) for SC1's six declaration kinds (class/fun/val/object/interface/annotation class) — exact file/class split is a planning decision.
- [ ] New compiler-plugin-path fixture for SC2's monomorphic `actual typealias` (does not exist yet; existing `KettleCompilation`/kctfork harness supports it, no new harness code needed).
- [ ] New consumer-path fixture for SC2's monomorphic `actual typealias` (distinct from KMP-05's existing generic-alias fixture).
- [ ] New `kettle-testkit` Gradle probe configuration resolving `atomicfu-jvm:0.33.0`/`kotlinx-serialization-core-jvm:1.11.0`/`ktor-client-core-jvm:3.6.0` (mirror the existing `kotlinxDatetimeProbe` pattern exactly).
- [ ] New consumer-path test class(es) for SC3's three real libraries — using RESEARCH.md's confirmed-safe real `actual` declaration targets (atomicfu: `AtomicRef`/`AtomicInt`/`AtomicLong`/`AtomicBoolean` class+companion, `actual fun`, `actual var`, `ReentrantLock`/`SynchronizedObject` monomorphic typealiases; ktor-client-core: `ProxyBuilder.http/socks`, `ProxyConfig.type`, `SocketTimeoutException`/`ConnectTimeoutException` — NOT `HttpClient { }`, which throws at runtime with no engine on the classpath; serialization-core: confirm ordinary public API derives unaffected, since its own `actual` surface is narrow/internal).
- [ ] Confirm whether a coroutines-specific consumer-path acceptance test already exists before planning a new one for SC4 (Open Question from RESEARCH.md).
- [ ] No new test framework/fixture infrastructure needed — both compiler-plugin-path and consumer-path harnesses already exist and are already proven.

---

## Manual-Only Verifications

*None — all four success criteria have automated verification via real scalac/real-JVM round trips.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: 100% of tasks carry automated verify
- [x] Wave 0 covers all MISSING references (fixture classes, probe configuration)
- [x] No watch-mode flags
- [x] Feedback latency < 90s for per-task sampling (full gate is a known, accepted exception at the closing plan, matching Phases 70/71's own precedent)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-07 (derived from 72-RESEARCH.md's own "## Validation Architecture" section)
