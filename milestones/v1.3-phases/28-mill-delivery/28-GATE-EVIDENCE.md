# Phase 28 — Mill Delivery — Gate Evidence

**Measured:** 2026-09-09 · **Tools:** Mill launcher 1.0.6-jvm (self-bootstrapped, `com.lihaoyi:mill-dist:1.0.6`), Scala 3.8.4 (consumer builds) / 3.7.4 (`kettle-mill-plugin`'s own build), Java 21 (Homebrew)
**Requirements:** MILL-01, MILL-02, MILL-03

This is Phase 28's designated closing-plan gate (28-06), backing the ONLY requirement ticks of this phase —
**MILL-01, MILL-02, MILL-03** — per `.planning/ROADMAP.md`'s "### Phase 28: Mill Delivery" section (its 3 Success
Criteria) and this plan's frontmatter `requirements: [MILL-01, MILL-02, MILL-03]`. Every claim below quotes a
real committed file under `.planning/phases/28-mill-delivery/evidence/`, never a SUMMARY's paraphrase.

---

## 1. SC1 — one header-import + one trait mixin, BOTH compileClasspath and runClasspath, isolation proven against a persistent daemon

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A real, from-scratch Mill module with one header-import line plus one trait
mixin and no other Kettle-specific setting resolves a plain Kotlin `mvnDep` such that BOTH the
`compileClasspath` and `runClasspath` targets contain the Kettle-derived jar in place of the original —
confirmed by inspecting the actual target output, not merely a successful compile."

**Measured, both-target substitution (`28-02-mill01-compileclasspath.txt`, `28-02-mill01-runclasspath.txt`,
`28-02-mill01-run-output.txt`):**

- `mill=1.0.6 scala=3.8.4 kettle=0.1.0-SNAPSHOT`. The consumer's own `build.mill` carries exactly ONE
  `//| mvnDeps: ["dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT"]` header line, one
  `import dev.kettle.mill.KettleModule` line and one `KettleModule` mixin (`object probe extends ScalaModule,
  KettleModule`) — zero other Kettle-specific setting.
- **`compileClasspath` (`28-02-mill01-compileclasspath.txt`):** `identified derived (TASTY-carrying) entry:
  .../out/probe/compileClasspath.dest/f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.8.4.jar`
  — quoted verbatim: `ORIGINAL kettle-dataenum-fixture-1.0.jar present: false`, `kotlin-stdlib sha256:
  ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c`, `tool-leak-denylist + tasty-core hits:
  (none)`.
- **`runClasspath` (`28-02-mill01-runclasspath.txt`):** the SAME cache key derived to the SAME filename, this
  time `.dest`-rooted under `runClasspath.dest`: `identified derived (TASTY-carrying) entry:
  .../out/probe/runClasspath.dest/f73cae8...-0.1.0-SNAPSHOT-3.8.4.jar` — `ORIGINAL
  kettle-dataenum-fixture-1.0.jar present: false`, `kotlin-stdlib sha256:
  ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c`, `tool-leak-denylist + tasty-core hits:
  (none)`. Real `show probe.runClasspath` output: `[1-61] Kettle: cache hit [runClasspath]
  kettle-dataenum-fixture-1.0.jar -> f73cae8...-0.1.0-SNAPSHOT-3.8.4.jar` then `[1-61] Kettle: derived
  [runClasspath] kettle-dataenum-fixture-1.0.jar -> f73cae8...-0.1.0-SNAPSHOT-3.8.4.jar`.
- Every `PathRef` for the derived entry is `.dest`-rooted (`ref:v0:f6be8948:.../runClasspath.dest/f73cae8...jar`),
  never a bare `os.Path` and never a coursier-cache path — closing PITFALLS #7 by construction on BOTH targets,
  never a compile-only intermediate state (ARCHITECTURE.md Anti-Pattern 2).
- Real `mill probe.compile`: `[52/52] ============================== probe.compile ============================== 6s`
  — a genuine compile of `Money(5,"USD").copy(amount=8)` + `case Money(amount,_)`, TASTY-only Scala 3
  constructs unreachable via Java interop, succeeding only because the derived jar's `.tasty` entries are
  present (`28-02-mill01-run-output.txt`'s zip listing: `kettle/dataenum/Money.tasty` among 27 entries).
- Real `mill probe.run` (rung-3, a real forked JVM): `[77/77] probe.run` then `[77] KETTLE-MILL-RUN=8` then
  `[77/77] ============================== probe.run ============================== 9s`.
- Verbatim outcome line (`28-02-mill01-run-output.txt`, last line): **`MILL-01 both-target substitution +
  rung-3 execution: PASS`**.

**Measured, bare header-import path (`28-01-header-import.txt`):**

- A from-scratch consumer with ZERO Kettle lines beyond one `//| repositories` header, one `//| mvnDeps`
  header, one `import dev.kettle.mill.KettleModule` line and one `KettleModule` mixin (plus the plain-Kotlin
  fixture coordinate) resolved the isolated tool classpath via `show probe.kettleToolClasspath`: `output lists
  asm: true ; kotlin-metadata: true ; kettle-consumer: true`. Verbatim outcome line: **`MILL-01 bare
  header-import + mixin resolves the isolated tool classpath: CLOSED`**.

**Measured — the phase's one genuinely open question, isolation across a persistent Mill daemon
(`28-03-mill01-hostile-neighbor.txt`):**

`26-SPIKE-VERDICT.md` §1 explicitly deferred one question to this phase and forbade assuming sbt's
already-measured per-invocation isolation PASS transfers unmodified: *"Does a forked
`os.proc`/`Jvm.callProcess` invocation of `ConsumerMain` from a Mill task keep ASM/`kotlin-metadata-jvm` out of
the Mill daemon's classloader, given a conflicting version present as another module's `mvnDeps`?"* Unlike
sbt's thin-client/per-invocation model, Mill's own architecture keeps a persistent daemon process alive across
separate CLI invocations — the daemon's classloader state, once populated, does not automatically reset between
commands the way a freshly-forked sbt process does. This made the question genuinely open, not a formality: a
daemon that had already loaded a hostile dependency, or that had already performed one real subprocess
derivation, could in principle leak state into a later invocation sharing the same daemon in a way a
per-invocation tool never could.

- **Test A (hostile-neighbor purity across a persistent daemon):** ONE `isolation`/`MILL_HOME` object was
  reused across TWO separate `mill` invocations (deliberately never passing `--no-daemon` — the one Phase 28
  test file required to omit it, so the SAME daemon process serves both). Invocation 1
  (`mill show hostile.compileClasspath`) proves a real, deliberately conflicting `org.ow2.asm:asm:7.0` was
  REALLY resolved for a real, unrelated sibling `hostile` `ScalaModule` — not merely declared — quoted
  verbatim: `.../isolation/csr/https/repo1.maven.org/maven2/org/ow2/asm/asm/7.0/asm-7.0.jar` present in
  `hostile.compileClasspath`. Invocation 2, against the SAME daemon, shows `probe.compileClasspath` and
  `probe.runClasspath` still carry `tool-leak-denylist + tasty-core + hostile-version (asm-7.0) hits on probe's
  classpaths: (none)`, and exactly one content-identified derived (TASTY-carrying) jar on each target — the
  hostile neighbor's real resolution on a sibling module, sharing the SAME persistent daemon, changes nothing
  about `probe`'s own classpath cleanliness or substitution correctness. Verbatim outcome line: **`MILL-01
  hostile-neighbor purity across a persistent daemon: PASS`**.
- **Test B (decisive fork-proof from inside a daemon that already derived a jar):** invocation 1
  (`probe.compile`) triggers a real out-of-process derivation (`'Kettle: derived ' banner present in
  probe.compile output: true`). Invocation 2, against the SAME daemon that had just performed that real
  derivation moments earlier, runs a `Class.forName`-based `probe.kettleForkProof` Mill task (defined directly
  in the consumer's own `build.mill`) and gets the verbatim line: `[1-1] KETTLE-MILL-FORK-PROOF:
  consumerMain=absent kotlinMetadata=absent asm=absent consumerSupport=present`. `dev.kettle.consumer.ConsumerMain`
  and `kotlin.metadata.jvm.KotlinClassMetadata` are NOT loadable from the daemon's own classloader even
  immediately after that SAME daemon just derived a real jar via a forked subprocess — decisive proof
  derivation runs in a genuinely separate process, not merely a separate invocation. `consumerSupport=present`
  is by design (`kettle-consumer-support` is a real compile dependency of `kettle-mill-plugin` itself, not
  tool-isolated — mirrors SBT-03's identical, deliberate finding). A static source guard over
  `kettle-mill-plugin/src/dev/kettle/mill/*.scala` (`KettleClasspathOverride.scala`, `KettleModule.scala`)
  confirms `forbidden in-process shortcuts found: (none)` — zero occurrences of
  `withClassLoader`/`createClassLoader`/`ProcessBuilder`/`Runtime.getRuntime`. Verbatim outcome line: **`MILL-01
  derivation is a genuine out-of-process fork, even across a persistent daemon: PASS`**.

**The explicit finding on whether Mill's daemon persistence changes the isolation picture from sbt's
per-invocation model (28-03-SUMMARY.md's own closing statement, carried forward verbatim in substance):** it
does NOT. Mill's persistent daemon does not defeat `Jvm.callProcess`'s subprocess isolation — the measured
result is **architecturally identical** to sbt's already-measured PASS (`27-GATE-EVIDENCE.md` §3), not a
weaker guarantee requiring a different mechanism, and not a different problem shape despite the genuinely
different daemon-lifecycle architecture. This was a real, owned unknown going into Phase 28 (26-SPIKE-VERDICT.md
§1's explicit deferral) — it resolved in Kettle's favor by measurement, not by assumption, and required no
isolation-hardening beyond the `Jvm.callProcess`-based mechanism 28-02 had already written for ordinary
substitution correctness.

**Evidence:** `evidence/28-02-mill01-compileclasspath.txt`, `evidence/28-02-mill01-runclasspath.txt`,
`evidence/28-02-mill01-run-output.txt`, `evidence/28-01-header-import.txt`,
`evidence/28-03-mill01-hostile-neighbor.txt`.

---

## 2. SC2 — PathRef-returning target, cached derivation, second consecutive build is a no-op

## Verdict: PASS

**ROADMAP criterion (verbatim):** "The derivation target returns a `PathRef`-wrapped result (never a bare
`os.Path`), and running the same real Mill build twice in a row shows the second run is a genuine cache hit
with no re-derivation — confirmed via Mill's own task-caching output/logs, not wall-clock speed alone."

**Measured (`28-04-mill02-cache-noop.txt`) — THREE sequential real `--no-daemon` Mill subprocess invocations,
matching SBT-02's own stronger cold/warm/cache-deleted-re-derive bar:**

- `mill=1.0.6-jvm scala=3.8.4 kettle=0.1.0-SNAPSHOT cacheDir=.../kettle-cache`.
- **RUN 1 (cold):** `[1-55] Kettle: deriving [compileClasspath] kettle-dataenum-fixture-1.0.jar (cache miss
  key=f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48)` then `[1-55] Kettle: derived
  [compileClasspath] kettle-dataenum-fixture-1.0.jar -> f73cae8...-0.1.0-SNAPSHOT-3.8.4.jar`. (Run 1's own
  output legitimately also shows a `[1-61] Kettle: cache hit [runClasspath]` line alongside — `show
  probe.runClasspath` transitively evaluates `compileClasspath` first WITHIN the same cold subprocess, so this
  is correct cross-target `DerivedJarCache` reuse in one process, not a pre-warm cache.)
- **RUN 2 (warm) — the no-op, and the plan's own MEASURED FINDING closing 28-RESEARCH Pitfall 6:** quoted
  verbatim, **`Mill task-level re-execution on the warm run: skipped-entirely`** — NEITHER a `Kettle: deriving`
  NOR a `Kettle: cache hit` line appears at all. Mill's OWN disk-based, project-scoped Task-level evaluator
  cache (persisted in `out/` across separate `--no-daemon` invocations of the SAME `projectDir`) skips
  re-executing the `compileClasspath`/`runClasspath` override `Task` body ENTIRELY once its inputs are
  unchanged — one layer ABOVE `DerivedJarCache`, which is only ever consulted if Mill's own evaluator decides
  the Task must re-run at all. This is a real, measured Mill-specific architectural finding, distinct from
  sbt's own no-op mechanism (sbt has no equivalent whole-Task-skip layer above `DerivedJarCache` — every sbt
  invocation always re-evaluates its settings graph, and the no-op there is `DerivedJarCache` alone).
- **RUN 3 (cache root deleted, PLUS a forced `mill clean probe.runClasspath` step) — re-derivation control:**
  the deletion alone was NOT sufficient — Mill's own Task-level cache has no dependency edge on the external
  `KETTLE_CACHE_DIR` env var (a plain `sys.env` read inside the Task body, invisible to Mill's own Task-input
  hashing), so a bare re-run of the identical `show` command silently skipped just like run 2. A genuine `mill
  clean probe.runClasspath` invocation (a real Mill task, confirmed via `mill --help`, not a flag) was required
  immediately before run 3 to force Mill to forget its own cached Task output. After that: `[1-61] Kettle:
  deriving [runClasspath] kettle-dataenum-fixture-1.0.jar (cache miss key=f73cae8...)` then `[1-61] Kettle:
  derived [runClasspath] kettle-dataenum-fixture-1.0.jar -> f73cae8...-0.1.0-SNAPSHOT-3.8.4.jar` — genuine
  re-derivation under the SAME `(hash, kettleVersion, scalaVersion)` filename.
- **Cache-entry filename (measured, stable across all three runs):**
  `f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.8.4.jar`.
- **Log/timestamp table (quoted verbatim, the no-op proof — NOT wall-clock inference):**

  | Run | lastModified | sha256 |
  |---|---|---|
  | 1 (cold) | `2026-09-08T18:03:38.674049916Z` | `13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf` |
  | 2 (warm) | `2026-09-08T18:03:38.674049916Z` (byte-identical mtime) | `13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf` |
  | 3 (re-derived, after `mill clean`) | `2026-09-08T18:04:07.170188866Z` (new mtime — genuine re-derivation) | `13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf` (same content, deterministic) |

  Run 2's mtime is byte-identical to Run 1's — direct proof the file was never rewritten (a genuine no-op),
  not merely fast. Run 3's mtime genuinely changes (real re-derivation occurred) while the SHA-256 content
  stays the same (deterministic re-derivation from the same source jar).
- Verbatim outcome line (last line of file): **`MILL-02 second consecutive build is a no-op: PASS`**.

**`PathRef`, never a bare `os.Path` (cross-referenced from SC1's own evidence, load-bearing here too):** every
derived-entry `PathRef` shown in `28-02-mill01-compileclasspath.txt`/`28-02-mill01-runclasspath.txt` is
`.dest`-rooted (`ref:v0:<hash>:.../compileClasspath.dest/<file>.jar` / `.../runClasspath.dest/<file>.jar`),
confirmed in-source by `KettleModule.compileClasspath`/`.runClasspath`, both real `T[Seq[PathRef]]` overrides —
PITFALLS #7's "a non-`Task.dest` `PathRef` silently drops the file from Mill's own cache" gap is closed by
construction, not merely by this run's observed behavior.

**Per-jar cache-granularity decision (28-RESEARCH Open Question 4), quoted from `28-04-SUMMARY.md`'s
key-decisions and recorded in-source in `KettleClasspathOverride`'s own scaladoc:** **Rung 1 fired — the
monolithic per-classpath `Task` shape from 28-02 is RETAINED**, not decomposed into a `Task.traverse`-per-jar
form. The measurement above made the decision more clear-cut than the plan's own default framing: since Mill's
own Task-level cache already skips the WHOLE override `Task` on an unchanged build, a per-jar decomposition
would only matter for the case where the Task DOES re-run — and in that case `DerivedJarCache` already gives
each already-processed entry an instant hit regardless of whether the surrounding Task is monolithic or
per-jar-decomposed. The two caching layers are complementary (Mill: "does this Task need to re-run at all";
`DerivedJarCache`: "has this exact `(jar content hash, Kettle version, Scala version)` already been derived,
ever, by any build"), not a choice between them — mirrors SBT-02's own DerivedJarCache-is-the-real-cache
framing, with the added Mill-specific Task-level layer on top.

**Evidence:** `evidence/28-04-mill02-cache-noop.txt` (cross-referencing `evidence/28-02-mill01-compileclasspath.txt`
/ `evidence/28-02-mill01-runclasspath.txt` for the `PathRef`/`.dest` proof).

---

## 3. SC3 — real published Arrow, compiled and executed on a real JVM

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Real published `io.arrow-kt:arrow-core` (zero Kettle anywhere in Arrow's
own build), added to a real Mill module via only the new mixin trait, compiles and its
`Either`/`Option`/extension-function usage executes correctly on a real JVM — the Mill-delivery analogue of
CVALID-01, scoped to delivery correctness."

**Measured (`28-05-mill03-arrow.txt`):**

- `arrowCoordinate=io.arrow-kt:arrow-core-jvm:2.2.3` — real, resolved from Maven Central by Mill's own coursier
  resolver on the FIRST attempt (no fallback to the plain `io.arrow-kt:arrow-core` coordinate was needed); the
  consumer's own `build.mill` carries zero Kettle involvement in Arrow's own build — `io.arrow-kt:arrow-core-jvm:2.2.3`
  is an ordinary `mvnDeps` entry.
- **`compileClasspath` derived Arrow entry:** path
  `.../out/probe/compileClasspath.dest/a2d334ad01cf22cc534ff254788d1877e4df1564fd2b1101736a6c0e8d9a7a47-0.1.0-SNAPSHOT-3.8.4.jar`,
  `sha256: 54d6cc221793f70f23c0c58e1a5c72679750bd3018b593be69fc7f36243a73d3`, quoted verbatim: **`arrow/core/Either.class
  carries TASTY: yes`**.
- **`runClasspath` derived Arrow entry:** identical path shape rooted under `runClasspath.dest`, identical
  sha256, quoted verbatim: **`arrow/core/Either.class carries TASTY: yes`** — the SAME derived entry serves
  both targets.
- Both `COMPILE CLASSPATH` and `RUN CLASSPATH` section dumps (evidence lines 30-56) confirm the derived Arrow
  jar plus its Arrow-sibling derived jars are present under `out/probe/{compileClasspath,runClasspath}.dest/`;
  the original `arrow-core-jvm-2.2.3.jar` is absent from both sections.
- **Arrow sibling derive-vs-passthrough map (RECORDED, not asserted, per 24-RESEARCH Open Question 4), both
  targets identical, and IDENTICAL to the sbt precedent's own recorded map (`27-GATE-EVIDENCE.md` §4):**
  `compileClasspath: {arrow-atomic-jvm=derived, arrow-annotations-jvm=derived, arrow-exception-utils-jvm=derived}`,
  `runClasspath: {arrow-atomic-jvm=derived, arrow-annotations-jvm=derived, arrow-exception-utils-jvm=derived}` —
  no Mill-specific classifier divergence.
- **`kotlin-stdlib` pass-through:** `probe jar sha256: ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c`,
  quoted verbatim: **`kotlin-stdlib sha256 match: yes`**.
- **`Kettle: skipped` lines:** `(none)` — zero. The classpath-roots gap that both 24-03 (v1.2 Gradle) and 27-04
  (Phase 27 sbt) had to diagnose and fix did not recur for Mill; `ConsumerMain`'s roots were already correctly
  wired from 28-02 onward.
- Real `mill show probe.compileClasspath`: `[1-25] Kettle: deriving [compileClasspath] arrow-core-jvm-2.2.3.jar
  (cache miss key=a2d334ad01cf22cc534ff254788d1877e4df1564fd2b1101736a6c0e8d9a7a47)` then `[1-25] Kettle: derived
  [compileClasspath] arrow-core-jvm-2.2.3.jar -> a2d334ad...-0.1.0-SNAPSHOT-3.8.4.jar`, plus one
  deriving/derived pair each for `arrow-glue-fixture-1.0.jar`, `arrow-atomic-jvm-2.2.3.jar`,
  `arrow-annotations-jvm-2.2.3.jar`, `arrow-exception-utils-jvm-2.2.3.jar` — five siblings total, all derived.
- Real `mill probe.run` (rung-3, a real forked JVM): `[77] KETTLE-MILL-ARROW=Right(42),Left(negative:
  -7);Some(Hello from Kettle!),None;Left(no scores provided),Right(5),Both(both scores provided,
  summing,7);1;99` — byte-identical to the shared `ARROW_EXPECTED_RUN_OUTPUT` constant the v1.2 Gradle
  `ArrowTransformAcceptanceTest` and Phase 27's `SbtPluginArrowValidationTest` also assert against (the SAME
  constant, never re-typed independently — `28-05-SUMMARY.md`'s own decisions confirm this).
- Verbatim outcome lines (evidence lines 793-794): **`MILL-03 real published Arrow via only KettleModule:
  PASS`** and **`MILL-03 executed output matches the v1.2 Gradle / SBT-04 precedent byte-for-byte: PASS`**.

**Evidence:** `evidence/28-05-mill03-arrow.txt`.

---

## 4. Frozen-engine boundary (EIGHT paths)

**Anchor commit: f8ab52b21d0af2b543da81424a406ff12e145812** (`f8ab52b`, "docs: comprehensive project
documentation (architecture, modules, usage, feature parity)") — the last commit before Phase 28's own history
begins.

**Anchor derivation (exact commands run):**
```
$ git log --oneline --all --reverse -- .planning/phases/28-mill-delivery/ | head -5
59ae78b docs(28): phase context -- Mill Delivery
921c348 docs(28): research phase domain
740e3e2 docs(28): add validation strategy
3278b40 docs(28): phase plans -- Mill Delivery (6 plans, 6 waves)
0ddc6d2 feat(28-01): harness -- bootstrap real Mill 1.0.6, publish REAL module, measure its own classpath
```
Phase 28's true first commit is `59ae78b` ("docs(28): phase context -- Mill Delivery"); its direct parent is
the resolved anchor commit f8ab52b21d0af2b543da81424a406ff12e145812:
```
$ git rev-parse 59ae78b^
f8ab52b21d0af2b543da81424a406ff12e145812
```

**Sanity check — `f8ab52b` predates every Phase 28 change (including this phase's own CONTEXT/RESEARCH/
VALIDATION-strategy docs) and does NOT predate Phase 27's close:**
```
$ git log --oneline -3 59ae78b
59ae78b docs(28): phase context -- Mill Delivery
f8ab52b docs: comprehensive project documentation (architecture, modules, usage, feature parity)
53e7a30 docs(27): close phase -- sbt delivery (SBT-01..04 Validated)
```
`f8ab52b`'s own direct parent is `53e7a30`, Phase 27's own closing commit — confirming `f8ab52b` is a
between-phases documentation commit that sits strictly after Phase 27's close and strictly before Phase 28's
first commit. No single-file-filter authoring-bug shape (the one `26-05`/`27-05` each disclosed and corrected
for their own anchors) applies here — filtering on the whole `.planning/phases/28-mill-delivery/` directory
was used from the start, matching this plan's own mandated instruction.

**The frozen-path COUNT is EIGHT — arithmetic shown, not assumed:** `27-GATE-EVIDENCE.md` §5 names exactly
SEVEN paths verbatim: `kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`,
`kettle-metadata-frontend/src/main`, `kettle-consumer/src/main`, `kettle-consumer-support/src/main`,
`kettle-gradle-plugin/src/main`. `kettle-sbt-plugin/src/main` was Phase 27's own new deliverable and was
therefore explicitly OUTSIDE Phase 27's own frozen set — but by Phase 28's start it is a pre-existing module
from a PRIOR phase, so it now JOINS the frozen set (the same rule that will make `kettle-mill-plugin/src/main`
frozen starting with Phase 29, and exactly why it is NOT frozen yet during Phase 28 — it is THIS phase's own
deliverable). **Seven (27-GATE-EVIDENCE.md's own list) plus one (`kettle-sbt-plugin/src/main`, newly frozen)
equals EIGHT.**

**Command run (exact):**
```
$ git diff --stat f8ab52b..HEAD -- \
    'kettle-model/src/main' 'kettle-mapper/src/main' 'kettle-tasty-emitter/src/main' \
    'kettle-metadata-frontend/src/main' 'kettle-consumer/src/main' \
    'kettle-consumer-support/src/main' 'kettle-gradle-plugin/src/main' 'kettle-sbt-plugin/src/main'
(completely empty)
```

Also run: `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
'kettle-tasty-emitter/src/main/*' 'kettle-metadata-frontend/src/main/*' 'kettle-consumer/src/main/*'
'kettle-consumer-support/src/main/*' 'kettle-gradle-plugin/src/main/*' 'kettle-sbt-plugin/src/main/*'` —
**empty**.

Also run: `grep -c 'kettle-mill-plugin' settings.gradle.kts` — **`0`**. `grep -c 'kettle-sbt-plugin'
settings.gradle.kts` — **`0`**.

**Explicit statements, as this plan requires:**

(a) **`kettle-mill-plugin/` is a NEW module this phase created and is therefore OUTSIDE the frozen set** —
mirrors Phase 27's own `kettle-sbt-plugin` reasoning exactly: it has no `src/main` history before Phase 28 to
be "frozen" against, since its own `src/main` IS Phase 28's entire deliverable.

(b) **`kettle-sbt-plugin/src/main` IS now part of the frozen set** — it predates Phase 28 (created and shipped
by Phase 27, closed 2026-09-08), and the `git diff --stat` command above confirms it is byte-unchanged since
Phase 28 began.

(c) **`settings.gradle.kts` is unchanged for BOTH new-module cases** — `grep -c 'kettle-mill-plugin'
settings.gradle.kts` = `0` AND `grep -c 'kettle-sbt-plugin' settings.gradle.kts` = `0`. Neither
`kettle-mill-plugin` nor `kettle-sbt-plugin` is added to the Gradle build's own `include(...)` list — both are
dogfooded, self-hosted modules built by their own respective tool (Mill / sbt), the established v1.3 pattern
(this repo's Gradle build has no Scala-compilation support at all).

**Phase gate:**

Run STRICTLY SEQUENTIALLY, one Gradle build at a time, never backgrounded concurrently with another:

1. `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*" --rerun` — **`BUILD SUCCESSFUL in
   36m 6s`**. All 28 spike-package tests green, including all 8 Mill test methods
   (`MillClasspathOverrideProbeTest`, `MillPluginArrowValidationTest`, `MillPluginCacheNoOpTest`,
   `MillPluginHostileNeighborTest` ×2, `MillPluginPurityTest` ×2, `MillPluginSubstitutionTest`) and every
   Phase 26/27 sbt-side test, in one pass, zero failures.
2. `./gradlew :kettle-gradle-plugin:test --rerun` (full module suite, forced fresh) — **`BUILD SUCCESSFUL in
   39m 15s`**. Test-report totals (`kettle-gradle-plugin/build/test-results/test/*.xml`): **26 test classes,
   57 tests, 0 failures, 0 errors.** Every class from `KettleGradlePluginFunctionalTest`/`KettleGradlePluginTest`
   /`ScalaConsumerDependencyTest`/`StdlibPassThroughTest` (pre-existing v1.2 delivery suite) through all of
   Phase 26/27/28's spike-package classes passed, including the full Mill suite a second time.

**Environmental-hygiene check (before and after the phase gate, per `27-GATE-EVIDENCE.md` §5's established
pattern):** `ps aux | grep -iE 'mill|sbt-launch'` was checked before, between, and after both runs. One
genuinely idle, non-progressing orphaned sbt 2.x thin-client server process (0% CPU, from
`SbtMajorVersionSplitProbeTest`, a pre-existing Phase 26 test unrelated to Phase 28's own code) was found
between the two runs and killed before starting the full-suite run, restoring free RAM from ~80MB to ~375MB —
the same recurring, already-documented environmental pattern (`27-GATE-EVIDENCE.md` §5, `28-04-SUMMARY.md`,
`28-05-SUMMARY.md`). No genuinely hung subprocess (the `ExternalLauncher.launch()` design gap documented in
`27-GATE-EVIDENCE.md` §5/§6 and recurring a fourth time during 28-05's own close) occurred during this gate
run — both sequential builds completed cleanly on their first attempt, no kill/retry was needed. One further
idle orphaned sbt 2.x server process (left by the full-suite run's own copy of
`SbtMajorVersionSplitProbeTest`) was found and killed after the full-suite run completed, restoring free RAM
to ~1.15GB — routine post-gate hygiene, not a defect.

**Evidence-file regeneration (carried-forward precedent, not a deviation):** both mandatory full-spike-suite
verification runs cosmetically regenerated 28 already-committed Phase 26/27/28 evidence files (fresh
temp-path/timestamp content, semantically identical measured outcomes, confirmed via `git diff` before
reverting) — reverted via `git checkout --` after each run, the same precedent every prior Phase 26/27/28 plan
(`26-04/26-05/27-01..05/28-01..05-SUMMARY.md`) already documented.

**Net result:** both phase-gate builds are green on their first real attempt, with zero test-logic failures
anywhere in the 57-test full suite and zero regression in any already-shipped delivery layer (Gradle, sbt, or
Mill).

---

## 5. Deviations, forced corrections and deferred items

**Auto-fixed deviations across 28-01..28-05 (12 total, all Rule 1 — bugs found via real compilation/
execution/publish against genuine Mill 1.0.6, never simulated; 0 Rule 3, 0 Rule 4 escalations):**

- **28-01 (4 deviations):** (1) `CoursierModule.repositories`'s real Mill 1.0.6 signature is
  `Task.Simple[Seq[String]]` (repository URL/coordinate strings), NOT `Seq[coursier.Repository]` as
  28-RESEARCH's skeleton assumed — both `build.mill` and `KettleModule.scala` corrected to append plain URL
  strings. (2) The root `` `package` `` module's default `artifactName` is empty (derived from empty
  `millModuleSegments`) — an explicit `def artifactName = "kettle-mill-plugin"` was required, mirroring
  `kettle-sbt-plugin/build.sbt`'s `name := "kettle-sbt-plugin"`; measured published coordinate
  `dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT`. (3) A KDoc-wording self-consistency fix so the plan's
  own literal `grep -rcE '(compileClasspath|runClasspath)'` acceptance check (must print `0`, no substitution
  logic yet) did not collide with prose describing what 28-02 would later substitute. (4) The generated
  consumer's own plain-Kotlin fixture coordinate (`kettle-dataenum-fixture`) contains the case-insensitive
  substring "kettle" — the same fixture-coordinate carve-out `SbtToolClasspathIsolationProbeTest`'s sister
  assertion already uses was applied to the Mill test's own "no other Kettle setting" check.
- **28-02 (6 deviations):** (1) `Jvm.callProcess`'s implicit `mill.api.TaskCtx` parameter cannot be summoned
  via its own default outside a `Task{...}` block (`Task.ctx()` is only lexically valid inside a `Task{...}`
  macro block; `KettleClasspathOverride.substitute` is a plain function called FROM one) — fixed by threading
  an explicit `ctx: mill.api.TaskCtx` parameter through `substitute`, supplied via a second parameter list
  (`)(using ctx)`); the real compiler's own signature-echo error also confirmed `ctx` cannot be a named
  argument. (2)/(3) Two KDoc-wording self-consistency fixes against this plan's own literal `grep` acceptance
  checks (mirroring 28-01's own precedent — one for `withClassLoader`/`ProcessBuilder`-style tokens, one for
  `asm`/`kotlin-metadata` denylist tokens appearing in prose). (4) `ConsumerMain`'s `classpathRoot` args must
  be filtered to paths that exist on disk — a real `probe.compileClasspath` run failed with
  `NoSuchFileException` on a `compile-resources` `PathRef` Mill never actually creates (the module has no
  resources); fixed with an `os.exists` filter on `substitute`'s `roots` — a genuine Mill-vs-sbt difference
  (sbt's classpath entries are always pre-created directories/jars), not a latent sbt bug. (5) `mill show`
  classpath entries are `PathRef` ref-strings (`ref:v0:<hash>:<path>` / `qref:v1:<hash>:<path>`), not bare
  filesystem paths — `MillPluginFixture.resolveClasspathPaths` strips the ref/hash prefix before any
  `File`/`ZipFile`-based content inspection. (6) A run-output assertion switched from an exact-line match to a
  substring match since Mill prefixes forked-process output lines with its own `[<taskId>] ` marker.
- **28-03 (0 deviations from a real running failure)** — one fixture correction caught by reading
  `28-02-SUMMARY.md`'s own decision log before writing the plan's own literal `build.mill` template (which
  used the same outdated `Task.Anon { coursier.maven.MavenRepository(...) }` shape 28-01/28-02 already measured
  fails to compile) — used the already-measured-working bare-expression form instead, before ever running the
  test in a broken state.
- **28-04 (2 deviations):** (1) The plan's own literal "run the same command a third time" cold-cache negative
  control did NOT force real re-derivation — Mill's own disk-based Task-level evaluator cache (persisted in
  `out/` across separate `--no-daemon` invocations of the SAME `projectDir`) considered the override Task
  already up-to-date since `KETTLE_CACHE_DIR` is a plain `sys.env` read invisible to Mill's own Task-input
  hashing; fixed by inserting a genuine `mill clean probe.runClasspath` invocation immediately before run 3 —
  this closes 28-RESEARCH Pitfall 6 with a real measured finding, not merely a workaround. (2) Run 1's own
  assertion incorrectly treated a legitimate within-run `Kettle: cache hit` line (from `runClasspath`
  transitively evaluating `compileClasspath` first in the same cold subprocess) as a failure — removed the
  incorrect assertion, kept the genuine cache-miss-line assertion.
- **28-05 (0 deviations in the plan's own task logic)** — all disruption was environmental (see below).

**Deferred items, carried forward verbatim (not gaps — explicitly out of MILL-01..03's scope per
28-CONTEXT.md's `<deferred>` section):**

- **Real Mill-plugin-registry / Maven Central publication of `kettle-mill-plugin` itself** — not required by
  any MILL-0x requirement; a distribution concern, not a delivery-correctness one. `kettle-mill-plugin` is
  currently only published to the local `build/kettle-test-repo` file-based repo used by every Phase 28 test
  (mirrors the same deferral Phase 27 recorded for `kettle-sbt-plugin`).
- **Mill's remote/persistent caching (1.2.0-RC1 territory)** — out of scope; MILL-02 only required correct
  LOCAL task-caching behavior (a second consecutive build is a no-op), not remote-cache correctness.
- **Metals/BSP-visible-derived-symbols behaviour** — tracked as `METALS-01` in `.planning/REQUIREMENTS.md`'s
  v2 section; explicitly out of scope this milestone, carried forward unchanged from Phase 27's own deferral.
- **`ExternalLauncher.launch()`'s missing-timeout-on-hung-child-stream bug** (first documented
  `27-GATE-EVIDENCE.md` §5/§6, recurred a FOURTH time this milestone during 28-05's own closing verification,
  this time blocking `SbtPluginArrowValidationTest` for ~9.4 hours) — Phase-26-owned test-harness code, not
  owned by Phase 28 either; deliberately left unfixed, out of MILL-01..03's scope. See §6 below for the full
  recurrence detail from this phase's own gate run.
- **`Kettle: skipped` lines for Arrow package-facade members** — did NOT recur under Mill (zero skipped lines,
  §3 above); the v1.2 Gradle / Phase 27 sbt precedent's own documented frozen-engine package-object
  overload-matching limitation simply never triggered here, since the shared `ARROW_CONSUMER_SOURCE` never
  touches the affected members.

---

## 6. Evidence index

| Evidence file | Cited in section(s) | Produced by |
|---|---|---|
| `28-01-plugin-own-classpath.txt` | §1 (supporting, cited by 28-01-SUMMARY as 28-RESEARCH Open Question 3 CONFIRMED) | `MillPluginPurityTest` (28-01) |
| `28-01-publish-path.txt` | §1 (background — publish-ladder measurement, Open Question 2 answered) | `MillPluginPurityTest` (28-01) |
| `28-01-header-import.txt` | §1 | `MillPluginPurityTest` (28-01) |
| `28-02-mill01-compileclasspath.txt` | §1, §2 (PathRef proof) | `MillPluginSubstitutionTest` (28-02) |
| `28-02-mill01-runclasspath.txt` | §1, §2 (PathRef proof) | `MillPluginSubstitutionTest` (28-02) |
| `28-02-mill01-run-output.txt` | §1 | `MillPluginSubstitutionTest` (28-02) |
| `28-03-mill01-hostile-neighbor.txt` | §1 | `MillPluginHostileNeighborTest` (28-03) |
| `28-04-mill02-cache-noop.txt` | §2 | `MillPluginCacheNoOpTest` (28-04) |
| `28-05-mill03-arrow.txt` | §3 | `MillPluginArrowValidationTest` (28-05) |

---

## Summary

- **MILL-01** — `MillPluginSubstitutionTest`: derived `.tasty`-carrying jar content-identified on BOTH
  `compileClasspath`/`runClasspath`, original plain jar absent from both, a real TASTY-only `compile`, and a
  real forked-JVM `run` printing `KETTLE-MILL-RUN=8`. `MillPluginHostileNeighborTest`: the phase's one
  genuinely open question (isolation across Mill's own persistent daemon) is CLOSED — measured architecturally
  identical to sbt's already-measured PASS, not a weaker or different guarantee. PASS (four verdict lines).
- **MILL-02** — `MillPluginCacheNoOpTest`: three sequential real `--no-daemon` Mill subprocess invocations
  (cold / warm-no-op / cache-deleted-plus-`mill clean`-re-derive), no-op proven by byte-identical mtime+SHA-256
  on the warm run, re-derivation proven by a fresh mtime with identical content after a forced `mill clean`.
  Every derived-entry `PathRef` is `.dest`-rooted, never a bare `os.Path`. Closed 28-RESEARCH Pitfall 6 with a
  measured finding (Mill's OWN Task-level cache, not just `DerivedJarCache`, drives the no-op) and 28-RESEARCH
  Open Question 4 (per-jar cache granularity: Rung 1, monolithic form retained). PASS.
- **MILL-03** — `MillPluginArrowValidationTest`: real published `io.arrow-kt:arrow-core-jvm:2.2.3` from Maven
  Central, zero Kettle in Arrow's own build, derived on BOTH targets, compiles Arrow's
  `Either`/`Option`/`Ior` exhaustive matching + variance + `swap()`, executes on a real forked JVM printing the
  exact v1.2 Gradle / Phase 27 sbt precedent's expected string byte-for-byte. PASS.
- **Frozen eight-path boundary** — `git diff --stat f8ab52b..HEAD` on all eight paths COMPLETELY EMPTY (see §4
  for the seven-plus-one arithmetic and the `git log`-derived anchor). `kettle-mill-plugin` confirmed absent
  from `settings.gradle.kts`'s `include(...)` list, as is `kettle-sbt-plugin`.
- **MILL-01, MILL-02, and MILL-03 are Validated by this evidence — see the `REQUIREMENTS.md` ticks Task 3 of
  this plan makes.**
