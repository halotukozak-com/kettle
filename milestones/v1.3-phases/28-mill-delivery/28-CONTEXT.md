# Phase 28: Mill Delivery — Context

**Gathered:** 2026-09-08
**Status:** Ready for planning
**Source:** Authored autonomously (standing milestone-lifecycle autonomy grant). Grounded in
`.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` (the phase's own
scope-lock deliverable — measured, not assumed) and `.planning/research/{STACK,ARCHITECTURE,PITFALLS}.md`
(v1.3 domain research, 2026-09-06). Mirrors `.planning/phases/27-sbt-delivery/27-CONTEXT.md`'s structure and
discipline — Phase 27 shipped and closed 2026-09-08 (`27-GATE-EVIDENCE.md`), giving this phase a real sister
delivery layer to mirror in SHAPE, never in code (different language, different build-tool API entirely).

<domain>
## Phase Boundary

Phase 28 builds `kettle-mill-plugin`: a Scala 3 Mill module gets the same delivery bar sbt just shipped —
mixing in one trait automatically substitutes plain Kotlin `mvnDeps` with Kettle-derived jars on both
`compileClasspath` and `runClasspath` targets. It is a PRODUCTION delivery layer, not a spike — Phase 26
already measured and locked most of the foundational unknowns, but **one is explicitly still open and is
now part of THIS phase's own scope**, unlike Phase 27 where everything was settled going in:

- **Mill line, already DECIDED (26-SPIKE-VERDICT.md §3):** `MILL LINE FOR PHASE 28 = 1.0.6` — the 1.x
  `repositoriesTask` + `Task {}`/`PathRef(Task.dest)` override idiom compiled and ran unmodified from the
  Phase 26 spike template on a real bootstrapped 1.0.6. The installed Homebrew `mill` (0.12.5) does NOT
  self-bootstrap other pinned versions; the genuine self-bootstrapping launcher is
  `com.lihaoyi:mill-dist:1.0.6`, and `.mill-version` must be pinned `1.0.6-jvm` (not bare `1.0.6`) — the
  default native-image `mac-amd64` launcher aborts under Rosetta on this Apple-Silicon dev machine's x86_64
  test JVM (missing AVX2 etc.); the `-jvm` suffix selects Mill's plain-JVM distribution instead, same API.
- **`compileClasspath`/`runClasspath` override mechanism, already measured working
  (26-SPIKE-VERDICT.md §3):** `override def runClasspath: T[Seq[PathRef]] = Task { ... }` returning
  `PathRef`s pointing into `Task.dest` (never a bare `os.Path`, never a coursier-cache path — PITFALLS #7:
  a non-`Task.dest` `PathRef` silently drops the file from Mill's own cache) compiled and ran on real Mill
  1.0.6; `show probe.runClasspath` returned well-formed JSON with the derived entry's `PathRef` correctly
  scoped. This is MILL-02's measured-working template, not a from-scratch design.
- **Shared substitution mechanism, already ruled out (26-SPIKE-VERDICT.md §3, NO-GO, carried from sbt's
  finding):** the GAV-identical shadow-Maven-repo idea does not survive a warm coursier cache. `CONFIRMED:
  Phases 27 and 28 each implement their own classpath-task / target override.` — this phase implements
  Mill's own `compileClasspath`/`runClasspath` `T[Seq[PathRef]]` override (26-RESEARCH Pattern 4), not a
  shared repo trick.
- **The Mill-isolation question is EXPLICITLY NOT settled — it is NOW part of MILL-01's own scope
  (26-SPIKE-VERDICT.md §1 "Deferred to Phase 28", §4 MILL-01 row, verbatim):** *"Does a forked
  `os.proc`/`Jvm.callProcess` invocation of `ConsumerMain` from a Mill task keep ASM/`kotlin-metadata-jvm`
  out of the Mill daemon's classloader, given a conflicting version present as another module's `mvnDeps`?"*
  Phase 26 measured this for sbt (PASS, via a hidden Ivy config + genuine `Fork.java` subprocess) but never
  ran the equivalent hostile-neighbor / classloader-isolation probe against Mill. **This phase must answer
  it with real measurement before MILL-01 can be considered proven the way SBT-03 already is** — budget
  explicit isolation-measurement work as PART of MILL-01's scope, not a separate later spike. This is the
  one genuine "we don't yet know" this phase carries that Phase 27 did not.

**Do not re-measure what 26-SPIKE-VERDICT.md §3 already measured** (the Mill line, the `PathRef`/`Task.dest`
override mechanics) — but DO budget real measurement time for the isolation question above; it is a named,
owned gap, not a settled fact to assume.

Explicitly NOT in scope for Phase 28: scala-cli (Phase 29); any change to the frozen boundary (`kettle-model`
/ `kettle-mapper` / `kettle-tasty-emitter` / `kettle-metadata-frontend` / `kettle-consumer` /
`kettle-consumer-support`'s own `src/main`, plus `kettle-gradle-plugin/src/main` and — now that it exists —
`kettle-sbt-plugin/src/main/scala` too, no exception, v1.3's frozen boundary rule applies to every module
that existed before this phase began); Mill's own remote/persistent caching mechanics beyond what MILL-02
requires (no new remote-cache infrastructure).
</domain>

<decisions>
## Implementation Decisions

### Module structure and build mechanics

- **New module: `kettle-mill-plugin/`**, mirroring `kettle-sbt-plugin/`'s placement pattern: it sits
  alongside the other modules at repo root but is **NOT added to `settings.gradle.kts`'s `include(...)`
  list** — same reasoning as the sbt module (this repo's Gradle build has no Scala-compilation support at
  all, and dogfooding the target build tool for its own plugin module is the established v1.3 pattern).
  **Unlike the sbt module, this is a WEAKER constraint, not a forced one** — per `STACK.md`'s Context7-sourced
  finding, *"Mill plugins are ordinary JVM libraries ... loaded as any other external dependency"* via a
  `//| mvnDeps` header-import (no sbt-style cross-version-suffixed publishing convention exists for Mill).
  This means the concrete build/publish mechanics for `kettle-mill-plugin` itself are a genuine planning
  decision, not a forced default the way sbt's Ivy convention was — **research this concretely during
  planning** rather than assuming a self-hosted `build.mill` is required. The strong precedent-based default
  (mirror `kettle-sbt-plugin`, dogfood Mill 1.0.6 to build its own plugin module) should be the fallback if
  research finds no better option, but do not lock it here.
- **Depends on `dev.kettle:kettle-consumer` and `dev.kettle:kettle-consumer-support` by Maven coordinate
  only**, resolved via Mill's own `mill.scalalib.CoursierModule`/`defaultResolver` task (STACK.md — "the Mill
  analogue of sbt's hidden-configuration trick and Gradle's `detachedConfiguration`") — never a Mill
  intra-repo module dependency (there isn't one to make; `kettle-mill-plugin` lives outside the Mill-unaware
  Gradle build the way `kettle-sbt-plugin` does). Confirm during planning research whether
  `kettle-consumer-support` needs the SAME tool-classpath isolation treatment as `kettle-consumer` (sbt's
  answer was NO — `kettle-consumer-support` is a real compile dependency of `kettle-sbt-plugin`, only
  `kettle-consumer` is coordinate-only tool-scoped data) or whether Mill's model changes that answer.
- **Mill's own idiom is per-module trait mixing, NOT a global auto-trigger** (ARCHITECTURE.md, flagged
  explicitly as a real UX gap vs. Gradle's/sbt's "apply once" story): a user adds `with KettleModule` to
  EVERY Scala module in their `build.mill`, not once project-wide the way sbt's `AutoPlugin` with
  `trigger = allRequirements` auto-covers every subproject. ROADMAP's MILL-01 wording ("one header-import
  line + one trait mixin") already reflects this per-module reality — do not silently reinterpret it as a
  project-wide auto-apply the way SBT-01 was; document the per-module requirement plainly in the module's
  own usage docs and in the eventual gate evidence, it is not a shortcoming to hide.

### Caching (MILL-02)

- **Prefer Mill's own Target-caching over a hand-rolled cache** (STACK.md, ARCHITECTURE.md) — Mill's
  evaluator caches every `Task`'s result keyed on the hash of its inputs, and `PathRef` already hashes by
  disk content, so overriding `compileClasspath`/`runClasspath` as `T[Seq[PathRef]]` is automatically
  cache-correct with no extra ceremony IF each derived-jar-producing sub-step is itself a Mill `Task`. The
  DERIVATION step still goes through `kettle-consumer-support`'s existing `DerivedJarCache` (Phase 25) the
  same way sbt's does — Mill's task cache answers "does this Mill build need to re-run the override at all",
  `DerivedJarCache` answers "has this exact `(jar content hash, Kettle version, Scala version)` already been
  derived, ever, by any build" — the two are complementary layers, not a choice between them (mirrors SBT-02's
  same DerivedJarCache-is-the-real-cache framing).
- **Per-artifact cache granularity requires decomposing into one Mill `Task` per resolved jar**, not one
  monolithic task mapping over the whole classpath (STACK.md: a single task hashes its ENTIRE returned
  `Seq[PathRef]`, so any one upstream dependency changing re-triggers the WHOLE task body even though
  `DerivedJarCache` would still skip the actual re-derivation work). Decide the concrete decomposition shape
  during planning — `Task.traverse`-style per-jar sub-tasks is the STACK.md-suggested default.
- **MILL-02's wording is already correct as written in REQUIREMENTS.md** — no SBT-02-style dead-parenthetical
  correction is needed here; verify this during planning rather than assuming, since 26-SPIKE-VERDICT.md §4's
  MILL-02 row says "easier" (a measured-working template exists) but does not itself confirm the wording
  needs no edit.

### The isolation question (MILL-01's new, owned scope)

- Mirror SBT-03's measurement shape as closely as Mill's own architecture allows: (1) a hostile-neighboring
  Mill module/build with a real, provably-loaded conflicting `ASM`/`kotlin-metadata-jvm` version present as
  another module's `mvnDeps`, proving the derivation task's own tool classpath and the host module's
  `compileClasspath`/`runClasspath` never cross-contaminate; (2) a decisive proof derivation runs
  out-of-process (`os.proc`/`Jvm.callProcess`, STACK.md's Mill-idiomatic subprocess API — never an in-process
  call that could share the Mill daemon's own classloader). Mill's own persistent daemon process (unlike
  sbt's per-invocation-or-thin-client model) may make classloader isolation a GENUINELY different problem
  shape than sbt's — do not assume the sbt result transfers; measure it for real.
- If this measurement finds a real isolation gap Mill's `os.proc`/`Jvm.callProcess` model cannot close, that
  is a genuine architectural finding, not a planning failure — surface it plainly (mirroring how 27-02's real
  `managedClasspath`-vs-`dependencyClasspath` gap was surfaced and fixed, not hidden) rather than picking a
  weaker isolation guarantee silently.

### Validation shape (MILL-03, the Arrow bar)

Mirrors SBT-04/v1.2's CVALID-01 precedent exactly: a real scratch Mill module (reuse or adapt the Phase 26
`MillScratchProject` harness fixture — it already lives in
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`, same "which test tree" question 27-CONTEXT.md
left to planning) that adds ONLY the new mixin trait, resolves real published `io.arrow-kt:arrow-core` (zero
Kettle involvement in Arrow's own build), and executes real `Either`/`Option`/extension-function-using code
on a real JVM. Never `.compile().success` alone — rung-3 evidence, matching every prior milestone's founding
discipline and Phase 27's own `SbtPluginArrowValidationTest` precedent (reuse the SAME shared
`ARROW_CONSUMER_SOURCE`/`ARROW_EXPECTED_RUN_OUTPUT` constants Phase 27 already shares with v1.2's Gradle
test, do not re-type them independently).

### Claude's Discretion

- Exact number of plans (likely 4-6, one more than Phase 27's 5 given the isolation question is genuinely
  unmeasured going in: module scaffold + mixin-trait skeleton, classpath-override + cache wiring (MILL-01/02
  core mechanism), isolation-proof measurement (MILL-01's new scope — may need its own plan given it is
  genuinely open, not a productionization of an already-measured pattern), Arrow validation (MILL-03),
  closing/requirement-tick plan — or fewer if waves combine cleanly and the isolation measurement folds
  cheaply into the core-mechanism plan).
- Whether `kettle-mill-plugin`'s own build/publish mechanics dogfood Mill itself (self-hosted `build.mill`)
  or use some other concrete approach — genuinely open per the "Module structure" decision above, resolve
  during planning research, not here.
- Whether Phase 28's tests live inside `kettle-gradle-plugin/src/test/.../spike/` (reusing
  `ExternalLauncher.runMill`/`MillScratchProject` as-is, already present from Phase 26) or a new
  `kettle-mill-plugin`-local test tree — same open question 27-CONTEXT.md left for sbt, decide consistently
  for Mill during planning.
- Whether a Gradle convenience task for developer ergonomics (shelling out to a real `mill` invocation) is
  worth adding, given the rest of the repo's tooling is Gradle-driven — nice-to-have, not required by any
  MILL-0x requirement.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The scope-lock verdict (the phase's starting point — read this FIRST, before any research)
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` — ALL FIVE sections,
  especially §1's "Mill isolation — Deferred to Phase 28" note (verbatim, this phase's one genuinely open
  question), §3's Mill-line decision + working `build.mill` text (Phase 28's starting code, not a template
  to re-derive), and §4's MILL-01/02/03 rows (the authoritative scoping input, MILL-01 marked `harder`,
  MILL-02 marked `easier`, MILL-03 `unchanged`).
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-04-mill-line-decision.txt` — the
  real measured `MillClasspathOverrideProbeTest` output: `show probe.runClasspath` JSON, the two bootstrap
  corrections, the working `build.mill` override text.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/{ExternalLauncher,MillScratchProject}.kt` —
  the Phase 26 harness. `MillScratchProject.writeRunClasspathOverride`'s 1.x branch IS a measured-working
  `PathRef`/`Task.dest` recipe; Phase 28 productionizes this pattern rather than re-authoring it from
  research.

### Phase 27's own gate evidence — the sister delivery layer's real shape (structural precedent, not code to copy)
- `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` — the closing-plan structure to mirror (§1-4 per
  MILL-0x requirement, §5 frozen-boundary proof with a `git log`-derived anchor — NEVER hardcode one copied
  from this document, always re-derive it from Phase 28's own first commit's parent — §6 deviations/deferred,
  §7 evidence index). Also documents the `readText()`-before-`waitFor(timeout)` gap found in
  `ExternalLauncher.launch()` (Phase 26 harness code, still unfixed, deferred) and the environmental
  subprocess-leak hygiene concern — be aware both may resurface during Phase 28's own test runs; the
  established recovery pattern (check for a genuinely-hung vs. still-progressing daemon, clean orphaned
  subprocesses if memory pressure appears) applies here too.
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/{KettlePlugin,KettleClasspathOverride}.scala` — the real
  shipped sbt analogue: classify via `KotlinJarClassifier` → cache via `DerivedJarCache` → derive via a real
  forked subprocess → substitute, wired into both scopes. Mirror this SHAPE for Mill's
  `compileClasspath`/`runClasspath`, never copy the code (different language, different API).

### v1.3 domain research (secondary — the verdict supersedes any research claim it measured)
- `.planning/research/ARCHITECTURE.md` § "Recommended Project Structure" (the `kettle-mill-plugin` module
  shape), § "Pattern 2: Task/Target-level classpath override", § "Anti-Pattern 2" (compile-only override
  without Runtime is incomplete — MILL-01's explicit "BOTH compileClasspath and runClasspath" bar exists
  because of this, same as SBT-01's).
- `.planning/research/STACK.md` — the `T[Seq[PathRef]]` override mechanism detail, Mill plugin
  import/distribution conventions (`//| mvnDeps`, "ordinary JVM libraries"), the per-artifact-vs-monolithic
  task-decomposition caching nuance, `mill.scalalib.CoursierModule`/`defaultResolver` for tool-classpath
  resolution, `os.proc(...)` for out-of-process `ConsumerMain` invocation.
- `.planning/research/PITFALLS.md` #7 (a non-`Task.dest` `PathRef` silently drops the file from Mill's
  cache — now measured and avoided in the Phase 26 template) and any Mill-specific classloader-isolation
  discussion.

### The frozen CLI contract every delivery layer wraps
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` — `ConsumerMain <plainJar> <outJar>
  [classpathRoot...]`, frozen, unchanged since v1.2. Invoke exactly as `KettleDerivedJarTransform` and
  `KettleClasspathOverride` already do.
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/{KotlinJarClassifier,
  DerivedJarCache}.kt` (Phase 25) — the shared classifier and on-disk cache MILL-02 relies on.

</canonical_refs>

<specifics>
## Specific Ideas

- ROADMAP Phase 28 SC1/SC2 are explicit about BOTH `compileClasspath` and `runClasspath` needing the
  substitution and the derived-jar target returning a `PathRef` (never a bare `os.Path`) — Phase 26 already
  measured the mechanism holds; Phase 28's job is productionizing that measurement behind a real mixin trait
  AND closing the isolation gap §1 left open, not re-proving the classpath-override mechanics from scratch.
- MILL-03's Arrow bar is the Mill-delivery analogue of v1.2's CVALID-01 and Phase 27's SBT-04 — same
  falsifiable spirit (real published artifact, zero Kettle in its own build, real JVM execution), scoped to
  delivery correctness only (Kotlin-fidelity itself already validated in v1.0-v1.2, not re-tested here).
- "Refuse more, scope less" still applies: if a genuinely new architectural fork surfaces during planning
  research beyond the isolation question already named here, pause and ask rather than picking a default
  silently — but do NOT re-ask anything §3/§4 of the verdict already locked (the Mill line, the
  `PathRef`/`Task.dest` mechanism, the shadow-repo NO-GO).
- Environmental hygiene, carried forward from Phase 27's close: this repo's test harness has been observed
  to leak orphaned subprocesses (sbt, and by the same `ExternalLauncher` code path likely Mill too) when a
  test JVM dies uncleanly, which can exhaust host memory across a long session. If Phase 28's own test runs
  behave unexpectedly slowly or hang, check for accumulated orphaned processes before assuming a code defect
  — this is a known, documented environmental risk, not a hypothesis to rediscover from scratch.

</specifics>

<deferred>
## Deferred Ideas

- scala-cli (Phase 29) — separate phase, no extension point exists (STACK.md: exhaustively checked, no
  hook of any kind); expected to be a documentation-only "honest answer" phase.
- Real Mill-plugin-registry / Maven Central publication of `kettle-mill-plugin` itself — not required by any
  MILL-0x requirement; a distribution concern, not a delivery-correctness one (mirrors the same deferral
  Phase 27 recorded for `kettle-sbt-plugin`).
- Mill's remote/persistent caching (1.2.0-RC1 territory) — out of scope; MILL-02 only requires correct
  LOCAL task-caching behavior (a second consecutive build is a no-op), not remote-cache correctness.
- Metals/BSP-visible-derived-symbols behaviour — `.planning/REQUIREMENTS.md` v2 section (`METALS-01`),
  carried forward unchanged from Phase 27's own deferral.
- `ExternalLauncher.launch()`'s missing-timeout-on-hung-child-stream bug (found during Phase 27's close,
  `27-GATE-EVIDENCE.md` §5/§6) — Phase 26 test-harness code, not owned by Phase 28 either; fix it if it
  actually blocks Phase 28's own gate run, otherwise leave it deferred and re-flag for whoever picks it up.

</deferred>

---

*Phase: 28-mill-delivery*
*Context authored: 2026-09-08 (autonomous, standing milestone-lifecycle authority)*
