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
snapshot jars `kettle-consumer-0.1.0-20260907.095913-67.jar`, `kettle-metadata-frontend-0.1.0-...jar`,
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
