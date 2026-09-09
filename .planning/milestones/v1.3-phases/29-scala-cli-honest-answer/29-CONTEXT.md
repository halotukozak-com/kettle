---
phase: 29
slug: scala-cli-honest-answer
status: draft
created: 2026-09-09
---

# Phase 29 Context — scala-cli — Honest Answer

## Phase Boundary

Ground truth: `26-RESEARCH.md` (Phase 26) already recorded, as an established finding carried forward
(not re-derived here): **"A scala-cli probe — Phase 29 is documentation-only (scala-cli has no
post-resolution hook; measured finding, not a gap)."** `26-SPIKE-VERDICT.md` did not itself run a scala-cli
probe (explicitly out of Phase 26's own scope) — the "no post-resolution extension point" claim traces to
TSPIKE research's own directive-reference research into scala-cli's architecture (confirmed via
`REQUIREMENTS.md`'s own wording: "confirmed by exhaustive directive-reference research"), not a live
scala-cli scratch-project failure. Phase 29 does NOT need to re-litigate whether that claim is true — it is
the phase's own starting premise, exactly as `SCALACLI-01`'s requirement text states it.

**What Phase 29 actually owes**, per `ROADMAP.md`'s three success criteria (verbatim):
1. Kettle's documentation states plainly that no automatic in-process scala-cli integration exists, with
   the architectural reason (no post-resolution extension point), not an unverified assumption.
2. The documentation gives the concrete, copy-pasteable redirect: `scala-cli export --sbt` or `--mill`,
   then apply the corresponding Kettle plugin (Phase 27's `kettle-sbt-plugin` or Phase 28's
   `kettle-mill-plugin`).
3. **A REAL, measured verification**: a real scala-cli project with a plain Kotlin dependency, exported via
   `scala-cli export --sbt` (or `--mill`), with the new Kettle plugin applied to the EXPORTED project,
   ACTUALLY compiles and executes against a real JVM — proving the documented redirect is real, not
   theoretical. This is the phase's own falsifiable bar, mirroring every other v1.3 phase's "real-tool
   rung-3 evidence" discipline (`ROADMAP.md`'s cross-cutting rule).

**FROZEN BOUNDARY, no exception, same as every other v1.3 phase:** `kettle-model/src/main`,
`kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`, `kettle-metadata-frontend/src/main`,
`kettle-consumer/src/main`, `kettle-consumer-support/src/main`, `kettle-gradle-plugin/src/main`,
`kettle-sbt-plugin/src/main/scala`, `kettle-mill-plugin/src/main` — **NINE paths now** (Phase 28 added
`kettle-mill-plugin/src/main` to the previously-frozen eight, since it is no longer this phase's own new
deliverable the way it was Phase 28's). Verify the anchor commit via `git log`, never hardcode a count or
SHA from an earlier phase's plan (the project's own recurring "off-by-one path count" bug, self-corrected in
each of Phase 27/28's own closing plans).

**No new production module.** Unlike Phase 27 (`kettle-sbt-plugin`) and Phase 28 (`kettle-mill-plugin`),
Phase 29 creates NO new Kettle module. `SCALACLI-02` (a true scala-cli-native wrapper) is explicitly deferred
to v2, gated on demonstrated user demand — not this milestone's concern.

## Implementation Decisions

**Where the documentation lives:** this repo already has `docs/USAGE.md` (adoption guide, per the recent
docs deliverable — `f8ab52b`) and `docs/FEATURE_PARITY.md`. `docs/USAGE.md` is the natural home for a new
"scala-cli" section (it already documents Gradle/sbt/Mill usage patterns) — add a section there, cross-linked
from `README.md`'s own module table if relevant. Do NOT create a separate top-level scala-cli-specific
document — this is a small, single-topic addition to existing, already-shipped documentation, not a new
deliverable requiring its own file.

**The real verification's shape:** the closest existing precedent is `SbtPluginFixture.writeDataEnumConsumer`
/ `MillPluginFixture`'s own from-scratch consumer-writing pattern (Phase 27/28's test harness) — but this
phase's verification is fundamentally different in KIND: it is not "does the Kettle plugin work on a
from-scratch sbt/Mill project" (already proven in Phase 27/28) but "does `scala-cli export --sbt/--mill`
produce a project structurally compatible with applying the Kettle plugin afterward." The real steps:
1. A real, minimal scala-cli project (one `.scala` file, one plain Kotlin jar dependency via `//> using dep`
   — reuse an existing fixture jar, e.g. `kettle-testkit`'s `dataEnumSealedFixture`/`coreFixture`, the SAME
   ones `SbtPluginFixture`/`MillPluginFixture` already depend on via system properties, rather than inventing
   a new fixture).
2. Run the REAL `scala-cli export --sbt <dir> -o <out>` (or `--mill`) command against it — needs scala-cli
   installed; if genuinely unavailable in this environment, that itself is a real environmental fact to
   record, not silently skip (check availability first, per the project's own "measured, not assumed"
   discipline — do not assume scala-cli is on `PATH`).
3. Apply the Kettle plugin to the EXPORTED project (add the `addSbtPlugin`/`kettle-mill-plugin` mixin line to
   whatever `scala-cli export` actually produced — inspect its real output structure rather than assuming it
   matches `SbtPluginFixture`'s own hand-written shape).
4. Run the exported+patched project for real (`sbt run` / `mill run`), confirming the plain Kotlin
   dependency gets substituted and a real JVM executes correctly — the SAME kind of `KETTLE-SBT-RUN=`/
   `KETTLE-MILL-RUN=`-style rung-3 proof every other v1.3 requirement already carries.

**Which build tool to verify against:** Claude's discretion at planning time — sbt (Phase 27, more mature/
tested in this repo) is the lower-risk default; Mill is an equally valid alternative if `scala-cli export
--sbt`'s output shape turns out awkward to patch. The requirement text allows either ("`--sbt` or `--mill`").
Verifying against BOTH is not required by ROADMAP SC3 (singular "the resulting exported project"), but
doing both is a reasonable stretch if the first one goes smoothly and budget allows — not mandatory.

**Scope of the "honest answer" language itself:** state the architectural reason in Kettle's own words
(no post-resolution extension point — scala-cli resolves dependencies and invokes the Scala compiler
directly, with no plugin/hook mechanism between resolution and compilation the way Gradle's artifact
transforms, sbt's classpath-task overrides, or Mill's target overrides provide), cite TSPIKE research as
where this was established, and be concrete about the redirect rather than vague ("if you use scala-cli,
export to sbt or Mill first, then use Kettle's plugin there" — with a real, copy-pasteable command).

## Canonical References

- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-RESEARCH.md` — the scala-cli
  documentation-only framing, verbatim, and its "NOT in scope for Phase 26" boundary.
- `.planning/REQUIREMENTS.md` — SCALACLI-01's exact wording (the phase's only requirement) and SCALACLI-02's
  deferred-to-v2 scope (do not build it).
- `.planning/ROADMAP.md` "Phase 29" section — the three success criteria, verbatim.
- `docs/USAGE.md` — the existing shipped documentation this phase extends.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginFixture.kt` /
  `MillPluginFixture.kt` — the real-tool harness patterns (`ExternalLauncher.runSbt`/`runMill`) to extend
  with a `scala-cli export` step, rather than reinventing subprocess-launching conventions.
- `27-GATE-EVIDENCE.md` / `28-GATE-EVIDENCE.md` — the gate-document shape to mirror for
  `29-GATE-EVIDENCE.md`, adapted to this phase's single requirement and its "real export + real build" bar
  instead of three MILL-0x-style success criteria.

## Specific Ideas

- A new `ExternalLauncher.runScalaCli(...)` (mirroring `runSbt`/`runMill`) if scala-cli needs its own
  subprocess-launch conventions distinct from the existing two.
- Reuse `kettle-testkit`'s existing fixture jar(s) for the plain-Kotlin-dependency scala-cli project, rather
  than authoring a new one.
- The docs/USAGE.md addition should explicitly name which Kettle plugin (sbt or Mill) the redirect targets,
  matching whichever this phase's own real verification proves against.

## Deferred Ideas (OUT OF SCOPE)

- `SCALACLI-02` (a true scala-cli-native wrapper/launcher) — v2, gated on demonstrated user demand.
- `METALS-01` (Metals/BSP-visible derived symbols) — v2, needs its own targeted spike.
- `DOCTOR-01` (a uniform `kettle doctor`/`--dry-run` diagnostic) — v2.
- Re-litigating whether scala-cli truly has no post-resolution hook — that is this phase's own accepted
  premise (TSPIKE research), not something to re-measure from scratch.
- The `data object` / kotlinx-datetime-multi-file-class / `RequestBody` overload-poisoning / corrupted
  `WebSocketListener` classfile findings from `examples/consumer-showcase/` (this session, just before this
  phase) — real engine gaps, but unrelated to scala-cli delivery and already tracked in project memory
  (`project_kettle_data_object_gap`, `project_kettle_engine_gaps_from_examples`) for the milestone after
  v1.3, not this phase's concern.
