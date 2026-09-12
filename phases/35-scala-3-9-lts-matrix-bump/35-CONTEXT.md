# Phase 35: Scala 3.9 LTS Matrix Bump - Context

**Gathered:** 2026-09-12
**Status:** Ready for planning

<domain>
## Phase Boundary

Move the "latest" Scala 3 test-matrix leg from `3.8.4` to `3.9.x` (the newest stable 3.9 patch at plan
time), keep the `3.3.8` LTS floor unchanged, and re-validate the entire v1.4 engine-fix surface (Phases
30-34.1) on the new matrix with the same rung-3 evidence bar. Pure infrastructure: a version-currency bump
and re-gate, not new engine capability. No user-facing behavior is being built — success criteria are all
technical (version numbers, test-suite pass/fail, doc accuracy).
</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion (infrastructure phase — no gray areas requiring user input)

This phase is pure infrastructure per ROADMAP.md's own framing: bump a version knob, re-run the existing
gate, update naming docs, route any residual. All of the following are Claude's discretion during planning:
- Whether `tasty-core` needs bumping alongside the Scala version (checked against the real 3.9 artifact and
  its TASTY version — not assumed either way).
- The exact derived-jar consumer reused for SC3's real-JVM-execution proof (Arrow fixture vs. the Phase 34
  `examples/consumer-showcase`, whichever is more direct to re-run).
- How to phrase the "next LTS" reconciliation across `docs/version-configuration.md` /
  `docs/tasty-version-target.md` / `RELEASES.md`-style docs — exact wording, not substance (substance is
  fixed by ROADMAP SC4).
- Whether the pre-existing `Handshake` `APPLIEDtpt`/162 residual (SC5) behaves identically or differently on
  3.9 — this is itself a measurement question for research/execution, not a decision to make now.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Version configuration (the single source of truth this phase edits)
- `gradle.properties` — `kettleScalaLatestVersion`/`kettleScalaLtsVersion`, the only place test-matrix
  version literals may live (VERSCFG-01/03).
- `gradle/libs.versions.toml` — `tastyCore`'s independent pin (VERSCFG-03's one documented exception,
  extended this session to also cover `kotlinMetadataJvm` — see `.github/workflows/ci.yml`'s own comment).
- `docs/version-configuration.md`, `docs/tasty-version-target.md` — the docs ROADMAP SC4 requires updated.

### Precedent for this phase's own gate and scope discipline
- `.planning/phases/34-milestone-acceptance/34-GATE-EVIDENCE.md` — the full-blanket both-legs gate's most
  recent baseline (222c/1607t/0f both legs at Phase 34's close; superseded by Phase 34.1's own closing
  baseline below).
- `.planning/phases/34.1-a1-tag-confusion-family-fix/34.1-GATE-EVIDENCE.md` — Phase 34.1's closing baseline
  (224c/1614t/0f default leg, same LTS-leg shape plus 3 pre-existing skips, 10c/30t/0f Gradle-plugin subset)
  — THIS is the baseline Phase 35's own gate re-run diffs against, not Phase 34's older numbers.
- `.planning/research/post-v1.4-candidates.md`, `.planning/research/unsupported-construct-triage.md` — where
  any residual that only reproduces on 3.9 (ROADMAP SC5) must be routed, following this milestone's own
  established "route forward by name, never silently absorb" discipline used by every prior v1.4 phase.

### Scala 3.9.0 LTS itself
- No internal doc exists yet — this is genuinely new external information. The phase's own research step
  must fetch real facts about Scala 3.9.0 LTS (release notes, TASTY format version, any breaking changes to
  the compiler's public API surface Kettle's pickler/emitter touches) rather than assuming continuity with
  3.8.4.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- The full-blanket both-legs gate command shape (all 8 modules, run strictly sequentially,
  `-PscalaTestVersion=<X>` for the non-default leg) — used verbatim by Phases 30, 31, 34, and 34.1 for any
  `src/main` change; this phase reuses the SAME shape but for a MATRIX CONFIG change instead, so both legs
  become `3.3.8` and `3.9.x` instead of `3.3.8` and `3.8.4`.
- `examples/consumer-showcase`'s `verify.sh`/`run.sh` (Phase 34/34.1) — a ready-made real end-to-end
  derive → compile → JVM-execute proof, reusable for SC3 with `-PscalaTestVersion=3.9.x` if that's the chosen
  consumer.
- Arrow's own real-jar acceptance fixture (v1.0 Phase 8 / v1.2 Phase 24) — the other candidate for SC3.

### Established Patterns
- Version knobs live ONLY in `gradle.properties`, with documented, narrow exceptions in
  `gradle/libs.versions.toml` for genuinely independent production pins (VERSCFG-01/02/03) — this session
  also fixed a CI guard gap (`.github/workflows/ci.yml`, commit `8c84a76`) that let a second such exception
  (`kotlinMetadataJvm`) slip through undetected; Phase 35 should be aware this guard exists and is now
  correctly scoped, so a legitimate `tastyCore` bump (if needed) won't trip it as long as it's the ONLY
  literal changed outside `gradle.properties`.
- Every prior v1.4 phase's own closing plan hand-edits `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` directly
  (no `gsd-tools` state-mutating subcommand — that whole command class is confirmed to corrupt these files'
  frontmatter in this project) and re-reads each file afterward to confirm YAML/structure still parses.
- Residuals are always routed forward BY NAME to the two shared triage docs, never silently dropped or
  silently "fixed" outside the phase's stated scope.

### Integration Points
- `settings.gradle.kts`/root `build.gradle.kts` and all `kettle-*/build.gradle.kts` files that reference
  `scalaTestVersion` (resolved from `-PscalaTestVersion` or `kettleScalaLatestVersion`) — these should need NO
  edits, since they already read the version from `gradle.properties` rather than hardcoding it (that's the
  entire point of VERSCFG-01).
- CI matrix config (`.github/workflows/ci.yml`) generates its Scala matrix FROM `gradle.properties`
  (commit `2ca84ef`, "generate CI Scala matrix from gradle.properties") — should also need no manual edit,
  but verify this assumption during research/planning rather than assuming it holds for a 3.9 value.

</code_context>

<specifics>
## Specific Ideas

No specific product references — this is a mechanical version-currency bump with a re-gate, not a feature
with a "feel." The one substantive open question or the phase to actually determine (not decide now) is
whether Scala 3.9.0 LTS changed anything Kettle's `tasty-core`-dependent emitter/pickler code relies on;
research must check this against the real, current tasty-core release for 3.9, not assume "just bump the
number and re-run."

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. (No interactive discussion was held: this phase was
auto-classified as pure infrastructure per the discuss-phase workflow's own infrastructure-detection rule —
goal keywords "bump"/"matrix", all success criteria technical, no user-facing behavior described.)

</deferred>

---

*Phase: 35-scala-3-9-lts-matrix-bump*
*Context gathered: 2026-09-12 (auto, infrastructure phase — no interactive discussion held)*
