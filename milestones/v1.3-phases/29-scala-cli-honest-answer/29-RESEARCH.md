# Phase 29: scala-cli — Honest Answer - Research

**Researched:** 2026-09-09
**Domain:** scala-cli `export` subcommand output shape; sbt/Mill plugin retrofit onto exported projects; documentation
**Confidence:** HIGH (every claim below is either a command I actually ran in this environment, moments ago, or a file I actually read — no speculation)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions (Phase Boundary + Implementation Decisions, verbatim)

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
   theoretical.

**FROZEN BOUNDARY, no exception, same as every other v1.3 phase:** `kettle-model/src/main`,
`kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`, `kettle-metadata-frontend/src/main`,
`kettle-consumer/src/main`, `kettle-consumer-support/src/main`, `kettle-gradle-plugin/src/main`,
`kettle-sbt-plugin/src/main/scala`, `kettle-mill-plugin/src/main` — NINE paths now. Verify the anchor commit
via `git log`, never hardcode a count or SHA from an earlier phase's plan.

**No new production module.** Phase 29 creates NO new Kettle module. `SCALACLI-02` (a true scala-cli-native
wrapper) is explicitly deferred to v2.

**Where the documentation lives:** `docs/USAGE.md` already exists (adoption guide) and already has a
placeholder "scala-cli" section — add/update the section there, cross-linked from `README.md`'s module table
if relevant. Do NOT create a separate top-level scala-cli-specific document.

**The real verification's shape:** the closest existing precedent is `SbtPluginFixture.writeDataEnumConsumer`
/ `MillPluginFixture`'s own from-scratch consumer-writing pattern — but this phase's verification is
fundamentally different in KIND: it is not "does the Kettle plugin work on a from-scratch sbt/Mill project"
(already proven) but "does `scala-cli export --sbt/--mill` produce a project structurally compatible with
applying the Kettle plugin afterward." The real steps:
1. A real, minimal scala-cli project (one `.scala` file, one plain Kotlin jar dependency via `//> using dep`
   — reuse an existing fixture jar, e.g. `kettle-testkit`'s `dataEnumSealedFixture`/`coreFixture`).
2. Run the REAL `scala-cli export --sbt <dir> -o <out>` (or `--mill`) command against it.
3. Apply the Kettle plugin to the EXPORTED project (inspect its real output structure rather than assuming
   it matches `SbtPluginFixture`'s own hand-written shape).
4. Run the exported+patched project for real (`sbt run` / `mill run`), confirming the plain Kotlin
   dependency gets substituted and a real JVM executes correctly.

### Claude's Discretion

"Which build tool to verify against: Claude's discretion at planning time — sbt (Phase 27, more mature/
tested in this repo) is the lower-risk default; Mill is an equally valid alternative if `scala-cli export
--sbt`'s output shape turns out awkward to patch. The requirement text allows either (`--sbt` or `--mill`).
Verifying against BOTH is not required by ROADMAP SC3 (singular 'the resulting exported project'), but doing
both is a reasonable stretch if the first one goes smoothly and budget allows — not mandatory."

**Research note:** this research spike actually ran BOTH `--sbt` and `--mill` end-to-end successfully (see
below) — budget allowed it, and both now have real measured evidence. The planner may choose to formalize
only one as the phase's committed acceptance test (sbt, per the stated lower-risk default) and treat the
Mill result as a bonus/optional second plan, or commit to both. Either is consistent with CONTEXT.md.

### Deferred Ideas (OUT OF SCOPE)

- `SCALACLI-02` (a true scala-cli-native wrapper/launcher) — v2, gated on demonstrated user demand.
- `METALS-01` (Metals/BSP-visible derived symbols) — v2, needs its own targeted spike.
- `DOCTOR-01` (a uniform `kettle doctor`/`--dry-run` diagnostic) — v2.
- Re-litigating whether scala-cli truly has no post-resolution hook — accepted premise, not re-measured.
- The `data object` / kotlinx-datetime-multi-file-class / `RequestBody` overload-poisoning / corrupted
  `WebSocketListener` classfile findings from `examples/consumer-showcase/` — unrelated to this phase.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SCALACLI-01 | Kettle's documentation states the honest scala-cli answer (`scala-cli export --sbt\|--mill` then apply the new plugin), backed by TSPIKE's measured "no post-resolution extension point" finding, AND a real scala-cli project exported and built with the Kettle plugin applied ACTUALLY compiles and executes on a real JVM. | §"Empirical Findings" below — both `export --sbt` and `export --mill` were run for real against a real scala-cli 1.16.0 project depending on the real `kettle-dataenum-fixture` jar, patched by hand to add the real published `kettle-sbt-plugin` / `kettle-mill-plugin`, and both produced a real forked-JVM run printing a `KETTLE-SCALACLI-*-RUN=8` line proving a TASTY-only construct (`Money.copy(amount=...)` + `case Money(amount, _) =>` match) compiled and executed correctly. §"Documentation" gives the exact `docs/USAGE.md` location and content shape. |
</phase_requirements>

## Summary

`scala-cli export --sbt` and `scala-cli export --mill` (scala-cli 1.16.0, run for real in this environment)
both produce a structurally usable — but NOT directly Kettle-ready — sbt/Mill project. Neither export
includes a Kettle plugin declaration (expected — scala-cli has never heard of Kettle), and each has exactly
one tool-version pitfall that would silently defeat the plugin if not caught: `export --sbt` defaults to
**sbt 2.0.1** (the Kettle sbt plugin targets 1.x only — sbt 1.x/2.x plugin artifacts are mutually
incompatible, per Phase 26's measured finding) and no `project/plugins.sbt` file exists yet; `export --mill`
pins **Mill 1.1.7** in `.mill-version` (the Kettle Mill plugin targets 1.0.6) and writes a `repositories`
override using the OLD bare-expression Mill idiom that Phase 28 (28-03) already measured **fails to compile**
against real Mill 1.0.6. Both are trivially fixable by hand (one line each), and after fixing, both real
exported projects compile a TASTY-only Kotlin-consuming construct and execute it on a real (forked) JVM,
proving the documented redirect is genuinely real, not theoretical.

**Primary recommendation:** verify against **sbt** as CONTEXT.md's stated lower-risk default (it needed only
a `sbt.version` edit and a new `project/plugins.sbt`, both simpler than Mill's `.mill-version` + broken-idiom
`repositories` override fix); optionally also commit the Mill result as a second, equally-real proof since
this research already produced it end-to-end. Update `docs/USAGE.md`'s existing (placeholder) "scala-cli"
section to state the architectural reason, give both copy-pasteable redirect commands, and drop the
"not yet written or proven end-to-end" caveat now that it is proven.

## Empirical Findings (measured, this session, scala-cli 1.16.0 at `/opt/homebrew/bin/scala-cli`)

### 0. Baseline: scala-cli resolves the real fixture jar correctly

A minimal one-file scala-cli project:
```scala
//> using scala "3.8.4"
//> using repository "file:///tmp/.../fixture-repo"
//> using dep "com.example:kettle-dataenum-fixture:1.0"
//> using dep "org.jetbrains.kotlin:kotlin-stdlib:2.4.0"

import kettle.dataenum.Money

@main def run(): Unit =
  val m = Money(5, "USD")
  println("KETTLE-SCALACLI-RUN=" + m.getAmount())
```
resolved the fixture jar from a hand-built local Maven-layout `file://` repo (same layout
`LocalMavenRepoFixture.publishJar` produces) via `//> using repository` + `//> using dep`, compiled, and ran,
printing `KETTLE-SCALACLI-RUN=5` — proving a plain Kotlin jar dependency (Java-interop level, no TASTY) is a
completely ordinary scala-cli dependency. The fixture jar used is the real, already-built
`kettle-testkit` `dataEnumSealedFixture` jar (`package kettle.dataenum`, `data class Money(val amount: Int,
val currency: String)`), built via `./gradlew :kettle-testkit:dataEnumSealedFixtureJar` →
`kettle-testkit/build/libs/kettle-testkit-0.1.0-SNAPSHOT-data-enum-sealed-fixture.jar` — the SAME jar
`SbtPluginFixture`/`MillPluginFixture` already depend on via the `kettle.dataEnumSealedFixture.jar` system
property. No new fixture is needed.

Noisy-but-harmless: scala-cli always probes Maven Central first for every declared dependency
(`Failed to download .../maven-metadata.xml`) even when a `file://` repository directive is present and
satisfies the dependency — cosmetic console noise, not a failure.

### 1. `scala-cli export --sbt` — real output shape

Command: `scala-cli export --sbt -o <out> <project-dir>` (the `-o`/output flag works even though it isn't
listed in `scala-cli export --help`'s printed options — verified working directly). Output printed:
```
The `export` sub-command is experimental
Exporting to a sbt project...
Exported to: <out>
```
scala-cli itself flags `export` as **experimental** — worth a one-line caveat in the docs.

Real produced tree (exactly these 3 files, nothing else):
```
build.sbt
project/build.properties
src/main/scala/Main.scala
```

- **`project/plugins.sbt` does NOT exist** — must be created from scratch to add the Kettle plugin.
- **`project/build.properties` contains `sbt.version=2.0.1`** (sbt 2.x!) — this is the critical, measured
  pitfall. `kettle-sbt-plugin` targets sbt 1.x only (26-SPIKE-VERDICT.md: sbt 1.x/2.x plugin artifacts are
  mutually incompatible, confirmed live in Phase 26). Left unpatched, `addSbtPlugin("dev.kettle" %
  "kettle-sbt-plugin" % ...)` in a `sbt.version=2.0.1` build would fail to resolve the cross-versioned
  `_2.12_1.0` artifact the exact way Phase 26's FC-1.5/1.6 cross-major probe already measured. **Must be
  hand-edited to `sbt.version=1.10.7`** (the SAME version `SbtPluginFixture`/`SbtScratchProject` already pin)
  before applying the plugin.
- **`build.sbt` correctly translates the scala-cli directives**: `scalaVersion := "3.8.4"`, a `resolvers ++=
  Seq("repo-0" at "file://.../fixture-repo")` line for the custom `//> using repository` directive, and
  `libraryDependencies ++= Seq(...)` for both `Compile` (default) AND a second, auto-duplicated `% Test`
  block. **Plain Kotlin dependency + custom file-repository directive both survive the export correctly** —
  no manual re-declaration needed beyond the plugin line itself.
- **`src/main/scala/Main.scala` keeps the original `//> using ...` directive lines verbatim as plain `//`
  comments** at the top of the file — harmless (sbt ignores them as comments) but a cosmetic leftover worth
  knowing about; the real Scala code below them is otherwise untouched.
- **`Compile / run / fork := true` is NOT set** by the export — must be added by hand for the Kettle
  substitution to reach `sbt run`'s forked classpath (the same requirement already documented in
  `docs/USAGE.md`'s existing sbt section, sourced from Phase 27's own measured finding).

**The fix, applied and proven working for real** (full command sequence, this session):
1. Edit `project/build.properties`: `sbt.version=1.10.7`.
2. Create `project/plugins.sbt`:
   ```scala
   resolvers += "kettle-plugin-repo" at "file://<repo>"
   addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "0.1.0-SNAPSHOT")
   ```
3. Append `Compile / run / fork := true` to `build.sbt`.
4. Rewrite `Main.scala` to use a TASTY-only construct (named-arg `copy` + `case Money(amount, _) =>` match) —
   confirmed this **fails to compile** on the UNPATCHED exported project (before step 2) with exactly the
   errors Phase 27's own baseline expects: `copy` has no `amount` parameter, `Money` "lacks an unapply...
   method" — i.e., the exported project genuinely needs the plugin, this isn't a no-op test.
5. Run `sbt compile run` for real: `Kettle: deriving [compile] kettle-dataenum-fixture-1.0.jar (cache
   miss...)`, `Kettle: derived .../kettle-derived/....jar`, `[info] Kettle: cache hit [compile]` /
   `[runtime] cache hit`, `[info] running (fork) run`, **`KETTLE-SCALACLI-RUN=8`** printed by a genuinely
   forked JVM. Full compile+run succeeded on the first attempt after the two file edits above.

The plugin used was the ALREADY-published `dev.kettle:kettle-sbt-plugin_2.12_1.0:0.1.0-SNAPSHOT` sitting in
`build/kettle-test-repo` from a prior local `./gradlew` test run (Phase 27's own `SbtPluginFixture.publishOnce`
artifact) — a real plan/test would call the same `SbtPluginFixture.publishOnce()` to get a guaranteed-fresh
one rather than relying on a stale build artifact.

### 2. `scala-cli export --mill` — real output shape

Command: `scala-cli export --mill -o <out> <project-dir>`. This additionally downloaded a real, generic,
self-bootstrapping Mill launcher pair from GitHub (`mill`/`mill.bat`, sourced from
`com-lihaoyi/mill/raw/1.1.7/mill{,.bat}`) directly into the output directory.

Real produced tree:
```
.mill-version          # "1.1.7"
build.mill
mill                    # self-bootstrapping launcher script (generic — reads .mill-version)
mill.bat
project/src/Main.scala
```

- **`.mill-version` pins `1.1.7`**, NOT the `1.0.6` `kettle-mill-plugin` targets (Phase 28 locked Mill 1.0.6).
  Measured that the downloaded `mill` launcher script is the standard **generic** self-bootstrapping template
  (reads `MILL_VERSION` from `.mill-version` / `.config/mill-version` / build-script header at runtime) — so
  simply **overwriting `.mill-version` to `1.0.6-jvm`** (the exact suffix `MillPluginFixture`/
  `MillScratchProject` already use) makes the SAME downloaded launcher self-bootstrap Mill 1.0.6 correctly;
  no separate launcher download is needed.
- **The exported module is named `project`** (a fixed scala-cli default, NOT derived from the actual
  directory name of the scala-cli project, which was `proj` in this test) — `object project extends
  ScalaModule { ... }` in `build.mill`, with Mill's own default source directory convention placing sources
  at `project/src/`.
- **`build.mill`'s generated `repositories` override uses the OLD, broken idiom**:
  ```scala
  def repositories = super.repositories ++ Seq(coursier.maven.MavenRepository("file://.../fixture-repo"))
  ```
  This is a bare property reference (`super.repositories`, no `()`) constructing a `coursier.maven.
  MavenRepository` object directly — **exactly the form Phase 28's own 28-03 research already measured FAILS
  to compile** against real Mill 1.0.6 (`CoursierModule.repositories` is `Task.Simple[Seq[String]]`, not
  `Seq[coursier.Repository]`). **Must be rewritten** to the already-working function-call form with a plain
  URI string, the SAME shape `MillPluginFixture.writeDataEnumConsumer`/`writeArrowConsumer` already use:
  ```scala
  override def repositories = super.repositories() ++ Seq("file://.../fixture-repo")
  ```
- **No `//| repositories`/`//| mvnDeps` header-import lines exist** — Mill's own mechanism for pulling in a
  build-level plugin dependency (the Mill analogue of sbt's `project/plugins.sbt`) must be added by hand,
  exactly as `MillPluginFixture.writeConsumer` already does for from-scratch consumers.
- **No `KettleModule` mixin or `dev.kettle.mill.KettleModule` import** — expected, must be added by hand.

**The fix, applied and proven working for real** (full command sequence, this session):
1. Overwrite `.mill-version` → `1.0.6-jvm`.
2. Rewrite `build.mill` to prepend the header-import lines and add the mixin:
   ```scala
   //| repositories: ["file://<repo>"]
   //| mvnDeps: ["dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT"]
   package build
   import mill._
   import mill.scalalib._
   import dev.kettle.mill.KettleModule

   object project extends ScalaModule, KettleModule {
     def scalaVersion = "3.8.4"
     def mvnDeps = super.mvnDeps() ++ Seq(
       mvn"com.example:kettle-dataenum-fixture:1.0",
       mvn"org.jetbrains.kotlin:kotlin-stdlib:2.4.0"
     )
     override def repositories = super.repositories() ++ Seq("file://<fixture-repo>")
     def mainClass = Some("project.Main")
   }
   ```
3. Rewrite `project/src/Main.scala` to the same TASTY-only construct (`Money.copy(amount = 8)` + `case
   Money(amount, _) =>` match) inside a plain `object Main { def main(...) }` (Mill's exported module has no
   `@main`-style entry point wiring by default — an explicit `mainClass` setting + `def main` was needed).
4. Ran `./mill --no-daemon project.compileClasspath` — real derivation: `Kettle: derived [compileClasspath]
   kettle-dataenum-fixture-1.0.jar -> ....jar`.
5. Ran `./mill --no-daemon project.run` — real compile + real run: `Kettle: cache hit [runClasspath]`,
   **`KETTLE-SCALACLI-MILL-RUN=8`** printed by the executed JVM. Succeeded on the first attempt after the
   fixes above (the coordinate `dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT` — Phase 28's own
   already-published artifact sitting in `build/kettle-test-repo` — resolved with zero issues).

### 3. Both redirects are now real, measured, and reproducible

Both `--sbt` and `--mill` redirects were carried all the way to a real forked-JVM run printing a distinct
`KETTLE-SCALACLI-*-RUN=8` marker, proving: (a) the plain Kotlin dependency and any custom repository
directive survive `export` correctly, (b) each build tool's version must be hand-corrected to the major Phase
27/28 target (sbt 1.x / Mill 1.0.6 — scala-cli's own exports default to newer majors neither Kettle plugin
supports), (c) once corrected, applying the existing, already-shipped Kettle plugin is a small, mechanical,
copy-pasteable edit, not a redesign.

## Fixture Reuse

`kettle-testkit`'s `dataEnumSealedFixture` (`com.example:kettle-dataenum-fixture:1.0` once published to a
local Maven-format repo, real jar `package kettle.dataenum`, `data class Money(val amount: Int, val currency:
String)`) is the correct, already-established fixture to reuse — it is the SAME jar `SbtPluginFixture`/
`MillPluginFixture`/`SbtScratchProject`/`MillScratchProject` already depend on via the
`kettle.dataEnumSealedFixture.jar` Gradle-side system property (wired in `kettle-gradle-plugin/build.gradle.kts`,
`tasks.test { jvmArgumentProviders.add(... "-Dkettle.dataEnumSealedFixture.jar=${consumerFixture.asPath}") }`).
No new fixture needs to be authored. `LocalMavenRepoFixture.publishJar(repoRoot, group="com.example",
artifact="kettle-dataenum-fixture", version="1.0", jar=<the built jar>)` is the exact, already-existing
helper that produces the local Maven-layout repo a `//> using repository "file://..."` directive (or an sbt
`resolvers +=` / Mill `repositories` override) can point at.

## Harness Reuse

`ExternalLauncher` (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt`) is
the sanctioned single place every subprocess is spawned from in this test package. It already has `runSbt`/
`runMill` with per-run isolation directories (`isolationRoot`: `gb`/`boot`/`ivy`/`csr`/`millhome`/`xdg`) and
`recordDeliveryEvidence`/`recordMillEvidence` for phase-scoped evidence files, plus a strict
"launcher-genuinely-absent-only" skip discipline (`assumeLauncherPresent` — a launcher that runs and fails is
a loud failure, never silently skipped).

A **new `runScalaCli`** function fits the SAME shape:
- New system property constant, e.g. `SCALA_CLI_LAUNCHER_PROPERTY = "kettle.scalaCliLauncher"`, mirroring
  `SBT_LAUNCHER_PROPERTY`/`MILL_LAUNCHER_PROPERTY`.
- New evidence-dir constant + `recordScalaCliEvidence`, mirroring `recordDeliveryEvidence`/
  `recordMillEvidence`, writing to a NEW `.planning/phases/29-scala-cli-honest-answer/evidence/` dir (never
  touching Phase 26/27/28's own committed, verdict-cited evidence dirs).
- Isolation: scala-cli is itself built on coursier, so `COURSIER_CACHE` isolation applies exactly as it does
  for `runSbt`/`runMill`. scala-cli additionally has its own state directory controlled by `SCALA_CLI_HOME`
  (confirmed via `scala-cli export --help-env`) — a `runScalaCli` isolation root should set BOTH
  `COURSIER_CACHE` and `SCALA_CLI_HOME` to per-run temp subdirectories, the same discipline `isolationRoot`
  already applies for sbt's/Mill's own tool-specific env vars.
- The exported-project step itself does not need a NEW launcher function if the plan chooses to invoke
  `scala-cli export` once (via `runScalaCli`) and then hand the resulting directory to the EXISTING `runSbt`/
  `runMill` for the compile+run step — i.e., `runScalaCli` only needs to cover the `export` subcommand
  itself; `SbtPluginFixture`/`MillPluginFixture`'s existing publish/consumer-writing conventions still cover
  everything downstream of the export.
- Gradle wiring: `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test { ... }` block would need one new
  `systemProperty("kettle.scalaCliLauncher", (findProperty("scalaCliLauncher") as String?) ?:
  "/opt/homebrew/bin/scala-cli")` line and one new evidence-dir `systemProperty`, mirroring the existing
  `kettle.sbtLauncher`/`kettle.millLauncher` + `kettle.deliveryEvidence.dir`/`kettle.millEvidence.dir` pairs
  already there (lines ~224-281 of that file, read this session).

`SbtPluginFixture.publishOnce()`/`MillPluginFixture.publishOnce()` are the correct, already-existing calls to
get a guaranteed-fresh published plugin (rather than relying on a possibly-stale `build/kettle-test-repo`
artifact, as this research's manual experiment did for speed) — a real test would call these, not hand-copy
paths.

## Documentation

`docs/USAGE.md` (read in full this session) is structured as one `##`-level section per build tool, in this
order: "Gradle, author-side" → "Gradle, consumer-side" → "sbt, consumer-side" → "Mill — not yet available" →
"scala-cli — no automatic integration, ever" (the LAST section in the file). **A "scala-cli" section already
exists** (lines 164-174) as a placeholder written ahead of this phase — it already states the architectural
reason correctly ("scala-cli exposes no post-resolution extension point of any kind... no `--plugin` or hook
mechanism... the exact point every other delivery layer hooks") and already gives the intended redirect
(`scala-cli export --sbt` or `--mill`, then apply the Kettle plugin), but explicitly flags itself as
**"not yet written or proven end-to-end... treat it as the intended direction, not a validated recipe."**

Phase 29's documentation task is therefore an **edit of this existing section**, not a from-scratch section:
1. Remove the "not yet proven" / "not a validated recipe" caveat now that it is proven (this research).
2. Add the concrete, copy-pasteable command sequence this research measured working: `scala-cli export --sbt
   -o <out-dir> .`, then the THREE specific file edits (`sbt.version` → `1.10.7`, create `project/plugins.sbt`
   with the `addSbtPlugin` line, add `Compile / run / fork := true`) — mirroring the existing sbt section's
   own snippet style (real fixture-sourced code blocks, source file cited).
3. State explicitly that `scala-cli export --sbt`/`--mill` default to newer sbt/Mill majors than either
   Kettle plugin targets (sbt 2.0.1 vs the required 1.x; Mill 1.1.7 vs the required 1.0.6) and that this is
   an sbt/Mill-major mismatch to fix by hand, not a Kettle bug.
4. Cite this phase's real test evidence file(s) the way every other USAGE.md section cites a real fixture
   (e.g. `(kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportSbtTest.kt, the real
   harness ... drives)`), once that test class exists.
5. `scala-cli export` is explicitly an "experimental" subcommand per scala-cli's own `--help` banner — worth
   one clause noting this is scala-cli's own caveat, not Kettle's.

**Aside (out of this phase's SCALACLI-01 scope, flagged for the planner's awareness only):** `docs/USAGE.md`'s
"Mill — not yet available" section (lines 156-162) is now STALE — Phase 28 shipped `kettle-mill-plugin`
2026-09-09, but this section still says "has not started" and "there is no Kettle support for Mill builds of
any kind." This is a pre-existing documentation gap from Phase 28's own closing plan, unrelated to
SCALACLI-01's own requirement — CONTEXT.md does not ask Phase 29 to fix it, and it is not this phase's
"FROZEN BOUNDARY" concern either way (docs/ is not in the frozen list). Noting it here only so the planner
can decide whether a trivial one-plan fix-up is worth folding in opportunistically; not a blocker for
SCALACLI-01's own three success criteria.

## Common Pitfalls

### Pitfall 1: sbt-major mismatch after `export --sbt`
**What goes wrong:** `scala-cli export --sbt` writes `project/build.properties` with `sbt.version=2.0.1` in
this scala-cli version (1.16.0). Applying `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "...")` without
first downgrading this line fails to resolve — sbt 1.x/2.x plugin artifacts are mutually incompatible
(measured in Phase 26, FC-1.5/1.6).
**Why it happens:** scala-cli's own sbt export defaults to whatever it considers the current sbt line,
independent of what any specific plugin the user might later add supports.
**How to avoid:** always hand-edit `project/build.properties` to `sbt.version=1.10.7` (matching
`SbtScratchProject.DEFAULT_SBT_1X`/`SbtPluginFixture.SBT_1X`) immediately after export, before adding the
plugin.
**Warning signs:** an `addSbtPlugin` resolution failure citing a `_sbt2_*`-suffixed artifact that doesn't
exist for the plugin, or an entirely different cross-suffix mismatch error.

### Pitfall 2: Mill-major mismatch + broken `repositories` idiom after `export --mill`
**What goes wrong:** `scala-cli export --mill` pins `.mill-version` to `1.1.7` (not the `1.0.6`
`kettle-mill-plugin` targets) AND writes a `repositories` override using the bare-property, `coursier.maven.
MavenRepository(...)`-constructing idiom that Phase 28's own 28-03 research already measured fails to compile
against real Mill 1.0.6.
**Why it happens:** scala-cli's Mill export targets whatever Mill API shape its own current export template
was written against — a newer Mill minor/patch than Phase 28 locked, with a materially different
`repositories` task signature.
**How to avoid:** always (a) overwrite `.mill-version` to `1.0.6-jvm` and (b) rewrite any `repositories`
override to the function-call form with plain URI strings: `override def repositories = super.repositories()
++ Seq("<uri>")` — the SAME form `MillPluginFixture` already uses everywhere.
**Warning signs:** a Mill compile error citing `CoursierModule.repositories` type mismatch
(`Task.Simple[Seq[String]]` expected, `Seq[coursier.Repository]` given), or `.mill-version`-driven
self-bootstrap fetching the wrong Mill release entirely.

### Pitfall 3: `Compile / run / fork := true` is not exported (sbt) / no default `mainClass` (Mill)
**What goes wrong:** an exported sbt project has no fork setting, so `sbt run` executes in-process and the
plugin's classpath substitution never reaches it (documented already in `docs/USAGE.md`'s existing sbt
section, from Phase 27). An exported Mill project's `Main.scala` is scala-cli's own `@main`-annotated
top-level function — Mill's default `run` task needs an explicit `mainClass` (or scala-cli's own generated
entry-point wiring, not present in the raw exported `build.mill`) to know what to execute once rewritten as a
plain class/object.
**Why it happens:** these are ordinary sbt/Mill project-authoring requirements, orthogonal to Kettle, that a
scala-cli export (built for scala-cli's own single-command `run`, not sbt/Mill idioms) does not carry over.
**How to avoid:** treat these as ordinary "make this an executable sbt/Mill project" steps alongside the
Kettle-specific edits — not a Kettle-specific gap.

### Pitfall 4: noisy Maven Central probe messages are not failures
**What goes wrong:** scala-cli always logs `Downloading .../maven-metadata.xml` / `Failed to download` for
every declared dependency, even ones fully satisfied by a `file://` `//> using repository` directive.
**Why it happens:** coursier probes all configured repositories (Maven Central is always implicitly
included) regardless of which one ultimately satisfies a coordinate.
**How to avoid:** don't treat these lines as failures in an evidence-parsing test; check for the actual
compile/run success markers instead (mirrors `LaunchResult.requireSuccess`'s exit-code + timeout check, not
output-string sniffing for "Failed").

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (JUnit Jupiter), run via Gradle's `useJUnitPlatform()` — the SAME harness Phase 26/27/28 already use |
| Config file | `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test { ... }` block — needs one new `kettle.scalaCliLauncher` system property + one new evidence-dir property, mirroring the existing `kettle.sbtLauncher`/`kettle.millLauncher` pair |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.ScalaCli*"` (once Phase 29's test class(es) exist) |
| Full suite command | `./gradlew :kettle-gradle-plugin:test --rerun` (the same full-module-suite gate command Phase 27/28's close used) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| SCALACLI-01 | A real scala-cli project with a plain Kotlin dependency, exported via `scala-cli export --sbt` (and/or `--mill`), with the Kettle plugin applied to the exported project, compiles a TASTY-only construct and executes it on a real (forked) JVM | integration (real scala-cli + real sbt/Mill subprocess) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.ScalaCliExportSbtTest"` (+ optionally `...ScalaCliExportMillTest`) | ❌ Wave 0 — new test class(es), mirroring `SbtPluginSubstitutionTest`'s / `MillPluginSubstitutionTest`'s shape but adding a `runScalaCli` export step first |

### Sampling Rate
- **Per task commit:** targeted `--tests "dev.kettle.gradle.spike.ScalaCli*"` run.
- **Per wave merge:** `./gradlew :kettle-gradle-plugin:test --rerun` (full module suite).
- **Phase gate:** full suite green before `/gsd:verify-work`, plus the frozen nine-path `src/main` boundary
  re-verified byte-unchanged against the anchor commit (`git log`, never hardcoded).

### Wave 0 Gaps
- [ ] `ExternalLauncher.runScalaCli(...)` + `SCALA_CLI_LAUNCHER_PROPERTY` + `recordScalaCliEvidence` — new
      functions in the existing `ExternalLauncher.kt`, mirroring `runSbt`/`runMill` and
      `recordDeliveryEvidence`/`recordMillEvidence`.
- [ ] `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test` block: `kettle.scalaCliLauncher` system property
      (default `/opt/homebrew/bin/scala-cli`) + a new `kettle.scalaCliEvidence.dir` (or reuse
      `kettle.deliveryEvidence.dir`-style convention) pointing at
      `.planning/phases/29-scala-cli-honest-answer/evidence/`.
- [ ] `ScalaCliExportSbtTest.kt` (and optionally `ScalaCliExportMillTest.kt`) — new test class(es) driving:
      write a minimal scala-cli project depending on the published `kettle-dataenum-fixture` local-repo
      coordinate → `runScalaCli` the real `export --sbt`/`--mill` → patch the exported project's version
      pin + add the plugin declaration (reusing `SbtPluginFixture.publishOnce()`/`MillPluginFixture.
      publishOnce()` for a guaranteed-fresh plugin artifact) → `runSbt`/`runMill` compile+run → assert the
      `KETTLE-SCALACLI-*-RUN=8` marker.
- [ ] `docs/USAGE.md`'s existing "scala-cli" section — edit per §"Documentation" above (not a new file).

## Sources

### Primary (HIGH confidence — commands actually run, files actually read, this session)
- `scala-cli export --sbt` / `--mill` — run for real, `/opt/homebrew/bin/scala-cli` 1.16.0, output trees and
  file contents inspected directly.
- `sbt compile run` / `./mill --no-daemon project.compileClasspath` / `project.run` — run for real against
  the hand-patched exported projects, both printing real `KETTLE-SCALACLI-*-RUN=8` output.
- `scala-cli export --help` / `--help-env` — real CLI help output, confirms `--sbt`/`--mill`/`--json` export
  formats and `SCALA_CLI_HOME`/`COURSIER_CACHE`/etc. isolation-relevant env vars.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt`,
  `SbtPluginFixture.kt`, `MillPluginFixture.kt`, `LocalMavenRepoFixture.kt`, `SbtScratchProject.kt` — read in
  full.
- `kettle-gradle-plugin/build.gradle.kts` (lines 80-320) — read, confirms fixture wiring and `tasks.test`
  system-property conventions.
- `kettle-testkit/build.gradle.kts` (lines 85-120) — read, confirms `dataEnumSealedFixture` source set and
  jar task.
- `docs/USAGE.md` — read in full.
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-RESEARCH.md` (scala-cli mentions),
  `.planning/phases/29-scala-cli-honest-answer/29-CONTEXT.md`, `.planning/ROADMAP.md` (Phase 29 section),
  `.planning/REQUIREMENTS.md` (SCALACLI-01) — read in full.
- `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` — section headers read for shape reference.
- Real published plugin artifacts inspected on disk: `build/kettle-test-repo/dev/kettle/
  kettle-sbt-plugin_2.12_1.0/0.1.0-SNAPSHOT/` and `.../kettle-mill-plugin_mill1_3/0.1.0-SNAPSHOT/`.

No secondary/tertiary sources were needed — every claim in this document traces to a command run or a file
read in this exact session.

## Metadata

**Confidence breakdown:**
- Export output shape (sbt + Mill): HIGH — measured directly, twice, this session.
- Plugin-retrofit fix + real compile/run: HIGH — measured directly, twice, this session, both producing real
  forked-JVM output.
- Documentation placement: HIGH — `docs/USAGE.md` read in full; the target section already exists.
- Fixture/harness reuse: HIGH — read the exact existing code paths and system properties.

**Research date:** 2026-09-09
**Valid until:** scala-cli's `export` subcommand is explicitly experimental and may change shape in a future
scala-cli release (currently 1.16.0 installed; 1.17.0 already available per the CLI's own update notice) —
treat this research's exact export-tree shape as valid for ~30 days or until scala-cli is upgraded, whichever
is sooner; the underlying sbt-1.x/Mill-1.0.6 plugin application steps themselves are stable (unaffected by
scala-cli's own version).
