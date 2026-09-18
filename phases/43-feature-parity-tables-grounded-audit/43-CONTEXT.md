# Phase 43: Feature Parity Tables (Grounded Audit) - Context

**Gathered:** 2026-09-17
**Status:** Ready for planning

<domain>
## Phase Boundary

Add two new, reader-facing tables to `docs/FEATURE_PARITY.md` — every supported Kotlin construct with its
one-sentence mechanism (DOCS-04), and every unsupported/deferred/out-of-scope construct with its one-sentence
reason (DOCS-05) — grounded in real evidence (a `GATE-EVIDENCE.md` file, a locatable module source file, a
PROJECT.md v2-deferral entry, or a named open engine finding), not planning prose. This is additive to the
existing file, not a rewrite of its current "Delivery mechanisms — status table" section, which stays as-is.

</domain>

<decisions>
## Implementation Decisions

### Table structure & grouping
- Group both new tables' rows by construct category, mirroring `.planning/FEATURE-PARITY.md`'s own internal
  structure (Core Shapes, Extended Fidelity, JVM Interop Pain Points, Context Parameters & Mirror Support,
  Out of Scope, Consumer-Side) — not by milestone number and not a flat alphabetical list.
- Add the two new tables as new sections within the existing `docs/FEATURE_PARITY.md`, alongside (not
  replacing) its current "Delivery mechanisms — status table" section. No wholesale restructure of the file,
  no separate new doc.
- One row per construct — matches DOCS-04/05's literal "every...construct" wording. Do not merge related
  constructs into broader combined rows.

### Deferred vs. out-of-scope distinction
- Within the single "Unsupported" table, use two visually distinct sub-buckets — "Deferred (v2)" and
  "Out-of-scope (permanent)" — rather than two separate tables or a flat undifferentiated list.
- Each row's citation is the real source: a PROJECT.md v2-deferral entry for "Deferred (v2)" rows, or the
  internal tracker's own "Out of Scope" section (`.planning/FEATURE-PARITY.md:223`) for "Out-of-scope"
  rows. The sub-bucket label itself carries no additional rationale prose beyond that citation.

### Style & scope boundary
- Plain factual statements only — no phase-number citations, no `.planning/...` process-flavor language in
  the reader-facing row text, carrying forward Phase 42's established convention
  (`feedback_kettle_code_style_preferences`). Real evidence file PATHS are NOT process-flavor — SC1/SC2
  explicitly require them as the grounding artifact itself, so paths like
  `.planning/phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` belong in the Evidence
  column, they just shouldn't be narrated with "measured in Phase 25" prose alongside them.
- One-sentence mechanism per supported construct, matching SC1's literal wording — no deeper per-feature
  mechanism paragraphs. This phase stays a grounded-audit/table-construction task; the fuller "how it was
  achieved" mechanism writeups stay reserved for the future full-docs milestone
  (`project_kettle_full_docs_request`), exactly as Phase 42 already established for ARCHITECTURE.md/USAGE.md/
  MODULES.md.

### GSD-agnostic citations (user decision, 2026-09-18, post-close follow-up)
- `docs/FEATURE_PARITY.md`'s reader-facing tables should not depend on `.planning/` — Kettle's own internal
  GSD planning-process directory — as their grounding artifact. A public-repo reader shouldn't need to
  understand or trust an internal development-process directory to verify a claim about the product.
- Fix strategy: for every row currently citing a `.planning/.../*-GATE-EVIDENCE.md` file, replace the
  citation with the real product-level file that GATE-EVIDENCE.md file itself proves the claim against (a
  test source file, or a module source file + symbol) — read the GATE-EVIDENCE.md to find what it actually
  cites, don't guess.
- For rows citing `.planning/PROJECT.md` or the internal `.planning/FEATURE-PARITY.md` tracker (mostly
  Deferred/Out-of-scope reasoning): look for an equivalent product-level artifact — a refusal diagnostic in
  source (e.g. `UnsupportedFeature.kt`'s `UnsupportedConstruct` enum, a `refuse(...)` call site) that
  reflects the same fact. Use that instead where one exists.
- Where NO product-level equivalent exists (e.g. a claim only ever verified via a throwaway/ad-hoc probe
  that was deleted, not a permanent test) — do NOT silently drop the citation or fall back to a `.planning/`
  path unremarked. Explicitly name it as a known gap needing a permanent product-level test, in a clearly
  labeled subsection, so it doesn't read as fully product-grounded when it isn't yet.
- This is additive rigor, not a re-litigation of SC1/SC2's substance (both success criteria are still met —
  citations remain real and locatable; this just prefers product artifacts over process artifacts wherever
  possible, and is honest where it isn't).

### Table column format (user decision, 2026-09-18, mid-execution)
- Two columns only: **Construct** and **Mechanism-or-Reason** — no separate Evidence column. The citation
  (GATE-EVIDENCE.md path or source file path + symbol) is woven directly into the Mechanism-or-Reason cell,
  typically as a trailing parenthetical, rather than living in its own wide column.
- This still satisfies SC1/SC2's literal grounding requirement — a real, locatable citation is still present
  in every row — it just changes where that citation lives visually. Do not interpret this as license to
  drop citations; it's a formatting change, not a scope reduction.
- Applies to BOTH tables (Supported, and Unsupported/Deferred/Out-of-Scope) for consistency.
- Plan 43-01's already-committed rows (Core shapes, Real-world validation, Extended fidelity, Context
  parameters & Mirror) were written in the OLD 3-column format before this decision and need reformatting to
  match. Plans 43-02/43-03/43-04 (not yet executed at the time of this decision) need their embedded row
  templates updated to the 2-column format before execution.

### Claude's Discretion
- Exact category ordering and heading names, as long as they map recognizably to
  `.planning/FEATURE-PARITY.md`'s own section structure.
- How to handle a construct that shipped in one milestone and was then deepened/extended in a later one
  (e.g. default arguments: partial in v1.0, full in v1.1) — single row citing the fullest evidence, or
  noting the progression — left to planning/implementation judgment as long as the final state is accurately
  represented.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `docs/FEATURE_PARITY.md` (121 lines) already exists with a "Delivery mechanisms — status table" section
  and "Shipped and validated, in detail" prose sections per milestone — the new per-construct tables are
  added alongside this, following its existing citation style (requirement IDs + evidence file paths in a
  table).
- `.planning/FEATURE-PARITY.md` (836 lines) is the internal per-construct tracker and PRIMARY grounding
  source for this phase — organized into `## Core Shapes`, `## Real-World Validation`, `## Build/Toolchain`,
  `## Extended Fidelity (v1.x, v2+)`, `## JVM Interop Pain Points`, `## Context Parameters & Mirror Support`,
  `## Out of Scope (v1, permanent unless noted)`, `## Consumer-Side (v1.2)` — this structure is what the new
  reader-facing tables' category grouping should mirror.
- `PROJECT.md`'s "Key Decisions" table and its v2-deferral mentions (e.g. BOUNDS-01/02 deferred to v2 in
  full, suspend functions unimplemented — see memory `project_kettle_suspend_functions_deferred`) are the
  source for "Deferred (v2)" rows.
- Every closed phase's own `*-GATE-EVIDENCE.md` file (v1.0 through v1.5, archived under
  `.planning/milestones/vX.Y-phases/NN-*/`) is a potential Evidence-column citation for "Supported" rows —
  this phase's research should inventory which GATE-EVIDENCE.md exists for which construct rather than
  assuming one exists.

### Established Patterns
- Requirement-ID + evidence-file-path citation style is already the convention in `docs/FEATURE_PARITY.md`'s
  existing table — the new tables should match this, not invent a new citation format.
- Milestone archives live at `.planning/milestones/vX.Y-ROADMAP.md` / `vX.Y-REQUIREMENTS.md` /
  `vX.Y-phases/` — a phase's `*-GATE-EVIDENCE.md` for a CLOSED milestone is found under the archived
  `vX.Y-phases/NN-name/` directory, not `.planning/phases/` (which holds only current-milestone phases).

### Integration Points
- Depends on Phase 42's refreshed `docs/MODULES.md` module inventory (already complete) for cross-checking
  which module a "Supported" row's source-file citation should point into.

</code_context>

<specifics>
## Specific Ideas

No specific visual/structural references beyond what's captured above — this is a grounded-audit/table-
construction task, not a redesign. Given the scale of grounding work (cross-referencing an 836-line internal
tracker and dozens of archived GATE-EVIDENCE.md files across six milestones), research before planning is
strongly recommended for this phase rather than skipped.

</specifics>

<deferred>
## Deferred Ideas

- Per-feature "how it was achieved" mechanism deep-dives beyond one sentence — reserved for the future
  full-docs milestone (`project_kettle_full_docs_request`).
- Any restructuring of `docs/FEATURE_PARITY.md`'s existing delivery-mechanism table — out of this phase's
  scope, stays as-is.

</deferred>

---

*Phase: 43-feature-parity-tables-grounded-audit*
*Context gathered: 2026-09-17*
