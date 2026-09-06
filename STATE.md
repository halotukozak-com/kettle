---
gsd_state_version: 1.0
milestone: v1.3
milestone_name: Planning v1.3 (not yet scoped)
status: >-
  **v1.2 MILESTONE SHIPPED AND ARCHIVED (2026-09-06).** Audit passed (22/22 requirements Validated,
  0 integration gaps, 0 broken E2E flows); milestone completion ran — v1.2 archived to
  `.planning/milestones/`, MILESTONES.md/PROJECT.md updated, git-tagged `v1.2`. v1.3 not yet scoped — run
  `/gsd:new-milestone` next.
stopped_at: v1.2 milestone completion — archived, tagged, PROJECT.md evolved; awaiting `/gsd:new-milestone` for v1.3
last_updated: "2026-09-06T21:30:00.000Z"
last_activity: 2026-09-06 — v1.2 milestone audited (passed), archived, and tagged; PROJECT.md updated for v1.3 planning
progress:
  total_phases: 6
  completed_phases: 6
  total_plans: 36
  completed_plans: 36
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-09-06 — v1.2 shipped; planning v1.3 next).

**Core value:** A Scala 3 project can add a Kotlin library as a dependency — whether built with Kettle
(compiler-plugin path, v1.0/v1.1) or simply published as a plain jar (consumer-side path, v1.2) — and
`scalac` resolves and typechecks it directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Validated in v1.0 against Arrow; deepened in v1.1** (default arguments, value classes, generic-constructor
inference, typealiases, interface delegation, inner classes, both matrix legs). **Extended in v1.2** — the
same bar now holds for a Kotlin library the user does not control the build of: one Gradle plugin
(`dev.kettle.consumer`) + one normal `implementation(...)` is enough, validated against real published
`io.arrow-kt:arrow-core` (zero Kettle in Arrow's own build) plus a real two-kotlinc-major version-skew slice.

**Current focus:** Planning v1.3. Starting brief, corrected against v1.2's own locked finding (not yet
through the milestone's own questioning phase): `project_kettle_v1_2_intent` memory's original framing —
"a consumer-side Scala 3 compiler plugin reading Kotlin `@Metadata` directly" — was v1.2's OWN pre-research
ask, and v1.2's research explicitly ruled it out (a dotc `PluginPhase` runs after the frontend has already
fixed the classpath and loaded dependency symbols, so it physically cannot inject the Kotlin dep's TASTY —
this is exactly why v1.2 built a Gradle artifact-transform pre-step instead). That architectural door is
closed, not a v1.3 candidate. The natural, un-contradicted next step: **build-tool plugins beyond Gradle**
(sbt, Mill, scala-cli) driving the already build-tool-agnostic `kettle-consumer` headless core, each via
that tool's own dependency-resolution/pre-step hook — the same "derived jar substitution" idea Gradle
proved, in each tool's own idiom. Run `/gsd:new-milestone` to formally scope it. v1.2's carry-forwards
(EXTRACT-02's `PermittedSubclasses` still-deferred; the frozen nested-plain-class `val`-accessor-name gap;
v1.1's BOUNDS-01/BOUNDS-02) remain available as candidate v1.3 (or later) scope if the questioning phase
surfaces them as priorities.

## Current Position

Phase: 24 CLOSED — Arrow Plain-Jar Validation + v1.1 Fidelity Reach (7/7 plans complete). **v1.2
"Consumer-Side TASTY Generation" COMPLETE / SHIPPED.**

`/gsd:audit-milestone` ran 2026-09-06: PASSED, 22/22 requirements Validated (3-source cross-reference:
REQUIREMENTS.md traceability, per-phase VERIFICATION.md, dedicated integration-checker pass), zero critical
gaps, zero orphaned requirements, zero broken cross-phase wiring, all 3 E2E flows complete. Full report:
`.planning/milestones/v1.2-MILESTONE-AUDIT.md`.

`/gsd:complete-milestone v1.2` ran 2026-09-06: milestone archived (`.planning/milestones/v1.2-ROADMAP.md`,
`v1.2-REQUIREMENTS.md`, `v1.2-MILESTONE-AUDIT.md`), `MILESTONES.md`/`PROJECT.md` evolved (full requirements
audit — all 22 v1.2 requirements moved to Validated; carry-forwards and v1.3 starting brief recorded), git
tag `v1.2` created. `ROADMAP.md` collapsed to a one-line v1.2 summary + link; `REQUIREMENTS.md` deleted
(fresh one created by the next `/gsd:new-milestone`).

**Milestone summary (v1.2, Phases 19-24, all CLOSED — full detail in the archived phase SUMMARY/
GATE-EVIDENCE files, moved under `.planning/milestones/v1.2-phases/` once `/gsd:cleanup` runs):**
- **19** — Consumer-Side Feasibility Spike: GO verdict, both foundation blockers measured, near-zero
  production code.
- **20** — Core v1.0 Surface Parity from a Plain Jar: `kettle-metadata-frontend` (ASM + `@Metadata`)
  reconstructs the `kettle-model` IR, proven byte-for-byte equivalent to the IR-plugin oracle via a
  differential-equivalence harness; classes/generics/objects/top-level members consumed from a plain jar,
  both legs.
- **21** — Data/Enum/Sealed + Derived-Jar Assembly: the real, production `kettle-consumer` assembler
  (promoted from throwaway), deterministic + substitution-safe; data classes/enums/sealed hierarchies
  consumed and `Mirror`-derivable, both legs.
- **22** — Extensions/Context Params/Mirror/Version-Skew Policy: metadata-version-skew tolerance,
  signed/multi-release-jar hygiene, extension functions + context parameters on the consumer path. One
  pre-blessed pickler-boundary exception (extension-operator-alias routing, `kettle-mapper`/
  `kettle-tasty-emitter`).
- **23** — Gradle Artifact-Transform Delivery + Caching: `dev.kettle.consumer` plugin + a
  `@CacheableTransform` artifact transform deliver derived jars automatically, cached by (jar hash, Kettle
  version, Scala version). Zero pickler-boundary exception.
- **24** — Arrow Plain-Jar Validation + v1.1 Fidelity Reach: the milestone's falsifiable acceptance bar —
  real published `io.arrow-kt:arrow-core:2.2.3` (zero Kettle in its build) compiles `-Werror` + executes,
  both legs, `-Ycheck:all` both legs; a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0)
  consumed correctly, both legs; the v1.1 fidelity surface layered on additively ("refuse more, ship less"
  for CPARITY-06 only — CVALID-01's core Arrow surface cleared the bar in full). Zero pickler-boundary
  exception. `24-GATE-EVIDENCE.md`: full gate 1492/0/0 both legs.

**Recurring environmental notes for the record (v1.3 planning should expect the same):** `gsd-tools phase
complete`/`milestone complete` corrupted STATE.md and/or ROADMAP.md at every single v1.2 phase close and
again at this milestone completion — hand-verification (`git diff` immediately after every tool invocation,
before committing) caught and fixed it every time; prefer hand-edits to these three files over the tool
where practical. Background agents died twice this milestone to session rate limits and once to a stall/
sleep — check-disk-first recovery (confirm what's actually committed, check for hung Gradle daemons, re-spawn
fresh) worked every time with no lost production work.

## Accumulated Context

Full decision log lives in `.planning/PROJECT.md` (Key Decisions table) and the archived
`.planning/milestones/v1.2-ROADMAP.md`/`v1.2-REQUIREMENTS.md`/`v1.2-MILESTONE-AUDIT.md`. No open blockers
carried into v1.3 — every v1.2 finding was either shipped, honestly documented as a partial closure
(EXTRACT-02), or deferred with a measured reason and recorded in PROJECT.md's "Deferred to v2/v1.3" section.

## Session Continuity

Last session: 2026-09-06
Resume file: none — v1.2 milestone shipped and archived; v1.3 not yet scoped
Stopped at: `/gsd:complete-milestone v1.2` complete — archived, tagged `v1.2`, PROJECT.md evolved; run
`/gsd:new-milestone` next to scope v1.3
