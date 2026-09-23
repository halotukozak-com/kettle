---
phase: 42-core-docs-refresh-architecture-usage-modules
plan: 02
subsystem: docs
tags: [architecture, documentation, mill, scala-cli, caching]

dependency_graph:
  requires: []
  provides:
    - "docs/ARCHITECTURE.md naming all three generation paths and all twelve modules"
  affects:
    - "docs/ARCHITECTURE.md"

tech_stack:
  added: []
  patterns:
    - "Modules-at-a-glance inventory delegating per-module detail to MODULES.md"

key_files:
  created: []
  modified:
    - docs/ARCHITECTURE.md

decisions:
  - "Renamed '## Two delivery paths, one shared core' to '## Three generation paths, one shared core' and
    added a Path 3 (Scala 2 -> TASTY, deferred, not started) subsection, per the cross-doc terminology
    locked in 42-CONTEXT.md."
  - "Renamed '## Frozen boundaries and scope locks' to '## Scope locks' and deleted the entire stale
    v1.3-frozen-boundary policy paragraph, keeping only the two still-true build-tool-specific facts
    (sbt 1.x/2.x incompatibility, shadow-Maven-repo NO-GO)."
  - "Replaced the false '### Mill and scala-cli — Not yet implemented' section with two real subsections
    describing the shipped KettleModule/KettleClasspathOverride mechanism and the scala-cli export --sbt/
    --mill redirect, naming the real ScalaCliExportSbtTest/ScalaCliExportMillTest harnesses."
  - "Attributed DerivedJarCache to both the sbt and Mill delivery layers in the caching section (previously
    claimed sbt-only with a speculative scala-cli mention)."

metrics:
  duration_minutes: 25
  completed: 2026-09-17
---

# Phase 42 Plan 02: Refresh docs/ARCHITECTURE.md through v1.5 Summary

Rewrote `docs/ARCHITECTURE.md` to name all three generation paths (author-side, consumer-side, and the
deferred Scala 2 -> TASTY path) and all twelve current modules, replacing the false "Mill and scala-cli —
Not yet implemented" section with the real shipped Mill delivery mechanism and scala-cli redirect.

## What Changed

**Task 1 — Generation paths and module inventory.** Fixed the opening sentence to say "the generation
paths" instead of "both delivery paths". Inserted a new `## Modules at a glance` section (12 one-clause
bullets, one per module, including `kettle-util`) immediately after `## The problem`, pointing to
`MODULES.md` for per-module detail. Renamed `## Two delivery paths, one shared core` to
`## Three generation paths, one shared core` and rewrote its opening paragraph to introduce all three
paths. Dropped the stale `v1.2 Phase 20` phase citation from the differential-equivalence-harness sentence.
Added a new `### Path 3 — Scala 2 → TASTY (deferred, not started)` subsection after Path 2, describing the
deferred Scala 2 front end and why the Kotlin paths shipped first.

**Task 2 — Real Mill/scala-cli sections, caching fix, scope-locks rewrite.** Rewrote the caching section's
attribution paragraph: the sbt and Mill delivery layers both use `DerivedJarCache`; Gradle does not (native
`@CacheableTransform` caching instead); Mill layers its own `.dest`-rooted `PathRef` task cache on top.
Replaced `### Mill and scala-cli` (a single "Not yet implemented" paragraph) with two real subsections:
`### Mill (kettle-mill-plugin, ...)` describing `KettleModule`'s `compileClasspath`/`runClasspath`
overrides, the out-of-process `ConsumerMain` fork, `DerivedJarCache` lookup, and the `_mill1` cross-suffix
convention; and `### scala-cli — redirect only, by architecture` describing the `export --sbt`/`--mill`
redirect and naming the real `ScalaCliExportSbtTest`/`ScalaCliExportMillTest` harnesses. Renamed
`## Frozen boundaries and scope locks` to `## Scope locks`, deleted the entire stale v1.3-frozen-boundary
paragraph (three milestones stale; v1.4/v1.5 lifted it), and replaced the transition sentence and citation
that referenced `.planning/phases/26-.../26-SPIKE-VERDICT.md` with a plain factual statement, keeping both
bullets' substance (sbt 1.x/2.x cross-suffix incompatibility; the shadow-Maven-repo NO-GO) unchanged except
for `Mill's planned PathRef-returning task override` -> `Mill's PathRef-returning task override` (no longer
planned, it shipped). Fixed the sbt subsection's stale `shipped v1.3 Phase 27` heading citation, its
`.planning/phases/27-.../27-GATE-EVIDENCE.md §6` closing citation, its `"Frozen boundaries and scope locks"`
cross-reference, and the anti-patterns section's `tracked as explicit lessons in .planning/research/`
clause.

## Deviations from Plan

### Environment hazard (not a Rule 1-4 fix, documented for the orchestrator)

**Concurrent plan executors sharing one working directory.** During execution, plans 42-01, 42-03, and
several Phase 44 plans were being executed concurrently by other agent processes against this same git
working directory (not isolated worktrees). This caused two observable races:

1. Task 1's own edit to `docs/ARCHITECTURE.md` (the Modules-at-a-glance section and Path 3 rename) was
   staged via `git add`, but before this plan could commit it, a concurrent process (`chore(44-01):
   gitignore .gate-worktrees/ for blanket-gate script`, commit `ee402376`) ran its own `git commit` and
   swept up this plan's staged `docs/ARCHITECTURE.md` changes along with its own `.gitignore`/`docs/USAGE.md`
   changes. The content is correct and present on disk (verified byte-for-byte against Task 1's intended
   output before proceeding to Task 2), but Task 1's own changes are attributed to commit `ee402376`
   rather than a dedicated `docs(42-02)` commit.
2. `.planning/ROADMAP.md` and `.planning/STATE.md` were concurrently being edited (uncommitted) by the
   42-01 executor while this plan ran. This plan's own bookkeeping edits (below) were made as minimal,
   targeted `Edit` calls against the then-current on-disk state of both files to reduce the chance of
   clobbering the concurrent 42-01 executor's own edits, but this is a best-effort mitigation, not a
   guarantee — the orchestrator should verify both files' final state once all Phase 42 (and Phase 44)
   plans have finished.

Task 2's own edits (the caching/Mill/scala-cli/scope-locks rewrite) were staged and committed immediately
after verification passed, with `git status --short` checked immediately before staging to confirm only
`docs/ARCHITECTURE.md` was dirty — that commit (`docs(42-02): refresh docs/ARCHITECTURE.md through v1.5`,
see below) is clean and contains only this plan's own file.

No other deviations. Both tasks' `<verify>` blocks and the plan-level `<verification>` block all passed.

## Commits

- `ee402376` (attributed to a concurrent process's own commit; contains Task 1's `docs/ARCHITECTURE.md`
  changes — see Deviations above)
- `c77c0489` — `docs(42-02): refresh docs/ARCHITECTURE.md through v1.5` (Task 2's changes; also the commit
  that carries the plan's mandated exact subject line)

## Self-Check: PASSED

- `docs/ARCHITECTURE.md` exists and contains `## Modules at a glance`, `## Three generation paths, one
  shared core`, `### Path 3 — Scala 2 → TASTY (deferred, not started)`, `## Scope locks`,
  `### Mill (\`kettle-mill-plugin\`...)`, `### scala-cli — redirect only, by architecture` — verified via
  the plan's own `<verify>` grep commands, all passing (`TASK1-OK`, `TASK2-OK`).
- Commit `c77c0489` verified present via `git log --oneline`.
- Commit `ee402376` verified present via `git log --oneline` (contains Task 1's changes per the Deviations
  section above).
- `git status --short` immediately before the Task 2 commit showed only `docs/ARCHITECTURE.md` modified.
- `.planning/REQUIREMENTS.md` still shows `- [ ] **DOCS-01**` (unticked, as instructed).
