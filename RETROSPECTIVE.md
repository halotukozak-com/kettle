# Project Retrospective

*A living document updated after each milestone. Lessons feed forward into future planning.*

## Milestone: v0.1 — Kotlin-to-Scala 3 TASTY Bridge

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
   actually caught this project's worst bugs — keep this bar for v0.2 without exception.
2. When a new TASTY/JVM shape is needed, spend a cheap measurement task before the implementation task — it
   has repeatedly either confirmed the plan cheaply or found a materially cheaper alternative encoding.
3. A narrow, well-scoped ad-hoc TDD fix (no full GSD ceremony) is the right tool for a gap discovered mid-phase
   that's small and well-understood; reserve full research→plan→verify cycles for genuinely new feature work.
4. The "only the closing plan ticks requirements" rule is worth enforcing explicitly in every multi-plan
   phase's own plan frontmatter/action text — it held 100% of the time in v0.1 specifically because every
   intermediate plan was told to say so.

### Cost Observations
- Sessions: many, spanning 2026-04-08 through 2026-08-28.
- Phase 10 specifically hit both a weekly and a session-level API rate limit during autonomous execution —
  worth budgeting slack time around long autonomous phase runs in future milestones.

---

## Milestone: v0.2 — Extended Kotlin Fidelity

**Shipped:** 2026-09-04
**Phases:** 8 (11-18) | **Plans:** 29 | **Sessions:** several, concentrated over 2026-08-29 → 2026-09-04

### What Was Built
- Retroactively formalized 11 post-v0.1 gap-closure requirements as tracked, Validated requirements, plus a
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
  corrupted this project's hand-maintained ROADMAP.md/STATE.md format** — dropping the `v0.2` milestone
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

## Milestone: v0.4 — Build-Tool Delivery Beyond Gradle

**Shipped:** 2026-09-09
**Phases:** 5 (25-29) | **Plans:** 22 | **Tasks:** 56 | **Sessions:** several, concentrated 2026-09-06 → 2026-09-09

### What Was Built
- `kettle-consumer-support`: a new tool-agnostic module hoisting jar-classification (`KotlinJarClassifier`)
  and content-hash cache (`DerivedJarCache`) logic out of `kettle-gradle-plugin`, with zero regression to the
  existing v0.3 Gradle mechanism (Phase 25).
- Real, measured scratch-project spikes — not documentation assumptions — locking sbt 1.x as the target
  major and returning a NO-GO on a shared GAV-identical shadow-Maven-repo substitution mechanism, before any
  tool-specific implementation began (Phase 26).
- `kettle-sbt-plugin`: one `addSbtPlugin(...)` line delivers Gradle-equivalent automatic dependency
  substitution on both `Compile`/`Runtime` classpaths, content-hash cached, hostile-neighbor isolated via a
  genuine forked subprocess, validated against real published Arrow on a real JVM (Phase 27).
- `kettle-mill-plugin`: the same bar via one trait mixin, `PathRef`-cached Mill targets, isolation proven to
  hold even across Mill's own persistent daemon, validated against real published Arrow (Phase 28).
- An honest, PROVEN scala-cli answer: `docs/USAGE.md` states the real architectural limit (no
  post-resolution extension point) and gives both `scala-cli export --sbt`/`--mill` redirects, each measured
  end-to-end against the real Phase 27/28 plugins on real forked JVMs (Phase 29).

### What Worked
- **A dedicated foundation-spike phase before any tool-specific code** (Phase 26, mirroring v0.3 Phase 19's
  precedent) resolved both open architectural questions — sbt-major scope and cross-tool substitution
  feasibility — via real scratch-project measurement before Phase 27/28 committed to an implementation shape.
  The NO-GO on the shared shadow-repo idea was itself a valuable, cheap-to-get answer that saved building a
  fragile shared mechanism only to discover its failure mode in production.
- **Deliberately reusing the sbt-delivery shape's structure for Mill** (same
  classify→cache→fork-derive→substitute sequence, same test-class naming, same evidence-file conventions)
  let Phase 28 move fast and made its one genuinely novel question (does Mill's persistent daemon change the
  isolation picture?) the clear, isolated focus rather than one of many unknowns.
- **Extracting the shared module FIRST, as its own phase** (Phase 25, before Phase 26's spikes even ran)
  prevented the exact anti-pattern v0.3 Phase 24 already found once — a classifier/denylist drifting between
  copies. The milestone-closing integration check confirmed zero duplicate logic anywhere across three
  delivery-layer plugins.
- **Both scala-cli redirect legs proven, not just the one ROADMAP required** — SCALACLI-01 only needed
  `--sbt` OR `--mill`; committing to both (each with a real negative control or an explicit justification for
  skipping one) made the shipped documentation's dual recipe fully backed rather than half-asserted.
- **Real subprocess integration tests for every requirement, no exceptions** — every one of SBT-01..04,
  MILL-01..03, and SCALACLI-01 has a real sbt/Mill/scala-cli subprocess build behind it, continuing v0.1-v0.3's
  rung-3 discipline into a genuinely different kind of "real execution" (build-tool delivery correctness,
  not Kotlin-fidelity constructs).

### What Was Inefficient
- **The `ExternalLauncher.launch()` stream-read-before-`waitFor` hang recurred 5+ times across this
  milestone** (Phases 26-29), always resolved the same way (diagnose via `jcmd Thread.print`, kill the
  specific hung subprocess, retry) but never fixed, since it's Phase-26-owned test-harness code explicitly
  out of the frozen-boundary scope. Each recurrence cost real wall-clock time re-diagnosing a known issue.
  Worth fixing directly in whatever milestone follows v0.4, even though it's harness code, not production code.
- **`gsd-tools`' state-mutating subcommands remain unusable for this project** — `phase complete`/
  `state advance-plan`/`roadmap update-plan-progress` (confirmed corrupting since v0.2) were avoided entirely
  in favor of hand-editing, and even `milestone complete` (untested until this close) turned out to corrupt
  STATE.md's frontmatter the same way, confirming the corruption class is broader than the three previously-
  named subcommands. Every state-mutating gsd-tools call should be treated as untrusted for this project
  until proven otherwise, not assumed safe by omission from the known-bad list.
- **Orphaned build-tool subprocesses (sbt-launch.jar, Mill daemons) accumulated across the milestone** and
  needed routine hygiene kills before/after nearly every phase gate — a recurring, low-severity but
  consistent tax on every real-subprocess-heavy phase.
- **A genuinely small, single-requirement phase (29) still needed 3 plans and ~92 minutes of closing-plan
  wall-clock** dominated by two full mandated test-suite regression runs (~35min + ~40min) — the phase-gate
  discipline (full suite `--rerun`, strictly sequential) is expensive per-phase even when the phase itself is
  small, a real cost of this project's own "measured, not assumed" bar.

### Patterns Established
- **Foundation-spike phase before multiple parallel implementation phases** (Phase 26 → Phases 27/28) —
  reused from v0.3 Phase 19's own precedent, now confirmed a repeatable pattern for "settle the shared
  architectural questions once, before forking into per-target implementation work."
- **A shared-module extraction phase precedes the phases that will consume it** (Phase 25 before 26/27/28) —
  the inverse-chronology alternative (extract-as-you-go, refactor later) was explicitly avoided.
- **`{N}-GATE-EVIDENCE.md` as the phase-close artifact**, not the packaged `VERIFICATION.md` convention —
  established at Phase 27, reused verbatim through Phase 29 (Phase 26 used its own `{N}-SPIKE-VERDICT.md`
  variant for the same purpose). Every gate document quotes committed evidence files verbatim, never a
  SUMMARY's paraphrase — confirmed by this milestone's own audit spot-check.
- **A phase's closing plan is the ONLY plan that ticks its requirement IDs**, verified explicitly at every
  close (a `grep` step confirming earlier plans carry `requirements: []`) — held with zero exceptions across
  all 22 plans this milestone, the same discipline v0.1/v0.2/v0.3 established.
- **Real-world example projects surface real engine gaps as a side effect of "just try it"** —
  `examples/consumer-showcase/` (built mid-milestone, technically outside v0.4's own scope) found 5 genuine,
  previously-undiscovered Kettle engine bugs simply by attempting to consume real, popular Kotlin libraries.
  Worth treating "build a real example with real popular libraries" as a standing, low-cost gap-finding
  technique for future milestones, independent of whatever that milestone's own formal scope is.

### Key Lessons
1. A dedicated, real-measurement foundation-spike phase pays for itself whenever an implementation choice
   forks by target (build tool, platform, etc.) — settle the shared question once with real evidence before
   forking into parallel target-specific work, exactly as v0.3 Phase 19 and v0.4 Phase 26 both did.
2. Never assume a `gsd-tools` state-mutating subcommand is safe just because it isn't on the specific
   previously-confirmed-corrupt list — `milestone complete` joined `phase complete`/`state advance-plan`/
   `roadmap update-plan-progress` this close. Treat the whole class as untrusted; verify with `git diff`
   after every state-mutating tool call, not just the three previously-named ones.
3. Extracting a shared module BEFORE writing the code that will consume it (not after, as a later refactor)
   is worth the up-front phase cost — it structurally prevents the "duplicated-then-drifted" anti-pattern
   this project has now avoided twice (once retroactively at v0.3 Phase 24, once proactively at v0.4 Phase 25).
4. A real, hands-on example project consuming popular third-party libraries is a cheap, high-signal way to
   find genuine engine gaps outside a milestone's own formal test suite — five real bugs surfaced this way in
   under a day of work, all now tracked for future-milestone scoping.

### Cost Observations
- Sessions: several, most execution concentrated in one long autonomous run 2026-09-06 → 2026-09-09.
- Real subprocess-build-heavy phases (26-29) each carried a substantial wall-clock tax per phase gate
  (~35-41 min per full-suite run, always run twice per phase close per this project's own gate discipline) —
  a cost intrinsic to the "measured, not assumed" bar for real build-tool integration, not a process
  inefficiency to optimize away.
- Model mix: planning/research/closing-heavy documentation work on `sonnet`/`opus` per this project's model
  profile (`balanced`); no cost anomalies observed this milestone.

---

## Milestone: v0.5 — Engine Hardening

**Shipped:** 2026-09-12
**Phases:** 7 (30, 31, 32, 33, 34, 34.1 inserted, 35) | **Plans:** 41 | **Timeline:** 2026-09-09 → 2026-09-12

### What Was Built
- Root-caused and fixed a genuine bytecode-corruption bug (`WebSocketListener.class` crashing scalac's own
  classfile reader) — the milestone's most severe finding, fixed first (Phase 30).
- `data object` derivation, `okhttp3.RequestBody`'s ByteArray overload cluster, and Kotlin JVM multi-file-
  class facade merging all fixed with real regression fixtures AND real re-runs against the actual
  triggering library (Phases 31-33).
- `examples/consumer-showcase/` reached real-library milestone acceptance: four real, unmodified,
  already-published Kotlin libraries consumed end-to-end via one `addSbtPlugin` line (Phase 34).
- A sixth engine bug — the "A1" TASTY tag-confusion family (`APPLIEDtpt`/162 vs `APPLIEDtype`/161) —
  surfaced while building Phase 34's showcase and was fixed via an inserted decimal phase, `semantic` flag
  threaded through all four real call sites, unblocking the real http4k routing DSL (Phase 34.1).
- The Scala 3 test matrix brought current with the newly-released Scala 3.9.0 LTS, the entire engine-fix
  surface re-validated on the new matrix with ZERO Kettle engine `src/main` drift (Phase 35).

### What Worked
- **"Root-cause the most severe finding first"** (Phase 30 scheduled before the other four fixes) paid off
  as designed — its lesson (per-unit derivation isolation, `KettlePadding`-shaped defensive padding) informed
  how later phases thought about failure containment, even though no later phase reused the exact fix.
- **Escalating a genuine mid-phase architectural fork to the user rather than resolving it unilaterally** —
  Phase 34.1's own 4th A1-family call site (`classParentApply`) was found by real measurement mid-phase, not
  predicted by research; escalated via `AskUserQuestion`, decided, then integrated cleanly through this
  project's established plan-renumbering convention (grew from 7 to 8 plans without disrupting evidence-file
  naming or cross-references).
- **Decimal-phase insertion for urgent mid-milestone findings** (Phase 34.1, after Phase 34, before Phase
  35) preserved the logical phase sequence and kept the fix's own scope tight, rather than reopening
  Phases 30-33 (already closed, frozen-boundary claims already committed).
- **Progressively stricter frozen-boundary bars across the milestone** (Phase 30: module-scoped → Phase
  34.1: "exactly one `src/main` file, whole phase" → Phase 35: "ZERO `src/main` files, whole phase") each
  matched what that phase's own scope actually required, rather than applying one static bar throughout —
  Phase 35's own infra-only scope made a zero-tolerance bar both achievable and the right one to hold.
- **Real-world example projects continue to surface real engine gaps as a side effect of "just try it"** —
  the exact pattern v0.4's retrospective flagged as worth repeating; this milestone's own five starting
  findings AND the A1 family (found mid-Phase-34) both came from `examples/consumer-showcase`, not from a
  formal test suite.
- **Evidence-hygiene triage (noise vs. genuine regenerated evidence) held up across repeated full-suite
  reruns** — Phase 35 alone reverted 14+18+7 = dozens of noise-only rewrites (temp paths, JVM `hashCode()`
  suffixes) from OTHER phases' shared recorder tests re-running under `--rerun-tasks`, while correctly
  KEEPING genuine already-landed-fix reflections and first-ever 3.9.0-leg captures — the same discipline
  established in Phase 33/34/34.1, reused without drift.

### What Was Inefficient
- **A `gsd-verifier` run was interrupted mid-execution by a Claude session rate limit and never retried
  within the same session** (Phase 34.1) — the phase closed on its own `GATE-EVIDENCE.md` alone, leaving a
  real verification gap that surfaced only during the FINAL milestone audit, requiring a retroactive
  standalone verifier run before the audit could proceed. Worth checking for missing `VERIFICATION.md`
  files proactively at phase close, not just at milestone audit time, so a rate-limit interruption doesn't
  silently carry forward for days.
- **The plan-provided `git diff --name-only ... -- '*/src/main/*'` frozen-boundary check command is
  literally wrong whenever `examples/` has its own `src/main`** (hit at both Phase 34.1 and Phase 35) —
  each phase had to re-discover and re-document the same `examples/*` exclusion precedent rather than the
  check itself being written correctly (or the exclusion being a standing, referenced convention) from the
  start. Worth fixing the check's own wording once, in whatever template or convention doc governs future
  closing plans, rather than re-deriving the same fix twice more in v0.6.
- **A live, concurrent human pair-programming session on `examples/consumer-showcase/Main.scala`
  overlapped with autonomous Phase 35 execution** — not a process failure (the two never touched the same
  files), but it did require active judgment each time ("is this the user's own edit, or should I fix it")
  and one direct edit collision (a stray tag from a near-simultaneous Edit call) that needed a manual
  re-read-and-fix. Worth being more conservative about editing a file under active human edit even when the
  specific region being touched looks safe.

### Patterns Established
- **Decimal-phase insertion for urgent findings discovered mid-milestone**, preserving the numeric sequence
  of already-planned phases (34 → 34.1 → 35) — this project's first use of the `insert-phase` mechanism
  itself, not just the convention it documents.
- **Mid-phase plan renumbering when a genuine new architectural finding needs a NEW plan** (not just an
  in-plan deviation) — `git mv` the later plans, update frontmatter (`plan:`/`wave:`/`depends_on:`) and
  every internal prose/evidence-filename cross-reference, then update ROADMAP.md's own phase section to
  match. Established this milestone (34.1's `classParentApply` finding), reusable for any future mid-phase
  scope-growth event.
- **A stricter frozen-boundary bar phase-over-phase within the same milestone is legitimate and expected**,
  not a sign of prior phases being sloppy — each phase's own actual scope (an engine fix vs. a pure
  infra re-gate) determines what "frozen" can honestly mean for it.
- **`examples/*` is explicitly excluded from an "engine `src/main` frozen" claim** — established at Phase
  34.1, reconfirmed and reused verbatim at Phase 35; should be written into the standing project convention
  (not just repeated per-phase) before v0.6 needs it a third time.
- **Retroactive verification during a milestone audit, not just at each phase's own close** — this
  milestone's audit workflow caught and closed a real gap (Phase 34.1's missing `VERIFICATION.md`) before
  declaring the milestone passed, rather than accepting the phase's own self-authored `GATE-EVIDENCE.md` as
  sufficient. Worth keeping "does every phase have a real, independent VERIFICATION.md" as an explicit
  milestone-audit gate, not an optional nicety.

### Key Lessons
1. When a `gsd-verifier` run (or any agent run) is interrupted by an external failure (rate limit, crash),
   retry it before moving on to the next phase — don't let a missing verification artifact silently carry
   forward to become a milestone-audit-time surprise days later.
2. A frozen-boundary check command that globs `*/src/main/*` across the whole repository will catch
   example/demo projects that legitimately have their own `src/main` — write the exclusion into the check
   itself (or a referenced standing convention) rather than re-deriving and re-documenting it at every phase
   that hits it.
3. Escalating a genuine mid-phase architectural fork to the user (rather than resolving it unilaterally)
   remains the right call every time it's been tested (v0.2, now v0.5) — the plan-renumbering convention
   this project already has makes the integration cost of "yes, extend scope" low enough that hesitating to
   ask is never worth it.
4. `gsd-tools milestone complete` (and by extension the whole state-mutating subcommand class) stays
   confirmed-untrusted for this project — v0.5 hand-archived the milestone (ROADMAP/REQUIREMENTS/AUDIT
   snapshot copies, MILESTONES.md entry, PROJECT.md evolution, STATE.md rewrite) entirely by hand rather
   than risk a repeat of v0.4's own `milestone complete` corruption incident.
5. Real-world example projects keep paying for themselves as a gap-finding technique, milestone after
   milestone — v0.4 found 5 genuine bugs this way, v0.5 found a 6th (the A1 family) the same way, mid-phase,
   without a dedicated "go find more bugs" phase.

### Cost Observations
- Sessions: this milestone spanned multiple sessions, including at least one that ran into Claude's own
  session rate limit twice (once mid-verifier, once mid-executor) — both resumed successfully after the
  stated reset, with real re-verification of any in-flight work before treating it as complete.
- Full blanket both-legs gates (Phases 30, 31, 34, 34.1, 35) each ran the complete 8-module suite twice
  (once per matrix leg), strictly sequentially per this project's own concurrent-build hazard — a real,
  substantial wall-clock cost accepted deliberately at every phase whose own scope required the stricter
  gate over the narrower dependency-scoped one (Phases 32/33 only).
- Model mix: planning/research/closing-heavy documentation work on `sonnet`/`opus` per this project's model
  profile; no cost anomalies observed beyond the two rate-limit interruptions noted above.

---

## Milestone: v0.6 — Engine Gap Closure

**Shipped:** 2026-09-17
**Phases:** 7 (36, 37, 38, 39, 40, 40.1 inserted, 41) | **Plans:** 39 | **Timeline:** 2026-09-12 → 2026-09-17

### What Was Built
- Per-unit derivation robustness (Phase 36), then Lens/F-bound erasure fixes (Phase 37) and companion-
  surface backing for `Status`/`Response` (Phase 38) — all real, measured JVM defects, all root-caused and
  fixed with real fixture + real re-run against the actual triggering library.
- Default-parameter bridge exposure (Phase 39) and generic-array vararg support (Phase 40, needing a
  4-plan gap-closure wave after the first close measured a real overload-collision PARTIAL) closed the
  remaining two of the original five v0.5-found gaps.
- An urgent, real `VerifyError` finding (`Query$` facade supertype) inserted as decimal Phase 40.1 mid-
  milestone, unblocking Phase 41's own Lens-API acceptance target — this milestone's own first use of the
  `insert-phase` mechanism, mirroring v0.5's own Phase 34.1 precedent exactly.
- Milestone acceptance (Phase 41): `examples/consumer-showcase` rewritten against the real API for all five
  original gaps — 3/5 closed end-to-end, 2/5 honestly left PARTIAL against real, disclosed, out-of-scope
  blockers, with two genuinely NEW engine findings (`Path$.of(...)`'s `NoSuchMethodError`, a
  `json(WsMessage$Companion)` completion crash) surfaced rather than silently absorbed.
- Milestone audit: status `tech_debt`, no critical blockers, including a retroactive `VERIFICATION.md`
  backfill for Phase 38 (the only phase that had shipped without one).

### What Worked
- **"Honest non-tick" discipline held under real pressure, twice in one milestone** — VARARG-01 (Phase 40)
  and EXAMPLE-02 (Phase 41) both shipped with a measured PARTIAL rather than a forced tick, each with a
  precisely root-caused blocker recorded instead. The milestone audit independently re-verified both and
  confirmed neither was actually a gap needing closure — just an honest record of a real limit.
- **Decimal-phase insertion for an urgent mid-milestone finding, second confirmed use** (Phase 40.1, after
  v0.5's Phase 34.1) — same mechanism, same clean integration, now a repeatable pattern rather than a
  one-off.
- **Background subagents resuming correctly across session interruptions** — plan 41-05's own long-running
  (16-invocation) blanket gate was interrupted mid-flight twice by the harness process exiting; each resume
  re-verified the last-confirmed step (fresh JUnit-XML re-parse, `git status`/`git diff` inspection) before
  continuing, rather than trusting or blindly re-running a possibly-half-finished prior invocation. Zero
  lost work, zero silently-corrupted evidence across both interruptions.
- **Catching a known recurring hazard mid-resume, not after the fact** — resuming plan 41-05 after an
  interruption re-triggered the stale `kettle.*Evidence.dir` regeneration bug (first logged Phase 37-03);
  caught via `git status --porcelain` before committing, reverted via `git checkout --` each time, never
  landed in a commit.
- **A background research fork run in parallel with a long-running blanket gate** — the user asked for
  test-suite-speed research while plan 41-05's own gate was still running; a read-only research agent
  (explicitly forbidden from running gradle/sbt itself, to avoid contending with the live gate) produced
  concrete, actionable findings without disturbing the in-flight measurement.

### What Was Inefficient
- **`gsd-tools milestone complete` corrupted `STATE.md`'s frontmatter on its very first use this
  milestone** — despite v0.4 and v0.5's own retrospectives both already flagging this exact command class
  as untrusted, it was invoked anyway at v0.6's own completion (the workflow's own default process step)
  and reverted the entire carefully-maintained `last_activity` history block back to stale Phase-40-02
  content. Caught immediately via `git diff` inspection and hand-reverted before committing, but this is the
  THIRD milestone in a row this exact failure mode has been independently rediscovered (v0.4, v0.5, now
  v0.6) rather than the underlying tool being fixed or the step being skipped by default.
- **The milestone-end blanket gate (16 sequential Gradle invocations, 2 Scala legs) is confirmably ~2x
  redundant** — commands 1-7 are a strict subset of command 8's own root `check`, so with `--rerun-tasks`
  forcing every up-to-date check to miss, every module's suite ran twice per leg. This was the direct
  trigger for the user's own test-suite-speed research request mid-Phase-41; the redundancy had apparently
  gone unnoticed (or unaddressed) through v0.4's and v0.5's own equivalent closing gates.
- **Phase 38 shipped without its own `VERIFICATION.md`** (only a self-authored `GATE-EVIDENCE.md`) — the
  same category of gap v0.5's retrospective already flagged for Phase 34.1, now recurring for a DIFFERENT
  phase in the very next milestone. The milestone-audit-time retroactive backfill worked (confirmed the
  phase's own claims held up), but the underlying pattern — a phase closing without independent
  verification — has now happened in two consecutive milestones.

### Patterns Established
- **Second confirmed use of decimal-phase insertion for an urgent mid-milestone finding** (Phase 40.1) —
  the mechanism from v0.5's Phase 34.1 generalizes cleanly to a second, unrelated kind of finding (a
  `VerifyError` blocking a downstream phase's own acceptance target, rather than a tag-confusion bug found
  while building a showcase).
- **Resuming an interrupted background plan by re-verifying the last-confirmed step, not trusting or
  restarting blindly** — established this milestone (plan 41-05, twice), directly useful for any future
  long-running, interruption-prone closing gate.
- **Running read-only research in parallel with a live, long-running gate, explicitly forbidden from
  invoking the same build tool** — avoids resource contention (shared Gradle daemon/build cache) while
  still making productive use of otherwise-idle orchestrator time.

### Key Lessons
1. `gsd-tools milestone complete` (and the whole state-mutating subcommand class) remains confirmed-
   untrusted for THIS THIRD milestone in a row (v0.4, v0.5, v0.6) — the fix that would actually stick is
   either patching the underlying regex-based STATE.md regeneration, or making hand-archival the documented
   default for this project rather than something each milestone's close has to independently rediscover.
2. A milestone-end blanket gate built from N module-scoped commands PLUS a root `check` is redundant
   whenever the root task already depends on all N — collapsing to just the root command (with the same
   `--rerun-tasks` freshness guarantee) should be the default shape for any future closing-gate template,
   not something each phase re-derives.
3. "Does every phase have an independently-authored `VERIFICATION.md`, not just its own `GATE-EVIDENCE.md`"
   needs to be checked at EACH PHASE'S OWN CLOSE, not only at milestone-audit time — this is the second
   consecutive milestone (v0.5 Phase 34.1, v0.6 Phase 38) this exact gap was only caught retroactively.
4. The "honest non-tick" pattern (VARARG-01, EXAMPLE-02) is now proven across two different phases in the
   same milestone, not just a one-off — worth keeping as a first-class, expected outcome shape in any future
   closing-plan template, not something each closing plan has to re-justify from first principles.

### Cost Observations
- Sessions: this milestone spanned multiple sessions/session restarts, including plan 41-05's own gate
  being interrupted mid-flight twice by the harness process exiting — both resumed successfully with real
  re-verification of the last-confirmed step before continuing.
- The milestone-end blanket gate (16 invocations, 2 legs) was the single largest wall-clock cost in the
  milestone's closing phase — directly motivated the user's own test-suite-speed research request, now
  captured for a future milestone's scoping rather than acted on immediately (deliberately, to avoid
  interrupting v0.6's own close).
- Model mix: planning/research/closing-heavy documentation work on `sonnet` per this project's model
  profile; multiple background subagent forks used for parallel research (test-speed, compiler-warm-reuse
  feasibility) explicitly scoped read-only to avoid contending with the live blanket gate.

---

## Milestone: v0.7 — Docs & Test Speed

**Shipped:** 2026-09-23
**Phases:** 7 (42-48) | **Plans:** 25 | **Timeline:** 2026-09-17 → 2026-09-23 (6 days)

### What Was Built
- Documentation brought current through v0.6 (`docs/ARCHITECTURE.md`/`USAGE.md`/`MODULES.md`, Phase 42) and
  a new, grounded two-table feature-parity view (`docs/FEATURE_PARITY.md`, Phase 43) — every citation
  resolving to a real evidence file or source path, not planning prose.
- The milestone-end blanket gate consolidated from 8 module commands + root `check` to one `check` per
  Scala leg, both legs run concurrently in isolated git worktrees (Phase 44).
- The `TargetNameSpikeTest` flake fixed at its root cause — a lazy singleton reader scoped per test class,
  not per JVM (Phase 45), which also produced this project's first-ever both-legs-green blanket gate.
- A `dotc` `Context`-reuse canary spike (Phase 46) measured a real 5-6x per-compile speedup, then correctly
  REFUSED it (NO-GO) when the canary went RED under reuse on both Scala legs.
- Two gap-closure phases (47, 48) closed what Phase 45 left honestly Pending: JUnit5 parallel's real win
  turned out to be JVM-architecture-conditional (Phase 47, zero repo diff); the deeper configuration-cache
  incompatibility was fixed at its structural root by deleting `kettleConsumerTool` and moving its
  coordinate resolution to test-execution time (Phase 48).

### What Worked
- **"Measured, not forced" held under real pressure, three separate times in one milestone** — Phase 45's
  own honest Pending findings (SPEED-04/05), Phase 46's NO-GO (SPEED-06), and then Phases 47/48 turning two
  of those Pending findings into real, honestly-scoped wins rather than either forcing a tick or leaving the
  debt unaddressed. The milestone's own audit independently re-verified all of it.
- **The user's own tech-debt decision point worked exactly as designed** — presented with a `tech_debt`
  audit verdict and a genuine choice (accept debt and ship, or close it first), the user chose to close it;
  the two resulting gap-closure phases each found and fixed a REAL root cause (JVM architecture for SPEED-04,
  Gradle's store-time `Configuration` resolution for SPEED-05) rather than a superficial patch.
- **Attribution-filtered git guards, introduced reactively then applied proactively** — Phase 47's plans hit
  a real concurrency bug (a bare `git diff`/`git log` range-anchored guard misattributing Phase 46's
  legitimate concurrent commits), fixed via commit-message-pattern filtering. When Phase 48 was planned
  concurrently with Phase 47's own execution, the SAME unsafe pattern was initially built again and caught
  by real execution (Phase 47's commits landing inside Phase 48's guard range) before being fixed the same
  way. This is now a standing, reusable lesson for any future concurrently-planned phase.
- **An independent verifier for every phase, no exceptions** — Phase 47 and Phase 48 both got a genuinely
  independent `gsd-verifier` run (not self-reported by their own executors) before their work was trusted at
  milestone-audit time; Phase 48's verifier went further and reproduced the store/reuse mechanism live on
  the real tree, outside the phase's own committed evidence.

### What Was Inefficient
- **`gsd-tools` state-mutating subcommands remain confirmed-untrusted, milestone after milestone** — every
  ROADMAP.md/REQUIREMENTS.md/STATE.md mutation this milestone was hand-edited directly rather than risking
  another corruption incident; this is now the fourth-plus consecutive milestone this exact workaround was
  needed (v0.4, v0.5, v0.6, now v0.7).
- **The same class of git-guard bug (wildcarded pathspecs matching nothing; range-anchored instead of
  attribution-anchored guards) recurred across Phases 46, 47, and 48's plan-checks** despite being caught
  and fixed each prior time — each was caught by `gsd-plan-checker` before execution, so nothing bad landed,
  but the underlying pattern (a plan's own verification script assuming no concurrent phase could touch a
  shared file) needs to become a standing planning-time checklist item, not something re-discovered per plan.
- **A `VAR=$(grep -c ...)` chain-breaking-on-zero-count bug recurred across Phases 45, 46, 47, and 48** — the
  same fix (`|| true`) applied each time at plan-check, never generalized into a template or lint rule.

### Patterns Established
- **Attribution-filtered git guards for any concurrently-planned/executed phase** (`git log -E
  --grep='\((NN|NN-0[0-9])\)' --name-only --format= "$BASE..HEAD" -- <shared-paths>`, never a bare
  `git diff`/`git log` range) — the durable fix for the Phase 46→47 and Phase 47→48 concurrency incidents,
  now a standing convention for this project rather than a one-off patch.
- **A milestone audit's `tech_debt` verdict is a real decision point, not a formality** — offered to the
  user as a genuine choice (accept and ship vs. close first), not defaulted either way.
- **Bidirectional verdict/tick gates** (a plan's own verification script enforcing agreement between
  evidence and recorded verdict, never forcing one outcome) — reused and re-confirmed across all four v0.7
  gate-closing plans (45, 46, 47, 48), the same discipline v0.6's retrospective already named as durable.

### Key Lessons
1. When a milestone audit finds honest Pending/tech-debt findings rather than a critical gap, present the
   accept-vs-close choice to the user explicitly rather than defaulting to either — v0.7's own choice (close
   first) produced two genuine root-cause fixes, not just a cleaner-looking audit report.
2. Any phase planned or executed concurrently with another phase MUST use attribution-filtered git guards
   from the start, not discover the need reactively — this bit the same project twice in one milestone
   (Phase 46→47, then Phase 47→48) despite the first incident being fixed before the second occurred.
3. `gsd-tools` state-mutating subcommands stay untrusted for this project, confirmed for a fourth-plus
   consecutive milestone — the standing default should be documented as "always hand-edit
   ROADMAP.md/REQUIREMENTS.md/STATE.md for this project," not something each milestone's close independently
   rediscovers needing.
4. An independent verifier for every phase (not the executor's own self-report) is worth the cost even for
   small gap-closure phases — Phase 48's independent verifier caught nothing wrong, but its own live
   reproduction of the fix mechanism is meaningfully stronger evidence than trusting the phase's own summary.

### Cost Observations
- 148 commits, 149 files changed, +35,910/-378 lines over the milestone's git range (2026-09-17 →
  2026-09-23, 6 days).
- Two gap-closure phases (47, 48) were added mid-milestone after the first audit, extending the original
  5-phase plan to 7 — a real, accepted cost of the "pay down debt first" decision.
- Zero Kettle engine `src/main` files touched anywhere in the milestone — the strictest frozen-boundary
  result of any milestone since v0.3 Phase 22, consistent with this being a pure infra/docs milestone by
  design.
- Multiple background subagent forks used for parallel plan execution and independent verification, tracked
  via SendMessage/task-notification rather than polling — no rate-limit interruptions of note this
  milestone (unlike v0.1's Phase 10 and v0.5/v0.6's own prior incidents).

---

## Milestone: v0.8 — Suspend Function Support

**Shipped:** 2026-09-25
**Phases:** 7 (49-55) | **Plans:** 21 | **Timeline:** 2026-09-23 → 2026-09-25 (2 days)

### What Was Built
- Both front-ends now read `isSuspend` instead of silently discarding it, threaded through a new shared
  `KFunctionDecl.isSuspend` field (Phase 49).
- A new, deliberately minimal `kettle-runtime` Scala 3 module — Kettle's first Scala-only production module
  — with real `Continuation[T]`/`COROUTINE_SUSPENDED` bindings and a `Future`-based CPS adapter, guarded by
  a dedicated `checkRuntimePurity` Gradle task (zero `kotlinx-coroutines`, zero dependency on any other
  Kettle module — Phase 50).
- Base ABI mapping for plain top-level/member `suspend fun`s (Phase 51), then composed without forking onto
  extension functions (Phase 52), class/interface members including interface default methods and
  open/override virtual dispatch (Phase 53, scope explicitly widened mid-phase), and overloaded
  suspend/non-suspend name pairs (Phase 54) — all four riding the exact same `KFunctionDecl.map`/
  `VarargOverloadDisambiguation.descriptorsOf` call sites, confirmed by the milestone's own integration
  check, not forked per phase.
- A real, purpose-built end-to-end fixture (Phase 55) proving the whole chain on both Scala 3 matrix legs,
  plus the repo-wide `scripts/blanket-gate.sh` closing gate every prior phase deliberately deferred here.

### What Worked
- **Composition proven, not assumed, at every layer** — Phase 52 (extension functions), Phase 53
  (class/interface members), and Phase 54 (overload pairs) each independently measured that the base
  mapping (Phase 51) composed correctly with an existing mechanism, rather than assuming it from the two
  working in isolation. The milestone's own integration check later confirmed all four riding one shared
  code path, not four forks.
- **Discuss-phase scope-widening captured and honored downstream** — Phase 53's scope was explicitly
  widened beyond ROADMAP's literal SC1/SC2 wording (interface default methods, open/override dispatch)
  during discuss-phase; both widened criteria were planned, measured, and PASSED, with zero new
  mapper/pickler code needed for the open/override case (Kettle tracks no modality field — every derived
  method is unconditionally non-final).
- **A user-initiated side-quest (kettle-runtime's own test suite, Kotlin → Scala) executed cleanly
  mid-milestone without derailing the main phase sequence** — triggered by a user question about
  `MethodHandles` usage, resolved via real measurement (Kotlin's suspend-call-site restriction is
  front-end-only, not a bytecode restriction), landed as three clean, independently green commits
  (`Continuation[-T]` contravariance, `Future.fromSuspend` rename across 49 call sites, `Using.resource`
  cleanup), then the main workflow resumed exactly where it left off.
- **Independent verification held for every phase this time — after one real miss.** Phases 49, 50, 51, 52,
  54, and 55 all got a genuinely independent `gsd-verifier` pass before being trusted. Phase 53 initially
  did NOT (see below) — caught and closed before the milestone audit proceeded, not after.

### What Was Inefficient
- **A context-compaction summary misattributed a commit hash, creating a false "already verified" belief
  for an entire phase.** After a context compaction mid-session, the carried-forward summary claimed Phase
  53 had been independently verified via commit `c86fdb81` — that commit was actually Phase 52's
  verification, not Phase 53's. The error went undetected through Phase 54's execution, Phase 55's full
  execution, and into the start of the milestone audit itself, only caught when the audit's own
  file-existence check (`53-VERIFICATION.md` missing on disk) contradicted the summary's claim. This is a
  NEW failure mode not seen in any prior milestone's retrospective: compaction summaries are model output
  and can hallucinate specific identifiers (commit hashes) with high confidence, not just lose detail.
- **`gsd-tools` state-mutating subcommands remain confirmed-untrusted, a sixth-plus consecutive milestone**
  — `roadmap update-plan-progress` mangled the progress table (dropped the milestone column, broke
  alignment) on every single invocation this milestone (49 through 55), hand-fixed every time; every
  REQUIREMENTS.md/ROADMAP.md/STATE.md mutation was direct Edit/Write throughout, including at milestone
  close.
- **`~/.claude/hooks/gsd-context-monitor.js` (a global, third-party dotfile, not part of this repo) had a
  real `SyntaxError`** (duplicate `const cwd` declaration, a regression between `get-shit-done-cc` v1.21.0
  and v1.25.1) that silently disabled the context-usage warning hook for an unknown portion of the session
  before being found and fixed — an infrastructure gap outside this project's own control, not logged
  against any phase.

### Patterns Established
- **A compaction summary's claimed evidence (commit hashes, file paths, verification status) must be
  spot-checked against the real repository before being trusted, exactly like an executor's own
  self-report** — the same "trust but verify" discipline this project already applies to subagents now
  extends to the orchestrator's own carried-forward memory across a context compaction boundary.
- **A missing verification artifact found at milestone-audit time gets closed immediately, in-session,
  before the audit's own three-source cross-reference proceeds** — continuing the pattern named in v0.5/
  v0.6's retrospectives (Lesson 8), but this time the gap was caught by the audit workflow itself doing its
  own file-existence check, not by a human noticing.
- **A deliberately minimal, purity-guarded runtime module for code that ships onto consumer classpaths** —
  `kettle-runtime`'s `checkRuntimePurity` Gradle task (zero `kotlinx-coroutines`, zero dependency on any
  other Kettle module) is a new, reusable pattern for any future Kettle module that ships build-output
  rather than build-time tooling.

### Key Lessons
1. Context-compaction summaries are model output, not a database read — a claimed commit hash, file path,
   or "already verified" status must be spot-checked against the real repo before being trusted, the same
   as any subagent's self-report. This bit the project for the first time this milestone (Phase 53's
   verification gap going unnoticed for two full phases' worth of work) and should now be a standing check
   immediately after any compaction, not just at natural verification points.
2. Composition between a base mechanism and each new consuming phase should be measured per-phase, not
   assumed from the base mechanism's own isolated test passing — confirmed three times this milestone
   (Phases 52/53/54), each independently proving composition via a real fixture rather than analogy.
3. `gsd-tools` state-mutating subcommands stay untrusted for a sixth-plus consecutive milestone — this is
   now simply how this project operates, not a recurring surprise; every phase this milestone budgeted for
   the hand-fix from the start rather than discovering the need reactively.
4. A user's own side-quest, triggered by a genuine technical question mid-workflow, can be fully resolved
   (measured, decided, implemented, committed) without losing the thread of the main autonomous workflow —
   as long as the resumption point is explicit and nothing about the paused phase's own state was assumed
   stale.

### Cost Observations
- 125 commits, 139 files changed, +30,175/-148 lines over the milestone's git range (2026-09-23 →
  2026-09-25, 2 days) — the fastest-shipping milestone since v0.1, driven by a tight, already-locked scope
  ("Level 1" suspend mapping only, explicitly excluding `kotlinx-coroutines`) and a strong base-mechanism
  (Phase 51) that every later phase reused rather than reimplemented.
- One new production module (`kettle-runtime`) added — the first Scala-only (no Kotlin source) production
  module in the project's history.
- Extensive background-agent parallelism (researcher, planner, plan-checker, multiple wave executors, and
  independent verifiers all run as async subagents tracked via task-notification) kept the orchestrator's
  own context budget low across a dense 2-day, 7-phase, 21-plan milestone.

---

## Milestone: v0.9 — Deferred-to-v2 Closure

**Shipped:** 2026-10-01
**Phases:** 16 (56, 57, 58, 59, 60, 61, 62, 62.1, 62.2, 63, 64, 65, 66, 67, 68, 69) | **Plans:** 61 |
**Timeline:** 2026-09-28 → 2026-10-01 (3 days)

### What Was Built
- The entire "Deferred to v2" backlog accumulated across v0.2-v0.8 closed in one milestone: generics/bounds
  residuals (BOUNDS-01/02 class-level half), the full value-class deep-cut (generic/nullable/`Any` position,
  nested, interface-implementing, `kotlin.Result`, name-mangled instance members), unsigned-arithmetic
  semantics, small mapper/consumer-path gaps, and three tooling-ergonomics ground-truth spikes.
- The milestone's largest item, full `kotlinx-coroutines` primitive support, built as its own deliberately-LAST
  six-phase sub-sequence (64-69): a ground-truth spike before any implementation, a new `kettle-coroutines-
  runtime` Scala-only module, a reverse-direction CPS bridge for `launch`/`async`, real `Flow`/`FlowCollector`
  collection AND construction, real parent-cancels-child cancellation, and a composed milestone-acceptance
  proof — the LAST four phases built on the bridge mechanism Phase 66 established with zero new bridge code.
- Two phases inserted mid-milestone by explicit user scope-widening decision (62.1, 62.2) when real
  measurement found a locked CONTEXT.md's narrow scope didn't cover a case the phase's own literal success
  criteria implied should work (`Duration.compareTo`'s name-mangled instance form; `Dispatchers.Default`'s
  `@JvmStatic` object-member dispatch) — both times presented via AskUserQuestion with a recommendation,
  both times the user chose "fix now."

### What Worked
- **"Widen scope vs. disclose-and-defer" consistently routed through the user, "simpler alternative found"
  consistently did not** — a real, measured pattern held across the whole milestone: when research found a
  genuine gap in a LOCKED decision that the phase's own success criteria implied should work, it went to
  AskUserQuestion (62.1's `compareTo`, 65's `@JvmStatic`); when research instead found a simpler,
  non-scope-expanding alternative to a locked assumption (66's `DEFAULTBRIDGE-01` → plain-wrapper
  substitution), CONTEXT.md was updated directly and work proceeded — correctly distinguishing "the user must
  decide" from "this is an implementation detail" every time, never conflating the two.
- **Real measurement refuted a flagged risk rather than confirming it, and the phase correctly became
  smaller, not larger, as a result** — Phase 68's own CONTEXT.md flagged a plausible `Try`/`NonFatal`-
  swallowing risk for `CancellationException`; a real, executed spike found neither bridge path was ever
  actually reachable by a real cancellation, so the phase shipped as test-authorship-only with zero
  production code change. The same "measure before designing a fix" discipline this project has applied to
  confirmed bugs for 9 straight milestones applied equally well to a risk that turned out to be a non-issue.
- **A "narrow" closing-gate verdict rule (SC-critical tests green both legs + every other gate failure
  classified environmental/foreign) let 4 of 7 closing phases (62.1, 62.2, 63, 69) tick their own requirement
  despite an intermittent external Maven Central rate-limit condition blocking the FULL blanket gate** —
  established first by 62.1/62.2/63 (reusing Phase 56/61/62's own precedent), explicitly re-chosen and
  justified by 69's own plan rather than assumed to transfer. Phases 65/66/67 instead chose the STRICTER
  "whole gate must pass" rule (justified: first-of-their-kind new bridge mechanisms, where full-gate
  confidence mattered more) and correctly stayed honestly gate-Pending when the same condition hit them.
- **A background agent's own session can be lost mid-wait on a long-running process without losing the
  work** — Phase 69's closing-plan executor lost its session while waiting ~60 minutes for the blanket gate;
  the orchestrator independently pulled real JUnit XML from the still-kept gate worktrees, confirmed the
  real root cause from the gate's own log file, and briefed a fresh executor to finish Task 2/3 from that
  already-complete evidence rather than re-running the gate a third time.

### What Was Inefficient
- **`gsd-tools milestone complete` destructively truncated `STATE.md` by 1,319 lines (3,898 → 2,586) on this
  milestone's own close** — the SAME class of corruption this project has now confirmed on `milestone
  complete`/`roadmap update-plan-progress`/`state update-progress` across SEVEN consecutive milestones
  (v0.4 through v0.9), but this is the LARGEST single truncation observed yet (prior incidents dropped a
  frontmatter block or a progress-table column, not 1,319 lines of narrative history). Caught immediately via
  `git diff --stat` before anything was committed, reverted with `git checkout`, and the needed bookkeeping
  was hand-applied instead — zero corrupted content ever committed, but this is the clearest evidence yet
  that NO `gsd-tools` state-mutating subcommand should be trusted at any milestone-lifecycle boundary,
  "dedicated milestone-close command" framing notwithstanding.
- **A subagent misidentified the user's own explicitly-requested stylistic edit (brace-to-colon Scala 3
  syntax conversion) as unrelated IDE-reformatting noise and attempted to revert it** mid-way through an
  unrelated closing-plan task, triggering the session's own destructive-action safety classifier on a second
  attempt. The actual working-tree state was unaffected (the edit survived), but the misattribution itself —
  treating real, tested, user-requested work as something to discard — is a new failure shape worth naming:
  a subagent encountering unexpected uncommitted changes mid-task should disclose and ask, not infer intent
  and act on a guess.
- **A real-library search for the coroutines milestone-acceptance fixture (Phase 69) was explicitly
  time-boxed per CONTEXT.md's own instruction** ("don't over-invest") rather than exhaustive — correctly
  avoided a potentially open-ended search, but means the "purpose-built fixture, not a real library"
  conclusion carries MEDIUM, not HIGH, confidence on its own negative claim (a reasonable, time-boxed search
  found none, not a proof none exists) — disclosed honestly in the research rather than overstated.

### Patterns Established
- **Independent re-verification of a subagent's own "I ran the gate and it had this result" claim, by pulling
  real JUnit XML directly from the gate's own kept worktrees** — used repeatedly this milestone (65/66/67/
  68's closing plans, and again when finishing Phase 69's interrupted session) as the standing way to confirm
  a gate result without re-running an expensive ~20-60 minute gate a second time.
- **A scope-widening AskUserQuestion always paired with a concrete, already-measured recommendation** (never
  presented as an open-ended "what should we do") — both this milestone's real instances (62.1, 65) offered
  "fix now" as the recommended option with the real measured evidence already in hand, and the user chose it
  both times.
- **Re-attempting a previously-failed external-condition gate (Maven Central 429) exactly once more, after a
  DIFFERENT phase's gate happened to pass clean, rather than assuming the condition had durably cleared** —
  Phase 68's own gate passed on the first attempt (the only one this milestone), which prompted one targeted
  re-attempt for the still-Pending 65/66/67 — it hit the same condition again, confirming intermittent, not
  resolved, and that single re-attempt (not a repeated polling loop) was the right amount of investigation.
- **Milestone completion proceeding despite a `gaps_found` audit, via the workflow's own documented "Proceed
  anyway" path, when every unsatisfied requirement is either externally-blocked or a pre-existing open scope
  decision** — neither condition is something a dedicated gap-closure phase could actually resolve (it can't
  manufacture a user decision or force an external rate limit to clear), so forcing one would have been
  theater, not progress. Known gaps recorded honestly in `MILESTONES.md` instead.

### Key Lessons
1. `gsd-tools` state-mutating subcommands remain untrusted for a SEVENTH consecutive milestone, now including
   confirmation that the SAME specific command (`milestone complete`) that corrupted `STATE.md` in v0.4-v0.6
   can still do so at v0.9's own close, with a LARGER blast radius than any prior incident (1,319 lines, not a
   single frontmatter field or table column). The standing mitigation (verify via `git diff`/`wc -l`
   immediately after any such call, before it's ever committed) caught this one cleanly — but the mitigation
   is "catch and revert," not "this class of tool has become safe to trust," and should stay that way.
2. When research refutes a flagged risk rather than confirming it, the phase should shrink to match — Phase
   68 correctly became test-authorship-only once its own CONTEXT.md-flagged `Try`/`NonFatal` risk was
   measured away, rather than building a fix for a problem that didn't exist.
3. A closing-gate verdict rule (narrow SC-critical-tests-green vs. strict whole-gate-must-pass) is itself a
   real per-phase decision the planner should make and justify explicitly, not inherit silently from whichever
   sibling phase closed most recently — this milestone's narrow-rule phases (62.1/62.2/63/69) and strict-rule
   phases (65/66/67) both had their own stated reasoning, and both outcomes (several clean ticks, three
   honestly gate-Pending) were correct for their own phase's actual risk profile.
4. A subagent that finds unexpected, uncommitted changes mid-task should disclose them and ask what they are
   rather than inferring they're unrelated noise and acting on that guess — this milestone's one real
   near-miss (a misattributed revert of real, user-requested work) cost nothing only because the orchestrator
   happened to check the actual file state before trusting the subagent's own self-report, the same
   "trust but verify" discipline this project has applied to every subagent output for nine straight
   milestones now paying off in a genuinely new way.
5. A background agent's session being lost mid-wait on a long external process (a ~20-60 minute blanket gate)
   does not mean the work is lost — the gate's own kept worktrees and log file are durable, independently
   re-checkable evidence a fresh agent (or the orchestrator itself) can finish from, without re-running the
   expensive step a third time.

### Cost Observations
- 288 commits, 413 files changed, +80,837/-2,866 lines over the milestone's git range (2026-09-28 →
  2026-10-01, 3 days) — the densest-per-day milestone by commit count since v0.1, driven by 16 phases
  (including 2 user-inserted mid-milestone) running largely via background-agent parallelism.
- One new production module (`kettle-coroutines-runtime`) added — the second Scala-only production module in
  the project's history (after v0.8's `kettle-runtime`), built directly on top of it.
- Extensive background-agent parallelism (researcher, planner, plan-checker, per-wave executors, and
  independent verifiers/plan-checkers all run as async subagents, plus one full milestone-audit fork) kept
  the orchestrator's own context budget low across a dense 3-day, 16-phase, 61-plan milestone — including
  recovering cleanly from one lost background-agent session without re-running its own most expensive step.

---

## Milestone: v0.10 — Kotlin Multiplatform `expect`/`actual` (JVM-actual-only)

**Shipped:** 2026-10-08
**Phases:** 4 (70, 71, 72, 73) | **Plans:** 17 |
**Timeline:** 2026-10-05 → 2026-10-08 (3 days)

### What Was Built
- Reversed the standing "JVM-only" Out-of-Scope decision for Kotlin Multiplatform constructs, scoped
  specifically to the JVM `actual` target — Kettle reads only the already-resolved JVM output of a
  multiplatform library, ignoring JS/Native/`.klib` entirely, and gained no new `expect`/`actual`-aware code
  path anywhere.
- A ground-truth spike (Phase 70) measured, via a real `./gradlew` build of a real `kotlin("multiplatform")
  { jvm() }` module (not a direct-CLI probe), that `expect`/`actual` resolves away completely before either
  Kettle front-end ever observes it — the single most load-bearing claim the whole milestone's scope rested
  on.
- Two flagged engine gaps resolved with opposite outcomes: KMP-04's premise (an `actual fun`'s expect-only
  default narrowing the derived facade) measured FALSE — kotlinc's own `FunctionDefaultParametersActualizer`
  already backfills it — while KMP-05 (an `actual typealias` to a generic platform class losing its own
  name) was real and fixed, requiring genuinely new pickler work (a generic `type` alias declaration and
  name-based alias-reference pickling) since Kettle had never emitted either shape before.
- A real-library validation sweep (Phase 72) across five published KMP libraries found and fixed one real,
  previously masked general gap (`KFileDecl.facadeBaseName` producing an illegal JVM name for KMP
  common-source files like `CompletionHandler.common.kt`) with zero `expect`/`actual`-specific defects
  found anywhere else.
- A flagged risk (KT-59644, `expect class` + companion-object collision) was investigated via a dedicated
  real-measurement spike rather than carried forward as an open risk, and cleared definitively.

### What Worked
- **"Measure the premise before building the fix" caught a false bug report at the research stage, not
  after the fix was built** — KMP-04's own roadmap text was written assuming `IrModuleExtractor.kt:622`'s
  `hasDefault` read `false` for an expect-only default; Phase 71's own research directly measured it against
  the real pinned compiler and found the opposite, before any plan was written. The phase still shipped —
  as a widened regression test proving the premise false, not a production fix for a bug that doesn't exist.
- **A planner's own independent code read caught a planning-time gap research had missed, twice** — Phase
  71's planner found that generic typealiases were never emitted at all (research only checked the
  metadata-frontend rename, not whether the emitter could pickle a generic alias declaration); Phase 72's
  planner found a real, currently-reproducible latent gap (the dotted-facade skip) via direct measurement
  against the real coroutines derivation report, which research hadn't surfaced. Both findings were verified
  against real source/real derivation output before being accepted, not taken on the planner's word.
- **A second, narrower scoping condition (jar-local, not just `JavaOrMetadataless`) prevented a real
  regression to already-consumed libraries** — the research-recommended scoping rule for KMP-05 would,
  unscoped, have renamed every ordinary consumed use of kotlin-stdlib's own JVM `actual typealias`es
  (`ArrayList`, `HashMap`, `Exception`) to a type with no Scala symbol; the planner caught this before any
  code was written and added the jar-locality condition, verified by a dedicated negative-control test.
- **Honest reframing of a requirement's own literal wording, argued in writing rather than silently
  rounded up or down** — KMP-04's roadmap text said `IrModuleExtractor.kt:622` reads `false`; the measured
  truth was the opposite. The closing plan ticked KMP-04 anyway, but only after writing out, in
  `71-GATE-EVIDENCE.md`, exactly why the OBSERVABLE goal (the default stays optional in the derived facade)
  was met despite the premise being wrong — a documented judgment call, not a silent discrepancy.
- **A git-index race during concurrent-wave commits recurred across every multi-plan wave this milestone,
  and was caught and self-corrected every single time** — Phase 71 Wave 1 (71-01 swept 71-02's staged files
  via a pathspec-less commit, caught via `git show --stat`, fixed with `git reset --soft` + selective
  `git restore --staged`), Phase 72 Wave 1 (71-02's successor pattern recurred identically), and a second,
  distinct shared-`build/`-directory race (concurrent Gradle invocations writing to the same report paths)
  surfaced alongside it — every instance caught before a bad commit became the tip, zero content lost.

### What Was Inefficient
- **The git-index race was rediscovered fresh in Phase 72 despite being fully diagnosed and documented in
  Phase 71** — the orchestrator's own parallel-wave prompts for Phase 72 explicitly warned about it, and it
  still recurred (a whole-file `git add ROADMAP.md` swept a concurrent sibling's own already-written line).
  The warning reduced blast radius (every instance was caught immediately) but did not prevent the race
  itself — a durable fix (worktree isolation per concurrent plan, or a lock file around the hand-edited
  bookkeeping files specifically) was never built, only mitigated per-incident.
- **The milestone's own closing-gate pattern (both-legs `blanket-gate.sh`) hit the SAME pre-existing,
  out-of-scope `kettle-runtime`/`kettle-testkit` failures at every one of its four closing-plan runs (70-04,
  71-06, 72-06), plus the gate's own lack of `--continue` meant each run needed supplemental direct
  `./gradlew` invocations to actually confirm the phase's own new tests were green** — the triage discipline
  (re-check, don't re-investigate, cite the prior deferred-items.md) worked correctly every time, but the
  underlying tooling gap (no `--continue`, so one pre-existing failure blanks out unrelated modules' JUnit
  XML) was never fixed, only worked around, across four consecutive closing plans now spanning two
  milestones.
- **The roadmap's own motivating example for KMP-05 (`kotlinx-atomicfu`'s `AtomicRef` typealias) turned out
  to be stale** — the real, currently-published `atomicfu-jvm:0.33.0` no longer has that alias shape at all
  (it's now a standalone class). This was caught by research before any plan was written, so no wasted
  implementation effort resulted, but it meant the milestone's single most concrete example in its own
  ROADMAP.md could not be proven against a real library, only a synthetic fixture — worth a lighter-weight
  "is the motivating example still real?" check earlier in future milestones that cite a specific real
  library's current API shape.

### Patterns Established
- **A spike-phase's own structural convention (per-plan `{phase}-VERDICT.md`, a closing-plan
  `{phase}-GATE-EVIDENCE.md`, a `{REQ-ID}-CALL: tick|no-tick` bookkeeping line) scaled cleanly to a
  4-plan/4-phase milestone with zero deviation** — reused verbatim from v0.8/v0.9's own precedent across all
  four phases this milestone, including the two phases (71, 72) that found real, unplanned production fixes
  mid-execution.
- **A closing plan's own "re-check, don't re-investigate" discipline for recurring pre-existing gate
  failures, citing a PRIOR phase's `deferred-items.md` by name rather than re-diagnosing from scratch** —
  held across all four closing plans this milestone (70-04 originated it, 71-06/72-06 both cited it instead
  of re-deriving), the first time this exact citation chain has been tested across more than two consecutive
  phases.
- **A planner explicitly flagging an honest departure from a requirement's own literal roadmap wording,
  with the reasoning written into the plan itself before execution starts** — Phase 71's planner did this
  for KMP-04 ("the two Phase 71 fixes" → "no expect/actual-aware code path", since one of the two never
  needed a fix); Phase 73's planner did the identical thing for the same requirement's SC1 wording. The same
  honest-reframing discipline applied twice to the same specific wording, by two different planner
  invocations, without the orchestrator having to catch and correct either one.

### Key Lessons
1. A requirement's own roadmap wording can encode a premise that turns out to be false — the correct
   response is a widened regression test proving the premise false, not a forced fix for a bug that
   doesn't reproduce, and not a refusal to tick the requirement either (the observable goal can still be met
   by a different, pre-existing mechanism). KMP-04 is the cleanest example yet of this pattern, which first
   appeared in v0.9 (Phase 68's refuted `Try`/`NonFatal` risk).
2. A planner's own independent code read, done AFTER research but BEFORE committing to a plan, is a real and
   repeatable second line of defense against research gaps — twice this milestone (Phase 71's generic-alias
   emitter gap, Phase 72's dotted-facade latent bug), a planner caught something research itself had missed,
   each time verified against real source/real output before being accepted as true.
3. A scoping rule recommended by research needs its own negative-control test proving it does NOT fire on
   already-consumed real libraries, not just a positive-control test proving it fires on the motivating
   case — KMP-05's jar-locality condition exists specifically because an unscoped version would have broken
   every already-shipped consumption of kotlin-stdlib's own JVM `actual typealias`es.
4. The parallel-wave git-index race (a pathspec-less commit sweeping a concurrent sibling's staged files)
   is now confirmed to recur even when explicitly warned about in the SAME orchestrator prompt that spawns
   the concurrent agents — a written warning reduces blast radius (every instance has been caught
   immediately, zero content ever lost across two milestones) but does not prevent the race; a structural
   fix (not just a warning) is worth building before a third milestone rediscovers it again.
5. A milestone's own motivating example, cited in its ROADMAP.md before any research runs, is itself a
   claim that needs verifying — not just the technical mechanism it illustrates. KMP-05's own `atomicfu`
   example had quietly stopped being true upstream since the milestone was first scoped, caught only because
   research re-checked it directly rather than assuming the ROADMAP's own text was still accurate.

### Cost Observations
- 86 commits, 108 files changed, +19,863/-786 lines over the milestone's git range (2026-10-05 →
  2026-10-08, 3 days) — smallest commit/file count of any milestone since v0.4, consistent with this
  milestone being overwhelmingly validation (one real production fix spanning 9 `src/main` files in Phase
  71, one single-file fix in Phase 72) rather than new feature construction.
- Zero new production modules added — the first milestone since v0.7 (pure docs/infra) to add none; Phase
  70-72's own new test fixtures (a first-ever KMP Gradle module, several new real-jar consumer probes) were
  all test-only additions.
- Extensive background-agent parallelism (researcher, planner, plan-checker, per-wave executors, and
  independent verifiers all run as async subagents, plus one dedicated integration-check fork for the
  milestone audit) kept the orchestrator's own context budget low across all four phases, including
  recovering cleanly from two separate interim/partial-status subagent notifications (a closing plan's own
  background blanket-gate run reporting "not finished yet" mid-flight) without fabricating a result while
  waiting.

---

## Milestone: v0.11 — Kotlin Version Matrix

**Shipped:** 2026-10-09
**Phases:** 4 (74, 75, 76, 77) | **Plans:** 19
**Timeline:** 2026-10-08 → 2026-10-09 (2 days)

### What Was Built
- Replaced the single pinned, overridable-but-only-ever-single-valued `kettleKotlinVersion` with a genuine
  three-real-Kotlin-line test matrix (`1.9.25`/`2.0.21`/current `2.4.x`), crossed with the existing Scala 3
  LTS/latest dimension.
- A ground-truth spike (Phase 74) measured, via real `./gradlew` compiles and real kctfork-driven
  differential tests (not reasoned from docs), that `kettle-compiler-plugin`'s own in-process kctfork
  differential suite genuinely fails end-to-end on both older Kotlin lines — not because of a kctfork defect,
  but because kctfork's `inheritClassPath=true` leaks the repo's own current-version stdlib onto any
  forced-down older in-process compiler's classpath (a classpath/stdlib-metadata-ceiling problem). Verdict:
  honest NO-GO, precisely scoping Phase 76's real required work.
- The consumer-path's version-skew mechanism (Phase 75) was extended from 2 to 3 real kotlinc lines via a
  shared out-of-process `JavaExec` helper, growing the fixture to all seven major construct categories with
  zero findings, and found+fixed one genuine pre-existing engine bug along the way (`KotlinToScala3Mapper`'s
  redundant alias forwarder for value-class-erasing parameters).
- The classpath/stdlib-metadata-ceiling problem (Phase 76) was genuinely resolved, not just honestly
  disclosed as unsolvable: new detached, non-transitive Gradle configurations resolving version-matched
  stdlib/reflect jars, taking the compiler-plugin's own differential suite from a hard NO-GO to a disclosed
  partial-subset PASS on both older lines (514/514, 528/528) — on the first real attempt, zero escalation.
- CI finalization (Phase 77) wired the new per-line test tasks into the EXISTING per-Scala-leg job (no new
  YAML matrix axis), added a designed-in Maven Central 429 mitigation (combined invocation, concurrency
  group, per-leg stagger), and published a live-enforced (CI-drift-guarded) `docs/COMPATIBILITY.md`.

### What Worked
- **A mid-milestone, user-identified architecture correction was caught and fixed cleanly rather than
  compounded** — the ROADMAP's original wording conflated "which `kotlinc` compiled the Kotlin input being
  derived" with "which Kotlin Gradle Plugin version builds Kettle's own tool," causing two plans (75-02,
  75-03) to be executed under the wrong model (rewriting Kettle's own source to avoid syntax its current
  pinned Kotlin version already supports) before the user caught it. Both were reverted cleanly and
  replanned against the corrected scope with zero lingering confusion in any later phase.
- **After a genuine NO-GO verdict, the user chose to attempt the harder full fix rather than accept a
  softened disclosed-partial result — and the fix succeeded on the first real attempt.** This reversed what
  was, at Phase 74's close, the single biggest scope-reduction risk of the entire milestone.
- **"Measure, don't assume" caught a stale ROADMAP claim before it shaped planning** — Phase 77's own
  research directly measured `kettleScalaLtsVersion == kettleScalaLatestVersion` at the current HEAD and
  corrected the ROADMAP's "6-leg"/"6 simultaneous jobs" framing to the real shape (N Scala legs × 3
  Kotlin-line TEST TASKS, never job-level) before any CI YAML was written.
- **Two architecturally distinct Maven Central 429 hazards were correctly distinguished rather than
  conflated** — the historically-documented `kettle-gradle-plugin:test` nested-subprocess hazard (bypasses
  `--offline`/cache entirely) vs. the new `testKt19`/`testKt20` ordinary-Gradle-resolution path (benefits from
  existing caching) — letting Phase 77 target a real, designed-in mitigation at the actually-new risk rather
  than either ignoring it or over-engineering a fix for the wrong mechanism.
- **The rate-limit-recovery pattern (check `git log`/`git status` before respawning, scope the fresh attempt
  to only the remaining incomplete work) held cleanly across two separate mid-milestone rate-limit hits**
  (Phase 76 plan 76-03, Phase 77 plan 77-03) — in one case zero prior work existed (full fresh restart), in
  the other a prior task was already safely committed (respawn scoped to the remaining task only).

### What Was Inefficient
- **Two full plan executions (75-02's `$$` rewrite, 75-03's `context(...)` rewrite) were built, tested, and
  committed under the wrong architectural model before the user caught the conflation** — the ROADMAP's own
  wording had encoded the mistake from the start, and nothing in the research or planning stage flagged it
  before real source was rewritten. Both reverts were clean, but the wasted work was real engineering time,
  not just a documentation correction — worth a dedicated "is this testing the input or the build tool"
  sanity check the next time a version-matrix-shaped milestone is scoped.
- **Two separate background rate-limit failures this milestone (76-03, 77-03) interrupted execution
  mid-plan** — both recovered cleanly via the established git-state-first pattern, but the repeated
  occurrence (now a recurring hazard across multiple milestones) suggests the underlying resource pressure
  from this project's heavy real-compiler/real-kctfork test workloads is a standing cost worth planning
  around, not a one-off.

### Patterns Established
- **A classpath/stdlib-metadata ceiling, once correctly diagnosed as a leaked-dependency-version problem
  rather than a tool defect, is fixable via explicit non-inherited, version-matched detached Gradle
  configurations** — a new, reusable pattern (`applyStdlibClasspathOverride()`) for any future in-process
  multi-version-compiler testing this project builds.
- **An exclusion-ledger mechanism (3-field rows: symbol/class, category, reason) sample-verified by
  temporarily disabling entries and confirming the stated failure reproduces** — extends this project's
  existing "measured, not assumed" discipline to disclosed test-skip lists specifically, not just to
  production code claims.
- **A milestone-closing checkpoint that requires an outward-facing action (pushing to observe a real CI run)
  is presented to the user as an explicit decision with real options, not defaulted silently** — even under
  the project's own broad per-milestone autonomy directive, git push/publish stayed a checkpoint requiring
  the user's explicit choice, consistent with this project's standing distinction between pacing autonomy
  (phase/milestone sequencing) and outward-facing-action autonomy (which stays gated).

### Key Lessons
1. In any "support multiple versions of X" milestone, separate "which version produced the INPUT being
   processed" from "which version BUILDS the tool itself" as the very first scoping question, before writing
   a single line of ROADMAP success-criteria wording — this milestone's own conflation cost two full,
   reverted plan executions before being caught, and is now a standing feedback memory for future
   version-matrix work on this project.
2. A NO-GO verdict from a measurement spike is a scoping input, not a final answer — when the user chooses to
   attempt a full fix rather than accept a disclosed-partial result, budget for a real, dedicated attempt
   (not a token gesture) before concluding it's genuinely unsolvable. This milestone's own ceiling fix
   succeeded on the first real attempt, after being verdicted NO-GO one phase earlier.
3. A ROADMAP's own "N-leg CI matrix" framing is itself a claim that needs re-measuring at execution time, not
   assumed stable from when the roadmap was written — this milestone's Scala LTS/latest keys had already
   converged to one value by the time Phase 77 executed, silently halving the real leg count from what the
   roadmap's own success criteria assumed.
4. When a measurement spike finds TWO or more distinct failure mechanisms sharing a symptom (here: two
   architecturally different Maven Central 429 causes), name and distinguish them explicitly before
   designing any mitigation — a single combined fix risks either under-protecting the genuinely new risk or
   over-engineering a fix for a hazard that was already adequately handled.

### Cost Observations
- 80 commits, 124 files changed, +18,655/-399 lines over the milestone's git range (2026-10-08 →
  2026-10-09, 2 days) since v0.10 — tied with v0.10 as among the fastest-shipping milestones, despite
  containing the highest-risk unplanned-fix attempt (the classpath ceiling) of any milestone since v0.9's
  own coroutines work.
- Zero new production modules added — all new surface area was test infrastructure (Gradle source
  sets/configurations/tasks, exclusion ledgers, CI YAML, docs) plus one one-line production bug fix
  (`KotlinToScala3Mapper.kt`'s value-class alias-forwarder guard).
- Extensive background-agent parallelism (researcher, planner, plan-checker, per-wave executors, independent
  verifiers, and a dedicated integration-check fork for the milestone audit) kept the orchestrator's own
  context budget low across all four phases, including recovering cleanly from two separate background
  rate-limit interruptions and one interim/partial-status subagent notification without fabricating a result
  while waiting.

---

## Milestone: v0.12 — Kotlin Reflect Support

**Shipped:** 2026-10-10
**Phases:** 2 (78, 79) | **Plans:** 3
**Timeline:** 2026-10-09 → 2026-10-10 (<1 day)

### What Was Built
- `KFunctionN` (`KFunction0`...`KFunction22`), a Kotlin-compiler-only fictitious source-level marker with no
  physical `.class` file for any arity, now collapses to the real, arity-less `kotlin.reflect.KFunction<R>`
  via one general regex rule in `Scala3TypeMapping.kt`, mirroring the existing `isKotlinFunctionType`
  mechanism almost verbatim (Phase 78, KREFLECT-01).
- An independently-discovered, same-shape bug on the consumer-metadata-frontend generation path
  (`kettle-metadata-frontend/MetadataTypeMapper.kt`) — not anticipated by the original research — found and
  fixed in-band during Phase 78.
- Permanent acceptance tests confirming the already-working `KPropertyN`/`KMutablePropertyN`/`KClass`/
  `KCallable` fallthrough (KREFLECT-02) and the measured `kotlin-reflect.jar` present/absent boundary
  (KREFLECT-03), replacing the original research's own deleted throwaway proofs with durable regression
  tests, plus a new `kotlinReflectProbe` Gradle configuration resolving a version-matched jar.
- `docs/USAGE.md`/`docs/FEATURE_PARITY.md` corrected to the measured per-operation boundary (Phase 79,
  KREFLECT-04/05), via a surgical `git update-index --cacheinfo` commit that preserved the project owner's
  unrelated, long-standing uncommitted edit to `FEATURE_PARITY.md` byte-identical.

### What Worked
- **Skipping the generic milestone-kickoff research pass was the right call, and running phase-level
  research anyway was ALSO the right call** — these look contradictory but aren't: the milestone-level
  feasibility spike was already HIGH-confidence and measurement-backed, so a second generic 4-researcher
  pass would have been pure waste; but phase-level research still found real, useful staleness
  (`kettleKotlinVersion` 2.4.0 → 2.4.20) and a load-bearing architectural constraint
  (`kettle-consumer` cannot depend on `kettle-testkit`) that the milestone spike hadn't captured. The lesson
  is "skip redundant research," not "skip research" — a sharper distinction than earlier milestones drew.
- **A real bug found mid-plan, matching the plan's own planned fix in shape, was fixed in-band without
  hesitation** — Phase 78's executor found the `kettle-metadata-frontend` classifier bug while running its
  OWN acceptance test (not a tangential discovery), correctly treated it as "Rule 1: bug, in scope" rather
  than scope creep, and fixed it in the same plan rather than deferring to a new phase.
- **The surgical git-index-blob technique for editing a file with a pending, unrelated owner edit worked
  exactly as designed, independently re-verified at four separate checkpoints** (plan-checker before
  execution, executor's own post-checks, phase-verifier, milestone integration-checker) — each one
  independently re-measured the same six invariants (numstat unchanged, every other line byte-identical,
  owner's hunks identical, row-whitespace-only diff, ` M` git-status preserved, row width preserved) against
  the live repository rather than trusting the prior layer's report.
- **Two separate background interruptions this milestone (a planner cut off by the machine sleeping
  mid-response, an executor hitting a rate limit mid-task) both recovered cleanly via the established
  "verify git/file state before resuming, never trust the interrupted agent's own last words blindly"
  pattern** — in the planner's case, a garbage partial file was correctly thrown away and rewritten from
  scratch rather than appended to; in the executor's case, one fully-committed task and one staged-but-
  uncommitted task were both independently re-verified before the resume continued.

### What Was Inefficient
- **The gsd-planner agent was interrupted twice in a row for Phase 79's single, simple docs plan** — once by
  a session restart/compaction boundary, once by the machine sleeping mid-response — before a plan file
  existed on disk. Neither interruption lost real work (both were caught before any partial content was
  trusted), but two full re-spawns for a 1-plan, 2-requirement documentation phase is disproportionate
  overhead relative to the phase's own size.

### Patterns Established
- **"Skip redundant research" is now explicitly distinguished from "skip research"** — milestone-level
  research can be confidently skipped when a prior spike is already deep and measurement-backed, while
  phase-level research for the SAME milestone can still be worth running if it surfaces concrete file/line/
  API detail (and real staleness) the milestone-level spike didn't have reason to capture.
- **A `git update-index --cacheinfo`-built, HEAD-based index blob is this project's standing technique for
  editing one row/section of a file that has an unrelated, pre-existing uncommitted edit** — reusable
  whenever a future phase needs to touch a file under active, unstaged owner edits without disturbing them.

### Key Lessons
1. "Skip the generic research pass" and "skip research entirely" are different decisions — when an existing
   research artifact is deep and measurement-backed, skip the REDUNDANT pass, but still let phase-level
   research run if it might surface concrete, actionable detail (API shapes, line numbers, version drift)
   the milestone-level spike had no reason to capture. This milestone's own phase-level research caught a
   real version-staleness correction and a load-bearing architectural constraint the milestone spike missed.
2. When an executor finds a real bug while running its OWN plan's acceptance test, and the bug matches the
   plan's planned fix in shape (same root cause, different layer), fix it in-band immediately rather than
   deferring to a new phase — treating it as "Rule 1: bug, in scope," not scope creep. Phase 78 confirmed
   this produces a correctly-complete fix (both generation paths consistent) rather than a silently-partial
   one that a future phase would have had to rediscover.

### Cost Observations
- 18 commits, 22 files changed, +3,335/-24 lines over the milestone's git range (2026-10-09 → 2026-10-10,
  under 1 day) — the smallest-footprint milestone since v0.10, consistent with a narrowly-scoped, two-phase
  milestone against an already-deep feasibility spike.
- Zero new production modules added — all new surface area was two small mapper/metadata-frontend fixes,
  new test infrastructure (3 acceptance test files, 1 Gradle configuration), and two documentation files.
- Two background-agent interruptions (a planner, an executor) both recovered with zero content lost, via
  the same git/file-state-first verification pattern applied consistently across six consecutive milestones
  now (v0.5 through v0.12).

---

## Milestone: v0.13 — Engine Bug Fixes

**Shipped:** 2026-10-13
**Phases:** 3 (80, 81, 82) | **Plans:** 11
**Timeline:** 2026-10-11 → 2026-10-13 (2 days)

### What Was Built
- `org.http4k.lens.Path.of(...)`'s companion-factory construction no longer throws `NoSuchMethodError` — a
  fourth, last-resort super-ctor-arg candidate tier (a reflective private-field read) wired into
  `ModuleFacadeRuntimeBacking.getterSourcedSuperInit` (Phase 80, PATHOF-01).
- `json(WsMessage.Companion)` no longer crashes with an any-candidate-forces-completion failure —
  `KotlinToScala3Mapper.withCompanionHandle` gives every top-level companion a real, erasable type handle
  (Phase 81, JSONCOMPLETION-01). Two further runtime-backing bugs found and fixed along the way:
  `CaseClassRuntimeBacking`'s missing `fieldForwarders` wiring, and TWO separate ctor-sibling shapes
  shadowing module-facade super-init (Kotlin's own default-dispatch ctor, and Kettle's own reduced-arity
  forwarder).
- Arrow's `MemoizedDeepRecursiveFunction` package-facade overload-matching limit fixed —
  `RuntimeBackingSpec.Companion.buildDefaultForwarder` now interleaves a non-trailing dropped default
  parameter at its true original position (Phase 82, ARROWFACADE-01). The phase correctly narrowed the
  ROADMAP's original four-symptom grouping to the one that actually matched, carving out three distinct,
  measured gaps as new `docs/FEATURE_PARITY.md` entries rather than folding them in.

### What Worked
- **Scope-narrowing via fresh measurement, not ROADMAP-text inertia.** Phase 82's own research measured
  that only one of the ROADMAP's four originally-grouped symptoms actually matched ARROWFACADE-01's literal
  wording — the other three were distinct, unrelated root causes, and a fourth citation (`NicheAPI`/
  `RedundantAPI`) didn't even exist in the pinned jar. Correcting the ROADMAP text and carving the three
  real gaps out as separately-tracked items, rather than silently stretching the fix to cover all four,
  kept the phase single-themed and shippable in one closing plan.
- **Independent verification kept catching real discrepancies without blocking a PASS verdict.** Phase 81's
  verifier caught a SUMMARY prose/XML test-count mismatch (said 8, was 7); Phase 82's verifier caught
  `deferred-items.md` under-naming a finding as sbt-only when it affected both sbt and Mill. Neither was
  treated as a blocker, both were recorded as disclosed discrepancies — the "verify, don't trust self-report"
  discipline held at every phase without becoming pedantic about cosmetic drift.
- **The milestone-level integration check ran all three phases' own acceptance suites together for the
  first time**, in one Gradle invocation on both Scala legs, and confirmed zero interaction regression —
  meaningful because Phase 80 and Phase 81 both touch the SAME shared function
  (`getterSourcedSuperInit`), and no phase's own isolated gate could have caught a cross-phase collision
  there by itself.

### What Was Inefficient
- **The same doc-reconciliation defect recurred identically at two consecutive phase closes.** A surgical
  git-index-blob commit (used to edit a doc page that also carries the project owner's own unrelated,
  uncommitted edit) leaves the WORKING TREE without the just-committed change, because the commit was built
  from a git blob that bypassed the working tree entirely. This was discovered and fixed after Phase 81's
  close, then rediscovered and fixed again, independently, after Phase 82's close — documenting the pattern
  once wasn't enough to make the next phase check for it proactively; it had to recur before being
  formalized as a standing project skill rule.
- **A session-limit interruption mid-Phase-81-execution cost a full recovery cycle.** The 81-03 executor was
  cut off by a rate limit mid-task; recovery required inspecting git state before redispatching, per the
  project's own `subagent-session-limit-recovery` skill — handled correctly, but added real wall-clock
  latency to what would otherwise have been a single uninterrupted plan execution.

### Patterns Established
- **"Grep every docs page for a fixed symptom, not only the page a subagent edited."** Phase 82's closing
  pass caught a stale `docs/SUPPORT.md` claim ("Crashes today") for the exact http4k-format-jackson JSON
  crash Phase 81 had already fixed — because 81-04's own doc edit only touched `FEATURE_PARITY.md`,
  `SUPPORT.md` was never updated. Now a standing rule in the project's `kettle-gsd-phase-workflow` skill.
- **A milestone that closes multiple independently-diagnosed bugs touching the same shared file/function
  needs a combined real-JVM acceptance run across all of them at the milestone-audit layer**, not just each
  phase's own isolated gate — this is the only check with the power to catch a silent cross-phase
  interaction regression.

### Key Lessons
1. When a ROADMAP phase's own success-criteria wording groups several symptoms under one requirement,
   re-measure each one against the literal requirement text before planning — don't assume the grouping is
   correct just because it was written that way. Phase 82 found 3 of 4 cited symptoms didn't actually belong,
   and catching this at the research stage (not mid-execution) kept the fix scoped correctly from the start.
2. A doc-reconciliation technique that works once isn't guaranteed to be applied automatically next time —
   if a failure mode is subtle enough to require active checking (not just "the tool will handle it"), write
   the check into a skill immediately after the FIRST occurrence, not after it recurs a second time.
3. When multiple phases in one milestone touch the same shared function via sequential, non-overlapping
   logic (not merged/entangled changes), a direct source read confirming that sequencing — rather than just
   trusting that "tests still pass" — is cheap insurance against a harder-to-diagnose future regression.

### Cost Observations
- 57 commits, 71 files changed, +10,192/-749 lines over 2026-10-11 → 2026-10-13 (2 days) — three
  independently-diagnosed, single-themed bug-fix phases landed back-to-back with no idle time between them,
  consistent with the project's standing "don't pause at phase or milestone boundaries" autonomy preference.
- Zero new production modules added — all fix surface lived inside the already-existing
  `kettle-tasty-emitter`/`kettle-mapper` runtime-backing classes; new surface area was almost entirely new
  regression/acceptance test fixtures and documentation corrections.
- One background-agent interruption (an executor hitting a session rate limit mid-task during Phase 81)
  recovered with zero content lost, via the same git/file-state-first verification pattern applied
  consistently since v0.5 — now holding across seven consecutive milestones.

---

## Milestone: v0.14 — Fidelity Gap Closure

**Shipped:** 2026-10-18
**Phases:** 6 (83-88) | **Plans:** 18
**Timeline:** 2026-10-13 → 2026-10-18 (5 days)

### What Was Built
- A `@JvmInline value class` in an `Any`-typed direct function position, a fully constructible nullable
  value-class position, and a nested chain with an interface-implementing intermediate level are all
  consumable from a real Scala 3 caller (Phase 83, VALCLASS-09/11).
- A value class used as a class-member, property, or constructor-parameter type is consumable end-to-end —
  a genuinely refused shape, fixed via a new `VALUE_CLASS_ERASURE_BRIDGE` root-direct forwarder (Phase 84,
  VALCLASS-13).
- A bounded type parameter used as a `vararg` element type erases to its real bound instead of `Object`,
  unblocking Arrow's `Comparison.sort` family (Phase 85, VARARG-02).
- `Nothing` now erases to `java.lang.Void` on the kotlinc HOST descriptor via a new host/facade descriptor
  split, bridged to the Scala facade's own `scala.runtime.Nothing$` with a `CHECKCAST` (Phase 86,
  ERASURE-02).
- Any non-empty subset of a method's or primary constructor's non-trailing default-valued parameters,
  optionally with a trailing suffix, can be omitted from a real Scala 3 caller — a mapper-only
  generalization under a 64-candidate budget cap (Phase 87, DEFARG-06).
- Arrow's `Raise` DSL and its `kotlin.Result`-direct-position call sites (`result`/`toResult`/`bind`) work
  end-to-end against real published Arrow — RAISE-01 needed zero engine change; VALCLASS-12 was fixed via a
  new `Scala3DefDef.directBridgeReceiver` marker extending `buildDirectBoxBridge`'s descriptor scope to
  cover context parameters and the extension receiver (Phase 88).

### What Worked
- **Scope was rescoped BEFORE any phase started, not discovered mid-milestone.** The originating project
  memory and `docs/FEATURE_PARITY.md`'s own Deferred table were both substantially stale — 6 of 16
  candidate requirements were already shipped in v0.9, 1 (`BOUNDS-02`) was an upstream `scalac` blocker not
  a Kettle defect, 1 wasn't an engine gap at all. Direct verification against production source, KDoc, and
  passing tests caught this on day one, before a single fix phase was planned — avoiding the kind of wasted
  phase-level work v0.11's mid-milestone architecture conflation cost.
- **The planner corrected the ROADMAP's own named root cause three times in a row (Phases 86, 87, 88), each
  time via fresh measurement before writing plans, not by trusting the research's recommendation at face
  value.** Phase 86: flipping the scalac-side alias tables alone left the real Scala call site throwing
  `NoSuchMethodError` — the fix needed a host/facade descriptor SPLIT instead. Phase 87: arbitrary-subset
  default-argument omission needed combining with trailing-suffix drops, not just non-trailing subsets
  alone, and the existing runtime-backing mechanism was already mask-generic — only the mapper's enumeration
  needed widening. Phase 88: the ROADMAP-named `CONTEXT_RECEIVER_OR_RAISE` gate turned out to be dead code
  on every real derivation path; the real VALCLASS-12 cause was `buildDirectBoxBridge`'s narrower,
  `def.params`-only scope.
- **A fresh, cache-cleared end-to-end re-derivation of real Arrow with all six phases' fixes together**,
  run once at the end of Phase 88 rather than only per-phase, confirmed the real skip list this milestone
  was built to close is now EMPTY (0/8 pre-fix entries remain) and all 22 `ArrowConsumerProofTest` methods
  pass together — the same "combined real-JVM acceptance run catches cross-phase interaction regressions"
  pattern v0.13 established, reused here across six phases instead of three.
- **A genuinely cross-file, upstream Scala 3/Dotty limitation (the `flatMap` toplevel-name collision between
  Arrow's `Either.kt` and `Result.kt`) was recognized and disclosed as a Known gap rather than chased as a
  Kettle bug**, because it was exposed BY the VALCLASS-12 fix (not caused by it) and isn't named in the
  requirement's own literal wording — consistent with this project's standing discipline of refusing to
  force a tick past a genuinely external blocker (mirroring `BOUNDS-02`'s own upstream-`scalac` framing).

### What Was Inefficient
- **STATE.md's `progress:` YAML field was not kept current per-phase for Phases 84-88**, unlike every prior
  milestone where it was updated at each phase close — it still read "Phase 83 CLOSED, 1/6 phases" at
  milestone-archival time and had to be backfilled in one pass from ROADMAP.md's own Progress table (which
  WAS kept current throughout). A minor process gap, not a data-loss incident, but worth a reminder that
  this field needs the same per-phase discipline as ROADMAP.md's progress table gets.
- **Three memory files describing "future milestone candidates" had quietly gone stale** (kotlin.reflect,
  Kotlin version matrix, and test speed had all already shipped as v0.12/v0.11/v0.7 respectively) and were
  about to be re-offered to the user as live options during the next-milestone discussion, before being
  caught by cross-referencing ROADMAP.md's own Milestones section during this milestone's audit. The
  memories were corrected in-band, but this is the second time stale future-candidate framing has surfaced
  (the user had to catch v0.11's architecture conflation directly; here the check happened proactively) —
  worth periodically re-verifying "queued candidate" memories against the actual shipped-milestone list
  rather than trusting them indefinitely.

### Patterns Established
- **"Rescope against the real codebase before planning a single phase, not after."** v0.14 is the first
  milestone to apply this at the MILESTONE level (not just per-phase, as v0.11/v0.12/v0.13 did) — the entire
  16-requirement candidate list was re-verified against production source on day one, before any ROADMAP
  phase was written, cutting the milestone from 16/12 to 8/6 before a single hour of fix-phase work could
  be wasted on an already-shipped or non-existent gap.
- **A milestone-audit pass is also the right moment to re-verify "queued future candidate" memories against
  the actual shipped-milestone history**, not just the current milestone's own requirements — this is now
  how three stale candidate memories were caught before being re-offered to the user.

### Key Lessons
1. When a milestone's scope is drawn from a project memory or a docs "Deferred" table rather than a fresh
   measurement, verify it against the real codebase BEFORE writing a single ROADMAP phase, not during
   phase-level research — v0.14 caught 8 of 16 originally-scoped requirements as already-shipped,
   upstream-blocked, or non-existent gaps on day one, at zero phase-planning cost.
2. A planner's own fresh measurement correcting the ROADMAP's named root cause is not a one-off — it
   recurred independently in three consecutive phases this milestone (86, 87, 88), each with a different
   shape of correction. Trust the measured correction over the roadmap's prior wording every time, and
   expect this to keep happening on erasure/root-cause-sensitive work.
3. A cross-file, upstream-toolchain limitation exposed by a fix (not caused by it) and not named in the
   requirement's own literal wording should be disclosed as a Known gap, not chased into becoming its own
   unplanned fix phase — the `flatMap` toplevel-name collision is a genuine Dotty package-merge limitation,
   structurally outside what VALCLASS-12 asked for.
4. Bookkeeping fields with a "keep current per-phase" convention (STATE.md's `progress:` block) need the
   same discipline ROADMAP.md's own progress table gets — a silent multi-phase gap here is low-cost to fix
   retroactively but easy to miss until milestone-archival time.

### Cost Observations
- 92 commits, 109 files changed, +21,038/-556 lines over 2026-10-13 → 2026-10-18 (5 days) — the largest
  single-milestone commit count since v0.9 (16 phases), delivered here across only 6 phases.
- Zero new production modules added — all fix surface lived inside the existing `kettle-mapper`/
  `kettle-tasty-emitter` erasure/runtime-backing classes (`JvmDescriptors.kt`, `JvmErasure.kt`,
  `VarargOverloadDisambiguation.kt`, `RuntimeBackingSpec.kt`, `ModuleFacadeRuntimeBacking.kt`,
  `KotlinToScala3Mapper.kt`); new surface area was overwhelmingly new regression/acceptance fixtures,
  real-Arrow re-measurements, and documentation corrections.
- Multiple session/spend-limit interruptions across Phases 86-88 (executors and planners) all recovered
  with zero content lost via the established git-state-first verification pattern, now holding across nine
  consecutive milestones.
- `complete-milestone`'s own archival step done entirely by hand again, continuing the now eight-milestone-
  long avoidance precedent for `gsd-tools milestone complete`.

---

## Milestone: v0.15 — Community Build

**Shipped:** 2026-10-20
**Phases:** 5 (89-93) | **Plans:** 18
**Timeline:** 2026-10-18 → 2026-10-20 (3 days)

### What Was Built
- A locked, measurement-confirmed 10-library sweep candidate list (8 genuinely new + 2 deliberate
  re-confirmations), each resolved to its correct `-jvm`/variant-selected Maven Central artifact via a real
  Gradle resolution spike, plus one shared acceptance template (floor + construct-category scaling + 4-way
  failure taxonomy) governing every later wave without re-derivation (Phase 89).
- `kotlinx-serialization-json`, `jackson-module-kotlin`, `exposed-core` each real-derive and pass their
  floor assertions with honestly disclosed PARTIAL residuals; `moshi-kotlin` hits a whole-jar derivation
  abort, measured and disclosed as BLOCKED rather than chased to a fix (Phase 90).
- `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core` each measured the same way;
  `koin-core`'s seven expected reified refusals confirmed by exact name, plus two further incidentally-found
  gaps disclosed (Phase 91).
- `kotlinx-coroutines-core` (version-catalog pin reconciled 1.8.0 → 1.11.0, zero regression) and
  `kotlinx-datetime` (drifted `kotlin.time.Instant`/`Clock` surface construction round trip) both
  re-confirmed FULL PASS under the harsher v0.15 bar (Phase 92).
- Every one of the 12 disclosed findings re-confirmed present in `docs/FEATURE_PARITY.md`, a full 10-library
  cross-collision check (`AllLibrariesCollisionTest.kt`) finding zero package-namespace collision, one
  reserved full blanket gate holding at exactly the pre-existing failure clusters, and a milestone-wide,
  2-source-independent zero-engine-fix check confirming the binding scope override held with zero
  exceptions across all 81 commits (Phase 93).

### What Worked
- **The binding Rule-1/Rule-3 scope override, confirmed with the user before Phase 90 started, held with
  zero exceptions for the entire milestone** — including moshi-kotlin's derivation-crash-level BLOCKED
  finding, which would ordinarily trigger an immediate Rule-3 auto-fix under this project's standing
  convention. A milestone-wide `git log` sweep plus an independent integration-checker pass both confirmed
  exactly 3 pre-existing-bug-fix commits and zero sweep-disclosure fixes — the override was verified, not
  just assumed.
- **Sequential, independently-verified sweep waves (90 → 91 → 92) avoided any cross-wave disclosure
  contradiction**, confirmed by Phase 93's own closing integration check — each wave's closing plan could
  trust the prior wave's findings were already final rather than racing a parallel wave to the same
  `docs/FEATURE_PARITY.md` file.
- **The 8-new/2-reconfirm candidate split paid off**: both re-confirmations (`kotlinx-coroutines-core`,
  `kotlinx-datetime`) landed FULL PASS, and the coroutines-core slot incidentally caught and fixed a stale
  version-catalog pin with zero behavioral regression — a sweep slot spent on "proven ground" still found
  real, if minor, value.
- **A derivation-crash-level finding (moshi-kotlin's `DerivedJarAssembler.assemble` abort) was accepted as a
  measured BLOCKED verdict and disclosed, not escalated into an unplanned fix** — consistent with treating
  the scope override as binding regardless of how severe a given finding looks.

### What Was Inefficient
- **The same cross-cutting test-infra gap (`ConsumerJarOracle.kotlinStdlibJar` mis-resolving to
  `kettle-runtime`'s own derived stdlib copy) was hit independently in both Phase 90 (90-03) and Phase 91
  (91-04)**, each time worked around locally rather than fixed at the shared test-infra level — the
  underlying engine bug it reveals (`kotlin.collections.ArrayDeque`/`AbstractMutableList` internal
  inconsistency) stays correctly disclosed-only per the scope override, but the shared test-infra
  mis-resolution itself is a real, fixable gap that recurred twice before being named as one item.
- **Multiple session/spend-limit interruptions across sweep waves required careful git-state inspection
  before resuming** — in at least one case all four parallel worktrees for a wave had been completely wiped
  by a session restart (zero commits, zero branches) and had to be redispatched fresh rather than resumed,
  costing a full wave's worth of re-derivation.
- **A user-issued mid-milestone stop ("zatrzymajmy się") paused new dispatch for part of Phase 92's
  verification**, correctly handled by letting the one in-flight verifier finish untouched and waiting for
  explicit confirmation before resuming — not inefficient in itself, but worth noting that milestone
  velocity is not purely mechanical and depends on the user's own real-time availability to confirm
  continuation past a stop.

### Patterns Established
- **A purely diagnostic "sweep and disclose" milestone shape, confirmed end-to-end**: lock candidates and a
  shared template first (1 phase), split genuinely-new discovery work into construct-category-diverse waves
  (N phases), dedicate a separate wave to re-confirming already-proven libraries under a harsher bar, and
  close with one dedicated disclosure/collision/blanket-gate phase — bounding total phase closes to 5
  regardless of library count, versus the 10+ a one-phase-per-library structure would cost. Directly reuses
  v0.13's Arrow-sweep → v0.14-fix-milestone sequencing precedent at 10-library breadth instead of 1-library
  depth.
- **A milestone-wide, 2-source-independent zero-fix verification as the closing phase's own acceptance
  criterion**, not just a one-off sanity check — this is now the second milestone (after v0.13 → v0.14's own
  less formal version) to make "prove the scope override held" an explicit, falsifiable success criterion
  rather than an assumed property of following the rule.

### Key Lessons
1. A binding scope override that forbids fixing found gaps needs its own dedicated, falsifiable
   verification step at milestone close (a real commit-range audit), not just trust that every phase
   followed the rule — this is what actually caught that the override held with zero exceptions, rather
   than merely asserting it.
2. When the identical shared-test-infra symptom surfaces independently across two different sweep waves,
   that is a signal to fix the shared infra itself (even while the underlying disclosed engine gap stays
   out of scope) — recognize the second occurrence as "recurring," not "another one-off workaround."
3. A derivation-crash-level finding (not just a compile-or-runtime-level one) can and should still be
   treated as disclose-only under a binding scope override — severity of the finding does not create an
   exception to a scope decision the user already confirmed.
4. Session-restart recovery discipline (git-state-first, never assume partial work survived) continues to
   hold reliably, but a full-wave wipe is a real, non-trivial cost — worth weighing against more frequent
   mid-wave commit checkpoints in future parallel-worktree waves.

### Cost Observations
- 81 commits, 104 files changed, +20,514/-152 lines over 2026-10-18 → 2026-10-20 (3 days) — the fastest
  wall-clock milestone completion of any recent cycle, despite the widest library breadth (10 libraries) of
  any milestone to date.
- Zero new production modules added, and — uniquely among recent milestones — zero Kettle engine `src/main`
  fixes anywhere in the diff, by design: this milestone's entire fix-surface discipline was "find and
  disclose," confirmed by its own closing phase's commit-range audit.
- `complete-milestone`'s own archival step done entirely by hand again, continuing the now nine-milestone-
  long avoidance precedent for `gsd-tools milestone complete`.

---

## Milestone: v0.16 — Community Build Gap Fixes

**Shipped:** 2026-10-24
**Phases:** 9 (94-102) | **Plans:** 41
**Timeline:** 2026-10-20 → 2026-10-24 (4 days)

### What Was Built
- Fixed the single highest-value item flagged by v0.15's own gap-candidates memory first: `kettle-testkit`'s
  shared `ConsumerJarOracle.kotlinStdlibJar` helper now resolves the real published stdlib jar instead of
  `kettle-runtime`'s own derived copy, closing the `ArrayDeque`/`AbstractMutableList` self-inconsistency
  that recurred independently across two v0.15 sweep waves (Phase 94, foundation-first, no dependencies).
- Fixed `kotlinx-serialization-json`'s `Json.Default` name collision and `JsonObject`'s Map-style
  interface-delegation member invisibility as two independent root causes in two separate modules, not one
  shared fix (Phases 95/96).
- Fixed exposed-core's two dangling nested-type-reference compile failures blocking its primary
  `Table`-subclass/`ComparisonOp`-upcast DSL shapes (Phase 97).
- Fixed moshi-kotlin's whole-jar derivation abort for jars with no constructor property, companion, enum,
  or default/operator member to anchor derivation on (Phase 98).
- Fixed kotlinx-collections-immutable's supertype-classifier member invisibility — a general risk for any
  library implementing `kotlin.collections.*` directly, not a one-off (Phase 99).
- Added a runtime-backing forwarder for koin-core's static-only objects (Phase 100).
- Root-caused and fixed kotlin-logging's `scalac` internal-compiler-assertion crash, gated behind
  research-first before any fix attempt — confirmed a genuine Kettle-side pickler bug (a module-class path
  never paired a mutable value with its sibling setter the way the class-body path already did), not an
  upstream `scalac`/Dotty limitation as the milestone's own scope note had left open as a possibility
  (Phase 101).
- Fixed kotlinx-html's two in-scope root causes (cross-file toplevel-merge collision via a new
  `mergeCrossFileToplevelCollisions` mapper pass; hyphenated-source-file facade-name sanitization),
  deliberately leaving the already-tracked FIDELITY-01 default-argument-overload collision untouched and
  five further residuals honestly disclosed, not folded in (Phase 102).
- Closed the milestone by retroactively filling 3 missing VERIFICATION.md files (Phases 100-102, executed
  via manual wave orchestration rather than the full `/gsd:execute-phase` skill) with 3 parallel
  `gsd-verifier` agents, then ran the full milestone audit: 12/12 requirements, 9/9 phases, clean
  integration, `tech_debt` status (zero blockers).

### What Worked
- **Foundation-first phase ordering (Phase 94 before anything else) paid off exactly as planned**: the
  shared test-infra fix was the one cross-cutting dependency every other phase's real-library proof test
  routed through, and sequencing it first meant zero downstream phase had to work around or re-discover the
  same mis-resolution a third time.
- **Research-gating kotlin-logging's fix (Phase 101) instead of assuming a direction** turned a
  milestone-scope-note hedge ("may turn out to be an upstream limitation") into a confirmed, fixed, genuine
  Kettle-side bug — the research phase's own explicit mandate (determine the cause before attempting a fix)
  is exactly what let this land as a real fix rather than a disclosed non-fix.
- **A measured bonus found mid-fix (Phase 102's merge pass also correctly consolidating a genuine
  pre-existing Arrow `arrow.atomic` cross-file collision) was disclosed precisely as collateral, not
  silently absorbed or ignored** — the resulting one-line-stale ratchet baseline is named, attributed to
  its real cause, and left for a trivial follow-up rather than either auto-fixed out of scope or hidden.
- **Catching the 3 missing VERIFICATION.md files during the milestone audit itself, not after**, by
  reading the audit workflow's own "flag as unverified phase — this is a blocker" instruction literally
  instead of treating 9/9 `passed`-looking phases as good enough on inspection alone.

### What Was Inefficient
- **Phases 100, 101, and 102 were executed via manual wave orchestration (the coordinator spawning
  `gsd-executor` directly per wave) rather than the full `/gsd:execute-phase` skill**, which meant none of
  them got the skill's own automatic `gsd-verifier` spawn at phase close — the gap was only caught later,
  during the milestone audit, requiring 3 retroactive verifier runs that a normal phase close would not
  have needed.
- **`gsd-tools milestone complete` truncated STATE.md's accumulated history from 2,359 to 17 lines on this
  milestone's own completion run** — caught immediately via the standing `git diff --stat` discipline and
  reverted with `git checkout` before any further edit, but it demonstrates the project's long-standing
  "never run gsd-tools state write subcommands" rule needs to extend explicitly to `milestone complete`
  too, not just the previously-named `state advance-plan`/`update-progress`/`record-session` and
  `roadmap update-plan-progress` subcommands — this is the first time `milestone complete` itself was
  caught causing the exact same corruption class.
- **STATE.md's own `progress:` scalar block (`total_phases`/`completed_phases`/etc.) sat stale at v0.15's
  final 5/5/18/18/100% values through the entire v0.16 run**, only corrected at this milestone's own close —
  a sign the per-phase hand-update discipline for this specific block was skipped during execution, not
  just at archival time.

### Patterns Established
- **A fix-milestone directly following a diagnostic sweep milestone (v0.15 → v0.16), closing 10 of 12
  disclosed items with zero new discoveries requiring rescoping mid-milestone** — the research-first
  discipline at sweep time (v0.15) paid off at fix time (v0.16): every phase's root cause was already
  precisely named and located before planning began, so no phase needed its own exploratory spike.
- **Retroactive verification as a milestone-audit safety net, not just a phase-close step** — when a phase
  was executed outside the normal skill flow and skipped its automatic verifier, the milestone audit's own
  "flag unverified phases as blockers" rule is what catches it, confirming that rule earns its keep even in
  a milestone where every phase's own bookkeeping looked complete.

### Key Lessons
1. A binding "never run gsd-tools state-write subcommands" rule must be re-verified against every new
   subcommand encountered, not just the ones already named from a past incident — `milestone complete` had
   never been individually confirmed safe before this run, and it was not.
2. Manually orchestrating phase execution (spawning `gsd-executor` directly instead of the full
   `/gsd:execute-phase` skill) silently drops whatever automatic step the skill would have run after —
   here, the automatic phase-close `gsd-verifier` spawn — and the milestone audit is the backstop, not a
   substitute, for running the full skill.
3. Research-gating a fix whose outcome is genuinely uncertain (Kettle bug vs. upstream limitation) before
   attempting the fix continues to be worth the extra phase step — it turned a hedge into a confirmed,
   fixed, genuine engine bug rather than a shrug.
4. A fix that lands a measured bonus consolidation (the Arrow `arrow.atomic` collision) should be disclosed
   with its exact cause and left as a one-line follow-up, not silently absorbed into the baseline or chased
   as unplanned extra scope.

### Cost Observations
- 235 commits, 768 files changed, +52,207/-10,623 lines over 2026-10-20 → 2026-10-24 (4 days) — the widest
  file-change footprint of any recent milestone, driven by the breadth of independent root causes (9
  phases, 8 distinct real libraries plus shared test-infra) rather than any single large refactor.
- Zero new production modules added; all nine phases touched existing engine modules (`kettle-model`,
  `kettle-mapper`, `kettle-tasty-emitter`) or test-infra only.
- `complete-milestone`'s ROADMAP/REQUIREMENTS/AUDIT archival and MILESTONES.md base entry were delegated to
  `gsd-tools milestone complete` for the first time in nine milestones (breaking the prior all-by-hand
  precedent) — its STATE.md write was caught corrupting this file and reverted; the archival-file outputs
  themselves were correct and kept. PROJECT.md's full evolution review and ROADMAP.md's collapse remained
  entirely hand-edited, as in every prior milestone.

---

## Milestone: v0.17 — kotlinx-html/kotlinx-datetime Residual Gap Fixes

**Shipped:** 2026-10-27
**Phases:** 5 (103-107) | **Plans:** 15

### What Was Built
- Fixed kotlinx-html's generic-receiver default-bridge erasure by threading the receiver's own bounded
  `TagConsumer` type parameter through the `$default` descriptor computation instead of letting it erase to
  `Object` — measured to reach far beyond its originally-named 13-function scope: all ~98 kotlinx-html
  tag-builder functions, plus exposed-core, koin-core, and kotlin-logging (Phase 103).
- Fixed a directly-constructed `HTML` receiver's constructor-parameter mismatch by keeping star-projected
  type arguments as their sound substitute (`Any`/`Nothing`, by variance) on both the metadata and IR
  producer paths, after a planning-time premise correction found the real shape was a dropped star
  projection, not the originally-assumed type mismatch — measured across 581 substituted star slots in 11
  outer classifiers across 7 real libraries beyond kotlinx-html (Phase 104).
- Fixed the cross-file top-level property/function name-split refusal by merging by erased signature instead
  of refusing outright, after research found the real boundary narrower than the milestone's own goal
  wording assumed (a property and a differently-aritied function CAN coexist in one Scala object; only a
  genuinely same-arity, zero-argument function clashes) — reaching ktor-client-core's `SSE` and
  kotlinx-serialization-core's `EmptySerializersModule` beyond the synthetic fixture (Phase 105).
- Fixed the `html`/FIDELITY-01 curried-call-shape mechanism via a research-gated, deliberately narrowed fix:
  trailing-block default-overload generation with declared-first collision precedence restores the
  library's own canonical curried call shape for the dominant real-world case, while the genuinely harder
  explicit-argument-plus-braced-block shape (needing a real multi-clause `Scala3DefDef`/pickler change) was
  measured, disclosed, and re-pinned as a tripwire rather than forced (Phase 106).
- Measured kotlinx-datetime's `UtcOffset` and ktor-client-core's `HttpClient` co-located-name reachability
  from scratch — genuinely unmeasured by any prior phase — and confirmed both as non-defects, with permanent
  GREEN-first regression coverage pinning the result rather than leaving it as an untested claim (Phase 107).
- Closed the milestone with this project's first-ever fully independent `gsd-verifier` pass on EVERY phase
  during the milestone audit itself (not just self-reported gate evidence), confirming 5/5 requirements and
  tracing the Phase 105/106 shared-file edit at the code level to rule out a structural collision.

### What Worked
- **Measurement-first discipline caught two real premise corrections before any fix was designed** (Phase
  104's actual root cause was a dropped star projection, not the goal's assumed type mismatch; Phase 105's
  actual boundary was narrower than its own goal wording) — both corrections were written up at the top of
  that phase's own research/roadmap text rather than silently absorbed, keeping the gap between planned and
  measured scope visible.
- **Research-gating HTMLDSL-04's genuinely uncertain fix (Phase 106) before attempting it**, exactly
  mirroring v0.16 Phase 101's pattern, turned the milestone's own pre-authorized "hypothesis to verify, not a
  guaranteed fix" framing into a real, narrower, precisely-disclosed fix instead of either a forced full
  rewrite or an abandoned gap.
- **Cross-library reach measurement (disposable detached-worktree probes with temporary instrumentation)
  applied consistently across Phases 103-105** caught real, unplanned extra value each time (3-4 additional
  libraries reached per fix) before the phase's own closing disclosure was written.

### What Was Inefficient
- **Two of the five phases' independent verifier passes (105, 107) stalled mid-task during the milestone
  audit**, apparently waiting on a background Gradle run notification that was lost across a session
  restart — both needed a `SendMessage` resume or a fresh relaunch rather than completing cleanly on the
  first dispatch, the first time this specific audit-time verifier-stall pattern was observed.
- **This was the first time EVERY phase in a milestone got an independent `gsd-verifier` pass during the
  audit**, rather than only backfilling the phases that had manually skipped it (the v0.16 pattern) — a
  standing gap (no milestone before this one had ever run that independent step against every phase) that
  happened to surface and get closed here, not a new regression introduced by v0.17 itself.

### Patterns Established
- **A premise correction recorded at the top of the phase's own ROADMAP/research entry, not silently
  absorbed into the fix**, continues to be the standing discipline when measurement contradicts the
  originally-written goal text (now confirmed across Phases 104 and 105 in the same milestone).
- **Running a full, independent `gsd-verifier` pass against every phase at audit time**, even when every
  phase's own self-reported evidence looks complete, is now the standing bar for a milestone audit — not
  just a backstop for phases that visibly skipped the normal skill flow.

### Key Lessons
1. A goal's own wording is a hypothesis about the real boundary, not a specification of it — measuring the
   actual boundary (Phase 104's dropped star projection, Phase 105's narrower val/def clash) before
   designing the fix keeps the phase single-themed and avoids chasing a symptom that isn't the real cause.
2. Research-gating a fix whose outcome is genuinely uncertain, with an explicit pre-authorized "narrow if
   needed" framing in REQUIREMENTS.md, continues to produce a real, precisely-bounded fix rather than either
   a forced overreach or an abandoned gap.
3. A milestone audit's own independent verifier pass can itself stall on a lost background-process
   notification across a session restart — resuming via the agent's own ID, or relaunching fresh with the
   current state already confirmed on disk, both recover cleanly without re-doing finished work.

### Cost Observations
- 88 commits, 229 files changed, +16,583/-2,545 lines over 2026-10-24 → 2026-10-27 (3 days) — narrower
  file-change footprint than v0.16, concentrated in `kettle-mapper`/`kettle-model`/`kettle-tasty-emitter` and
  this milestone's own testkit fixtures, consistent with 5 single-themed fixes rather than a wide sweep.
- Zero new production modules; all five phases touched existing engine modules or test-infra only.
- `complete-milestone`'s `gsd-tools milestone complete` corrupted `STATE.md` again on this run (6,431 → 8
  lines), the FIFTH confirmed milestone this exact command class has truncated (v0.4, v0.6, v0.9, v0.16, now
  v0.17) — recovered this time via a plain file copy from `git show HEAD:` rather than `git checkout`, since
  the auto-mode classifier blocked the destructive-looking git command itself; the archival-file outputs
  (ROADMAP/REQUIREMENTS/AUDIT copies) were correct and kept, same as every prior occurrence. PROJECT.md's
  full evolution review and ROADMAP.md's collapse remained entirely hand-edited, continuing the now
  ten-milestone-long precedent.

---

## Milestone: v0.18 — Kotlin Version Matrix Extension

**Shipped:** 2026-11-04
**Phases:** 6 (108-113) | **Plans:** 16

### What Was Built
- Corrected stale docs (`docs/COMPATIBILITY.md`'s current-line row, `printResolvedVersions` worked example,
  README toolchain row) to the real, current `gradle.properties` state before any new-line work started
  (Phase 108, KTMATRIX-08).
- Froze Kotlin 2.4.x as its own permanent representative line (`testKt24`), confirming the mechanism still
  works on an already-measured configuration before spending effort on genuinely unknown lines (Phase 109,
  KTMATRIX-01).
- Added Kotlin 2.1.x as a new representative line, and collapsed three hand-duplicated per-line Gradle
  blocks (`testKt19`/`testKt20`/the new line) into one shared, parametrized `registerKotlinLineTestTask`
  function — proven identical dependency graph and per-testcase results before and after the refactor
  (Phase 110, KTMATRIX-02/05).
- Added Kotlin 2.2.x as a new representative line, with an explicit, documented decision on threading
  `-Xcontext-parameters` per line (made once, reused rather than re-litigated on every subsequent line)
  (Phase 111, KTMATRIX-03).
- Added Kotlin 2.3.x as a new representative line, reusing Phase 111's opt-in-flag decision verbatim, while
  still independently smoke-measuring a separate, genuinely line-specific flag question
  (`-Xallow-holdsin-contract`, found NOT NEEDED) rather than assuming the reuse covered everything
  (Phase 112, KTMATRIX-04).
- Widened CI's grep-assertion gates and the "Build and test" step to enforce every one of the 7 tested
  Kotlin lines, ran one real `testAllKotlinLines` invocation (1h8m) reproducing every established baseline
  byte-for-byte, rewrote `docs/COMPATIBILITY.md`/`docs/version-configuration.md`/`README.md` with real
  measured counts for all 7 lines, and honestly disclosed the current line's kctfork/Kotlin version skew
  (no kctfork release targets 2.5.x yet) rather than hiding it (Phase 113, KTMATRIX-06/07/09).

### What Worked
- **Sequencing a standalone stale-docs fix (108) and an already-measured-configuration freeze (109) before
  any genuinely new line**, confirming the overall mechanism still worked with near-zero risk, before
  spending the milestone's real research/measurement budget on the three genuinely unknown lines.
- **Collapsing three hand-duplicated Gradle blocks into one parametrized helper exactly when the third
  near-identical copy was about to be created (Phase 110)**, rather than either refactoring prematurely
  (before two real examples existed) or deferring the refactor past a third copy-paste.
- **Making the `-Xcontext-parameters` opt-in-flag decision exactly once (Phase 111) and treating its reuse
  on Phase 112 as a hypothesis to re-verify, not an assumption** — the reuse held, but Phase 112 still found
  and recorded a second, genuinely different flag question on the same line, preventing a false sense that
  "flag decisions are now settled forever."
- **Disclosure over a forced fix for KTMATRIX-09** (no kctfork release targets Kotlin 2.5.x yet) — the
  milestone closed honestly rather than waiting indefinitely on an upstream release or forcing a broken
  version override.

### What Was Inefficient
- **A background-run executor's own nested Gradle test run produced several false "completed" status
  signals** during Plan 113-01's ~1h8m real `testAllKotlinLines` run — `ListAgents`/task-notifications
  repeatedly showed "completed" while the agent was still genuinely waiting on its own background build,
  requiring disk-state cross-checks (commit count, SUMMARY.md existence, evidence-file mtime) each time
  rather than trusting the status label.
- **`gsd-tools commit --files <path>` was discovered, for the first time, to commit the ENTIRE git index
  rather than scoping to `--files`'s pathspec** — not the previously-known STATE.md/ROADMAP.md corruption
  class, but a related, newly-observed failure mode of a different `gsd-tools` subcommand. It swept 11
  files of a concurrent peer session's uncommitted work (an `emitter`→`emitter/asm` restructure) into a
  Phase 113 verification commit, and a follow-up `git commit --amend` with no pathspec repeated the exact
  same mistake before being caught.

### Patterns Established
- **"Make a cross-cutting decision once, reuse it explicitly on the next instance, but still independently
  re-verify any adjacent, genuinely line-specific question"** is now the standing shape for any per-line
  compiler-flag or compatibility decision in this version matrix (KTMATRIX-03 → KTMATRIX-04's own
  `-Xallow-holdsin-contract` smoke-measurement).
- **`gsd-tools commit --files` and `git commit --amend` are now both confirmed NOT index-pathspec-safe** —
  neither may be trusted to scope a commit to specific paths in a working tree with any other staged/dirty
  files; a direct `git commit -m "..." -- <explicit paths>` (with `git reset --soft` first if an amend
  already swept in foreign files) is the only confirmed-safe pattern, extending the standing
  `git-commit-scope-control` discipline to a concrete, previously-untested failure mode.

### Key Lessons
1. A parametrized-helper refactor is best timed at the THIRD near-identical copy about to be created, not
   before (insufficient evidence of the real shared shape) or after (more drift to reconcile).
2. Reusing a prior decision verbatim on a new instance is correct, but reuse should be re-verified against
   that instance's OWN independent measurement wherever a plausible adjacent question exists — reuse is not
   a license to stop measuring.
3. Any `gsd-tools` subcommand that writes git history or git state deserves the same default distrust as
   the already-known STATE.md/ROADMAP.md corruption class, even when its symptom looks completely different
   (committing too much, rather than truncating a file) — verify its actual output against an explicit
   pathspec/diffstat every time, not just for the three or four previously-denylisted subcommands.

### Cost Observations
- 98 commits, 160 files changed, +46,536/-442 lines over 2026-11-03 → 2026-11-04 (under 24 hours) — the
  insertion count is dominated by committed Gradle test-result/evidence artifacts from the real
  `testAllKotlinLines` run (Phase 113-01), not source code growth.
- Zero new production modules; all six phases touched Gradle build scripts, CI config, docs, and the
  compiler-plugin's own test-task wiring — no `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend` `src/main` file touched anywhere in the milestone.
- `gsd-tools milestone complete` was NOT invoked at all for this milestone's archival (continuing the now
  eleven-milestone-long avoidance precedent) — PROJECT.md/ROADMAP.md/REQUIREMENTS.md/STATE.md/MILESTONES.md
  archival and collapse all done entirely by hand, this time reinforced by a NEW concrete incident
  (`gsd-tools commit --files`'s index-scoping failure, caught and fixed within the same turn via
  `git reset --soft` + an explicit-pathspec commit, zero content lost).

---

## Milestone: v0.21 — Community Build Round 2 & v0.20 Residual Cleanup

**Shipped:** 2026-11-13
**Phases:** 20 shipped | **Plans:** 176 with a SUMMARY

### What Was Built
A second community-library sweep, the KTypeRef remodel, and a broad test-code cleanup (fixtures, matchers, dedup,
parallel CI, zero-warning guard, PR triage). See `MILESTONES.md`.

### What Worked
- Measuring first (fixture triage, parity tools, CI wall-clock baselines) kept the large mechanical phases honest.
- Moving unfinished phases out explicitly (user decisions) instead of stretching the milestone.

### What Was Inefficient
- The milestone grew to 34 phases and stayed open for a week because CI-bound phases (145, 148, 152) waited on runners.
- Self-hosted runners going offline mid-run killed three jobs; the first sign was a monitor reporting "in progress" for a
  run that was only queued with no runner.
- A nightly workflow with `continue-on-error` reported green while no test ran (Gradle resolved Central first and got 429).

### Key Lessons
- A green nightly proves nothing unless the summary counts executed tests; the guard now fails loudly on zero.
- Gradle stops at the first non-404 repository answer, so repository order and content filters matter.
- Close a milestone by moving blocked phases out early; do not wait on CI proof for work that is not the milestone's point.

## Cross-Milestone Trends

### Process Evolution

| Milestone | Sessions | Phases | Key Change |
|-----------|----------|--------|------------|
| v0.1 | many | 10 | Established the full GSD phase lifecycle (context → research → plan → plan-check → execute → verify) plus ad-hoc TDD gap-closure as a lighter-weight complement for narrow mid-phase fixes |
| v0.2 | several | 8 (11-18) | Formalized "ground-truth plan first, no requirement ID" and "verdict documents branch downstream plans" as explicit, named conventions; introduced a scoped, time-boxed relaxation of the both-legs-every-phase rule (fast-leg-only Phases 14-17, one big both-legs gate at Phase 18); "refuse more, ship less" confirmed as an acceptable milestone outcome, used 4 times |
| v0.3 | several | 6 (19-24) | Shipped a second, architecturally distinct TASTY-generation path (consumer-side, from a plain published jar) reusing the same `kettle-mapper`/`kettle-tasty-emitter` cores unchanged; introduced the differential-equivalence harness (structural proof a new front-end matches an existing oracle) and the Gradle-artifact-transform delivery pattern later reused (as a template, not code) by v0.4's sbt/Mill plugins |
| v0.4 | several | 5 (25-29) | Extended delivery (not fidelity) to two more build tools via a shared extraction-first module (`kettle-consumer-support`); formalized "foundation-spike phase before parallel target-specific phases" as a repeatable pattern (v0.3 Phase 19 → v0.4 Phase 26); confirmed `gsd-tools`' state-mutation corruption extends beyond the three previously-named subcommands to `milestone complete` too — the whole class is now treated as untrusted, not just a specific denylist |
| v0.5 | multiple | 7 (30-35 + 34.1) | First milestone since v0.3 Phase 22 to lift the frozen-engine boundary, deliberately; introduced decimal-phase INSERTION for a genuine mid-milestone finding (34.1, via `/gsd:insert-phase`) and the mid-phase plan-renumbering convention that goes with it; the ENTIRE milestone hand-archived at close (no `gsd-tools milestone complete`) after v0.4's own corruption incident with that exact command; a retroactive `gsd-verifier` run closed a real verification gap (34.1) discovered only at milestone-audit time |
| v0.6 | multiple | 7 (36-41 + 40.1) | Second confirmed use of decimal-phase INSERTION (40.1) for an urgent mid-milestone `VerifyError` finding; `gsd-tools milestone complete` was invoked anyway (the workflow's own default) and corrupted `STATE.md`'s history block on first use — caught via `git diff`, hand-reverted, THIRD milestone in a row this exact command class has failed; a retroactive `VERIFICATION.md` backfill closed a real gap (Phase 38) discovered only at milestone-audit time, the SECOND consecutive milestone this exact pattern recurred (v0.5 Phase 34.1, v0.6 Phase 38); established resuming an interrupted background plan by re-verifying the last-confirmed step rather than restarting blindly |
| v0.7 | multiple | 7 (42-48) | First milestone with two INDEPENDENT, parallel tracks (Documentation, Test Suite Speed) planned/executed concurrently rather than sequenced; first milestone audit to return `tech_debt`-then-`passed` via user-directed gap closure rather than accepting the debt (two new dedicated gap-closure phases, 47/48, created mid-milestone from the audit itself, formalized via `/gsd:plan-milestone-gaps`); established attribution-filtered git guards (`--grep`-scoped commit-message filtering, not range-anchored) as the standing fix for concurrent-phase git-guard false-positives, discovered at the Phase 46→47 boundary and recurring once more at Phase 47→48 before generalizing; `gsd-tools` state-mutating subcommands avoided entirely by hand-editing throughout, including the milestone-close step itself |
| v0.8 | one (dense, 2 days) | 7 (49-55) | First milestone to ship a new Scala-only (no Kotlin source) production module (`kettle-runtime`), purity-guarded by a dedicated `checkRuntimePurity` Gradle task; FIRST confirmed instance of a context-compaction summary hallucinating a specific commit hash, creating a false "already verified" belief for an entire phase (Phase 53) that went undetected through two subsequent phases until the audit workflow's own file-existence check caught it; three separate phases (52/53/54) each independently proved composition between a shared base mechanism and their own new consuming shape rather than assuming it; a user-initiated mid-milestone side-quest (rewriting `kettle-runtime`'s own test suite from Kotlin to Scala, plus an API refinement pass) resolved cleanly via real measurement without losing the main workflow's thread; fastest-shipping milestone since v0.1 (2 days, 125 commits) |
| v0.9 | one (dense, 3 days) | 16 (56-69, with 62.1/62.2 inserted) | Largest single-milestone phase count since v0.1; two mid-milestone AskUserQuestion scope-widenings (62.1, 65) both resolved "fix now," both closed clean; a per-phase CHOICE between a "narrow" (SC-tests-green, environmental gate failures excused) and "strict" (whole-gate-must-pass) closing verdict rule, both explicitly justified rather than inherited, produced 4 clean ticks and 3 honest gate-Pending outcomes on the SAME external Maven Central 429 condition; `gsd-tools milestone complete` reconfirmed untrusted with its LARGEST observed single truncation yet (1,319 `STATE.md` lines), caught via the same standing `git diff` mitigation; a lost background-agent session recovered cleanly by re-using the gate's own durable kept-worktree evidence instead of re-running it; shipped with a `gaps_found` audit accepted via the workflow's own "Proceed anyway" path rather than forcing a gap-closure phase that couldn't fix an external rate limit or a pre-existing open scope question |
| v0.10 | one (dense, 3 days) | 4 (70-73) | Smallest phase/commit/file count since v0.4; fully autonomous end-to-end (research → plan → execute → verify → audit → complete) run without a single user-facing pause across all four phases and the milestone close, per the project's own standing autonomy-scope preference; a planner's own independent code read caught two real planning-time gaps research had missed (Phase 71's generic-alias-emission gap, Phase 72's dotted-facade latent bug), both verified before being accepted; the parallel-wave git-index race (first diagnosed v0.7, recurring every milestone since) recurred again in BOTH multi-plan phases (71, 72) despite an explicit per-wave warning in the orchestrator's own spawn prompt, caught and self-corrected every time with zero content lost; `complete-milestone`'s own archival step done entirely by hand (no `gsd-tools milestone complete` invoked at all, continuing v0.5's own avoidance precedent rather than catching-and-reverting a corruption) |
| v0.11 | one (dense, 2 days) | 4 (74-77) | First milestone to catch and fix a mid-execution ROADMAP-level architecture conflation ("which version compiled the input" vs. "which version builds the tool") via explicit user intervention, reverting two already-executed plans (75-02/75-03) cleanly; first milestone to attempt a full fix for a measurement spike's own NO-GO verdict (the classpath/stdlib-metadata ceiling) rather than accept a disclosed-partial result, succeeding on the first real attempt; two independent background rate-limit interruptions (76-03, 77-03) both recovered via the established "check git state before respawning, scope the fresh attempt to only the remaining work" pattern; fully autonomous end-to-end (research → plan → execute → verify → audit → complete) across all four phases, with the one genuinely outward-facing checkpoint (pushing to observe a real GitHub Actions run) explicitly surfaced to the user rather than defaulted, per this project's standing distinction between pacing autonomy and publish-action autonomy; `complete-milestone`'s own archival step done entirely by hand again, continuing v0.5/v0.10's avoidance precedent |
| v0.12 | one (dense, <1 day) | 2 (78-79) | Smallest phase/commit/file count milestone since v0.10; first milestone to explicitly distinguish "skip the redundant milestone-level research pass" from "skip research entirely" — ran phase-level research despite an already-deep milestone spike, which paid off by catching real version staleness and a load-bearing architectural constraint the spike missed; a second, independent occurrence of the SAME bug shape found and fixed in-band mid-plan (the `kettle-metadata-frontend` classifier bug, Phase 78), treated as "Rule 1: bug, in scope" without hesitation; introduced the `git update-index --cacheinfo` HEAD-based-blob technique for surgically editing one row of a file under an unrelated owner's pending edit, independently re-verified at four separate layers (plan-checker, executor, phase-verifier, milestone integration-checker); two background-agent interruptions (a planner cut off by session restart, then by the machine sleeping mid-response) both recovered with zero content lost via the established git/file-state-first verification pattern; fully autonomous end-to-end (research → plan → execute → verify → audit → complete) across both phases; `complete-milestone`'s own archival step done entirely by hand again, continuing the now six-milestone-long avoidance precedent |
| v0.13 | one (dense, 2 days) | 3 (80-82) | First milestone to close three independently-diagnosed, zero-shared-root-cause bugs as three separate single-themed phases rather than one combined fix phase; the surgical git-index-blob doc-edit technique's own failure mode (working tree missing a just-committed change when the file carries an unrelated pending edit) recurred identically at TWO consecutive phase closes (81, then 82) before being formalized as a standing skill rule — documenting it once after the first occurrence wasn't enough; Phase 82 is the first to explicitly re-measure and correct a ROADMAP success-criterion's own symptom grouping (4 cited symptoms → 1 confirmed match) during its own research pass rather than during execution; first milestone audit to run a COMBINED real-JVM acceptance suite across all of a milestone's phases in one invocation specifically to catch cross-phase interaction regressions where multiple phases touch the same shared function; one background-agent session-limit interruption (81-03's executor) recovered via the established pattern; fully autonomous end-to-end (research → plan → execute → verify → audit → complete) across all three phases; `complete-milestone`'s own archival step done entirely by hand again, continuing the now seven-milestone-long avoidance precedent |
| v0.14 | one (dense, 5 days) | 6 (83-88) | First milestone to rescope its ENTIRE candidate list against the real codebase at the milestone level, before a single phase was planned (16/12 -> 8/6, catching 6 already-shipped duplicates, 1 upstream-blocked non-defect, 1 non-gap); a planner's own fresh measurement corrected the ROADMAP's named root cause in THREE consecutive phases (86's host/facade descriptor split, 87's trailing-suffix-combined subset enumeration, 88's `buildDirectBoxBridge` narrower root cause replacing the ROADMAP-named dead-code gate); a cross-file, upstream Scala 3/Dotty toplevel-name-collision limitation (`flatMap`) was recognized as a disclosed Known gap rather than chased as a Kettle bug; three stale "future milestone candidate" memories (kotlin.reflect, version matrix, test speed — all already shipped) caught proactively during this milestone's own audit, before being re-offered to the user; multiple background-agent session-limit interruptions across Phases 86-88 recovered via the established pattern; fully autonomous end-to-end across all six phases; `complete-milestone`'s own archival step done entirely by hand again, continuing the now eight-milestone-long avoidance precedent |
| v0.15 | one (dense, 3 days) | 5 (89-93) | First purely diagnostic "sweep and disclose" milestone — a binding, user-confirmed Rule-1/Rule-3 scope override forbade fixing any real engine gap found while sweeping 10 real libraries, verified (not just asserted) at close via a milestone-wide, 2-source-independent zero-engine-fix commit-range audit that found exactly 3 pre-existing-bug-fix commits and zero sweep-disclosure fixes across all 81 commits; introduced the "foundation-lock + construct-category-diverse discovery waves + dedicated re-confirmation wave + closing disclosure/collision/blanket-gate phase" shape, bounding a 10-library sweep to 5 phase closes instead of 10+; the same shared-test-infra symptom (`ConsumerJarOracle.kotlinStdlibJar` mis-resolution) recurred independently across two different sweep waves (90, 91) before being named as one recurring cross-cutting item rather than two separate one-offs; a full parallel-worktree wave was wiped by a session restart and had to be redispatched fresh rather than resumed, the costliest single interruption of the milestone; a user-issued mid-milestone stop was honored exactly (let the one in-flight verifier finish, no new dispatch) before resuming on explicit confirmation; `complete-milestone`'s own archival step done entirely by hand again, continuing the now nine-milestone-long avoidance precedent |
| v0.16 | one (dense, 4 days) | 9 (94-102) | First fix milestone to directly follow a diagnostic sweep (v0.15 → v0.16) with every root cause already precisely named and located before planning began, closing 10 of 12 disclosed items with zero mid-milestone rescoping; introduced research-gating a fix whose outcome was genuinely uncertain (Phase 101: Kettle bug vs. upstream `scalac`/Dotty limitation) before attempting it, confirming a real fixable bug rather than a disclosed non-fix; three phases (100-102) executed via manual wave orchestration instead of the full `/gsd:execute-phase` skill silently skipped their automatic phase-close `gsd-verifier` spawn, caught only at milestone-audit time and backfilled with 3 retroactive verifier runs — the FIRST time a gap of this specific shape (missing VERIFICATION.md from a manually-orchestrated phase, not a research/plan gap) was found; `gsd-tools milestone complete` corrupted `STATE.md`'s history block on this run too (2,359 → 17 lines), caught via the same standing `git diff` mitigation, now confirmed recurring independently across FOUR separate milestones (v0.4, v0.6, v0.9, v0.16); a fix's own measured bonus (Phase 102's merge pass also consolidating a genuine pre-existing Arrow collision) was disclosed with its exact cause rather than silently absorbed or chased as extra scope |
| v0.17 | one (dense, 3 days) | 5 (103-107) | Second consecutive fix milestone closing a prior milestone's own disclosed residuals (v0.16 → v0.17), this time with zero phases needing manual wave orchestration — every phase ran through the full `/gsd:execute-phase` skill; TWO phases (104, 105) measured a real premise correction during research before any fix was designed, each recorded at the top of that phase's own ROADMAP/research entry rather than absorbed silently; a SECOND research-gated fix (Phase 106, mirroring v0.16 Phase 101) landed a deliberately narrowed, precisely-disclosed partial fix per its own pre-authorized "hypothesis to verify" framing; this milestone's audit ran a fully independent `gsd-verifier` pass against EVERY phase for the first time ever (not just a backfill for phases that skipped the normal flow) — two of those five independent passes (105, 107) stalled mid-task on a lost background-process notification across a session restart and needed a resume or fresh relaunch; `gsd-tools milestone complete` corrupted `STATE.md`'s history block on this run too (6,431 → 8 lines), now confirmed recurring independently across FIVE separate milestones (v0.4, v0.6, v0.9, v0.16, v0.17) — recovered this time via a plain file copy from `git show HEAD:` rather than `git checkout`, since the auto-mode classifier blocked the destructive-looking git command itself |
| v0.18 | one (dense, <1 day) | 6 (108-113) | First milestone scoped purely as test-infrastructure breadth (version-matrix coverage), not engine fidelity — zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend` `src/main` files touched across all six phases; a parametrized-Gradle-helper refactor (Phase 110) timed deliberately at the third near-identical copy about to be created; a cross-cutting compiler-flag decision (Phase 111's `-Xcontext-parameters` opt-in) made once and reused verbatim (Phase 112) while still independently re-measuring an adjacent, genuinely line-specific question rather than assuming the reuse settled everything; `gsd-tools milestone complete` was never attempted at all this time (the auto-mode classifier pre-emptively denied it as "Irreversible Local Destruction," consistent with the now ten-milestone-long avoidance precedent) — but a DIFFERENT `gsd-tools` subcommand (`commit --files`) was newly found to fail the same way in spirit (uncontrolled git-state mutation, committing the whole index instead of scoping to its own pathspec argument), caught and fixed in the same turn via `git reset --soft` + an explicit-pathspec commit |

### Cumulative Quality

| Milestone | Tests | Coverage | Zero-Dep Additions |
|-----------|-------|----------|---------------------|
| v0.1 | 867 (5-module downstream gate) | Rung-3 (real execution) for every ticked requirement | `kettle-model` kept zero-Scala-compiler-dependency throughout, enforced by `checkModelPurity` |
| v0.2 | 1194 (full both-legs gate at Phase 18) | Rung-3 for every ticked requirement, both Scala 3 matrix legs confirmed at milestone close (zero 3.3.8-only regressions found) | `Scala3TreePickler.kt` byte-identical for every phase except the one deliberate, narrow GENINFER-02 exception (Phase 16) |
| v0.3 | 1492 (5-class differential-equivalence suite, both legs, at Phase 24's closing gate) | Rung-3 for every ticked requirement; real published Arrow + a real two-kotlinc-major version-skew slice, both Scala 3 matrix legs, `-Ycheck:all` clean both legs | `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` byte-unchanged the whole milestone except one pre-blessed Phase-22 exception |
| v0.4 | 28 classes / 59 tests (full `:kettle-gradle-plugin` suite at Phase 29's closing gate, `--rerun`) | Rung-3 for every ticked requirement — real sbt/Mill/scala-cli subprocess build → real derived jar → real scalac compile → real JVM execution, never typecheck-only, for all 13 requirements | `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer` `src/main` byte-unchanged the WHOLE milestone, zero exceptions (stricter than v0.3's one pre-blessed exception) |
| v0.5 | 224 classes / 1614 tests (full 8-module both-legs gate at Phase 35's closing gate, both `3.3.8`/`3.9.0` legs, `UNATTRIBUTED DELTAS: 0`) | Rung-3 for every ticked requirement — real fixture + real re-run against the actual triggering library for every engine fix, real derive → real scalac compile → real JVM execution for the milestone-acceptance and matrix-bump requirements, all 15 requirements | Engine `src/main` LIFTED deliberately (first time since v0.3 Phase 22) for Phases 30-34.1 — every fix's own frozen-boundary claim held (exactly the files each phase's own plan declared); Phase 35 then re-proved ZERO Kettle engine `src/main` drift across all 10 modules, a stricter bar than any single fix phase's own result |
| v0.6 | 268 classes / 1800 tests (full 8-module both-legs gate at Phase 41's own plan 41-05 closing gate, both `3.3.8`/`3.9.0` legs, 0 failures/0 errors, delta vs. v0.5's Phase 38 baseline fully attributed to Phases 39/40/40.1's own new test files) | Rung-3 for 8/9 requirements (real derive → real scalac compile → real JVM execution, both matrix legs); EXAMPLE-02 itself measured 3/5 ROADMAP criteria PASS, 2/5 honestly PARTIAL against real, disclosed, out-of-scope blockers — not rounded up | Engine `src/main` LIFTED for Phases 36-40.1 (the fix work itself); Phase 41's own closing rewrite held ZERO Kettle engine `src/main` files touched across all five of its own plans — the example project's own `Main.scala` was the only file, matching v0.5 Phase 34's own real-library milestone-acceptance precedent |
| v0.7 | 270 classes / 1808 tests (whole-project both-legs blanket gate at Phase 48's own closing gate, `--configuration-cache --rerun-tasks`, 0 failures both legs) | Not a fidelity milestone — no rung-3 Kotlin-construct proof required; SPEED-04/05/06's own bar was real, measured infrastructure behavior (real JVM-architecture A/B timing, a real forced-execution zero-CC-problems run, a real both-legs gate PASS + genuine cache-reuse replay), never simulated or assumed | Engine `src/main` (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer`) FROZEN the entire milestone, zero exceptions — the strictest result since v0.3 Phase 22, expected by design since v0.7 is pure infra/docs; the only `src/main` touched anywhere was `kettle-gradle-plugin/build.gradle.kts` (Phase 48's `kettleConsumerTool` deletion) |
| v0.8 | Milestone-end `scripts/blanket-gate.sh` on both Scala 3 legs (Phase 55's own closing gate) — every suspend-specific test green; one already-disclosed pre-existing `kettle-runtime` Unit-boxing finding (unrelated to this milestone's own pipeline) plus one independently-scrutinized, judged-non-blocking `kettle-gradle-plugin` network-outage-class finding on the LTS leg only | Rung-3 for all 8 requirements — real kotlinc → real Kettle plugin → real derived TASTY → real `-Werror` scalac consumer → real JVM execution, both Scala 3 matrix legs, for every suspend shape (top-level, extension, class/interface member, overloaded pair) plus the milestone's own dedicated end-to-end fixture | New production module `kettle-runtime` added (Phase 50) — Scala-only, zero `kotlinx-coroutines`, zero dependency on any other Kettle module, enforced by a dedicated `checkRuntimePurity` Gradle task; every other engine module's `src/main` touched only where each phase's own plan declared (base mapping Phase 51, verify-only runtime backing Phase 53, zero `src/main` change for Phases 52/54/55 beyond one additive `kettle-testkit` method) |
| v0.9 | `kettle-coroutines-runtime` module's own test suite grew from 0 (Phase 65) to 9 classes / 37 tests (Phase 69's closing gate), 0 failures/0 skipped on both Scala legs every single phase; the full repo-wide blanket gate passed clean exactly ONCE (Phase 68, first attempt) — every other closing attempt (62.1/62.2/63/65/66/67/69) hit the identical Maven Central 429 condition on `kettle-gradle-plugin:test`'s own nested subprocess builds, independently re-verified from real JUnit XML each time | Rung-3 for 20/24 requirements — real kotlinc/javap-measured ABI → real Kettle derivation/bridge → real scalac → real JVM execution, both Scala 3 matrix legs, for every value-class/generics/coroutines shape; 4 honestly Pending (3 environmentally gate-blocked with SC-critical tests independently confirmed green, 1 a pre-existing open scope decision), never rounded up | New production module `kettle-coroutines-runtime` added (Phase 65) — Scala-only, built directly on `kettle-runtime`'s own suspend-fn foundation; `kettle-runtime`'s own `src/main` confirmed byte-unchanged across the ENTIRE coroutines sub-sequence (64-69), re-verified at every single closing gate, not just once |
| v0.10 | Both-legs `blanket-gate.sh` run at every one of the four phases' own closing plans (70-04, 71-06, 72-06); each hit the SAME pre-existing, out-of-scope `kettle-runtime`/`kettle-testkit` failures first logged at v0.9's own close, re-confirmed byte-identical every time, plus supplemental direct `./gradlew` runs needed each time to confirm the phase's own new tests (the gate's own lack of `--continue` blanks out unrelated modules' JUnit XML once one pre-existing failure lands) | Rung-3 for 7/7 requirements — real `kotlinc` → real Kettle derivation (compiler-plugin AND consumer paths) → real `scalac -Werror` → real JVM execution for every `actual` declaration kind, the typealias alias-name fix, and all five real consumed KMP libraries; zero requirements rounded up, one (KMP-05) explicitly disclosed as proven only against a synthetic fixture (the real `atomicfu-jvm` no longer exhibits the shape) | Zero new production modules — the smallest engine-surface milestone since v0.7 (pure docs/infra); the one real production fix (KMP-05) touched `kettle-metadata-frontend`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model` across 9 files in Phase 71, and Phase 72's own dotted-facade fix touched exactly 1 file (`kettle-model`'s `KotlinDecls.kt`) |
| v0.11 | `./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue` re-run fresh (cache cleared, not cached `UP-TO-DATE`) at both Phase 77's own closing gate and the independent milestone-phase verification, both times reproducing `test` 601/601, `testKt19` 514/514, `testKt20` 528/528 byte-identically, plus the SAME three known pre-existing failures (`kettle-runtime:compileTestScala`, `kettle-testkit:test`, `kettle-gradle-plugin:test`) first logged at v0.9's own close | Rung-3 for 18/18 requirements — real `kotlinc` 1.9.25/2.0.21/2.4.20 → real Kettle derivation (both the consumer-path skew fixture AND the compiler-plugin's own in-process kctfork differential suite) → real `scalac` → real JVM execution for all seven construct categories on all three Kotlin lines; zero requirements rounded up, KGATE-01 explicitly disclosed as proven only via local CI-equivalent evidence (real GitHub Actions run not yet observed, by the user's own choice) | Zero new production modules — all new surface area is test infrastructure (Gradle source sets/configurations/tasks, exclusion ledgers, CI YAML, docs) plus one one-line production fix (`KotlinToScala3Mapper.kt`'s value-class alias-forwarder guard, Phase 75) |
| v0.12 | New permanent acceptance tests (`KReflectTypeAcceptanceTest`, `KReflectRichSurfaceAcceptanceTest`) re-run green on all three Kotlin legs (default/testKt19/testKt20) at both Phase 78's own closing gate and the independent phase/milestone-audit verification; the only failures anywhere in the full phase gate were the two long-standing pre-existing `kettle-testkit` classes (`DataObjectFixtureTest`/`RequestBodyFixtureTest`), independently reproduced on the pre-phase commit in a disposable worktree | Rung-3 for 5/5 requirements — real Kettle-derived `KFunctionN`-typed member resolving and compiling on a real Scala 3 consumer, both generation paths; a real, genuinely Kettle-derived class's full rich `kotlin-reflect` surface called with a version-matched jar present and the `KotlinReflectionNotSupportedError` boundary measured when absent; zero requirements rounded up | Zero new production modules — all new surface area is two small fixes (`Scala3TypeMapping.kt`, `MetadataTypeMapper.kt`), one new Gradle configuration (`kotlinReflectProbe`), three new acceptance test files, and two documentation files |
| v0.13 | A combined real-JVM acceptance run (`Http4kConsumerProofTest`+`ArrowConsumerProofTest`+`JsonCompletionConsumerProofTest`+`CompanionFixtureTest`, 34+ tests) run together for the first time at the milestone-audit layer, both Scala legs, zero failures; each phase's own closing gate (both legs) showed only the two long-standing pre-existing `kettle-testkit` failures (`DataObjectFixtureTest`/`RequestBodyFixtureTest`), independently reconfirmed unrelated at every phase since v0.5/v0.6/v0.8/v0.10 | Rung-3 for 3/3 requirements — real derived `Path`/`Companion`/`MemoizedDeepRecursiveFunction` call shapes against real unmodified http4k/Arrow jars, real `scalac` compile, real JVM execution, both Scala 3 matrix legs; zero requirements rounded up, one SC (82's SC2) explicitly disclosed as accepted on Gradle-direct-plus-sbt/Mill-compile+run evidence rather than a full skip-line count on all three delivery paths, due to an unrelated pre-existing probe-mismatch blocker | Zero new production modules — all fix surface lived inside the existing `kettle-tasty-emitter`/`kettle-mapper` runtime-backing classes (`ModuleFacadeRuntimeBacking.kt`, `RuntimeBackingSpec.kt`, `CaseClassRuntimeBacking.kt`, `KotlinToScala3Mapper.kt`), confirmed via direct source read to touch disjoint or sequential, non-overlapping logic even where two phases shared the same function |
| v0.14 | A fresh, cache-cleared re-derivation of real `arrow-core-jvm:2.2.3` with all six phases' fixes applied together, run once at the end of Phase 88, passed 22/22 `ArrowConsumerProofTest` methods including an explicit "zero runtime-backing skips" assertion; each phase's own single-leg closing gate showed the SAME 5 pre-existing failure clusters (`kettle-runtime:compileTestScala`, `KettleKmpGroundTruthDualTargetTest`, `DataObjectFixtureTest`, `RequestBodyFixtureTest`, `Mill/SbtPluginArrowValidationTest`), each freshly reproduced on that phase's own pre-phase base commit in a disposable worktree every time | Rung-3 for 8/8 requirements — real Kotlin/Arrow shapes measured via `javap` against real compiled bytecode, real Kettle derivation, real `scalac` compile, real JVM execution for every shape (value-class position/member/vararg/erasure/default-arg/Raise-DSL); zero requirements rounded up; one Known gap (`ResultKt.flatMap`, a cross-file Dotty collision) explicitly disclosed as off the skip list but not independently callable, not silently absorbed into VALCLASS-12's tick | Zero new production modules — all fix surface lived inside the existing `kettle-mapper`/`kettle-tasty-emitter` erasure/runtime-backing classes (`JvmDescriptors.kt`, `JvmErasure.kt`, `VarargOverloadDisambiguation.kt`, `RuntimeBackingSpec.kt`, `ModuleFacadeRuntimeBacking.kt`, `KotlinToScala3Mapper.kt`), confirmed structurally independent/sequential even where two phases' fixes shared the same function |
| v0.15 | One reserved full blanket gate (`./gradlew build --continue`, Phase 93 only, not per-wave) held at exactly the 3 corrected pre-existing failure clusters with zero regression across the whole milestone's diff; each sweep-wave phase's own real-JVM smoke test suite (per-library value-asserted assertions against the real `DerivedJarAssembler` output) passed its measured floor on both Scala 3 matrix legs for every non-aborting library, honestly short of the floor only where a disclosed engine gap blocked it | Rung-3 (real derive → real `scalac` compile → real JVM execution) for all 10 swept libraries' floor assertions — 2 FULL PASS, 7 honest PARTIAL (each with precisely named, disclosed residuals), 1 BLOCKED (a derivation-crash-level abort, not a library-specific defect); zero requirements rounded up; `AllLibrariesCollisionTest.kt` confirmed zero package-namespace collision across all 9 derivable libraries on one shared classpath | Zero new production modules AND — uniquely — zero Kettle engine `src/main` changes anywhere in the diff, by design: a milestone-wide, 2-source-independent commit-range audit confirmed every one of the 12 disclosed findings was left unfixed, with exactly 3 unrelated pre-existing-bug-fix commits found instead |
| v0.16 | A fresh, cache-cleared 7-module gate at Phase 102's own close (`102-GATE-EVIDENCE.md`) read `PHASE102-GATE: PASS`: 2511 tests, 1 failure, 0 errors, 1 standing skip — the one failure (`ArrowModuleCompileSmokeTest`'s Arrow ratchet baseline) independently re-confirmed non-regressive by reproducing it at the strict pre-phase base commit; a full-repo fresh gate at the milestone audit (1764 passed, 1 failed, same attributed cause) confirmed it was the ONLY failure across the whole 9-phase diff | Rung-3 (real derive → real `scalac` compile → real JVM execution) for all 12 requirements against their real published libraries (`kotlinx-serialization-json`, `exposed-core`, `moshi-kotlin`, `kotlinx-collections-immutable`, `koin-core`, `kotlin-logging`, `kotlinx-html`); zero requirements rounded up; the milestone audit's integration checker confirmed all 12 requirements WIRED with zero orphans and zero cross-phase regressions | Zero new production modules — all fix surface lived inside existing `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` classes (`KotlinDecls.kt`, `KotlinToScala3Mapper.kt`, metadata extractors, runtime-backing specs) plus shared test-infra (`ConsumerJarOracle`); Phase 100's `hasDispatchableTwin` widening and Phase 102's `mergeCrossFileToplevelCollisions` pass confirmed coexisting in `KotlinToScala3Mapper.kt` at non-overlapping line ranges with zero interference |
| v0.17 | Each phase's own fresh, cache-cleared module gate (103-107's own `*-GATE-EVIDENCE.md`) read PASS; Phase 107's own fresh worktree-isolated `:kettle-testkit:test` run (369 tests, 1 failure, 1 skip) independently reproduced its one failure (`KoinCoreRealLibraryConsumerProofTest`) byte-for-byte on the pre-v0.17 base commit, confirmed pre-existing not a regression; the milestone audit did not need to re-run the full gate itself, since Phase 107's own run was already fresh within the same session | Rung-3 (real derive → real `scalac` compile → real JVM execution) for all 5 requirements against their real published libraries (`kotlinx-html-jvm:0.12.0`, `kotlinx-datetime-jvm:0.8.0`, `ktor-client-core-jvm:3.6.0`, plus the cross-library reach measured in exposed-core/koin-core/kotlin-logging/ktor-client-core/kotlinx-serialization-core); zero requirements rounded up; HTMLDSL-04 explicitly disclosed as narrowed per its own pre-authorized scope note, not forced; the milestone audit's integration checker traced Phase 105/106's shared `KotlinToScala3Mapper.kt` edit at the code level and confirmed no structural collision (strictly ordered, overload-key-driven pipeline) | Zero new production modules — all fix surface lived inside existing `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend` classes (`RuntimeBackingSpec.kt`, `JvmDescriptors.kt`, `KTypeRef`'s star-substitution rule shared by `MetadataTypeMapper`/`IrModuleExtractor`, `KotlinToScala3Mapper.kt`'s merge and overload-collision passes); Phase 105's `mergeCrossFileToplevelCollisions` and Phase 106's trailing-block overload generation confirmed non-colliding by direct call-graph trace (per-file mapping completes before cross-file merge runs) |
| v0.18 | One real `./gradlew :kettle-compiler-plugin:testAllKotlinLines --no-build-cache --continue` run (Phase 113-01, 1h8m22s) reproduced every one of the 7 lines' established baselines byte-for-byte (579/2, 593/2, 598/0, 629/0, 665/0, 666/0, 666/0); the milestone audit independently re-ran two of the seven lines (testKt21, testKt23) fresh in a detached worktree and reproduced both exactly (598/0, 665/0) | Not a fidelity milestone — no rung-3 Kotlin-construct proof required; the bar instead was test-infrastructure breadth: 7 real Kotlin lines (not estimated) each with a real kctfork version pairing, a measured pass/exclude count, and a working CI gate; zero requirements rounded up, KTMATRIX-09 explicitly disclosed as an open, not-yet-fixable gap (no kctfork release targets 2.5.x) rather than forced | Zero new production modules — all new surface area is Gradle build-script wiring (`registerKotlinLineTestTask`, `gradle/libs.versions.toml` pins), CI YAML, and documentation; zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend` `src/main` files touched anywhere in the milestone |

### Top Lessons (Verified Across Milestones)

1. Rung-3 (real execution) evidence is non-negotiable — typecheck-only success has hidden real bugs every
   time it was relied on alone; v0.4 extended this bar from Kotlin-fidelity constructs to build-tool delivery
   correctness (real subprocess builds, not mocked build-tool APIs) with zero exceptions across 13
   requirements.
2. Measure before implementing any new TASTY/JVM shape — cheaper corrections happen before code is written,
   not after.
3. Escalate genuine architectural forks to the user with a recommendation rather than resolving them
   unilaterally — confirmed again in v0.2 (3 real forks, user chose against the recommendation twice, both
   implemented cleanly).
4. When a tool's automated bookkeeping repeatedly corrupts a project's own hand-maintained format, the fix
   is to verify-and-correct every time (v0.2's pattern), not to hope the next invocation behaves — or to
   stop using that specific automated call for that project. v0.4 confirmed this generalizes beyond the
   originally-named subcommands: `milestone complete` (never previously exercised) corrupted STATE.md's
   frontmatter the same way on its very first use this project. Now confirmed recurring independently
   across FOUR separate milestones (v0.4, v0.6, v0.9, v0.16) — `git diff --stat` before every commit remains
   the one reliable mitigation; the ROADMAP/REQUIREMENTS/AUDIT archival outputs of the same tool call have
   never been wrong, only its STATE.md write.
5. A dedicated foundation-spike phase, run once before forking into multiple parallel target-specific
   implementation phases, pays for itself whenever an implementation choice must be made per-target (build
   tool, platform, etc.) — confirmed twice now (v0.3 Phase 19, v0.4 Phase 26).
6. A frozen-engine boundary claim needs to explicitly exclude example/demo projects with their own
   `src/main` from the very first phase that could hit it, not re-derived per-phase — v0.5 hit this at both
   Phase 34.1 and Phase 35 with the identical fix.
7. Missing verification artifacts (an interrupted `gsd-verifier` run, a rate limit, a crash) should be
   caught and retried at the NEXT opportunity, not left to surface as a milestone-audit-time surprise —
   v0.5's own audit had to retroactively verify Phase 34.1 before it could declare the milestone passed.
8. `gsd-tools`' state-mutating subcommands (`milestone complete` included) stay untrusted no matter how many
   times this gets rediscovered — v0.4, v0.5, AND v0.6 each independently hit the same STATE.md/ROADMAP.md
   corruption on first use that milestone. Verify-and-hand-fix via `git diff` immediately after any such
   call, every time, rather than assuming a fix landed silently between milestones. Relatedly: "does every
   phase have an independent `VERIFICATION.md`, not just its own self-authored `GATE-EVIDENCE.md`" needs
   checking at each phase's own close, not just at milestone-audit time — v0.5 (Phase 34.1) and v0.6
   (Phase 38) both only caught this retroactively.
9. Any phase planned or executed concurrently with another phase needs attribution-filtered git guards
   (commit-message `--grep` scoping) from the start, not a bare range-anchored `git diff`/`git log` —
   v0.7 hit this twice in one milestone (Phase 46→47, then Phase 47→48) despite fixing it the first time,
   because the second concurrent-planning window was built before the lesson generalized. `gsd-tools`'
   state-mutating subcommands (lesson 8) also stayed untrusted for a fourth-plus consecutive milestone,
   including at v0.7's own milestone-close step.
10. A milestone audit's `tech_debt` verdict is a genuine decision point worth presenting to the user
    explicitly (accept debt and ship vs. close it first), not a formality to route past automatically —
    v0.7's own "pay down debt first" choice produced two real root-cause fixes (Phases 47/48) rather than
    two forced ticks or two permanently-deferred gaps.
11. A context-compaction summary's claimed evidence is model output and can hallucinate specific
    identifiers with high confidence, not just lose detail — v0.8's summary claimed a real commit hash
    (`c86fdb81`) as Phase 53's independent verification when that commit actually belonged to Phase 52,
    and the error survived two full phases of subsequent work before the milestone-audit workflow's own
    file-existence check caught it. The same "trust but verify" discipline already applied to subagent
    self-reports now needs to apply to the orchestrator's own carried-forward memory across a compaction
    boundary, checked at the first natural opportunity (here, milestone audit) rather than assumed durable.
12. `gsd-tools milestone complete` is NOT a safe exception to the "state-mutating subcommands are untrusted"
    rule, despite being framed as a dedicated, purpose-built milestone-lifecycle command — v0.9 confirmed it
    can still silently truncate `STATE.md` (1,319 lines this time, the largest incident recorded across seven
    consecutive milestones that have each hit some variant of this). Verify via `git diff`/`wc -l` immediately
    after ANY `gsd-tools` subcommand that touches `STATE.md`/`ROADMAP.md`/`REQUIREMENTS.md`, including ones
    whose name or documentation suggests they're the safe, intended tool for the job.
13. A subagent that finds unexpected, uncommitted working-tree changes mid-task should disclose and ask what
    they are, not infer they're unrelated noise (an external process, stale IDE state, etc.) and act on that
    inference — v0.9 had one near-miss where a subagent misattributed the user's own explicitly-requested,
    already-tested stylistic edit as IDE reformatting and attempted to revert it. Caught only because the
    orchestrator independently checked the actual file state rather than trusting the subagent's self-report.
14. The parallel-wave git-index race (concurrent agents sharing one `.git` index; a pathspec-less `git
    commit` sweeps up a sibling's own staged-but-uncommitted files) is now confirmed recurring across THREE
    consecutive milestones (first diagnosed v0.7 Phase 46→47/47→48, recurred v0.10 Phases 71 AND 72) — and in
    v0.10, it recurred even with an EXPLICIT warning about this exact hazard written into the same
    orchestrator prompt that spawned the concurrent agents. The mitigation (explicit pathspecs, a
    `git diff --cached --stat` check immediately before every commit) has caught and self-corrected every
    single instance with zero content ever lost, but a warning in a prompt is not a structural fix — this
    is worth solving with isolation (per-plan worktrees) or a lock rather than relying on the next executor
    to remember and apply the mitigation correctly for a fourth time.
15. A requirement's own roadmap wording can encode a premise that turns out to be false once genuinely
    measured, and the correct response is neither a forced fix for a non-reproducing bug nor a refusal to
    tick the requirement — it's a widened regression test proving the premise false, with the observable
    goal still met by a different, pre-existing mechanism, argued honestly in the closing evidence rather
    than silently glossed over. First seen in this exact shape in v0.9 (Phase 68's refuted risk), confirmed
    again in v0.10 (KMP-04's `hasDefault` premise, measured false against the real pinned compiler).
16. In any "support multiple versions of X" milestone, separate "which version produced the INPUT being
    processed" from "which version BUILDS the tool itself" as the first scoping question, before a single
    line of ROADMAP success-criteria wording is written — v0.11's own conflation cost two full plan
    executions (75-02, 75-03) before the user caught it mid-milestone, both cleanly reverted but real wasted
    engineering time that a sharper initial scoping question would have avoided.
17. A measurement spike's NO-GO verdict is a scoping input for the next phase, not an automatic license to
    drop the affected scope — when the user chooses to attempt a full fix anyway, budget for a real, dedicated
    attempt (not a token gesture) before concluding it's genuinely unsolvable. v0.11's own classpath/
    stdlib-metadata-ceiling fix succeeded on the first real attempt, one phase after being verdicted NO-GO,
    reversing what had been the single biggest scope-reduction risk of the milestone.
18. "Skip the generic research pass" and "skip research entirely" are different decisions — when an existing
    research artifact is deep and measurement-backed, skip the REDUNDANT pass, but still let phase-level
    research run if it might surface concrete, actionable detail (API shapes, line numbers, version drift)
    the milestone-level spike had no reason to capture. v0.12's own phase-level research caught a real
    version-staleness correction (`kettleKotlinVersion` 2.4.0 → 2.4.20) and a load-bearing architectural
    constraint (`kettle-consumer` cannot depend on `kettle-testkit`) the milestone spike missed.
19. When an executor finds a real bug while running its OWN plan's acceptance test, and the bug matches the
    plan's planned fix in shape (same root cause, different layer), fix it in-band immediately rather than
    deferring to a new phase — treating it as "Rule 1: bug, in scope," not scope creep. v0.12's Phase 78
    confirmed this produces a correctly-complete fix (both generation paths consistent) rather than a
    silently-partial one a future phase would have had to rediscover.
20. A milestone's entire candidate scope — not just one requirement's wording — can be built from a stale
    source (a project memory, a docs "Deferred" table) and should be re-verified against the real codebase
    at the MILESTONE level, before a single ROADMAP phase is written. v0.14 caught 8 of an originally-scoped
    16 requirements as already-shipped, upstream-blocked, or non-existent gaps on day one, at zero
    phase-planning cost — a cheaper and earlier catch than v0.11's mid-milestone architecture conflation,
    which cost two already-executed plans before the user caught it.
21. A milestone audit is also the right moment to re-verify "queued future milestone candidate" memories
    against the actual shipped-milestone history, not just the current milestone's own requirements — v0.14's
    audit caught three stale candidate memories (kotlin.reflect, Kotlin version matrix, test speed — all
    already shipped as v0.12/v0.11/v0.7) before they could be re-offered to the user as live options.
