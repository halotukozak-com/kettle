---
phase: 113
slug: ci-docs-wrap-up
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-04
---

# Phase 113 — Validation Strategy

> Planner note (2026-11-04): research found no new test infrastructure is needed; this file exists because
> `workflow.nyquist_validation` is on, and it maps each task's automated check. Two planning-time findings beyond
> the research: (a) CI's "no version literal outside gradle.properties" gate is already red on `452e0176`
> (offender: the comment above `kotlinMetadataJvm` in `gradle/libs.versions.toml` names the pinned
> `kettleKotlinVersion` value), and extending it to the four new literals also matches four comments in
> `kettle-compiler-plugin/build.gradle.kts`, so plan 01 rewords those comments; (b) the 1.9.25/2.0.21 rows of
> `docs/COMPATIBILITY.md` still say `514`/`528` run, while every fresh gate measures `579`/`593` run with two known
> failures each, so plan 02 corrects them from plan 01's fresh measurement. Consumer-side skew fixtures exist only for
> 1.9/2.0/2.1 and the current line, so the 2.2.21/2.3.21/2.4.21 rows' consumer-side cells must say not tested.

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 through Gradle `Test` tasks (`test`, `testKt19`..`testKt24`) for the no-regression gate; the CI workflow's own shell grep gates, extracted verbatim from `.github/workflows/ci.yml` and run locally, for the gate checks |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (task wiring), `.github/workflows/ci.yml` (gates) |
| **Quick run command** | `bash <(gate_script "Assert the compatibility table lists every tested version")` (helper defined in 113-01/113-02 `<interfaces>`), seconds |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:testAllKotlinLines --no-build-cache --continue --max-workers=2` in a detached worktree at HEAD (background + bounded poll) |
| **Estimated runtime** | Gates and dry runs: seconds. Seven-line gate: 40-80 minutes, run once (plan 01 Task 3) |

---

## Sampling Rate

- **After every task commit:** the task's grep/dry-run/gate-script checks (seconds).
- **After wave 1:** the single seven-line `testAllKotlinLines` gate, each task's per-testcase listing diffed against
  its Phase 112 baseline (579/2, 593/2, 598/0, 629/0, 665/0, 666/0, 666/0).
- **Before `/gsd:verify-work`:** both CI gates exit 0 on the final tree, `printResolvedVersions` shows the
  seven-entry matrix, and `git diff --stat` proves no test input changed after the seven-line gate.
- **Max feedback latency:** seconds for every task except plan 01 Task 3.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 113-01-01 | 01 | 1 | KTMATRIX-06 | task-graph | `./gradlew :kettle-compiler-plugin:testAllKotlinLines --dry-run` (7 test tasks) + `./gradlew -q printResolvedVersions` (7-entry matrix) | ✅ | ✅ green |
| 113-01-02 | 01 | 1 | KTMATRIX-06 | smoke | literal gate extracted from ci.yml exits 0; `ruby -ryaml` parse | ✅ | ✅ green |
| 113-01-03 | 01 | 1 | KTMATRIX-06, KTMATRIX-09 | integration | one `testAllKotlinLines` run in a clean worktree, seven listings diffed against baselines; `dependencies --configuration testRuntimeClasspath` | ✅ | ✅ green |
| 113-02-01 | 02 | 2 | KTMATRIX-07, KTMATRIX-09 | doc-content | compat-table gate exits 0; per-value `grep -qF` loop; `doc-counts.txt` cross-checks | ✅ | ✅ green |
| 113-02-02 | 02 | 2 | KTMATRIX-07 | doc-content | per-string `grep -qF` loop on version-configuration.md; preserved sections diff empty | ✅ | ✅ green |
| 113-03-01 | 03 | 3 | KTMATRIX-06, KTMATRIX-07, KTMATRIX-09 | smoke | both gates exit 0 on the final tree; scope-guard `git diff --stat` commands | ✅ | ✅ green |
| 113-03-02 | 03 | 3 | KTMATRIX-06, KTMATRIX-07, KTMATRIX-09 | bookkeeping | `grep -F -- '- [x] **KTMATRIX-0N**'` and traceability rows | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements: the seven test tasks, the two CI gate scripts and
`printResolvedVersions` all exist; this phase only widens their lists.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Hosted CI runs the widened "Build and test" step | KTMATRIX-06 | Pushing is out of scope without the user's go-ahead; the phase proves the same commands locally | After a push, check one Scala-leg job's log lists `testKt19`..`testKt24` as executed |

---

## Measured Results

Both CI grep-assertion gates, extracted verbatim from `.github/workflows/ci.yml` and run against the final
committed tree (`001cf9eb` + this closing plan's own `.planning`-only commits): `exit=0` for both
("Assert no Kotlin or Scala 3 version literal is hardcoded outside gradle.properties" and "Assert the
compatibility table lists every tested version" — see `evidence/ci-gates-final.txt`).

`./gradlew -q printResolvedVersions` final line:
```
kettleKotlinMatrix=1.9.25,2.0.21,2.1.21,2.2.21,2.3.21,2.4.21,2.5.0-Beta2
```

The seven `testAllKotlinLines` TOTAL lines (plan 01's one real run, every line reproducing its Phase 112 /
Phase 109 baseline byte-for-byte; re-confirmed unchanged by this plan's own no-regression check):

| Task | TOTAL |
|---|---|
| test (default) | `tests=666 failures=0 errors=0 skipped=0` |
| testKt19 | `tests=579 failures=2 errors=0 skipped=0` |
| testKt20 | `tests=593 failures=2 errors=0 skipped=0` |
| testKt21 | `tests=598 failures=0 errors=0 skipped=0` |
| testKt22 | `tests=629 failures=0 errors=0 skipped=0` |
| testKt23 | `tests=665 failures=0 errors=0 skipped=0` |
| testKt24 | `tests=666 failures=0 errors=0 skipped=0` |

Full gate verdict and per-criterion evidence: `113-GATE-EVIDENCE.md` (`PHASE113-GATE: PASS`, all four
ROADMAP success criteria PASS).

## Scope Decision

Deliberately left for later, not this phase (same list as `113-GATE-EVIDENCE.md`'s own Scope Decision and
`deferred-items.md`):

- The current-line kctfork/Kotlin skew itself (`KTMATRIX-09`'s disclosed gap) — no kctfork release targets
  Kotlin 2.5.x yet; closing it for real is `KTMATRIX-11` (a v2 requirement, waits on an upstream release).
- Consumer-side skew fixtures for the 2.2.21/2.3.21/2.4.21 lines — no real-kotlinc fixture exists for them;
  disclosed as "not tested" in `docs/COMPATIBILITY.md`, not built here.
- The inherited `testKt19`/`testKt20` `ResultValueClassRuntimeRoundTripTest` failures (2 each) — a
  parse-level rejection pre-dating this phase (standing since Phase 110), disclosed in `docs/COMPATIBILITY.md`'s
  "Not covered" section, not fixed here.
- Renaming `compatPre22` (now holds only IR accessors shared with lines 19-23, no longer a "pre-2.2"
  boundary) — a naming-hygiene candidate Phase 112 handed off; out of this plan's `.planning`-only scope
  guard.
- Re-measuring `-Xallow-holdsin-contract` on line 22 specifically — Phase 111 left it unthreaded on 2.2.21;
  Phase 112 measured `NOT NEEDED` on 2.3.21/2.4.21/2.5.0-Beta2 but never re-measured 2.2.21 directly; a
  candidate follow-up Phase 112 named, not acted on here.
- Hosted-CI confirmation of the widened "Build and test" step — this phase's own Manual-Only Verification
  row; requires a push, out of scope without the user's go-ahead.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s for every task except the single seven-line gate
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved — all four ROADMAP success criteria PASS (`113-GATE-EVIDENCE.md`), every
Per-Task Verification Map row green, zero scope violations.
