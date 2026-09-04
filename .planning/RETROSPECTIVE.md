# Project Retrospective

*A living document updated after each milestone. Lessons feed forward into future planning.*

## Milestone: v1.0 — Kotlin-to-Scala 3 TASTY Bridge

**Shipped:** 2026-08-28
**Phases:** 10 | **Plans:** 68 | **Sessions:** many (project ran 2026-04-08 → 2026-08-28)

### What Was Built
- A Kotlin compiler plugin that reads Kotlin IR and emits real Scala 3 TASTY: classes/interfaces, generics
  with variance, top-level defs, objects/companions, data classes, enums, sealed hierarchies, extension
  functions, and (as of Phase 10) context parameters and `Mirror`-derivable types.
- A hand-built TASTY pickler (`kettle-tasty-emitter`) using `dotty.tools.tasty`'s format constants directly,
  proven against real `scalac` on both a Scala 3 LTS floor and latest version, before Kotlin IR was even
  involved (Phase 2).
- A real Gradle plugin (`dev.kettle`) wiring the whole pipeline into a real build, with a post-compile
  runtime-backing pass that patches real `.class` bytecode where TASTY alone can't drive execution.
- A three-tier verification harness (structural parse, semantic diff, real-scalac round trip) and a
  zero-compiler-dependency purity guard, both from Phase 1, used continuously through Phase 10.
- End-to-end validation against a real, non-trivial library (Arrow) — the project's own stated acceptance
  bar — including a maintained example project (`examples/arrow-showcase`).

### What Worked
- **The rung-3 evidence bar** (real kotlinc → real plugin → real scalac → real JVM execution) caught real
  bugs that typecheck-only testing would have missed — the `MODULE$` bug and FIDELITY-09/10/11 were all found
  because the project insisted on EXECUTING emitted code, not just compiling it.
- **"Measured, not assumed" for every new TASTY shape** — repeatedly, a plan's own ground-truth measurement
  task (javap, TASTY byte dumps) confirmed or corrected a predicted encoding before production code was
  written, turning a class of potential rework into a cheap up-front check. Phase 10's CTXREC-01 is the
  cleanest example: measurement showed the cheaper `using`-clause encoding was behaviorally equivalent to the
  originally-imagined `Foo ?=> R` encoding, saving real implementation cost.
- **Verification-before-implementation for MIRROR-01** — the phase's own context/plan discipline asked "does
  this already work?" before writing any code, and the answer was yes (Scala 3's typer synthesizes `Mirror`
  from existing DATA-01/SEALED-01..03 shapes with zero new Kettle code). Assuming a gap existed would have
  wasted a full implementation effort.
- **Ad-hoc TDD gap-closure outside formal GSD ceremony** (used for FIDELITY-07/12/13 mid-Phase-9/10) closed
  real, user-flagged gaps quickly without the overhead of a full research→plan→verify cycle for
  well-understood, narrowly-scoped fixes.
- **Multi-plan-requirements bookkeeping discipline** (only the closing plan ticks a phase's requirement IDs)
  held across every multi-plan phase, confirmed at milestone audit — a real fix for a real prior bug.

### What Was Inefficient
- Several phases needed a gap-closure round after their first verification pass (Phase 3, Phase 4) — earlier,
  more adversarial verification during planning (rather than after execution) might have caught some of these
  sooner.
- API rate limits (both a weekly account-level limit and a shorter session-level limit) interrupted Phase 10's
  autonomous execution twice; both were transient and resolved by waiting and retrying, but they cost real
  wall-clock time mid-milestone.
- FIDELITY-07 (Kotlin function types) turned out to be the dominant real-world representability gap (239 of
  241 measured Arrow refusals) but wasn't caught until building the real-world example project late in
  Phase 8/9 — a more adversarial higher-order-function test earlier in Phase 6 (extension functions) might
  have surfaced it sooner, though it's arguably a legitimate Phase 8 (real-world validation) finding by
  design.

### Patterns Established
- **Ground-truth freeze tests** (`*IrProbeTest`, `*GroundTruthTest`) that pin measured IR/TASTY shapes as
  permanent named constants, consumed by name (never re-typed) by every downstream test — established by
  EXT-01, reused verbatim by CTXREC-01.
- **"Real class, not fictional marker" translation** — when a Kotlin IR type reference names a
  compiler-internal fiction (e.g. `kotlin.FunctionN`) rather than the real compiled JVM class
  (`kotlin.jvm.functions.FunctionN`), map to the real class and let Scala 3's own native mechanisms (SAM
  conversion) do the rest, rather than building bridging code. Established by FIDELITY-07, likely reusable for
  future Kotlin-stdlib-erasure gaps.
- **Verification-first scoping for a "does this already work?" requirement** — write the proof test before
  assuming implementation is needed (MIRROR-01's template, worth applying to any future requirement suspected
  of already working via an underlying platform mechanism).

### Key Lessons
1. Insisting on real JVM execution (not just compilation) as the acceptance bar for every requirement is what
   actually caught this project's worst bugs — keep this bar for v1.1 without exception.
2. When a new TASTY/JVM shape is needed, spend a cheap measurement task before the implementation task — it
   has repeatedly either confirmed the plan cheaply or found a materially cheaper alternative encoding.
3. A narrow, well-scoped ad-hoc TDD fix (no full GSD ceremony) is the right tool for a gap discovered mid-phase
   that's small and well-understood; reserve full research→plan→verify cycles for genuinely new feature work.
4. The "only the closing plan ticks requirements" rule is worth enforcing explicitly in every multi-plan
   phase's own plan frontmatter/action text — it held 100% of the time in v1.0 specifically because every
   intermediate plan was told to say so.

### Cost Observations
- Sessions: many, spanning 2026-04-08 through 2026-08-28.
- Phase 10 specifically hit both a weekly and a session-level API rate limit during autonomous execution —
  worth budgeting slack time around long autonomous phase runs in future milestones.

---

## Milestone: v1.1 — Extended Kotlin Fidelity

**Shipped:** 2026-09-04
**Phases:** 8 (11-18) | **Plans:** 29 | **Sessions:** several, concentrated over 2026-08-29 → 2026-09-04

### What Was Built
- Retroactively formalized 11 post-v1.0 gap-closure requirements as tracked, Validated requirements, plus a
  measurement-only GO/no-go spike gating the milestone's one architectural change (Phase 11).
- `typealias` and interface delegation shipped with zero new production code — Scala 3's own typer handles
  both once the underlying shape is correctly emitted (Phase 12).
- Single-level `inner class` support via outer-instance folded into the primary constructor (Phase 13).
- Default argument values completed for `copy()`, non-trailing params, and constructors (Phase 14).
- Multiple upper-bound type parameters emit as real Scala 3 intersection types; the runtime round-trip for
  all-interface bounds deferred to v2 after a genuine erasure-divergence finding (Phase 15).
- Generic-constructor type-argument inference — the milestone's one deliberate, narrow exception to the
  pickler's Invariant-1 rule — plus f-bounds, both levels ultimately deferred to v2 (Phase 16).
- Full `@JvmInline value class` / unsigned-primitive support via erase-to-underlying + a real mangled-name
  forwarder (Phase 17).
- The milestone's falsifiable acceptance bar: `examples/feature-showcase` extended and proven on both Scala
  3 matrix legs in CI, zero regressions (Phase 18).

### What Worked
- **Ground-truth-first plans, no exceptions** (every phase's `NN-01` plan carries no requirement ID and
  exists purely to measure before building) — this is what surfaced Phase 15's erasure divergence and
  Phase 16's TASTY tag bug BEFORE any implementation commitment, not after a failed rung-3 test.
- **"Refuse more, ship less" as a genuinely acceptable outcome** — INNER-01's secondary-ctor refusal,
  DEFARG-03's secondary-ctor refusal, and BOUNDS-01/BOUNDS-02's full v2 deferral all shipped as safe,
  located refusals rather than forced or half-working implementations. The ROADMAP explicitly blessed this
  outcome ahead of time (Phase 17's own text), which made the in-session decision fast and low-drama when
  it actually came up.
- **Escalating genuine architectural forks to the user, not deciding unilaterally** — three real forks this
  milestone (BOUNDS-01's descope, BOUNDS-02's refuse-vs-fix, value-class ship-or-refuse) all went through an
  explicit AskUserQuestion with a recommendation, and the user's answer (twice against the stated
  recommendation) was implemented cleanly and fully. This kept the orchestrator from either steamrolling a
  hard call or stalling on an easy one.
- **The "verdict document" pattern** (`NN-XXX-VERDICT.md`, 2-3 machine-readable lines a downstream plan greps
  instead of re-measuring) scaled cleanly across Phases 15/16/17 and made re-planning after a scope-changing
  finding (e.g. rewriting 16-02/16-03 mid-execution after 16-01's tag-bug discovery) fast and precise.
- **Phase-N+1 planning pipelined during phase-N's Gradle-heavy execution** (a user-requested speed lever)
  worked whenever agents survived; it measurably shortened wall-clock time without any cross-contamination
  incident when done carefully (one exception below).
- **Fast-leg-only per-phase, one big both-legs gate at the end** (a user-requested, explicitly-scoped speed
  lever for Phases 14-17 only, NOT a permanent policy change) delivered on its promise: Phase 18 found ZERO
  3.3.8-only regressions across everything shipped fast-leg-only, validating the risk/speed tradeoff the
  user chose.

### What Was Inefficient
- **`gsd-tools roadmap update-plan-progress` / `state advance-plan` / `state record-session` repeatedly
  corrupted this project's hand-maintained ROADMAP.md/STATE.md format** — dropping the `v1.1` milestone
  column, clobbering frontmatter with stale scraped text — on nearly every invocation across Phases 11-18.
  Every executor caught and hand-fixed it before committing, so no bad data ever landed, but it cost a
  manual-verification step on almost every plan close. This project's format has diverged enough from the
  tool's assumed template that the tool's automated bookkeeping commands are now more liability than help
  here — worth flagging upstream or switching to fully-manual bookkeeping for hand-maintained-format
  projects.
- **Session rate-limit pressure escalated across the session** (reset times climbing hour over hour at one
  point), killing several agents mid-task. Every death was recovered cleanly via disk-state verification +
  targeted resume, but it added real overhead, and one late-session pipelining attempt (a `commit --files`
  call scoped to one file) accidentally swept in a concurrently-running sibling agent's staged-but-uncommitted
  plan files into an unrelated commit — no data was lost or wrong, but the commit message was misleading.
  Isolate staging more tightly (stage-and-commit-immediately, no gap where another agent could stage
  something) when running truly concurrent agents against the same checkout.
- **Two scope-reconciliation passes were needed after a downstream finding invalidated an upstream plan's
  assumption** (16-02/16-03 after 16-01's tag-bug discovery; 17-04's Arrow-baseline-count correction after
  17-03 measured a different real value than the verdict predicted) — both were caught and fixed before
  execution, but a plan that reads "if X, STOP and escalate" is a signal the plan was written before the
  measurement that answers X; tightening the ground-truth-plan-first discipline further (never draft a
  downstream plan's exact mechanics until the upstream ground-truth plan has actually landed) would avoid
  the rework entirely.

### Patterns Established
- **Ground-truth plan carries NO requirement ID, ever** — confirmed across all 8 phases (11-01 through
  18-01-equivalent), including for phases with only one measurement task.
- **Closing-plan-only requirement ticks**, now also proven correct at the DEFERRAL case: BOUNDS-01/BOUNDS-02
  were deferred (not ticked `[x]`) using the SAME closing-plan-only discipline, with a `[~]` checkbox
  convention distinguishing "deferred, documented, located" from both "done" and "not started."
- **Verdict documents branch downstream plans without re-measurement** — `11-ROW-27-VERDICT.md`,
  `13-INNER-VERDICT.md`, `14-DEFARG-VERDICT.md`, `15-ANDTYPE-VERDICT.md`, `16-PROTOTYPE-FINDINGS.md`,
  `17-VALUE-CLASS-VERDICT.md` — a project-wide convention now, not phase-specific.
- **A milestone-wide speed lever (fast-leg-only, batched-both-legs-gate) is a scoped, explicit, user-approved
  exception** — documented in STATE.md with its own named section, not silently adopted as new default
  behavior. Re-evaluate explicitly per milestone rather than assuming it carries forward.

### Key Lessons
1. Escalate real architectural forks to the user with a clear recommendation; do not resolve them
   unilaterally even when a "small, isolated fix" is available — the user's own risk tolerance (as seen
   twice choosing descope over fix) may differ from the agent's default bias toward completeness.
2. A plan text with a live "if X, STOP and escalate" branch is often a sign the plan was drafted before its
   own prerequisite ground-truth measurement landed — sequence planning strictly after the measurement that
   resolves the fork, not concurrently with it, when the fork is architecturally significant.
3. When a project's ROADMAP/STATE/REQUIREMENTS format has meaningfully diverged from a tool's generic
   template, budget for manual verification after every tool-assisted bookkeeping call rather than trusting
   the tool's output — and consider disabling the automated call entirely once the divergence is confirmed
   repeatedly costly.
4. A scoped, time-boxed relaxation of a cross-cutting discipline (both-legs-every-phase) is safe when paired
   with an explicit, dedicated closing gate that re-confirms everything at once — but it should be recorded
   as a one-time, milestone-specific decision, not quietly generalized to future milestones.

### Cost Observations
- Sessions: several, most of the milestone's execution concentrated in a single long autonomous run
  2026-09-03 → 2026-09-04.
- Session rate-limit overage caused multiple agent deaths late in the run; all recovered via disk-state-first
  resume, zero rework lost.
- Model mix: planning/research/closing-heavy documentation work on `sonnet`/`opus` per this project's model
  profile (`balanced`); no cost anomalies observed.

---

## Cross-Milestone Trends

### Process Evolution

| Milestone | Sessions | Phases | Key Change |
|-----------|----------|--------|------------|
| v1.0 | many | 10 | Established the full GSD phase lifecycle (context → research → plan → plan-check → execute → verify) plus ad-hoc TDD gap-closure as a lighter-weight complement for narrow mid-phase fixes |
| v1.1 | several | 8 (11-18) | Formalized "ground-truth plan first, no requirement ID" and "verdict documents branch downstream plans" as explicit, named conventions; introduced a scoped, time-boxed relaxation of the both-legs-every-phase rule (fast-leg-only Phases 14-17, one big both-legs gate at Phase 18); "refuse more, ship less" confirmed as an acceptable milestone outcome, used 4 times |

### Cumulative Quality

| Milestone | Tests | Coverage | Zero-Dep Additions |
|-----------|-------|----------|---------------------|
| v1.0 | 867 (5-module downstream gate) | Rung-3 (real execution) for every ticked requirement | `kettle-model` kept zero-Scala-compiler-dependency throughout, enforced by `checkModelPurity` |
| v1.1 | 1194 (full both-legs gate at Phase 18) | Rung-3 for every ticked requirement, both Scala 3 matrix legs confirmed at milestone close (zero 3.3.8-only regressions found) | `Scala3TreePickler.kt` byte-identical for every phase except the one deliberate, narrow GENINFER-02 exception (Phase 16) |

### Top Lessons (Verified Across Milestones)

1. Rung-3 (real execution) evidence is non-negotiable — typecheck-only success has hidden real bugs every
   time it was relied on alone.
2. Measure before implementing any new TASTY/JVM shape — cheaper corrections happen before code is written,
   not after.
3. Escalate genuine architectural forks to the user with a recommendation rather than resolving them
   unilaterally — confirmed again in v1.1 (3 real forks, user chose against the recommendation twice, both
   implemented cleanly).
4. When a tool's automated bookkeeping repeatedly corrupts a project's own hand-maintained format, the fix
   is to verify-and-correct every time (v1.1's pattern), not to hope the next invocation behaves — or to
   stop using that specific automated call for that project.
