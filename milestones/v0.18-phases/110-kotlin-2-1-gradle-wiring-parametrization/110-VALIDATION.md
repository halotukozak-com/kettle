---
phase: 110
slug: kotlin-2-1-gradle-wiring-parametrization
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 110-01-01 | 01 | 1 | KTMATRIX-05 | integration (pre-refactor baseline) | fresh `./gradlew :kettle-compiler-plugin:testKt{19,20,24} --rerun` + `:dependencies` snapshot → `evidence/testKt*-pre.txt` | ✅ tasks exist | ✅ green |
| 110-01-02 | 01 | 1 | KTMATRIX-05 | structural (grep) + config | `grep -c 'fun registerKotlinLineTestTask('` = 1, `grep -c '^registerKotlinLineTestTask('` = 3, `grep -c 'resolutionStrategy.eachDependency'` = 1; `--dry-run` cache-clean; filtered `:dependencies` diff empty | ✅ refactor landed | ✅ green |
| 110-01-03 | 01 | 1 | KTMATRIX-05 | integration (no regression) | fresh `testKt{19,20,24} --rerun`, `diff evidence/testKtNN-pre.txt evidence/testKtNN-post.txt` empty | ✅ tasks exist | ✅ green |
| 110-02-01 | 02 | 2 | KTMATRIX-02, KTMATRIX-05 | config + compile | `grep -q 'kettleKotlinLine21Version=2.1.21' gradle.properties`; `grep -q kctfork-core-kt21 gradle/libs.versions.toml`; `test -f kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt`; `grep -c '^registerKotlinLineTestTask('` = 4; `:dependencies --configuration testKt21RuntimeClasspath` shows 2.1.21 + kctfork 0.7.1; `compileMainKt21Kotlin`/`compileTestKt21Kotlin` green | ✅ landed | ✅ green |
| 110-02-02 | 02 | 2 | KTMATRIX-02 | integration | `./gradlew :kettle-compiler-plugin:testKt21 --rerun` (background, polled), JUnit XML failures=0 errors=0 → `evidence/testKt21-final.txt`, `testKt21-counts.txt` | ✅ after 110-02-01 | ✅ green |
| 110-03-01 | 03 | 3 | KTMATRIX-02 | unit/integration (RED) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.SkewFixtureHygieneTest' --rerun` fails with `kettle.skewFixture.kt21.jar is not set` | ✅ test files exist | ✅ green |
| 110-03-02 | 03 | 3 | KTMATRIX-02 | integration (consumer side, GREEN) | `./gradlew :kettle-testkit:test --tests '...SkewFixtureHygieneTest' --tests '...consumer.VersionSkewConsumerProofTest' --rerun` green with kt21 cases → `evidence/consumer-kt21.txt` | ✅ after 110-03-01 | ✅ green |
| 110-04-01 | 04 | 4 | KTMATRIX-02, KTMATRIX-05 | integration (phase gate) | fresh `testKt{19,20,24,21} --rerun` on the final tree, diffed against baselines; combined `--dry-run` configuration-cache check | ✅ | ✅ green |
| 110-04-02 | 04 | 4 | KTMATRIX-02, KTMATRIX-05 | evidence/doc | `grep -E 'PHASE110-GATE: (PASS\|FAIL)' 110-GATE-EVIDENCE.md`; scope-guard `git diff --stat` empty | ✅ landed | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `gradle.properties` — add `kettleKotlinLine21Version=2.1.21`
- [x] `gradle/libs.versions.toml` — add `kctfork-core-kt21` catalog alias (landed as `0.7.0`, then re-pinned
  to `0.7.1` in plan 110-02 revision 2 once the real classpath-ORDER root cause was measured — `0.7.1` is
  the actual final 2.1.x-targeted kctfork release, bundling `kotlin-compiler-embeddable:2.1.10`)
- [x] `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` — created header-only before the call site,
  then populated to 31 real entries (28 `CONSTRUCT-ABSENT`, 3 `K1-BEHAVIOURAL`) from the measured run
- [x] `kettle-compiler-plugin/build.gradle.kts` — wrote the shared `registerKotlinLineTestTask` function,
  re-wired the three existing lines through it with proven byte-identical counts, then added the fourth
  call site for Kt21 (narrower opt-in set matching testKt20, not testKt24 — confirmed by direct jar
  inspection: `UnsafeDuringIrConstructionAPI` present at 2.1.21, `CompilerConfiguration.Internals` absent).
  A later additive-only parameter, `embeddableCompilerOnlyAtTestRuntime`, was added for the `line = "21"`
  call only, fixing a measured classpath-ORDER accident without touching the 19/20/24 call sites.
- [x] Compat-seam decision taken: `mainKt21` reuses `src/compatPre22/kotlin` + `src/compatKt20/kotlin` (no
  fresh `compatKt21/` copy). The three reused compat files' range comments were widened from
  `1.9.x/2.0.x` to `1.9.x-2.1.x` / `2.0.x-2.1.x` (comment-only, confirmed by `git diff`). Kotlin 2.1.21
  already ships the unified `IrFunction.parameters`/`IrParameterKind` IR shape (confirmed by
  `ExtensionReceiverIrProbeTest` passing clean on kt21 where it is API-ABSENT-excluded on kt20), but this
  phase deliberately did not adopt that newer shape for `mainKt21` — logged as a Scope Decision, not a gap.
- [x] Framework install: none — JUnit 5 / Gradle `Test` task infrastructure already fully in place

---

## Measured results

Fresh `--rerun` gate on the final tree, plan 110-04 Task 1 (`evidence/gate-testKt*.txt`):

| Line | TOTAL | vs baseline |
|------|-------|-------------|
| testKt19 | `tests=579 failures=2 errors=0 skipped=0` | identical to pre-refactor baseline |
| testKt20 | `tests=593 failures=2 errors=0 skipped=0` | identical to pre-refactor baseline |
| testKt24 | `tests=666 failures=0 errors=0 skipped=0` | identical to pre-refactor baseline |
| testKt21 | `tests=598 failures=0 errors=0 skipped=0` | reproduces plan 110-02's final green result |

Consumer side (`evidence/consumer-kt21.txt`): real kotlinc 2.1.21 (`mv=[2, 1, 0]`), both parametrized
`VersionSkewConsumerProofTest` kt21 cases land in **OUTCOME (a) CONSUMED CORRECTLY** on Scala 3.9.0
(`2|2|7|A3|By|6|5|jvm`) under plain `-Werror` and `-Werror -Ycheck:all` — all seven fixture construct
categories round-trip through the real `DerivedJarAssembler` and a real Scala 3 consumer on a real JVM.

Full per-criterion evidence: `110-GATE-EVIDENCE.md`.

## Scope Decision

Deliberately left for the CI/docs wrap-up phase (Phase 113):
- `testAllKotlinLines` does not yet depend on `testKt21`/`testKt24` (only `test`, `testKt19`, `testKt20`).
- CI's grep-assertion gates and `docs/COMPATIBILITY.md` do not yet list `2.1.21`.
- The root `printResolvedVersions` task's `kettleKotlinMatrix` output label does not yet list the
  2.1.x/2.4.x lines.
- Research finding, not adopted: `IrFunction.parameters`/`IrParameterKind` already exist at Kotlin 2.1.21,
  but `mainKt21` deliberately stayed on the pre-unification `compatPre22`/`compatKt20` seam rather than
  switching to the newer shape or adding a `compatKt21/` copy — a future compat-seam simplification, not a
  KTMATRIX requirement.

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
