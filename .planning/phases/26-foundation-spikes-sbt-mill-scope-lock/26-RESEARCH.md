# Phase 26: Foundation Spikes — sbt/Mill Scope-Lock - Research

**Researched:** 2026-09-07
**Domain:** sbt (AutoPlugin / classpath-task override / plugin-classpath isolation), Mill (compileClasspath/runClasspath override, 0.12 vs 1.x), coursier resolution/checksum behaviour, JUnit-driven external-launcher test harness
**Confidence:** MEDIUM-HIGH — sbt/Mill/coursier docs are current (Context7 + official docs + eed3si9n posts, 2026); the probe *designs* below are concrete and runnable, but the probes themselves are what Phase 26 measures. Nothing here is a substitute for running them.

<user_constraints>
## User Constraints (from 26-CONTEXT.md)

### Locked Decisions

**Phase boundary — a MEASUREMENT + PROTOTYPE spike, near-zero production code** (v1.3 analogue of v1.2 Phase 19). Resolves three unknowns with real measured scratch-project probes BEFORE any sbt/Mill delivery code (Phases 27/28):
1. Tool-classpath isolation — can a real sbt plugin (and, if probed, Mill) invoke `kettle-consumer`'s CLI out-of-process WITHOUT its transitive deps (ASM, `kotlin-metadata-jvm`, tasty-adjacent) leaking onto the host build's or a neighbouring plugin's classpath? Candidate sbt pattern: synthetic `extraProjects` sub-project + genuine forked subprocess — MEASURED, not assumed.
2. sbt major-version scope — CONFIRM OR REFUTE the sbt 1.x (Scala 2.12) ↔ 2.x (Scala 3.x) plugin mutual incompatibility with evidence, then LOCK which major(s) Phase 27 targets (research working recommendation: sbt 1.x primary; 2.x secondary/stretch — but the spike's measurement overrides).
3. Shadow-Maven-repo feasibility — probe whether a GAV-identical derived jar in a prepended local repo actually resolves in place of the original, against ≥1 tool. A NO-GO (coursier checksum verification / eager POM caching) is a fully acceptable outcome that simply confirms Phases 27/28 each need their own task/target override.

**Environment facts (measured 2026-09-07 on this machine):**
- `sbt` installed: `/opt/homebrew/bin/sbt` launcher `1.10.7`; runs whatever version a scratch `project/build.properties` pins (`sbt.version=...`) — target 1.10.7 / 1.13.x / 2.0.x by pinning, no separate install.
- `mill` installed: `/opt/homebrew/bin/mill` `0.12.5` (the 0.12 line, NOT the `1.1.8` STACK.md cites). The `./mill` wrapper can fetch any version. **The spike must DECIDE and RECORD:** probe against installed `0.12.5` or bootstrap a 1.x — and whether the `compileClasspath`/`runClasspath` override idiom differs (affects Phase 28 scope).
- `cs` / `coursier` NOT on PATH — sbt and Mill each bundle their own; the shadow-repo probe must use whatever each tool ships.
- Java `21.0.10` (Homebrew).

**Where the spike's scratch projects + probes live:** new disposable fixtures + a JUnit driver test in an EXISTING test source set (`kettle-gradle-plugin` or `kettle-testkit` test tree — planner's call). Do NOT create a new production Gradle module. Scratch sbt/Mill projects written to a JUnit `@TempDir` (or git-ignored `spikes/`), mirroring `KettleConsumerSampleProject`. Driver shells out to the REAL `sbt`/`mill` launchers with a generous timeout and offline-friendly flags where possible; first run downloads toolchains — allow for it. A probe that genuinely cannot run is a RECORDED FINDING, not a silent skip.

**Verdict document (the phase's real deliverable):** ONE combined `26-SPIKE-VERDICT.md` mirroring `19-SPIKE-VERDICT.md`'s structure (numbered sections, each with measured evidence attached). Sections: (1) Tool-classpath isolation — PASS/FAIL on "ASM / kotlin-metadata-jvm absent from host + neighbouring-plugin classpath"; Mill isolation probed too if cheap, else documented deferral with a specific question. (2) sbt major-version scope-lock — CONFIRMED/REFUTED + the LOCKED decision with measured reason. (3) Shadow-Maven-repo feasibility — GO or NO-GO with the specific blocker; if NO-GO, explicit confirmation Phases 27/28 proceed with separate overrides. (4) Phase 27/28 scoping check — re-read `SBT-01..04` and `MILL-01..03` against sections 1-3.

**Mill version decision:** the spike RECORDS which Mill line (`0.12.5` vs bootstrapped `1.x`) Phase 28 targets and why — a real decision this phase makes, not defers. Default lean: whichever the installed `0.12.5` can demonstrate the override on with least ceremony, unless the idiom is materially cleaner on 1.x.

**NOT in scope for Phase 26:** any `kettle-sbt-plugin` / `kettle-mill-plugin` production module (Phases 27/28); any change to `kettle-consumer` / `kettle-consumer-support` / the five frozen `src/main` modules; validating Kotlin fidelity (closed v1.0-v1.2); a scala-cli probe (Phase 29 is docs-only).

### Claude's Discretion

- Exact scratch-project contents (a minimal Scala 3 build depending on one plain Kotlin jar — reuse `kettle-testkit`'s `dataEnumSealedFixture` or `coreFixture` jar where a real jar is needed).
- Whether the isolation probe uses a real (trivial) sbt plugin built on the fly, or just an sbt build that resolves `kettle-consumer` into an isolated configuration and inspects the result.
- How many plans (likely 2-3: sbt-isolation + major-scope, shadow-repo, closing verdict/scoping-check — or fold the closing check into the last spike plan).
- Whether to probe Mill isolation now or defer it to Phase 28 planning with a specific recorded question (cheap → now; expensive → defer with the question written down).

### Deferred Ideas (OUT OF SCOPE)

- Any actual `kettle-sbt-plugin` / `kettle-mill-plugin` code — Phases 27 / 28.
- A scala-cli probe — Phase 29 is documentation-only (scala-cli has no post-resolution hook; measured finding, not a gap).
- sbt 2.x as a first-class parallel target — only if section 2's probe says it's cheap; otherwise a v1.4+ candidate recorded in the verdict.
- Metals/BSP-visible-derived-symbols behaviour (`METALS-01`, REQUIREMENTS.md v2 section).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| TSPIKE-01 | A written scope-lock verdict — backed by a REAL measured sbt scratch-project probe — covering (a) which sbt major(s) are in scope (1.x/2.x/both; mutually incompatible), and (b) how `kettle-consumer`'s own tool deps (ASM, `kotlin-metadata-jvm`) are isolated from the host sbt build's and any neighbouring plugin's classloader (`extraProjects` or an equivalent, measured not assumed). | Probe 1 (§"Pattern 1" hidden Ivy `config(...).hide` primary, §"Pattern 2" `extraProjects` fallback; §"Code Examples" the `export Compile/fullClasspath` grep command + forked `ConsumerMain` `.tasty`-entry check; §"Common Pitfalls" #2 hostile-neighbor control). Probe 2 (§"Pattern 3" / §"Code Examples" the two `sbt.version`-pinned plugin shells + the `_2.12_1.0` vs `_3_2.0` cross-suffix resolution-failure evidence; recommended lock: sbt 1.x only). §"Validation Architecture" FC-1.1..1.6. |
| TSPIKE-02 | The "GAV-identical shadow Maven repository" idea is measured (a real scratch probe against ≥1 tool) and a written go/no-go verdict recorded; a "no" is acceptable and confirms three separate task/target-override implementations are needed. | Probe 3 (§"Code Examples" the two-`file://`-repo divergent-bytes recipe + checksum-mismatch + warm-cache variants; §"Common Pitfalls" #3/#4 coursier checksum verification + eager caching, issues #1692/#319/#2377, sbt/sbt#5390; expected NO-GO). Probe 4 folds Mill into the same probe. §"Validation Architecture" FC-2.1..2.4. |

**Also produced (feeds Phase 28 scoping, not a v1.3 requirement tick):** Mill 0.12.5-vs-bootstrapped-1.x decision + the 0.12→1.x override-idiom delta table (§"Pattern 4"); the deferred Mill-isolation question for Phase 28 (§"Open Questions" #4).
</phase_requirements>

## Summary

Phase 26 is a measurement spike: three unknowns, three real scratch-project probes, one combined `26-SPIKE-VERDICT.md`. This research turns each unknown into a runnable probe with exact file contents and commands, grounded in the installed tooling (`sbt` launcher 1.10.7, `mill` 0.12.5, Java 21.0.10, no standalone coursier) and this repo's existing nested-build test harness (`KettleConsumerSampleProject` + `GradleRunner` + `kettle.testRepo` publishing in `kettle-gradle-plugin/src/test`).

**Probe 1 (sbt tool-classpath isolation):** The sbt-idiomatic analogue of Gradle's `detachedConfiguration` is a **hidden Ivy configuration** (`config("kettle-tool").hide`) — declare `dev.kettle:kettle-consumer:<v>` only there, resolve it via `update.value`, fork `ConsumerMain` as a real subprocess. eed3si9n's `extraProjects` synthetic-subproject pattern is the documented fallback for when sbt itself must build/run the tool; it is **not needed** if the plugin resolves the tool classpath at task-execution time and forks. The probe resolves a plain Kotlin fixture jar in a scratch Scala 3 sbt build, dumps `Compile/fullClasspath` and `Runtime/fullClasspath`, and greps for `asm` / `kotlin-metadata` / `tasty` (must be ABSENT). Note: the real leak risk (PITFALLS #2/#10) is sbt's parent-first *plugin* classloader, which out-of-process forking sidesteps entirely — so the probe must also fork a genuine `ConsumerMain` subprocess and confirm a `.tasty`-carrying derived jar, mirroring `ConsumerTransformSanityProbeTest`.

**Probe 2 (sbt major scope):** sbt 1.x plugins compile against Scala 2.12; sbt 2.x plugins against Scala 3.8.4 (min JDK 17). Confirmed mutually incompatible: a plugin published for sbt 1.x carries the `_2.12_1.0` cross-suffix, sbt 2.x resolves `_3_2.0` — `addSbtPlugin` of a 1.x artifact on a 2.x build fails at resolution. Two trivial `sbtPlugin := true` shells (one pinned `sbt.version=1.10.7`, one `2.0.4`) demonstrate the compile-target split; the launcher bootstraps either on first run. **Working recommendation to lock: v1.3 Phase 27 targets sbt 1.x only** (floor ~1.10.x, current head 1.12.0), sbt 2.x deferred to v1.4+ — but the probe's measurement is authoritative.

**Probe 3 (shadow Maven repo, TSPIKE-02):** Publish a byte-divergent `com.example:foo:1.0` to two local `file://` repos, prepend the shadow, resolve, compare which bytes win — plus a checksum-mismatch variant and a warm-cache variant. Expected outcome is **NO-GO** (coursier verifies checksums against the *original* coordinate's published hash, deletes-and-refetches on mismatch, and eagerly caches the first artifact per coordinate — PITFALLS #3/#8, coursier issues #1692/#319/#2377, sbt/sbt#5390). A NO-GO is a valid, planned-for result confirming Phases 27/28 each need their own classpath-task/target override.

**Probe 4 (Mill 0.12 vs 1.x):** The installed `mill` is 0.12.5; STACK.md is written against 1.x names (`mvnDeps`/`mvn"..."`/`Seq[PathRef]`/`defaultResolver().classpath`/`Jvm.callProcess`). 0.12 uses `ivyDeps`/`ivy"..."`/`Agg[PathRef]`/`T{}`. **Recommendation: bootstrap Mill 1.x via the `./mill` wrapper version-pin for Phase 28** (research already 1.x-shaped; 1.x is the supported line; override idiom cleaner) and record the 0.12→1.x delta. Do a cheap `override def runClasspath` smoke now on the chosen line; defer full Mill hostile-neighbor isolation to Phase 28 with a written question.

**Probe 5 (harness):** New `*ProbeTest` JUnit 5 classes in `kettle-gradle-plugin/src/test` (reuses `kettle.testRepo` publishing of `dev.kettle:kettle-consumer` + the `dataEnumSealedFixture` fixture jar system property). New test-support writers `SbtScratchProject` / `MillScratchProject` / `LocalMavenRepoFixture` mirror `KettleConsumerSampleProject.write()`. Shell out with `java.lang.ProcessBuilder` (not `scala.sys.process`), isolated per-run `sbt.global.base` / `sbt.boot.directory` / `sbt.ivy.home` / `COURSIER_CACHE` dirs, 10-minute first-run timeout, strictly sequential.

**Primary recommendation:** Build 4 probe suites + 1 verdict/scoping-check plan; lock sbt 1.x-only and (pending measurement) shadow-repo NO-GO; bootstrap Mill 1.x for Phase 28.

## Standard Stack

### Core (installed / measured 2026-09-07)

| Tool | Installed | Line head (2026) | Purpose in this phase | Notes |
|------|-----------|------------------|-----------------------|-------|
| sbt launcher | `/opt/homebrew/bin/sbt` 1.10.7 | 1.x: **1.12.0** (2026-01-04); 2.x: **2.0.4** (2026-07-26) | Runs scratch probe builds; version pinned per-project in `project/build.properties` | Launcher runs any pinned `sbt.version`; first run downloads it |
| Mill | `/opt/homebrew/bin/mill` 0.12.5 | 1.x current (1.1.x); 1.0.0 was a breaking release | Mill classpath-override + shadow-repo probes | `./mill` wrapper / `.mill-version` pins any version; **spike must decide 0.12.5 vs bootstrapped 1.x for Phase 28** |
| coursier | none standalone (`cs` not on PATH) | bundled in sbt (default resolver since 1.3) and Mill | Resolution engine under all probes | Invoke via sbt/Mill only; isolate with `COURSIER_CACHE` env / `csrCacheDirectory` sbt setting |
| Java | 21.0.10 (Homebrew) | — | Runs both tools + forked `ConsumerMain` | sbt 2.x needs JDK 17+; fine |
| Scala 3 | 3.3.8 LTS / 3.8.4 (project matrix) | — | Scratch consumer project language | `scalaVersion` in scratch `build.sbt` / `def scalaVersion` in `build.mill` |

### Supporting (from this repo, reused)

| Component | Location | Use in phase |
|-----------|----------|--------------|
| `dev.kettle:kettle-consumer` (frozen CLI) | `kettle-consumer`, `ConsumerMain <plainJar> <outJar> [classpathRoot...]` | The out-of-process tool every probe forks; already published to `kettle.testRepo` by `kettle-gradle-plugin` test task |
| `dev.kettle.consumer.support.KotlinJarClassifier` / `DerivedJarCache` | `kettle-consumer-support` (Phase 25) | The tool-agnostic classifier + `(jarContentHash, kettleVersion, scalaVersion)` cache a future sbt/Mill plugin depends on (no ASM/metadata transitives) |
| `dataEnumSealedFixture` jar | `kettle-testkit/src/dataEnumSealedFixture`, injected as `-Dkettle.dataEnumSealedFixture.jar` into `kettle-gradle-plugin` test | The "one plain Kotlin jar" dependency in the scratch sbt/Mill builds (has real TASTY-only shapes: `Money` case-class `copy`/`unapply`) |
| `KettleConsumerSampleProject.write()` | `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/` | Structural template for new `SbtScratchProject` / `MillScratchProject` writers (files → `@TempDir`) |
| `ConsumerTransformSanityProbeTest` | `kettle-gradle-plugin/src/test/.../ConsumerTransformSanityProbeTest.kt` | Structural template for the "derived jar has a `.tasty` entry ⇒ ConsumerMain really ran" assertion |
| `19-SPIKE-VERDICT.md` | `.planning/milestones/v1.2-phases/19-consumer-side-feasibility-spike/` | Verdict-doc structure to mirror: numbered sections, `## Verdict: GO/NO-GO`, measured evidence + test-class index per section |

**No new production module.** Probes live in an existing test source set; scratch projects are written to `@TempDir` (throwaway, never published).

**Version verification:** sbt/Mill/coursier are not npm packages — versions confirmed via the installed binaries (`sbt --version`, `mill --version`) and current release blogs (eed3si9n.com/sbt-2.0.2, scala-lang.org/blog/2026/06/29/sbt2.html, eed3si9n.com/sbt-1.12.0, mill-build.org releases). Release *dates* on some pages are internally inconsistent with this project's 2026 timeline (a known artefact, see PITFALLS.md); version *numbers* are reliable.

## Architecture Patterns

### Scratch-project layout (written to `@TempDir` by the driver)

```
<tempdir>/                       # one per probe run
├── build.sbt                    # scratch Scala 3 consumer + isolation settings
├── project/
│   ├── build.properties         # sbt.version=1.10.7  (or 2.0.4 for the major-split probe)
│   └── plugins.sbt              # empty, or addSbtPlugin(<local trivial plugin>) for probe 2
├── lib/ or a flat file:// repo   # the plain Kotlin fixture jar / the fake com.example:foo:1.0
└── src/main/scala/probe/Probe.scala   # references a TASTY-only shape (Money.copy) to prove substitution

<tempdir>/mill-variant/
├── build.mill  (or build.sc on 0.12)
└── .mill-version                # pins 0.12.5 or a bootstrapped 1.x
```

### Pattern 1: sbt hidden Ivy configuration = `detachedConfiguration` analogue (Probe 1, primary)

**What:** Resolve the tool classpath in a configuration nothing on `Compile`/`Runtime` depends on.

```scala
// Source: sbt Library-Management docs + STACK.md §"Supporting Libraries" (config(...).hide idiom)
lazy val KettleTool = config("kettle-tool").hide

ivyConfigurations += KettleTool
libraryDependencies += "dev.kettle" % "kettle-consumer" % kettleVersion % KettleTool.name

val kettleToolClasspath = taskKey[Seq[File]]("resolved kettle-consumer tool jars, isolated")
kettleToolClasspath := Classpaths.managedJars(KettleTool, classpathTypes.value, update.value).map(_.data)
```

`update.value.select(configurationFilter(KettleTool.name))` yields the tool jars (ASM, kotlin-metadata-jvm, kettle-metadata-frontend, …) **without** them ever appearing on `Compile / dependencyClasspath`, because a hidden config that no visible config extends does not contribute to compilation scopes. This is the direct sbt 1.x analogue of `KettleConsumerGradlePlugin`'s `project.configurations.detachedConfiguration(...)`.

**When to use:** primary mechanism for the real sbt plugin (Phase 27); Probe 1 measures that it actually keeps the host classpath clean.

### Pattern 2: `extraProjects` synthetic subproject (Probe 1, documented fallback)

```scala
// Source: https://eed3si9n.com/sbt-plugin-classpath-isolation/
lazy val bootstrapKettle = project
  .settings(
    scalaVersion := "2.12.21",                       // subproject picks its own Scala major
    libraryDependencies += "dev.kettle" % "kettle-consumer" % kettleVersion,
    Compile / run / mainClass := Some("dev.kettle.consumer.ConsumerMain"),
    fork := true,                                     // MANDATORY — see sys.exit caveat
  )
override lazy val extraProjects = Vector(bootstrapKettle)
// invoke: (bootstrapKettle / Compile / run).toTask(s" $plainJar $outJar $roots")
```

**sys.exit caveat (PITFALLS #9):** sbt's `run` task uses a sandbox *classloader*, not a subprocess — a `sys.exit` anywhere in `ConsumerMain`'s call graph kills the sbt server unless `fork := true`. `ConsumerMain` currently only `println`s and lets exceptions propagate, but forking is the safe contract regardless (matches Gradle's `ExecOperations` precedent).

**When to use:** only if Pattern 1's hidden-config resolution is somehow entangled with the plugin's own classloader. Probe 1 records whether it is needed at all (expected: not needed — resolve-and-fork is sufficient).

### Pattern 3: sbt classpath-task override (context for Phase 27, not built this phase)

```scala
// Source: STACK.md §"Stack Patterns" + ARCHITECTURE.md Pattern 2
Compile / externalDependencyClasspath := substituteDerived((Compile / externalDependencyClasspath).value)
Runtime / externalDependencyClasspath := substituteDerived((Runtime / externalDependencyClasspath).value)
```

Compile and Runtime are independent scoped tasks — each needs its own override (the same "criterion 4, both configurations" fact `KettleConsumerGradlePlugin` handles for `compileClasspath`/`runtimeClasspath`). Not exercised by Phase 26 except to note it in the section-4 scoping check.

### Pattern 4: Mill classpath override (Probe 4)

**Mill 1.x idiom** (recommended target):
```scala
// Source: Context7 /websites/mill-build_mill — running-jvm-code.html, module-config.html
import mill.*, scalalib.*
import mill.util.Jvm

trait KettleModule extends ScalaModule {
  def kettleToolCp: Task[Seq[PathRef]] = Task {
    defaultResolver().classpath(Seq(mvn"dev.kettle:kettle-consumer:${kettleVersion}"))
  }
  override def compileClasspath: T[Seq[PathRef]] = Task {
    super.compileClasspath().map(deriveIfKotlin)   // each returns a PathRef into Task.dest
  }
  override def runClasspath: T[Seq[PathRef]] = Task {
    super.runClasspath().map(deriveIfKotlin)
  }
}
// shell out: Jvm.callProcess(mainClass = "dev.kettle.consumer.ConsumerMain",
//   classPath = kettleToolCp().map(_.path), mainArgs = Seq(in, out) ++ roots)
```

**Mill 0.12 delta (measured differences that make it materially different to author):**

| Concern | Mill 0.12.5 | Mill 1.x |
|---------|-------------|----------|
| dependency literal | `ivy"dev.kettle:kettle-consumer:v"` / `ivyDeps` | `mvn"..."` / `mvnDeps` |
| classpath collection type | `Agg[PathRef]` (`T[Agg[PathRef]]`) | `Seq[PathRef]` |
| task macro | `T { ... }` / `T.task` / `T.dest` | `Task { ... }` / `Task.Anon` / `Task.dest` |
| build file | `build.sc` + `import $file` | `build.mill` + `package build` |
| extra-dep resolver | `Lib.resolveDependencies` / `resolveDeps` / `millResolver` | `defaultResolver().classpath(...)` |
| subprocess helper | `os.proc(...).call()` (os-lib, same) | `os.proc` or `mill.util.Jvm.callProcess` |
| `PathRef` contract | identical: return type must BE / contain a `PathRef` into `Task.dest` or remote/persistent cache silently drops the file (PITFALLS #7) | identical |

**Decision the spike must record (Mill version for Phase 28):** default lean **bootstrap Mill 1.x** — STACK.md/ARCHITECTURE.md are 1.x-shaped, 1.x is the supported line, `defaultResolver().classpath` + `Jvm.callProcess` are cleaner than the 0.12 equivalents, and the `./mill` wrapper makes the installed 0.12.5 irrelevant. Probe 4 does a `override def runClasspath` smoke on the chosen line to confirm it compiles + runs; if 1.x bootstrap fails offline, fall back to 0.12.5 and record the delta above as the Phase 28 authoring cost.

### Anti-Patterns to Avoid

- **Treating sbt's `Resolver` / a custom `coursier.Repository` as the substitution point** — collides with checksum verification and eager per-coordinate caching (PITFALLS #3). Substitute AFTER resolution, on the classpath task. Probe 3 measures exactly this failure.
- **In-process `run`-task invocation of `ConsumerMain` without `fork := true`** — `sys.exit` kills the sbt session (PITFALLS #9).
- **A Mill task that writes to `Task.dest` but returns a non-`PathRef`** — remote/persistent cache drops the derived jar (PITFALLS #7).
- **Overwriting a derived jar in place at a stable path** — Zinc staleness false-negatives (PITFALLS #5); name outputs `<hash>-<kettle>-<scala>.jar` (already `DerivedJarCache`'s scheme).
- **Sharing coursier cache / sbt boot dir / Mill daemon across probe runs** — wrong isolation knob per tool (PITFALLS #11); use per-run temp dirs, run sequentially.
- **Using `scala.sys.process` in the JUnit driver** — that is the idiom for code *inside* an sbt plugin; the driver is a plain JVM test, use `java.lang.ProcessBuilder`.

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|-------------|-----|
| Isolating kettle-consumer's tool deps in sbt | A custom classloader / shaded fat jar | Hidden Ivy `config(...).hide` + fork (Pattern 1) | sbt's own `detachedConfiguration` analogue; decade-stable idiom |
| Running the tool from sbt | In-process reflection into `ConsumerMain` | Forked subprocess (`fork := true` / `ProcessBuilder`) | `sys.exit` safety + classpath isolation, matches Gradle precedent |
| Mill extra-dependency resolution | Manual coursier CLI shelling | `defaultResolver().classpath(Seq(mvn"..."))` (1.x) / `Lib.resolveDependencies` (0.12) | Mill's first-class "resolve some deps outside `mvnDeps`" API |
| Publishing the fake shadow-repo jar | Hand-writing Maven metadata XML by string | `sbt publish` to a `file://` repo, or a tiny `LocalMavenRepoFixture` that writes jar+POM+`.sha1`/`.md5` | Correct checksums are the whole point of the probe |
| Scratch-project file writing | Ad-hoc `File.writeText` scattered in the test | `SbtScratchProject.write()` / `MillScratchProject.write()` support objects | Mirrors `KettleConsumerSampleProject`; reused across the 4 probe plans |
| Classifier / cache-key logic in a future plugin | Re-deriving `carriesKotlinMetadata` / the triple key | `kettle-consumer-support` (Phase 25) | Already extracted, tool-agnostic, zero ASM/metadata transitives |

## Common Pitfalls

(Full analysis in `.planning/research/PITFALLS.md`; the ones that land on Phase 26's probes:)

### Pitfall 1 — sbt 1.x/2.x Scala-major split (drives Probe 2)
**What goes wrong:** assuming one plugin artifact serves both. **How to avoid:** the probe builds both shells and confirms the `_2.12_1.0` vs `_3_2.0` cross-suffix split at resolution time; the verdict LOCKS which major(s). **Warning sign:** `addSbtPlugin` "not found" against the wrong-major artifact.

### Pitfall 2 — parent-first plugin classloader leak (drives Probe 1's negative control)
**What goes wrong:** a globally-installed plugin's ASM/kotlin-metadata-jvm wins parent-first over the Kettle plugin's own. **How to avoid:** out-of-process fork means the plugin classloader never needs those deps; Probe 1's hostile-neighbor control installs a conflicting ASM as a global sbt plugin dep and confirms the forked invocation is unaffected. **Warning sign:** works on clean CI, breaks on a dev machine with unrelated plugins.

### Pitfall 3 — coursier fights the shadow repo (drives Probe 3)
**What goes wrong:** custom-repository substitution hits checksum verification (validated against the *original* coordinate's published SHA-1/MD5) and eager per-coordinate POM/artifact caching. On mismatch coursier deletes both files and refetches; a warm cache may silently ignore a newly-added repo. **How to avoid:** don't substitute at resolution — Probe 3 measures this to *confirm* NO-GO. **Warning sign:** checksum-format errors (coursier#319), silent stale resolution (coursier#1692, #2377), custom-URI resolver failure (sbt/sbt#5390).

### Pitfall 4 — warm coursier cache masks a newly-added mechanism (Probe 3 warm-cache variant)
**What goes wrong:** a probe validated only cold "works", warm does nothing. **How to avoid:** every probe run gets a fresh `COURSIER_CACHE` temp dir; Probe 3 additionally runs one pre-warmed variant on purpose.

### Pitfall 5 — Mill `PathRef` output contract (Probe 4)
**What goes wrong:** a derivation task returning a non-`PathRef` value loses its file through the cache. **How to avoid:** smoke-probe asserts the override returns `Seq[PathRef]` pointing into `Task.dest`.

### Pitfall 6 — probe can't run offline / first-run bootstrap (harness)
**What goes wrong:** silent skip when sbt/Mill/coursier can't download. **How to avoid:** a probe that genuinely cannot run is a **recorded finding**, not a skip (CONTEXT + ROADMAP SC2/SC3). Use `Assumptions.assumeTrue` only for "launcher binary absent", never for "download failed" — that is data.

## Code Examples

### sbt: dump the resolved classpath for the isolation grep (Probe 1)

```bash
# Source: sbt CommandStrings (show), sbt Classpaths docs — run by the JUnit driver via ProcessBuilder
cd <tempdir>
sbt -Dsbt.color=false -Dsbt.global.base=<tmp>/gb -Dsbt.boot.directory=<tmp>/boot \
    -Dsbt.ivy.home=<tmp>/ivy \
    "export Compile / fullClasspath" "export Runtime / fullClasspath" \
    "show kettleToolClasspath"
# COURSIER_CACHE=<tmp>/csr in the process environment
# assert: 'export' lines contain dataEnumSealedFixture jar, and grep -E 'asm-|kotlin-metadata|tasty' == 0 hits
# assert: 'show kettleToolClasspath' DOES list asm / kotlin-metadata-jvm (proves it resolved, just isolated)
```

### sbt: minimal plugin shell for the major-split probe (Probe 2)

```scala
// build.sbt — identical source, two project/build.properties (sbt.version=1.10.7 vs 2.0.4)
// Source: sbt AutoPlugin docs (Context7 /sbt/sbt)
sbtPlugin := true
name := "kettle-sbt-probe"
// project/plugins.sbt is empty
// src/main/scala/KettleProbePlugin.scala:
import sbt.*, Keys.*
object KettleProbePlugin extends AutoPlugin {
  override def trigger = allRequirements
  override lazy val projectSettings = Seq(
    Compile / externalDependencyClasspath := (Compile / externalDependencyClasspath).value
  )
}
// probe: `sbt compile` under each build.properties; capture Scala target (2.12.x vs 3.8.4) from `sbt "show scalaVersion"`
// probe: publishLocal each, then a consumer build on the OTHER major does addSbtPlugin(...) -> capture resolution failure
```

### Mill: runClasspath override smoke (Probe 4, 1.x)

```scala
// Source: Context7 /websites/mill-build_mill — running-jvm-code.html
package build
import mill.*, scalalib.*
object probe extends ScalaModule {
  def scalaVersion = "3.3.8"
  def mvnDeps = Seq(mvn"com.example:kettle-dataenum-fixture:1.0")   // from a local file:// repo
  override def runClasspath: T[Seq[PathRef]] = Task {
    val base = super.runClasspath()
    base.map(pr => PathRef(pr.path))   // identity today; the real map goes through classify -> ConsumerMain
  }
}
// probe: `mill show probe.runClasspath` -> valid JSON array of PathRef; `mill probe.run` executes
```

### Local shadow Maven repo fixture (Probe 3)

```
<repoOriginal>/com/example/foo/1.0/foo-1.0.jar   (class Foo { String original(); })  + foo-1.0.pom + .sha1/.md5
<repoShadow>/com/example/foo/1.0/foo-1.0.jar     (class Foo { String derived();  })  + foo-1.0.pom + .sha1/.md5

# build.sbt:
resolvers := Seq("shadow" at s"file://<repoShadow>", "original" at s"file://<repoOriginal>")
libraryDependencies += "com.example" % "foo" % "1.0"
externalResolvers := resolvers.value   // ensure no ~/.ivy2 / Central fallback
csrCacheDirectory := file("<tmp>/csr")

# probe A (clean): which foo-1.0.jar is on Compile/fullClasspath? hash it, compare to both source hashes
# probe B (mismatch): shadow's foo-1.0.jar.sha1 == original's hash but bytes differ -> capture coursier error / behaviour
# probe C (warm): resolve from original ONLY first, then add shadow, re-resolve -> does shadow ever win?
```

## State of the Art

| Old (STACK.md, 2026-09-06) | Current (2026-09-07 measured) | Impact |
|----------------------------|-------------------------------|--------|
| "sbt 1.13.0 / 2.0.8 current heads" | sbt 1.x head **1.12.0**; sbt 2.x head **2.0.4** (GA 2026-06-29, Scala 3.8.4 build defs, JDK 17+) | Pin scratch `sbt.version` to installed 1.10.7 for probes; note 1.12.0 as the Phase 27 test ceiling |
| "Mill 1.1.8 current" | Installed is **0.12.5** (0.12 line); 1.x is separate and current | Phase 28 must choose; spike records the decision + the 0.12→1.x authoring delta |
| "cs/coursier available" | **No standalone `cs`** — bundled per tool only | Shadow-repo probe drives coursier only through sbt/Mill; isolate via `COURSIER_CACHE` / `csrCacheDirectory` |

**Deprecated/outdated for this phase:**
- Mill `build.sc` + `Agg` + `T{}` + `ivy"..."` — 0.12-only; 1.x uses `build.mill` + `Seq` + `Task{}` + `mvn"..."`.
- sbt 2.x `sbt2-compat` `FileConverter` bridging — only relevant if sbt 2.x enters scope (recommended: it does not, this milestone).

## Open Questions

1. **Is `extraProjects` needed, or does hidden-config + fork suffice for sbt isolation?**
   - Known: hidden `config(...).hide` keeps tool jars off `Compile`/`Runtime` (Pattern 1); forking sidesteps the plugin classloader.
   - Unclear: whether any sbt-internal path re-parents the hidden config onto the plugin classpath.
   - Recommendation: Probe 1 tests hidden-config first; only if the grep finds a leak does it escalate to `extraProjects`. Record which was sufficient in verdict §1.

2. **Can a real sbt 2.x compile run in this environment (network on first bootstrap)?**
   - Known: launcher 1.10.7 can bootstrap 2.0.4 via `sbt.version` pin.
   - Unclear: offline availability at probe time.
   - Recommendation: attempt the 2.x shell compile; if bootstrap fails, the verdict cites eed3si9n.com/sbt-2.0.x + the `_2.12_1.0`/`_3_2.0` cross-suffix fact as the authoritative incompatibility evidence (still satisfies TSPIKE-01's "measured probe" bar for the 1.x leg, with the 2.x leg documented as environment-blocked — a recorded finding).

3. **Mill 0.12.5 vs bootstrapped 1.x for Phase 28.**
   - Known: research is 1.x-shaped; installed is 0.12.5; wrapper can pin either.
   - Recommendation: bootstrap 1.x, smoke `runClasspath` override, record the delta table above. If 1.x bootstrap is offline-blocked, use 0.12.5 and hand Phase 28 the delta as its authoring cost.

4. **Probe Mill isolation (hostile neighbor) now, or defer to Phase 28?**
   - Recommendation: **defer** the full hostile-neighbor Mill isolation test to Phase 28 (it owns MILL-01..03, and Mill's daemon/worker-classloader model needs its own dedicated treatment). Phase 26 does only: (a) the cheap `runClasspath`-override compile+run smoke, (b) fold Mill into the shadow-repo probe. Verdict §1 records the specific deferred question: *"Does a forked `os.proc`/`Jvm.callProcess` invocation of `ConsumerMain` from a Mill task keep ASM/kotlin-metadata-jvm out of the Mill daemon's classloader, given a conflicting version present as another module's `mvnDeps`?"*

## Validation Architecture

Nyquist validation is enabled (`.planning/config.json` → `workflow.nyquist_validation: true`). For a **spike**, "validation" = each probe genuinely ran and produced measured evidence attached to `26-SPIKE-VERDICT.md`. The probe tests ARE the validation; there is near-zero production code to regression-test.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter) — `org.junit.jupiter`, already used repo-wide |
| Config file | none — Gradle `useJUnitPlatform()` in `kettle-gradle-plugin/build.gradle.kts` |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` |
| Full suite command | `./gradlew :kettle-gradle-plugin:test` |

### Phase Requirements → Test Map
| Req ID | Behaviour | Test Type | Automated Command | File Exists? |
|--------|-----------|-----------|-------------------|-------------|
| TSPIKE-01 | sbt scratch build resolves `kettle-consumer` in an isolated scope; `Compile`/`Runtime` fullClasspath contain the fixture jar but NOT `asm`/`kotlin-metadata`/`tasty` | integration (external sbt) | `./gradlew :kettle-gradle-plugin:test --tests "*.SbtToolClasspathIsolationProbeTest"` | ❌ Wave 0 |
| TSPIKE-01 | forked `ConsumerMain` from an sbt task produces a `.tasty`-carrying derived jar | integration | same class, second `@Test` | ❌ Wave 0 |
| TSPIKE-01 | hostile-neighbor: conflicting global-plugin ASM present, isolated resolution + forked invoke unaffected | integration (negative control) | `*.SbtHostileNeighborProbeTest` | ❌ Wave 0 |
| TSPIKE-01 | sbt 1.x plugin shell compiles on Scala 2.12; sbt 2.x shell compiles on Scala 3.8.4 OR captured failure OR recorded offline-blocked | integration (external sbt ×2 versions) | `*.SbtMajorVersionSplitProbeTest` | ❌ Wave 0 |
| TSPIKE-01 | 1.x-published plugin coordinate fails `addSbtPlugin` resolution on a 2.x consumer build | integration (negative control) | same class | ❌ Wave 0 |
| TSPIKE-02 | byte-divergent `com.example:foo:1.0` in a prepended `file://` shadow repo — record which bytes resolve (clean cache) | integration (external sbt, isolated `COURSIER_CACHE`) | `*.ShadowMavenRepoProbeTest` | ❌ Wave 0 |
| TSPIKE-02 | checksum-mismatch variant — capture coursier hard-fail vs silent-wrong-jar | integration | same class | ❌ Wave 0 |
| TSPIKE-02 | warm-cache variant — original resolved first, shadow added second; record whether shadow ever wins | integration | same class | ❌ Wave 0 |
| TSPIKE-02 | (optional) same shadow-repo probe against Mill | integration (external mill) | `*.ShadowMavenRepoMillProbeTest` | ❌ Wave 0 |
| (support) | Mill `runClasspath` override compiles + runs on the chosen Mill line; returns `Seq[PathRef]` into `Task.dest` | integration (external mill) | `*.MillClasspathOverrideProbeTest` | ❌ Wave 0 |
| TSPIKE-01/02 | `26-SPIKE-VERDICT.md` exists, mirrors `19-SPIKE-VERDICT.md` (numbered §1–4, `## Verdict:` + measured evidence + test-class index per section); §4 re-checks SBT-01..04 / MILL-01..03 wording against §1–3 findings | doc review (closing plan) | manual — verdict-doc completeness check | ❌ Wave 0 |

### Falsifiable checks per requirement (the spike's real pass/fail)

**TSPIKE-01:**
- FC-1.1 sbt `export Compile/fullClasspath` + `export Runtime/fullClasspath` captured, exit 0; `grep -E 'asm-|kotlin-metadata|tasty'` over both = **0 hits**; the `dataEnumSealedFixture` jar **is** present. Evidence: both dumps committed under the phase dir.
- FC-1.2 `sbt "show kettleToolClasspath"` **does** list `asm` + `kotlin-metadata-jvm` (proves isolated-scope resolution actually happened, it just didn't leak).
- FC-1.3 forked `ConsumerMain` (from an sbt task or the driver directly, tool cp from FC-1.2) exits 0 and writes a jar containing a `*.tasty` entry + `kettle/dataenum/Money.class`. Evidence: zip entry listing.
- FC-1.4 hostile-neighbor run: identical FC-1.1/FC-1.3 outcomes with a conflicting `org.ow2.asm:asm:<old>` installed as a global sbt plugin dependency.
- FC-1.5 major-split: captured `scalaVersion` is `2.12.x` for the `sbt.version=1.10.7` shell and `3.8.4` for `2.0.4` (or 2.x recorded environment-blocked); a 1.x-suffixed plugin artifact yields a captured "not found" on a 2.x consumer.
- FC-1.6 verdict §2 states `v1.3 Phase 27 targets sbt <major(s)>` + measured reason.

**TSPIKE-02:**
- FC-2.1 clean-cache resolve: SHA-256 of the resolved `foo-1.0.jar` recorded and matched to either `repoShadow` or `repoOriginal` source hash — the verdict states which won.
- FC-2.2 mismatch variant: captured output is either a coursier checksum error (exit ≠ 0) **or** a recorded silent-wrong-jar hash — both are valid measured outcomes.
- FC-2.3 warm-cache variant: resolved hash before vs after adding the shadow repo — recorded whether it ever changes.
- FC-2.4 verdict §3 states **GO / NO-GO** with the specific blocker; if NO-GO, explicitly confirms Phases 27/28 use separate classpath-task/target overrides (research default).

**Phase gate:** `26-SPIKE-VERDICT.md` present with §1–4, each section carrying measured evidence or an explicit "probe could not run because X" finding; all `*ProbeTest` classes committed and green (an `assumeTrue`-skipped launcher-absent case is acceptable; a swallowed download failure is not).

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` (the probe class touched)
- **Per wave merge:** `./gradlew :kettle-gradle-plugin:test` (full module suite — proves the 30 existing consumer-transform tests still green; probes add, never modify)
- **Phase gate:** full `:kettle-gradle-plugin:test` green + `26-SPIKE-VERDICT.md` complete before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt` — writes `build.sbt` / `project/build.properties` / `project/plugins.sbt` / `src/main/scala` to `@TempDir` (mirror `KettleConsumerSampleProject`)
- [ ] `.../spike/MillScratchProject.kt` — writes `build.mill` (or `build.sc`) + `.mill-version`
- [ ] `.../spike/LocalMavenRepoFixture.kt` — writes a hand-built GAV jar + POM + `.sha1`/`.md5` to a `file://` dir (both matching and deliberately-mismatched checksum modes)
- [ ] `.../spike/ExternalLauncher.kt` — `ProcessBuilder` wrapper: isolated `sbt.global.base`/`sbt.boot.directory`/`sbt.ivy.home`/`COURSIER_CACHE` per run, combined stdout+stderr capture, 10-minute timeout, exit-code + output result object
- [ ] `.../spike/SbtToolClasspathIsolationProbeTest.kt`, `SbtHostileNeighborProbeTest.kt`, `SbtMajorVersionSplitProbeTest.kt`, `ShadowMavenRepoProbeTest.kt`, `MillClasspathOverrideProbeTest.kt` (+ optional `ShadowMavenRepoMillProbeTest.kt`)
- [ ] `kettle-gradle-plugin/build.gradle.kts` test task: add `-Dkettle.sbtLauncher` (default `/opt/homebrew/bin/sbt`, PATH fallback) and `-Dkettle.millLauncher`; confirm `-Dkettle.dataEnumSealedFixture.jar` already injected (it is); consider `@Execution(SAME_THREAD)` / no parallel for the spike package; raise per-test timeout
- [ ] Framework install: **none** — JUnit 5 already present
- [ ] `spikes/` or `@TempDir` only — no `.gitignore` change needed if using `@TempDir` (recommended); if using a repo-root `spikes/` scratch dir, add it to `.gitignore`

## Sources

### Primary (HIGH confidence)
- Installed binaries: `sbt --version` → launcher 1.10.7; `mill --version` → 0.12.5; `java -version` → 21.0.10 (measured 2026-09-07)
- Context7 `/sbt/sbt` — `AutoPlugin` / `projectSettings` / `trigger = allRequirements`; `show` command semantics; `dependsOn`/`aggregate`; `Project` API
- Context7 `/websites/mill-build_mill` — `defaultResolver().classpath`, `Jvm.callProcess`, `PathRef`/`Task.dest` contract, `ScalaModule` config, `mvnDeps`/`mvn"..."` (1.x)
- https://eed3si9n.com/sbt-plugin-classpath-isolation/ — `extraProjects` synthetic-subproject pattern, `run`-task sandbox classloader, `fork := true` / `sys.exit` caveat
- https://www.scala-lang.org/blog/2026/06/29/sbt2.html — sbt 2 GA, Scala 3.8.4 build defs, JDK 17 minimum, parallel 1.x/2.x maintenance
- This repo: `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` (frozen CLI contract), `kettle-gradle-plugin/src/main/.../consumer/KettleDerivedJarTransform.kt` + `KettleConsumerGradlePlugin.kt` (detachedConfiguration + ExecOperations reference), `kettle-gradle-plugin/src/test/.../support/KettleConsumerSampleProject.kt` + `ConsumerTransformSanityProbeTest.kt` (nested-build + `.tasty`-entry-assertion templates), `kettle-consumer-support/.../DerivedJarCache.kt` (triple-key cache, `<hash>-<kettle>-<scala>.jar`), `kettle-gradle-plugin/build.gradle.kts` (test-repo publishing + fixture-jar system properties), `.planning/milestones/v1.2-phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` (verdict-doc structure)

### Secondary (MEDIUM confidence — verified against official sources)
- https://eed3si9n.com/sbt-1.12.0, https://eed3si9n.com/sbt-2.0.2 — current sbt line heads (1.12.0 / 2.0.x); dates internally inconsistent, version numbers reliable
- https://mill-build.org/blog/13-mill-build-tool-v1-0-0.html — Mill 1.0.0 breaking release, 0.12.x → 1.0 changes (`Agg`→`Seq`, launcher, sandboxing)
- sbt Library-Management / Resolvers / Classpaths docs (scala-sbt.org/1.x) — `config(...).hide`, `ivyConfigurations`, `Classpaths.managedJars`, `externalResolvers`, `csrCacheDirectory`, checksum verification default
- `.planning/research/STACK.md`, `ARCHITECTURE.md`, `PITFALLS.md` (v1.3 research, 2026-09-06) — the claims this phase's probes test

### Tertiary (LOW confidence — flagged for the probes to measure)
- coursier issues #1692 / #319 / #2377, sbt/sbt#5390 — shadow-repo checksum/caching failure modes (cited by PITFALLS #3; Probe 3 measures the actual behaviour on this machine's bundled coursier)
- sbt/sbt#4000 / #1347 — parent-first plugin classloader sharing (Probe 1's hostile-neighbor control measures whether out-of-process forking neutralises it)
- Mill 0.12 `Lib.resolveDependencies` / `resolveDeps` exact signature — not Context7-confirmed for 0.12 specifically (1.x `defaultResolver().classpath` is confirmed); Probe 4 pins this down for whichever line is chosen

## Metadata

**Confidence breakdown:**
- Standard stack (tool versions, installed state): HIGH — measured directly on this machine
- sbt isolation mechanism (hidden config / extraProjects): MEDIUM-HIGH — documented idioms, Context7 + eed3si9n; the leak-absence is what Probe 1 measures
- sbt 1.x/2.x split: HIGH — cross-suffix mechanism + official sbt 2 GA announcement
- Shadow-repo NO-GO expectation: MEDIUM — multiply-documented coursier behaviour, not yet measured on this machine's bundled coursier (Probe 3's job)
- Mill 0.12 vs 1.x delta: MEDIUM-HIGH — 1.x API Context7-confirmed; 0.12 differences from training + release notes, a few 0.12 signatures unconfirmed
- Harness shape: HIGH — direct read of the existing `kettle-gradle-plugin/src/test` infrastructure

**Research date:** 2026-09-07
**Valid until:** 2026-10-07 (30 days) — sbt 2.x and Mill 1.x ecosystems are moving; re-verify tool versions before Phase 27/28 implementation. The installed launcher versions are stable for the duration of Phase 26.
