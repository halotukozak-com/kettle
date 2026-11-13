---
phase: 43
slug: feature-parity-tables-grounded-audit
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-17
---

# Phase 43 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | None — documentation-content phase, no compiled test suite applies |
| **Config file** | none |
| **Quick run command** | `test -f "<cited-path>"` per Evidence-column citation (confirms the file exists) |
| **Full suite command** | Manual construct-name cross-reference: every Construct-column value from `.planning/FEATURE-PARITY.md`'s Core Shapes/Extended Fidelity/Context-Parameters/Out-of-Scope tables and PROJECT.md's Validated/Deferred/Out-of-Scope sections must appear in the new `docs/FEATURE_PARITY.md` tables (or have an explicit, stated omission reason) |
| **Estimated runtime** | ~5-10 min (citation existence loop + manual cross-reference) |

---

## Sampling Rate

- **After every task commit:** `test -f` each newly-added Evidence-column citation
- **After every plan wave:** re-run the full construct-name cross-reference (SC3) against the current state of both new tables
- **Before `/gsd:verify-work`:** full manual grounding audit — every citation `test -f`'d, every construct cross-referenced, output captured as real command transcripts (matching Phase 42's `42-GATE-EVIDENCE.md` precedent of quoting real grep/diff output per success criterion, not asserting completion narratively)
- **Max feedback latency:** immediate — each check is a single shell command or direct table read

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 43-01-01 | 01 | 1 | DOCS-04 (SC1) | grounding-check | loop over Supported-table Evidence-column citations, `test -f` each | ❌ W0 — script written as one-off, not a repo script | ⬜ pending |
| 43-01-02 | 01 | 1 | DOCS-04 (SC1) | grounding-check | manual review: no Evidence cell matches `^[A-Z]+-[0-9]+$` alone (bare requirement ID, no path) | ❌ W0 | ⬜ pending |
| 43-02-01 | 02 | 1 | DOCS-05 (SC2) | grounding-check | loop over Unsupported-table Evidence-column citations, `test -f` each | ❌ W0 | ⬜ pending |
| 43-03-01 | 03 | 2 | DOCS-04/05 (SC3) | diff-check | manual cross-reference: every `.planning/FEATURE-PARITY.md` + PROJECT.md construct appears in the new tables or has a stated omission reason | ❌ W0 — no automated set-diff tooling | ⬜ pending |
| 43-03-02 | 03 | 2 | DOCS-04/05 (SC4) | narrative | write up the stale `Raise`/context-receivers Out-of-Scope row (43-RESEARCH.md §3.2) and the stale Build/Toolchain table finding (§4) as the required "caught and corrected" discrepancy | ✅ found during research | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*(Exact task IDs above are illustrative pending the planner's actual plan/task numbering — the requirement→check mapping is what's load-bearing here, not the literal IDs.)*

---

## Wave 0 Requirements

- [ ] A one-off shell loop (not a permanent repo script) that extracts every Evidence-column citation from the new `docs/FEATURE_PARITY.md` tables and asserts `test -f` on each — captured as a real transcript under this phase's `evidence/` directory, matching the project's established GATE-EVIDENCE convention (see `44-GATE-EVIDENCE.md`, `42-01-SUMMARY.md` precedent).
- [ ] No fixture/conftest setup needed — this phase reads existing committed files only (`.planning/FEATURE-PARITY.md`, `PROJECT.md`, archived `*-GATE-EVIDENCE.md` files, real source files) and writes to one doc file.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Zero constructs present in the internal tracker but silently missing from the new tables | DOCS-04/05 (SC3) | No automated set-diff tooling exists for markdown table construct names; this is an editorial completeness check, not a mechanical assertion | Enumerate every Construct-column value from `.planning/FEATURE-PARITY.md`'s Core Shapes/Extended Fidelity/Context-Parameters/Out-of-Scope tables and PROJECT.md's Validated/Deferred/Out-of-Scope sections (43-RESEARCH.md §2/§3 already did this enumeration — use it as the checklist); confirm each appears in the new `docs/FEATURE_PARITY.md` tables or has a stated omission reason |
| At least one row would have been wrong if copied straight from planning prose | DOCS-04/05 (SC4) | This is a narrative/evidentiary claim, not a boolean test — requires stating which specific correction was made and why | Write up 43-RESEARCH.md §3.2's stale `Raise`/context-receivers Out-of-Scope finding (internal tracker still says "Deferred to Phase 10... not permanently excluded" when context parameters actually shipped as CTXREC-01, Phase 10 — only the separate `Raise` DSL surface, FUTURE-02, is still deferred) in the new table with the corrected status |

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify (file-existence loop) or are explicitly marked Wave 0/manual
- [x] Sampling continuity: no 3 consecutive tasks without a check — every task above maps to either an automated `test -f` loop or an explicit manual-audit instruction
- [x] Wave 0 covers the one MISSING reference (the citation-existence shell loop) — no test framework to install, since none applies to a documentation-content phase
- [x] No watch-mode flags — not applicable, no test runner
- [x] Feedback latency < a few minutes — single-command checks throughout
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
