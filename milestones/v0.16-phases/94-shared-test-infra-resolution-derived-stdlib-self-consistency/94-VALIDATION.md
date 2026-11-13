---
phase: 94
slug: shared-test-infra-resolution-derived-stdlib-self-consistency
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-20
---

# Phase 94 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

> **Planning-time corrections (2026-10-20, superseding parts of the research-derived draft):**
> 1. The STDLIB-01 consumer proof lives in **kettle-testkit** (`DerivedStdlibSelfConsistencyTest`), not
>    kettle-runtime: `:kettle-runtime:compileTestScala` is a standing pre-existing compile failure (Continuation
>    SPI mismatch, reproduced byte-for-byte in the v0.15 closing gate), so no kettle-runtime test task runs. The
>    draft's `./gradlew :kettle-runtime:test --tests "*ArrayDeque*"` command is superseded.
> 2. Measured at planning time: a whole-jar load scan of the current `kotlin-stdlib-derived.jar` (with
>    scala-library 3.9.0 on the loader) fails on exactly 1 of 1251 classes —
>    `IncompatibleClassChangeError: class kotlin.collections.ArrayDeque overrides final method
>    kotlin.collections.AbstractMutableList.size()I`; the real `kotlin-stdlib-2.4.20.jar` loads 994/994. This
>    scan is the generality probe (it covers every stdlib class, not one pair).
> 3. 18 kettle-testkit test files carry private copies of the same `Unit::class.java.protectionDomain` stdlib
>    lookup (same shadowing bug, outside `ConsumerJarOracle`); plan 94-01 routes them through the fixed helper
>    to satisfy SC4's "anywhere in the suite".
> 4. Plans run sequentially (01 → 02 → 03): all three run heavy kettle-testkit Gradle work in one tree.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter`) via Gradle; Scala 3 consumers compiled in-process by `ScalaOracle` (dotc 3.9.0) |
| **Config file** | None dedicated; each module's `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "*ConsumerJarOracleKotlinStdlibJarTest*" --rerun` (TESTINFRA-01) / `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingPassTest*" --rerun` + `./gradlew :kettle-testkit:test --tests "*DerivedStdlibSelfConsistencyTest*" --rerun` (STDLIB-01) |
| **Full suite command** | one module per invocation, each `--rerun --continue`: `:kettle-testkit:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-compiler-plugin:test`, `:kettle-gradle-plugin:test` |
| **Estimated runtime** | quick: ~1-3 min each; full set: ~60+ min (run in background, decide from the log's `^BUILD` line and JUnit XML) |

---

## Sampling Rate

- **After every task commit:** the quick run command for the requirement that task touches
- **After every plan:** that plan's own module run(s) — 94-01: full `:kettle-testkit:test --rerun`; 94-02: full `:kettle-tasty-emitter:test --rerun` + `DerivedStdlibSelfConsistencyTest` after `:kettle-runtime:deriveStdlibJar --rerun-tasks`
- **Before `/gsd:verify-work`:** `rm -rf ~/.kettle/consumer-cache`, `./gradlew :kettle-runtime:deriveStdlibJar --rerun-tasks` (must show the task executed, not `UP-TO-DATE`), then all five full module runs; zero `IncompatibleClassChangeError`/`overrides final method` in any JUnit XML; every failure reproduced on base `820ddc50`
- **Max feedback latency:** ~180 s per quick command

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 94-01-01 | 01 | 1 | TESTINFRA-01 | unit (RED) | `./gradlew :kettle-testkit:test --tests "*ConsumerJarOracleKotlinStdlibJarTest*" --rerun` | ❌ W0 (created by this task) | ✅ green |
| 94-01-02 | 01 | 1 | TESTINFRA-01 | unit (GREEN) | `./gradlew :kettle-testkit:test --tests "*ConsumerJarOracleKotlinStdlibJarTest*" --tests "*ConsumerJarOracleSmokeTest*" --rerun` | ✅ after 94-01-01 | ✅ green |
| 94-01-03 | 01 | 1 | TESTINFRA-01 (SC4 suite-wide) | regression (full module) | `grep -rln "Unit::class.java.protectionDomain" kettle-testkit/src` (empty) + `./gradlew :kettle-testkit:test --rerun --continue` | ✅ | ✅ green |
| 94-02-01 | 02 | 2 | STDLIB-01 | unit + integration (RED) | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingPassTest*" --rerun` ; `./gradlew :kettle-testkit:test --tests "*DerivedStdlibSelfConsistencyTest*" --rerun` | ❌ W0 (created by this task) | ✅ green |
| 94-02-02 | 02 | 2 | STDLIB-01 | unit + integration (GREEN, fresh derivation) | `./gradlew :kettle-tasty-emitter:test --rerun` ; `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-runtime:deriveStdlibJar --rerun-tasks` ; `./gradlew :kettle-testkit:test --tests "*DerivedStdlibSelfConsistencyTest*" --rerun` ; sorted diff of pre/post `derivation-report.txt` | ✅ after 94-02-01 | ✅ green |
| 94-02-03 | 02 | 2 | STDLIB-01 (generality beyond stdlib) | measurement (throwaway, not committed) | `git status --short -- kettle-testkit/src` (empty after the throwaway probe is deleted) | n/a | ✅ green |
| 94-03-01 | 03 | 3 | TESTINFRA-01 + STDLIB-01 (SC3) | regression | `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` ; `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` | ✅ | ✅ green |
| 94-03-02 | 03 | 3 | TESTINFRA-01 + STDLIB-01 (SC4) | fresh cache-cleared module runs | six full module runs (see Full suite command) + `grep -rlE "IncompatibleClassChangeError\|overrides final method" */build/test-results` | ✅ | ✅ green |
| 94-03-03 | 03 | 3 | TESTINFRA-01 + STDLIB-01 (closure) | doc/bookkeeping greps | `git show HEAD:.planning/REQUIREMENTS.md \| grep -F "[x] **STDLIB-01**"` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleKotlinStdlibJarTest.kt` — sha256 identity of `ConsumerJarOracle.kotlinStdlibJar` vs the Gradle-resolved real stdlib, inside kettle-testkit's own test JVM (SC1) — created RED by 94-01-01
- [x] New `RuntimeBackingPassTest` cases (synthetic Base/Mid/Leaf class chains through the real `RuntimeBackingPass`) — created RED by 94-02-01
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt` — whole-jar load scan + `ArrayDeque`-through-`AbstractMutableList` Scala consumer (SC2) — created RED by 94-02-01
- [x] No new framework/config needed

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 600s per quick command
- [x] `nyquist_compliant: true` set in frontmatter

## Scope Decision

- Consumer-library classes whose final-bridge ancestor lives outside the derivation's own class directory are
  not covered by the ancestor walk. 94-02 Task 3 measured this directly: a throwaway load-scan probe swept
  3 derived real-library jars whose classes extend stdlib collections (`kotlinx-collections-immutable-jvm`
  115 classes, `koin-core-jvm` 279 classes, `kotlinx-serialization-json-jvm` 167 classes) with the real
  stdlib and sibling jars on the loader classpath — zero failures in all three. The residual risk this probe
  was built to find did not materialize in any of the three swept libraries; this is a measured zero, not an
  assumed one.
- A same-named NON-final inherited method still gets a Kettle accessor (a semantic override, no linkage
  error) — unchanged behavior, confirmed by `RuntimeBackingPassTest`'s negative-control cases (non-final,
  private-final).
- `kettle-compiler-plugin/src/test` keeps ~20 private `Class.forName("kotlin.jvm.internal.Intrinsics")
  .protectionDomain` stdlib lookups — correct today because that module's test task reorders the plain
  stdlib first, so the shadowing hazard this phase fixed in `kettle-testkit` does not occur there. A dedup
  candidate for a future phase, not this phase's bug.
- The provisional `:kettle-runtime:test --tests "*ArrayDeque*"` command named in this file's own planning-time
  correction note was superseded: `:kettle-runtime:compileTestScala` is a standing pre-existing compile
  failure (the Continuation SPI mismatch, reproduced byte-for-byte on the pre-phase base in
  `94-GATE-EVIDENCE.md`), so no `kettle-runtime` test task ever runs. The real consumer proof for STDLIB-01
  lives in `kettle-testkit`'s own `DerivedStdlibSelfConsistencyTest`.

## Sign-Off

**Approval:** approved 2026-10-21
