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
| 111-01-01 | 01 | 1 | KTMATRIX-03 | measurement (jar probe, flag smoke, default-test baseline) | `head -1 evidence/test-default-pre.txt`; `grep -E '^VERDICT:' evidence/kt22-jar-probe.txt`; `grep -cE '^(ANSWER\|UNMEASURED) ' evidence/context-parameters-flag-smoke.txt` = 3 | ❌ W0 | ⬜ pending |
| 111-01-02 | 01 | 1 | KTMATRIX-03 | config + structural + neutrality | `grep -c '^registerKotlinLineTestTask(' kettle-compiler-plugin/build.gradle.kts` = 5; `grep -cF 'kettleKotlinLine22Version=2.2.21' gradle.properties` = 1; `grep -c ': EMPTY' evidence/kt22-wiring-neutrality.txt` = 5 | ❌ W0 | ⬜ pending |
| 111-01-03 | 01 | 1 | KTMATRIX-03 | integration (first signal, flag off) | `./gradlew :kettle-compiler-plugin:testKt22 --rerun` (background, polled); `head -3 evidence/testKt22-first-run.txt`; `grep -E '^(CTXFLAG\|OTHER)=' evidence/testKt22-first-run.txt` | ✅ after 111-01-02 | ⬜ pending |
| 111-02-01 | 02 | 2 | KTMATRIX-03 | structural (grep) + doc + config cache | `grep -n contextParametersNeedFlag kettle-compiler-plugin/build.gradle.kts`; `grep -B12 'fun registerKotlinLineTestTask(' kettle-compiler-plugin/build.gradle.kts \| grep -c Preview` >= 1; dry-run cache-clean | ❌ W0 | ⬜ pending |
| 111-02-02 | 02 | 2 | KTMATRIX-03 | integration (targeted, flag on kt22 / off default) | targeted `testKt22` + `test` `--tests` on the six classes; `grep default-six-class-diff evidence/flag-threading-targeted.txt` = EMPTY | ✅ after 111-02-01 | ⬜ pending |
| 111-02-03 | 02 | 2 | KTMATRIX-03 | integration (full flag-on run + ledger) | `./gradlew :kettle-compiler-plugin:testKt22 --rerun`; `head -1 evidence/testKt22-final.txt` shows failures=0 errors=0; `evidence/testKt22-counts.txt` run/excluded/first_run_total | ✅ after 111-02-02 | ⬜ pending |
| 111-03-01 | 03 | 3 | KTMATRIX-03 | doc (ledger prose only) | `grep -c 'stable with no flag only from Kotlin 2.2' kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` = 0; `cut -d'\|' -f1,2` diff vs pre-edit copy empty | ✅ | ⬜ pending |
| 111-03-02 | 03 | 3 | KTMATRIX-03 | integration (no-regression gate) | fresh `--rerun` of `testKt19`/`testKt20`/`testKt21`/`testKt24`/`test` (flag off) diffed EMPTY vs baselines; `testKt22` diffed EMPTY vs `testKt22-final.txt`; dry-run cache-clean | ✅ | ⬜ pending |
| 111-03-03 | 03 | 3 | KTMATRIX-03 | doc + scope guard | `head -5 111-GATE-EVIDENCE.md \| grep 'PHASE111-GATE:'`; scope-guard `git diff --stat $BASE..HEAD -- docs .github build.gradle.kts buildSrc README.md` empty | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `gradle.properties` — add `kettleKotlinLine22Version=2.2.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt22` catalog alias pinned to `0.9.0`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` — create, header-only, zero entries
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add the `line = "22"` call site (reusing `compatPre22`+
  `compatKt20` compat seams and the narrower opt-in set, confirmed byte-identical shape to 2.1.21 via jar
  inspection); add the new defaulted boolean-flag-threading parameter, opted into only by `line = "22"`
- [ ] `KettleCompilation.kt` -- one shared `contextParametersFlagArgs()` reader of `kettle.kctfork.contextParametersFlag`
- [ ] Default `test` task per-testcase baseline captured before any shared test source changes (`evidence/test-default-pre.txt`)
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
