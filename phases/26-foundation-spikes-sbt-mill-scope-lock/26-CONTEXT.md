# Phase 26: Foundation Spikes — sbt/Mill Scope-Lock — Context

**Gathered:** 2026-09-07
**Status:** Ready for planning
**Source:** Authored autonomously (standing milestone-lifecycle autonomy grant). Grounded in
`.planning/research/SUMMARY.md` / `STACK.md` / `ARCHITECTURE.md` / `PITFALLS.md` (v1.3 research,
2026-09-06) and a live environment probe (2026-09-07, see Environment facts below).

<domain>
## Phase Boundary

Phase 26 is a MEASUREMENT + PROTOTYPE spike, near-zero production code — the v1.3 analogue of v1.2's
Phase 19 (`CSPIKE-01`) and v1.1's Phase 11 Row-27 spike. It resolves three unknowns with real, measured
scratch-project probes BEFORE any sbt/Mill delivery code is written in Phases 27/28:

1. **Tool-classpath isolation** — can a real sbt plugin (and, if probed, a real Mill module) invoke
   `kettle-consumer`'s CLI out-of-process WITHOUT `kettle-consumer`'s own transitive deps (ASM,
   `kotlin-metadata-jvm`, `tasty-core`-adjacent) leaking onto the host build's classpath or a neighbouring
   plugin's classpath? Gradle solved this with `detachedConfiguration` + `ExecOperations.javaexec`; sbt has
   no `detachedConfiguration` equivalent (`PITFALLS.md` #2/#5), Mill's `Task.Worker` lives inside its
   daemon. The candidate sbt pattern is a synthetic `extraProjects` sub-project (eed3si9n's
   sbt-plugin-classpath-isolation post) + a genuine forked subprocess — MEASURED here, not assumed.
2. **sbt major-version scope** — sbt 1.x plugins compile against Scala 2.12, sbt 2.x plugins against Scala
   3.x, and `SUMMARY.md`/`STACK.md` say one artifact cannot serve both. CONFIRM OR REFUTE with evidence,
   then LOCK which major(s) v1.3's Phase 27 targets (working recommendation from research: sbt 1.x /
   `1.13.0`-line as primary; sbt 2.x secondary/stretch via `sbt2-compat` — but the spike's measurement
   overrides the recommendation).
3. **Shadow-Maven-repo feasibility** — `ARCHITECTURE.md`/`SUMMARY.md` float a "GAV-identical shadow Maven
   repository" idea: pre-resolve the plain Kotlin dep, derive its jar, publish the derived jar to a local
   repo under the SAME group:artifact:version, prepend that repo so the build resolves the derived jar
   transparently — potentially ONE substitution mechanism shared across sbt/Mill/scala-cli instead of three
   task/target overrides. Probe it against at least one tool. A "NO — coursier checksum verification / eager
   POM caching kills it" (`PITFALLS.md` #3) is a fully acceptable, valid outcome that simply confirms
   Phases 27/28 each need their own task/target override.

Explicitly NOT in scope for Phase 26: any `kettle-sbt-plugin` / `kettle-mill-plugin` production module
(those are Phases 27/28); any change to `kettle-consumer` / `kettle-consumer-support` / the five frozen
`src/main` modules; validating Kotlin fidelity (closed v1.0-v1.2); a scala-cli probe (Phase 29 is docs-only,
scala-cli has no extension point — `PITFALLS.md` #4).
</domain>

<decisions>
## Implementation Decisions

### Environment facts (measured 2026-09-07 on this machine)

- `sbt` IS installed: `/opt/homebrew/bin/sbt`, launcher version `1.10.7`. The launcher runs whatever sbt
  version a scratch project's `project/build.properties` pins (`sbt.version=...`), so the spike can target
  `1.10.7`, `1.13.x`, or `2.0.x` by pinning it there — no separate install needed.
- `mill` IS installed: `/opt/homebrew/bin/mill`, version `0.12.5`. NOTE: this is the Mill 0.12 line, NOT
  the `1.1.8` `STACK.md` cites as current. Mill's own bootstrap script (`./mill` wrapper with a version
  pin) can fetch any version. The spike must DECIDE and RECORD: probe against the installed `0.12.5`, or
  bootstrap a 1.x — and whether the `compileClasspath`/`runClasspath` override idiom differs between them
  (this affects Phase 28's scope).
- `cs` / `coursier` are NOT on PATH. sbt and Mill each bundle their own coursier; the shadow-repo probe
  must use whatever each tool ships, or invoke coursier via `sbt`/`mill`'s own resolution, not a standalone
  `cs` binary.
- Java `21.0.10` (Homebrew). Both tools run on it.

### Where the spike's scratch projects and probes live

- New disposable fixtures + a JUnit driver test in an EXISTING test source set — the `kettle-gradle-plugin`
  or `kettle-testkit` test tree (planner's call; `kettle-gradle-plugin/src/test` already runs nested
  `GradleRunner` builds and shells out, so a nested `ProcessBuilder`/`sbt`/`mill` invocation fits the same
  shape). Do NOT create a new production Gradle module for scratch code.
- The scratch sbt/Mill projects themselves are written to a JUnit `@TempDir` (or `spikes/` under the repo
  root, git-ignored) by the driver, mirroring how `KettleConsumerSampleProject` (Phase 23) writes a nested
  Gradle project. They are throwaway — never published, never a real module.
- The driver shells out to the REAL `sbt` / `mill` launchers (absolute paths or PATH lookup), with a
  generous timeout and `-Dsbt.ci=true` / offline-friendly flags where possible. First run downloads
  toolchains — allow for it. If a probe genuinely cannot run in this environment (no network, tool
  bootstrap fails), that is itself a recorded finding, not a silent skip.

### Verdict documents (the phase's real deliverable)

- **One combined `26-SPIKE-VERDICT.md`**, mirroring `19-SPIKE-VERDICT.md`'s structure (numbered sections,
  each with measured evidence attached). Sections:
  1. **Tool-classpath isolation** — the sbt `extraProjects`-or-equivalent probe: the resolved classpath of
     the scratch sbt build inspected, with a PASS/FAIL on "ASM / kotlin-metadata-jvm absent from the host
     project's and a neighbouring plugin's classpath". If FAIL: the mitigation (what Phase 27 must do
     instead). Mill isolation probed too if cheap; otherwise a documented "deferred to Phase 28 planning
     with the following specific question".
  2. **sbt major-version scope-lock** — CONFIRMED/REFUTED on 1.x↔2.x plugin mutual incompatibility (build
     both a trivial 1.x-targeted and 2.x-targeted plugin shell, or cite the exact compile error), then the
     LOCKED decision: `v1.3 Phase 27 targets sbt <major(s)>` with the measured reason.
  3. **Shadow-Maven-repo feasibility** — the probe against >= 1 tool: did a GAV-identical derived jar in a
     prepended local repo actually get resolved in place of the original? GO or NO-GO, with the specific
     blocker if NO-GO (coursier checksum? eager cache? something else). If NO-GO: explicit confirmation
     that Phases 27/28 proceed with separate task/target overrides (the research default).
  4. **Phase 27 / Phase 28 scoping check** — re-read `SBT-01..04` and `MILL-01..03` against sections 1-3's
     verdicts; note any requirement that section 1-3 findings make harder / easier / needs rewording, so
     the two implementation phases start planning from an accurate base.

### Mill version decision (fold into the verdict)

The spike RECORDS which Mill line (`0.12.5` installed vs a bootstrapped `1.x`) Phase 28 will target and
why — a real decision this phase must make, not defer. Default lean: whichever the installed `0.12.5` can
demonstrate the `compileClasspath`/`runClasspath` override on with the least ceremony, unless the override
idiom is materially cleaner on 1.x.

### Claude's Discretion

- Exact scratch-project contents (a minimal Scala 3 build depending on one plain Kotlin jar — reuse
  `kettle-testkit`'s existing `dataEnumSealedFixture` or `coreFixture` jar as that dependency where a real
  jar is needed).
- Whether the isolation probe uses a real (trivial) sbt plugin built on the fly or just an sbt build that
  resolves `kettle-consumer` into an isolated configuration and inspects the result.
- How many plans (likely 2-3: an sbt-isolation + major-scope plan, a shadow-repo plan, and a closing
  verdict/scoping-check plan — or fold the closing check into the last spike plan).
- Whether to probe Mill isolation now or defer it to Phase 28 planning with a specific recorded question
  (cheap → do it now; expensive → defer with the question written down).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Research (the source of every claim this phase is testing)
- `.planning/research/SUMMARY.md` — §"Critical Pitfalls" (1: sbt major split; 2: classloader leak; 3:
  coursier fights shadow-repo; 5: `run`-task sandbox is not isolation), §"Architecture Approach" (the
  shadow-repo idea), §"Research Flags" (Phase 2/26 explicitly flagged as needing a real measured spike).
- `.planning/research/STACK.md` — the exact sbt `AutoPlugin` / `dependencyClasspath` override mechanism,
  the sbt 1.x vs 2.x classpath-type difference (`HashedVirtualFileRef`), the `sbt2-compat` note, the Mill
  `compileClasspath`/`runClasspath` target-override idiom + `PathRef` hashing.
- `.planning/research/PITFALLS.md` — the full pitfall table with phase-topic mapping; #1-#5 all land on
  this phase.
- `.planning/research/ARCHITECTURE.md` — per-tool integration shape + the shadow-repo "open feasibility
  question" it flags for exactly this spike.

### The Phase 19 precedent this phase mirrors
- `.planning/milestones/v1.2-phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` — the
  verdict-document structure to mirror (numbered sections, `## Verdict: GO` / measured evidence per
  section).
- `.planning/milestones/v1.2-phases/19-consumer-side-feasibility-spike/19-01-PLAN.md` through `19-04` —
  how a measurement-spike phase is planned (near-zero production code, `requirements: []` on every plan
  except the closing one, ground-truth `*ProbeTest` / `*GroundTruthTest` naming).

### The CLI contract the isolation probe invokes
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` — `ConsumerMain <plainJar> <outJar>
  [classpathRoot...]`, frozen. The spike invokes it exactly as `KettleDerivedJarTransform` does.
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt` +
  `.../consumer/KettleDerivedJarTransform.kt` — how the Gradle layer resolves the tool classpath by Maven
  coordinate (`detachedConfiguration` on `dev.kettle:kettle-consumer:$KETTLE_VERSION`) and forks — the
  reference the sbt/Mill probes are trying to replicate isolation-equivalently.
- `kettle-consumer-support` (Phase 25, just shipped) — `KotlinJarClassifier` + `DerivedJarCache`; the
  isolation probe can reference these as the "shared support jar a sbt/Mill plugin would also depend on".

</canonical_refs>

<specifics>
## Specific Ideas

- ROADMAP SC1 is explicit: a "resolved classpath inspected to confirm `kettle-consumer`'s own tool
  dependencies … do NOT leak". The concrete falsifiable check: dump the scratch sbt build's
  `Compile / dependencyClasspath` (or `show fullClasspath`) and grep it for `asm`, `kotlin-metadata`,
  `tasty` — must be ABSENT.
- ROADMAP SC2/SC3 each demand a WRITTEN verdict backed by a measured probe, "not documentation citations
  alone" — a probe that fails to run is a finding to record, not a reason to fall back to citing docs.
- The "refuse more, scope less" spirit applies: if the shadow-repo probe is NO-GO and the sbt-2.x probe is
  messy, LOCKING v1.3 to "sbt 1.x + Mill, separate overrides, scala-cli docs-only" is a perfectly good
  Phase 26 outcome — narrower and measured beats broad and assumed.

</specifics>

<deferred>
## Deferred Ideas

- Any actual `kettle-sbt-plugin` / `kettle-mill-plugin` code — Phases 27 / 28.
- A scala-cli probe — Phase 29 is documentation-only (scala-cli has no post-resolution hook; measured
  finding, not a gap).
- sbt 2.x as a first-class parallel target — only if section 2's probe says it's cheap; otherwise a v1.4+
  candidate recorded in the verdict.
- Metals/BSP-visible-derived-symbols behaviour — `.planning/REQUIREMENTS.md` v2 section (`METALS-01`).

</deferred>

---

*Phase: 26-foundation-spikes-sbt-mill-scope-lock*
*Context authored: 2026-09-07 (autonomous, standing milestone-lifecycle authority)*
