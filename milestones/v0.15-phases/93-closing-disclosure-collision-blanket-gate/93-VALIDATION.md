---
phase: 93
slug: closing-disclosure-collision-blanket-gate
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-20
---

# Phase 93 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

> Built at planning time (2026-10-20) from `93-RESEARCH.md` and the two plans' `<verify><automated>` commands.
> This is the FINAL phase of the v0.15 milestone: 93-01 does the disclosure re-confirmation and the new
> all-9-library collision check; 93-02 runs the one reserved full blanket gate, the corrected whole-range
> zero-engine-fix verification, and the closing bookkeeping. Neither plan performs milestone archival or the
> post-milestone audit -- those are the coordinator's own steps after independent verification.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Jupiter), via `kettle-testkit:test` for the new collision test; the full repo's own mixed JUnit/ScalaTest suite for the blanket gate |
| **Config file** | `kettle-testkit/build.gradle.kts` (probe Configurations + `tasks.test` wiring, unchanged by this phase -- confirm every system property name before using it); `gradle.properties` (single-leg Scala 3 matrix, `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "*AllLibrariesCollisionTest*" --rerun --console=plain` |
| **Full suite command** | `./gradlew build --continue` (the ONE reserved full blanket gate for this whole milestone -- run exactly once, in 93-02 Task 1) |
| **Estimated runtime** | ~60-120 min for `AllLibrariesCollisionTest` (9 real derivations + one combined `-Werror` compile + one JVM run -- considerably longer than any prior wave's 2-4-library collision test); ~60 min for the full blanket gate (per `kettle-gradle-build-hygiene`'s own documented single-leg precedent); the zero-engine-fix verification and bookkeeping tasks are git-only, well under 5 min each |

Single Scala leg only -- never add a `-PscalaTestVersion` flag to any command this phase writes.

---

## Sampling Rate

- **After every task commit:** the task's own targeted `<verify><automated>` command (93-01 Task 1: a grep
  pair against `93-GATE-EVIDENCE.md`; 93-01 Task 2: the targeted `AllLibrariesCollisionTest` run; 93-02 Task 1:
  a grep pair confirming the `## Blanket gate` section and attribution rows exist; 93-02 Task 2: a grep pair
  confirming `PHASE93-GATE:` and the 3 commit SHAs; 93-02 Task 3: the REQUIREMENTS/ROADMAP/STATE/VALIDATION
  grep bundle).
- **After every plan wave:** wave 1 (93-01, both tasks) is sampled by its own two commands above. Wave 2
  (93-02) only starts once 93-01's collision check is green, since 93-02's own blanket gate re-validates the
  whole repo including 93-01's new test file.
- **Before `/gsd:verify-work`:** the full `PHASE93-GATE:` verdict in `93-GATE-EVIDENCE.md` must read `PASS`,
  with every one of its four sections (disclosure re-confirmation, collision check, blanket gate, zero engine
  fix) present and self-consistent.
- **Max feedback latency:** ~2 hours (the slower of the two long-running pieces -- the 9-library collision
  test and the full blanket gate -- run sequentially across the two plans, not in parallel, by design, to
  avoid `build/` state contention per `kettle-gradle-build-hygiene`'s "Parallel builds" guidance).

This phase runs the full repo blanket gate exactly once, in 93-02 Task 1 -- the single run reserved for this
whole milestone, matching every prior phase's (89-92) deliberate avoidance of it.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 93-01-01 | 01 | 1 | COMMUNITY-13 | bookkeeping / re-confirmation | `grep -E "^DISCLOSURE-RECONFIRMATION: CLEAN" .../93-GATE-EVIDENCE.md` and a 12-row table count | ✅ | ✅ green |
| 93-01-02 | 01 | 1 | COMMUNITY-13 | integration (9-library real derivation + combined `-Werror` compile + JVM) | `./gradlew :kettle-testkit:test --tests "*AllLibrariesCollisionTest*" --rerun --console=plain` (expects `ALL-LIBRARIES-DERIVED-JARS:`, `ALL-LIBRARIES-DUPLICATE-ENTRIES:`, `ALL-LIBRARIES-SHARED-FACADE-PACKAGES:`, `ALL-LIBRARIES-UNION-SIBLINGS:`, `ALL-LIBRARIES-COMBINED-E2E:` lines) | ✅ | ✅ green |
| 93-02-01 | 02 | 2 | COMMUNITY-13 | full-repo blanket gate + worktree reproduction | `./gradlew build --continue` (fresh, full repo) + a disposable-worktree reproduction at `b95c29455c8a45963051cb05e0391f037fa3f4c7` for every failing test class; `grep -F "## Blanket gate"` + attribution-row count on `93-GATE-EVIDENCE.md` | ✅ | ✅ green |
| 93-02-02 | 02 | 2 | COMMUNITY-13 | zero-engine-fix verification (whole milestone range, no phase-tag filter) | `git diff --stat b95c29455c8a45963051cb05e0391f037fa3f4c7..HEAD -- '*/src/main/*'` + per-commit attribution via `git show`/`git log`; `grep -E "^PHASE93-GATE: "` and `grep -cE "6aa5b064\|864fe43c\|0a8a5aff"` on `93-GATE-EVIDENCE.md` | ✅ | ✅ green |
| 93-02-03 | 02 | 2 | COMMUNITY-13 | bookkeeping / docs | `grep -F "[x] **COMMUNITY-13**"` + traceability row on REQUIREMENTS.md; `grep -F "[x] **Phase 93:"` on ROADMAP.md; `grep -E "^status: complete"` on this file | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AllLibrariesCollisionTest.kt` — ROADMAP
  success criterion 2 (the full 10-library, 9-derivable cross-sweep collision check) — COMMUNITY-13
- [x] `.planning/phases/93-closing-disclosure-collision-blanket-gate/93-GATE-EVIDENCE.md` — all four sections
  (disclosure re-confirmation, collision check, blanket gate, zero engine fix) and the `PHASE93-GATE:` verdict
  — COMMUNITY-13

No test framework install needed — `kettle-testkit:test`, the full repo's own Gradle build, and JUnit 5 are
already fully configured; only the two files above need to be created/filled this phase.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Every failing test in the fresh full blanket gate is correctly attributed to one of the 3 corrected pre-existing clusters (not waved through as "probably the same as before") | COMMUNITY-13 | Judgment against byte-for-byte error-text comparison on a disposable worktree; the greps only confirm the attribution table exists, not that each row's classification is correct | Read `93-GATE-EVIDENCE.md`'s own `## Blanket gate` attribution table against the worktree reproduction output and `87-GATE-EVIDENCE.md`'s own recorded error text for clusters that existed there |
| Each of the 3 zero-engine-fix commits is correctly attributed to a pre-existing (not sweep-disclosed) bug | COMMUNITY-13 | Requires reading each commit's own message/diff and cross-checking `docs/FEATURE_PARITY.md`'s Known-gaps section by hand; the grep only confirms the 3 SHAs appear in the evidence file, not that the attribution reasoning is sound | Read `93-GATE-EVIDENCE.md`'s own `## Zero engine fix` section against `git show 6aa5b064`, `git show 864fe43c`, `git show 0a8a5aff`, and `docs/FEATURE_PARITY.md`'s Known-gaps section |

---

## Scope Decision

Scope Decisions locked by `93-RESEARCH.md` and this plan, to be confirmed as applied once execution completes:

- **`moshi-kotlin` is excluded from `AllLibrariesCollisionTest.kt` entirely** — its headline jar's whole-jar
  derivation abort is already pinned by Phase 90's own `JsonReflectiveLibrariesCollisionTest`; re-attempting it
  here would only re-confirm an already-measured abort at the cost of real wall-clock time, not a new finding.
- **Milestone archival (`.planning/PROJECT.md`, `.planning/MILESTONES.md`, a git tag,
  `.planning/milestones/v0.15-ROADMAP.md`) and the post-milestone audit
  (`.planning/research/post-v0.15-repo-audit.md`) are explicitly out of scope for both plans in this phase** —
  they belong to the coordinator, after an independent `gsd-verifier` re-run of this phase's own claims.
- **The one optional `docs/FEATURE_PARITY.md` polish item** (sharpening the existing "data object"/"Concrete
  `open` methods" rows to cite fix commits `6aa5b064`/`864fe43c`/`0a8a5aff`) is explicitly NOT a Phase-93
  blocker — flagged as a candidate line item for the post-milestone audit's "cleanup" pass, not fixed here.
- **A naive "is the `*/src/main/*` diff empty" check is explicitly rejected** as the zero-engine-fix
  verification method — the diff is NOT empty (3 commits, 8 files), and the correct check is the two-step
  per-commit attribution this plan's own 93-02 Task 2 performs.

**To be confirmed as applied** (93-02 Task 3 finalization, after execution):

- [x] `moshi-kotlin`'s exclusion confirmed as applied (zero `kettle.moshiKotlinJvm.files` reference in the new
  test file -- confirmed by 93-01-SUMMARY.md's own grep check).
- [x] No milestone-archival file (`PROJECT.md`, `MILESTONES.md`, a git tag) was touched by either plan --
  `git diff --stat HEAD~5 HEAD -- .planning/PROJECT.md .planning/MILESTONES.md` is empty across every
  93-01/93-02 commit, and zero `git tag` command was run.
- [x] The `docs/FEATURE_PARITY.md` polish item was flagged in 93-02-SUMMARY.md as a candidate line item for
  the post-milestone audit, not fixed here -- `docs/FEATURE_PARITY.md` was never touched by either plan
  (`git diff --stat HEAD~5 HEAD -- docs/FEATURE_PARITY.md` is empty).
- [x] The zero-engine-fix verification used the whole-range, non-phase-tag-filtered diff
  (`b95c29455c8a45963051cb05e0391f037fa3f4c7..HEAD`), and found exactly the 3 named commits
  (`6aa5b064`, `864fe43c`, `0a8a5aff`), zero others.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the collision test, the gate-evidence file)
- [x] No watch-mode flags
- [x] Feedback latency < 2 hours (bounded by the full blanket gate -- the slowest single command this
  milestone runs, by deliberate, documented design; measured at 51m 36s, within budget)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-20.
