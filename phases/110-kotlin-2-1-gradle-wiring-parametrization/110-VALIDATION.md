---
phase: 110
slug: kotlin-2-1-gradle-wiring-parametrization
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-11-04
---

# Phase 110 — Validation Strategy

> Planner note (2026-11-04): the research covered only the author side (`testKt21`). Roadmap success criterion
> 2 and KTMATRIX-02 also require the CONSUMER side (all seven fixture construct categories compiled by a real
> kotlinc 2.1.21 and driven through Kettle → scalac → JVM), which lives in kettle-testkit's existing
> real-kotlinc skew-fixture route (`registerRealKotlincSkewBuild`, `SkewFixtureHygieneTest`,
> `VersionSkewConsumerProofTest`). Plan 03 covers it. Compat-seam decision taken in planning: `mainKt21` reuses
> `src/compatPre22/kotlin` + `src/compatKt20/kotlin` (no `compatKt21/` copy). Plans run strictly sequentially
> (waves 1-4) because every plan runs real Gradle test tasks in the same tree.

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
| 110-01-01 | 01 | 1 | KTMATRIX-05 | integration (pre-refactor baseline) | fresh `./gradlew :kettle-compiler-plugin:testKt{19,20,24} --rerun` + `:dependencies` snapshot → `evidence/testKt*-pre.txt` | ✅ tasks exist | ⬜ pending |
| 110-01-02 | 01 | 1 | KTMATRIX-05 | structural (grep) + config | `grep -c 'fun registerKotlinLineTestTask('` = 1, `grep -c '^registerKotlinLineTestTask('` = 3, `grep -c 'resolutionStrategy.eachDependency'` = 1; `--dry-run` cache-clean; filtered `:dependencies` diff empty | ❌ until refactor lands | ⬜ pending |
| 110-01-03 | 01 | 1 | KTMATRIX-05 | integration (no regression) | fresh `testKt{19,20,24} --rerun`, `diff evidence/testKtNN-pre.txt evidence/testKtNN-post.txt` empty | ✅ tasks exist | ⬜ pending |
| 110-02-01 | 02 | 2 | KTMATRIX-02, KTMATRIX-05 | config + compile | `grep -q 'kettleKotlinLine21Version=2.1.21' gradle.properties`; `grep -q kctfork-core-kt21 gradle/libs.versions.toml`; `test -f kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt`; `grep -c '^registerKotlinLineTestTask('` = 4; `:dependencies --configuration testKt21RuntimeClasspath` shows 2.1.21 + kctfork 0.7.0; `compileMainKt21Kotlin`/`compileTestKt21Kotlin` green | ❌ W0 | ⬜ pending |
| 110-02-02 | 02 | 2 | KTMATRIX-02 | integration | `./gradlew :kettle-compiler-plugin:testKt21 --rerun` (background, polled), JUnit XML failures=0 errors=0 → `evidence/testKt21-final.txt`, `testKt21-counts.txt` | ✅ after 110-02-01 | ⬜ pending |
| 110-03-01 | 03 | 3 | KTMATRIX-02 | unit/integration (RED) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.SkewFixtureHygieneTest' --rerun` fails with `kettle.skewFixture.kt21.jar is not set` | ✅ test files exist | ⬜ pending |
| 110-03-02 | 03 | 3 | KTMATRIX-02 | integration (consumer side, GREEN) | `./gradlew :kettle-testkit:test --tests '...SkewFixtureHygieneTest' --tests '...consumer.VersionSkewConsumerProofTest' --rerun` green with kt21 cases → `evidence/consumer-kt21.txt` | ✅ after 110-03-01 | ⬜ pending |
| 110-04-01 | 04 | 4 | KTMATRIX-02, KTMATRIX-05 | integration (phase gate) | fresh `testKt{19,20,24,21} --rerun` on the final tree, diffed against baselines; combined `--dry-run` configuration-cache check | ✅ | ⬜ pending |
| 110-04-02 | 04 | 4 | KTMATRIX-02, KTMATRIX-05 | evidence/doc | `grep -E 'PHASE110-GATE: (PASS\|FAIL)' 110-GATE-EVIDENCE.md`; scope-guard `git diff --stat` empty | ❌ W0 | ⬜ pending |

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
