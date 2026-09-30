---
phase: 65
slug: kettle-coroutines-runtime-module-real-type-bindings
status: approved
nyquist_compliant: true
wave_0_complete: false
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
| 65-0X-0Y | TBD | TBD | COROUTINES-02 (module exists; `checkRuntimePurity` still passes unmodified) | integration (Gradle build-level) | `./gradlew :kettle-runtime:checkRuntimePurity`; `git diff --stat -- kettle-runtime/build.gradle.kts` empty | ❌ Wave 0 — module doesn't exist yet | ⬜ pending |
| 65-0X-0Y | TBD | TBD | COROUTINES-02 (real `Job`/`CoroutineScope`/`Deferred<T>` derive via the existing consumer pipeline, typecheck+resolve+execute on real scalac/JVM) | acceptance, real kotlinc→Kettle→scalac→JVM | new acceptance test, structurally mirroring `ValueClassMemberBridgeAcceptanceTest`'s Task 2 | ❌ Wave 0 — no such test exists yet | ⬜ pending |
| 65-0X-0Y | TBD | TBD | COROUTINES-02 (`Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` resolve AND execute correctly, post-`@JvmStatic` fix) | acceptance, real kotlinc→Kettle→scalac→JVM | same acceptance class, `Dispatchers` fixture calling the previously-`NoSuchMethodError`-throwing members | ❌ Wave 0 | ⬜ pending |
| 65-0X-0Y | TBD | TBD | COROUTINES-02 (`@JvmStatic` object-member mapper fix: `hostIsStatic` now computed `true` for this shape) | unit | mapper-level test extending existing module-facade/static-dispatch test coverage | ❌ Wave 0 | ⬜ pending |
| 65-0X-0Y | TBD | TBD | COROUTINES-02 (no `kotlinx-coroutines` artifact on any of `kettle-runtime`'s four purity-guarded classpaths) | regression (existing task, re-run as evidence) | `./gradlew :kettle-runtime:checkRuntimePurity` | ✅ task already exists, unmodified | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-coroutines-runtime/build.gradle.kts` — new module: `scala` + `id("org.jetbrains.kotlin.jvm")`
      plugins, `implementation(project(":kettle-runtime"))`,
      `implementation(libs.kotlinx.coroutines.core.jvm)` (new version-catalog entry), a phase-owned
      slice-derivation Gradle task (shells out to `dev.kettle.consumer.ConsumerMain` via `ExecOperations`,
      mirroring `KettleDerivedJarTransform`'s own out-of-process pattern).
- [ ] `settings.gradle.kts` — append `"kettle-coroutines-runtime"` to `include(...)`.
- [ ] `gradle/libs.versions.toml` — new `kotlinxCoroutinesCore = "1.8.0"` version + library alias.
- [ ] A new acceptance test class covering `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers` real-scalac +
      real-JVM proof — no existing file covers this.
- [ ] A hand-built slice jar (`Job`/`CoroutineScope`/`Deferred`/`Dispatchers` + `$DefaultImpls`/`$Key`) from
      the real cached `kotlinx-coroutines-core-jvm-1.8.0.jar` — deriving the WHOLE jar in one call throws
      (`IllegalArgumentException` on an unrelated Kotlin-Multiplatform synthetic class), matching 62.1-03's
      own disclosed whole-stdlib-jar crash precedent; slice-first is required, not optional.
- [ ] The `@JvmStatic` object-member mapper fix (`hostIsStatic` computation) — user-decided IN SCOPE this
      phase, not deferred.
- [ ] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness are already
      wired project-wide.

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
