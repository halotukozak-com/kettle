# Domain Pitfalls

**Domain:** Build-tool-plugin delivery mechanisms for the headless `kettle-consumer` engine — sbt, Mill,
and/or scala-cli, as the v1.3 successors to v1.2's shipped Gradle `@CacheableTransform` mechanism.
**Researched:** 2026-09-06
**Scope note:** This file covers ONLY the *new* pitfalls of adding a second/third/fourth build-tool
delivery mechanism (classpath interception, out-of-process invocation, caching correctness, classloader
isolation, test-execution hazards). It does NOT re-derive Kettle's own extraction/mapping pitfalls — those
are unchanged and already covered by the shipped `kettle-metadata-frontend`/`kettle-mapper` code and
`PITFALLS.md`'s existing entries from earlier milestones.

## Critical Pitfalls

### Pitfall 1: sbt plugins are split across two incompatible Scala majors — 2.12 (sbt 1.x) vs 3.8.4 (sbt 2.x)
**What goes wrong:** A single sbt plugin artifact cannot serve both sbt 1.x and sbt 2.x consumers. sbt 1.x
plugins are compiled for **Scala 2.12** (matching sbt 1.x's own build-definition Scala version); sbt 2.0
(stable 2.0.4, shipped June/July 2026) rebuilt its build-definition and plugin layer on **Scala 3.8.4**
(minimum JDK 17). These are not just "two target versions" the way Gradle's KGP-version matrix is — they
are two different Scala major-version classloading worlds. A plugin author either publishes two separate
artifacts (sbt1-Scala-2.12 and sbt2-Scala-3.8.4 builds of the same plugin code) or uses the community
`sbt2-compat` bridging plugin, which "aids the migration process" but does not eliminate the underlying
cross-build requirement.
**Why it happens:** sbt's plugin classpath IS the build-definition classpath; it is only ever run on
whatever Scala major that sbt major itself uses. There is no Gradle-style "plugin can target any JVM
language regardless of the build script's own language" separation.
**Consequences:** Choosing "sbt" as a v1.3 target is really choosing between (a) building/maintaining two
plugin artifacts (materially more work than the single Gradle plugin was), (b) targets sbt 2.x only (a
much younger, less-adopted major as of 2026 — "60+ plugins ported" per community tracking, but adoption is
still ramping), or (c) targets sbt 1.x only (proven, ubiquitous, but permanently Scala-2.12-plugin-locked).
**Prevention:** Make this an explicit, locked ROADMAP-level scoping decision (which sbt major(s), and
whether one plugin module or two) BEFORE any implementation phase — do not discover the split mid-phase
the way a naive "just add sbt support" framing would. If both majors are in scope, budget it as two
delivery-mechanism phases, not one, mirroring the phase-per-tool structure this milestone likely needs
anyway.
**Detection:** Any attempt to `sbt +publish` a single plugin artifact against both an sbt-1.x and an
sbt-2.x test build will fail at plugin-resolution time with a Scala-binary-version mismatch, not a subtle
runtime error — this fails loud and early, which is good, but only if a phase's own acceptance test
actually exercises BOTH sbt majors (a single-sbt-version test would hide the gap entirely).

### Pitfall 2: Sharing a classloader with the host build (and other plugins/sbt's own libraries) leaks Kettle's own tool dependencies
**What goes wrong:** Unlike Gradle (where `compileOnly`/`detachedConfiguration` cleanly keeps a plugin's
runtime tool dependencies off the consumer's own buildscript classpath), sbt plugins documented behavior is
that "plugins seems to share ClassLoader ... with sbt" (sbt/sbt#4000) and that a build's **global** plugins
directory (`~/.sbt/1.0/plugins` or its 2.x equivalent) is loaded into a classloader that becomes the
**parent** of the project's own plugin classloader, with ordinary parent-first classloading — so a
conflicting version of ASM / `kotlin-metadata-jvm` / `tasty-core_3` supplied by ANY other globally- or
project-installed plugin wins silently over whatever the Kettle sbt plugin itself would have resolved.
Mill is materially better here (worker modules like `scalalib.worker` are "resolved separately from Maven
Central and kept in isolated classloaders," letting a single Mill build use multiple incompatible versions
of the same library) but the isolation still lives inside Mill's own long-running daemon process, not a
genuinely separate OS process.
**Why it happens:** This is exactly the "kettle's ASM/kotlin-metadata-jvm leaking into the user's own
classpath" problem the Gradle path solved by keeping `tasty-core`/`kotlin-metadata-jvm`/ASM off the
buildscript classpath entirely and shelling out via `ExecOperations` — sbt and Mill each have their own,
different, and by-default WEAKER isolation primitives than Gradle's `detachedConfiguration` +
`ExecOperations` pair.
**Consequences:** A silent, hard-to-reproduce classpath conflict (different ASM major, different
`kotlin-metadata-jvm` proto-shape) that only manifests on a developer machine with some unrelated plugin
installed — not on a clean CI box, making it look like "it worked in CI" while breaking for real users.
**Prevention:** Never place `kettle-consumer`'s own transitive dependencies (ASM, `kotlin-metadata-jvm`,
`tasty-core_3`, `kettle-mapper`/`kettle-tasty-emitter`) directly on the sbt plugin's or Mill module's own
`libraryDependencies`/`mvnDeps`. Mirror the Gradle precedent exactly, adapted per tool:
- **sbt:** resolve the `kettle-consumer` tool classpath into a **synthetic sub-project** via `extraProjects`
  (the documented eed3si9n pattern used for exactly this "isolate a CLI tool with its own, possibly
  conflicting, dependency graph" problem) and invoke it as a genuine **forked subprocess** (`sys.process`/
  `scala.sys.process.Process`, or sbt's own `Fork`/`ForkOptions`) — NOT via the community's own documented
  shortcut of invoking it in-process through the `run` task's sandboxed classloader (see Pitfall 10 for why
  that shortcut is unsafe here specifically).
- **Mill:** resolve the tool classpath via a dedicated **`Task.Worker`**-isolated worker module (mirroring
  Mill's own `scalalib.worker` idiom) OR, preferably for a first implementation, a genuine subprocess via
  Mill's bundled `os-lib` (`os.proc(...).call()`), for the same reason as sbt above.
- **scala-cli / coursier-level designs:** see Pitfall 4 — never let a custom coursier `Repository`
  implementation itself load Kettle's tool jars into the SAME classloader coursier/the host tool runs in;
  a custom `Repository` should shell out too, or (better) not be the substitution point at all.
**Detection:** A test that intentionally installs a conflicting-version ASM/`kotlin-metadata-jvm` jar as an
sbt global plugin dependency (or a second Mill worker module) and confirms the Kettle mechanism is
unaffected — a "hostile neighboring plugin" test, analogous in spirit to Gradle's own dependency-
verification regression test from Phase 23.

### Pitfall 3: Substituting via a custom coursier `Repository` fights coursier's own checksum verification and caching
**What goes wrong:** sbt, Mill, and scala-cli all delegate dependency resolution to **coursier**. The
naive-looking integration point — write a custom `coursier.Repository` that intercepts the request for a
Kotlin coordinate and returns Kettle's derived jar bytes instead of the real one — collides with coursier's
own checksum verification: coursier validates a fetched artifact's SHA-1/MD5 against the checksum published
alongside the ORIGINAL artifact, so a substituted jar with different bytes fails verification (a hard
error, or in some configurations a checksum mismatch gets written into the on-disk cache and **persists
across subsequent runs even after fixing the repository configuration** — documented, e.g.
coursier/coursier#1692, #319, #2377). Coursier is also documented to "eagerly cache the first POM it finds
for a given coordinate, regardless of which repositories are configured on subsequent runs" — so
introducing a new custom repository into an already-warm machine may silently do nothing.
**Why it happens:** This is the sbt/Mill/scala-cli-ecosystem analogue of v1.2's own measured lesson ("the
naive reading of the artifact-transform docs doesn't actually select the transform") — here the naive
reading is "hook the resolver," when the resolver's own verification/caching machinery is designed to
reject exactly this kind of substitution.
**Consequences:** Either a hard, confusing checksum-mismatch build failure, or a WORSE outcome — a silent
no-op where the original (un-derived) jar is used because a warm cache already resolved and pinned it
before the Kettle repository was ever added.
**Prevention:** Do the substitution **after** coursier's own resolution+verification completes, by
post-processing the resolved classpath/report — exactly analogous to how the Gradle path substitutes at
the artifact-transform layer (which also runs strictly after the underlying dependency has been resolved
and verified, per v1.2's own measured Pitfall 5 finding). Concretely: sbt's `update`/`UpdateReport` (post-
process via `Compile / dependencyClasspath` or a custom task built with `Classpaths.managedJars`), Mill's
own classpath-producing tasks (override the module's `compileClasspath`/`unmanagedClasspath`-equivalent
task to rewrite entries after `resolvedIvyDeps`/`resolutionCustomizer` has already run), or scala-cli's own
resolved-classpath output (see Pitfall 6 — scala-cli has no task-override point at all, which is a distinct,
more severe problem).
**Detection:** A test that resolves the SAME dependency twice on a warm coursier cache — once before the
Kettle mechanism is wired in, once after — confirming the second resolution still substitutes correctly
(catches the "eager POM/checksum caching masks a newly-added repository" failure mode); a test with
deliberately mismatched bytes fed through the naive custom-`Repository` approach, confirming it fails
loudly rather than silently, if that approach is attempted at all.

### Pitfall 4: scala-cli has no plugin/extension mechanism — this is an architectural finding, not an implementation gap to "just build around"
**What goes wrong:** scala-cli is explicitly designed with "no complicated mechanisms, tasks, plugins or
extensions: just a single-module" philosophy. There is no `TransformAction` equivalent, no `AutoPlugin`
equivalent, no `Task.Worker`/module-override equivalent. The only genuine integration surfaces are: (a) a
custom coursier repository/resolver passed via `--repository`/`//> using repositories` (subject to Pitfall
3's checksum/caching hazards, and scala-cli's own repository directive is for *locating* artifacts, not
rewriting their bytes), (b) an external wrapper script that runs `kettle-consumer` BEFORE invoking
`scala-cli` at all (not a scala-cli-native mechanism — effectively opting out of "scala-cli support" as an
integrated feature and instead shipping a CLI recipe/README), or (c) scala-cli's Build Server Protocol
(BSP) surface, which is a much heavier integration (implementing/wrapping a build server) than anything
Gradle/sbt/Mill required.
**Why it happens:** Different design philosophy — scala-cli intentionally minimizes its own extension
surface in favor of being a thin, predictable wrapper over `scalac`/coursier/Bloop.
**Consequences:** A roadmap that budgets "one delivery-mechanism phase" per tool uniformly will
under-budget scala-cli specifically, or worse, discover the missing extension point mid-phase after
committing to a "same shape as sbt/Mill" design.
**Prevention:** Treat "does scala-cli even support this integration shape" as its own locked, up-front
scoping/spike question — resolved BEFORE phase planning, not during it (mirroring v1.2's own Phase 19
foundation-blocker spike for the consumer-side path itself). If scala-cli is kept in scope, budget it as
either a thin wrapper-script deliverable (much smaller than sbt/Mill) or via the coursier-repository route
with Pitfall 3's caveats fully accounted for — not as a fourth build-tool "artifact transform" analogue,
because no such primitive exists there.
**Detection:** N/A (this is a scoping decision, not a bug) — the "detection" is simply reading scala-cli's
own documented design statement before committing scope, which this research pass already did.

## Moderate Pitfalls

### Pitfall 5: Zinc's classpath-entry staleness check can produce a false-negative recompile on an in-place jar overwrite
**What goes wrong:** sbt's incremental compiler (Zinc) tracks each classpath entry's contribution to a
compilation's API surface. If a regenerated derived jar is written to the SAME file path as the previous
one (an in-place overwrite, differing only in content), some Zinc/analysis-store configurations have
historically been inconsistent about whether a same-path, different-content classpath entry reliably
triggers downstream recompilation, versus Gradle's own artifact-transform cache, which is
inherently content-hash-keyed by output filename/attribute rather than a stable path.
**Why it happens:** Zinc's own external-classpath change detection is not guaranteed to be as strictly
content-hash-driven as Gradle's transform-output naming scheme.
**Prevention:** Never overwrite a derived jar in place at a stable path across regenerations — name every
derived jar's output path with the input jar's own content hash (plus Kettle version, plus Scala version)
baked into the filename, exactly mirroring what Gradle's transform-output cache does automatically and
what DELIVER-02 already required. This removes the ambiguity regardless of Zinc's own staleness heuristics,
at zero extra cost (the hash is already being computed for the cache key).
**Detection:** A test that regenerates a derived jar with different content at the SAME path and confirms
(or refutes) that a dependent Scala file recompiles — run this once per sbt version in scope before relying
on path-stability assumptions anywhere in the design.

### Pitfall 6: Mill's conservative code-change invalidation over-invalidates a poorly-isolated integration module
**What goes wrong:** Mill's own documented invalidation model "invalidates each task when any method it
calls (transitively) is changed" — described by Mill's own docs as "approximate and conservative." If the
Kettle Mill integration code (the module/task that resolves the tool classpath and shells out to
`ConsumerMain`) is defined inline inside a large, frequently-edited `build.mill`/shared module, routine,
unrelated edits elsewhere in that same file/module can invalidate and re-run the Kettle derivation task far
more often than the underlying dependency actually changed.
**Why it happens:** Mill's invalidation granularity is per-task-definition-code, not purely
per-input-value, and its own docs are explicit that this conservatism is a known, accepted tradeoff.
**Prevention:** Keep the Kettle Mill module's own source small, in its own file/object, imported by
reference rather than inlined into a large shared `build.mill` — the same "small, stable, rarely-touched"
discipline that minimizes accidental invalidation cascades in any Mill build.
**Detection:** Mill's own `mill-invalidation-tree.json` (documented as showing "why a task ... was actually
run rather than being cached") is the built-in diagnostic — check it after an unrelated `build.mill` edit
to confirm the Kettle derivation task's cache entry survived.

### Pitfall 7: A Mill task's real output must be returned as a `PathRef`, or remote/persistent caching silently drops it
**What goes wrong:** Mill's own docs state plainly that "incidental files written to `Task.dest` by a task
returning a plain value are not portable through the remote cache even if the task's value itself is served
from cache." If the Kettle derivation task writes its output derived jar into `Task.dest` but returns some
other summary/status value rather than a `PathRef` pointing at that jar, a cache hit (local persistent or
remote) can report success while the actual jar file never materializes for downstream tasks.
**Why it happens:** Mill's caching layer only guarantees portability for values explicitly wrapped in
`PathRef` (or nested inside a returned data structure containing one) — plain side-effecting file writes are
invisible to it.
**Prevention:** The derivation task's return type must include (or simply BE) a `PathRef` to the derived
jar, never just a boolean/log-string summary — this is Mill's own equivalent of Gradle's implicit contract
that a `TransformAction` must call `outputs.file(...)` for its real output to be tracked at all.
**Detection:** A test that populates the remote/persistent cache from one run, clears `out/`, and confirms
the derived jar file itself (not just a "success" marker) is present after a cache-served re-run.

### Pitfall 8: Repeated-resolution / warm-cache masking of a newly-added coursier-based mechanism
**What goes wrong:** Because coursier's own cache is keyed by coordinate and shared across a developer
machine's sbt, Mill, AND scala-cli invocations (all three point at the same `~/.cache/coursier` by default
on a given machine), a Kettle mechanism validated only on a CLEAN/cold cache can appear to work in CI (fresh
container) while silently doing nothing on an already-warm developer machine that had previously resolved
the same coordinate through the ordinary (un-substituted) path.
**Why it happens:** Coursier resolves-then-caches per coordinate; re-adding or reconfiguring resolution
behavior for an already-cached coordinate does not automatically force re-resolution.
**Prevention:** Every phase's own test suite must exercise BOTH a cold coursier cache (fresh `COURSIER_CACHE`
directory) and an already-warm one that resolved the SAME coordinate before the Kettle mechanism was
introduced — mirroring the Gradle phase's own "isolated Gradle user home" lesson, generalized here to
coursier's cache being the shared substrate across all three remaining target tools.
**Detection:** Run the acceptance test twice: once with `COURSIER_CACHE` pointed at an empty temp dir, once
with it pointed at a temp dir pre-warmed by resolving the same coordinate WITHOUT the Kettle mechanism
first.

### Pitfall 9: In-process invocation via sbt's `run`-task classloader-sandbox trick is not process isolation — `sys.exit` kills the whole sbt session
**What goes wrong:** The documented sbt-community workaround for running a CLI tool with its own,
potentially conflicting dependency graph from inside a plugin is "define a command-line app, execute it via
`run`" — because sbt's `run` task uses a sandboxed classloader rather than forking a real subprocess. This
is explicitly flagged (by the same source documenting the pattern) as risky: "CLI programs frequently call
`sys.exit(1)`, which terminates the sbt server if running in-process." `ConsumerMain` (or any transitive
code path it calls) calling `sys.exit` under this invocation style would kill the entire sbt build/session,
not just the derivation step.
**Why it happens:** The classloader-sandbox trick isolates DEPENDENCIES, not the JVM PROCESS lifecycle —
`System.exit` calls affect the one shared JVM regardless of which classloader initiated them.
**Prevention:** Always invoke `kettle-consumer`'s `ConsumerMain` via a genuine forked subprocess from the
sbt plugin (matching the Gradle `ExecOperations`/`javaexec` precedent exactly), never via the in-process
`run`-task trick — the latency cost of a JVM fork is the same tradeoff Gradle's own research already
accepted and validated. If in-process invocation is ever reconsidered purely for speed, it requires first
auditing every `kettle-consumer` code path to guarantee it never calls `sys.exit`/`Runtime.exit`, only
throws or returns — a much larger and more fragile guarantee to maintain than "always fork."
**Detection:** A test that forces `ConsumerMain` down an error path proven (by code inspection) to reach a
`sys.exit`-equivalent, run through whichever invocation mechanism is chosen, confirming the HOST sbt
session survives the failure.

## Minor Pitfalls

### Pitfall 10: sbt's global plugins directory can silently override a project-local Kettle plugin's own dependency resolution
**What goes wrong:** sbt loads `~/.sbt/<version>/plugins` (or the 2.x equivalent) into a classloader that
becomes the PARENT of each project's own plugin classloader, with ordinary parent-first classloading — an
unrelated global plugin on a developer's machine that itself depends on a different ASM/
`kotlin-metadata-jvm` version can silently win over the project-local Kettle plugin's own resolved version,
with no error message.
**Prevention:** Include a "hostile global plugin present" scenario in the sbt delivery-mechanism phase's
own test suite at least once — do not rely purely on a clean CI machine's empty global-plugins directory
to represent real developer environments.

### Pitfall 11: Copy-pasting cache/isolation env-var names across tools without translating them
**What goes wrong:** A test harness adapted from the Gradle phase's own `GradleRunner.withTestKitDir`
isolation pattern is easy to port to sbt/Mill/scala-cli with the WRONG variable name (e.g. assuming a
single `--cache-dir`-style flag exists uniformly) — the actual isolation knobs differ per tool: sbt uses
`sbt.global.base`/`sbt.ivy.home`/`sbt.boot.directory` system properties (or `COURSIER_CACHE` when sbt is
coursier-backed); Mill uses its own `out/`-directory-per-invocation working-copy convention plus a
long-lived per-project daemon that must not be shared across concurrent test runs against the same
checkout; scala-cli honors the plain `COURSIER_CACHE` env var (shared with the other two) plus its own
Bloop-daemon lifecycle.
**Prevention:** Write down the exact isolation mechanism per tool once (a short reference table in the
phase's own CONTEXT/RESEARCH doc), rather than assuming one tool's idiom transfers unchanged to the next.

## Phase-Specific Warnings

| Phase Topic | Likely Pitfall | Mitigation |
|-------------|-----------------|------------|
| Locked scope decision: which tool(s), which sbt major(s) | Pitfall 1 (sbt 1.x/2.x Scala-major split), Pitfall 4 (scala-cli has no extension point) | Resolve as an explicit up-front spike/scoping question before any implementation phase, same discipline as v1.2's Phase 19 foundation-blocker spike |
| sbt delivery-mechanism phase | Pitfall 2 (classloader leak via shared/parent-first plugin classloading), Pitfall 9 (`run`-task sandbox is not process isolation) | `extraProjects`-isolated tool classpath + genuine subprocess fork for `ConsumerMain`, never the in-process `run` trick |
| Mill delivery-mechanism phase | Pitfall 2 (Worker classloader still shares Mill's long-lived daemon), Pitfall 6 (over-invalidation), Pitfall 7 (`PathRef` output contract) | Prefer a genuine subprocess (`os.proc`) over a persistent `Task.Worker` for a first implementation; isolate the integration module's own source; ensure the derivation task returns a `PathRef` |
| scala-cli delivery-mechanism phase (if kept in scope) | Pitfall 4 (no plugin mechanism), Pitfall 3 (coursier checksum/caching if a custom-repository route is chosen) | Scope as either a thin external wrapper or a coursier-repository design that substitutes strictly post-verification; budget separately from sbt/Mill, not as a peer-sized phase by default |
| Cross-tool caching-key design phase | Pitfall 5 (Zinc staleness on in-place overwrite), Pitfall 8 (warm coursier cache masking) | Content-hash-suffixed derived-jar filenames always; every caching test run against both a cold and a pre-warmed coursier cache |
| Cross-tool test-harness / concurrency-safety phase | Pitfall 11 (wrong isolation env var per tool), sbt's documented `~/.ivy2/.sbt.ivy.lock` global-lock hazard, Mill's per-project daemon, scala-cli's Bloop-daemon `LockError$ZombieFound` hazard | Isolated cache/home directories per test run, tool-specific; strictly sequential test execution against a shared checkout, extending the existing "never run two full Gradle builds concurrently" project discipline to all three new tools |

## Sources

### Primary / official (HIGH-MEDIUM confidence)
- https://eed3si9n.com/sbt-2.0.0 and https://www.scala-lang.org/blog/2026/06/29/sbt2.html — sbt 2.0
  (stable 2.0.4, June/July 2026) requires JDK 17 minimum and Scala 3.8.4 for build definitions/plugins; a
  Bazel-compatible local/remote action-cache system; `sbt2-compat` plugin for cross-building sbt 1.x/2.x
  plugin artifacts. MEDIUM confidence on caching-system internals (pages did not expose deep technical
  detail on content-addressing specifics).
- https://eed3si9n.com/sbt-plugin-classpath-isolation/ — the `extraProjects`/synthetic-subproject pattern
  for isolating a CLI tool's own conflicting dependency graph from an sbt plugin's classpath; the
  documented `run`-task-as-sandboxed-classloader trick and its `sys.exit` caveat. HIGH confidence (directly
  describes the exact problem shape this milestone faces).
- https://github.com/sbt/sbt/issues/4000 ("SBT plugins seems to share ClassLoader ... with SBT") and
  https://github.com/sbt/sbt/issues/1347 ("Global plugins class loader should not be parent of project
  classloader") — MEDIUM confidence, real documented sbt classloading behavior, not independently
  re-verified against current sbt 2.x internals in this pass.
- https://github.com/sbt/sbt/issues/6437 and community sbt-Jenkins mailing-list thread — `~/.ivy2/
  .sbt.ivy.lock` global lock contention across concurrent sbt processes. MEDIUM-HIGH confidence (multiple
  independent reports of the same lock-file mechanism).
- https://mill-build.org/mill/depth/caching.html, https://mill-build.org/mill/extending/running-jvm-code.html,
  https://mill-build.org/mill/fundamentals/out-dir.html, https://mill-build.org/mill/depth/design-principles.html,
  https://mill-build.org/blog/13-mill-build-tool-v1-0-0.html — Mill's `Task.Worker` isolated-classloader
  pattern (`scalalib.worker` precedent), conservative code-change invalidation, `PathRef`-only remote-cache
  portability, Mill 1.0's own subprocess/classloader isolation of its internal dependencies from the
  build's own classpath. HIGH confidence (official docs, directly on-topic).
- https://mill-build.org/mill/extending/thirdparty-plugins.html and Mill discussion #1276 —
  `resolutionCustomizer`/`repositoriesTask` as the coursier-resolution customization points. MEDIUM
  confidence (docs page + community discussion, not independently re-verified by a live Mill build in this
  pass).
- https://scala-cli.virtuslab.org/docs/guides/power/repositories/ and scala-cli's own stated design
  philosophy ("no complicated mechanisms, tasks, plugins or extensions") — HIGH confidence for the
  no-plugin-mechanism finding (directly sourced from the tool's own documentation/positioning).
- https://github.com/VirtusLab/scala-cli/issues/2899 — Bloop `LockError$ZombieFound` under an inconsistent
  coursier cache state. MEDIUM confidence (single GitHub issue, real but not independently reproduced here).
- https://get-coursier.io/docs/cache, https://github.com/coursier/coursier/issues/1692,
  https://github.com/coursier/coursier/issues/319, https://github.com/coursier/coursier/issues/2377 —
  coursier checksum-verification failures and eager POM/coordinate caching masking newly-configured
  repositories. MEDIUM confidence (multiple independent GitHub issues describing the same class of
  behavior, not independently re-verified by a live coursier resolution in this pass).
- `.planning/milestones/v1.2-phases/23-gradle-artifact-transform-delivery-caching/23-RESEARCH.md` and
  `24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-RESEARCH.md` — the shipped Gradle precedent every
  pitfall above is measured against (same-value-transform-never-fires lesson generalized to coursier custom
  repositories; `ExecOperations`/`detachedConfiguration` isolation generalized to sbt/Mill; the concurrent-
  Gradle-build hazard generalized to sbt/coursier/Bloop's own equivalent lock/daemon mechanisms). HIGH
  confidence (this project's own prior, measured research).

### Confidence breakdown
- Critical pitfalls 1-4: MEDIUM-HIGH. Pitfall 1 (sbt Scala-major split) and 4 (scala-cli's no-plugin design)
  are HIGH confidence, sourced from official/current (2026) announcements and the tool's own stated
  philosophy. Pitfalls 2 and 3 are MEDIUM — real, multiply-documented mechanisms, but this research pass
  did not run a live measured sbt/Mill/coursier build the way v1.2's own Phase 23/24 research measured
  Gradle directly; treat as flagged-for-validation by an actual spike once a specific tool/phase is planned.
- Moderate/minor pitfalls 5-11: MEDIUM. Each is grounded in official docs or multiple independent community
  reports, but none were independently re-measured against a live build in this research pass — the same
  "measured, not assumed" bar v1.2's own research held itself to should be applied at the first sbt/Mill/
  scala-cli implementation phase, via a dedicated spike phase mirroring v1.2's Phase 19/23.

**Research date:** 2026-09-06
**Valid until:** Re-verify before any v1.3 delivery-mechanism phase begins implementation — sbt 2.x is a
very recently stabilized major (2.0.4, July 2026) and its own plugin/caching ecosystem is still actively
maturing; Mill and coursier release cadence is also fast enough that a 30-60 day re-check is warranted
before locking a specific version pin.
