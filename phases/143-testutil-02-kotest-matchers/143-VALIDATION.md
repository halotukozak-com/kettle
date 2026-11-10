---
phase: 143
slug: testutil-02-kotest-matchers
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-10
---

# Phase 143 - Validation Strategy

> Per-phase validation contract. Derived retroactively from the `## Validation Architecture` section of `143-RESEARCH.md`. Plans 01-04 carry their own SUMMARY evidence; their status below is a pointer to it, not a sign-off. Unsigned.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 on Gradle 9 multi-module; Kotest `kotest-assertions-core` 6.2.6 being introduced; Power Assert in `kettle-util` tests |
| **Config file** | per-module `build.gradle.kts`, `gradle/libs.versions.toml` |
| **Quick run command** | `./gradlew :<module>:compileTestKotlin` in the executor's own worktree (zero `e:`; no new `w:` Unused-return-value warnings) |
| **Full suite command** | `./gradlew :<module>:test` then `python3 -I $TOOLS snapshot` / `compare` (`143-tools/test-counts.py`) against the pre-edit baseline in `143-baselines/`; pre-existing failures (e.g. ArrowEitherAcceptanceTest 2/7) are recorded in the baseline, not fixed |
| **Estimated runtime** | compile check 1-5 min; module suite 5-30 min; kettle-testkit and kettle-compiler-plugin the longest |

## Sampling Rate

- **After every task commit:** the quick compile command for the edited module.
- **After every module batch group:** the per-module gate (`compare` exits 0) at the last plan of each module (143-01, 02, 03, 04, 06, 09, 12, 16, 22, 24).
- **Before closing (143-25):** repo-wide `assertTrue(`/`assertFalse(` re-grep reconciled with the kept-sites ledger, per-module before/after table, coroutines pin check.
- **Max feedback latency:** about 5 min for compile; module gates are heavier.

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 143-01-1 | 01 | 1 | TESTUTIL-02 | parity | `./gradlew :kettle-util:compileTestKotlin` zero `e:`; `./gradlew :kettle-util:cleanTest :kettle-util:test --continue`; `python3 -I $TOOLS snapshot ... kettle-util.after` then `python3 -I $TOOLS compare kettle-util.before kettle-util.after` exits 0 (module parity gate) | ✅ (SUMMARY exists) | ✅ green (per SUMMARY) |
| 143-02-1 | 02 | 2 | TESTUTIL-02 | parity | `./gradlew :kettle-model:compileTestKotlin` zero `e:`; `./gradlew :kettle-model:cleanTest :kettle-model:test --continue`; `python3 -I $TOOLS snapshot ... kettle-model.after` then `python3 -I $TOOLS compare kettle-model.before kettle-model.after` exits 0 (module parity gate) | ✅ (SUMMARY exists) | ✅ green (per SUMMARY) |
| 143-03-1 | 03 | 2 | TESTUTIL-02 | parity | `./gradlew :kettle-metadata-frontend:compileTestKotlin` zero `e:`; `./gradlew :kettle-metadata-frontend:cleanTest :kettle-metadata-frontend:test --continue`; `python3 -I $TOOLS snapshot ... kettle-metadata-frontend.after` then `python3 -I $TOOLS compare kettle-metadata-frontend.before kettle-metadata-frontend.after` exits 0 (module parity gate) | ✅ (SUMMARY exists) | ✅ green (per SUMMARY) |
| 143-04-1 | 04 | 2 | TESTUTIL-02 | parity | `./gradlew :kettle-consumer-support:compileTestKotlin` zero `e:`; `./gradlew :kettle-consumer-support:cleanTest :kettle-consumer-support:test --continue`; `python3 -I $TOOLS snapshot ... kettle-consumer-support.after` then `python3 -I $TOOLS compare kettle-consumer-support.before kettle-consumer-support.after` exits 0 (module parity gate) | ✅ (SUMMARY exists) | ✅ green (per SUMMARY) |
| 143-05-1 | 05 | 3 | TESTUTIL-02 | compile + baseline | kettle-testkit Kotest `ClassFacts` matchers, testkit-consumer wiring: `./gradlew :kettle-testkit:compileTestKotlin` zero `e:`; pre-change per-module baselines taken on a master that already contains Phases 138/139/140/142 test rewrites | ✅ | ⬜ pending |
| 143-06-1 | 06 | 3 | TESTUTIL-02 | parity | `./gradlew :kettle-consumer:compileTestKotlin` zero `e:`; `./gradlew :kettle-consumer:cleanTest :kettle-consumer:test --continue`; `python3 -I $TOOLS snapshot ... kettle-consumer.after` then `python3 -I $TOOLS compare kettle-consumer.before kettle-consumer.after` exits 0 (module parity gate) | ✅ | ⬜ pending |
| 143-07-1 | 07 | 3 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-mapper:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-08-1 | 08 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-mapper:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-09-1 | 09 | 5 | TESTUTIL-02 | parity | `./gradlew :kettle-mapper:compileTestKotlin` zero `e:`; `./gradlew :kettle-mapper:cleanTest :kettle-mapper:test --continue`; `python3 -I $TOOLS snapshot ... kettle-mapper.after` then `python3 -I $TOOLS compare kettle-mapper.before kettle-mapper.after` exits 0 (module parity gate) | ✅ | ⬜ pending |
| 143-10-1 | 10 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-tasty-emitter:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-11-1 | 11 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-tasty-emitter:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-12-1 | 12 | 5 | TESTUTIL-02 | parity | `./gradlew :kettle-tasty-emitter:compileTestKotlin` zero `e:`; `./gradlew :kettle-tasty-emitter:cleanTest :kettle-tasty-emitter:test --continue`; `python3 -I $TOOLS snapshot ... kettle-tasty-emitter.after` then `python3 -I $TOOLS compare kettle-tasty-emitter.before kettle-tasty-emitter.after` exits 0 (module parity gate) | ✅ | ⬜ pending |
| 143-13-1 | 13 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-testkit:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-14-1 | 14 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-testkit:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-15-1 | 15 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-testkit:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-16-1 | 16 | 5 | TESTUTIL-02 | parity | `./gradlew :kettle-testkit:compileTestKotlin` zero `e:`; `./gradlew :kettle-testkit:cleanTest :kettle-testkit:test --continue`; `python3 -I $TOOLS snapshot ... kettle-testkit.after` then `python3 -I $TOOLS compare kettle-testkit.before kettle-testkit.after` exits 0 (module parity gate) | ✅ | ⬜ pending |
| 143-17-1 | 17 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-compiler-plugin:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-18-1 | 18 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-compiler-plugin:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-19-1 | 19 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-compiler-plugin:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-20-1 | 20 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-compiler-plugin:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-21-1 | 21 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-compiler-plugin:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-22-1 | 22 | 5 | TESTUTIL-02 | parity | `./gradlew :kettle-compiler-plugin:compileTestKotlin` zero `e:`; `./gradlew :kettle-compiler-plugin:cleanTest :kettle-compiler-plugin:test --continue`; `python3 -I $TOOLS snapshot ... kettle-compiler-plugin.after` then `python3 -I $TOOLS compare kettle-compiler-plugin.before kettle-compiler-plugin.after` exits 0 (module parity gate) | ✅ | ⬜ pending |
| 143-23-1 | 23 | 4 | TESTUTIL-02 | compile + grep | `./gradlew :kettle-gradle-plugin:compileTestKotlin` zero `e:` and no new `Unused return value` `w:`; `git grep -nE 'assert(True\|False)\(' -- <batch files>` leaves only ledgered kept sites | ✅ | ⬜ pending |
| 143-24-1 | 24 | 5 | TESTUTIL-02 | parity | `./gradlew :kettle-gradle-plugin:compileTestKotlin` zero `e:`; `./gradlew :kettle-gradle-plugin:cleanTest :kettle-gradle-plugin:test --continue`; `python3 -I $TOOLS snapshot ... kettle-gradle-plugin.after` then `python3 -I $TOOLS compare kettle-gradle-plugin.before kettle-gradle-plugin.after` exits 0 (module parity gate) | ✅ | ⬜ pending |
| 143-25-1 | 25 | 6 | TESTUTIL-02 | repo-grep | closing `grep -rnE 'assert(True\|False)\(' --include='*.kt' .` (excluding `.planning`, `build`): every hit is in the kept-sites ledger with a reason; per-module before/after totals table; `./gradlew :kettle-coroutines-runtime:dependencies --configuration testRuntimeClasspath \| grep coroutines-core` still resolves 1.11.0 | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky. Rows are per plan; the plans' own `<verify>` blocks hold the exact commands.*

## Wave 0 Requirements

- [x] `143-tools/test-counts.py` (snapshot / compare) exists
- [x] `143-baselines/` exists with the kettle-util, kettle-model, kettle-metadata-frontend, kettle-consumer-support baselines
- [ ] Open items for the planner from RESEARCH: exact `compilationFilter` syntax (settled by 143-01's compile), whether `DerivationReport`/skipped collections need a custom matcher, whether `kettle-gradle-plugin` TestKit-driven tests are affected by Kotest on the classpath (parity run), late-wave `files_modified` overlap with Phases 139/140/142 (re-check at execute time)

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Each kept `assertTrue`/`assertFalse` site has a real recorded reason | TESTUTIL-02 | Judgment, not machine-checkable | Read the kept-sites ledgers in each plan SUMMARY and the 143-25 closing ledger; reject hollow reasons |

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 1800s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
