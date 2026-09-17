# Phase 42: Core Docs Refresh (ARCHITECTURE/USAGE/MODULES) - Context

**Gathered:** 2026-09-17
**Status:** Ready for planning

<domain>
## Phase Boundary

Bring `docs/ARCHITECTURE.md`, `docs/USAGE.md`, and `docs/MODULES.md` current through v1.5 — accurate module
inventory (including `kettle-util`, new in v1.5), all four current delivery layers (Gradle, sbt, Mill,
scala-cli redirect), real current version-pin placeholders, cross-checked against `settings.gradle.kts` and
the real repo directory listing. This is a fact-accuracy refresh, not the full "how every feature works"
documentation rewrite the user has separately requested as its own future milestone (see
`project_kettle_full_docs_request` in memory) — that stays out of scope here.

</domain>

<decisions>
## Implementation Decisions

### Frozen-boundary tracking in MODULES.md
- Drop the dedicated "Frozen-boundary status (current milestone: v1.3)" section entirely — no replacement
  pointer note either. Frozen-boundary scope is a per-phase/per-plan execution concern that already lives in
  ROADMAP.md/REQUIREMENTS.md; a reader-facing module inventory doesn't need to carry it, and it goes stale
  every milestone (currently 3 milestones behind).
- Also remove the per-module "**Frozen** (vX.Y, src/main)" tags under each module's own heading — same
  reasoning, applied consistently. No frozen-boundary language survives anywhere in MODULES.md after this
  phase.

### Prose density / verbosity
- Trim opportunistically, not as a dedicated full pass: while touching a section for a factual update
  anyway, also cut restated rationale, hedging, and cross-reference chains that don't serve a reader. Don't
  proactively re-edit sections that are already factually correct and untouched by this phase's changes.
- Specifically replace process-flavored phrases and phase-number citations ("measured, not assumed", "per
  Phase 26's own spike", "measured in Phase 26") with plain factual statements (e.g. "sbt 1.x plugins compile
  against Scala 2.12" instead of "measured in Phase 26"). This mirrors the existing code-comment-cleanup
  preference (`feedback_kettle_code_style_preferences`: phase/rule-ID citations are slop even when
  explaining real "why") applied to reader-facing docs.

### Scope boundary vs. the bigger future docs milestone
- Phase 42 stays a pure accuracy refresh: correct module list, delivery layers, version-pin placeholders,
  and architecture description as they exist today. Do not proactively add new per-feature "how it was
  achieved" mechanism writeups (e.g. explaining the default-arg bridge or inner-class folding shape) — that
  belongs to the dedicated future milestone requested in `project_kettle_full_docs_request`.
- Where a mechanism is already described in passing at the current level of detail (e.g. kettle-sbt-plugin's
  existing hidden-Ivy-config override explanation, kettle-consumer-support's existing two-piece
  responsibility split), keep that existing depth — don't strip it out chasing the "leave to future
  milestone" instinct. The rule only blocks *new* per-feature depth, not preserving what's already there.
- `kettle-util` gets a one-sentence responsibility only (matches ROADMAP SC3's own wording), no extraction
  history or rationale paragraph — e.g. describing it as the shared `Nullable`/`Reason` utility types used
  across modules, nothing more.

### Consumer-showcase as a worked example
- Add a short "Worked example" section at the end of `docs/USAGE.md` (after all four delivery-layer
  walkthroughs) pointing readers at `examples/consumer-showcase` as a real, runnable end-to-end reference —
  link out only, don't duplicate its README content inline.

### Claude's Discretion
- Exact wording/length of the trimmed prose in sections touched for factual accuracy.
- Exact phrasing of the "Worked example" pointer section in USAGE.md.
- How to phrase kettle-mill-plugin's own MODULES.md section (currently missing entirely — it's listed under
  "Not yet added" even though it shipped in Phase 28) — mirror kettle-sbt-plugin's section depth/format.
- Whether ARCHITECTURE.md needs a "two delivery paths" → "three delivery paths" (Gradle/sbt/Mill) or
  "four delivery layers" (+ scala-cli redirect) terminology fix — use whatever phrasing is factually
  accurate and consistent across all three docs.

</decisions>

<specifics>
## Specific Ideas

No specific visual/structural references beyond what's captured above — this is a fact-and-tone refresh of
existing doc structure, not a redesign.

</specifics>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements and scope
- `.planning/REQUIREMENTS.md` §Documentation — DOCS-01/02/03 exact wording, traceability table
- `.planning/ROADMAP.md` §"Phase 42: Core Docs Refresh" — Goal, Success Criteria (4 SCs), Depends-on
- `.planning/PROJECT.md` — current, authoritative module/architecture evolution narrative through v1.5

### Ground-truth sources for the refresh
- `settings.gradle.kts` — authoritative Gradle-included module list (10 modules: `kettle-util`,
  `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`,
  `kettle-compiler-plugin`, `kettle-consumer`, `kettle-consumer-support`, `kettle-gradle-plugin`,
  `kettle-testkit`)
- Real repo directory listing (`ls -d kettle-*/`) — includes two non-Gradle directories not in
  `settings.gradle.kts`: `kettle-sbt-plugin`, `kettle-mill-plugin` (each built via its own native tool)
- `examples/consumer-showcase/README.md` — the Phase 41 rewrite; source of truth for the new USAGE.md
  "Worked example" pointer's framing (what it actually demonstrates and its honest partial/gap disclosures)
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-GATE-EVIDENCE.md` — real measured
  outcomes if the USAGE.md pointer needs to characterize what the example proves

### Style precedent
- Memory `feedback_kettle_code_style_preferences` — the established "cut comment volume, phase/rule-ID
  citations are slop" preference this phase's prose-trim decision extends to docs
- Memory `project_kettle_full_docs_request` — the future milestone this phase must NOT scope-creep into
  (full per-feature "how it was achieved" mechanism documentation)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `docs/MODULES.md`'s existing per-module section format (Responsibility / Dependency rule / prose) is the
  template to extend for `kettle-util` and `kettle-mill-plugin` — no new structure needed, just fill it in
  and drop the frozen-boundary tag line from each.
- `docs/USAGE.md` already uses a `<kettle-version>` placeholder convention consistently across all four
  delivery-layer snippets (Gradle, sbt, Mill) rather than a literal version string — this is already correct
  and should be preserved as-is, not changed (the project's actual root version is a
  `0.1.0-SNAPSHOT` literal, which is why the placeholder convention exists — never show that literal in a
  copy-pasteable snippet).

### Established Patterns
- Each MODULES.md module section already follows: **Responsibility** paragraph, **Dependency rule**
  paragraph, optional extra prose — this phase edits within that pattern, doesn't invent a new one.
- `docs/USAGE.md` is organized per delivery layer (Gradle §, sbt §, Mill §, scala-cli redirect §) with a
  "gotchas measured while exporting" subsection per non-Gradle tool — the new "Worked example" section is a
  new top-level section appended after these, not nested inside one.

### Integration Points
- `kettle-mill-plugin` and `kettle-sbt-plugin` are real, populated directories not wired into
  `settings.gradle.kts` (each has its own native build). MODULES.md's existing `kettle-sbt-plugin` section
  already explains this "not in settings.gradle.kts, and here's why" pattern — the new `kettle-mill-plugin`
  section should follow the identical explanatory shape.
- MODULES.md's "Current modules (10)" summary line at the top and its "Not yet added (planned or explicitly
  out of scope)" closing section are both now factually wrong (mill-plugin shipped, kettle-util is missing
  from the count) and need direct correction, not just the per-module sections.

</code_context>

<deferred>
## Deferred Ideas

- Full per-feature "how it was achieved" mechanism documentation (default-arg bridge, inner-class folding,
  companion-surface backing, etc.) — belongs to the dedicated future milestone the user requested (see
  `project_kettle_full_docs_request`), not this phase.
- Feature parity tables (supported/unsupported construct grounding) — already its own phase, 43.

</deferred>

---

*Phase: 42-core-docs-refresh-architecture-usage-modules*
*Context gathered: 2026-09-17*
