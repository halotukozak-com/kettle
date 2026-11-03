---
phase: 110
slug: kotlin-2-1-gradle-wiring-parametrization
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-11-04
---

# Phase 110 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file; `useJUnitPlatform()` set per `configureKettlePluginTest()`, unchanged by this phase) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:testKt21 --tests 'SomeSpecificTest' --rerun` (once the task exists) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:testKt21 --rerun` (background + bounded poll, per `kettle-gradle-build-hygiene`) |
| **Estimated runtime** | Several minutes per line; this phase runs 4 line suites (19/20/24 re-verify + 21 new) — budget sequential background+polled runs |

---

## Sampling Rate

- **Per task commit (refactor step):** After re-wiring each pre-existing line (19/20/24) through the shared
  function, run `./gradlew :kettle-compiler-plugin:test<Line> --rerun` once per line, diffing JUnit XML
  pass/exclude counts against that line's own last-known-good baseline (Phase 109's SUMMARY gives `Kt24`'s:
  666/0/0/0).
- **Per task commit (new line step):** After wiring `testKt21` via the same function, run
  `./gradlew :kettle-compiler-plugin:testKt21 --rerun` once for the first real signal.
- **Per wave merge / phase gate:** Re-run all four `--rerun` fresh, citing JUnit XML counts for all four in the
  closing summary. Also re-run the configuration-cache check
  (`--continue --console=plain 2>&1 | grep -i "configuration cache"`) on at least `testKt21` and one re-wired
  line, since the refactor itself is exactly the kind of change `kettle-gradle-build-hygiene` singles out.
- **Before `/gsd:verify-work`:** All four lines green (or every exclusion carrying a real, reviewed,
  non-Kettle-bug reason), and the three pre-existing lines' counts unchanged from pre-refactor.
- **Max feedback latency:** Several minutes per line (real Gradle builds); sequence refactor-verify before
  new-line-add so a regression isn't confused with the new line's own first result (Pitfall 2 from research).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 110-01-01 | 01 | 1 | KTMATRIX-02, KTMATRIX-05 | config | `grep -q 'kettleKotlinLine21Version=2.1.21' gradle.properties` | ❌ W0 | ⬜ pending |
| 110-01-02 | 01 | 1 | KTMATRIX-02, KTMATRIX-05 | config | `grep -q 'kctfork-core-kt21' gradle/libs.versions.toml` | ❌ W0 | ⬜ pending |
| 110-01-03 | 01 | 1 | KTMATRIX-02, KTMATRIX-05 | config | `test -f kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` | ❌ W0 | ⬜ pending |
| 110-01-04 | 01 | 1 | KTMATRIX-05 | structural (grep) | `grep -c "registerKotlinLineTestTask(" kettle-compiler-plugin/build.gradle.kts` shows exactly 4; `grep -c "resolutionStrategy.eachDependency"` shows exactly 1 | ❌ until refactor lands | ⬜ pending |
| 110-01-05 | 01 | 1 | KTMATRIX-05 | integration (re-verify, no regression) | `./gradlew :kettle-compiler-plugin:testKt19 --rerun`, `:testKt20 --rerun`, `:testKt24 --rerun` each compared against pre-refactor baseline counts | ✅ tasks exist, re-verifying | ⬜ pending |
| 110-01-06 | 01 | 1 | KTMATRIX-02 | integration | `./gradlew :kettle-compiler-plugin:testKt21 --rerun` (background, polled), JUnit XML as source of truth | ✅ after wiring | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `gradle.properties` — add `kettleKotlinLine21Version=2.1.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt21` catalog alias pinned to `0.7.0`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` — create, header-only, zero entries (must exist
  before the shared function's fourth call site can reference it)
- [ ] `kettle-compiler-plugin/build.gradle.kts` — write the shared parametrized function, re-wire the three
  existing lines through it with zero parameter/behavior changes, verify byte-identical counts, THEN add the
  fourth call site for Kt21 (narrower opt-in set matching testKt20, not testKt24 — confirmed by direct jar
  inspection: `UnsafeDuringIrConstructionAPI` present at 2.1.21, `CompilerConfiguration.Internals` absent)
- [ ] Decide (plan-level): reuse `src/compatKt20/kotlin` for `mainKt21`'s message-collector seam, or create a
  fresh `compatKt21/` copy — both are architecturally safe per research
- [ ] Framework install: none — JUnit 5 / Gradle `Test` task infrastructure already fully in place

---

## Manual-Only Verifications

All phase behaviors have automated verification (real Gradle test task runs, grep-checked structural/config
wiring).

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (listed above)
- [x] No watch-mode flags
- [x] Feedback latency documented as several minutes per line (real builds, 4 lines) — inherent to phase nature
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-04
