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

## Cross-Milestone Trends

### Process Evolution

| Milestone | Sessions | Phases | Key Change |
|-----------|----------|--------|------------|
| v1.0 | many | 10 | Established the full GSD phase lifecycle (context → research → plan → plan-check → execute → verify) plus ad-hoc TDD gap-closure as a lighter-weight complement for narrow mid-phase fixes |

### Cumulative Quality

| Milestone | Tests | Coverage | Zero-Dep Additions |
|-----------|-------|----------|---------------------|
| v1.0 | 867 (5-module downstream gate) | Rung-3 (real execution) for every ticked requirement | `kettle-model` kept zero-Scala-compiler-dependency throughout, enforced by `checkModelPurity` |

### Top Lessons (Verified Across Milestones)

1. Rung-3 (real execution) evidence is non-negotiable — typecheck-only success has hidden real bugs every
   time it was relied on alone.
2. Measure before implementing any new TASTY/JVM shape — cheaper corrections happen before code is written,
   not after.
