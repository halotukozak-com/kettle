# Phase 142: DEDUP-11 — Repo-Wide Helper Deduplication - Context

**Gathered:** 2026-11-09
**Status:** Ready for planning
**Source:** Orchestrator-written (discuss-phase skipped per repo precedent; no product-scope choice)

<domain>
## Phase Boundary

Copy-pasted helper functions across the repo (mostly test sources) are consolidated into one shared
definition each, or kept with a recorded reason. Measurement tool:
`.planning/phases/142-dedup-11-repo-wide-helper-deduplication/142-duplicate-scan.py`
(`python3 -I -B <script> <repo-root> <out.json>`; groups functions whose whitespace/comment-normalized bodies
are byte-identical across 2+ files). Initial run 2026-11-09: 124 groups / 254 redundant copies.

</domain>

<decisions>
## Implementation Decisions

### Measurement
- Research re-runs the scan fresh and also measures near-duplicates (same name + same shape with small,
  parameterizable variations). Every group gets a verdict: consolidate (target file, module, visibility) or
  keep (reason).

### Placement
- A shared helper must be reachable from every caller without a forbidden module edge. `kettle-consumer`
  cannot depend on `kettle-testkit`; verify every edge against each module's `build.gradle.kts`.
- Test-only helpers go into a test-fixtures / testkit location, never into a module's production API.
- Where production code (`src/main`) already defines the helper, test copies reuse it.

### Scope exclusions (owned by other phases)
- DEDUP-10's `classNodeOf` / `metadataAnnotation()` / `reconstructMetadataAnnotation()` sites (Phase 136,
  deferred under foreign writers). Any NEW copies beyond Phase 136's list are listed, not silently absorbed.
- The `consumerResult` / `consumerResultWithoutWerror` / `compileConsumer` `ScalaOracle.compile` wrappers in
  `kettle-compiler-plugin` that Phases 138-140 migrate away.

### Sequencing
- Phase 142 depends on Phase 140. Plans name every file that overlaps with Phases 138-140 (their PLAN.md
  `files_modified` and 137-TRIAGE.md's migrated files) and sequence those plans last.
- Plans split by module/wave with disjoint `files_modified`.
- A closing plan re-runs the scan (zero unexplained groups) and runs a before/after test-count parity gate
  (pass/fail/skip) per touched module.
- Only the closing plan edits REQUIREMENTS.md / ROADMAP.md / STATE.md ticks.

### Claude's Discretion
- Exact target file names for new shared helpers, grouping of plans into waves, near-duplicate threshold.

</decisions>

<canonical_refs>
## Canonical References

- `.planning/ROADMAP.md` — `### Phase 142` section (goal, success criteria)
- `.planning/REQUIREMENTS.md` — DEDUP-11, DEDUP-10
- `.planning/phases/136-v2-11-residual-mechanical-cleanup/deferred-items.md` — DEDUP-10 deferred sites
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-TRIAGE.md` — files Phases 138-140 migrate
- `.planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-0*-PLAN.md` — Phase 138 files_modified
- `.planning/phases/142-dedup-11-repo-wide-helper-deduplication/142-duplicate-scan.py` — the scan tool
- Every module's `build.gradle.kts` — dependency edges

</canonical_refs>

<deferred>
## Deferred Ideas

None beyond the scope exclusions above.

</deferred>

---

*Phase: 142-dedup-11-repo-wide-helper-deduplication*
*Context gathered: 2026-11-09 (orchestrator, discuss-phase skipped)*
