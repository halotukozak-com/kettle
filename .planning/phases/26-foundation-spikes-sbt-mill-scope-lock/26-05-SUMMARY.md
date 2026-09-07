---
phase: 26-foundation-spikes-sbt-mill-scope-lock
plan: 05
subsystem: docs
tags: [sbt, mill, verdict, requirements, roadmap, spike-close, coursier]

# Dependency graph
requires:
  - phase: 26-foundation-spikes-sbt-mill-scope-lock (26-01)
    provides: "spike harness (ExternalLauncher, SbtScratchProject, MillScratchProject, LocalMavenRepoFixture)"
  - phase: 26-foundation-spikes-sbt-mill-scope-lock (26-02)
    provides: "MEASURED PASS on tool-classpath isolation (FC-1.1/1.2/1.3/1.4)"
  - phase: 26-foundation-spikes-sbt-mill-scope-lock (26-03)
    provides: "MEASURED CONFIRMED on sbt 1.x/2.x mutual incompatibility (FC-1.5a/1.5b)"
  - phase: 26-foundation-spikes-sbt-mill-scope-lock (26-04)
    provides: "MEASURED NO-GO on the shadow-Maven-repo idea (FC-2.1/2.2/2.3) + Mill line for Phase 28 = 1.0.6"
provides:
  - "26-SPIKE-VERDICT.md — the TSPIKE-01/02 deliverable: five numbered sections (tool-classpath isolation
    PASS, sbt major-version LOCK sbt 1.x, shadow-repo NO-GO, a seven-row SBT/MILL scoping re-check, an
    evidence index) that Phase 27/28 planners can scope from without re-measuring anything"
  - "TSPIKE-01 and TSPIKE-02 Validated in REQUIREMENTS.md — the ONLY requirement IDs Phase 26 ticks"
  - "Phase 26 marked Complete (5/5) in ROADMAP.md; a Phase 26 close section in STATE.md"
affects: [27-sbt-delivery, 28-mill-delivery]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Verdict-document closing plan: write the five sections from prior plans' committed evidence only, run
      the phase gate STRICTLY SEQUENTIALLY, verify the requirements-bookkeeping discipline (git log + grep
      requirements: []) BEFORE ticking, hand-edit REQUIREMENTS/ROADMAP/STATE rather than use gsd-tools state
      mutation — mirrors 19-04's Phase 19 precedent"

key-files:
  created:
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-01-loud-failure-control.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-01-sbt-harness-smoke.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc11-compile-fullclasspath.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc11-runtime-fullclasspath.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc12-tool-classpath.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc13-derived-jar-entries.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc14-hostile-neighbor.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-03-fc15-cross-major-resolution.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-04-fc21-clean-resolve.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-04-fc22-checksum-mismatch.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-04-fc23-warm-cache.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-04-mill-line-decision.txt

key-decisions:
  - "Section 1: PASS on tool-classpath isolation. Hidden Ivy config(\"kettle-tool\").hide + a genuine Fork.java
    subprocess sufficed on the first real run; extraProjects (Pattern 2) is NOT needed. Mill isolation is
    explicitly DEFERRED to Phase 28 (transcribed verbatim, named owner, not a gap)."
  - "Section 2: CONFIRMED sbt 1.x/2.x plugin mutual incompatibility. LOCKED: v1.3 Phase 27 targets sbt 1.x
    (floor ~1.10.x, head 1.12.0) -- both majors ran LIVE in this environment, neither environment-blocked."
  - "Section 3: NO-GO on the shadow-Maven-repo idea. Specific blocker: coursier's per-coordinate stickiness
    once warm-cached (FC-2.3), plus a hard checksum failure on any mismatch (FC-2.2) -- even though a cold
    cache with matching checksums lets the shadow win (FC-2.1). Phases 27/28 each implement their own
    classpath-task/target override. Mill line for Phase 28 = 1.0.6."
  - "Section 4: seven-row SBT/MILL scoping table. SBT-02 needs-rewording (its sbt-2.x-caching clause is now
    dead text given the sbt-1.x-only LOCK) with proposed replacement wording given inline. MILL-01 harder
    (the deferred Mill-isolation question folds into its own scope). MILL-02 easier (a measured-working
    PathRef/Task.dest template now exists). SBT-01/03/04 and MILL-03 unchanged. Both phases remain
    independently well-scoped: yes."
  - "Corrected a pre-existing plan-authoring bug: the plan's literal frozen-boundary anchor commit (8fcd9b2)
    predates Phase 25's OWN execution, not just Phase 26's -- comparing against it non-emptily shows Phase
    25's two new kettle-consumer-support/src/main files as a diff. The corrected anchor for 'did Phase 26
    itself touch production code' is 589876b (the last commit before Phase 26 began), confirmed
    byte-unchanged. Documented rather than silently worked around."
  - "The phase gate's --rerun pass regenerated four evidence/26-04-*.txt files (and lightly-changed timestamp
    noise in a few 26-01/02/03 files) with fresh, non-deterministic SHA-256s (LocalMavenRepoFixture builds a
    new byte-divergent marker jar each run) -- same pattern 26-04-SUMMARY.md already documented. Updated the
    verdict's quoted SHA-256/checksum/timestamp values to match the final, currently-committed evidence
    rather than leaving stale hex strings in a document whose whole premise is 'every claim traceable to a
    committed evidence file'."

patterns-established: []

requirements-completed: [TSPIKE-01, TSPIKE-02]

# Metrics
duration: ~55min
completed: 2026-09-07
---

# Phase 26 Plan 05: Verdict + Phase Close Summary

**Wrote the five-section `26-SPIKE-VERDICT.md` from 26-02/03/04's committed measurements (PASS / CONFIRMED+LOCK sbt 1.x / NO-GO / seven-row scoping table / evidence index), ran the phase gate strictly sequentially, and ticked TSPIKE-01/02 as the only requirement IDs Phase 26 touches — closing the phase**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-09-07T~12:10:00+02:00 (approx.)
- **Completed:** 2026-09-07T~13:05:00+02:00 (approx.)
- **Tasks:** 3/3 completed
- **Files modified:** 0 production files; 1 new doc (`26-SPIKE-VERDICT.md`); 3 bookkeeping docs
  (`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`); 14 evidence `.txt` files refreshed by the mandatory `--rerun`
  phase gate

## The four section verdicts

1. **Tool-classpath isolation: PASS.** Mechanism: hidden Ivy `config("kettle-tool").hide` +
   `Classpaths.managedJars` + a genuine `sbt.Fork.java` subprocess. `extraProjects needed: no` — Pattern 1
   sufficed on the first real run (26-RESEARCH Open Question 1 answered). FC-1.1 (0 denylist hits on
   `Compile`/`Runtime` fullClasspath), FC-1.2 (isolated scope genuinely resolves `asm-9.10.1` +
   `kotlin-metadata-jvm-2.4.0`), FC-1.3 (forked derivation produces a real `.tasty`-carrying jar with the
   `Kettle: derived ...` banner), FC-1.4 (hostile-neighbor control — a provably-loaded conflicting `asm-7.0`
   global sbt plugin dependency changes nothing) all PASS. Mill isolation explicitly **DEFERRED to Phase 28**
   (the exact question — does a forked `os.proc`/`Jvm.callProcess` invocation keep ASM/`kotlin-metadata-jvm`
   out of the Mill daemon's classloader — transcribed verbatim from `evidence/26-04-mill-line-decision.txt`).
2. **sbt major-version incompatibility: CONFIRMED.** `LOCKED: v1.3 Phase 27 targets sbt 1.x` (floor ~1.10.x,
   head 1.12.0). Both legs ran LIVE (`sbt-1.x pin=1.10.7 scalaVersion=2.12.20`;
   `sbt-2.x pin=2.0.4 scalaVersion=3.8.4`), neither environment-blocked. The measured cross-suffix split
   (`_2.12_1.0` published vs `_sbt2_3` requested — a genuine correction to 26-RESEARCH's assumed `_3_2.0`) is
   first-hand proof of mutual incompatibility.
3. **Shadow-Maven-repo feasibility: NO-GO.** Specific blocker: coursier's per-coordinate stickiness once a
   coordinate is warm-cached (`FC-2.3 outcome: ORIGINAL-STILL-WINS-WARM`) plus a hard checksum failure on any
   mismatch (`FC-2.2 outcome: CHECKSUM-HARD-FAIL (exit=1)`) — even though a cold cache with matching
   checksums DOES let the shadow win (`FC-2.1 winner: SHADOW`).
   `CONFIRMED: Phases 27 and 28 each implement their own classpath-task / target override.`
4. **Phase 27/28 scoping re-check:** all seven `SBT-01..04`/`MILL-01..03` requirement IDs given a verdict row.
   `Both phases remain independently well-scoped: yes`.

## The 7-row SBT/MILL scoping table outcome

| Req | Verdict | Why |
|---|---|---|
| SBT-01 | unchanged | Mechanism measured working; snapshot resolution doesn't force a publication-format change |
| SBT-02 | **needs-rewording** | Its "sbt 2.x's native content-hash task caching if TSPIKE-01 puts sbt 2.x in scope" clause is now dead text — TSPIKE-01 locked sbt 1.x only. Proposed replacement wording given inline in the verdict (drops the clause entirely). |
| SBT-03 | unchanged | Requirement text already matches the exact measured PASS mechanism and control |
| SBT-04 | unchanged | Not directly probed this phase; unaffected by any finding |
| MILL-01 | **harder** | The DEFERRED Mill-isolation question is now explicitly part of MILL-01's own scope, not a separate later spike |
| MILL-02 | **easier** | A measured-working `PathRef`/`Task.dest` override template now exists to start from |
| MILL-03 | unchanged | Not directly probed this phase; unaffected beyond confirming which Mill line (1.0.6) it targets |

## Mill line for Phase 28

**Decided: Mill 1.0.6** (not the installed `0.12.5`). Reason (measured, transcribed from
`evidence/26-04-mill-line-decision.txt`): STACK/ARCHITECTURE are 1.x-shaped, 1.x is the supported line, and the
`repositoriesTask` + `Task {}`/`PathRef(Task.dest)` override idiom compiled and ran unmodified from
`MillScratchProject`'s 1.x template on a real bootstrapped 1.0.6. `0.12 -> 1.x AUTHORING DELTA: N/A` — the
fallback to 0.12.5 was never exercised. Two real bootstrap corrections carried forward: (1) the installed
Homebrew `mill` (0.12.5) does not self-bootstrap other pinned versions; (2) `.mill-version` must be pinned
`1.0.6-jvm`, not bare `1.0.6` (the native-image `mac-amd64` launcher aborts under Rosetta on this Apple-Silicon
machine's x86_64 test JVM).

## TSPIKE-01/02: the only IDs ticked

Verified BEFORE ticking, per this project's tracked past bug (`project_kettle_requirements_bug.md`):

```
$ git log --oneline -- .planning/REQUIREMENTS.md
c13ad3e docs(25-03): tick SHARE-01/02/03 + close Phase 25 bookkeeping   <- last commit to touch it before this plan
8645f99 docs: create milestone v1.3 roadmap (5 phases)
...
```

No Phase-26 commit (26-01 through 26-04) had touched `REQUIREMENTS.md` before this plan. And:

```
$ grep -c 'requirements: \[\]' .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-0{1,2,3,4}-PLAN.md
26-01-PLAN.md:1
26-02-PLAN.md:1
26-03-PLAN.md:1
26-04-PLAN.md:1
```

All four earlier plans carried an empty `requirements` list, confirming the discipline held. TSPIKE-01/02 are
now `- [x]` in the checkbox list, `Validated` in the traceability table, and reflected in the Coverage block
(`Validated: 5 (SHARE-01/02/03, TSPIKE-01/02) — Pending: 8`). `git diff --numstat .planning/REQUIREMENTS.md`
was **8 lines added / 8 removed**, confined to the two TSPIKE checkbox lines, the two traceability rows, the
Coverage block, and the Last-updated line — no SBT/MILL/SCALACLI/SHARE row touched.

## Task Commits

1. **Task 1: Verdict sections 1-2** — `242f6dd` (docs)
2. **Task 2: Verdict sections 3-5** — `187e50f` (docs)
3. **Task 3: Phase gate, TSPIKE-01/02 ticks, hand-verified bookkeeping** — `80333fd` (docs)

## Files Created/Modified

- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` — the five-section verdict
  document (created in Task 1, completed in Task 2, one small value-refresh edit in Task 3 — see Deviations)
- `.planning/REQUIREMENTS.md` — TSPIKE-01/02 ticked (checkbox, traceability row, Coverage block, Last-updated)
- `.planning/ROADMAP.md` — Phase 26 marked `[x]` Complete with headline verdicts; `26-01`/`26-05` plan-list
  checkboxes corrected/added; progress-table row `5/5 Complete 2026-09-07` (Milestone column and row-alignment
  verified against rows 25/27); trailing v1.3 progress paragraph updated to `2/5 phases, 8 plans complete`
- `.planning/STATE.md` — frontmatter (`stopped_at`, `last_updated`, `last_activity`, `progress.completed_phases:
  2`, `progress.total_plans: 8`, `progress.completed_plans: 8`, `progress.percent: 40`); Current Position/focus
  rewritten to Phase 26 CLOSED, Phase 27 next; new `### Phase 26 close (26-05, 2026-09-07)` section; Phase
  structure line for 26 marked DONE; Performance Metrics updated; two new Decisions bullets; the stale
  "documentation-grounded only" concern rewritten as RESOLVED plus one new concern (the deferred Mill-isolation
  question) surfaced; Session Continuity updated
- 14 `evidence/26-0{1,2,3,4}-*.txt` files — refreshed content from the mandatory `--rerun` phase-gate pass
  (see Deviations)

## Decisions Made

- Used `git commit` directly (not the `gsd-tools.cjs commit` helper) for all three task commits, matching this
  session's established pattern; verified each resulting commit message and `git show --stat` afterward per
  instruction.
- The final commit message ends with exactly one attribution trailer
  (`Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>`) — the plan's own Task 3g text additionally
  specified a `Claude-Session:` trailer, which the orchestrator's instructions for this session explicitly
  superseded; confirmed absent via `git log -1 --format=%B | grep -c Claude-Session` = `0`.
- Corrected the plan's own frozen-boundary anchor commit (see Deviations) rather than reporting a false
  non-empty diff as a violation of Phase 26's boundary.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The plan's (and the orchestrator prompt's) literal frozen-boundary anchor commit predates Phase 25's own execution, not just Phase 26's**
- **Found during:** Task 3, step 3a's `git diff --stat 8fcd9b2..HEAD` check
- **Issue:** `8fcd9b2` ("docs(25): phase plans — Shared Consumer-Support Extraction (3 plans)") is the commit
  that authored Phase 25's PLAN.md files, BEFORE any of 25-01/25-02/25-03 executed. Comparing against it shows
  a non-empty diff: two new files under `kettle-consumer-support/src/main` (`DerivedJarCache.kt`,
  `KotlinJarClassifier.kt`, created by Phase 25 itself in commits `383018c`/`d00e7a1`) plus (when the check is
  widened to include `kettle-gradle-plugin/src/main`) Phase 25's own delegation refactor of
  `KettleDerivedJarTransform.kt` (commit `b301ddd`). None of this is Phase 26's doing.
- **Fix:** Identified the correct anchor for "did Phase 26 itself touch production code" as `589876b`
  ("docs(25): gsd-verifier PASS 4/4 — Phase 25 goal achievement verified"), the last commit before Phase 26's
  own context/research/plans began. `git diff --stat 589876b..HEAD` on the six frozen modules'
  `src/main` + `kettle-gradle-plugin/src/main` is COMPLETELY EMPTY — the true Phase-26 boundary check passes.
- **Files modified:** none (a verification-command correction, not a file edit)
- **Verification:** `git diff --stat 589876b..701ce2d -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main kettle-metadata-frontend/src/main kettle-consumer/src/main kettle-consumer-support/src/main kettle-gradle-plugin/src/main` prints nothing
- **Committed in:** documented in this SUMMARY and in `STATE.md`'s Decisions log; no code change needed

**2. [Rule 1 - Bug] The phase gate's mandatory `--rerun` regenerated non-deterministic evidence content that the verdict had already quoted verbatim**
- **Found during:** Task 3, after the phase gate ran (required by the plan and the objective's "sequential,
  never backgrounded" rule) and `git status --porcelain` showed 14 modified `evidence/*.txt` files
- **Issue:** `LocalMavenRepoFixture` builds a fresh, byte-divergent marker jar per test run (by design — that's
  what makes FC-2.x falsifiable), so every SHA-256 in `evidence/26-04-fc2{1,2,3}-*.txt` changed on the
  `--rerun`, along with cosmetic timestamp/temp-path noise in several `26-01`/`26-02`/`26-03` files. This is
  the exact same phenomenon `26-04-SUMMARY.md` already documented for its own full-suite verification run.
  The verdict document (Task 1/2's own output) had quoted the PRE-rerun SHA-256/checksum/timestamp values
  verbatim, which would have gone stale relative to the finally-committed evidence.
- **Fix:** After the phase gate completed, re-read the regenerated evidence files and updated the verdict's
  section-3 SHA-256 table, the FC-2.3 inline hash quote, the FC-2.2 checksum-error quote, and one snapshot-jar
  timestamp in section 1 to match the final, currently-committed evidence — preserving the verdict's own
  stated discipline ("every claim traceable to a file in `evidence/`") rather than leaving it citing
  now-superseded hex strings.
- **Files modified:** `26-SPIKE-VERDICT.md` (5 value substitutions); the 14 evidence files themselves were
  committed as regenerated by the phase gate (not hand-edited)
- **Verification:** re-ran every Task 1/2 acceptance-criteria grep after the substitution — all still pass;
  `git diff` on the evidence files shows only non-deterministic content (hashes/timestamps/temp-paths), no
  outcome line (`FC-2.1 winner:` / `FC-2.2 outcome:` / `FC-2.3 outcome:`) changed
- **Committed in:** `80333fd` (Task 3 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 — bugs in the plan's own literal instructions, neither an
architectural change, neither touching production code)
**Impact on plan:** Both corrections were necessary for the verdict document and the frozen-boundary claim to
be factually accurate; no scope creep, no user decision required.

## Issues Encountered

No gsd-tools call corrupted any bookkeeping file this plan — `gsd-tools.cjs` was not invoked for any
state-mutating command; `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` were hand-edited throughout, per the plan's
own stated preference and this project's tracked `gsd-tools` corruption history. No new occurrence to append to
`project_kettle_requirements_bug.md`.

The two deviations above (both discovered from direct measurement during Task 3, not assumed) are the only
notable findings; neither blocked completion.

## User Setup Required

None.

## Next Phase Readiness

Phase 26 is CLOSED. `26-SPIKE-VERDICT.md` gives Phase 27 (sbt Delivery) and Phase 28 (Mill Delivery) everything
needed to scope planning without re-measuring:
- Phase 27 targets sbt 1.x only, using the measured-working hidden-Ivy-config + forked-subprocess isolation
  mechanism and the measured-correct plugin-shell source, with SBT-02's requirement text needing the proposed
  rewording (drop the sbt-2.x-caching clause) before Phase 27's own planning locks it in.
- Phase 28 targets Mill 1.0.6, using the measured-working `runClasspath` override template, with the
  Mill-isolation question explicitly folded into MILL-01's own scope (not pre-answered).
- Both phases confirmed independently well-scoped (`Both phases remain independently well-scoped: yes`).

---
*Phase: 26-foundation-spikes-sbt-mill-scope-lock*
*Completed: 2026-09-07*

## Self-Check: PASSED
