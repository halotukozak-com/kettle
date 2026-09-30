---
phase: 65
slug: kettle-coroutines-runtime-module-real-type-bindings
status: gate-pending
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-30
---

# Phase 65 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, matching `kettle-runtime`'s existing dual Kotlin+Scala test-source setup |
| **Config file** | `kettle-coroutines-runtime/build.gradle.kts` (does not exist yet — Wave 0) |
| **Quick run command** | `./gradlew :kettle-coroutines-runtime:test` (once the module exists) |
| **Full suite command** | `./gradlew check` (both Scala matrix legs) |
| **Estimated runtime** | A few minutes for the module set; full `blanket-gate.sh` for closing |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-coroutines-runtime:test :kettle-runtime:checkRuntimePurity`
- **After every plan wave:** `./gradlew check` (full suite, both legs)
- **Before `/gsd:verify-work`:** full suite green + `checkRuntimePurity` green + `git diff --stat -- kettle-runtime/build.gradle.kts` empty-output proof
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 65-01-01 | 65-01 | 1 | COROUTINES-02 (`@JvmStatic` object-member mapper fix, RED) | unit + acceptance | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test --tests '*JvmStaticObjectMember*'` | ✅ `JvmStaticObjectMemberMappingTest.kt`, `JvmStaticObjectMemberAcceptanceTest.kt` | ✅ green (commit `59d8daa2`) |
| 65-01-02 | 65-01 | 1 | COROUTINES-02 (`@JvmStatic` object-member mapper fix, GREEN — `KPropertyDecl.jvmGetterIsStatic` both front-ends) | unit + acceptance, real kotlinc→Kettle→scalac→JVM | same as above, both front-ends, plus a direct INVOKESTATIC bytecode assertion | ✅ `KotlinDecls.kt`, `MetadataClassExtractor.kt`, `IrModuleExtractor.kt`, `KotlinToScala3Mapper.kt` | ✅ green (commit `daa2ac80`) |
| 65-02-01 | 65-02 | 1 | COROUTINES-02 (module exists; `checkRuntimePurity` still passes unmodified) | integration (Gradle build-level) | `./gradlew :kettle-runtime:checkRuntimePurity`; `git diff --stat -- kettle-runtime/build.gradle.kts` empty | ✅ `kettle-coroutines-runtime/build.gradle.kts` | ✅ green (commit `7a8ac4c7`) |
| 65-02-02 | 65-02 | 1 | COROUTINES-02 (real `Job`/`CoroutineScope`/`Deferred<T>` derive via the existing consumer pipeline, typecheck+resolve+execute on real scalac/JVM) | acceptance, real kotlinc→Kettle→scalac→JVM | `./gradlew :kettle-coroutines-runtime:test` (`CoroutineTypesTest`) | ✅ `CoroutineTypesTest.scala`, `types.scala` | ✅ green, both legs (commit `21f085ef`) |
| 65-03-01 | 65-03 | 2 | COROUTINES-02 (`Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` resolve AND execute correctly, post-`@JvmStatic` fix) | acceptance, real kotlinc→Kettle→scalac→JVM | `./gradlew :kettle-coroutines-runtime:test` (`DispatchersTest`) | ✅ `DispatchersTest.scala` | ✅ green, both legs (commit `fad252ec`) |
| 65-03-02 | 65-03 | 2 | COROUTINES-02 (INVOKESTATIC forwarder bytecode evidence + module-wide both-legs regression) | evidence (javap) + regression | `javap -c -p` on derived `Dispatchers$`; `./gradlew :kettle-coroutines-runtime:check :kettle-runtime:check` | ✅ `evidence/65-03-dispatchers-forwarders.txt` | ✅ green, both legs (commit `92bd5a9b`) |
| 65-04-01 | 65-04 | 3 | COROUTINES-02 (frozen boundary — SC1/SC3 byte-unchanged proof; targeted both-legs offline runs) | integration (Gradle build-level) + regression | `git diff --stat -- kettle-runtime/ kettle-tasty-emitter/src/main kettle-consumer/src/main`; three targeted `./gradlew --offline` invocations | ✅ `evidence/65-04-frozen-boundary.txt` | ✅ green, both legs (commit `234cce86`) |
| 65-04-02 | 65-04 | 3 | COROUTINES-02 (both-legs blanket gate + `65-GATE-EVIDENCE.md`) | full-suite regression (`./gradlew check`, both legs, ephemeral worktrees) | `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` (two attempts) | ✅ `evidence/65-04-blanket-gate.txt`, `65-GATE-EVIDENCE.md` | ⚠️ gate PENDING (environmental: Maven Central 429) — zero Phase 65 file implicated; this task's own verify command (`grep -c "^### Verdict:"`) itself green (commit `bf5afa5d`) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky/environmental*

---

## Wave 0 Requirements

- [x] `kettle-coroutines-runtime/build.gradle.kts` — new module: `scala` + `id("org.jetbrains.kotlin.jvm")`
      plugins, `implementation(project(":kettle-runtime"))`,
      `implementation(libs.kotlinx.coroutines.core.jvm)` (new version-catalog entry), a phase-owned
      slice-derivation Gradle task (shells out to `dev.kettle.consumer.ConsumerMain` via `ExecOperations`,
      mirroring `KettleDerivedJarTransform`'s own out-of-process pattern). — built 65-02 (`7a8ac4c7`).
- [x] `settings.gradle.kts` — append `"kettle-coroutines-runtime"` to `include(...)`. — built 65-02.
- [x] `gradle/libs.versions.toml` — new `kotlinxCoroutinesCore = "1.8.0"` version + library alias. — built
      65-02; comment cleaned up of a planning-doc citation by 65-04 Task 1 (`234cce86`).
- [x] A new acceptance test class covering `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers` real-scalac +
      real-JVM proof — built as `CoroutineTypesTest.scala` (65-02) + `DispatchersTest.scala` (65-03).
- [x] A hand-built slice jar (`Job`/`CoroutineScope`/`Deferred`/`Dispatchers` + `$DefaultImpls`/`$Key`) from
      the real cached `kotlinx-coroutines-core-jvm-1.8.0.jar` — deriving the WHOLE jar in one call throws
      (`IllegalArgumentException` on an unrelated Kotlin-Multiplatform synthetic class), matching 62.1-03's
      own disclosed whole-stdlib-jar crash precedent; slice-first is required, not optional. — built as
      `DeriveKettleSlice` (65-02); the whole-jar crash itself is disclosed, not fixed, in
      `65-GATE-EVIDENCE.md`'s own Structurally open #1.
- [x] The `@JvmStatic` object-member mapper fix (`hostIsStatic` computation) — user-decided IN SCOPE this
      phase, not deferred. — built 65-01 (`59d8daa2`/`daa2ac80`).
- [x] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness are already
      wired project-wide. — confirmed true, no framework install was needed anywhere in the phase.

---

## Manual-Only Verifications

*None — every phase behavior has automated verification (real kotlinc/scalac/JVM ground-truth, matching
this project's own established ground-truth-first convention).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-30

**Closing status (2026-09-30):** All 8 tasks across 65-01..65-04 verified, 7/8 unconditionally green
(both legs where applicable), 1/8 (`65-04-02`, the both-legs blanket gate) `PENDING (environmental:
Maven Central 429)` — the same external condition independently blocking Phases 62.1/62.2/63's own
closing gates today. See `65-GATE-EVIDENCE.md` for the full SC1-SC3 verdicts (all PASS, pre-gate) and
the gate's own two-attempt disclosure. `status: gate-pending` (not `complete`) per this project's own
"measured, not forced" bookkeeping discipline — `COROUTINES-02` stays Pending in `REQUIREMENTS.md` until
the blanket gate itself runs clean.
