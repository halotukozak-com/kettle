# Phase 57: Ergonomics Ground-Truth Spikes & Verdicts - Research

**Researched:** 2026-09-28
**Domain:** Build-tool integration measurement (sbt BSP export, Zinc incremental compilation), scala-cli
release tracking, and real-kotlinc/javap erasure ground truth for multi-interface-bound generics
**Confidence:** HIGH

## Summary

This is a pure measurement phase with a well-established in-repo precedent: Phase 26 (v1.3, TSPIKE-01/02)
and Phase 46 (v1.6, SPEED-06 canary) both prove that a written, falsifiable verdict — including a
well-evidenced NO-GO — is a complete, acceptable phase outcome in this project. All four of Phase 57's
items are narrower repeats of that same discipline, and three of the four (METALS-01, DELIVER-02, the
BOUNDS erasure spike) have a directly reusable harness already sitting in the repository:
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/` (`ExternalLauncher`, `SbtScratchProject`,
`MillScratchProject`) drove every sbt/Mill probe in Phases 26-29, and a real `kotlinc`+`javap` transcript
methodology (no test harness required) was already used and evidenced in Phase 37
(`37-05-kotlinc-javap-erasure.txt`).

METALS-01's central risk is concrete and already named in this repo's own code: both `kettle-sbt-plugin`
and `kettle-mill-plugin`'s `KettleClasspathOverride.substitute` patch `managedClasspath`
(sbt)/`compileClasspath`+`runClasspath` (Mill) — neither touches anything BSP-specific, and `KettlePlugin.scala`'s
own KDoc records that an earlier attempt to patch only `dependencyClasspath` silently missed `run`'s fork
path via a different derived-task chain (`fullClasspathAsJars`/`dependencyClasspathAsJars`). Whether sbt's
`bloopInstall` (which the repo already runs — `examples/consumer-showcase/.bsp/sbt.json` and
`.bloop/consumer-showcase.json` exist on disk) and Mill's `mill.bsp.BSP/install` read the same overridden
`managedClasspath`/`runClasspath` or a separate, override-bypassing resolution path is exactly the kind of
question this project's own spike discipline exists to answer with a real command, not an inference.

DELIVER-02 needs a NEW multi-file sbt fixture — `examples/consumer-showcase` only has two source files
(`Main.scala`, `Describe.scala`) and was never built to isolate a per-file recompile-set claim — and a real
observable into Zinc's own incremental-analysis decision (debug-log recompile listing or `.class` mtime
diff), not a re-run of the already-satisfied `DerivedJarCache` transform-cache test (Pitfall 13, this
project's own research).

SCALACLI-02's fresh, dated check is done: scala-cli's latest release as of this research is **v1.17.1
(2026-09-17)**, and nothing in its recent release notes (back through v1.12.2) adds a post-resolution
extension point, dependency-resolution hook, or classpath-customization plugin mechanism — the TSPIKE-02-era
NO-GO still holds, now re-confirmed with a 2026-09-28 date rather than assumed unchanged.

The shared BOUNDS erasure spike is the one item with genuinely new fixture design (no real published Kotlin
library exercises the all-interface intersection-bound shape, per `FEATURES.md`), but the *methodology* is
a direct, minimal repeat of Phase 37's own `37-05-kotlinc-javap-erasure.txt`: hand-write a small `.kt` fixture,
run real `kotlinc` + `javap -p -s`, transcribe the descriptor. Two shapes are needed per ROADMAP SC4 — a
method-level two-interface bound (`fun <T> f(t: T) where T : A, T : B`) and a class-level equivalent
(`class C<T> where T : A, T : B` or `class C<T : A, T : B>` — both are legal Kotlin, verify syntax choice at
implementation time) — plus the negative controls Phase 37's precedent already models (unbounded, single
ordinary bound).

**Primary recommendation:** Reuse the existing `kettle-gradle-plugin/src/test/.../spike/` harness
(`ExternalLauncher`, `SbtScratchProject`, `MillScratchProject`) for METALS-01 and DELIVER-02 rather than
building new infrastructure; do the SCALACLI-02 check as a one-time dated WebFetch/WebSearch recorded in the
verdict doc (no test needed); do the BOUNDS erasure spike as a real `kotlinc`+`javap` transcript exactly
like `37-05-kotlinc-javap-erasure.txt`, committed as evidence, with an optional thin `*GroundTruthTest`
wrapper if the planner wants it re-runnable (not required by ROADMAP SC4's literal wording).

## User Constraints (from CONTEXT.md)

### Locked Decisions

**METALS-01 (BSP-export probe)**
Real probe per delivery layer: sbt (`bloopInstall`/`--client`), Mill (`mill.bsp`) — written GO/NO-GO
verdict PER LAYER, implement only where GO. A NO-GO on one or both layers is an acceptable, complete
outcome (matching Phase 46's own precedent), not something to force.

**DELIVER-02 (Zinc per-file granularity)**
Real multi-file sbt consumer project, real one-class dependency-version bump, observable is Zinc's own
recompiled-file/analysis output — not build success/failure alone (a build can succeed while
over-recompiling everything, silently invalidating the granularity claim).

**SCALACLI-02 (re-check)**
Fresh, dated check of scala-cli's CURRENT release (not the v1.3 TSPIKE-era version) for a post-resolution
extension point. Absent one, stays explicitly out of scope with the check's date recorded — matching
v1.3's own TSPIKE-02 NO-GO precedent. If a new extension point IS found, this phase records that finding
and escalates the scope decision to the user rather than silently expanding into implementation (this
phase's own frozen boundary forbids new-feature construction).

**Shared bounds/erasure ground-truth spike (feeds Phases 59-60, not independently ticked as its own
requirement)**
Real kotlinc-compiled, `javap`-dumped erasure descriptor for a genuine two-interface-bound fixture, BOTH
method-level and class-level shapes, recorded as ground truth. Zero BOUNDS-shaped mapper/emitter code
written here — purely measurement, consumed by Phase 59 (BOUNDS-01) and Phase 60 (BOUNDS-02 class-level).

### Claude's Discretion
- Whether all four items land in one plan or are split across 2-3 plans — they're independent measurements
  with no file contention, so parallelization across plans/waves is safe; use judgment based on natural
  grouping (the two build-tool-integration spikes together, the two type-system spikes together) vs.
  planner's own preferred granularity.
- Exact fixture construction for the two-interface-bound erasure spike — any honestly-labeled, minimal
  fixture that exercises a genuine `<T : A, T : B>`-shaped (or `<T : A & B>`) two-interface bound at both
  method and class level is acceptable.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope (spike-shaped phase, no discuss-phase questions needed, matching
Phase 46/TSPIKE-01/02 precedent).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| METALS-01 | Determine via a real BSP-export probe whether a classpath override propagates to sbt's and Mill's own independently-computed BSP export paths; written GO/NO-GO verdict per delivery layer, implement only if GO. | `KettleClasspathOverride.substitute`/`KettlePlugin.scala`/`KettleModule.scala` all read this session (exact override points identified); existing `ExternalLauncher.runSbt`/`runMill` harness + `SbtScratchProject`/`MillScratchProject` writers directly reusable; real `bloopInstall`/`sbt --client -bsp`/`mill mill.bsp.BSP/install` command shapes identified below; `examples/consumer-showcase` already has a live `.bsp/sbt.json`+`.bloop/` on disk as a working reference for what a real BSP export looks like in this repo. |
| DELIVER-02 | A dependency-version bump invalidates exactly the right build targets under Zinc's own per-file incremental-compilation granularity — a real, measured proof, not assumed from the transform-cache result. | Pitfall 13 (`PITFALLS.md`) names the exact trap (proving transform-cache invalidation instead of Zinc's own recompile set); `examples/consumer-showcase/build.sbt` and `SbtScratchProject.kt` identified as the two candidate starting points (neither is multi-file-recompile-shaped today — a new 2-3-file scratch fixture is needed); real observable options (debug-log recompile listing, `.class` mtime diff) identified below. |
| SCALACLI-02 | Confirm via a fresh, dated check whether scala-cli has gained any post-resolution extension point since v1.3's TSPIKE research found none. | Dated WebFetch against `github.com/VirtusLab/scala-cli/releases` performed this session (2026-09-28): latest is v1.17.1 (2026-09-17), no post-resolution/dependency-hook/plugin mechanism in any release back through v1.12.2 — NO-GO re-confirmed, dated. |
| (shared, unticked) BOUNDS erasure ground-truth spike | Real kotlinc-compiled, `javap`-dumped erasure descriptor for a two-interface-bound fixture, method-level AND class-level, feeding Phases 59-60. | Direct methodology precedent: `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/evidence/37-05-kotlinc-javap-erasure.txt` (real `kotlinc`+`javap -p -s` transcript, no test harness, three probes: F-bound, unbounded control, ordinary-bound control). `PITFALLS.md` Pitfall 5 names the exact same methodology as the required mitigation for BOUNDS-01/02. `ARCHITECTURE.md` §5 confirms the two shapes (class-level BOUNDS-01, method-level BOUNDS-02) share ONE erasure-divergence mechanism and can be measured by one spike. |

</phase_requirements>

## Standard Stack

No new libraries. This phase is 100% measurement against already-installed tools:

| Tool | Version (measured this session / prior phases) | Purpose | Source |
|------|--------------------------------------------------|---------|--------|
| sbt launcher | 1.10.7 (installed, `/opt/homebrew/bin/sbt`) | BSP-export probe (`bloopInstall`), Zinc recompile-set probe | Phase 26 verdict, re-usable `kettle.sbtLauncher` system property |
| Mill | 0.12.5 installed / 1.0.6 bootstrapped (Phase 28's chosen line) | BSP-export probe (`mill.bsp.BSP/install`) | Phase 26/28 verdicts |
| kotlinc | 2.4.0 (pinned, per `KETTLE_KOTLIN_VERSION`/`kettle.kotlinVersion` system property) — 2.0.21 was used ad hoc in Phase 37's own re-measurement; either is fine since bound-erasure is a stable kotlinc invariant, but prefer the pinned 2.4.0 for consistency with the rest of the repo's ground truth | The two-interface-bound erasure fixture | Phase 37 precedent (`37-05-kotlinc-javap-erasure.txt`), Phase 49 precedent (`SuspendAbiGroundTruthTest`, pinned 2.4.0) |
| `javap` (JDK 21, bundled) | JDK 21.0.10 (Homebrew) | Dumps the real erased descriptor | Phase 37 precedent |
| scala-cli | not installed (n/a — SCALACLI-02 is a docs/release-notes check only, no local invocation needed) | n/a | This session's WebFetch |

**Version verification:** scala-cli's latest release was verified live this session via WebFetch against
`github.com/VirtusLab/scala-cli/releases` (2026-09-28): **v1.17.1**, released **2026-09-17**. kotlinc/sbt/Mill
versions are pinned repo-wide already (`gradle.properties`/`KettleBuildInfo`); no new pins needed for this
phase.

**Installation:** None — every tool this phase touches is already installed and already wired into
`kettle-gradle-plugin/build.gradle.kts`'s `tasks.test` block via `kettle.sbtLauncher`/`kettle.millLauncher`
system properties.

## Architecture Patterns

### Recommended Project Structure

No new module. All four items are test-only additions:

```
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/
├── SbtScratchProject.kt        # EXTEND: add writeBspExportProbe() + writeMultiFileRecompileProbe()
├── MillScratchProject.kt       # EXTEND: add writeBspExportProbe()
├── ExternalLauncher.kt         # EXTEND (maybe): a new evidence-dir property for Phase 57, mirroring
│                                #   kettle.spikeEvidence.dir (26) / kettle.deliveryEvidence.dir (27) /
│                                #   kettle.millEvidence.dir (28) / kettle.scalaCliEvidence.dir (29) —
│                                #   e.g. kettle.ergonomicsEvidence.dir, wired into build.gradle.kts
├── SbtBspExportProbeTest.kt    # NEW: METALS-01 sbt half
├── MillBspExportProbeTest.kt   # NEW: METALS-01 Mill half
└── SbtZincRecompileSetProbeTest.kt   # NEW: DELIVER-02

kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/  (or kettle-mapper/src/test — planner's call)
└── BoundsErasureGroundTruthTest.kt   # NEW (optional wrapper) — OR just a committed evidence/*.txt
                                        # transcript per the Phase 37 precedent, no test class required

.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/
├── evidence/
│   ├── 57-0X-bsp-export-sbt.txt
│   ├── 57-0X-bsp-export-mill.txt
│   ├── 57-0X-zinc-recompile-set.txt
│   ├── 57-0X-kotlinc-javap-bounds-erasure.txt
│   └── 57-0X-scalacli-release-check.txt
└── 57-VERDICT.md   # one combined verdict doc, mirroring 26-SPIKE-VERDICT.md's structure
```

### Pattern 1: Reuse the ExternalLauncher/ScratchProject harness, do not rebuild it

**What:** Every sbt/Mill probe since Phase 26 goes through exactly three files:
`ExternalLauncher.runSbt`/`runMill` (spawns the real launcher, isolates `sbt.global.base`/`COURSIER_CACHE`/
`MILL_HOME`/etc. per run), `SbtScratchProject`/`MillScratchProject` (write throwaway `build.sbt`/`build.mill`
+ source files to a JUnit `@TempDir`), and a `*ProbeTest` class that assembles a scratch project, launches
the real tool, and asserts/records the outcome.

**When to use:** For both METALS-01 (BSP export) and DELIVER-02 (Zinc recompile set) — both are "launch a
real sbt/Mill against a scratch project and inspect real output," exactly what this harness already does.

**Example (existing, read this session):**
```kotlin
// Source: kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtToolClasspathIsolationProbeTest.kt
// pattern — new probes should mirror this shape:
val isolation = ExternalLauncher.isolationRoot(tempDir.resolve("isolation"))
val projectDir = SbtScratchProject.writeIsolationProbe(tempDir.resolve("project"), ...)
val result = ExternalLauncher.runSbt(projectDir, isolation, listOf("kettleDerive"))
result.requireSuccess("isolation probe")
```

**For METALS-01**, the new writer needs the REAL `KettlePlugin`/`KettleModule` wired in (not the trivial
probe-plugin shell `writePluginShell` uses) — i.e. reuse `SbtPluginFixture`/`MillPluginFixture` (Phase 27/28's
own delivery-test fixtures, which DO wire the real published `kettle-sbt-plugin`/`kettle-mill-plugin`), not
`SbtScratchProject`'s bare isolation-probe shell. Then run `bloopInstall` (sbt) or `mill.bsp.BSP/install`
(Mill) against it and inspect the resulting `.bloop/*.json` / BSP `build-target-sources`/`resolves` output
for whether the derived (TASTY-carrying) jar or the original plain-Kotlin jar appears.

### Pattern 2: The BSP-export command shapes (measured/documented this session)

**sbt:** `bloopInstall` is an sbt-bloop-plugin task that writes `.bloop/<project>.json`, containing a
`classpath` array pointing at real jar paths — the config file itself is the observable (no need to run a
live BSP server). Alternative: `sbt --client` puts sbt into BSP server mode and speaks the BSP JSON-RPC
protocol over stdin/stdout — heavier to drive from a test, and `.bloop/*.json` is the simpler, already-
precedented observable (the repo's own `examples/consumer-showcase/.bloop/consumer-showcase.json` is a real
example of this file's shape, generated by IntelliJ's Metals/BSP integration, not by a Kettle-authored
probe). **Recommendation: probe via `bloopInstall` and read the generated `.bloop/*.json`'s `classpath`
array, not `sbt --client` BSP-protocol traffic** — same underlying classpath-resolution question, far
simpler harness.

**Mill:** `mill mill.bsp.BSP/install` writes `.bsp/mill-bsp.json` and Mill's own BSP server, when queried,
answers `buildTarget/sources`/`buildTarget/dependencySources` from Mill's normal task graph — the actual
question is whether that graph reads the OVERRIDDEN `compileClasspath`/`runClasspath` (Kettle's override
point) or re-resolves dependencies independently. `mill resolve _` / `mill show <module>.compileClasspath`
against a project with `mill.bsp.BSP/install` already run is the practical way to cross-check: if Mill's own
task graph is what BSP install snapshots (likely, since Mill's BSP server is itself implemented as ordinary
Mill tasks reading the module graph), the override DOES propagate by construction — this is a real,
falsifiable question the spike must still measure rather than assume from Mill's general "everything is a
task" architecture.

**Open question to resolve in-plan, not here:** whether `bloopInstall`'s `.bloop/*.json` classpath is
computed from `Compile / dependencyClasspath` (which `KettlePlugin`'s own KDoc says the override DOES reach)
or from a lower-level resolution report bloop's own sbt-bloop plugin re-derives independently. This is
exactly the measurement the probe exists to make — do not assume the answer from architecture alone.

### Pattern 3: Zinc recompile-set observable — debug-log recompile listing, not build success

**What:** sbt's own `-debug`/`set logLevel := Level.Debug` output includes explicit "Compiling N Scala
sources" lines naming which files Zinc chose to recompile. A simpler, version-stable alternative: run
`clean`, `compile`, record `.class` file mtimes under `target/scala-<ver>/classes`, touch/rebuild ONLY the
Kotlin dependency jar (bump its content — Kettle's own `DerivedJarCache` naming already content-hashes it),
run `compile` again, and diff `.class` mtimes — files whose mtime changed are what Zinc recompiled.

**When to use:** DELIVER-02's core proof. The multi-file fixture needs at least 3 Scala files: one that
directly calls into the Kotlin dependency's API (should recompile after a dependency bump), one that is
Kotlin-API-independent (should NOT recompile), and one that transitively depends on the first (should
recompile — proves Zinc's name-hashing propagates through the API-dependency graph, not just direct
references).

**Example (methodology, not yet in repo):**
```
// Source: this session's synthesis of PITFALLS.md Pitfall 13 + Zinc's own name-hash incremental model
1. Write a 3-file sbt consumer (DirectUser.scala calls kettle.dataenum.Money; Independent.scala calls
   nothing Kotlin; TransitiveUser.scala calls DirectUser's own API).
2. sbt clean compile; record target/scala-3.x/classes/**/*.class mtimes (baseline).
3. Bump the Kotlin dependency version (a second, API-compatible-but-content-different fixture jar --
   SbtScratchProject/LocalMavenRepoFixture's existing "publish a byte-different jar under a new/same
   coordinate" machinery is directly reusable here).
4. sbt compile (no clean); record mtimes again.
5. Diff: DirectUser.class and TransitiveUser.class mtimes MUST change; Independent.class MUST NOT.
```

**Anti-Patterns to avoid:**
- **Re-running `DerivedJarCache`'s existing cache-hit/miss test and calling it Zinc proof** — this measures
  Kettle's OWN transform-cache layer, a different, already-satisfied granularity (Pitfall 13, `PITFALLS.md`).
- **Asserting only "build succeeded"** — a build can succeed while over-recompiling the entire project; that
  is NOT what DELIVER-02 asks to be proven.

### Pattern 4: The BOUNDS erasure ground-truth spike — real kotlinc + javap transcript, no test required

**What:** Write two-to-four small `.kt` fixture files, compile them together with real `kotlinc`, dump each
resulting class with `javap -p -s -classpath out <ClassName>`, and transcribe the `descriptor:` lines into a
committed evidence file plus a verdict.

**When to use:** The shared BOUNDS-01/BOUNDS-02 ground-truth spike, ROADMAP SC4. This is a DIRECT repeat of
`.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/evidence/37-05-kotlinc-javap-erasure.txt`'s
own methodology — that evidence file has three probes (single-interface F-bound, unbounded control, ordinary
non-self-referential bound); Phase 57 needs to ADD the two-interface-bound shapes SC4 actually asks for.

**Example (methodology directly reusable, adapted for two-interface bounds):**
```kotlin
// method-level, where-clause form (Kotlin's syntax for multiple bounds on one type parameter):
interface A
interface B
object Probe4 {
    fun <T> f(t: T): T where T : A, T : B = t
}

// class-level equivalent:
class Sorter2<T> (val value: T) where T : A, T : B
```
```
$ kotlinc Probe4.kt Sorter2.kt -d out
$ javap -p -s -classpath out Probe4
$ javap -p -s -classpath out Sorter2
```
Both the method-level `f`'s descriptor and the class-level constructor/field descriptor for `T` are the
ground truth Phase 59/60 consume — record whichever bound kotlinc erases to FIRST (matching the existing
`JvmErasure.descriptorOf`/`JvmDescriptors.descriptorOf` "first bound" design per `PITFALLS.md` Pitfall 5),
not what dotc's own `erasedGlb` would independently compute for the same shape (a DIFFERENT, non-authoritative
algorithm per this project's own already-measured divergence).

**Anti-Patterns to avoid:**
- Treating dotc's `erasedGlb` as ground truth instead of real kotlinc+javap output (Pitfall 5's explicit
  warning — this exact substitution already caused a real, measured bug for the single-bound case, A7).
- Measuring only ONE of the two required shapes (method-level OR class-level) — ROADMAP SC4 requires BOTH.
- Writing any code in `JvmErasure.kt`/`JvmDescriptors.kt`/`KotlinToScala3Mapper.kt`/`Scala3TreePickler.kt` in
  this phase — the CONTEXT.md boundary is explicit: "Zero BOUNDS-shaped mapper/emitter code written here."

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Spawning sbt/Mill and capturing output | A new subprocess wrapper | `ExternalLauncher.runSbt`/`runMill` | Already handles per-run cache/home isolation, timeout, combined-stream capture, loud-failure-on-genuine-error — rebuilding it risks losing the isolation guarantees Phase 26 measured were load-bearing (e.g. `COURSIER_CACHE` isolation preventing cross-run state bleed). |
| Writing scratch sbt/Mill build files | New template strings from scratch | `SbtScratchProject`/`MillScratchProject`/`SbtPluginFixture`/`MillPluginFixture` (extend with new `write*` methods) | Already encodes the FORCED CORRECTIONS this project measured the hard way (sbt 2.x `JsonFormat` requirement, Mill's `-jvm` launcher suffix for Apple Silicon, sbt's Central-resolver-must-stay-present pitfall). |
| A shadow-Maven-repo-style "one substitution mechanism" for BSP visibility | A new cross-tool BSP abstraction | Per-tool override (mirrors `ARCHITECTURE.md`'s own METALS-01 analysis: "no shared abstraction... because BSP export is a build-tool-internal mechanism neither sbt nor Mill exposes a common API for") | Phase 26 already found (§3) that a GAV-identical shadow-repo idea intended to unify sbt/Mill/scala-cli substitution is NO-GO against coursier's own caching/checksum model — the same reasoning applies to any attempt at a shared BSP hook. |
| Publishing a byte-different dependency jar for the Zinc bump | New jar-crafting code | `LocalMavenRepoFixture` (Phase 26's shadow-repo probe already builds "a fresh, byte-divergent marker jar per run") | Directly reusable for DELIVER-02's "one-class dependency-version bump" — same underlying need (a real, differently-hashed jar at a controlled coordinate). |

**Key insight:** every piece of infrastructure this phase needs to build a probe already exists in
`kettle-gradle-plugin/src/test/.../spike/`, built and hardened across Phases 26-29. The actual net-new work
is: two or three new `write*` methods on the existing scratch-project writers, three or four new `*ProbeTest`
classes, and one combined verdict document. Treating this as "build new build-tool-integration harness" would
be scope creep against a phase whose own goal is measurement, not infrastructure.

## Common Pitfalls

### Pitfall 1: Proving transform-cache invalidation instead of Zinc's own recompile set (DELIVER-02)
**What goes wrong:** A test that bumps a dependency and asserts "the build succeeded and `DerivedJarCache`
shows a fresh entry" looks like it proves DELIVER-02 but actually re-proves the ALREADY-SATISFIED, narrower
transform-cache claim.
**Why it happens:** Both observations are downstream of the same triggering event (a version bump) and both
are typically checked indirectly via build success.
**How to avoid:** Assert directly on Zinc's own recompile set (debug-log listing or `.class` mtime diff
across a 3+-file project where only some files transitively depend on the changed API) — see Pattern 3.
**Warning signs:** A DELIVER-02 "proof" whose only new assertion is about `DerivedJarCache`/cache-hit
behavior, with no per-file recompile assertion.
**Phase to address:** This phase (57), designing the observable correctly IS the whole task — no production
code risk, all risk is in getting the measurement design right.

### Pitfall 2: METALS-01 probe against the wrong plugin fixture
**What goes wrong:** Running `bloopInstall`/`mill.bsp.BSP/install` against `SbtScratchProject`'s bare
isolation-probe shell (which does NOT wire the real `KettlePlugin`/`KettleModule`) proves nothing about
whether the REAL override propagates to BSP export.
**Why it happens:** `SbtScratchProject`'s existing writers are for isolation/major-version/shadow-repo
probes, not for exercising the real, published plugin.
**How to avoid:** Use `SbtPluginFixture`/`MillPluginFixture` (Phase 27/28's real-plugin delivery fixtures,
already wiring `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` against a real Kotlin dependency)
as the base for the BSP probe, not `SbtScratchProject`'s isolation-only shells.
**Warning signs:** A probe writer that doesn't reference `KettlePlugin`/`kettle-sbt-plugin` or
`KettleModule`/`kettle-mill-plugin` at all.
**Phase to address:** This phase (57).

### Pitfall 3: Treating dotc's erasedGlb as ground truth for the BOUNDS spike
**What goes wrong:** Computing what Scala 3's own multi-interface-bound erasure algorithm (`erasedGlb`)
would produce and treating THAT as the target, instead of real kotlinc-compiled bytecode.
**Why it happens:** It's tempting to reason from Scala-side semantics since the forwarder is Scala-facing;
but the forwarder must match the REAL Kotlin method that exists on the JVM, not a symmetric Scala-side
convention — and this exact substitution already caused the single-bound A7 bug (`PITFALLS.md` Pitfall 5).
**How to avoid:** `kotlinc` + `javap -p -s`, exactly as Pattern 4 describes; never derive the target
descriptor from dotc source reading alone.
**Warning signs:** A "ground truth" evidence file with no `$ javap` transcript in it.
**Phase to address:** This phase (57) — this IS the whole point of the spike.

### Pitfall 4: Missing one of the two required BOUNDS shapes
**What goes wrong:** Measuring only the method-level two-interface-bound shape (natural, since kotlin-
stdlib's `sorted()` gives a real-world single-bound precedent to reach for) and skipping the class-level
shape, leaving BOUNDS-01 (class-level) under-measured for Phase 59/60.
**Why it happens:** No real published Kotlin library exercises the ALL-interface class-level intersection
bound (`FEATURES.md` confirms this — only a purpose-built fixture can exercise it), so it's easy to reach
only for the more-obviously-motivated method-level case.
**How to avoid:** ROADMAP SC4 explicitly requires "method-level AND class-level" — treat both as mandatory
deliverables of the same spike, not "method-level now, class-level later if time permits."
**Phase to address:** This phase (57).

### Pitfall 5: SCALACLI-02's check going stale between research and phase execution
**What goes wrong:** This research's dated check (2026-09-28, v1.17.1) could be superseded if scala-cli
ships a release between now and when Phase 57 actually executes/closes, given scala-cli's frequent release
cadence (`ARCHITECTURE.md` already flags this: "worth one WebSearch-style external check at phase-planning
time, given scala-cli ships frequently").
**Why it happens:** Research and execution are not simultaneous.
**How to avoid:** The closing plan for this phase should RE-CHECK (not just cite this research doc) scala-cli's
release notes at execution time, recording ITS OWN date — cheap (one WebFetch), and matches this project's
own "measured, not assumed" discipline for anything time-sensitive.
**Phase to address:** This phase (57), specifically its closing/verdict plan.

## Code Examples

### The real KettleClasspathOverride substitution point (sbt) — what the BSP probe must determine bypasses or doesn't
```scala
// Source: kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala (read this session)
private def scopedOverride(config: Configuration): Setting[_] =
  config / managedClasspath := {
    val raw = Classpaths.managedJars(config, classpathTypes.value, update.value)
    KettleClasspathOverride.substitute(entries = raw, ...)
  }
// KDoc's own measured finding: overriding only `dependencyClasspath` compiled but did NOT reach `run`'s
// forked classpath (a SEPARATE task pair, `fullClasspathAsJars`/`dependencyClasspathAsJars`, reads
// `externalDependencyClasspath`/`managedClasspath` directly). `managedClasspath` was chosen specifically
// because it is the common input both compile AND run resolve from. Bloop's own sbt-bloop plugin may or
// may not read from this same common point -- that is exactly what the spike measures.
```

### The real KettleClasspathOverride substitution point (Mill)
```scala
// Source: kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala (read this session)
override def runClasspath: T[Seq[PathRef]] = Task {
  val dest = Task.dest
  super.runClasspath().map { pr => /* substitute derived jar, PathRef must live under dest */ }
}
// Mill's BSP server is itself implemented as ordinary Mill tasks reading the module graph -- whether
// `mill.bsp.BSP/install`'s own snapshot reads THIS override point or re-resolves independently is the
// concrete, falsifiable question.
```

### Existing real BSP artifact already in this repo (reference for what a real export looks like)
```json
// Source: examples/consumer-showcase/.bsp/sbt.json (generated by a real bloopInstall/Metals run,
// already on disk in this repo -- NOT produced by a Kettle-authored probe, but proof the mechanism
// works end-to-end in this environment)
{"name":"sbt","version":"1.10.7","bspVersion":"2.1.0-M1","languages":["scala"], ...}
```

### The Phase 37 kotlinc+javap ground-truth methodology (direct precedent for the BOUNDS spike)
```
// Source: .planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/evidence/37-05-kotlinc-javap-erasure.txt
$ kotlinc Probe.kt Probe2.kt Probe3.kt -d out
$ javap -p -s -classpath out Probe
  public final <T extends java.lang.Comparable<? super T>> T maxOf(T, T);
    descriptor: (Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| scala-cli TSPIKE-02 (v1.3, ~2026-09-06) found no post-resolution extension point | Re-confirmed 2026-09-28: latest release v1.17.1 (2026-09-17), still no such extension point across the visible recent-release window | This session | SCALACLI-02 stays explicitly out of scope, now with a fresh date on record rather than an 8-month-stale citation |

**Deprecated/outdated:** Nothing in this phase's domain has been deprecated — this phase re-verifies
previously-settled findings rather than tracking a moving target (except scala-cli's release cadence itself,
Pitfall 5 above).

## Open Questions

1. **Does sbt's `bloopInstall` read `managedClasspath` (the override point) or re-derive its own resolution report?**
   - What we know: `KettlePlugin`'s own KDoc records that `run`'s fork path uses a DIFFERENT derived-task
     chain than `compile`, and that `managedClasspath` was chosen as the common ancestor of both. Bloop's
     own sbt-bloop plugin is a THIRD consumer whose exact resolution path was not read this session.
   - What's unclear: whether sbt-bloop's `bloopConfig`/`bloopInstall` task reads `Compile / managedClasspath`,
     `Compile / externalDependencyClasspath`, or invokes `update`/Ivy resolution independently of any of
     Kettle's override points.
   - Recommendation: this is exactly the spike's job — write the probe, run real `bloopInstall`, inspect
     the generated `.bloop/*.json`'s `classpath` array for the derived vs. original jar path. Do not
     pre-decide the answer at planning time.

2. **Does Mill's BSP export snapshot the overridden `runClasspath`/`compileClasspath` or Mill's default resolution?**
   - What we know: Mill's own architecture treats BSP support as ordinary Mill tasks over the module graph,
     which suggests the override (itself just another task override) WOULD propagate by construction.
   - What's unclear: whether `mill.bsp.BSP/install`'s own implementation queries `compileClasspath`/
     `runClasspath` directly, or a lower-level dependency-resolution report Mill computes once and shares.
   - Recommendation: measure via `mill mill.bsp.BSP/install` then `mill show <module>.compileClasspath`
     cross-check, same as Pattern 2 describes. Do not assume "Mill is task-based, so it must propagate."

3. **Which exact Zinc observable is most stable across sbt/Zinc versions — debug-log recompile listing, or `.class` mtime diff?**
   - What we know: both are real, both have been used in sbt/Zinc tooling generally; neither is currently
     wired into this repo's own harness.
   - What's unclear: whether sbt 1.10.7's debug log format for "recompiling N sources" is stable/parseable
     enough for an assertion, vs. the simpler but coarser mtime-diff approach.
   - Recommendation: try the debug-log approach first (more directly "Zinc's own" observable, matching the
     ROADMAP wording precisely); fall back to `.class` mtime diff if the log format proves fragile to parse.
     Either satisfies the ROADMAP's "not build success alone" bar.

4. **Class-level two-interface-bound Kotlin syntax: `where T : A, T : B` vs. inline `<T : A, T : B>`?**
   - What we know: Kotlin's `where`-clause form is confirmed valid for both functions and classes (used
     identically in Phase 37's own method-level probe). Kotlin does NOT support `<T : A, T : B>` inline
     bound-list syntax the way Java or a hypothetical Scala 3 `T : A & B` might read — Kotlin requires
     `where` for multiple bounds on one type parameter, at both function and class level.
   - What's unclear: nothing further needed — this is a straightforward Kotlin-syntax confirmation, not a
     real open question; included here so the implementing plan doesn't waste time re-deriving it.
   - Recommendation: use `where T : A, T : B` for both the method-level and class-level fixtures.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), Kotlin — `kettle-gradle-plugin`'s existing `spike` test package |
| Config file | `kettle-gradle-plugin/build.gradle.kts` `tasks.test` block (existing `systemProperty` wiring for launcher paths + evidence dirs; extend with one new evidence-dir property for Phase 57) |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*Bsp*" --tests "dev.kettle.gradle.spike.*Zinc*"` |
| Full suite command | `./gradlew check --rerun-tasks --continue` (both Scala matrix legs, per this project's own `scripts/blanket-gate.sh` convention — see Phase 46/55's own gate precedent) |

### Phase Requirement → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| METALS-01 (sbt leg) | `bloopInstall` against a real `kettle-sbt-plugin`-wired scratch project; `.bloop/*.json` classpath inspected for derived vs. original jar | integration (real sbt subprocess) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtBspExportProbeTest"` | ❌ Wave 0 — new file |
| METALS-01 (Mill leg) | `mill.bsp.BSP/install` against a real `kettle-mill-plugin`-wired scratch project; cross-checked against `compileClasspath`/`runClasspath` | integration (real Mill subprocess) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillBspExportProbeTest"` | ❌ Wave 0 — new file |
| DELIVER-02 | Multi-file sbt consumer, one-class dependency bump, Zinc's own recompile set observed (debug-log or mtime-diff) | integration (real sbt subprocess) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtZincRecompileSetProbeTest"` | ❌ Wave 0 — new file |
| SCALACLI-02 | Dated release-notes check (WebFetch/manual), recorded in verdict — not a JUnit test | manual-only (justified: a network doc check has no meaningful automated repro inside this repo's test suite; the date and finding are what's recorded, matching TSPIKE-02's own precedent) | n/a | n/a |
| (shared) BOUNDS erasure spike | Real `kotlinc`+`javap` transcript for two-interface-bound method-level and class-level fixtures | manual-only OR thin GroundTruthTest wrapper (planner's discretion; Phase 37's own precedent used NO test class, just a committed evidence transcript) | If wrapped: `./gradlew :kettle-tasty-emitter:test --tests "*BoundsErasureGroundTruthTest*"`; if not: re-run the committed `kotlinc`/`javap` commands directly | ❌ Wave 0 if wrapped as a test; evidence file either way |

### Sampling Rate
- **Per task commit:** the specific new `*ProbeTest`/evidence-producing command for that task only.
- **Per wave merge:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` (whole
  spike package, both new and pre-existing Phase 26-29 probes, confirming no regression to the shared
  harness files this phase extends).
- **Phase gate:** `./gradlew check --rerun-tasks --continue` both Scala legs before `/gsd:verify-work`,
  per this project's own established blanket-gate convention (Phase 46/55/56 precedent) — even though this
  phase's own production-code footprint should be zero or near-zero, the gate confirms the shared harness
  extensions (`SbtScratchProject.kt`/`MillScratchProject.kt`/`ExternalLauncher.kt`) didn't regress any
  PRE-EXISTING Phase 26-29 probe.

### Wave 0 Gaps
- [ ] `SbtBspExportProbeTest.kt` — covers METALS-01 (sbt leg)
- [ ] `MillBspExportProbeTest.kt` — covers METALS-01 (Mill leg)
- [ ] `SbtZincRecompileSetProbeTest.kt` — covers DELIVER-02
- [ ] `SbtScratchProject.writeBspExportProbe()` / reuse of `SbtPluginFixture` — shared fixture for METALS-01 sbt leg
- [ ] `MillScratchProject.writeBspExportProbe()` / reuse of `MillPluginFixture` — shared fixture for METALS-01 Mill leg
- [ ] A new multi-file sbt scratch-project writer (3+ files: direct/independent/transitive Kotlin-API users) — DELIVER-02
- [ ] A new evidence-dir system property (e.g. `kettle.ergonomicsEvidence.dir`) wired into
      `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test`, mirroring the existing per-phase evidence-dir
      pattern (26/27/28/29) — needed before any probe can call a `recordXEvidence` helper
- [ ] Two-to-four small `.kt` fixture files for the BOUNDS erasure spike (method-level two-interface-bound,
      class-level two-interface-bound, plus optional negative controls mirroring Phase 37's own three-probe
      shape) — not yet in the repo

## Sources

### Primary (HIGH confidence)
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala` (read in full this session)
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala` (read in full this session — the
  `dependencyClasspath`-vs-`managedClasspath` forced correction is directly load-bearing for METALS-01)
- `kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala` (read in full this session)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt` (read in full this session)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt` (read in full this session)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillScratchProject.kt` (read in full this session)
- `kettle-gradle-plugin/build.gradle.kts` (grepped this session for evidence-dir/system-property wiring pattern)
- `examples/consumer-showcase/build.sbt`, `.bsp/sbt.json`, `.bloop/*.json`, `src/main/scala/*.scala` (read/inspected this session)
- `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` (read in full)
- `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/26-CONTEXT.md` (read in full)
- `.planning/milestones/v1.6-phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/46-VERDICT.md` (read in full)
- `.planning/milestones/v1.6-phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/46-GATE-EVIDENCE.md` (read in full)
- `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/evidence/37-05-kotlinc-javap-erasure.txt` (read in full — direct methodology precedent)
- `.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-05-PLAN.md` (read this session)
- `.planning/milestones/v1.7-phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md` (read in full — verdict-doc format precedent)
- `.planning/research/ARCHITECTURE.md` §§1-5, 12 (read this session)
- `.planning/research/PITFALLS.md` Pitfalls 5, 6, 7, 13 (read this session)
- `.planning/research/FEATURES.md` (grepped/read relevant sections this session)
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 57 section), `.planning/STATE.md` (current position), `57-CONTEXT.md` (all read in full this session)

### Secondary (MEDIUM confidence)
- GitHub `VirtusLab/scala-cli` releases page (WebFetch, 2026-09-28) — v1.17.1 (2026-09-17), no post-resolution
  extension point found in visible recent release notes back through v1.12.2

### Tertiary (LOW confidence)
None — every claim above is grounded in a directly-read source file or a same-session live check.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — every tool is already installed/pinned in this repo, no new dependency
- Architecture (harness reuse): HIGH — every reused file was read in full this session
- METALS-01 exact BSP behavior: MEDIUM — the override mechanism and risk are HIGH-confidence (directly
  read), but whether `bloopInstall`/`mill.bsp.BSP/install` actually bypass it is explicitly UNMEASURED
  (that's the spike's job, not something research can pre-answer without running the probe)
- DELIVER-02 exact Zinc observable: MEDIUM — the mechanism/risk is HIGH-confidence (`PITFALLS.md` Pitfall
  13), but the exact debug-log-vs-mtime-diff choice is a planning-time decision, not yet measured
- SCALACLI-02: HIGH — directly, freshly checked this session against the authoritative GitHub releases page
- BOUNDS erasure spike: HIGH — direct methodology precedent already proven in this exact repo (Phase 37)

**Research date:** 2026-09-28
**Valid until:** ~7 days for the SCALACLI-02 dated check specifically (scala-cli ships frequently — Pitfall
5 above; re-check at execution time), ~30 days for everything else (stable, already-shipped mechanisms).
