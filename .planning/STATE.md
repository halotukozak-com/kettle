---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: v1.3 (Build-Tool Delivery Beyond Gradle) SHIPPED 2026-09-09. Milestone audit PASSED
  (`.planning/v1.3-MILESTONE-AUDIT.md`, archived to `.planning/milestones/v1.3-MILESTONE-AUDIT.md`), archived
  to `.planning/milestones/v1.3-ROADMAP.md`/`v1.3-REQUIREMENTS.md`, git-tagged `v1.3`. v1.4 not yet scoped —
  run `/gsd:new-milestone` next.
stopped_at: Completed v1.3 milestone-ship workflow (audit + complete-milestone) — v1.3 archived and tagged.
last_updated: "2026-09-09T15:20:00.000Z"
last_activity: "2026-09-09 — ran the full milestone-ship workflow for v1.3: /gsd:audit-milestone (PASSED,
  13/13 requirements, 5/5 phases, 5/5 integration checks, 2/2 E2E flows, zero critical gaps — full report
  `.planning/v1.3-MILESTONE-AUDIT.md`) then /gsd:complete-milestone v1.3 (archived ROADMAP.md/REQUIREMENTS.md/
  MILESTONE-AUDIT.md to .planning/milestones/, collapsed v1.3's phase detail into ROADMAP.md's <details>
  block matching v1.0-v1.2, deleted the working REQUIREMENTS.md, ran a full PROJECT.md evolution review
  (Validated all 13 v1.3 requirements, added the v1.3 <details> summary, wrote the v1.4-planning starting
  brief covering the 5 real engine gaps found via examples/consumer-showcase/ plus SCALACLI-02/METALS-01/
  DOCTOR-01, added 6 v1.3 Key Decisions rows), git-tagged v1.3. NOTE: `gsd-tools milestone complete` itself
  corrupted this file's frontmatter (truncated status/stopped_at/last_activity mid-sentence, reverted
  completed_phases/completed_plans to 4/21) -- the same confirmed corruption class as `phase complete`/
  `state advance-plan`/`roadmap update-plan-progress`; hand-corrected here rather than trusted."
progress:
  total_phases: 0
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
  percent: 0
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-09-09 — v1.3 shipped; v1.4 not yet scoped).

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, no Java-interop fallback needed. **v1.3 extended** the "one plugin/config line,
no manual step" delivery experience v1.2 proved on Gradle to sbt and Mill, and gave scala-cli an honest,
documented answer — reusing the unchanged, already-shipped `kettle-consumer` headless CLI contract
(`ConsumerMain <plainJar> <outJar> [classpathRoot...]`) as a frozen boundary. Kotlin-fidelity coverage itself
was NOT re-validated that milestone; only delivery correctness was.

**Current focus:** v1.4 (Engine Hardening) scoped 2026-09-09, user-confirmed direction ("naprawa błędów" —
fix the bugs): five real Kettle engine gaps found via `examples/consumer-showcase/` during v1.3 (`data
object` derivation crash, kotlinx-datetime multi-file-class merge, `ByteArray` overload-poisoning, wrongly-
abstract TASTY flags, a corrupted derived classfile), all already root-caused to file/line or exact measured
behavior. Frozen-engine boundary (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
`kettle-metadata-frontend` `src/main`) deliberately LIFTS this milestone — the first time since v1.2 Phase
22 — since that's exactly where every one of these bugs lives. `SCALACLI-02`/`METALS-01`/`DOCTOR-01`/
plugin-publishing remain deferred, not part of v1.4.

## Current Position

Phase: none yet — REQUIREMENTS.md being written, ROADMAP.md next
Plan: none — awaiting roadmap creation
Status (historical, Phase 29 close): Phase 29 (scala-cli — Honest Answer) CLOSED. 29-03 wrote `29-GATE-EVIDENCE.md` (three
`## Verdict: PASS` sections citing every 29-01/29-02 evidence file and `docs/USAGE.md` verbatim), derived the
frozen-boundary anchor `32e14d0` via `git log` filtered on the whole `.planning/phases/29-scala-cli-honest-answer/`
directory (matches the plan's own planning-time cross-check exactly; sanity-checked: Phase 28's own close
commit `0463b15` is its ancestor), confirmed the frozen NINE-path boundary
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer`/
`kettle-consumer-support`/`kettle-gradle-plugin`'s `src/main`, `kettle-sbt-plugin/src/main`, plus
`kettle-mill-plugin/src/main` now newly frozen since it predates Phase 29) byte-unchanged
(`git diff --stat 32e14d0..HEAD` on all nine paths: completely empty), ran the phase gate STRICTLY
SEQUENTIALLY (spike/delivery set `BUILD SUCCESSFUL in 35m 15s` -- 18 classes / 29 tests / 0/0, full suite
`BUILD SUCCESSFUL in 40m 41s` -- 28 classes / 59 tests / 0 failures / 0 errors, both green with no hang), and
ticked **SCALACLI-01 Validated** -- the ONLY requirement ID Phase 29 ticks. **v1.3's requirement coverage is
now 13/13 Validated, 0 Pending** -- all five phases closed.
Last activity: 2026-09-09 — executed 29-03-PLAN.md (3 tasks, 3 commits: `3d22bb5` wrote
`29-GATE-EVIDENCE.md`, `c8ef2d4` ran the phase gate + filled in section 4's measured results, plus this
bookkeeping commit ticking SCALACLI-01). One deviation in the plan's own task logic (Rule 3 — blocking): the
plan's literal Task 2 gate-run-1 command (no `--rerun`) returned a cached `BUILD SUCCESSFUL in 2s` UP-TO-DATE
no-op with zero fresh evidence (Gradle's task cache considered it already satisfied by 29-02's own earlier
full-spike run) -- fixed by appending `--rerun`, the same flag the plan's own run-2 command already mandated;
the re-run then produced real counts (`BUILD SUCCESSFUL in 35m 15s`, 18 classes / 29 tests). No anchor or
plan-count correction was needed this close -- the real Phase 29 plan count (3, 29-01..29-03) and the real
cumulative v1.3 plan total (22 = 3+5+5+6+3) both matched the plan's own literals exactly, unlike 26-05/27-05/
28-06's own disclosed corrections. Verified before ticking: `git log --oneline -- .planning/REQUIREMENTS.md`
shows no commit since Phase 28's close (`4dfeddb`) touched it, and both earlier plans (29-01/29-02) carry
`requirements: []`. One orphaned idle bloop (scala-cli compile-server) daemon killed before the gate (a
leftover from 29-01/29-02's own scala-cli runs); two orphaned idle sbt 2.x thin-client server processes
(`SbtMajorVersionSplitProbeTest` leftovers) killed after, the same recurring pattern every prior Phase
26/27/28 gate documented -- no genuine `ExternalLauncher.launch()` hang occurred this run. 28
cosmetically-regenerated Phase 26/27/28 evidence files reverted via `git checkout`, same precedent as every
prior wave; Phase 29's OWN five evidence files were ALSO cosmetically regenerated by both gate runs but were
KEPT (not reverted) per this plan's own explicit instruction, diffed line-by-line and confirmed every measured
value (`sbt.version=2.0.1`, `.mill-version` `1.1.7`, the derived-jar hash `f73cae8f…`, both `RUN` markers, the
negative control's exact compiler-error text) stable across the regeneration. Zero production code, test
code, or documentation changed -- this plan is gate-document and bookkeeping only. v1.3's milestone is
deliberately NOT declared SHIPPED here -- audit, archive, git tag is the ship-milestone workflow's job, not
this phase's. ROADMAP.md/STATE.md/REQUIREMENTS.md hand-edited and hand-verified line by line; no `gsd-tools`
state-mutating command used.

Progress: v1.3 SHIPPED 2026-09-09 (5/5 phases, 22 plans, 13/13 requirements Validated). v1.4 not yet scoped —
progress bar resets on `/gsd:new-milestone`.

### Milestone v1.3 shipped (2026-09-09)

- **`/gsd:audit-milestone` PASSED** (`.planning/v1.3-MILESTONE-AUDIT.md`): 13/13 requirements satisfied
  (3-source cross-reference: REQUIREMENTS.md traceability + each phase's gate-evidence/verdict doc), 5/5
  phases verified, 5/5 cross-phase integration checks (real grep/read evidence via `gsd-integration-checker`
  — `kettle-sbt-plugin`/`kettle-mill-plugin` genuinely import `kettle-consumer-support`, zero duplicate
  classifier/cache logic, zero TODOs/stubs in the nine frozen `src/main` paths, every gate-evidence citation
  verified present on disk), 2/2 E2E flows complete (scala-cli→sbt, scala-cli→Mill), zero orphaned
  requirements, zero blockers. Disclosed non-blocking tech debt: missing `27-05-SUMMARY.md` (bookkeeping-only,
  phase's real evidence unaffected), the recurring `ExternalLauncher.launch()` hang (Phase-26-owned, deferred),
  `kettle-sbt-plugin`/`kettle-mill-plugin` not yet published anywhere public, and the 5
  `examples/consumer-showcase/`-discovered engine gaps (out of v1.3's own frozen-boundary scope).
- **`/gsd:complete-milestone v1.3` executed**: archived `.planning/ROADMAP.md`→
  `milestones/v1.3-ROADMAP.md`, `.planning/REQUIREMENTS.md`→`milestones/v1.3-REQUIREMENTS.md`, the audit→
  `milestones/v1.3-MILESTONE-AUDIT.md`; collapsed v1.3's phase-detail section in `ROADMAP.md` into a
  `<details>` block matching v1.0/v1.1/v1.2's own pattern, flipped the Milestones list entry to
  ✅ SHIPPED 2026-09-09, compressed the ~100-line per-plan narrative paragraph to match v1.2's summary
  density; deleted the working `.planning/REQUIREMENTS.md` (fresh one arrives with the next
  `/gsd:new-milestone`); rewrote `.planning/MILESTONES.md`'s v1.3 entry with real stats (5 phases, 22 plans,
  56 tasks, 163 files/+62,428/-223 lines/102 commits) and 6 real key accomplishments (the CLI tool's own
  auto-generated entry had 0 accomplishments and a wrong task count, corrected by hand); ran a full
  `PROJECT.md` evolution review (all 13 v1.3 requirements moved to Validated, a new `<details>` "Previous
  milestone: v1.3" summary added matching v1.1/v1.2's pattern, the "Build-tool plugins beyond Gradle" Out-of-
  Scope bullet updated since it's now shipped, 6 new v1.3 Key Decisions rows added, a `## Current Milestone:
  Planning v1.4` starting brief written covering the 5 real engine gaps from `examples/consumer-showcase/`
  plus carried-forward `SCALACLI-02`/`METALS-01`/`DOCTOR-01`).
- **`gsd-tools milestone complete` corrupted this file's own frontmatter** the same way `phase complete`/
  `state advance-plan`/`roadmap update-plan-progress` are already confirmed to (truncated
  `status`/`stopped_at`/`last_activity` mid-sentence, silently reverted `completed_phases`/`completed_plans`
  from 5/22 back to 4/21) — caught immediately via `git diff`, hand-corrected rather than trusted. Everything
  else the CLI touched (the three archive files, the MILESTONES.md skeleton entry) was structurally correct
  and only needed content filled in, not repair.
- Git-tagged `v1.3` locally (message includes the shipped-summary one-liner); **NOT pushed** to any remote —
  standing security constraint, push only on explicit user request.
- Next step: `/gsd:new-milestone` to scope v1.4 — will run autonomously per the standing autonomy grant
  (full milestone lifecycle, no pause at phase/milestone boundaries) unless it surfaces a genuine
  architectural fork, a destructive action, or a finding contradicting a locked decision.

### Phase 29 close (29-03, 2026-09-09)

- **`29-GATE-EVIDENCE.md` written** (`.planning/phases/29-scala-cli-honest-answer/29-GATE-EVIDENCE.md`, 6
  sections) — every claim quotes a real committed file under `evidence/` or a real line of `docs/USAGE.md`,
  never a SUMMARY's paraphrase.
- **SC1 (documentation states the honest answer with the architectural reason) — PASS.** `docs/USAGE.md`'s
  scala-cli section states "no post-resolution extension point of any kind" and "Kettle will not ship a
  scala-cli plugin" verbatim, attributed to Phase 26 scope-lock research; the prior "not a validated recipe"
  caveat is gone (`grep -c` → 0); `docs/FEATURE_PARITY.md`'s delivery table agrees (scala-cli row → Shipped,
  validated).
- **SC2 (concrete, copy-pasteable redirect) — PASS.** Both `scala-cli export --sbt` and
  `scala-cli export --mill` recipes given verbatim with their exact edits; every documented version literal
  (`sbt.version=1.10.7`, `.mill-version` → `1.0.6-jvm`) is the value this phase's own tests applied, and every
  documented pitfall (`sbt.version=2.0.1`, `.mill-version` `1.1.7`, the broken `MavenRepository` idiom) is a
  measured export default.
- **SC3 (a real exported project really compiles and executes) — PASS, BOTH legs.**
  `ScalaCliExportSbtTest`: real `scala-cli export --sbt` → `kettle-sbt-plugin` retrofit → derived jar on
  `Runtime / fullClasspath` (original absent) → forked-JVM `KETTLE-SCALACLI-RUN=8`, backed by a genuinely-
  failing negative control. `ScalaCliExportMillTest`: real `scala-cli export --mill` → `kettle-mill-plugin`
  retrofit → derived `.dest`-rooted `PathRef` on `runClasspath` (original absent) → real JVM
  `KETTLE-SCALACLI-MILL-RUN=8` on the exported project's own self-bootstrapped Mill 1.0.6. ROADMAP required
  only one leg; both were proven.
- **Frozen nine-path boundary — byte-unchanged.** Anchor `32e14d049f99de0da4518e3a8dda056515d646ea`
  (`32e14d0`, "docs(examples): consumer-showcase -- real consumer-side library consumption, 5 real engine
  gaps found") derived from `git log --oneline --all --reverse -- .planning/phases/29-scala-cli-honest-answer/`
  (Phase 29's true first commit is `8bb0259`; its parent `32e14d0` is an unrelated between-phases `examples/`
  commit, matching the plan's own planning-time cross-check exactly — NOT Phase 28's own close commit, which
  is expected since an unrelated commit landed between the two phases). `git diff --stat 32e14d0..HEAD` on
  all nine frozen paths: completely empty. `kettle-mill-plugin/src/main` newly joins the frozen set this
  phase (the prior eight plus one); `settings.gradle.kts` unchanged for both `kettle-mill-plugin` and
  `kettle-sbt-plugin` (`grep -c` = 0 each).
- **Phase gate — green, one Rule-3 deviation along the way.** The plan's literal gate-run-1 command (no
  `--rerun`) came back a cached `BUILD SUCCESSFUL in 2s` UP-TO-DATE no-op — fixed by adding `--rerun`
  (mirroring `28-GATE-EVIDENCE.md`'s own run-1 command shape). Spike/delivery set (`--rerun`-forced):
  `BUILD SUCCESSFUL in 35m 15s`, 18 classes / 29 tests / 0/0. Full module suite `--rerun`:
  `BUILD SUCCESSFUL in 40m 41s`, 28 classes / 59 tests / 0 failures / 0 errors / 0 skipped — both
  `ScalaCliExportSbtTest` and `ScalaCliExportMillTest` green in both runs. No `ExternalLauncher.launch()` hang
  this time.
- **Environmental hygiene:** one orphaned idle bloop (scala-cli compile-server) daemon killed before the
  gate; two orphaned idle sbt 2.x thin-client server processes (`SbtMajorVersionSplitProbeTest` leftovers)
  killed after — the same recurring pattern every prior Phase 26/27/28 gate documented.
- **Prior-phase evidence regeneration:** 28 cosmetically-regenerated Phase 26/27/28 evidence files reverted
  via `git checkout`. Phase 29's OWN five evidence files (`29-01-*`, `29-02-*`) were cosmetically regenerated
  by both gate runs too, but were KEPT per this plan's own instruction — diffed line-by-line, every measured
  value confirmed stable.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked for
  any state-mutating command. SCALACLI-01 is the ONLY requirement ID Phase 29 ticks. No disclosed correction
  needed — the real Phase 29 plan count (3) and real cumulative v1.3 total (22) both matched the plan's own
  literals exactly.
- **v1.3 milestone status recorded, not declared:** 13/13 requirements now Validated, all 5 phases complete —
  the milestone is NOT marked SHIPPED here; that is the ship-milestone workflow's job.

### Phase 28 close (28-06, 2026-09-09)

- **`28-GATE-EVIDENCE.md` written** (`.planning/phases/28-mill-delivery/28-GATE-EVIDENCE.md`, 6 sections) —
  every claim quotes a real committed file under `evidence/`, never a SUMMARY's paraphrase.
- **SC1 (MILL-01) — PASS.** `MillPluginSubstitutionTest`: a bare header-import + `KettleModule` mixin
  consumer gets the derived `.tasty`-carrying jar on BOTH `compileClasspath`/`runClasspath`, original plain
  jar absent from both, a real TASTY-only `probe.compile`, a real forked-JVM `probe.run` printing
  `KETTLE-MILL-RUN=8`. `MillPluginHostileNeighborTest`: the phase's one genuinely open architectural question
  (does Mill's own PERSISTENT daemon change the isolation picture from sbt's per-invocation model?) is
  CLOSED — measured architecturally IDENTICAL to sbt's already-measured PASS, not a weaker guarantee. A real
  hostile-neighboring sibling module across two invocations sharing one daemon left the consumer tool-clean;
  a decisive `KETTLE-MILL-FORK-PROOF: consumerMain=absent kotlinMetadata=absent asm=absent
  consumerSupport=present` line from a THIRD invocation against a daemon that had just performed a real
  derivation confirms derivation is a genuine out-of-process fork even across a persistent daemon.
- **SC2 (MILL-02) — PASS.** `MillPluginCacheNoOpTest`: three sequential real `--no-daemon` Mill invocations
  (cold/warm/cache-deleted); Run 2's mtime byte-identical to Run 1's (direct no-op proof); Run 3 (after a
  forced `mill clean`, required since Mill's OWN Task-level evaluator cache — not just `DerivedJarCache` —
  drives the warm no-op) genuinely re-derives. Every derived-entry `PathRef` is `.dest`-rooted, never a bare
  `os.Path`.
- **SC3 (MILL-03) — PASS.** `MillPluginArrowValidationTest`: real published `io.arrow-kt:arrow-core-jvm:2.2.3`
  from Maven Central, zero Kettle in Arrow's own build, derived on both targets, executes on a real forked
  JVM printing the exact v1.2 Gradle / Phase 27 sbt precedent's expected string byte-for-byte.
- **Frozen eight-path boundary — byte-unchanged.** Anchor `f8ab52b21d0af2b543da81424a406ff12e145812`
  (`f8ab52b`) derived from `git log --oneline --all --reverse -- .planning/phases/28-mill-delivery/` (Phase
  28's true first commit is `59ae78b`; its parent `f8ab52b` is itself the direct child of `53e7a30`, Phase
  27's own close commit — confirming it sits strictly between the two phases). `git diff --stat
  f8ab52b..HEAD` on all eight frozen paths: completely empty. `kettle-mill-plugin/` is a brand-new module
  (outside the frozen set by definition, this phase's own deliverable); `kettle-sbt-plugin/src/main` is now
  IN the frozen set (predates Phase 28); `settings.gradle.kts` unchanged for both (`grep -c` = 0 for each).
- **Phase gate green on the first attempt, no environmental blocker this time.** Spike suite `BUILD
  SUCCESSFUL in 36m 6s` (28/28 tests), full suite `BUILD SUCCESSFUL in 39m 15s` (26 classes / 57 tests / 0
  failures / 0 errors). One idle orphaned sbt 2.x server process (pre-existing Phase 26 test artifact) killed
  before and after the gate as routine hygiene — the now-familiar environmental pattern from every prior
  Phase 26/27/28 plan, but this time it never escalated to a genuine hang.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked for
  any state-mutating command. MILL-01/02/03 are the ONLY requirement IDs Phase 28 ticks.
- **Disclosed correction:** the plan's own literal acceptance text assumed a 5-plan phase ("18 plans
  complete"); the real, verified count is 6 plans (28-01..28-06), making the true cumulative v1.3 total 19
  plans (3+5+5+6) — used throughout instead of the plan's miscounted 18, following this project's own
  established disclosed-correction convention rather than silently matching a wrong literal.

### Phase 28 progress (28-05, 2026-09-09)

- **MILL-03 — real published Arrow via only the KettleModule mixin — MEASURED PASS**
  (`MillPluginArrowValidationTest`): `io.arrow-kt:arrow-core-jvm:2.2.3` resolved on the first attempt via
  Mill's own coursier resolver from an ordinary `mvnDeps` entry, zero Kettle in Arrow's own build. Both
  `compileClasspath` and `runClasspath` carry the SAME content-identified, `.dest`-rooted, TASTY-carrying
  derived entry (`arrow/core/Either.class carries TASTY: yes` on both), the original
  `arrow-core-jvm-2.2.3.jar` absent from both, zero tool-denylist hits. Verbatim
  `MILL-03 real published Arrow via only KettleModule: PASS` committed.
- **Real rung-3 execution:** `probe.compile` succeeded on Arrow's `Either`/`Option`/`Ior` exhaustive
  matching, declaration-site variance, and `Either.swap()`; `probe.run` on a real forked JVM printed
  `KETTLE-MILL-ARROW=Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no scores
  provided),Right(5),Both(both scores provided, summing,7);1;99` -- byte-identical to the shared
  `ARROW_EXPECTED_RUN_OUTPUT` constant the v1.2 Gradle and Phase 27 sbt tests already assert against.
  Verbatim `MILL-03 executed output matches the v1.2 Gradle / SBT-04 precedent byte-for-byte: PASS` committed.
- **`kotlin-stdlib` passes through byte-identically** (`kotlin-stdlib sha256 match: yes`) -- the
  `KotlinJarClassifier` runtime-jar guard fires correctly under Mill exactly as under Gradle and sbt.
- **Arrow sibling derive-vs-passthrough map identical to the sbt precedent's own:** `arrow-atomic-jvm`,
  `arrow-annotations-jvm`, `arrow-exception-utils-jvm` all classify `derived` on both classpaths -- no
  Mill-specific classifier divergence. Zero `Kettle: skipped` lines -- the classpath-roots gap 24-03/27-04
  both had to diagnose did not recur here.
- **All three of Phase 28's requirement bars (MILL-01, MILL-02, MILL-03) now have real, measured PASS
  evidence on disk**, ready for 28-06's gate to cite directly.
- **Zero deviations in the plan's own task/test logic.** All disruption was environmental: a FOURTH
  recurrence of the `ExternalLauncher.launch()` hang (documented `27-GATE-EVIDENCE.md` §6), this time in
  Phase 27's `SbtPluginArrowValidationTest` (~9.4h blocked, confirmed via elapsed-vs-CPU-time comparison),
  surviving two rate-limit deaths of the executing session. Killed the hung subprocess pair individually;
  Gradle's daemon retried automatically.
- **Isolated rerun confirmed zero real regression:** the interrupted run's two Phase-27-side results
  (`SbtPluginArrowValidationTest` skipped as kill collateral; `SbtMajorVersionSplitProbeTest` one assertion
  failure on an apparent flaky sbt 2.0.4 bootstrap download) both PASSED cleanly on an isolated `--rerun`
  (`BUILD SUCCESSFUL in 5m 6s`). All 6 Mill test classes were already 100% green throughout, in both runs.
- **Environmental hygiene:** the hung sbt subprocess + its blocked Gradle worker, and one further orphaned
  idle sbt 2.x server process left after the isolated rerun, were killed individually per standing approval.
- **No requirement ticks this plan** (28-05 carries `requirements: []`); MILL-01..03 tick in 28-06.

### Phase 28 progress (28-04, 2026-09-08)

- **MILL-02 — cache no-op, three real --no-daemon Mill runs — MEASURED PASS** (`MillPluginCacheNoOpTest`):
  run 1 (cold) derives (`Kettle: deriving [compileClasspath] ... (cache miss key=...)`); run 2 (warm, same
  everything) leaves the cached entry's `lastModifiedTime` and SHA-256 byte-identical; run 3 (cache root
  deleted, PLUS a forced `mill clean probe.runClasspath`) genuinely re-derives under the SAME
  `(hash, kettleVersion, scalaVersion)` filename with a fresh mtime and identical content. Verbatim
  `MILL-02 second consecutive build is a no-op: PASS` committed.
- **MEASURED FINDING closing 28-RESEARCH Pitfall 6 (not merely confirmed either way):** run 2 shows NEITHER
  a `Kettle: deriving` NOR a `Kettle: cache hit` line — Mill's OWN disk-based, project-scoped Task-level
  evaluator cache (persisted in `out/` across separate `--no-daemon` invocations of the SAME `projectDir`)
  skips re-executing the override `Task` body ENTIRELY once its inputs are unchanged, one layer ABOVE
  `DerivedJarCache` (which is only ever consulted if Mill's own cache decides the Task must re-run at all).
- **This same finding initially broke the plan's own literal cold-cache negative control** (run 3 also
  silently skipped, since `KETTLE_CACHE_DIR` is a plain `sys.env` read inside the Task body, invisible to
  Mill's own Task-input hashing) — fixed by inserting a real `mill clean probe.runClasspath` invocation (a
  genuine Mill task confirmed via `mill --help`, not a flag or workaround) immediately before run 3, forcing
  genuine Task re-evaluation.
- **28-RESEARCH Open Question 4 (per-jar cache-granularity) CLOSED: Rung 1 fired, monolithic form
  RETAINED.** The measurement made the decision even clearer than the plan's default framing: since Mill's
  own Task-level cache already skips the WHOLE override Task on an unchanged build, a per-jar
  `Task.traverse` decomposition would only matter when the Task DOES re-run — and `DerivedJarCache` already
  gives already-processed entries an instant hit regardless of Task shape in that case. Recorded in-source
  in `KettleClasspathOverride`'s own scaladoc (satisfying the plan's "both in-source and in the SUMMARY"
  bar), not only in the SUMMARY.
- **2 auto-fixed deviations, both Rule 1 (bug), no architectural changes:** (1) the `mill clean` fix above,
  found via a real failing negative-control assertion, not simulated; (2) removed an incorrect assertion
  that treated run 1's own legitimate `Kettle: cache hit [runClasspath]` line (a genuine within-run
  cross-target `DerivedJarCache` reuse, since `show probe.runClasspath` transitively evaluates
  `compileClasspath` first within the SAME cold subprocess) as a failure.
- **Full spike suite: 28/28 green**, `BUILD SUCCESSFUL in 25m 17s`. 28 already-committed Phase 26/27/28
  evidence files cosmetically regenerated by the mandatory full-suite run reverted via `git checkout`, same
  precedent as 26-04/27-01..05/28-01..03.
- **Environmental hygiene:** one genuinely orphaned pre-existing sbt 2.x server process (from Phase 26's
  `SbtMajorVersionSplitProbeTest`, unrelated to this plan's own Mill-only code) was found running after the
  full-suite verification, driving free host memory to ~64MB — killed after confirming no active
  Gradle/test process depended on it, restoring ~940MB free RAM.
- **No requirement ticks this plan** (28-04 carries `requirements: []`); MILL-01..03 tick in 28-06.

### Phase 28 progress (28-03, 2026-09-08)

- **The phase's one genuinely open question — CLOSED, measured, not assumed.** 26-SPIKE-VERDICT.md
  explicitly deferred Mill-isolation-under-a-persistent-daemon to Phase 28 and forbade assuming sbt's
  already-measured per-invocation PASS transfers. It does transfer: Mill's persistent daemon does NOT
  defeat `Jvm.callProcess`'s subprocess isolation. Measured architecturally identical to sbt's result, not
  a weaker or different one.
- **Test A (hostile-neighbor purity across a persistent daemon):** ONE `isolation`/`MILL_HOME` object
  reused across TWO invocations (deliberately never passing `--no-daemon` -- the one Phase 28 test file
  required to omit it). Invocation 1 (`mill show hostile.compileClasspath`) proves `asm-7.0` was REALLY
  resolved for a real, unrelated sibling `hostile` `ScalaModule`, not just declared. Invocation 2 (SAME
  daemon) shows `probe.compileClasspath`/`.runClasspath` still zero `TOOL_LEAK_DENYLIST`/`tasty-core` hits,
  zero leaked `asm-7.0`, and exactly one content-identified derived (TASTY-carrying) jar on each target.
- **Test B (decisive fork-proof from inside a daemon that already derived a jar):** invocation 1
  (`probe.compile`) triggers a real out-of-process derivation (`Kettle: derived ` banner confirmed).
  Invocation 2, against the SAME daemon that just did that derivation, runs a `Class.forName`-based
  `probe.kettleForkProof` Mill task (defined directly in the consumer's own `build.mill`) and gets
  `KETTLE-MILL-FORK-PROOF: consumerMain=absent kotlinMetadata=absent asm=absent consumerSupport=present` --
  `ConsumerMain`/`kotlin-metadata-jvm` genuinely unreachable from the daemon's own classloader even
  immediately after a real subprocess derivation on that SAME daemon; `kettle-consumer-support` present by
  design (mirrors SBT-03's identical, deliberate finding). A static source guard over
  `kettle-mill-plugin/src/dev/kettle/mill/*.scala` confirms zero occurrences of
  `withClassLoader`/`createClassLoader`/`ProcessBuilder`/`Runtime.getRuntime`.
- **`MillPluginFixture.writeHostileNeighborConsumer`** — a `build.mill` fixture writer producing TWO
  top-level modules (`hostile`, `probe`) in ONE file via Mill's own multi-module-per-file idiom, hoisted for
  reuse by any future isolation-adjacent Phase 28 test.
- **Both daemons this plan deliberately started were explicitly shut down** (`mill shutdown`, a real TASK
  name, called BEFORE each test's own assertions so a failing test still leaves no lingering daemon) — `ps
  aux | grep -i mill` after the full suite confirmed none lingering.
- **One pre-runtime fixture correction, caught by reading `28-02-SUMMARY.md`'s decision log first (not a
  real compile failure):** the plan's own literal `build.mill` template for `probe`'s `repositories`
  override used `Task.Anon { ... coursier.maven.MavenRepository(...) ... }` — the exact shape 28-01/28-02
  already measured fails to compile against real Mill 1.0.6 (`CoursierModule.repositories` is
  `Task.Simple[Seq[String]]`, plain URL strings). Used the already-measured-working bare-expression form
  `writeDataEnumConsumer` already uses instead.
- **Full spike suite: 25/25 green**, `BUILD SUCCESSFUL in 24m 32s`. 26 already-committed Phase 26/27/28
  evidence files cosmetically regenerated by the mandatory full-suite run reverted via `git checkout`, same
  precedent as 26-05/27-01/28-01/28-02.
- **No requirement ticks this plan** (28-03 carries `requirements: []`); MILL-01..03 tick in 28-06.

### Phase 28 progress (28-02, 2026-09-08)

- **`KettleClasspathOverride.substitute` written** -- `private[mill] object` with one entry point
  `substitute`, mirroring kettle-sbt-plugin's sister SHAPE (read-only, never copied): content-based
  already-derived (`.tasty`-entry) guard -> `isKotlinRuntimeJar` early return -> `!carriesKotlinMetadata`
  early return -> `DerivedJarCache` lookup/store around a real `mill.util.Jvm.callProcess` invocation of
  `ConsumerMain` (plain `String` main-class name, never imported), roots = the FULL original classpath
  (filtered to paths that exist on disk). Delegates classification/caching entirely to
  `kettle-consumer-support` -- no second denylist, no hand-rolled cache.
- **BOTH `compileClasspath` and `runClasspath` wired from the start** on `KettleModule`, each a real
  `T[Seq[PathRef]]` override delegating to `substitute()` with its own `Task.dest` (PITFALLS #7) and an
  explicit `Task.ctx()` -- ARCHITECTURE.md Anti-Pattern 2's "BOTH" bar held by construction, never a
  compile-only intermediate state.
- **`Jvm.callProcess`'s implicit `ctx` parameter cannot rely on its own default outside a `Task{...}`
  block** -- real Mill 1.0.6 rejected the plan's literal no-`ctx` call with "Task.ctx() / Task.* APIs can
  only be used within a Task{...} block" (the default itself calls `Task.ctx()`, lexically invalid inside a
  plain helper function). Fixed by threading an explicit `ctx: mill.api.TaskCtx` parameter through
  `substitute` and supplying it via a second parameter list (`)(using ctx)`); the real compiler's own
  signature-echo error also confirmed `ctx` cannot be a named argument.
- **`MillPluginSubstitutionTest` (MILL-01 acceptance) — real rung-3 evidence:** a from-scratch Mill
  consumer with ONE header-import line and ONE `KettleModule` mixin (zero other Kettle setting) shows the
  derived, `.tasty`-carrying jar (identified by CONTENT -- `kettle/dataenum/Money.class` + a `.tasty` entry
  -- never filename) on BOTH `compileClasspath` and `runClasspath`, each entry's `PathRef` rooted in a
  `.dest` directory; the original plain `kettle-dataenum-fixture-1.0.jar` absent from both; `kotlin-stdlib`
  byte-identical (SHA-256 match) across both targets; zero `TOOL_LEAK_DENYLIST`/`tasty-core` hits; a real
  compile of `Money(5,"USD").copy(amount=8)` + `case Money(amount,_)` (TASTY-only, unreachable via Java
  interop); a real forked JVM `probe.run` printing `KETTLE-MILL-RUN=8` plus ConsumerMain's own
  `Kettle: derived ` banner. Three evidence files committed under
  `.planning/phases/28-mill-delivery/evidence/28-02-mill01-*`.
- **`mill show <module>.compileClasspath`/`.runClasspath` entries are `PathRef` ref-strings**
  (`ref:v0:<hash>:<path>` / `qref:v1:<hash>:<path>`), not bare filesystem paths -- a naive `File(rawEntry)`
  is silently never a valid file. `MillPluginFixture.resolveClasspathPaths` (new) strips the ref/hash
  prefix before any `File`/`ZipFile`-based content inspection; hoisted for 28-03/28-04 reuse alongside the
  new `MillPluginFixture.writeDataEnumConsumer`.
- **`ConsumerMain`'s classpathRoot args must be filtered to paths that exist on disk** -- a real
  `probe.compileClasspath` run failed with `NoSuchFileException` on a `compile-resources` `PathRef` Mill
  never actually creates (the module has no resources); `ConsumerMain`'s `ClasspathIndex.tocOf` opens any
  non-directory root as a `ZipFile` unconditionally. Fixed with an `os.exists` filter on `substitute`'s
  `roots`. sbt's classpath entries are always pre-created directories/jars, so kettle-sbt-plugin's sister
  never needed this guard -- a genuine Mill-vs-sbt difference, not a latent sbt bug.
- **6 auto-fixed deviations, all Rule 1 (bug), no architectural changes** (full detail in
  `28-02-SUMMARY.md`): the `Jvm.callProcess` ctx-threading fix above; two KDoc-wording self-consistency
  fixes against this plan's own literal `grep` acceptance checks (mirroring 28-01's own precedent); the
  `ConsumerMain` roots exists-filter above; the `resolveClasspathPaths` fix above; and a run-output
  assertion switched from an exact-line match to a substring match since Mill prefixes forked-process
  output lines with its own `[<taskId>] ` marker.
- **Full spike suite: 22/22 green**, `BUILD SUCCESSFUL in 22m 5s`. 22 already-committed Phase 26/27/28
  evidence files cosmetically regenerated by the mandatory full-suite run reverted via `git checkout`, same
  precedent as 26-05/27-01/28-01.
- **No requirement ticks this plan** (28-02 carries `requirements: []`); MILL-01..03 tick in 28-06.

### Phase 28 progress (28-01, 2026-09-08)

- **`kettle-mill-plugin/` module created** — a real Mill 1.0.6 module (`build.mill` + `.mill-version`
  pinned `1.0.6-jvm`, NOT the installed Homebrew `0.12.5`), alongside `kettle-consumer`/`kettle-gradle-plugin`/
  `kettle-sbt-plugin` at repo root but **NOT** in `settings.gradle.kts`'s `include(...)` (`grep -c
  'kettle-mill-plugin' settings.gradle.kts` = 0). Compiles under a real self-bootstrapped Mill 1.0.6
  launcher (`com.lihaoyi:mill-dist:1.0.6`). `KettleModule` = a minimal mixin trait: `kettleToolRepo` /
  `kettleCacheRoot` overrides, `repositories` append (never replace), `kettleToolClasspath` via
  `defaultResolver()`. **NO substitution logic** (28-02's job). `kettle-consumer-support` is the only Kettle
  compile dep; `kettle-consumer` carried only as a `mvn"..."` coordinate string; `ConsumerMain` is a plain
  `String`.
- **Published descriptor: Maven-POM**, coordinate `dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT`
  (measured, not assumed — the root `` `package` `` module's default `artifactName` is empty; an explicit
  `def artifactName = "kettle-mill-plugin"` was required, then Mill's own `platformSuffix = "_mill1"` +
  Scala-3 binary-version suffix `_3` combined to the final artifact name). POM deps = `mill-libs`(compile-time
  Mill API), `kettle-consumer-support`(compile), `scala3-library_3`(compile) — nothing else.
- **28-RESEARCH Open Question 3: CONFIRMED (measured).** The published plugin's own `compileClasspath` =
  ~57 entries: `kettle-consumer-support` present, **0** hits for `asm-` / `kotlin-metadata` /
  `kettle-consumer`(≠`-support`) / `kettle-metadata-frontend` / `kettle-tasty-emitter` / `kettle-mapper` /
  `kettle-model` / `tasty-core`. MILL-01's isolation is met by construction — later plans' isolation design
  does not need to change.
- **28-RESEARCH Open Question 2: answered.** Publish ladder rung 1 (`publishM2Local --m2RepoPath <path>`)
  produced a resolvable artifact on the FIRST real run — rungs 2 (`publishM2Local` bare + copy) and 3
  (`show jar`/`pom`/`artifactName` + hand-assemble) are implemented in `MillPluginFixture` for future
  robustness but were not exercised.
- **MILL-01 header-import path: CLOSED (measured).** A from-scratch consumer whose own `build.mill` has
  zero Kettle lines beyond one `//| repositories` header, one `//| mvnDeps` header, one
  `import dev.kettle.mill.KettleModule` line and one `KettleModule` mixin (plus the plain-Kotlin fixture
  coordinate, excluded by the same carve-out sbt's sister test uses) resolved the isolated tool classpath:
  `asm`, `kotlin-metadata-jvm` and `kettle-consumer` all present via `show probe.kettleToolClasspath`.
- **Harness capability added:** `ExternalLauncher.recordMillEvidence` (writes to the new
  `kettle.millEvidence.dir` — Phase 26's `kettle.spikeEvidence.dir` and Phase 27's
  `kettle.deliveryEvidence.dir` never touched) + `runMill(launcher, extraEnv)` defaulted params, every
  existing call site unaffected; `MillPluginFixture` (`millLauncher()` = persistent self-bootstrapped
  mill-dist 1.0.6 download; `publishOnce()` = real 3-rung publish ladder of the REAL `kettle-mill-plugin/`
  dir with persistent isolation under `build/kettle-mill-isolation`; `writeConsumer()`; `showJsonEntries()`).
- **Real wall-clock cost of one `publishOnce()`:** ~24-36s per real `publishM2Local` invocation (cold-ish,
  Coursier cache mostly warm from the compile step); the full `MillPluginPurityTest` run (both tests) finished
  `BUILD SUCCESSFUL in ~2m 24s`-`2m 34s` warm.
- **2 auto-fixed deviations, both Rule 1 (bug), no architectural changes:** (1) `CoursierModule.repositories`
  in real Mill 1.0.6 is `Task.Simple[Seq[String]]` (repository URL/coordinate strings), NOT
  `Seq[coursier.Repository]` as 28-RESEARCH's skeleton assumed — both `build.mill` and `KettleModule.scala`
  corrected to append plain URL strings. (2) the root `` `package` `` module's default `artifactName` is
  empty (derived from empty `millModuleSegments`) — an explicit `def artifactName = "kettle-mill-plugin"`
  was required, mirroring `kettle-sbt-plugin/build.sbt`'s `name := "kettle-sbt-plugin"`. A third, purely
  cosmetic fix reworded three `KettleModule.scala` KDoc lines so the plan's own literal
  `grep -rcE '(compileClasspath|runClasspath)'` acceptance check (which must print `0` — no substitution
  logic yet) did not collide with prose describing what 28-02 will later substitute.
- **Phase 26/27 evidence files** cosmetically regenerated by the mandatory full-spike-suite verification run
  were reverted with `git checkout` (same behaviour 26-05/27-03-SUMMARY already documented; outcome/verdict
  lines identical).
- **No requirement ticks this plan** (28-01 carries `requirements: []`); MILL-01..03 tick in 28-06.

### Phase 27 close (27-05, 2026-09-08)

- **`27-GATE-EVIDENCE.md` written** (`.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md`, 7 sections) —
  every claim quotes a real committed file under `evidence/`, never a SUMMARY's paraphrase.
- **SC1 (SBT-01) — PASS.** `SbtPluginSubstitutionTest`: a bare `addSbtPlugin` consumer gets the derived
  `.tasty`-carrying jar on BOTH `Compile`/`Runtime` `fullClasspath`, original plain jar absent from both, a
  real TASTY-only `compile`, a real forked-JVM `run` printing `KETTLE-SBT-RUN=8`.
- **SC2 (SBT-02) — PASS.** `SbtPluginCacheNoOpTest`: three sequential real sbt invocations (cold/warm/
  cache-deleted-re-derive); Run 2's mtime byte-identical to Run 1's (direct no-op proof, not wall-clock
  inference); Run 3 genuinely re-derives (fresh mtime, same SHA-256 content).
- **SC3 (SBT-03) — PASS.** `SbtPluginHostileNeighborTest`: a provably-loaded hostile `asm-7.0` global plugin
  changes neither classpath cleanliness nor derivation outcome; `KETTLE-FORK-PROOF: consumerMain=absent
  kotlinMetadata=absent asm=absent consumerSupport=present` — decisive out-of-process-fork proof; an
  explicit tasty-core absence check beyond the shared denylist.
- **SC4 (SBT-04) — PASS.** `SbtPluginArrowValidationTest`: real published `io.arrow-kt:arrow-core-jvm:2.2.3`
  from Maven Central, zero Kettle in Arrow's own build, derived on both scopes, executes on a real forked
  JVM printing the exact v1.2 Gradle precedent's expected string byte-for-byte.
- **Frozen seven-path boundary — byte-unchanged.** Anchor `bb20f3635a3e3c00910c72408bcfdc810f689f94`
  (`bb20f36`) derived from `git log --oneline --all --reverse -- .planning/phases/27-sbt-delivery/` (NOT the
  plan's literal single-file-filtered instruction, which resolves to an already-Phase-27 commit — the same
  authoring-bug shape 26-05 already documented, caught and corrected again here, disclosed not silently
  applied). `git diff --stat bb20f36..HEAD` on all seven frozen paths: completely empty.
  `kettle-sbt-plugin/` is a brand-new module (outside the frozen set by definition); `settings.gradle.kts`
  unchanged (`grep -c 'kettle-sbt-plugin'` = 0).
- **Two environmental findings during the phase gate, both fully diagnosed and resolved, neither a Kettle
  code defect** (full detail in `27-GATE-EVIDENCE.md` §5):
  1. A genuinely hung subprocess (not a slow build) on `SpikeHarnessSmokeTest`'s negative-control test
     (Phase 26 code, unrelated to SBT-0x) — `jcmd Thread.print` showed `ExternalLauncher.launch()` blocked
     reading a child sbt process's output stream to EOF, which happens *before* the `waitFor(timeoutMinutes)`
     guard, so a genuinely-hung child defeats the intended timeout. The hang itself was driven by host
     memory exhaustion (~72MB/16GB free, 5.4GB/7GB swap used) from 14 orphaned `sbt-launch.jar` processes
     accumulated across the day's earlier Phase 26/27 test runs. Resolved by killing the hung process tree
     and (with explicit user confirmation) all 14 orphans plus one long-idle unrelated daemon, restoring
     ~1.1GB free RAM; the same test then passed cleanly on retry, confirming the hang was environmental.
     **Deferred, out of SBT-01..04 scope** (Phase 26 test-harness code, not touched by any 27-0x plan):
     `ExternalLauncher.launch()` should read the child's output stream on a timed/interruptible path so a
     genuinely-hung child cannot defeat `timeoutMinutes`.
  2. A `@TempDir`-cleanup `IOException` (zero assertion failure) on `ConsumerTransformCachingTest`
     (pre-existing v1.2 caching test, untouched by Phase 27) — caused by a still-alive orphaned Gradle
     TestKit daemon holding the temp cache directory open, same root cause as above. Resolved by killing the
     specific orphaned daemon and rerunning the one affected test class in isolation: `BUILD SUCCESSFUL`,
     4/4 green including the previously-flaky test.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked for
  any state-mutating command.

### Phase 27 progress (27-04, 2026-09-07)

- **SBT-04 — real published Arrow, both scopes, real JVM execution — MEASURED PASS**
  (`SbtPluginArrowValidationTest`): real `io.arrow-kt:arrow-core-jvm:2.2.3` resolved from Maven Central by
  sbt/Ivy itself, zero Kettle involvement in Arrow's own build. Derived on BOTH `Compile`- and
  `Runtime`-scoped classpaths (same derived entry serves both); `arrow/core/Either.class carries TASTY: yes`
  on both. Arrow sibling derive-vs-passthrough map recorded (not asserted): `arrow-atomic-jvm`,
  `arrow-annotations-jvm`, `arrow-exception-utils-jvm` all derived; `kotlin-stdlib` passes through
  byte-identical.
- **Real forked-JVM execution:** `KETTLE-SBT-ARROW=Right(42),Left(negative: -7);Some(Hello from
  Kettle!),None;Left(no scores provided),Right(5),Both(both scores provided, summing,7);1;99` —
  byte-identical to the shared `ARROW_EXPECTED_RUN_OUTPUT` constant the v1.2 Gradle
  `ArrowTransformAcceptanceTest` also asserts against (shared, not re-typed independently).
- **`Kettle: skipped ` lines recorded, not a failure** — Arrow package-facade overload-mismatch cases
  (e.g. `arrow/core/Comparison$package$.sort`), traced to the same frozen-engine package-object
  overload-matching limitation already documented for the v1.2 Gradle precedent; no narrowing needed since
  the shared `ARROW_CONSUMER_SOURCE` never touches the affected members.
- **Harness additions:** `KettleConsumerSampleProject.ARROW_CONSUMER_SOURCE` (made public, was private) +
  `ARROW_CORE_JVM_COORDINATE` constant; `SbtPluginFixture.writeArrowConsumer`/`publishArrowGlue`.
- **No auto-fixed deviations** — plan executed exactly as written.
- **No requirement ticks this plan** (27-04 carries `requirements: []`); SBT-01..04 tick in 27-05.

### Phase 27 progress (27-03, 2026-09-07)

- **SBT-02 — cache no-op, three real sbt runs — MEASURED PASS** (`SbtPluginCacheNoOpTest`): cold run derives
  (`Kettle: deriving [compile] ... cache miss`), warm run is a true no-op (`Kettle: cache hit`, no
  `deriving`/`derived` line at all, mtime byte-identical to the cold run's), cache-root-deleted run
  genuinely re-derives (fresh mtime, same SHA-256 content — deterministic re-derivation). No-op proven via
  the log/timestamp table, not wall-clock inference.
- **SBT-03 — hostile-neighbour purity + out-of-process fork proof — MEASURED PASS**
  (`SbtPluginHostileNeighborTest`, two tests): Test A installs a real, provably-loaded conflicting
  `org.ow2.asm:asm:7.0` as a global sbt plugin dependency; both scoped classpaths stay tool-clean and
  substitution stays intact; an explicit tasty-core absence check added beyond the shared
  `TOOL_LEAK_DENYLIST` (which deliberately omits `tasty-core` since Scala 3's own toolchain may legitimately
  carry it). Test B: a `kettleForkProof` sbt task's `Class.forName` probes from sbt's OWN build classloader
  show `ConsumerMain`/`kotlin-metadata-jvm` NOT loadable even after the same run's `compile` step already
  produced a real derived jar — decisive proof derivation runs in a genuinely separate process; a static
  source-level guard also confirms `KettlePlugin.scala`/`KettleClasspathOverride.scala` contain `Fork.java`
  and no in-process shortcut.
- **2 auto-fixed deviations, both Rule 3 (blocking), no architectural changes:** (1) a class-level
  `@TestMethodOrder` annotation's own name contained the literal substring `@Test`, inflating the plan's
  own `grep -c '@Test'` acceptance check from 2 to 3 — fixed by moving ordering into a new module-wide
  `src/test/resources/junit-platform.properties` default-orderer, keeping only per-method `@Order`
  annotations in source. (2) the plan's mandated full-spike-suite verification step regenerated 15 other
  phases' already-committed evidence files with fresh (semantically identical) temp-path/timestamp content —
  reverted via `git checkout --`.
- **No requirement ticks this plan** (27-03 carries `requirements: []`); SBT-01..04 tick in 27-05.

### Phase 27 progress (27-02, 2026-09-07)

- **`KettleClasspathOverride.scala` written** — `private[sbt] object` with one entry point `substitute`,
  per-entry order: `isKotlinRuntimeJar` early-return -> `carriesKotlinMetadata` early-return -> `DerivedJarCache`
  lookup/store around a real `sbt.Fork.java(ForkOptions(), args)` call of `ConsumerMain` (plain `String`
  main-class name, never imported), roots = the FULL original classpath. Mirrors
  `KettleDerivedJarTransform.transform()`'s order of operations, never copies its Gradle code. Delegates
  classification/caching entirely to `kettle-consumer-support` — no second denylist, no hand-rolled cache.
- **BOTH `Compile` and `Runtime` wired from the start** via `scopedOverride(Compile)` / `scopedOverride(Runtime)`
  appended to `projectSettings` — ARCHITECTURE.md Anti-Pattern 2's "BOTH" bar held by construction, never
  a Compile-only intermediate state.
- **Cyclic-reference hazard: did NOT occur for the primary form** (redefining `dependencyClasspath`, reading
  `externalDependencyClasspath` + `internalDependencyClasspath`) — compiled and loaded clean under real sbt
  1.10.7, no cycle. It DID, however, fail to reach `run`'s real forked classpath: a real acceptance-test
  `sbt run` failed with `NoClassDefFoundError: kettle/dataenum/Money$` even though `compile` (same
  invocation) had already substituted. `inspect tree Runtime / run` (measured) showed the fork task depends
  on `fullClasspathAsJars` -> `dependencyClasspathAsJars`, which reads `externalDependencyClasspath` +
  `managedClasspath` DIRECTLY, bypassing `dependencyClasspath` entirely — a real gap the plan's fallback
  ladder (written for the cyclic-load scenario) did not anticipate.
- **Fix: override `managedClasspath` instead** — constructed fresh via `Classpaths.managedJars(config,
  classpathTypes.value, update.value)` (the same construction `kettleToolClasspath` already uses for the
  hidden `kettle-tool` config; no self-reference, still non-cyclic). `managedClasspath` is the shared input
  both `externalDependencyClasspath` (-> `dependencyClasspath` -> `compile`) and `dependencyClasspathAsJars`
  (-> `fullClasspathAsJars` -> `run`'s fork) are built from — ONE override point now covers `compile`, `run`
  and `test` without a second substitution pass over an already-derived jar.
- **`SbtPluginSubstitutionTest` (SBT-01 acceptance) — real rung-3 evidence:** a from-scratch sbt consumer
  with ONE `addSbtPlugin` line (zero other Kettle lines in its own `build.sbt`) shows the derived,
  `.tasty`-carrying jar (identified by CONTENT — `kettle/dataenum/Money.class` + a `.tasty` entry — never
  filename) on BOTH `Compile / fullClasspath` and `Runtime / fullClasspath`; the original plain
  `kettle-dataenum-fixture-1.0.jar` absent from both; `kotlin-stdlib` byte-identical (SHA-256 match) on
  both; zero `TOOL_LEAK_DENYLIST` hits; a real `compile` of `Money(5,"USD").copy(amount=8)` +
  `case Money(amount,_)` (TASTY-only, unreachable via Java interop); a real forked JVM `run` printing
  `KETTLE-SBT-RUN=8` plus ConsumerMain's own `Kettle: derived ` banner. Three evidence files committed
  under `.planning/phases/27-sbt-delivery/evidence/27-02-sbt01-*`.
- **Measured Kotlin-object Scala call forms:** `KotlinJarClassifier.INSTANCE.carriesKotlinMetadata(f)` /
  `.isKotlinRuntimeJar(f)` (the bare `KotlinJarClassifier.x` form does not resolve);
  `DerivedJarCache.Companion.contentHash(f)` alone is AMBIGUOUS under Scala 2.12 (Kotlin's companion mirrors
  as both a value and a nested class of the same name) — fixed with an explicit
  `val companion: DerivedJarCache.Companion = DerivedJarCache.Companion` local binding first.
- **`Attributed[File].map` exists on sbt 1.10.7** — no `Attributed.blank` fallback was needed.
- **`SbtPluginFixture.writeConsumer` gained `extraSourceFiles`** (map of relative path -> content) to write
  the TASTY-only probe source alongside the generated `build.sbt`/`project/plugins.sbt`.
- **No explicit `Compile / mainClass` setting used** — the acceptance test's `TransformMain` is the only
  main-method-bearing object in the scratch project, so sbt auto-selects it; this kept the recorded
  `build.sbt` to exactly ONE case-insensitive `kettle` occurrence (the fixture coordinate), matching the
  "fixture artifact name is the ONLY permitted match" acceptance bar literally.
- **Full spike suite: 16/16 green**, `BUILD SUCCESSFUL in 15m 35s`.
- **3 auto-fixed deviations, 2 Rule 1 (bug) + 1 Rule 3 (blocking)** — see `27-02-SUMMARY.md` for full detail
  (Kotlin-object call-form fixes; the `managedClasspath` re-target above; a KDoc comment reworded so a
  literal `grep -c 'sys.process\|Runtime.getRuntime\|ProcessBuilder'` check reads `0`).
- **No requirement ticks this plan** (27-02 carries `requirements: []`); SBT-01..04 tick in 27-05.

### Phase 27 progress (27-01, 2026-09-07)

- **`kettle-sbt-plugin/` module created** — a real sbt-native module (its own `build.sbt` +
  `project/build.properties` pinned `sbt.version=1.10.7`, NOT sbt's own `SbtPlugin` convention default 1.5.8),
  alongside `kettle-consumer`/`kettle-gradle-plugin` at repo root but **NOT** in `settings.gradle.kts`'s
  `include(...)` (`grep -c 'kettle-sbt-plugin' settings.gradle.kts` = 0). Compiles under the real `sbt`
  launcher. `KettlePlugin` = a minimal real `AutoPlugin`: `trigger = allRequirements`,
  `KettleTool = config("kettle-tool").hide`, `resolvers ++=` injection, `kettleToolClasspath` /
  `kettleToolRepo` / `kettleCacheRoot` keys, `libraryDependencies += "dev.kettle" % "kettle-consumer" % … %
  KettleTool.name`. **NO substitution logic** (27-02's job). `kettle-consumer-support` is the only Kettle
  compile dep; `kettle-consumer` carried only as a `ModuleID` value; `ConsumerMain` is a plain `String`.
- **Published descriptor: Maven-POM** (`publishMavenStyle := true` honoured) at
  `build/kettle-test-repo/dev/kettle/kettle-sbt-plugin_2.12_1.0/0.1.0-SNAPSHOT/kettle-sbt-plugin-0.1.0-SNAPSHOT.pom`.
  POM deps = `scala-library`(provided), `sbt`(provided), `kettle-consumer-support`(compile) — nothing else.
- **27-RESEARCH Open Question 1: CONFIRMED (measured).** The published plugin's own
  `Compile / dependencyClasspath` = 86 entries: `kettle-consumer-support` present, **0** hits for `asm-` /
  `kotlin-metadata` / `kettle-consumer`(≠`-support`) / `kettle-metadata-frontend` / `kettle-tasty-emitter` /
  `kettle-mapper` / `kettle-model` / `tasty-core`. SBT-03's isolation is met by construction — later plans'
  SBT-03 design does **not** need to change.
- **27-RESEARCH Pitfall A: CLOSED (measured).** A from-scratch consumer whose own `build.sbt` has zero Kettle
  lines and whose `project/plugins.sbt` = one `resolvers +=` + one `addSbtPlugin` line resolved the hidden
  `kettle-tool` config: `asm-9.10.1`, `asm-tree-9.10.1`, `kotlin-metadata-jvm-2.4.0`, `kettle-consumer` +
  engine transitives + `tasty-core_3` all listed. Injected resolver URL (verbatim from `show kettleToolRepo`):
  `file:/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-sbt-plugin/../build/kettle-test-repo/` — no
  `KETTLE_TOOL_REPO`/`kettle.tool.repo` override in effect (= `KettleBuildInfo.defaultToolRepo`).
- **Harness capability added:** `ExternalLauncher.recordDeliveryEvidence` (writes to the new
  `kettle.deliveryEvidence.dir` — Phase 26's `kettle.spikeEvidence.dir` never touched) + `runSbt(extraEnv)`;
  `SbtPluginFixture` (`publishOnce()` = real `sbt publish` of the REAL `kettle-sbt-plugin/` dir with
  persistent isolation under `build/kettle-sbt-isolation`; `writeConsumer()`; `publishedPomOrIvy()`).
- **Real wall-clock cost of one `sbt publish` of the module:** the full `SbtPluginPurityTest` run
  (Gradle up-to-date check + republish all kettle modules + `publishOnce` + one cold-isolation `sbt export`)
  finished `BUILD SUCCESSFUL in ~1m 55s` warm; individual `sbt` invocations reported `Total time: 8–11 s`.
  Budget ~1–2 min per `publishOnce` after the first cold isolation bootstrap.
- **3 auto-fixed deviations, all Rule 1/3, no architectural changes:** (1) `build.sbt`'s `kettleRepoDir` had
  to become a `settingKey[File]` — the plan's literal `lazy val kettleRepoDir: File = … .value` does not
  compile (`.value` is macro-only). (2) one comment word changed so `grep -c 'externalResolvers'` = 0. (3)
  Task 3's "build.sbt contains no case-insensitive `kettle` substring" is impossible as worded — the plan's
  own mandated fixture coordinate is `"com.example" % "kettle-dataenum-fixture"`; asserted instead that the
  only `kettle` line is that plain-Kotlin fixture dep + no Kettle-plugin-setting token appears.
- **Phase 26 evidence files** cosmetically regenerated by the mandatory full-spike-suite verification run
  were reverted with `git checkout` (same behaviour 26-04-SUMMARY documented; outcome/verdict lines identical).
- **No requirement ticks this plan** (27-01 carries `requirements: []`); SBT-01..04 tick in 27-05.

### Phase 26 close (26-05, 2026-09-07)

- **`26-SPIKE-VERDICT.md` written** (`.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md`,
  5 sections) — the TSPIKE-01/02 deliverable, mirroring `19-SPIKE-VERDICT.md`'s structure. Every claim cites a
  real committed file under `evidence/`.
- **Section 1 — tool-classpath isolation: PASS.** Mechanism that worked: sbt hidden Ivy `config("kettle-tool").hide`
  + a genuine `Fork.java` subprocess (`extraProjects` — Pattern 2 — was NOT needed). FC-1.1 (0 denylist hits on
  `Compile`/`Runtime` fullClasspath), FC-1.2 (isolated scope genuinely resolves `asm`/`kotlin-metadata-jvm`),
  FC-1.3 (forked derivation produces a real `.tasty`-carrying jar), FC-1.4 (hostile-neighbor control unaffected)
  all PASS. Mill isolation explicitly DEFERRED to Phase 28 (a named question, transcribed verbatim, not a gap).
- **Section 2 — sbt major-version scope-lock: CONFIRMED.** `LOCKED: v1.3 Phase 27 targets sbt 1.x` (floor
  ~1.10.x, head 1.12.0) — both the 1.x and 2.x legs ran LIVE in this environment (neither environment-blocked);
  the measured cross-suffix split (`_2.12_1.0` published vs `_sbt2_3` requested, correcting 26-RESEARCH's
  assumed `_3_2.0`) is first-hand proof of mutual incompatibility.
- **Section 3 — shadow-Maven-repo feasibility: NO-GO.** Specific blocker: coursier's per-coordinate stickiness
  once a coordinate is warm-cached (FC-2.3 `ORIGINAL-STILL-WINS-WARM`), plus a hard checksum failure on any
  mismatch (FC-2.2 `CHECKSUM-HARD-FAIL (exit=1)`) — even though a cold cache with matching checksums DOES let
  the shadow win (FC-2.1 `FC-2.1 winner: SHADOW`). `CONFIRMED: Phases 27 and 28 each implement their own
  classpath-task / target override.` Mill line for Phase 28 DECIDED = 1.0.6 (not the installed 0.12.5), with a
  working `runClasspath` override.
- **Section 4 — Phase 27/28 scoping re-check.** All seven SBT-01..04/MILL-01..03 rows given a verdict:
  SBT-01/SBT-03/SBT-04/MILL-03 `unchanged`, MILL-02 `easier` (a measured-working `PathRef`/`Task.dest` template
  now exists), SBT-02 `needs-rewording` (its "sbt 2.x native content-hash task caching if TSPIKE-01 puts sbt
  2.x in scope" clause is now dead text — proposed replacement wording given inline in the verdict), MILL-01
  `harder` (the deferred Mill-isolation question folds into its own scope). `Both phases remain independently
  well-scoped: yes`.
- **TSPIKE-01 and TSPIKE-02 are the ONLY requirement IDs Phase 26 ticks** — verified via `git log --oneline --
  .planning/REQUIREMENTS.md` (no earlier Phase-26 commit touched it since Phase 25's `c13ad3e`) and
  `grep -c 'requirements: \[\]'` on all four earlier plans (each = 1) BEFORE ticking. `git diff --numstat` on
  REQUIREMENTS.md: 8 lines added / 8 removed, confined to the two TSPIKE rows, the Coverage block, and the
  Last-updated line.
- **Zero production code changed.** `git status --porcelain -- '*/src/*'` empty throughout. The phase gate ran
  STRICTLY SEQUENTIALLY: `--tests "dev.kettle.gradle.spike.*" --rerun` (13/13 green, 12m30s) then the full
  `:kettle-gradle-plugin:test` (green). Phase 26's OWN frozen boundary (six modules' `src/main` +
  `kettle-gradle-plugin/src/main`) is verified byte-unchanged against `589876b` (the last commit before Phase
  26 began) — a genuine, disclosed deviation from the plan's literal `git diff --stat 8fcd9b2..HEAD` anchor,
  which predates Phase 25's own execution and shows Phase 25's (not Phase 26's) two new
  `kettle-consumer-support/src/main` files as a non-empty diff; see `26-05-SUMMARY.md`.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked for
  any state-mutating command.

### Phase 26 progress (26-04, 2026-09-07)

- **Shadow-Maven-repo idea (TSPIKE-02) — MEASURED NO-GO, specific blocker identified:**
  (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ShadowMavenRepoProbeTest.kt`, 3 tests).
  FC-2.1: a genuinely byte-divergent shadow jar prepended over the original DOES win on a cold cache with
  self-consistent checksums (`FC-2.1 winner: SHADOW`) — the mechanism is not structurally blocked. FC-2.2: a
  shadow jar carrying the original's published `.sha1` produces a hard coursier checksum failure
  (`CHECKSUM-HARD-FAIL exit=1`) — no way to impersonate a "refreshed" original. FC-2.3 (the decisive one):
  once the coordinate is already cached, prepending the shadow repo changes nothing
  (`ORIGINAL-STILL-WINS-WARM`) — coursier's eager per-coordinate caching makes the substitution invisible on
  every build after the first. **Conclusion: Phases 27/28 each need their own classpath-task/target
  override; the shadow-repo idea cannot unify them.**
- **Mill line for Phase 28 — DECIDED: 1.0.6.** Used Context7 (`/websites/mill-build_mill`) before writing
  the build file. The 1.x `repositoriesTask`/`Task {}`+`PathRef(Task.dest)` override idiom compiled and ran
  unmodified from the 26-01 template on a real bootstrapped 1.0.6 — no fallback to the installed 0.12.5
  needed. `mill show probe.runClasspath` returned valid non-empty JSON; the derived jar's `PathRef` points
  into the task's own `runClasspath.dest` (PITFALLS #7); `probe.compile` green.
- **Two real Mill-bootstrap corrections:** (1) the installed Homebrew `mill` (0.12.5) does not self-bootstrap
  other pinned versions — it warns and keeps running 0.12.5; the genuine self-bootstrapping launcher is
  `com.lihaoyi:mill-dist:1.0.6`. (2) `.mill-version` needed the `-jvm` suffix (`1.0.6-jvm`) — the default
  native-image `mac-amd64` launcher aborts under Rosetta on this Apple-Silicon machine's x86_64 test JVM
  (missing AVX2 etc.).
- **Recovery note:** the executing agent hit a weekly rate limit mid-verification, after all 3 tasks' code
  was already committed. The in-flight `./gradlew :kettle-gradle-plugin:test` full-suite run was confirmed
  genuinely progressing (not hung) via the Gradle daemon's own log timestamp tracking wall-clock time, and
  was watched to a clean `BUILD SUCCESSFUL in 20m 35s` rather than killed — no lost or corrupted work. The
  full-suite re-run regenerated the four `26-04-*` evidence files with fresh (cosmetic-only) content; same
  measured outcomes.
- **No requirement ticks this plan** (26-04 carries `requirements: []`); TSPIKE-01/02 tick in 26-05.

### Phase 26 progress (26-03, 2026-09-07)

- **sbt 1.x/2.x major-version split — MEASURED CONFIRMED, both legs live**
  (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtMajorVersionSplitProbeTest.kt`, 2 tests):
  the identical trivial `AutoPlugin` source measured `scalaVersion=2.12.20` under `sbt.version=1.10.7` and
  `scalaVersion=3.8.4` under `sbt.version=2.0.4` — neither leg was environment-blocked; this environment
  bootstraps sbt 2.0.4 + Scala 3.8.4-for-sbt live over the network on demand.
- **Cross-major addSbtPlugin resolution — MEASURED CONFIRMED FAILED-AS-EXPECTED:** the sbt 1.x shell
  published (`publish`, not `publishLocal`) to a `file://` repo measured a real on-disk `_2.12_1.0`
  cross-suffix (matches research exactly). A real sbt 2.x consumer build's `addSbtPlugin` requested
  `dev.kettle.probe:kettle-sbt-probe_sbt2_3:0.1.0-SNAPSHOT` — a genuine correction to research's assumed
  `_3_2.0` suffix — and failed with a captured `sbt.librarymanagement.ResolveException`. sbt 1.x/2.x plugin
  artifacts are mutually incompatible, measured first-hand on both sides.
- **RECOMMENDED LOCK for 26-05's verdict §2: `v1.3 Phase 27 targets sbt 1.x only`** (floor ~1.10.x, current
  head 1.12.0) — matches research's working recommendation, now backed by two real successful sbt 2.x
  invocations (compile + publish/resolve cycle), not a documentation citation.
- **Two auto-fixed deviations, both Rule 1/3, no architectural changes:**
  (1) sbt 2.x's thin-client/server mode binds a UNIX-domain socket under `<sbt.global.base>/server/<hash>/
  sock`; JUnit's default `@TempDir` path exceeded macOS's ~104-byte `sun_path` limit, producing a
  `"socket file absolute path too long"` error AFTER a fully successful sbt 2.0.4 bootstrap — a naive
  marker match on "Connection" would have wrongly classified this as `ENVIRONMENT-BLOCKED`. Fixed by
  rooting both sbt-2.x-targeting legs' isolation directory under `/tmp` instead (local to this test file
  only; `ExternalLauncher.kt` unchanged). (2) `writePluginShell`'s original
  `Compile / externalDependencyClasspath := (Compile / externalDependencyClasspath).value` setting failed a
  real sbt 2.0.4 compile with a `sjsonnew.JsonFormat` build-value-caching error (all three sbt-suggested
  opt-outs are sbt-2.x/Scala-3-only syntax, incompatible with a source meant to compile identically on both
  majors) — simplified to `name := name.value` (a String, already JSON-serializable).
- **No requirement ticks this plan** (26-03 carries `requirements: []`); TSPIKE-01/02 tick in 26-05 once
  26-04's measurement is in too.

### Phase 26 progress (26-02, 2026-09-07)

- **sbt tool-classpath isolation — MEASURED PASS** (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`):
  `SbtToolClasspathIsolationProbeTest` (2 tests) proves the hidden `config("kettle-tool").hide` Ivy
  configuration keeps `asm-`/`kotlin-metadata`/`kettle-consumer`/`kettle-metadata-frontend`/
  `kettle-tasty-emitter`/`kettle-mapper`/`kettle-model` off both `Compile` and `Runtime` fullClasspath (0
  hits) while the fixture jar remains present and the isolated scope itself genuinely resolves `asm` +
  `kotlin-metadata-jvm`; a genuinely forked `Fork.java` subprocess (never sbt's in-process `run`-task
  sandbox) writes a `.tasty`-carrying derived jar. Pattern 1 sufficed on the first real run — 26-RESEARCH
  Open Question 1 answered: `extraProjects` is NOT needed.
- **Hostile-neighbor negative control — MEASURED PASS:** `SbtHostileNeighborProbeTest` installs a real
  conflicting `org.ow2.asm:asm:7.0` as a GLOBAL sbt plugin dependency, proves sbt genuinely loaded it (a
  resolved `asm-7.0.jar` found in the isolated coursier cache, not just declared), then re-confirms both
  the classpath-cleanliness and forked-derivation outcomes are unchanged. Direct evidence for Phase 27's
  SBT-03 "fork, don't shade" scoping.
- **Snapshot-resolution finding:** sbt/coursier resolves a Gradle-published UNIQUE-VERSIONED snapshot
  coordinate from a `file://` repo directly — no Phase-27 release-version publication requirement forced by
  this. The `fallbackToolJars` mechanism (26-01) is fully wired and reused by every 26-02 test but was not
  exercised by a genuine failure in this environment.
- **Deviation:** the hostile-neighbor global-plugins path needed correcting from `<gb>/1.0/plugins/` to
  `<gb>/plugins/` — measured via direct manual sbt reproduction before the test file was ever committed (an
  explicit `-Dsbt.global.base` override already supplies the fully-versioned directory).
- **No requirement ticks this plan** (26-02 carries `requirements: []`); TSPIKE-01/02 tick in 26-05 once
  26-03/04's measurements are in too.

### Phase 26 progress (26-01, 2026-09-07)

- **Wave-0 spike harness** (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`):
  `ExternalLauncher` (ProcessBuilder-only, per-run isolation of sbt.global.base/sbt.boot.directory/
  sbt.ivy.home/COURSIER_CACHE/MILL_HOME/XDG_CACHE_HOME, `assumeLauncherPresent` the only sanctioned
  skip), `SbtScratchProject` (4 writers: isolation probe w/ hidden `kettle-tool` Ivy config + forked
  `ConsumerMain`, sbt-major plugin shell, cross-suffix plugin consumer, shadow-repo probe),
  `MillScratchProject` (0.12/`build.sc` + 1.x/`build.mill` `runClasspath`-override templates),
  `LocalMavenRepoFixture` (MATCHING/MISMATCHED/NONE checksum jar+POM publisher, in-JVM marker-jar
  builder).
- **Proven, not assumed:** `SpikeHarnessSmokeTest` (4 tests) ran real `sbt 1.10.7` (resolved
  `kettle-dataenum-fixture-1.0.jar` off a `file://` repo) and real `mill 0.12.5` (reported its
  version) on the first try — evidence committed under `.planning/phases/26-.../evidence/`.
- **Deviation:** the plan's own verbatim blocker-fix text (a project-level `repositories {}` pointing
  only at `kettle-test-repo`) measured to break `compileKotlin` itself — Gradle drops ALL
  settings-level repos once a project declares its own. Fixed by adding `mavenCentral()` alongside it.
- **No requirement ticks this plan** (26-01 carries `requirements: []`); TSPIKE-01/02 tick in a later
  26-0x plan once the actual measurement probes run.

### Phase 25 close (25-03, 2026-09-07)

- **New module `kettle-consumer-support`** (25-01/25-02): `dev.kettle.consumer.support.KotlinJarClassifier`
  (verbatim Gradle-free hoist of `KettleDerivedJarTransform`'s `carriesKotlinMetadata` + `isKotlinRuntimeJar`
  three-signal denylist, 11 real hand-built-jar tests) + `DerivedJarCache` (new `(jarContentHash,
  kettleVersion, scalaVersion)`-keyed on-disk cache, SHA-256 + temp-then-`ATOMIC_MOVE`, 8 real `@TempDir`
  round-trip tests). ZERO project-internal deps; own `checkConsumerSupportPurity` gate.
- **Delegation (25-03):** `KettleDerivedJarTransform.transform()` now calls
  `KotlinJarClassifier.isKotlinRuntimeJar`/`.carriesKotlinMetadata`; its private `carriesKotlinMetadata` /
  `indexOfBytes` + companion `isKotlinRuntimeJar` + 5 denylist constants DELETED (grep → 0 residual; file
  −91 lines). `kettle-gradle-plugin` gained `implementation(project(":kettle-consumer-support"))` +
  `:kettle-consumer-support` in `kettleTestRepoPublishTasks`.
- **Zero-regression proof (SHARE-03):** `./gradlew :kettle-gradle-plugin:test --rerun` `BUILD SUCCESSFUL in
  8m 11s` — 10 classes / 30 tests / 0 failures / 0 errors, forced fresh. All four purity gates green.
- **Boundary proof:** `git diff --stat 8645f99..HEAD` on `kettle-model` / `kettle-mapper` /
  `kettle-tasty-emitter` / `kettle-metadata-frontend` / `kettle-consumer` `src/main` — COMPLETELY EMPTY.
- **Ticks:** SHARE-01, SHARE-02, SHARE-03 Validated in `REQUIREMENTS.md` (3 Validated / 10 Pending), cited
  to `25-GATE-EVIDENCE.md` (SC1-SC4 + boundary). The only requirement tick of Phase 25.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked
  (its STATE/ROADMAP corruption bug avoided by not running `state advance-plan` / `phase complete`).

**Phase structure:**
- **25 — Shared Consumer-Support Extraction** (SHARE-01/02/03): DONE 2026-09-07 — new `kettle-consumer-support`
  module, transform delegates, zero regression on the existing Gradle delivery suite.
- **26 — Foundation Spikes: sbt/Mill Scope-Lock** (TSPIKE-01/02): DONE 2026-09-07 — `26-SPIKE-VERDICT.md`
  LOCKED sbt 1.x, NO-GO on the shadow-Maven-repo idea, Mill line for Phase 28 = 1.0.6.
- **27 — sbt Delivery** (SBT-01/02/03/04): `kettle-sbt-plugin`, one `addSbtPlugin` line, both Compile/Runtime
  classpaths, forked-subprocess isolation, cached, validated against real published Arrow.
- **28 — Mill Delivery** (MILL-01/02/03): `kettle-mill-plugin`, one trait mixin, both compileClasspath/
  runClasspath targets, `PathRef`-cached, validated against real published Arrow. IN PROGRESS 2026-09-08 —
  28-01 done (module scaffold + publish/classpath measurement harness; Open Questions 2/3 answered, MILL-01
  header-import path CLOSED); 28-02 done (real substitution mechanism, both targets wired, rung-3
  acceptance); 28-03 done (the phase's one genuinely open question CLOSED — Mill's persistent daemon does
  NOT defeat `Jvm.callProcess`'s isolation, measured architecturally identical to sbt's already-measured
  PASS); 28-04 done (MILL-02 three-run cache no-op MEASURED PASS; 28-RESEARCH Open Question 4 per-jar
  cache-granularity CLOSED — monolithic Task shape retained; measured finding that Mill's own Task-level
  cache, not just DerivedJarCache, drives the no-op); 28-05..06 remaining.
- **29 — scala-cli — Honest Answer** (SCALACLI-01): documented `scala-cli export --sbt|--mill` redirect,
  proven to actually work end-to-end.

## Performance Metrics

**Velocity:**
- Total plans completed: 19 (v1.3)
- Average duration: ~37 min (excludes 27-05's and 28-06's own gate-run wall-clocks, both dominated by
  sequential real-tool build time and/or environmental-hygiene diagnosis rather than implementation cost)
- Total execution time: ~843 min

**By Phase:**

| Phase | Plans | Total   | Avg/Plan |
|-------|-------|---------|----------|
| 25    | 3/3   | 33 min  | 11 min   |
| 26    | 5/5   | ~248 min | ~50 min |
| 27    | 5/5   | ~197 min | ~39 min |
| 28    | 6/6   | ~365 min | ~61 min |

**Recent Trend:**
- Last 5 plans: 28-02 (~55 min — 6 real Rule-1 bugs found and fixed via real Mill 1.0.6 compilation/execution,
  the most notable being `Jvm.callProcess`'s implicit `ctx` parameter needing explicit threading through a
  non-Task-block helper function; every fix landed within 1-2 iterations, no redesigns), 28-03 (~50 min —
  ZERO real-run deviations: the one fixture correction needed was caught by reading 28-02's own decision log
  before ever running a real Mill invocation, not discovered via a failing compile; both measurements
  (hostile-neighbor purity, fork-proof) passed on the first real run against genuine Mill 1.0.6), 28-04
  (~55 min — 2 real Rule-1 deviations found via real Mill 1.0.6 execution, the most notable being that Mill's
  OWN Task-level evaluator cache (not just DerivedJarCache) drives the warm-run no-op and required an
  explicit `mill clean` step to genuinely re-test the cold-cache negative control; the mandatory full-suite
  verification (25m17s) dominated this plan's wall-clock, not the fix-iteration cost), 28-05 (~70 min —
  ZERO deviations in the plan's own task logic; all disruption environmental, a fourth recurrence of the
  `ExternalLauncher.launch()` hang, surviving two rate-limit deaths of the executing session, fully diagnosed
  and resolved with zero real regression found), 28-06 (~90 min — the closing plan: gate-evidence authoring,
  a clean two-run sequential phase gate with NO hang this time (36m6s + 39m15s wall-clock, dominating the
  plan's own duration), one disclosed plan-authoring-bug correction (the 5-vs-6-plan miscount), hand-verified
  bookkeeping across all three tracked documents).
- Trend: 28-01..28-05 held a steady ~45-70 min/plan pace against real Mill 1.0.6, each landing its plan's core
  mechanism within 1-2 fix iterations with no redesigns; 28-02 and 28-04 each surfaced one genuine
  Mill-vs-sbt architectural difference via real execution, not documentation. 28-06's closing gate ran clean
  on the first attempt both times — a contrast with 27-05's/28-05's gate-run environmental hangs — suggesting
  the `ExternalLauncher.launch()` hang is genuinely intermittent (host-memory-pressure-correlated) rather than
  deterministic; the underlying design gap remains deliberately unfixed and out of v1.3's delivery-layer
  scope regardless.

*Updated after each plan completion*

## Accumulated Context

### Decisions

Full decision log lives in `.planning/PROJECT.md` (Key Decisions table). Recent decisions affecting v1.3:

- [Phase 28 / 28-06]: **the phase's one genuinely open architectural question (does Mill's own PERSISTENT
  daemon change the isolation picture from sbt's per-invocation model?) closes the phase gate with the same
  verdict 28-03 measured**: it does NOT — architecturally identical to sbt's already-measured PASS, no
  isolation-hardening owed. Cited directly in `28-GATE-EVIDENCE.md` §1 with the full weight the plan's own
  bar requires (not compressed to one line).
- [Phase 28 / 28-06]: the published artifact coordinate/publish rung (`publishM2Local-arg`,
  `dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT`), the `compileClasspath`/`runClasspath` override
  rung (two independent `T[Seq[PathRef]]` overrides, each `.dest`-rooted, guarded by a MILL-ONLY
  content-based `carriesTasty` already-derived check), the per-jar cache-decomposition decision (Rung 1,
  monolithic retained), and the measured Arrow sibling derive-vs-passthrough map (identical to Phase 27's sbt
  precedent — no Mill-specific classifier divergence) are all carried forward into `28-GATE-EVIDENCE.md` for
  Phase 29's planner to cite directly, per this plan's own stated purpose.
- [Phase 28 / 28-06]: frozen-boundary anchor `f8ab52b21d0af2b543da81424a406ff12e145812` derived from `git log`
  filtered on the WHOLE `.planning/phases/28-mill-delivery/` directory (never a single-file filter, the
  authoring-bug shape 26-05/27-05 both already disclosed and corrected) — `git diff --stat f8ab52b..HEAD` on
  all EIGHT frozen paths (the prior seven plus `kettle-sbt-plugin/src/main`, newly frozen since it predates
  Phase 28) is completely empty.
- [Phase 28 / 28-06]: **disclosed correction** — the plan's own literal acceptance text assumed Phase 28 was
  a 5-plan phase ("18 plans complete"), but `ls .planning/phases/28-mill-delivery/*-PLAN.md` confirms 6 real
  plans (28-01..28-06); the correct cumulative v1.3 total is 19 plans (3+5+5+6), used throughout
  ROADMAP.md/STATE.md instead of the plan's miscounted 18.

- Roadmap: 5 phases derived directly from research's proposed structure (shared extraction → foundation
  spikes → sbt → Mill → scala-cli-docs) — requirements mapped cleanly onto it with no adjustment needed.
- Frozen-engine boundary carried forward with NO exception this milestone (matching v1.2 Phases 23-24's
  precedent, stricter than the earlier Phase 20-22 pickler-boundary exceptions) — every new delivery layer is
  purely an out-of-process adapter over `kettle-consumer`'s existing CLI contract.
- Phase 26 (spikes) sequenced before Phase 27/28 (implementation) deliberately, mirroring v1.2 Phase 19's
  foundation-blocker discipline — sbt-major-split and shadow-repo feasibility are unmeasured going in.
- [Phase 25]: KotlinJarClassifier is a verbatim hoist of KettleDerivedJarTransform's classifier (reformatting + internal->public only), not a re-derivation; duplicate left in the transform until 25-03 wires delegation
- [Phase 25]: DerivedJarCache uses the (jarContentHash SHA-256, kettleVersion, scalaVersion) triple — same axes Gradle's transform keys on — with flat <hash>-<kettle>-<scala>.jar naming and temp-then-ATOMIC_MOVE writes; not wired into kettle-gradle-plugin (SHARE-03), exists for Phases 27/28
- [Phase 25 / 25-03]: SC2's "cache-key logic" half is satisfied by REUSABILITY (proven by SC4's on-disk round-trip), NOT by Gradle adoption — kettle-gradle-plugin deliberately keeps Gradle's own @CacheableTransform cache; there is no extractable duplicated cache-key code in the transform to replace
- [Phase 26 / 26-01]: a project-level `repositories {}` block makes Gradle ignore ALL settings-level dependencyResolutionManagement repos for that project, not just add to them — measured directly when the plan's own verbatim blocker-fix text (kettle-test-repo-only) broke compileKotlin; mavenCentral() must be repeated alongside any project-level repo addition
- [Phase 26 / 26-01]: sbt launcher 1.10.7 bootstraps its own runtime on Scala 2.12.20 while compiling a scalaVersion=3.8.4 scratch project without conflict — sbt's own implementation language and the project's build-definition language are independent axes
- [Phase 26 / 26-01]: whether sbt/coursier resolves a Gradle-published UNIQUE-VERSIONED snapshot from kettle.testRepo is still unmeasured (deferred to 26-02); SbtScratchProject.writeIsolationProbe's fallbackToolJars param (backed by the new kettleConsumerTool ground-truth configuration) is the documented fallback if that resolution fails
- [Phase 26 / 26-02]: sbt tool-classpath isolation MEASURED PASS — Pattern 1 (hidden `config("kettle-tool").hide` + genuine `Fork.java` subprocess) sufficed on the first real run; `extraProjects` (Pattern 2) is NOT needed for Phase 27's isolation mechanism (26-RESEARCH Open Question 1 answered)
- [Phase 26 / 26-02]: sbt genuinely resolved the Gradle-published UNIQUE-VERSIONED snapshot coordinate from `kettle.testRepo` directly — `usedFallback=false`; Phase 27 does not need a release-version publication requirement for this to work
- [Phase 26 / 26-02]: sbt's global-plugins directory under an explicit `-Dsbt.global.base` override is `<override>/plugins/`, not `<override>/<binVersion>/plugins/` — the binary-version segment is already baked into sbt's default global-base computation; measured via direct manual sbt reproduction
- [Phase 26 / 26-02]: a real, provably-loaded conflicting `org.ow2.asm:asm:7.0` global sbt plugin dependency changes neither the isolated classpath nor the forked-derivation outcome — direct evidence for Phase 27's SBT-03 "fork, don't shade" scoping
- [Phase 26 / 26-03]: sbt 1.x/2.x plugin artifacts MEASURED mutually incompatible, both sides live — sbt-1.x pin=1.10.7 scalaVersion=2.12.20, sbt-2.x pin=2.0.4 scalaVersion=3.8.4; neither leg environment-blocked, this environment bootstraps sbt 2.0.4 + Scala 3.8.4-for-sbt live over the network
- [Phase 26 / 26-03]: the real sbt-2.x-requested cross-suffix is `_sbt2_3`, NOT `_3_2.0` as research assumed — measured from a real `addSbtPlugin` resolution attempt's error output, corrects 26-RESEARCH
- [Phase 26 / 26-03]: RECOMMENDED LOCK — `v1.3 Phase 27 targets sbt 1.x only` (floor ~1.10.x, current head 1.12.0); sbt 2.x deferred to a later milestone; measured, not cited
- [Phase 26 / 26-03]: sbt 2.x's thin-client/server mode requires a short isolation-root path (macOS UNIX-domain-socket `sun_path` ~104-byte limit) — any future sbt-2.x-targeting probe must root its isolation dir under a short path (e.g. `/tmp`), not JUnit's default deep `@TempDir` tree
- [Phase 26 / 26-03]: sbt 2.x's new persistent build-value caching model requires task-value types to carry a sjsonnew `JsonFormat` (or an sbt-2.x/Scala-3-only opt-out) — a plugin source meant to compile byte-identically under both sbt majors must stick to trivially-serializable setting types (e.g. `String`)
- [Phase 26 / 26-04]: shadow-Maven-repo idea MEASURED NO-GO — wins cold (FC-2.1), hard-fails on a checksum-carrying mismatch (FC-2.2), and is invisible once the coordinate is warm-cached (FC-2.3, the decisive blocker for any real repeat-build workflow); Phases 27/28 each need their own classpath-task/target override, confirming the pattern 26-02/26-04 already used
- [Phase 26 / 26-04]: Mill line for Phase 28 DECIDED = 1.0.6 (not the installed 0.12.5) — the 1.x runClasspath-override idiom (repositoriesTask + Task{}/PathRef(Task.dest)) worked unmodified from the 26-01 template on a real bootstrap; Homebrew's installed mill (0.12.5) does not self-bootstrap other pinned versions, so Phase 28 must fetch com.lihaoyi:mill-dist:1.0.6 (the `-jvm` variant — the native-image mac-amd64 launcher aborts under Rosetta on this machine) itself, same as this probe did
- [Phase 26 / 26-05]: Phase 26 CLOSED — `26-SPIKE-VERDICT.md` LOCKED sbt 1.x (section 2 CONFIRMED), NO-GO on the shadow-Maven-repo idea (section 3), all seven SBT/MILL requirement IDs re-checked against sections 1-3 (section 4: SBT-02 needs-rewording — its sbt-2.x-caching clause is now dead text; MILL-01 harder — the deferred Mill-isolation question folds into its scope; MILL-02 easier — a measured-working PathRef/Task.dest template now exists; the rest unchanged); both Phase 27/28 confirmed independently well-scoped
- [Phase 26 / 26-05]: the plan's own `git diff --stat 8fcd9b2..HEAD` frozen-boundary anchor is a pre-existing authoring bug — `8fcd9b2` predates Phase 25's own execution (not just Phase 26's), so it non-emptily shows Phase 25's two new `kettle-consumer-support/src/main` files; the corrected anchor for "Phase 26 made zero production changes" is `589876b` (the last commit before Phase 26 began), confirmed byte-unchanged; documented rather than silently worked around, per `26-05-SUMMARY.md`
- [Phase 27 / 27-01]: the published `kettle-sbt-plugin` descriptor is a **Maven-POM** (not Ivy-XML — `publishMavenStyle := true` is honoured), coordinate `dev.kettle:kettle-sbt-plugin_2.12_1.0:0.1.0-SNAPSHOT`, at `build/kettle-test-repo/dev/kettle/kettle-sbt-plugin_2.12_1.0/0.1.0-SNAPSHOT/kettle-sbt-plugin-0.1.0-SNAPSHOT.pom`; POM `<dependencies>` = `scala-library`(provided) + `sbt`(provided) + `kettle-consumer-support`(compile), nothing else
- [Phase 27 / 27-01]: 27-RESEARCH Open Question 1 (the sbt plugin's own classpath is safe by construction) **CONFIRMED by measurement** — the published plugin's own `Compile / dependencyClasspath` (86 real entries) carries `kettle-consumer-support` and ZERO `kettle-consumer`/ASM/`kotlin-metadata-jvm`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model`/`kettle-metadata-frontend`/`tasty-core` entries; later plans' SBT-03 design does NOT need to change
- [Phase 27 / 27-01]: 27-RESEARCH Pitfall A (a bare `addSbtPlugin` line silently fails to resolve `kettle-consumer`) **CLOSED by measurement** — `KettlePlugin.projectSettings`' `resolvers ++=` injection makes a from-scratch consumer with no Kettle line in its own `build.sbt` resolve the hidden `kettle-tool` config (asm-9.10.1 + kotlin-metadata-jvm-2.4.0 + kettle-consumer + transitives); injected URL `file:/<repo>/kettle-sbt-plugin/../build/kettle-test-repo/` = `KettleBuildInfo.defaultToolRepo` (overridable by `KETTLE_TOOL_REPO` env / `kettle.tool.repo` sysprop)
- [Phase 27 / 27-01]: `kettle-sbt-plugin/build.sbt` needs its repo-dir as a `settingKey[File]` assigned from `(ThisBuild / baseDirectory).value / ".." / "build" / "kettle-test-repo"` — a plain top-level `lazy val kettleRepoDir: File = ... .value` does not compile (sbt `.value` is a setting/task-macro-only construct); this and one comment-word change are the only drift in `build.sbt`/`KettlePlugin.scala` from 27-01-PLAN's literal text, both transparently equivalent
- [Phase 27 / 27-01]: `SbtPluginFixture.publishOnce()` (real `sbt publish` of the REAL `kettle-sbt-plugin/` dir, persistent isolation under `build/kettle-sbt-isolation`, always publishes on first call per JVM) + `writeConsumer()`/`publishedPomOrIvy()` are the canonical Phase 27 harness for 27-02..05; one `sbt publish` costs ~1–2 min warm
- [Phase 27 / 27-02]: overriding `config / dependencyClasspath` (the plan's primary non-cyclic form) loads clean under real sbt 1.10.7 with NO cyclic-reference error and correctly feeds `compile` — but does NOT reach a real `sbt run`'s forked classpath, because `run`'s fork task depends on `fullClasspathAsJars` -> `dependencyClasspathAsJars`, a SEPARATE task pair reading `externalDependencyClasspath` + `managedClasspath` directly (measured via `inspect tree Runtime / run` after a real acceptance run failed with `NoClassDefFoundError`); the correct single override point covering `compile`+`run`+`test` is `config / managedClasspath`, constructed fresh via `Classpaths.managedJars(config, classpathTypes.value, update.value)` — still non-cyclic (no `.value` on itself)
- [Phase 27 / 27-02]: Scala-from-Kotlin call forms for `kettle-consumer-support` MEASURED: `KotlinJarClassifier.INSTANCE.carriesKotlinMetadata`/`.isKotlinRuntimeJar` (bare `KotlinJarClassifier.x` does not resolve); `DerivedJarCache.Companion.contentHash` needs an explicit `val c: DerivedJarCache.Companion = DerivedJarCache.Companion` local binding first (bare `DerivedJarCache.Companion.contentHash(f)` is an ambiguous-reference compile error — Kotlin's companion mirrors as both a value and a nested class of the same name under scalac 2.12); `Attributed[File].map` exists on sbt 1.10.7, no `Attributed.blank` fallback needed
- [Phase 27 / 27-02]: SBT-01 (classpath substitution on BOTH Compile and Runtime) is real, measured, and PASSING — `SbtPluginSubstitutionTest`: derived `.tasty`-carrying jar present (content-identified) and original plain jar absent on both scopes, `kotlin-stdlib` byte-identical pass-through, zero tool-leak hits, a TASTY-only `compile`, and a real forked-JVM `run` printing `KETTLE-SBT-RUN=8` plus ConsumerMain's own `Kettle: derived ` banner; verbatim `SBT-01 both-scope substitution + rung-3 execution: PASS` recorded in evidence
- [Phase 27 / 27-03]: SBT-02's no-op is proven via a byte-identical mtime on the warm run (direct proof the derived-jar file was never rewritten) plus a separate cache-root-deleted control run showing a genuinely fresh mtime with identical SHA-256 content (deterministic re-derivation) — the log/timestamp method the requirement mandates, not wall-clock-speed inference
- [Phase 27 / 27-03]: SBT-03's decisive proof that derivation runs out-of-process is a `Class.forName`-based `kettleForkProof` sbt task run from sbt's OWN build classloader — `ConsumerMain`/`kotlin-metadata-jvm` are NOT loadable there even in the same sbt session that just produced a real derived jar via `compile`, which is a stronger and more direct proof than timing or classloader-identity heuristics
- [Phase 27 / 27-04]: Real published `io.arrow-kt:arrow-core-jvm:2.2.3` derives and executes correctly through the sbt plugin exactly as the v1.2 Gradle precedent does — byte-identical `KETTLE-SBT-ARROW=...` output confirms delivery-layer parity between the two build tools for a real third-party library, not just the synthetic fixture jars SBT-01..03 use
- [Phase 27 / 27-05]: `ExternalLauncher.launch()` (Phase 26 test-harness code) has a real, previously-undiscovered bug — it reads a child process's combined stdout/stderr stream to EOF BEFORE calling `waitFor(timeoutMinutes)`, so a child that hangs without closing its output pipe defeats the intended timeout entirely; deferred (not fixed) as out of SBT-01..04's scope, recorded for a future harness-hygiene pass
- [Phase 27 / 27-05]: this repo's test suites leak child subprocesses (sbt-launch.jar instances, Gradle TestKit daemons) whenever a test JVM is killed or dies uncleanly (e.g. an executor hitting a rate limit mid-run) — orphans accumulate silently across a long working session and can exhaust host memory badly enough to hang or flake unrelated later test runs; worth a periodic `pkill -f sbt-launch.jar` / Gradle-daemon sweep during any long autonomous session that runs many test suites back-to-back
- [Phase 28 / 28-01]: real Mill 1.0.6's `CoursierModule.repositories` signature is `Task.Simple[Seq[String]]` (repository URL/coordinate strings), NOT `Seq[coursier.Repository]` as 28-RESEARCH's plugin-authoring skeleton assumed — measured via a real compile failure ("Found: Seq[String | coursier.maven.MavenRepository] / Required: Task.Simple[Seq[String]]"); both `kettle-mill-plugin/build.mill` and `KettleModule.scala`'s override were corrected to append plain URL strings instead of `coursier.maven.MavenRepository(...)` values
- [Phase 28 / 28-01]: the root `object \`package\`` Mill module-shape (28-RESEARCH's Fallback Ladder Rung 1) compiled AND published on the first real Mill 1.0.6 run — no escalation to a named-module rung was needed; its DEFAULT `artifactName` is the empty string (derived from empty `millModuleSegments`), so an explicit `def artifactName = "kettle-mill-plugin"` is REQUIRED, mirroring `kettle-sbt-plugin/build.sbt`'s `name := "kettle-sbt-plugin"`
- [Phase 28 / 28-01]: 28-RESEARCH Open Question 3 (the Mill plugin's own classpath is safe by construction) **CONFIRMED by measurement** — the published plugin's own `compileClasspath` carries `kettle-consumer-support` and ZERO `kettle-consumer`(≠`-support`)/ASM/`kotlin-metadata-jvm`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model`/`kettle-metadata-frontend`/`tasty-core` entries; later plans' isolation design does NOT need to change
- [Phase 28 / 28-01]: 28-RESEARCH Open Question 2 (which Mill publish mechanism produces a consumer-resolvable artifact) **answered: `publishM2Local --m2RepoPath <path>`**, the plan's Rung 1, worked on the very first real run — measured coordinate `dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT` (Mill's `platformSuffix = "_mill1"` plus a Scala-3 binary-version `_3` suffix, the first of the plan's two named possibilities)
- [Phase 28 / 28-01]: MILL-01's header-import path **CLOSED by measurement** — a from-scratch Mill consumer whose `build.mill` carries exactly one `//| mvnDeps` header, one `//| repositories` header (needed ONLY because the plugin is published to a local `file://` repo for testing, the direct Mill analogue of `SbtPluginFixture`'s `resolvers +=` line), one `import dev.kettle.mill.KettleModule` and one `KettleModule` mixin resolves `probe.kettleToolClasspath` to a list containing `asm`, `kotlin-metadata-jvm` and `kettle-consumer`, all present
- [Phase 28 / 28-01]: `MillPluginFixture.publishOnce()` (real Mill publish of the REAL `kettle-mill-plugin/` dir, persistent isolation under `build/kettle-mill-isolation`, always publishes on first call per JVM, 3-rung ladder) + `writeConsumer()`/`showJsonEntries()` are the canonical Phase 28 harness for 28-02..05; one `publishOnce()` costs ~24-36s
- [Phase 28 / 28-02]: `mill.util.Jvm.callProcess`'s implicit `ctx: mill.api.TaskCtx` parameter cannot rely on its own default (`Task.ctx()`) when called from a plain function outside a `Task{...}` block — real Mill 1.0.6 rejects it with "Task.ctx() / Task.* APIs can only be used within a Task{...} block"; fixed by threading an explicit `ctx: mill.api.TaskCtx` parameter through `KettleClasspathOverride.substitute` and supplying it via a second parameter list (`)(using ctx)`) — the real compiler's own signature-echo error confirmed `ctx` cannot be passed as a named argument
- [Phase 28 / 28-02]: the `log` parameter's real type is `mill.api.daemon.Logger` (obtained via `Task.log`) — no bare `mill.api.Logger` class exists in real Mill 1.0.6
- [Phase 28 / 28-02]: `KettleClasspathOverride.substitute`'s `roots` (ConsumerMain's `classpathRoot` args, the FULL original classpath) must be filtered to paths that genuinely exist on disk — Mill's `compileClasspath` can carry a `PathRef` to a directory (e.g. `compile-resources`) it never actually creates when a module has no resources, and `ConsumerMain`'s `ClasspathIndex.tocOf` opens any non-directory root as a `ZipFile` unconditionally, throwing `NoSuchFileException` on a genuinely absent path — sbt's classpath entries are always pre-created directories/jars so `kettle-sbt-plugin`'s sister override never needed this guard (a genuine Mill-vs-sbt difference, not a latent sbt bug)
- [Phase 28 / 28-02]: `mill show <module>.compileClasspath`/`.runClasspath`'s JSON array entries are Mill's own `PathRef` serialization (`ref:v0:<hash>:<path>` / `qref:v1:<hash>:<path>`), NOT bare filesystem paths — a naive `File(rawEntry)` is silently never a valid file; `MillPluginFixture.resolveClasspathPaths` (new) strips the ref/hash prefix before any `File`/`ZipFile`-based content inspection
- [Phase 28 / 28-02]: MILL-01 (classpath substitution on BOTH `compileClasspath` and `runClasspath`) is real, measured, and PASSING — `MillPluginSubstitutionTest`: derived `.tasty`-carrying jar present (content-identified, each `PathRef` rooted in a `.dest` dir) and original plain jar absent on both targets, `kotlin-stdlib` byte-identical pass-through across targets, zero tool-leak/`tasty-core` hits, a TASTY-only `probe.compile`, and a real forked-JVM `probe.run` printing `KETTLE-MILL-RUN=8` plus ConsumerMain's own `Kettle: derived ` banner; verbatim `MILL-01 both-target substitution + rung-3 execution: PASS` recorded in evidence
- [Phase 28 / 28-02]: the content-based already-derived guard (`carriesTasty`, a `.tasty`-zip-entry check) in `KettleClasspathOverride` is MILL-ONLY and load-bearing, not defensive scaffolding — unlike sbt's single shared `managedClasspath` override point (27-02) feeding `compile`+`run`+`test` through ONE substitution pass, Mill's `compileClasspath`/`runClasspath` are two fully independent overrides; a Kettle-derived jar still carries the original `@Metadata`, so `carriesKotlinMetadata` alone would return `true` for it and a naive second pass would genuinely re-derive an already-derived jar
- [Phase 28 / 28-03]: **the phase's one genuinely open architectural question is CLOSED — Mill's persistent daemon does NOT defeat `Jvm.callProcess`'s subprocess isolation**, measured with a real hostile-neighboring sibling module across TWO invocations sharing one `MILL_HOME` (same daemon) and a decisive fork-proof from a THIRD invocation against a daemon that just performed a real derivation — architecturally identical to sbt's already-measured PASS (26-SPIKE-VERDICT.md section 1), not a weaker guarantee requiring a different mechanism; `kettle-mill-plugin`'s existing 28-02 substitution mechanism needs no isolation-hardening
- [Phase 28 / 28-03]: a `Class.forName`-based probe Task defined directly in a consumer's own `build.mill` (`kettleForkProof: T[String]`), invoked via `mill show <module>.kettleForkProof` from a SEPARATE `mill` invocation sharing the SAME `MILL_HOME` as a prior invocation that already performed a real derivation, is the Mill-daemon analogue of SBT-03's `kettleForkProof` sbt task — `Kettle: derived ` (produced by the FIRST invocation's genuine subprocess) plus `consumerMain=absent kotlinMetadata=absent` (measured by the SECOND invocation against the SAME daemon) together form the decisive cross-invocation proof
- [Phase 28 / 28-04]: MILL-02 (three-run cache no-op) is real, measured, and PASSING — `MillPluginCacheNoOpTest`: run 1 (cold) genuinely derives, run 2 (warm, identical everything) leaves the cached entry's mtime/SHA-256 byte-identical, run 3 (cache root deleted, plus a forced `mill clean probe.runClasspath`) genuinely re-derives under the SAME `(hash, kettleVersion, scalaVersion)` filename; verbatim `MILL-02 second consecutive build is a no-op: PASS` recorded in evidence
- [Phase 28 / 28-04]: **MEASURED FINDING closing 28-RESEARCH Pitfall 6** — Mill's OWN disk-based, project-scoped Task-level evaluator cache (persisted in `out/` across separate `--no-daemon` invocations of the SAME `projectDir`) skips re-executing the `compileClasspath`/`runClasspath` override `Task` body ENTIRELY on an unchanged warm run — one layer ABOVE `DerivedJarCache`, which is only ever consulted if Mill's own cache decides the surrounding Task must re-run at all; this is a genuine Mill-vs-sbt architectural difference (sbt has no equivalent disk-persistent whole-Task skip for this override)
- [Phase 28 / 28-04]: a bare re-run of the SAME `mill show <target>` command is NOT sufficient to force genuine Task re-evaluation across separate `--no-daemon` invocations of the same `projectDir` when the variable under test (e.g. `KETTLE_CACHE_DIR`, a plain `sys.env` read inside the Task body) is invisible to Mill's own Task-input hashing — `mill clean <target>` (a real Mill task, confirmed via `mill --help`, not a flag) is required first to force the Task to genuinely re-execute; this is now the canonical Phase 28 pattern for any future test needing to re-test an env-var-driven override across repeat invocations
- [Phase 28 / 28-04]: 28-RESEARCH Open Question 4 (per-jar cache-granularity) **CLOSED: Rung 1 fired, the monolithic `compileClasspath`/`runClasspath` Task shape from 28-02 is RETAINED** — Mill's own Task-level cache already skips the WHOLE override Task on an unchanged build (see above), so a per-jar `Task.traverse` decomposition would only matter when the Task DOES re-run, and `DerivedJarCache` already gives already-processed entries an instant hit regardless of Task shape in that case; recorded in-source in `KettleClasspathOverride`'s own scaladoc

### Pending Todos

None yet.

### Blockers/Concerns

- **RESOLVED** (was: sbt/Mill mechanisms were assumed from research/documentation alone, unmeasured — the
  reason Phase 26 existed in the first place).
  All four of Phase 26's foundational unknowns are now MEASURED and recorded in
  `26-SPIKE-VERDICT.md`: tool-classpath isolation is PASS (hidden Ivy `config("kettle-tool").hide` + a
  genuine `Fork.java` subprocess, `extraProjects` not needed, hostile-neighbor control PASS); sbt
  major-version scope is CONFIRMED mutually incompatible with `LOCKED: v1.3 Phase 27 targets sbt 1.x`
  (both majors measured live, neither environment-blocked); the shadow-Maven-repo idea is NO-GO (coursier's
  per-coordinate stickiness once warm-cached, plus a checksum hard-fail on any mismatch); the Mill line for
  Phase 28 is DECIDED = 1.0.6 with a working `runClasspath` override. Phase 27 (sbt Delivery) can begin
  planning directly from the verdict document without re-measuring anything.
- **RESOLVED** (Phase 28, 28-03): the Mill-isolation question — does a forked `os.proc`/`Jvm.callProcess`
  invocation of `ConsumerMain` from a Mill task keep ASM/`kotlin-metadata-jvm` out of the Mill daemon's
  classloader, given a conflicting version present as another module's `mvnDeps`, AND given Mill's own
  PERSISTENT daemon across separate CLI invocations (unlike sbt's per-invocation model)? **CLOSED: it does
  hold.** `MillPluginHostileNeighborTest` Test A: a real, provably-resolved conflicting `org.ow2.asm:asm:7.0`
  on a sibling `hostile` module across two invocations sharing one `MILL_HOME` (same persistent daemon)
  leaves the `KettleModule`-mixed `probe` module's classpaths tool-clean and substitution intact. Test B: a
  THIRD invocation against a daemon that just performed a real derivation still cannot load
  `ConsumerMain`/`kotlin-metadata-jvm` from that daemon's own classloader. Measured architecturally identical
  to sbt's already-measured PASS (26-SPIKE-VERDICT.md section 1) — Mill's persistent daemon does NOT change
  the isolation picture. The phase's one genuinely open question going in is now closed one way (no
  isolation gap), not the other.
- Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin per research (one
  skeptical counter-signal found); noted for awareness, not treated as a scope blocker.
- **RESOLVED** (Phase 27, 27-01): 27-RESEARCH Open Question 1 (whether the sbt plugin's own classpath is
  safe by construction) — CONFIRMED by measurement, the published plugin's own 86-entry
  `Compile / dependencyClasspath` carries `kettle-consumer-support` and zero tool-leak entries.
- **New environmental hygiene concern surfaced by Phase 27's close (27-05, not a Kettle code defect, carry
  forward to any future long autonomous session):** this repo's test harness leaks child subprocesses
  (orphaned `sbt-launch.jar` instances, Gradle TestKit daemons) whenever a test JVM is killed or dies
  uncleanly — accumulated 14 orphans across one day's Phase 26/27 test runs, driving host free memory down
  to ~72MB/16GB and causing both a genuine subprocess hang (a `readText()`-before-`waitFor(timeout)` gap in
  `ExternalLauncher.launch()`, also newly recorded as a deferred harness bug) and a `@TempDir`-cleanup flake.
  Both fully resolved this close; recommend a periodic orphan sweep during any future session running many
  sequential test suites.

## Session Continuity

Last session: 2026-09-09T10:55:00.000Z
Resume file: None
Stopped at: Completed 28-06-PLAN.md — Phase 28 (Mill Delivery) CLOSED. `28-GATE-EVIDENCE.md` written (3
tasks/commits: `9360c60` gate document, `8b96d07` phase-gate results + frozen-boundary verification, plus
this bookkeeping commit). **MILL-01/02/03 Validated** — the ONLY requirement IDs Phase 28 ticks. Frozen
EIGHT-path boundary confirmed byte-unchanged against anchor `f8ab52b` (derived from `git log` on the whole
phase directory, sanity-checked against Phase 27's own close commit `53e7a30`). Phase gate green on the
FIRST attempt both times: spike suite `BUILD SUCCESSFUL in 36m 6s` (28/28), full suite `BUILD SUCCESSFUL in
39m 15s` (26 classes / 57 tests / 0 failures / 0 errors). One idle orphaned sbt 2.x server process
(pre-existing Phase 26 test artifact) killed before and after the gate as routine hygiene — no genuine hang
this time. 28 cosmetically-regenerated Phase 26/27/28 evidence files reverted via `git checkout`. Disclosed
correction: the plan's own literal text assumed a 5-plan phase ("18 plans complete"); the real count is 6
plans (28-01..28-06), true v1.3 cumulative total 19 plans (3+5+5+6) used throughout instead. An unrelated,
concurrently-modified `examples/` directory (new `examples/consumer-showcase/`, modified `examples/README.md`)
was observed with timestamps overlapping this plan's own test runs — left untouched, not staged, flagged for
awareness of a possible concurrent session in this same checkout. Zero production code changed — this plan
is documentation and bookkeeping only. v1.3 now 4/5 phases, 19/19 plans complete. Next: Phase 29 (scala-cli
— Honest Answer), depending on both Phase 27's `kettle-sbt-plugin` and Phase 28's `kettle-mill-plugin` — both
now real, published, and proven end-to-end delivery layers.
