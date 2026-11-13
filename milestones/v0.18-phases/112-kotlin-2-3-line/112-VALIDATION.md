---
phase: 112
slug: kotlin-2-3-line
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-04
---

# Phase 112 — Validation Strategy

> Planner note (2026-11-04): this phase is NOT purely mechanical despite Phase 111's prediction — direct jar
> inspection found `CompilerPluginRegistrar.getPluginId()` becomes abstract/must-override starting exactly at
> Kotlin `2.3.0`, requiring a compat-seam split (extracting the override form shared between `line = "23"`
> and the already-Validated `line = "24"`) as the phase's main engineering work, ahead of the (already-decided,
> carried-forward) context-parameters flag threading. A second, genuinely new decision (whether to thread
> `-Xallow-holdsin-contract` for the vendored Arrow fixture) must also be made and documented this phase.

> Planner note 2 (2026-11-04, plan-phase): the phase is split into four sequential plans: 01 compat-seam split +
> regression proof, 02 line-23 wiring + first signal (no flags), 03 smoke + both flags + six-line no-regression proof,
> 04 flag-on ledger + phase close. Two planning-time corrections to the research: (a) the default `main` source set
> also compiles `src/compatKt24/kotlin`, so the split touches the default line too and plan 01 re-proves default
> `test` as well as `testKt24`; (b) `KettleEmittedClasspath.fromFiles` has no `extraArgs` parameter, and
> `KettleCompilation.compileFiles` has about twelve non-Arrow callers, so `-Xallow-holdsin-contract` is threaded via a
> new `extraArgs` parameter at the three vendored-Arrow call sites only, not inside `compileFiles`.

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (`useJUnitPlatform()` via `configureKettlePluginTest()`, unchanged by this phase) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:testKt23 --tests 'ArrowSourceFixtureTest' --rerun` (once the task exists) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:testKt23 --rerun` (background + bounded poll, per `kettle-gradle-build-hygiene`) |
| **Estimated runtime** | Several minutes per line; this phase touches 7 line/default-test runs (19/20/21/22/24 regression + 23 new + default), plus a line-24 re-verify after the compat-seam split |

---

## Sampling Rate

- **Per task commit (compat-seam split step):** After moving `RegistrarCompat.kt`'s override form out of
  `compatKt24` into the new shared directory and updating `line = "24"`'s call site, `./gradlew
  :kettle-compiler-plugin:testKt24 --rerun` once, diffed against Phase 111's `gate-testKt24.txt` — must be
  byte-identical BEFORE `line = "23"` is even wired (refactor first, add second).
- **Per task commit (line wiring step):** After adding `line = "23"`'s call site, `./gradlew
  :kettle-compiler-plugin:testKt23 --rerun` once for the first real signal.
- **Per task commit (flag-threading step, both flags):** Re-run `testKt23` (both flags on) AND
  `testKt19`/`20`/`21`/`22`/`24`/default `test` (both flags off for all), diffing each of the latter six
  against its own pre-change baseline.
- **Per wave merge / phase gate:** Re-run all now-six lines (19/20/21/22/23/24) plus default `test` fresh,
  citing JUnit XML counts for all. Re-run the configuration-cache check on at least `testKt23`, `testKt24`
  (both touched by the compat-seam split), and one untouched line.
- **Phase gate:** `testKt23` green (or every exclusion in `kt23.txt` carrying a real, reviewed, non-Kettle-bug
  reason), all five pre-existing lines' and default `test`'s counts unchanged, both the inherited
  context-parameters decision and the new `-Xallow-holdsin-contract` decision documented durably — before
  `/gsd:verify-work`.
- **Max feedback latency:** Several minutes per line (real Gradle builds, ~7-8 total this phase) — inherent
  to this phase's nature.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 112-01-01 | 01 | 1 | KTMATRIX-04 | jar probe (no Gradle) | `grep -F 'getPluginId 2.3.21=abstract' evidence/kt23-jar-probe.txt` (+ 2.2.21=absent, 2.4.21=abstract, MessageCollectorAccess 2.3.21=absent) | ❌ W0 | ✅ green |
| 112-01-02 | 01 | 1 | KTMATRIX-04 | compile (refactor) | override RegistrarCompat.kt moved to `src/compatPluginIdOverride`; default main + line 24 wired; `compileKotlin compileMainKt24Kotlin compileTestKt24Kotlin compileMainKt22Kotlin compileMainKt19Kotlin` BUILD SUCCESSFUL | ❌ W0 | ✅ green |
| 112-01-03 | 01 | 1 | KTMATRIX-04 | integration (refactor-first proof) | `./gradlew :kettle-compiler-plugin:testKt24 --rerun` and `:test --rerun`, each diffed empty against Phase 111's `gate-testKt24.txt` / `gate-test-default.txt` (666/0) BEFORE line 23 is wired | ✅ tasks exist | ✅ green |
| 112-02-01 | 02 | 2 | KTMATRIX-04 | compile + integration (refactor-first proof) | non-override RegistrarCompat.kt moved (R100) from `src/compatPre22` to `src/compatPluginIdDirect`; lines 19-22 wired; `compileMainKt19..22Kotlin compileTestKt19..22Kotlin` BUILD SUCCESSFUL; fresh `testKt19/20/21/22 --rerun` each diffed empty against Phase 111's gate files (579/2, 593/2, 598/0, 629/0) BEFORE line 23 is wired | ✅ tasks exist | ✅ green |
| 112-02-02 | 02 | 2 | KTMATRIX-04 | config + compile | `grep -Fx 'kettleKotlinLine23Version=2.3.21' gradle.properties`; `kctfork-core-kt23` = 0.12.1; kt23.txt header-only; `compileMainKt23Kotlin compileTestKt23Kotlin` BUILD SUCCESSFUL (no CLASSIFIER_REDECLARATION) | ❌ W0 | ✅ green |
| 112-02-03 | 02 | 2 | KTMATRIX-04 | integration (first signal, no flags) | `./gradlew :kettle-compiler-plugin:testKt23 --rerun` (background, polled); collision VERDICT; `grep -c 'family=UNEXPLAINED'` = 0 | ✅ after 112-02-02 | ✅ green |
| 112-03-01 | 03 | 3 | KTMATRIX-04 | kotlinc smoke (no Gradle) | `grep -c '^DECISION: ' evidence/holdsin-contract-flag-smoke.txt` = 1, `ANSWER 2.3.21:` present | ❌ W0 | ✅ green |
| 112-03-02 | 03 | 3 | KTMATRIX-04 | structural (grep) + targeted run | `grep -c 'contextParametersNeedFlag = true'` = 2; `holdsInContractNeedFlag = true` = 0 (measured NOT NEEDED, not threaded); kt23 ctx block = kt22 block with 2.2.x->2.3.x; `testKt23 --tests ContextParameterAcceptanceTest --rerun` green | ✅ after 112-02 | ✅ green |
| 112-03-03 | 03 | 3 | KTMATRIX-04 | integration (no regression) | fresh `--rerun` of testKt19/20/21/22/24/default, each diffed empty against Phase 111's gate files (579/2, 593/2, 598/0, 629/0, 666/0, 666/0) | ✅ tasks exist | ✅ green |
| 112-04-01 | 04 | 4 | KTMATRIX-04 | integration (flags on, final) | fresh `./gradlew :kettle-compiler-plugin:testKt23 --rerun` -> BUILD SUCCESSFUL, failures=0 errors=0; every kt23.txt entry matches a measured FAILED row | ✅ after 112-03 | ✅ green |
| 112-04-02 | 04 | 4 | KTMATRIX-04 | git scope guard + doc | phase-wide `git diff --stat` scope guard empty; `$REG..HEAD` touches only kt23.txt outside `.planning`; `PHASE112-GATE:` line present | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `gradle.properties` — add `kettleKotlinLine23Version=2.3.21`
- [x] `gradle/libs.versions.toml` — add `kctfork-core-kt23` catalog alias pinned to `0.12.1`
- [x] `kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt` — created header-only by 112-02, empirically
  populated (1 entry) by this plan; carries the same context-parameters decision block `kt22.txt` carries,
  plus the `-Xallow-holdsin-contract` NOT-NEEDED decision this phase measured
- [x] `src/compatPluginIdOverride/kotlin/dev/kettle/plugin/RegistrarCompat.kt` — the override `pluginId`
  form, shared between `line = "23"` and `line = "24"` (plan 01)
- [x] `compatPre22/.../ir/IrCompat.kt`'s header comment range extended `1.9.x-2.2.x` → `1.9.x-2.3.x` (prose
  only, reflecting the now-measured-true extension; plan 02)
- [x] `kettle-compiler-plugin/build.gradle.kts` — the `line = "23"` call site added; `line = "24"`'s
  `compatSeamDirs` updated; `testKt24` re-run/diffed BEFORE `line = "23"` was added (plan 01)
- [x] `-Xallow-holdsin-contract` threading was NOT needed — plan 03's real kotlinc 2.3.21/2.4.21/2.5.0-Beta2
  smoke measured the construct compiling with zero diagnostics and no flag, so no `extraArgs` mechanism was
  built; this plan's own full-suite flag-on run confirms every vendored-Arrow testcase passes unflagged
- [x] One-line smoke measurement: `evidence/holdsin-contract-flag-smoke.txt`'s `DECISION: NOT NEEDED on
  2.3.21 -- no flag, no mechanism`
- [x] Framework install: none — JUnit 5 / Gradle `Test` task infrastructure already fully in place

---

## Manual-Only Verifications

All phase behaviors have automated verification (real Gradle test task runs, grep-checked structural/config
wiring, doc-presence checks for both decisions).

---

## Measured Results (this plan's own flag-on run plus plan 03's final-tree six-run gate)

| Line/task | TOTAL | vs. baseline |
|-----------|-------|--------------|
| testKt19 | `tests=579 failures=2 errors=0 skipped=0` | EMPTY diff vs Phase 110 `gate-testKt19.txt` (plan 03 Task 3) |
| testKt20 | `tests=593 failures=2 errors=0 skipped=0` | EMPTY diff vs Phase 110 `gate-testKt20.txt` (plan 03 Task 3) |
| testKt21 | `tests=598 failures=0 errors=0 skipped=0` | EMPTY diff vs Phase 110 `gate-testKt21.txt` (plan 03 Task 3) |
| testKt22 | `tests=629 failures=0 errors=0 skipped=0` | EMPTY diff vs Phase 111 `testKt22-final.txt` (plan 03 Task 3) |
| testKt24 | `tests=666 failures=0 errors=0 skipped=0` | EMPTY diff vs Phase 111 `gate-testKt24.txt` (plan 03 Task 3) |
| test (default) | `tests=666 failures=0 errors=0 skipped=0` | EMPTY diff vs Phase 111 `gate-test-default.txt` (plan 03 Task 3) |
| testKt23 (flags on, first run) | `tests=666 failures=1 errors=0 skipped=0` | only `ContextParameterIrProbeTest`'s own deliberately flag-free probe (this plan's own Task 1) |
| testKt23 (flags on, final) | `tests=665 failures=0 errors=0 skipped=0` | `666 - 1(excluded) = 665` -- green |

The `contextParametersNeedFlag` mechanism and the line-23 wiring are a strict no-op on every other line:
five of six pre-existing TOTAL lines reproduce pre-phase baselines byte-for-byte, and testKt22 reproduces
Phase 111's own final green result. See `112-GATE-EVIDENCE.md` for full per-criterion evidence.

## Scope Decision

Deliberately left for a later phase, not this one:
- `testAllKotlinLines` still does not depend on `testKt23`; CI's grep-assertion gates do not yet enumerate
  2.3.21; `docs/COMPATIBILITY.md` has no 2.3.21 row; `printResolvedVersions`'s `kettleKotlinMatrix` label
  omits 2.3.x -- all handed to Phase 113 (CI/docs wrap-up), unchanged from Phase 111's own hand-off plus
  this phase's own additions to the same list.
- `docs/version-configuration.md` still names `src/compatKt24` as the sole current-line compat seam and
  `src/compatPre22` as the 1.9.x/2.0.x registrar seam, both stale after plans 01/02's splits -- handed to
  Phase 113, per plans 01/02's own `deferred-items.md` entries.
- kt22.txt's 8 `OTHER` Arrow `holdsIn` entries are left as is, not retrofitted to match kt23's cleaner
  (zero-exclusion) outcome. Retrofitting would be one argument at line 22's own call site (re-threading or
  re-measuring `-Xallow-holdsin-contract` there) plus removing its 8 `OTHER` entries -- out of
  `KTMATRIX-04`'s literal scope, which tests 2.3.x and does not re-litigate 2.2.x's own already-Validated
  decision (`KTMATRIX-03`).
- `holdsInContractNeedFlag` was never built as a mechanism on either line 22 or line 23, because the real
  measurement on 2.3.21 came back NOT NEEDED. Re-measuring `-Xallow-holdsin-contract` on 2.2.21 specifically
  (it may also turn out redundant there) is a candidate follow-up, not done here.
- No consumer-side kotlinc-2.3 skew fixture: `KTMATRIX-04`'s wording names only the author-side `testKt23`
  line and consistent application of the opt-in-flag decision, unlike `KTMATRIX-02`'s explicit
  consumer-side requirement.
- The `compatPre22` directory name stays stale (it is now the 1.9.x-2.3.x IR-accessor seam, shared by five
  lines, not "pre-2.2") -- a rename is a candidate follow-up, not done here.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (listed above)
- [x] No watch-mode flags
- [x] Feedback latency documented as several minutes per line (real builds, ~7-8 total) — inherent to phase nature
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-04 (planning). **Closed:** 2026-11-04 (plan 112-04, `PHASE112-GATE: PASS`,
see `112-GATE-EVIDENCE.md`).
