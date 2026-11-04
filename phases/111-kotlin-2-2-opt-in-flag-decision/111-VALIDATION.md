---
phase: 111
slug: kotlin-2-2-opt-in-flag-decision
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-11-04
---

# Phase 111 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (`useJUnitPlatform()` via `configureKettlePluginTest()`, unchanged by this phase) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:testKt22 --tests 'ContextParameterAcceptanceTest' --rerun` (once the task exists) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:testKt22 --rerun` (background + bounded poll, per `kettle-gradle-build-hygiene`) |
| **Estimated runtime** | Several minutes per line; this phase re-verifies 5 existing lines (19/20/21/24/default) plus the new 22, ~6 real builds total |

---

## Sampling Rate

- **Per task commit (line wiring step):** After adding the `line = "22"` call site, `./gradlew
  :kettle-compiler-plugin:testKt22 --rerun` once for the first real signal.
- **Per task commit (flag-threading step):** After implementing the system-property gate and the six helper
  edits, re-run `testKt22` (flag on) AND `testKt19`/`testKt20`/`testKt21`/`testKt24`/default `test` (flag
  off for all), diffing each of the latter five against its own pre-change baseline — the flag must be a
  no-op for every line except kt22.
- **Per wave merge / phase gate:** Re-run all now-five lines (19/20/21/22/24) plus default `test` fresh,
  citing JUnit XML counts for all in the closing summary. Re-run the configuration-cache check on at least
  `testKt22` and one other line.
- **Phase gate:** `testKt22` green (or every exclusion in `kt22.txt` carrying a real, reviewed, non-Kettle-bug
  reason), the four pre-existing lines' and default `test`'s counts unchanged, and the opt-in-flag decision
  documented in a durable, discoverable location, before `/gsd:verify-work`.
- **Max feedback latency:** Several minutes per line (real Gradle builds, ~6 total this phase) — inherent to
  this phase's nature.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 111-01-01 | 01 | 1 | KTMATRIX-03 | config | `grep -q 'kettleKotlinLine22Version=2.2.21' gradle.properties`; `grep -q kctfork-core-kt22 gradle/libs.versions.toml`; `test -f kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` | ❌ W0 | ⬜ pending |
| 111-01-02 | 01 | 1 | KTMATRIX-03 | structural (grep) | `grep -c '^registerKotlinLineTestTask(' kettle-compiler-plugin/build.gradle.kts` = 5 | ❌ until wired | ⬜ pending |
| 111-01-03 | 01 | 1 | KTMATRIX-03 | integration (first signal) | `./gradlew :kettle-compiler-plugin:testKt22 --rerun` (background, polled), JUnit XML as source of truth | ✅ after wiring | ⬜ pending |
| 111-02-01 | 02 | 2 | KTMATRIX-03 | structural (grep) + doc | `grep -n 'contextParametersFlag\|Xcontext-parameters' kettle-compiler-plugin/build.gradle.kts kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/*.kt` shows the decision recorded at the mechanism's own definition site | ❌ W0 | ⬜ pending |
| 111-02-02 | 02 | 2 | KTMATRIX-03 | integration (no regression) | fresh `--rerun` on `testKt19`/`testKt20`/`testKt21`/`testKt24`/`test` (flag off for all), diffed empty against pre-change baselines | ✅ tasks exist | ⬜ pending |
| 111-02-03 | 02 | 2 | KTMATRIX-03 | integration (flag on) | fresh `./gradlew :kettle-compiler-plugin:testKt22 --rerun` with flag threaded, JUnit XML counts recorded, `kt22.txt` populated from genuine remaining failures only | ✅ after 111-02-01 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `gradle.properties` — add `kettleKotlinLine22Version=2.2.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt22` catalog alias pinned to `0.9.0`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` — create, header-only, zero entries
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add the `line = "22"` call site (reusing `compatPre22`+
  `compatKt20` compat seams and the narrower opt-in set, confirmed byte-identical shape to 2.1.21 via jar
  inspection); add the new defaulted boolean-flag-threading parameter, opted into only by `line = "22"`
- [ ] Six test-helper files threaded with conditional `extraArgs` for `-Xcontext-parameters`:
  `ContextParameterAcceptanceTest.kt`, `ContextParameterIrProbeTest.kt`, `IrModuleExtractorTest.kt`,
  `SuspendAbiConstructionAcceptanceTest.kt`, `SuspendExtensionRuntimeRoundTripTest.kt`,
  `ResultValueClassRuntimeRoundTripTest.kt`
- [ ] One-line smoke measurement: does `kotlinc` on kt24/default error/warn/silently-accept an unrecognized
  `-Xcontext-parameters` flag (answers Open Question 2 before it can surface as confusing regression)
- [ ] Framework install: none — JUnit 5 / Gradle `Test` task infrastructure already fully in place

---

## Manual-Only Verifications

All phase behaviors have automated verification (real Gradle test task runs, grep-checked structural/config
wiring, doc-presence checks for the decision record).

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (listed above)
- [x] No watch-mode flags
- [x] Feedback latency documented as several minutes per line (real builds, ~6 total) — inherent to phase nature
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-04
