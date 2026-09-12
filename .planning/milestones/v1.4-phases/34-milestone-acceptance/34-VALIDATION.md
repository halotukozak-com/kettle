---
phase: 34
slug: milestone-acceptance
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-10
---

# Phase 34 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | None in the traditional sense — `examples/consumer-showcase` is an sbt example project with no test sources; acceptance is a real `sbt run` execution with captured, asserted stdout, matching this exact example's own precedent (v1.0 Phase 8, v1.2 Phase 24) |
| **Config file** | `examples/consumer-showcase/build.sbt` / `run.sh` (unchanged mechanism) |
| **Quick run command** | `cd examples/consumer-showcase && sbt compile` (interim compile-only check, faster than the full three-step run) |
| **Full suite command** | `cd examples/consumer-showcase && ./run.sh` (full three-step: publish Kettle modules → publish sbt plugin → `sbt run`) |
| **Estimated runtime** | ~1-2min compile-only / ~5-10min full `run.sh` (includes publishing Kettle modules + sbt plugin) |

---

## Sampling Rate

- **After every task commit:** `cd examples/consumer-showcase && sbt compile` where feasible (catches compile errors faster than a full run); a full `./run.sh` where the task changes runtime behavior, not just compile shape
- **After every plan wave:** full `./run.sh`, output captured to an evidence file (matching this milestone's own `evidence/` convention used by every other Phase 30-33 plan)
- **Before `/gsd:verify-work`:** full `./run.sh` must be green with all four fixed constructs demonstrably exercised
- **Max feedback latency:** ~10min (bounded by the full three-step publish+run cycle)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 34-0X-XX | TBD | 0 | EXAMPLE-01 | spike | throwaway compile-only probe of http4k's `bind`/`routes` DSL against real http4k-core:6.58.0.0 (Open Question 1 / Pitfall 2 from RESEARCH.md) | ❌ Wave 0 — new, throwaway | ⬜ pending |
| 34-0X-XX | TBD | TBD | EXAMPLE-01 | e2e | `cd examples/consumer-showcase && ./run.sh`, captured output asserted against expected literal fragments (reusing the exact literal values already proven in the four kettle-testkit consumer-proof tests) | ✅ `run.sh` exists unchanged; the capture/assert step is new work | ⬜ pending |
| 34-0X-XX | TBD | TBD | EXAMPLE-01 | docs | README's "What this found" section rewritten to reflect fixed-vs-residual gap state, citing `.planning/research/post-v1.4-candidates.md`/`unsupported-construct-triage.md` by name | n/a (doc task) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Exact task IDs finalized by the planner; this table's rows are the required verification points the plan must cover.*

---

## Wave 0 Requirements

- [ ] The Pitfall 2 / Open Question 1 verification spike (http4k routing DSL risk against the real jar) — a throwaway compile-only probe, not a committed test file, run FIRST before the full `EventApi` rewrite. If it crashes the same way `Wildcard` does, the plan must fall back to hand-rolled dispatch (already flagged as a fallback by RESEARCH.md) rather than treating it as a blocker requiring a new fix.
- [ ] No `kettle-testkit` test file gap — CONTEXT.md is explicit that no new consumer-proof test is needed; the example project itself is the proof.
- [ ] Decide (closing plan's own call) whether `run.sh`'s captured stdout gets a lightweight automated assertion (a wrapper script `grep`-checking for expected literal fragments) or stays a manually-reviewed transcript — either is acceptable per v1.0 Phase 8 / v1.2 Phase 24's own precedent, but the decision must be explicit and documented, not silently skipped.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Full end-to-end stdout review | EXAMPLE-01 | `run.sh`'s output is a real forked-JVM transcript; while literal-fragment assertions can be automated, a full human-readable review of the transcript (matching v1.0 Phase 8/v1.2 Phase 24's own evidence-file precedent) remains part of this project's acceptance convention for example projects | Run `./run.sh`, capture full stdout to an evidence file, visually confirm no unexpected errors/warnings alongside the automated fragment checks |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers the http4k routing-DSL risk spike
- [ ] No watch-mode flags
- [ ] Feedback latency < 10min (bounded by the full three-step publish+run cycle)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
