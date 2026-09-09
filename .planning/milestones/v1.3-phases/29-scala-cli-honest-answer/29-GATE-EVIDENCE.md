# Phase 29 — scala-cli: Honest Answer — Gate Evidence

**Measured:** 2026-09-09 · **Tools:** scala-cli 1.16.0 (`export` subcommand, `--power`-gated), sbt 1.10.7
(patched down from the export default 2.0.1), Mill 1.0.6-jvm (self-bootstrapped by the exported project's own
generic launcher, patched down from the export default 1.1.7), Scala 3.8.4 (consumer builds), Java 21
(Homebrew)
**Requirements:** SCALACLI-01

This is Phase 29's designated closing-plan gate (29-03), backing the ONLY requirement tick of this phase —
**SCALACLI-01** — per `.planning/ROADMAP.md`'s "### Phase 29: scala-cli — Honest Answer" section (its 3
Success Criteria) and this plan's frontmatter `requirements: [SCALACLI-01]`. Every claim below quotes a real
committed file under `.planning/phases/29-scala-cli-honest-answer/evidence/` or a real line of the shipped
`docs/USAGE.md` — never a SUMMARY's paraphrase.

**Preamble — what this phase is and is not.** Phase 29 created **no new production module** (unlike Phase 27's
`kettle-sbt-plugin` and Phase 28's `kettle-mill-plugin`). Its deliverables are: two real-subprocess
integration tests (`ScalaCliExportSbtTest` from 29-01, `ScalaCliExportMillTest` from 29-02), a documentation
rewrite of `docs/USAGE.md`'s scala-cli section plus a `docs/FEATURE_PARITY.md` consistency pass (29-02), and
this gate. The claim that **"scala-cli exposes no post-resolution extension point of any kind"** is this
phase's **accepted premise** carried forward from TSPIKE directive-reference research (per `29-CONTEXT.md` and
`REQUIREMENTS.md`'s SCALACLI-01 wording — "confirmed by exhaustive directive-reference research"); it is **NOT
re-measured here**. What Phase 29 owes, and what this gate proves, is that the *documented redirect* through
`scala-cli export --sbt|--mill` is real and works end to end.

---

## 1. SC1 — the documentation states the honest answer with the architectural reason

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Kettle's documentation contains a scala-cli section stating plainly that no
automatic in-process integration exists, with the architectural reason given (no post-resolution extension
point), matching TSPIKE-01/02's measured finding rather than an unverified assumption."

**Measured — `docs/USAGE.md`'s shipped scala-cli section (`## scala-cli — no automatic integration, ever`),
quoted verbatim:**

```
scala-cli exposes **no post-resolution extension point of any kind** — this is a measured, architectural
finding (Phase 26's scope-lock research), not a gap that more engineering time closes. There is no `--plugin`
or hook mechanism in scala-cli that runs after dependency resolution and before compilation, the exact point
every other delivery layer hooks. Kettle will not ship a scala-cli plugin.

The honest answer is a manual redirect: run `scala-cli export --sbt` (or `scala-cli export --mill`) to
materialize your scala-cli project as a real sbt or Mill project, then apply the corresponding Kettle plugin
documented above to the exported project.
```

- The sentence **"no post-resolution extension point of any kind"** is present verbatim, and the section
  states plainly **"Kettle will not ship a scala-cli plugin."** twice (section body and closing paragraph:
  "Kettle will not ship a scala-cli plugin — `SCALACLI-02`, a scala-cli-native wrapper, is a v2 candidate
  gated on demonstrated demand, not in progress.").
- The architectural reason is concrete, not vague: "There is no `--plugin` or hook mechanism in scala-cli that
  runs after dependency resolution and before compilation, the exact point every other delivery layer hooks."
- It attributes the finding to research, not assumption: "this is a measured, architectural finding (Phase
  26's scope-lock research)".

**The previous "not yet proven" caveat is GONE — grep proof:**

```
$ grep -c 'not a validated recipe' docs/USAGE.md
0
$ grep -cE 'not yet written or proven|not a validated recipe|not yet proven|theoretical only' docs/USAGE.md
0
```

Earlier drafts of this section (pre-29-02) carried a "not yet written or proven end-to-end ... not a validated
recipe" hedge. 29-02's rewrite replaced it with a positive, evidence-backed statement — `docs/USAGE.md` now
says **"This redirect is proven, not theoretical."** and cites the two real test classes by path.

**The shipped documentation set no longer contradicts itself.** `docs/FEATURE_PARITY.md`'s delivery-status
table row (29-02's consistency pass) was brought into agreement:

```
| scala-cli — honest documented answer | **Shipped, validated** (v1.3 Phase 29) | SCALACLI-01 | `docs/USAGE.md` § "scala-cli" + `.planning/phases/29-scala-cli-honest-answer/evidence/` — real `scala-cli export --sbt` and `--mill`, each retrofitted with the corresponding Kettle plugin, compiling a TASTY-only construct and executing on a real JVM (`KETTLE-SCALACLI-RUN=8` / `KETTLE-SCALACLI-MILL-RUN=8`) |
```

and `FEATURE_PARITY.md`'s prose section carries the matching `SCALACLI-01` bullet: "no automatic scala-cli
integration exists (no post-resolution extension point — an architectural fact, not a gap); the honest answer
is a proven manual redirect via `scala-cli export`". `FEATURE_PARITY.md`'s "Nothing in progress" line lists
`SCALACLI-02` as a v2 candidate, consistent with `USAGE.md`.

**Evidence:** `docs/USAGE.md` §"scala-cli — no automatic integration, ever"; `docs/FEATURE_PARITY.md`
delivery-status table + "v1.3 delivery-breadth work so far" prose.

---

## 2. SC2 — the documentation gives the concrete, copy-pasteable redirect

## Verdict: PASS

**ROADMAP criterion (verbatim):** "The documentation gives the concrete, copy-pasteable redirect: run
`scala-cli export --sbt` or `--mill`, then apply the corresponding new Kettle plugin (Phase 27 or 28) to the
exported project."

**Measured — the sbt redirect, quoted verbatim from `docs/USAGE.md` §"sbt redirect":**

```
scala-cli export --sbt -o exported-sbt .
cd exported-sbt
```

Then three measured edits:

1. `project/build.properties` → `sbt.version=1.10.7`. scala-cli's own export pins a newer sbt major
   (measured: `sbt.version=2.0.1` with scala-cli 1.16.0); sbt 1.x and 2.x plugin artifacts are mutually
   incompatible, so the Kettle plugin cannot resolve under sbt 2.x. This is an sbt-major mismatch to fix by
   hand, not a Kettle bug.
2. create `project/plugins.sbt` (the export does not produce one) containing
   `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "<kettle-version>")`.
3. append `Compile / run / fork := true` to `build.sbt` — required for the classpath substitution to reach
   `run`'s forked JVM, and not something the export carries over.

**Measured — the Mill redirect, quoted verbatim from `docs/USAGE.md` §"Mill redirect":**

```
scala-cli export --mill -o exported-mill .
cd exported-mill
```

Then the measured edits:

1. `.mill-version` → `1.0.6-jvm` (measured export default: `1.1.7`, a line `kettle-mill-plugin` does not
   target). The exported `mill` launcher is the generic self-bootstrapping script and picks up whatever
   `.mill-version` names, so no separate launcher download is needed.
2. add the `//| mvnDeps: [...]` header line, the `import dev.kettle.mill.KettleModule` line and the
   `KettleModule` mixin, per the Mill section above.
3. rewrite the generated `repositories` override (if the export produced one for a custom
   `//> using repository` directive) to the function-call form with plain URI strings:
   `override def repositories = super.repositories() ++ Seq("<uri>")`. scala-cli's export template emits a
   `coursier.maven.MavenRepository(...)` form that does not compile against Mill 1.0.6.
4. give the module an explicit `def mainClass = Some("...")` — scala-cli's `@main` top-level function has no
   Mill entry-point wiring.

**Each documented version literal is the value this phase's own tests actually applied:**

| Documented literal | Phase-29 test that applied it | Evidence |
|---|---|---|
| `sbt.version=1.10.7` (patched down) | `ScalaCliExportSbtTest` — `sbt=1.10.7` header + patched `project/build.properties` before any sbt invocation | `29-01-export-sbt-run-output.txt` line 1 (`sbt=1.10.7`); `29-01-export-sbt-tree.txt` |
| `.mill-version` → `1.0.6-jvm` (patched down) | `ScalaCliExportMillTest` — `--- .mill-version (patched) --- 1.0.6-jvm` | `29-02-export-mill-run-output.txt` lines 3-4 |
| `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` | `ScalaCliExportSbtTest` — final `project/plugins.sbt` | `29-01-export-sbt-run-output.txt` lines 3-5 |
| `//| mvnDeps: ["dev.kettle:kettle-mill-plugin_mill1_3:..."]` + `KettleModule` mixin | `ScalaCliExportMillTest` — rewritten `build.mill` | `29-02-export-mill-run-output.txt` lines 6-23 |

**Each documented pitfall is a MEASURED export default, not an assumed one:**

- **sbt-major pitfall — measured `sbt.version=2.0.1`.** `29-01-export-sbt-tree.txt` quotes the exported
  `project/build.properties` verbatim: `--- exported project/build.properties (verbatim, sbt.version=2.0.1) ---`
  / `sbt.version=2.0.1`. The same file records `project/plugins.sbt present after export: no` — confirming the
  documented "the export does not produce one" edit #2.
- **Mill-major pitfall — measured `.mill-version` `1.1.7`.** `29-02-export-mill-tree.txt` quotes it verbatim:
  `--- exported .mill-version (verbatim) --- 1.1.7`.
- **`repositories`-idiom pitfall — measured broken form.** `29-02-export-mill-tree.txt` quotes the exported
  `build.mill` verbatim: `def repositories = super.repositories ++ Seq(coursier.maven.MavenRepository("file:///...fixture-repo"))`
  — a bare `super.repositories` property (no `()`) constructing a `coursier.maven.MavenRepository` directly,
  the exact form Phase 28 measured does not compile on Mill 1.0.6.
- **`//> using dep` / `//> using repository` survive the export.** `29-01-export-sbt-tree.txt`'s exported
  `build.sbt` carries both `resolvers ++= Seq("repo-0" at "file://.../fixture-repo")` and
  `libraryDependencies ++= Seq("com.example" % "kettle-dataenum-fixture" % "1.0", ...)` — matching the
  documented "Your `//> using dep` Kotlin dependency and any `//> using repository` directive survive the
  export untouched (measured)".

**Evidence:** `docs/USAGE.md` §"sbt redirect" and §"Mill redirect";
`evidence/29-01-export-sbt-tree.txt`; `evidence/29-01-export-sbt-run-output.txt`;
`evidence/29-02-export-mill-tree.txt`; `evidence/29-02-export-mill-run-output.txt`.

---

## 3. SC3 — a real exported project, with the Kettle plugin applied, really compiles and executes

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A real scala-cli project with a plain Kotlin dependency is exported via
`scala-cli export --sbt` (or `--mill`), and the resulting exported project — with the new Kettle plugin
applied — actually compiles and executes against a real JVM, proving the documented path is real, not merely
theoretical."

ROADMAP SC3 requires only **ONE** leg ("`--sbt` (or `--mill`)"). **BOTH legs were carried to a real run**, so
the documentation's dual redirect is fully backed rather than half-asserted.

### sbt leg — `ScalaCliExportSbtTest` (29-01)

**Measured (`29-01-export-sbt-run-output.txt`), quoted verbatim:**

- **Derived-jar identification.** `sbt compile` against the retrofitted export:
  `[info] Kettle: deriving [compile] kettle-dataenum-fixture-1.0.jar (cache miss key=f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48)`
  then
  `Kettle: derived .../exported-sbt/target/kettle-derived/f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.8.4.jar — patched=9 created=0 backed=14 skipped=0`.
  The derived jar's zip entries (quoted in the same file) carry `.tasty` alongside `.class`:
  `kettle/dataenum/Money.class`, `kettle/dataenum/Money.tasty`, `kettle/dataenum/Shape.tasty`, etc.
- **`Runtime / fullClasspath` substitution.** The `--- Runtime / fullClasspath entries ---` section lists
  `.../kettle-cache/f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.8.4.jar`
  and does **NOT** list the original `kettle-dataenum-fixture-1.0.jar`. `sbt export Runtime / fullClasspath`
  output: `[info] Kettle: cache hit [runtime] kettle-dataenum-fixture-1.0.jar -> f73cae8...-0.1.0-SNAPSHOT-3.8.4.jar`
  and `[info] Kettle: cache hit [compile] kettle-dataenum-fixture-1.0.jar -> f73cae8...`. `kotlin-stdlib-2.4.0.jar`
  passes through unchanged (present in the classpath dump verbatim).
- **Forked-JVM run.** `sbt run` output verbatim:
  `[info] running (fork) kettle.consumer.transform.TransformMain` / `[info] KETTLE-SCALACLI-RUN=8` /
  `[success] Total time: 2 s`.
- **Verdict line (last line of file), verbatim:**
  `SCALACLI-01 sbt redirect (real scala-cli export --sbt -> kettle-sbt-plugin applied -> real forked-JVM run): PASS`.

**The negative control (`29-01-export-sbt-negative-control.txt`) — why it matters.** Before the plugin is
applied, the SAME exported project cannot compile the TASTY-only construct. Verbatim compiler error:

```
[error] 7 |    val bumped = Money(5, "USD").copy(amount = 8)
[error]   |method copy in class Money: (x$0: Int, x$1: String): kettle.dataenum.Money does not have a parameter amount
[error] -- [E127] Pattern Match Error: ...
[error]   |kettle.dataenum.Money cannot be used as an extractor in a pattern because it lacks an unapply or unapplySeq method with the appropriate signature
[error] 9 |      case Money(amount, _) => amount
[error]   |                               Not found: amount
[error] three errors found
[error] (Compile / compileIncremental) Compilation failed
```

Last line verbatim: `SCALACLI-01 negative control (exported project without the Kettle plugin cannot compile the TASTY-only construct): FAILED-AS-EXPECTED`.
Without this control, a green compile after applying the plugin would not distinguish "the Kettle plugin
worked" from "the Kotlin construct never needed the plugin in the first place" — the `copy(amount=…)` named
argument and the `case Money(amount, _)` extractor pattern are Scala-3-from-TASTY-only constructs, unreachable
via plain Java interop against the original `.class` files, so the plugin's derived-TASTY substitution is
exactly and only what makes the retrofitted build compile.

### Mill leg — `ScalaCliExportMillTest` (29-02)

**Measured (`29-02-export-mill-run-output.txt`), quoted verbatim:**

- **Resolved `runClasspath` substitution.** The `--- project.runClasspath entries (resolved) ---` section
  lists
  `.../exported-mill/out/project/runClasspath.dest/f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.8.4.jar`
  (a `.dest`-rooted `PathRef`: `ref:v0:f6be8948:.../runClasspath.dest/f73cae8...jar`) and does **NOT** list
  the original `kettle-dataenum-fixture-1.0.jar`. `kotlin-stdlib-2.4.0.jar` passes through unchanged
  (`qref:v1:6b76f8ae:.../kotlin-stdlib/2.4.0/kotlin-stdlib-2.4.0.jar`). The derived jar (identical content
  hash `f73cae8f…-0.1.0-SNAPSHOT-3.8.4.jar` to the sbt leg's) carries `.tasty` entries:
  `kettle/dataenum/Money.class` + `kettle/dataenum/Money.tasty` among 27 entries.
  Real Mill output: `[1-55] Kettle: deriving [compileClasspath] kettle-dataenum-fixture-1.0.jar (cache miss key=f73cae8...)`
  then `[1-61] Kettle: cache hit [runClasspath] ... -> f73cae8...-0.1.0-SNAPSHOT-3.8.4.jar` /
  `[1-61] Kettle: derived [runClasspath] ...`.
- **Real-JVM run.** `mill project.run` output verbatim: `[77/77] project.run` / `[77] KETTLE-SCALACLI-MILL-RUN=8`
  / `[77/77] ============================== project.run ============================== 8s`. (`[77]` is Mill's
  own task-id prefix — substring match, as 28-02 established.) The run happened on the exported project's
  **own self-bootstrapped Mill 1.0.6** — `29-02-export-mill-run-output.txt` shows
  `Downloading mill 1.0.6 from https://repo1.maven.org/maven2/com/lihaoyi/mill-dist/1.0.6/mill-dist-1.0.6.exe`
  — the generic exported launcher reading the patched `.mill-version`, exactly the documented user path.
- **Verdict line (last line of file), verbatim:**
  `SCALACLI-01 Mill redirect (real scala-cli export --mill -> kettle-mill-plugin applied -> real JVM run): PASS`.

No separate negative control was run for the Mill leg: 29-01 already measured that this exact construct
against this exact fixture is TASTY-only (the sbt negative control's compiler errors), and the Mill test's
subject is the export shape + retrofit, not re-proving the construct's TASTY-dependence.

**Evidence:** `evidence/29-01-export-sbt-run-output.txt`, `evidence/29-01-export-sbt-negative-control.txt`,
`evidence/29-02-export-mill-run-output.txt`.

---

## 4. Frozen-engine boundary (NINE paths)

This plan modifies **no** production code, no test code, and no documentation — only this gate document plus
three bookkeeping files (`REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`). The frozen boundary is proven
byte-unchanged against a **git-log-derived** anchor commit (never a hardcoded SHA or a path count from an
earlier phase's plan).

**The nine frozen `src/main` paths, exactly:**

1. `kettle-model/src/main`
2. `kettle-mapper/src/main`
3. `kettle-tasty-emitter/src/main`
4. `kettle-metadata-frontend/src/main`
5. `kettle-consumer/src/main`
6. `kettle-consumer-support/src/main`
7. `kettle-gradle-plugin/src/main`
8. `kettle-sbt-plugin/src/main/scala`
9. `kettle-mill-plugin/src/main`

**Honest note on the ninth path.** `kettle-mill-plugin/src/main` is **IN** the frozen set for Phase 29. It was
Phase 28's own new deliverable (and therefore explicitly OUTSIDE Phase 28's frozen EIGHT-path set — see
`28-GATE-EVIDENCE.md` §4), but from Phase 29 onward it is a pre-existing module from a prior phase and joins
the frozen set — the same rule that made `kettle-sbt-plugin/src/main` join the frozen set at Phase 28's start.
Seven (Phase 27's original list) + `kettle-sbt-plugin/src/main/scala` (frozen since Phase 28) +
`kettle-mill-plugin/src/main` (frozen since Phase 29) = **NINE**.

**Anchor derivation (exact commands run):**

```
$ git log --oneline --all --reverse -- .planning/phases/29-scala-cli-honest-answer/ | head -3
8bb0259 docs(29): phase context -- scala-cli Honest Answer
28d8571 docs(29): research phase domain
e965391 docs(29): validation strategy -- scala-cli Honest Answer

$ FIRST=$(git log --format=%H --all --reverse -- .planning/phases/29-scala-cli-honest-answer/ | head -1)
$ echo "$FIRST"
8bb0259866acf7f65cd451396724fa04e71bf0b2

$ ANCHOR=$(git rev-parse "$FIRST^")
$ echo "$ANCHOR"
32e14d049f99de0da4518e3a8dda056515d646ea

$ git log --oneline -1 "$ANCHOR"
32e14d0 docs(examples): consumer-showcase -- real consumer-side library consumption, 5 real engine gaps found
```

**Anchor: `32e14d049f99de0da4518e3a8dda056515d646ea`** (`32e14d0`, subject: *"docs(examples):
consumer-showcase -- real consumer-side library consumption, 5 real engine gaps found"*) — the parent of Phase
29's own first commit `8bb0259` ("docs(29): phase context -- scala-cli Honest Answer").

This **matches the planning-time cross-check value exactly** (the plan gave `8bb0259` first commit and
`32e14d0` anchor as a cross-check). The anchor is **not** Phase 28's own close commit — an unrelated
`examples/` documentation commit landed between the two phases — which is expected and fine.

**Sanity check — Phase 28's close commit `0463b15` is an ancestor of the anchor:**

```
$ git merge-base --is-ancestor 0463b15 32e14d049f99de0da4518e3a8dda056515d646ea && echo ancestor-ok
ancestor-ok

$ git log --oneline -1 0463b15
0463b15 docs(28-06): complete Mill Delivery phase-close plan (28-GATE-EVIDENCE.md, MILL-01..03 Validated)
```

`0463b15` (Phase 28's close) precedes `32e14d0` (the anchor), which precedes `8bb0259` (Phase 29's first
commit) — the anchor sits strictly between the two phases.

**Boundary proof — one command over all NINE paths, which MUST print nothing:**

```
$ git diff --stat 32e14d049f99de0da4518e3a8dda056515d646ea..HEAD -- \
    kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main \
    kettle-metadata-frontend/src/main kettle-consumer/src/main kettle-consumer-support/src/main \
    kettle-gradle-plugin/src/main kettle-sbt-plugin/src/main/scala kettle-mill-plugin/src/main
(completely empty)
```

**No new module added to the Gradle build:**

```
$ git diff 32e14d049f99de0da4518e3a8dda056515d646ea..HEAD -- settings.gradle.kts
(completely empty)

$ grep -c 'kettle-mill-plugin\|kettle-sbt-plugin' settings.gradle.kts
0
```

Neither `kettle-mill-plugin` nor `kettle-sbt-plugin` is in the Gradle build's `include(...)` list — both are
dogfooded, self-hosted modules built by their own tool (Mill / sbt), the established v1.3 pattern.

**Phase gate — run STRICTLY SEQUENTIALLY, one Gradle build at a time, nothing else building:**

1. `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` — **run once, came back
   `BUILD SUCCESSFUL in 2s` UP-TO-DATE** (Gradle's own task cache considered the task already satisfied by
   29-02's own full-spike-suite run earlier this session, producing no fresh evidence). Fixed with `--rerun`
   forcing a genuine fresh execution (Rule 3 — blocking; see §5): **`./gradlew :kettle-gradle-plugin:test
   --tests "dev.kettle.gradle.spike.*" --rerun` → `BUILD SUCCESSFUL in 35m 15s`**. All spike/delivery-package
   tests green, including both Phase 29 scala-cli tests (`ScalaCliExportSbtTest`, `ScalaCliExportMillTest`)
   and every Phase 26/27/28 sbt- and Mill-side test, in one pass, zero failures.
2. `./gradlew :kettle-gradle-plugin:test --rerun` (full module suite, forced fresh) —
   **`BUILD SUCCESSFUL in 40m 41s`**. Test-report totals
   (`kettle-gradle-plugin/build/test-results/test/*.xml`): **28 test classes, 59 tests, 0 failures, 0 errors,
   0 skipped.**

Both runs were executed one after the other, never concurrently, and never while any other Gradle / sbt /
Mill / scala-cli build was running.

**Test counts read from `kettle-gradle-plugin/build/test-results/test/` (never estimated):**

| Gate run | Command | Result | Classes | Tests | Failures | Errors | Skipped |
|---|---|---|---|---|---|---|---|
| 1 (spike/delivery set, `--rerun`-forced) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*" --rerun` | `BUILD SUCCESSFUL in 35m 15s` | 18 | 29 | 0 | 0 | 0 |
| 2 (full module suite) | `./gradlew :kettle-gradle-plugin:test --rerun` | `BUILD SUCCESSFUL in 40m 41s` | 28 | 59 | 0 | 0 | 0 |

Run 2's 28 classes / 59 tests = run 1's 18 classes / 29 tests (every Phase 26/27/28/29 spike-package class,
including `ScalaCliExportSbtTest` and `ScalaCliExportMillTest`) plus the 10 pre-existing v1.2 delivery classes
/ 30 tests (`ArrowTransformAcceptanceTest`, `ConsumerTransformAcceptanceTest`, `ConsumerTransformCachingTest`,
`ConsumerTransformSanityProbeTest`, `ConsumerTransformSubstitutionControlTest`,
`ConsumerTransformVerificationTest`, `KettleGradlePluginFunctionalTest`, `KettleGradlePluginTest`,
`ScalaConsumerDependencyTest`, `StdlibPassThroughTest`) that run 1's `--tests` filter excludes. Run 2's own 28
classes matches the previous close's (`28-GATE-EVIDENCE.md`) 26 classes + Phase 29's 2 new scala-cli classes;
59 tests matches 57 + 2 (each new class carries exactly one `@Test`).

**Environmental hygiene (before / after the gate).** Before: checked `ps aux` for orphaned
`sbt-launch.jar` / `mill` / stale Gradle-daemon processes and `vm_stat` for free memory. One genuinely
orphaned, idle bloop (scala-cli compile-server) daemon (pid 10660, 0.1% CPU, ~1h30m old — a leftover from
29-01/29-02's scala-cli runs, and 29-03 runs no scala-cli at all) was killed as routine hygiene before the
gate, restoring free RAM from ~95 MB to ~383 MB. The pre-existing idle Gradle 9.6.1 daemon (pid 98689) and the
idle `kotlin-build-tools` daemon (pid 99076, noted in the plan as harmless) were left in place — the Gradle
daemon is the one this build reused throughout. No orphaned `sbt-launch.jar` or `mill` process was present at
any point before the gate. No `ExternalLauncher.launch()` hang (the recurring, deliberately out-of-scope
Phase-26-owned issue — `27-GATE-EVIDENCE.md` §6) occurred during either gate run; both builds completed
cleanly on their first real (`--rerun`) attempt with no kill/retry needed for a genuine hang. After: re-checked
`ps aux` and found two genuinely orphaned, idle sbt 2.x thin-client server processes (`/tmp/k26sbt2x-*`,
`--detach-stdio`, 0.0-0.1% CPU, leftovers from `SbtMajorVersionSplitProbeTest` — the same recurring pattern
every prior Phase 26/27/28 gate documented) — killed as routine post-gate hygiene, restoring free RAM from
~76 MB to ~1.9 GB.

**Prior-phase evidence regeneration (carried-forward precedent, not a deviation).** The full-suite run
(gate run 2) cosmetically regenerated 28 already-committed Phase 26/27/28 evidence files (fresh
temp-path/timestamp/download-interleaving content, semantically identical measured outcome lines) — reverted
via `git checkout -- .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence
.planning/phases/27-sbt-delivery/evidence .planning/phases/28-mill-delivery/evidence`; `git status --porcelain`
on those three directories confirmed clean afterward. Phase 29's OWN five evidence files (`29-01-*`, `29-02-*`)
were ALSO cosmetically regenerated by both gate runs (download-order/timestamp/temp-path churn only — diffed
line-by-line and confirmed every measured value stable: `sbt.version=2.0.1`, `.mill-version` `1.1.7`, the
derived-jar hash `f73cae8f…`, `KETTLE-SCALACLI-RUN=8`, `KETTLE-SCALACLI-MILL-RUN=8`, and the negative
control's exact compiler-error text) — per this plan's own instruction these were KEPT (not reverted), since
they are Phase 29's own legitimately-regenerated evidence, not a prior phase's frozen record. Their verdict
lines survive: `grep -c 'SCALACLI-01 sbt redirect' evidence/29-01-export-sbt-run-output.txt` == 1,
`grep -c 'SCALACLI-01 Mill redirect' evidence/29-02-export-mill-run-output.txt` == 1,
`grep -c 'FAILED-AS-EXPECTED' evidence/29-01-export-sbt-negative-control.txt` == 1.

**Net result:** both phase-gate builds green on their first real (`--rerun`-forced) attempt, zero test-logic
failures anywhere in the 59-test full suite, zero regression in any already-shipped delivery layer (Gradle,
sbt, or Mill), the frozen nine-path boundary byte-unchanged against the git-log-derived anchor.

---

## 5. Deviations, forced corrections and deferred items

**Auto-fixed deviations across 29-01 / 29-02 / 29-03 (2 total: 1 in 29-01, 1 in this closing plan):**

- **29-01 (1 deviation, Rule 3 — blocking): `scala-cli export` requires `--power`.**
  `scala-cli export --sbt …` exited 1 with `The --sbt option is restricted. You can run it with the --power flag`.
  The per-run isolated `SCALA_CLI_HOME` set by `runScalaCli` does not inherit the machine's global
  `scala-cli config power true` (29-RESEARCH's manual run used a warmed, non-isolated home). Fixed by adding
  `--power` to the export arg list in `ScalaCliExportSbtTest` (`listOf("export", "--power", "--sbt", "-o", …)`);
  `runScalaCli` itself unchanged (the flag belongs to the caller's arg list). Committed in `bccb337`.
- **29-02 (0 task-logic deviations):** `--power` carried forward from 29-01 into `ScalaCliExportMillTest`'s
  export arg list — anticipated by the plan text, not a re-discovery. Two documentation-scope judgment calls
  (both disclosed in 29-02-SUMMARY.md's Decisions): removing `docs/FEATURE_PARITY.md`'s now-false "A live
  bookkeeping note" section (it described an `SBT-01..04 = Pending` state `REQUIREMENTS.md` no longer shows),
  and adding `MILL-01..03` + `SCALACLI-01` prose bullets to `FEATURE_PARITY.md`'s "delivery-breadth work so
  far" section for internal consistency with the status table. Neither touched a bookkeeping file.
- **29-03 (this plan, 1 deviation, Rule 3 — blocking): gate run 1's non-`--rerun` command returned a cached
  UP-TO-DATE no-op.** The plan's literal Task 2 step D.1 command
  (`./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"`, no `--rerun`) returned
  `BUILD SUCCESSFUL in 2s` with the `:kettle-gradle-plugin:test` task reported `UP-TO-DATE` — Gradle's own
  task-output cache considered the task already satisfied by 29-02's own full-spike-suite run earlier in this
  session, so it produced zero fresh evidence and would have made this gate's own record unverifiable. Fixed
  by re-running with `--rerun` appended (the same flag Task 2 step D.2 already mandates for run 2, and the
  same precedent `28-GATE-EVIDENCE.md` §4's own run 1 command used: `--tests "dev.kettle.gradle.spike.*"
  --rerun`) — the forced-fresh run then produced real, fresh counts (`BUILD SUCCESSFUL in 35m 15s`, 18 classes
  / 29 tests / 0 failures / 0 errors). No test code, harness code, or fixture was touched — this is a gate
  execution-command correction, not a code fix. The frozen-boundary anchor derived fresh at execution time
  matched the plan's planning-time cross-check value exactly (`32e14d0`); no anchor correction was needed.
  See §"Plan-literal cross-checks" below for the plan-count arithmetic.

**Plan-literal cross-checks (this closing plan) — all matched, no correction needed:**

- **Phase 29 plan count:** `ls .planning/phases/29-scala-cli-honest-answer/*-PLAN.md | wc -l` = **3**
  (29-01, 29-02, 29-03) — matches the plan's literal "3 plans".
- **Cumulative v1.3 plan total:** `ls .planning/phases/2{5,6,7,8,9}-*/*-PLAN.md | wc -l` = **22**
  (3 + 5 + 5 + 6 + 3) — matches the plan's literal "22". (Phase 28's own close disclosed a correction from a
  miscounted 18 to 19 for the 25-28 subtotal; adding Phase 29's 3 plans gives 22, consistent.)
- **29-01 / 29-02 carry `requirements: []`:** confirmed via `grep -n 'requirements:'` — nothing was ticked
  early. No commit since Phase 28's close (`4dfeddb`, "docs(28): close phase -- mill delivery") touched
  `REQUIREMENTS.md`.

**Documented version literals vs measurement (from 29-02-SUMMARY.md, carried forward):** **no difference** —
every literal the docs text specifies (`sbt.version` `2.0.1`→`1.10.7`, `.mill-version` `1.1.7`→`1.0.6-jvm`,
coordinate `kettle-mill-plugin_mill1_3`) matched this phase's measured evidence exactly.

**Deferred items, carried forward (not gaps — explicitly out of SCALACLI-01's scope per `29-CONTEXT.md`'s
Deferred Ideas):**

- **`SCALACLI-02`** — a true scala-cli-native wrapper/launcher (pre-resolve + derive + substitute via a
  shadow Maven repo or `--jar`/`using` rewriting). v2, gated on TSPIKE-02's shadow-repo NO-GO being revisited
  AND demonstrated user demand. `docs/USAGE.md` and `docs/FEATURE_PARITY.md` both name it as a v2 candidate,
  not in progress.
- **`METALS-01`** — Metals/BSP-visible derived symbols for sbt and Mill. v2; needs its own targeted spike.
- **`DOCTOR-01`** — a uniform `kettle doctor` / `--dry-run` diagnostic across delivery layers. v2.
- **`ExternalLauncher.launch()`'s missing-timeout-on-hung-child-stream bug** (first documented
  `27-GATE-EVIDENCE.md` §5/§6, recurred through Phase 28) — Phase-26-owned test-harness code, out of
  SCALACLI-01's scope, deliberately left unfixed. **It did NOT recur during Phase 29** — 29-01's and 29-02's
  full-spike regression runs and this plan's two gate runs all completed without a hang.
- **Re-litigating whether scala-cli truly has no post-resolution hook** — this phase's own accepted premise
  (TSPIKE directive-reference research), never re-measured here by design.

---

## 6. Evidence index

| Evidence file | Plan | What it proves | Cited by |
|---|---|---|---|
| `evidence/29-01-export-sbt-tree.txt` | 29-01 | exported sbt tree (3 files, no `plugins.sbt`), verbatim exported `build.sbt` + `build.properties` (`sbt.version=2.0.1`), full `scala-cli export --sbt` output | §2 (measured pitfall + surviving directives) |
| `evidence/29-01-export-sbt-negative-control.txt` | 29-01 | exported project WITHOUT the Kettle plugin fails to compile the TASTY-only construct (`copy(amount=…)` / extractor pattern), exit 1, `FAILED-AS-EXPECTED` | §3 (sbt leg — why the control matters) |
| `evidence/29-01-export-sbt-run-output.txt` | 29-01 | final `plugins.sbt`/`build.sbt`, derived-jar zip entries + `Kettle: derived`, `Runtime / fullClasspath` substitution (original absent), forked-JVM `KETTLE-SCALACLI-RUN=8`, `SCALACLI-01 sbt redirect …: PASS` | §2, §3 (sbt leg) |
| `evidence/29-02-export-mill-tree.txt` | 29-02 | exported Mill tree, verbatim `.mill-version` (`1.1.7`), verbatim broken `repositories` idiom, full `scala-cli export --mill` output | §2 (measured Mill pitfalls) |
| `evidence/29-02-export-mill-run-output.txt` | 29-02 | patched `.mill-version` (`1.0.6-jvm`), rewritten `build.mill`, resolved `runClasspath` substitution (`.dest`-rooted derived `PathRef`, original absent), self-bootstrapped Mill 1.0.6, `KETTLE-SCALACLI-MILL-RUN=8`, `SCALACLI-01 Mill redirect …: PASS` | §2, §3 (Mill leg) |

Every file under `.planning/phases/29-scala-cli-honest-answer/evidence/` appears above.

---

## Summary

- **SC1 — the honest answer with the architectural reason — PASS.** `docs/USAGE.md`'s scala-cli section states
  plainly that no post-resolution extension point of any kind exists, gives the concrete architectural reason
  (no `--plugin`/hook between resolution and compilation), attributes it to Phase 26 scope-lock research, and
  says "Kettle will not ship a scala-cli plugin." The old "not a validated recipe" caveat is gone
  (`grep -c` → 0), and `docs/FEATURE_PARITY.md` no longer contradicts it.
- **SC2 — the concrete, copy-pasteable redirect — PASS.** Both `scala-cli export --sbt` and
  `scala-cli export --mill` recipes are given verbatim with their exact edits; every version literal
  (`sbt.version=1.10.7`, `.mill-version` → `1.0.6-jvm`) is the value this phase's own tests applied, and every
  documented pitfall (`sbt.version=2.0.1`, `.mill-version` `1.1.7`, the broken `MavenRepository` idiom) is a
  measured export default quoted from the evidence.
- **SC3 — a real exported project really compiles and executes — PASS.** BOTH legs (ROADMAP required only
  one): `ScalaCliExportSbtTest` — real `scala-cli export --sbt` → `kettle-sbt-plugin` retrofit → derived jar
  on `Runtime / fullClasspath` (original absent) → forked-JVM `KETTLE-SCALACLI-RUN=8`, with a
  genuinely-failing negative control; `ScalaCliExportMillTest` — real `scala-cli export --mill` →
  `kettle-mill-plugin` retrofit → derived `.dest`-rooted `PathRef` on `runClasspath` (original absent) →
  real JVM `KETTLE-SCALACLI-MILL-RUN=8` on the exported project's own self-bootstrapped Mill 1.0.6.
- **Frozen NINE-path boundary — byte-unchanged.** `git diff --stat 32e14d0..HEAD` on all nine frozen
  `src/main` paths COMPLETELY EMPTY; anchor `32e14d0` derived by `git log` at execution time (parent of Phase
  29's first commit `8bb0259`), sanity-checked that Phase 28's close `0463b15` is its ancestor.
  `settings.gradle.kts` unchanged; `kettle-mill-plugin` / `kettle-sbt-plugin` absent from its `include(...)`.
- **Phase gate — green.** Spike/delivery set (`--rerun`-forced after an initial UP-TO-DATE no-op, see §5)
  `BUILD SUCCESSFUL in 35m 15s`, 18 classes / 29 tests; full module suite `--rerun`
  `BUILD SUCCESSFUL in 40m 41s`, 28 classes / 59 tests / 0 failures / 0 errors / 0 skipped. Run strictly
  sequentially, no hang.
- **SCALACLI-01 is the ONLY requirement ID Phase 29 ticks** — see the `REQUIREMENTS.md` tick Task 3 of this
  plan makes. This brings v1.3's requirement coverage to **13/13 Validated** (SHARE-01/02/03, TSPIKE-01/02,
  SBT-01/02/03/04, MILL-01/02/03, SCALACLI-01). Recording that fact is this phase's job; **declaring or
  shipping the v1.3 milestone (audit, archive, git tag) is the ship-milestone workflow's job, not this
  phase's** — the milestone is NOT marked SHIPPED here.
