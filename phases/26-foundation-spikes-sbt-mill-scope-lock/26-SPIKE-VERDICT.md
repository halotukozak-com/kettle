# Phase 26 — Foundation Spikes: sbt/Mill Scope-Lock — Verdict

**Measured:** 2026-09-07 · **Tools:** sbt launcher 1.10.7, mill 0.12.5 (installed) / 1.0.6 (bootstrapped,
Phase 28 target), Java 21.0.10 · **Requirements:** TSPIKE-01, TSPIKE-02

## 1. Tool-classpath isolation
## 2. sbt major-version scope-lock
## 3. Shadow-Maven-repo feasibility
## 4. Phase 27 / Phase 28 scoping check
## 5. Evidence index

---

## 1. Tool-classpath isolation

## Verdict: PASS

ROADMAP SC1's own terms: "`kettle-consumer`'s own tool dependencies (ASM, `kotlin-metadata-jvm`) do NOT leak
onto the host build's or a neighbouring plugin's classpath." Measured PASS on both counts, with a genuine
forked-subprocess derivation also proven to work over the isolated classpath.

**Mechanism measured.** A hidden Ivy configuration (`lazy val KettleTool = config("kettle-tool").hide`) +
`Classpaths.managedJars(KettleTool, classpathTypes.value, update.value)` resolves `dev.kettle:kettle-consumer`
and its transitives into a scope that nothing on `Compile`/`Runtime` extends — the sbt analogue of Gradle's
`project.configurations.detachedConfiguration(...)`. Derivation itself runs via `sbt.Fork.java`, a genuine
subprocess invocation of `dev.kettle.consumer.ConsumerMain`, never sbt's in-process `run`-task sandbox.
`extraProjects needed: no` — Pattern 1 (hidden Ivy config + `Fork.java`) sufficed on the very first real run;
Pattern 2 (`extraProjects`, the eed3si9n synthetic-subproject escalation) was never needed. This directly
answers 26-RESEARCH Open Question 1.

**FC-1.1.** Denylist used: `asm-`, `kotlin-metadata`, `kettle-consumer`, `kettle-metadata-frontend`,
`kettle-tasty-emitter`, `kettle-mapper`, `kettle-model`. Both `Compile/fullClasspath` and `Runtime/fullClasspath`
recorded **0 hits** for every denylist entry — see the "TASTY-BEARING ENTRIES ON Compile/fullClasspath
(Scala-supplied is expected and fine): (none)" line in `evidence/26-02-fc11-compile-fullclasspath.txt` and the
identical clean six-entry classpath dump in `evidence/26-02-fc11-runtime-fullclasspath.txt`. Both dumps DO carry
`kettle-dataenum-fixture-1.0.jar` (`.../fixture-repo/com/example/kettle-dataenum-fixture/1.0/kettle-dataenum-fixture-1.0.jar`),
confirming isolation rather than an empty/broken classpath. `tasty`-bearing entries: none recorded at all on
either scoped classpath in this configuration — Scala 3.8.4's own `scala3-library_3` jar did not surface a
separate `tasty-core_3` entry here, a measured fact rather than an assumption.

**FC-1.2.** `show kettleToolClasspath` (`evidence/26-02-fc12-tool-classpath.txt`) lists, among the real
resolved tool jars: `.../org/jetbrains/kotlin/kotlin-metadata-jvm/2.4.0/kotlin-metadata-jvm-2.4.0.jar` and
`.../org/ow2/asm/asm/9.10.1/asm-9.10.1.jar` (plus `asm-tree-9.10.1.jar`), alongside the Gradle-published
snapshot jars `kettle-consumer-0.1.0-20260907.102816-68.jar`, `kettle-metadata-frontend-0.1.0-...jar`,
`kettle-mapper-0.1.0-...jar`, `kettle-tasty-emitter-0.1.0-...jar`, `kettle-model-0.1.0-...jar` — all resolved
directly from `build/kettle-test-repo`'s unique-versioned SNAPSHOT layout (`usedFallback=false`). The isolated
scope genuinely resolved kettle-consumer's transitives; FC-1.1's zero hits are isolation, not vacuity.

**FC-1.3.** `evidence/26-02-fc13-derived-jar-entries.txt` records `fork mechanism used: Fork.java (sbt.Fork, a
genuine subprocess -- see SbtScratchProject.writeIsolationProbe's kettleDerive task)`, a derived jar
(`kettle-dataenum-fixture-1.0-kettle-derived.jar`, `sha256: 13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf`)
whose zip entries include `kettle/dataenum/Money.class` and its sibling `kettle/dataenum/Money.tasty` (plus
eight more `.class`/`.tasty` pairs for `Circle`/`Palette`/`Polygon`/`Ratio`/`Shape`/`Square`/`Suit`/`Triangle`),
and the `Kettle: derived ... — patched=9 created=0 backed=14 skipped=0` banner line printed by the forked
`ConsumerMain` process itself — direct proof the forked subprocess produced the artifact.

**FC-1.4.** `evidence/26-02-fc14-hostile-neighbor.txt` records the verbatim verdict line:
`FC-1.4: forked invocation UNAFFECTED by a parent-first asm-7.0 global plugin dependency: yes`. A real, globally
installed `org.ow2.asm:asm:7.0` sbt plugin dependency (`hostile.sbt`, deliberately forcing an OLD ASM onto sbt's
parent-first plugin classloader) was PROVEN loaded (`hostile asm-7.0 artifact resolved and cached at:
.../org/ow2/asm/asm/7.0/.asm-7.0.pom__md5` — a resolved cache artifact, not merely a declared dependency), and
with it present, FC-1.1's classpath-cleanliness assertions and FC-1.3's forked-derivation outcome (`patched=9
created=0 backed=14 skipped=0`) reproduced UNCHANGED.

**Mill isolation.**

**Deferred to Phase 28:** Per 26-RESEARCH Open Question 4 this question is deferred, transcribed verbatim from
`evidence/26-04-mill-line-decision.txt`: "DEFERRED TO PHASE 28: Does a forked os.proc/Jvm.callProcess invocation
of ConsumerMain from a Mill task keep ASM/kotlin-metadata-jvm out of the Mill daemon's classloader, given a
conflicting version present as another module's mvnDeps?" — a documented question with a named owner (Phase 28),
not a gap in this verdict.

**Publication constraint.** Not applicable — sbt genuinely resolved `dev.kettle:kettle-consumer:0.1.0-SNAPSHOT`'s
Gradle-published UNIQUE-VERSIONED snapshot artifact directly from the `file://` `kettle-test-repo`
(`usedFallback=false`, `evidence/26-02-fc12-tool-classpath.txt`). Phase 27 does NOT need to require a
release-version publish; `SbtScratchProject`'s `fallbackToolJars` mechanism remains available as a safety net
but was never exercised by a genuine resolution failure in this environment.

---

## 2. sbt major-version scope-lock

## Verdict: CONFIRMED

sbt 1.x and sbt 2.x plugin artifacts are CONFIRMED mutually incompatible — measured on BOTH sides of the
boundary, neither leg environment-blocked.

**Measured per-leg values**, transcribed from `evidence/26-03-fc15-scala-versions.txt`:

```
sbt-1.x pin=1.10.7 scalaVersion=2.12.20
sbt-1.x launcher: [info] welcome to sbt 1.10.7 (Homebrew Java 21.0.10)

sbt-2.x pin=2.0.4 scalaVersion=3.8.4
sbt-2.x launcher: [info] welcome to sbt 2.0.4 (Homebrew Java 21.0.10)
```

The identical trivial `AutoPlugin` source, pinned only by `project/build.properties`'s `sbt.version`, compiled
under BOTH majors: sbt 1.10.7 builds itself on Scala 2.12.20 and targets `scalaVersion=2.12.20`; sbt 2.0.4
builds itself on Scala 3.8.4 (bootstrapped live over the network in this environment) and targets
`scalaVersion=3.8.4`. Neither leg is `ENVIRONMENT-BLOCKED` — both bootstrapped, compiled, and (for the 2.x leg)
published for real; this environment has live network access to fetch `org.scala-sbt sbt 2.0.4` and
`Scala 3.8.4 (for sbt)` on demand.

**First-hand cross-suffix.** The sbt-1.x shell published (`publish`, not `publishLocal`) to a `file://` repo;
the real on-disk artifact layout, transcribed from `evidence/26-03-fc15-cross-major-resolution.txt`, carries the
`_2.12_1.0` cross-suffix exactly as 26-RESEARCH predicted:

```
dev/kettle/probe/kettle-sbt-probe_2.12_1.0/0.1.0-SNAPSHOT/kettle-sbt-probe_2.12_1.0-0.1.0-SNAPSHOT.jar
```

A real sbt 2.x consumer build then attempted `addSbtPlugin("dev.kettle.probe" % "kettle-sbt-probe" %
"0.1.0-SNAPSHOT")` against that same `file://` repo. sbt 2.x's own dependency machinery requested a DIFFERENT
cross-suffixed coordinate that does not exist in the 1.x-published layout:

```
FC-1.5b: addSbtPlugin of a 1.x-suffixed artifact on an sbt 2.x build: FAILED-AS-EXPECTED
```

captured directly: `[error] sbt.librarymanagement.ResolveException: Error downloading
dev.kettle.probe:kettle-sbt-probe_sbt2_3:0.1.0-SNAPSHOT` / `[error] Not found` / `[error] not found:
https://repo1.maven.org/maven2/dev/kettle/probe/kettle-sbt-probe_sbt2_3/0.1.0-SNAPSHOT/kettle-sbt-probe_sbt2_3-0.1.0-SNAPSHOT.pom`
— the sbt-2.x-requested cross-suffix is `_sbt2_3`, a genuine measured correction to 26-RESEARCH's assumed
`_3_2.0` (research expected `_3_2.0`; measured `_sbt2_3`). This is exactly the kind of finding this measurement
spike exists to surface.

**The LOCK:**

```
LOCKED: v1.3 Phase 27 targets sbt 1.x
```

Reason (measured): both the 1.x and 2.x legs ran live in this environment — sbt 1.x built and published for
real (`sbt-1.x pin=1.10.7 scalaVersion=2.12.20`), and sbt 2.x independently bootstrapped, compiled, and
attempted cross-major resolution for real (`sbt-2.x pin=2.0.4 scalaVersion=3.8.4`) — so this is not a case of
falling back to a documentation citation for either leg. The measured cross-suffix split (`_2.12_1.0` published
vs `_sbt2_3` requested) is direct, first-hand proof that one sbt-plugin artifact cannot serve both majors; sbt
1.x is the floor `~1.10.x`, current head `1.12.0`, matching 26-RESEARCH's working recommendation but now backed
by measurement rather than a citation.

**Deferred:** sbt 2.x remains a v1.4+ candidate, per 26-CONTEXT.md's "Deferred Ideas" ("sbt 2.x as a first-class
parallel target — only if section 2's probe says it's cheap"). It would become cheap if a future spike measures
that sbt 2.x's persistent build-value-caching model (which forces `sjsonnew.JsonFormat`-serializable setting
types, or an sbt-2.x/Scala-3-only opt-out — see 26-03-SUMMARY.md's `writePluginShell` correction) does not
force a genuinely divergent plugin-source shape from the sbt 1.x line; today it is not measured as cheap, so it
stays out of v1.3's scope.

**The working `build.sbt` / plugin-shell text that actually compiled** (identical source, on BOTH majors, per
`project/build.properties`'s `sbt.version` pin only — this is `SbtScratchProject.writePluginShell`'s
measured-correct plugin source after the sbt-2.x `JsonFormat` correction recorded in 26-03-SUMMARY.md):

```scala
// build.sbt
sbtPlugin := true
name := "kettle-sbt-probe"

// project/build.properties (sbt 1.x leg)
sbt.version=1.10.7
// project/build.properties (sbt 2.x leg)
sbt.version=2.0.4

// project/plugins.sbt
// (empty)

// src/main/scala/KettleProbePlugin.scala
import sbt.*, Keys.*
object KettleProbePlugin extends AutoPlugin {
  override def trigger = allRequirements
  override lazy val projectSettings = Seq(
    name := name.value
  )
}
```

---

## 3. Shadow-Maven-repo feasibility

## Verdict: NO-GO

The "GAV-identical shadow Maven repository" idea — publish the derived jar under the SAME group:artifact:version
as the original, prepend that repo, let the build resolve the derived jar transparently as a single mechanism
potentially shared across sbt/Mill/scala-cli — is measured NO-GO against sbt, with a specific, named blocker.

**The three FC-2.x outcome lines, quoted verbatim** (each with its source file named):

```
FC-2.1 winner: SHADOW
```
Source: `evidence/26-04-fc21-clean-resolve.txt`

```
FC-2.2 outcome: CHECKSUM-HARD-FAIL (exit=1)
```
Source: `evidence/26-04-fc22-checksum-mismatch.txt`

```
FC-2.3 outcome: ORIGINAL-STILL-WINS-WARM
```
Source: `evidence/26-04-fc23-warm-cache.txt`

**Source and resolved SHA-256s, per probe (auditable):**

Values below are transcribed from the final, currently-committed evidence files (regenerated by this plan's
own mandatory `--rerun` phase-gate pass — `LocalMavenRepoFixture` builds a fresh, byte-divergent marker jar
per run, so the SHA-256s are non-deterministic across runs; the FC-2.x outcome lines and the structural
mechanism they prove are stable and unaffected):

| Probe | original sha256 | shadow sha256 | resolved sha256 |
|---|---|---|---|
| FC-2.1 (clean, cold cache, both `MATCHING`) | `ac86320841efa65db9fda519cb267af76909bacf4288c897eefd971d1c656aa5` | `0cf10007d91847a5428538c0732d2588871a65cd0c643e2c0115cc7e645833cf` | `0cf10007d91847a5428538c0732d2588871a65cd0c643e2c0115cc7e645833cf` (matches shadow — SHADOW won) |
| FC-2.2 (shadow carries original's published `.sha1`, cold cache) | `f8e5dea1f6a488ab799f6b89cef45c7a3398dd996a0b19bbde90bcb605a341a6` | `6a2d883aefe6e960d25668be90e30eefac9d91876ba69cb7588a4685717d3115` | (none — resolution HARD-FAILED before any artifact was accepted) |
| FC-2.3 (warm cache; original resolved first, shadow prepended second) | `dfde405aeb092a73a6ffc0a611bca99481265cc5e4d22149371682044407cfb9` | `3c6c0b7b9149359612527e108e9c9609f63a71bedc2fdb02dae37a0406e9ac8b` | hash before adding shadow = `dfde405aeb092a73a6ffc0a611bca99481265cc5e4d22149371682044407cfb9`; hash after adding shadow = `dfde405aeb092a73a6ffc0a611bca99481265cc5e4d22149371682044407cfb9` (unchanged — ORIGINAL still won) |

**The specific blocker.** Two independent, named failure modes, either one alone sufficient to sink the idea as
a shared mechanism:

1. **Coursier's per-coordinate stickiness once resolved (the decisive blocker for real workflows).** FC-2.3
   resolved `com.example:foo:1.0` from the original repo ONLY into a shared coursier cache (phase 1, confirming
   a genuine warm-up: `hashBefore == sha256(originalJar)`), then re-resolved the SAME project directory against
   the SAME cache with the shadow repo now prepended (phase 2). The resolved hash never changed
   (`hash after adding shadow = dfde405aeb092a73a6ffc0a611bca99481265cc5e4d22149371682044407cfb9`, identical to
   before). Coursier's eager per-coordinate caching silently ignores a newly-added prepended repo once the
   coordinate is already cached — and real consumer builds are essentially never cold on repeat builds (a
   second local build, a CI cache restore, an IDE re-import all hit this).
2. **Checksum verification hard-fails on a mismatch, so a shadow jar cannot even impersonate a "refreshed"
   original.** FC-2.2 deliberately published the shadow jar carrying the ORIGINAL's published `.sha1` (per
   `LocalMavenRepoFixture`'s `MISMATCHED` mode). Real coursier output, quoted from
   `evidence/26-04-fc22-checksum-mismatch.txt`: `[error]
   lmcoursier.internal.shaded.coursier.error.FetchError$DownloadingArtifacts: Error fetching artifacts: [error]
   file:///.../shadow-repo/com/example/foo/1.0/foo-1.0.jar: wrong checksum:
   .../foo-1.0.jar (expected SHA-1 74378c67c9e18733dca4e3ac02e0e07184422263 in
   .../foo-1.0.jar.sha1, got 33805412bed76e879740ca76b653b6994426d13f)` — `exit=1`. There is no way to make a
   byte-different derived jar look like a benign re-publish of the same GAV; only a self-consistent
   (matching, but then trivially fingerprintable-as-different) checksum lets the shadow resolve at all, and
   only on a genuinely cold cache (FC-2.1).

Together: the substitution mechanism is not structurally blocked by resolver ORDERING alone (FC-2.1 proves a
shadow CAN win cold, with self-consistent checksums) — but it is blocked by coursier's own caching and
checksum-verification model for every realistic repeat-build scenario, which is the actual target use case for
Phase 27/28's "one config line, no manual step" delivery bar.

```
CONFIRMED: Phases 27 and 28 each implement their own classpath-task / target override.
```

Named concretely: sbt's `Compile`/`Runtime` `externalDependencyClasspath` (Pattern 3, `26-RESEARCH.md`'s
`Compile / externalDependencyClasspath := substituteDerived(...)` shape) for Phase 27; Mill's
`compileClasspath`/`runClasspath` (Pattern 4, the `override def runClasspath: T[Seq[PathRef]]` shape actually
proven working below) for Phase 28.

**Mill line for Phase 28:** transcribed from `evidence/26-04-mill-line-decision.txt`:

```
installed mill launcher = Mill Build Tool version 0.12.5
no-daemon flag used = --no-daemon
MILL LINE FOR PHASE 28 = 1.0.6
reason = STACK/ARCHITECTURE are 1.x-shaped, 1.x is the supported line, and the defaultResolver-free repositoriesTask + Task{}/PathRef(Task.dest) override idiom compiled and ran unmodified from MillScratchProject's 1.x template on a real bootstrapped 1.0.6.
runClasspath override = WORKS
PathRef dest segment observed = runClasspath.dest
```

`0.12 -> 1.x AUTHORING DELTA: N/A -- 1.x chosen; Phase 28 authors against the 1.x idiom directly` (per the same
evidence file) — the fallback to the installed `0.12.5` line was never exercised, so the delta table in
26-RESEARCH § "Pattern 4" (`ivy"..."`/`Agg[PathRef]`/`T{}`/`T.dest`/`build.sc` vs `mvn"..."`/`Seq[PathRef]`/
`Task{}`/`Task.dest`/`build.mill`) stays informational context, not an authoring cost Phase 28 must pay. Two
real bootstrap corrections were required and are carried forward: (1) the installed Homebrew `mill` (0.12.5)
does NOT self-bootstrap other pinned versions — the genuine self-bootstrapping launcher is
`com.lihaoyi:mill-dist:1.0.6`; (2) `.mill-version` must be pinned `1.0.6-jvm`, not bare `1.0.6` — the default
native-image `mac-amd64` launcher aborts under Rosetta on this Apple-Silicon machine's x86_64 test JVM (missing
`AVX2` etc.), and the `-jvm` suffix selects Mill's plain-JVM distribution instead (same Mill, same API).

The working `build.mill` text that actually compiled and ran on the real bootstrapped 1.0.6
(`MillScratchProject.writeRunClasspathOverride`'s 1.x branch, `evidence/26-04-mill-line-decision.txt`'s
`show probe.runClasspath` output confirms a well-formed JSON array with the derived `foo-1.0.jar` entry's
`PathRef` pointing into `runClasspath.dest`, never the coursier cache):

```scala
package build
import mill._
import mill.scalalib._

object probe extends ScalaModule {
  def scalaVersion = "3.3.8"
  def repositoriesTask = Task.Anon {
    super.repositoriesTask() ++ Seq(coursier.maven.MavenRepository("file:///<original-repo>/"))
  }
  def mvnDeps = Seq(mvn"com.example:foo:1.0")

  // PITFALLS #7: the override MUST return PathRefs pointing into Task.dest, or Mill's cache silently
  // drops the derived file. This identity-copy stands in for the real classify -> ConsumerMain map.
  override def runClasspath: T[Seq[PathRef]] = Task {
    val dest = Task.dest
    super.runClasspath().map { pr =>
      if (pr.path.last.startsWith("foo-1.0")) {
        val copied = dest / pr.path.last
        os.copy.over(pr.path, copied)
        PathRef(copied)
      } else pr
    }
  }
}
```

This probe was NOT run against Mill's own shadow-repo behaviour (only sbt was probed for the GAV-identical-repo
substitution idea in section 3 above) — whether Mill's own coursier-based resolver exhibits the identical
cold-wins/warm-stuck/checksum-hard-fail pattern stays an explicitly open question for Phases 28/29, though given
both tools share the same underlying coursier library, the sbt-measured blocker is expected (not yet measured)
to generalize.

---

## 4. Phase 27 / Phase 28 scoping check

| Req | Impact of sections 1-3 | Verdict | What changes |
|---|---|---|---|
| SBT-01 | Section 1 PASS confirms the hidden-Ivy-config + `Fork.java` mechanism resolves and substitutes cleanly; section 1's publication-constraint finding confirms sbt/coursier resolves a Gradle-published UNIQUE-VERSIONED snapshot directly (`usedFallback=false`) — no release-version publish requirement forced. Section 2's LOCK (`sbt 1.x only`) narrows "a Scala 3 sbt project" to concretely mean an sbt-1.x-pinned project. | unchanged | None structurally; SBT-01's "single `addSbtPlugin(...)` line" bar is unaffected — Phase 27 implements Pattern 1 (hidden Ivy config) + Pattern 3 (classpath-task override) exactly as 26-RESEARCH scoped, now with a measured-working mechanism to build on rather than an assumed one. |
| SBT-02 | Section 2's LOCK makes sbt 1.x the ONLY target for v1.3 — the parenthetical "(via `kettle-consumer-support`'s shared cache, or sbt 2.x's native content-hash task caching if TSPIKE-01 puts sbt 2.x in scope)" is now dead text: sbt 2.x is NOT in scope, so its native caching clause never applies this milestone. | needs-rewording | Proposed replacement: "The derived jar for a given `(jar content hash, Kettle version, Scala version)` is generated once and cached via `kettle-consumer-support`'s shared cache — a second consecutive build is a no-op." (drop the `sbt 2.x's native content-hash task caching if TSPIKE-01 puts sbt 2.x in scope` clause entirely; TSPIKE-01 has now locked sbt 1.x only). |
| SBT-03 | Directly validated by section 1's FC-1.1 (0 denylist hits on `Compile`/`Runtime` fullClasspath) and FC-1.4 (hostile-neighbor control PASS: a real, provably-loaded conflicting `asm-7.0` global plugin dependency changes neither the classpath-cleanliness nor the forked-derivation outcome) — the mechanism that actually worked is hidden Ivy `config("kettle-tool").hide` + a genuine `Fork.java` subprocess, exactly what SBT-03 requires ("proven by a hostile-neighboring-plugin negative-control test, and by a genuine forked-subprocess invocation"). | unchanged | None — SBT-03's requirement text already describes exactly the measured mechanism and exactly the measured control; Phase 27 implements it directly from section 1 without re-measuring. |
| SBT-04 | Not directly probed by Phase 26 (no Arrow-consumption probe was in scope this phase) but unaffected by any section 1-3 finding — section 1's PASS on isolation and section 2's LOCK on sbt 1.x together make SBT-04's real-Arrow validation buildable on the same measured foundation. | unchanged | None. |
| MILL-01 | Section 3's Mill-line decision (`MILL LINE FOR PHASE 28 = 1.0.6`) and its working `build.mill`/`runClasspath` override (proven to compile and run, `probe.compile` green, `show probe.runClasspath` well-formed JSON) directly ground MILL-01's "one header-import line + one trait mixin" bar in a measured-working idiom rather than 26-RESEARCH's best-effort template. The DEFERRED Mill-isolation question (section 1, "Deferred to Phase 28") is now explicitly part of MILL-01's scope — Phase 28 must answer whether a forked `os.proc`/`Jvm.callProcess` invocation keeps ASM/`kotlin-metadata-jvm` out of the Mill daemon's classloader before MILL-01 can be considered proven the way SBT-03 already is. | harder | Phase 28 must budget explicit isolation-measurement work (the deferred question) as PART of MILL-01's own scope, not as a separate later spike — this is new, concrete work section 1 surfaces that 26-RESEARCH did not fully resolve. |
| MILL-02 | Section 3's working override directly demonstrates the `PathRef`-into-`Task.dest` contract MILL-02 requires (PITFALLS #7 — a bare `os.Path` return silently drops the file); the probe's `override def runClasspath: T[Seq[PathRef]]` returns `PathRef(copied)` pointing into `Task.dest`, exactly the shape MILL-02 needs. Section 3's shadow-repo NO-GO also confirms MILL-02's own classpath-task override (not a shared shadow-repo mechanism) is the correct approach. | easier | Phase 28 has a measured-working `PathRef`/`Task.dest` template to start from directly (embedded in section 3 above), rather than authoring it from 26-RESEARCH's untested template. |
| MILL-03 | Not directly probed by Phase 26 (no Arrow-consumption probe was in scope this phase), and unaffected by section 3's Mill-line decision beyond confirming which Mill line (1.0.6) MILL-03's real-Arrow validation will run against. | unchanged | None beyond "target Mill 1.0.6", already captured by MILL-01/02's rows. |

```
Both phases remain independently well-scoped: yes
```

Phase 27 (sbt 1.x, Pattern 1 + Pattern 3, measured-working end to end in section 1) and Phase 28 (Mill 1.0.6,
Pattern 4, measured-working `runClasspath` override in section 3, with one explicitly named deferred
isolation question folded into MILL-01's scope) can both begin planning directly from this document without
re-measuring anything section 1-3 already settled.

---

## 5. Evidence index

| Claim | Section | Test class | Evidence file | Plan SUMMARY |
|---|---|---|---|---|
| Harness proof: real sbt 1.10.7 resolves a fixture jar off a `file://` repo; a bogus sbt command fails loudly with captured output (not silently) | (harness precondition for §1-2) | `SpikeHarnessSmokeTest` | `evidence/26-01-sbt-harness-smoke.txt`, `evidence/26-01-loud-failure-control.txt` | `26-01-SUMMARY.md` |
| Harness proof: real Mill 0.12.5 reports its own version | (harness precondition for §3) | `SpikeHarnessSmokeTest` | `evidence/26-01-mill-version.txt` | `26-01-SUMMARY.md` |
| FC-1.1: 0 denylist hits on `Compile`/`Runtime` fullClasspath while the fixture jar remains present | 1 | `SbtToolClasspathIsolationProbeTest` | `evidence/26-02-fc11-compile-fullclasspath.txt`, `evidence/26-02-fc11-runtime-fullclasspath.txt` | `26-02-SUMMARY.md` |
| FC-1.2: the isolated `kettleToolClasspath` genuinely resolves `asm-9.10.1` + `kotlin-metadata-jvm-2.4.0` + kettle-consumer's transitives | 1 | `SbtToolClasspathIsolationProbeTest` | `evidence/26-02-fc12-tool-classpath.txt` | `26-02-SUMMARY.md` |
| FC-1.3: a genuine forked `Fork.java` subprocess produces a real `.tasty`-carrying derived jar | 1 | `SbtToolClasspathIsolationProbeTest` | `evidence/26-02-fc13-derived-jar-entries.txt` | `26-02-SUMMARY.md` |
| FC-1.4: the hostile-neighbor negative control — forked invocation unaffected by a provably-loaded conflicting global-plugin `asm-7.0` | 1 | `SbtHostileNeighborProbeTest` | `evidence/26-02-fc14-hostile-neighbor.txt` | `26-02-SUMMARY.md` |
| FC-1.5a: sbt 1.x (`scalaVersion=2.12.20`) vs sbt 2.x (`scalaVersion=3.8.4`) major-split, both legs live | 2 | `SbtMajorVersionSplitProbeTest` | `evidence/26-03-fc15-scala-versions.txt` | `26-03-SUMMARY.md` |
| FC-1.5b: the real published `_2.12_1.0` cross-suffix and the FAILED-AS-EXPECTED sbt-2.x `addSbtPlugin` resolution attempt (`_sbt2_3` requested) | 2 | `SbtMajorVersionSplitProbeTest` | `evidence/26-03-fc15-cross-major-resolution.txt` | `26-03-SUMMARY.md` |
| FC-2.1: clean cold-cache resolve — SHADOW wins with self-consistent (matching) checksums | 3 | `ShadowMavenRepoProbeTest` | `evidence/26-04-fc21-clean-resolve.txt` | `26-04-SUMMARY.md` |
| FC-2.2: checksum-mismatch variant — CHECKSUM-HARD-FAIL, coursier refuses a shadow jar carrying the original's `.sha1` | 3 | `ShadowMavenRepoProbeTest` | `evidence/26-04-fc22-checksum-mismatch.txt` | `26-04-SUMMARY.md` |
| FC-2.3: warm-cache variant — ORIGINAL-STILL-WINS-WARM, coursier's per-coordinate stickiness | 3 | `ShadowMavenRepoProbeTest` | `evidence/26-04-fc23-warm-cache.txt` | `26-04-SUMMARY.md` |
| Mill-line decision (`MILL LINE FOR PHASE 28 = 1.0.6`), the working `runClasspath` override, the two bootstrap corrections, and the deferred Mill-isolation question | 1, 3 | `MillClasspathOverrideProbeTest` | `evidence/26-04-mill-line-decision.txt` | `26-04-SUMMARY.md` |
