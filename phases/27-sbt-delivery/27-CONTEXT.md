# Phase 27: sbt Delivery — Context

**Gathered:** 2026-09-07
**Status:** Ready for planning
**Source:** Authored autonomously (standing milestone-lifecycle autonomy grant). Grounded in
`.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` (the phase's own
scope-lock deliverable — measured, not assumed) and `.planning/research/{STACK,ARCHITECTURE,PITFALLS}.md`
(v1.3 domain research, 2026-09-06).

<domain>
## Phase Boundary

Phase 27 builds `kettle-sbt-plugin`: a real sbt plugin giving a Scala 3 sbt project the same "one config
line, no manual step" delivery experience v1.2 shipped for Gradle. It is a PRODUCTION delivery layer, not a
spike — Phase 26 already measured and locked every foundational unknown this phase would otherwise need to
spike itself:

- **Mechanism, already measured working (26-SPIKE-VERDICT.md §1, PASS):** a hidden Ivy configuration
  (`lazy val KettleTool = config("kettle-tool").hide` + `Classpaths.managedJars(...)`) resolves
  `dev.kettle:kettle-consumer` and its transitives into a scope `Compile`/`Runtime` never extends — the sbt
  analogue of Gradle's `detachedConfiguration`. Derivation itself runs via a genuine `sbt.Fork.java`
  subprocess invocation of `dev.kettle.consumer.ConsumerMain`, never sbt's in-process `run`-task sandbox.
  `extraProjects` (Pattern 2) is NOT needed — Pattern 1 sufficed on the very first real measurement.
- **Scala/sbt major, already locked (26-SPIKE-VERDICT.md §2, CONFIRMED):**
  `LOCKED: v1.3 Phase 27 targets sbt 1.x` (floor ~1.10.x, current head 1.12.0). sbt 1.x plugins compile
  against Scala 2.12; sbt 2.x plugins are mutually incompatible with 1.x artifacts (measured first-hand: a
  1.x-published plugin's `_2.12_1.0` cross-suffix fails `addSbtPlugin` resolution on a real sbt 2.x
  consumer). sbt 2.x is explicitly OUT of v1.3 scope, a v1.4+ candidate at most.
- **Shared substitution mechanism, already ruled out (26-SPIKE-VERDICT.md §3, NO-GO):** the
  GAV-identical shadow-Maven-repo idea does not survive a warm coursier cache (`ORIGINAL-STILL-WINS-WARM`)
  and hard-fails on any checksum mismatch. `CONFIRMED: Phases 27 and 28 each implement their own
  classpath-task / target override.` — this phase implements sbt's own `Compile`/`Runtime`
  `externalDependencyClasspath` override (26-RESEARCH Pattern 3), not a shared repo trick.
- **Requirement scoping re-check already done (26-SPIKE-VERDICT.md §4):** SBT-01/03/04 unchanged, SBT-02
  needs the rewording below applied during planning (not a REQUIREMENTS.md edit this phase — Phase 26's
  closing plan was the only one licensed to touch that file's IDs; the rewording is a planning input).

**This phase does NOT re-measure any of the above.** Planning and implementation start directly from
`26-SPIKE-VERDICT.md` — re-spiking a settled question here would contradict the "measured once, trusted
thereafter" discipline the spike exists to establish (mirrors v1.2 Phase 19 → Phase 20's precedent).

Explicitly NOT in scope for Phase 27: sbt 2.x support (locked out); Mill (Phase 28); scala-cli (Phase 29);
any change to the frozen boundary (`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` /
`kettle-metadata-frontend` / `kettle-consumer` / `kettle-consumer-support`'s own `src/main`, plus — per
v1.3's stricter-than-v1.2 rule — `kettle-gradle-plugin/src/main` too, no exception).
</domain>

<decisions>
## Implementation Decisions

### SBT-02's rewording (apply during planning, not to REQUIREMENTS.md directly)

26-SPIKE-VERDICT.md §4 flagged SBT-02's "(via kettle-consumer-support's shared cache, or sbt 2.x's native
content-hash task caching if TSPIKE-01 puts sbt 2.x in scope)" parenthetical as dead text now that sbt 2.x
is locked out. Planning proceeds against the corrected reading: **the derived jar for a given
`(jar content hash, Kettle version, Scala version)` is generated once and cached via
`kettle-consumer-support`'s existing `DerivedJarCache` (Phase 25) — a second consecutive build is a no-op.**
No sbt-2.x-specific caching path is built.

### Module structure and build mechanics

- **New module: `kettle-sbt-plugin/`**, `src/main/scala/dev/kettle/sbt/` (per
  `.planning/research/ARCHITECTURE.md` § "Recommended Project Structure" — `KettlePlugin.scala` the
  `AutoPlugin`, a classpath-override task file, no on-disk-cache file needed since `kettle-consumer-support`
  already supplies one). It sits alongside `kettle-consumer`/`kettle-gradle-plugin` at repo root but is
  **NOT added to `settings.gradle.kts`'s `include(...)` list** — an sbt plugin publishing under sbt's own
  Ivy cross-version convention (`sbtPlugin := true`, the `_2.12_1.0`-style suffix measured in Phase 26) has
  no Gradle-buildable equivalent; it needs its own `build.sbt` / `project/build.properties` pinned to the
  LOCKED sbt 1.x line, built and published via the real `sbt` launcher exactly as the Phase 26 spike's
  `writePluginShell`/`writeConsumerWithPlugin` fixtures already did for real. This is not a fork with
  competing defaults — sbt's own plugin toolchain forces it; record it here so the planner doesn't
  re-litigate it.
- **Depends on `dev.kettle:kettle-consumer` by Maven coordinate only**, resolved into the hidden
  `kettle-tool` Ivy config at plugin-apply time — never a Gradle `project(":kettle-consumer")` reference
  (there isn't one to make; the sbt module lives outside the Gradle build). Mirrors how
  `KettleConsumerGradlePlugin` already resolves it via `detachedConfiguration` rather than a project
  dependency, generalizing the same "consume the published CLI artifact, never the source" discipline.
- **`kettle-consumer-support`'s `KotlinJarClassifier`/`DerivedJarCache` are JVM-language-agnostic
  (`java.io.File`-based Kotlin, callable from Scala without friction)** — the sbt plugin depends on
  `dev.kettle:kettle-consumer-support` the same way it depends on `kettle-consumer`: by Maven coordinate,
  resolved into the isolated tool scope, never compiled against directly. Confirm the exact dependency
  shape (host-classpath-visible utility vs. tool-classpath-only) during planning research — 26-RESEARCH's
  Pattern 1 discussion assumed Gradle's `implementation(project(...))` shape, which doesn't transfer
  directly to an out-of-process sbt consumer; this needs a concrete answer, not an assumption.

### Publication / versioning

- The sbt plugin's own artifact version tracks Kettle's existing version scheme (currently
  `0.1.0-SNAPSHOT`) — no separate sbt-plugin version line.
  Publish target for local dev/testing: the same `build/kettle-test-repo` local Maven-format repo the
  Gradle modules already publish to (26-01's `SbtScratchProject` fixtures already resolve
  `dev.kettle:kettle-consumer` from it directly, snapshot coordinate and all — `usedFallback=false`,
  confirmed in Phase 26). The sbt plugin's OWN artifact needs its own publish step (sbt `publish` to a
  `file://` repo, or `publishLocal` to `~/.ivy2` for genuinely local dev) — concrete mechanics are a
  planning decision, not locked here.
- No decision yet on whether `kettle-sbt-plugin` is published to Maven Central / a real sbt plugin registry
  as part of v1.3 — out of scope for this phase's requirements (SBT-01..04 are all about the plugin
  WORKING against a real consumer build, not about public distribution). Flag any real-registry-publish
  question as deferred if it surfaces.

### Validation shape (SBT-04, the Arrow bar)

Mirrors v1.2's CVALID-01/Phase 24 precedent and Phase 26's own spike-harness conventions: a real
`ExternalLauncher.runSbt`-driven scratch sbt project (reuse the Phase 26 harness class directly — it
already lives in `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`, though whether Phase 27's
tests belong in that same test tree or a new one is a planning call) that adds ONLY the new plugin,
resolves real published `io.arrow-kt:arrow-core` (zero Kettle involvement in Arrow's own build), and
executes real `Either`/`Option`/extension-function-using code on a real JVM. Never `.compile().success`
alone — rung-3 evidence, matching every prior milestone's founding discipline.

### Claude's Discretion

- Exact number of plans (likely 3-5: module scaffold + `AutoPlugin` skeleton, classpath-override + cache
  wiring, hostile-neighbor + hidden-config isolation proof (reusing Phase 26's own measured pattern, now as
  PRODUCTION code rather than a probe), Arrow validation, closing/requirement-tick plan — or fewer if
  waves combine cleanly).
- Whether Phase 27's tests live inside `kettle-gradle-plugin/src/test/.../spike/` (reusing
  `ExternalLauncher` etc. as-is) or a new `kettle-sbt-plugin`-local test tree that copies/adapts the
  harness — the harness classes are currently `internal`-ish to the gradle-plugin test source set;
  decide during planning research whether to extract them (a small `kettle-testkit`-style shared
  test-support move) or duplicate the minimal needed surface.
- Whether `kettle-consumer-support` needs a genuinely new public entry point for sbt's use, or the existing
  `KotlinJarClassifier`/`DerivedJarCache` public API already suffices unmodified (it should, per Phase 25's
  own "zero project-internal deps, callable from anywhere on a classpath" design intent — verify, don't
  assume).
- Whether a Gradle convenience task (e.g., `./gradlew :kettle-sbt-plugin:sbtPublish` shelling out to a real
  `sbt publish`) is worth adding for developer ergonomics, given the rest of the repo's tooling is
  Gradle-driven — nice-to-have, not required by any SBT-0x requirement.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The scope-lock verdict (the phase's starting point — read this FIRST, before any research)
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` — ALL FIVE sections.
  Section 1's mechanism description + the working `build.sbt`/plugin-shell text inline is Phase 27's
  starting code, not a template to re-derive. Section 4's SBT-01..04 rows are the authoritative scoping
  input.
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/` — every `26-02-*` and `26-03-*`
  file: the real measured classpath dumps, the real `.tasty`-carrying derived-jar entry listing, the real
  hostile-neighbor outcome, the real per-leg `scalaVersion`/cross-suffix measurements. These are ground
  truth, not v1.3 research's earlier best-effort estimates.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/{ExternalLauncher,SbtScratchProject,
  LocalMavenRepoFixture}.kt` — the Phase 26 harness. `SbtScratchProject.writeIsolationProbe`'s emitted
  `build.sbt` IS a measured-working `kettle-tool` hidden-config + `Fork.java` recipe; Phase 27 productionizes
  this pattern rather than re-authoring it from research.

### v1.3 domain research (secondary — the verdict supersedes any research claim it measured)
- `.planning/research/ARCHITECTURE.md` § "Recommended Project Structure" (the `kettle-sbt-plugin` module
  shape), § "Pattern 2: Task/Target-level classpath override", § "Suggested Build Order" (sbt first, and
  why), § "Anti-Pattern 2" (compile-only classpath override without Runtime is incomplete — SBT-01's
  explicit "BOTH Compile and Runtime" bar exists because of this).
- `.planning/research/STACK.md` — the `AutoPlugin`/`dependencyClasspath` override mechanism detail, sbt
  plugin publishing/cross-version conventions.
- `.planning/research/PITFALLS.md` #2 (classloader leak — now measured NOT to occur via the hidden-config +
  fork pattern) and #5 (`run`-task sandbox is not isolation — now measured, `Fork.java` is what's used).

### The frozen CLI contract every delivery layer wraps
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` — `ConsumerMain <plainJar> <outJar>
  [classpathRoot...]`, frozen, unchanged since v1.2. Invoke exactly as `KettleDerivedJarTransform` and the
  Phase 26 `kettleDerive` sbt task already do.
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/{KotlinJarClassifier,
  DerivedJarCache}.kt` (Phase 25) — the shared classifier and on-disk cache SBT-02's rewording points at.

### The Gradle reference implementation (structurally analogous, not directly reusable code)
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt` +
  `.../consumer/KettleDerivedJarTransform.kt` — the shipped v1.2 precedent this phase's sbt plugin mirrors
  in SHAPE (resolve tool classpath by coordinate into an isolated scope, fork, cache, substitute on both
  configurations) but cannot mirror in CODE (different language, different build-tool API entirely).

</canonical_refs>

<specifics>
## Specific Ideas

- ROADMAP Phase 27 SC1/SC3 are explicit about BOTH `Compile` and `Runtime` needing the substitution and
  BOTH the hostile-neighbor and genuine-fork proofs — Phase 26 already measured both hold with Pattern 1;
  Phase 27's job is productionizing that measurement behind a real `AutoPlugin`, not re-proving it from
  scratch (though a production-code regression test reusing the same falsifiable-check shape is exactly
  right — "productionize", not "skip verifying").
- SBT-04's Arrow bar is the sbt-delivery analogue of v1.2's CVALID-01 — same falsifiable spirit (real
  published artifact, zero Kettle in its own build, real JVM execution), scoped to delivery correctness
  only (Kotlin-fidelity itself already validated in v1.0-v1.2, not re-tested here).
- "Refuse more, scope less" still applies: if a genuinely new architectural fork surfaces during planning
  research that Phase 26's verdict didn't already settle (not expected, given how thorough §1-4 are), pause
  and ask rather than picking a default silently — but do NOT re-ask anything §1-4 already locked.

</specifics>

<deferred>
## Deferred Ideas

- sbt 2.x support — locked out this milestone (26-SPIKE-VERDICT.md §2); a v1.4+ candidate at most, and only
  if a future measurement shows it's cheap.
- Mill (Phase 28) and scala-cli (Phase 29) — separate phases, separate modules.
- Real sbt-plugin-registry / Maven Central publication of `kettle-sbt-plugin` itself — not required by any
  SBT-0x requirement; a distribution concern, not a delivery-correctness one.
- Metals/BSP-visible-derived-symbols behaviour — `.planning/REQUIREMENTS.md` v2 section (`METALS-01`).

</deferred>

---

*Phase: 27-sbt-delivery*
*Context authored: 2026-09-07 (autonomous, standing milestone-lifecycle authority)*
