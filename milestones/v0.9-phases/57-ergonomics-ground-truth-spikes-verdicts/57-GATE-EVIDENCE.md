# Phase 57 Gate Evidence — Ergonomics Ground-Truth Spikes & Verdicts

**Measured:** 2026-09-28 (plans 57-01, 57-02, 57-03 built the three probes/ground-truth; this plan, 57-04,
is the CLOSING plan and ran the both-legs gate) · **Requirements:** METALS-01, DELIVER-02, SCALACLI-02 ·
**Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Kotlin 2.4.0, Scala 3 matrix: default/latest
3.9.0 + LTS 3.3.8.

This is Phase 57's designated closing-plan gate (57-04), backing all four of `ROADMAP.md`'s "#### Phase 57"
success criteria. Plan commits: `dbc4b121`/`52527c10`/`8a34d09a` (57-01), `19891297`/`676e1a97`/`b80cbc6f`
(57-02), `2ff3ce38`/`845ac6db` (57-03), `0ae54158` (57-04 Task 1, `57-VERDICT.md`). Every quoted line below
comes from a committed evidence file, this plan's own gate run's JUnit XML/log output, or `git`
output — never a paraphrase presented as measurement.

Phase 57 is a spike phase. Its deliverable is four measured verdicts, and a NO-GO in any of them is a
complete, accepted outcome (see `57-VERDICT.md`'s own header note). Read `## Bookkeeping call` at the end
for what the measured verdicts mean for METALS-01/DELIVER-02/SCALACLI-02.

---

## SC1 — BSP-export probe, per-layer verdict

**ROADMAP criterion (verbatim):**

> A real BSP-export probe (sbt `bloopInstall`/`--client`, Mill `mill.bsp`) records, per delivery layer,
> whether `KettleClasspathOverride`'s substitution is visible on that tool's own BSP-export path — a
> written GO/NO-GO verdict per layer, implemented only where GO.

All three layers were probed against real tools (real sbt 1.10.7 + sbt-bloop 2.0.18, real Mill 1.0.6 over a
live `--bsp` JSON-RPC session) with a VISIBLE positive control on each (`BSP-SBT-CONTROL-COMPILE-CLASSPATH:
VISIBLE`, `BSP-MILL-CONTROL-COMPILE-CLASSPATH: VISIBLE`), and each carries a written verdict in
`57-VERDICT.md` §1:

- **1a. sbt native BSP:** `**Verdict (sbt native BSP): GO (already propagates, no code needed)**`
- **1b. sbt Bloop:** `**Verdict (sbt Bloop): GO (already propagates, no code needed)**`
- **1c. Mill BSP:** `**Verdict (Mill BSP): NO-GO**`

"Implemented only where GO" is satisfied: both GO layers required zero implementation (VISIBLE means the
substitution already reaches the BSP export path through the existing classpath-task override — nothing to
build), and the one NO-GO layer has no tool-supported hook evidenced (`BSP-MILL-TASK: none-listed`), so
nothing was implemented there either, per this phase's own frozen boundary (`57-CONTEXT.md`).

Phase 57's own three new probe tests reproduce these classifications on a real, executed run as part of
this plan's own gate (see `## Gate` below): `SbtBspExportProbeTest` and `MillBspExportProbeTest` both PASSED
on both Scala legs.

### Verdict: PASS

---

## SC2 — Zinc recompile set on a real multi-file sbt consumer

**ROADMAP criterion (verbatim):**

> A real multi-file sbt consumer project measures Zinc's own incremental-compilation recompile set after a
> one-class dependency-version bump, with the observable being Zinc's own recompiled-file/analysis output,
> not build success alone.

Measured on BOTH legs of the probe (a real Kettle-wired 4-source sbt consumer AND an identical-layout
no-Kettle control consumer), via the required `.tasty`/`.class` mtime-diff observable plus a secondary Zinc
debug-log excerpt, recorded in `57-VERDICT.md` §2 and `evidence/57-03-zinc-recompile-set.txt`:

```
ZINC-KETTLE-BUMP-RECOMPILED: DirectUser, LedgerUser
ZINC-CONTROL-BUMP-RECOMPILED: DirectUser, LedgerUser
ZINC-KETTLE-EXTRA-VS-CONTROL: (none)
ZINC-VERDICT: GO
```

The Zinc log itself (not build success) is what the criterion asks to be the observable, and it is quoted in
`57-VERDICT.md` §2 — the `IncrementalCompile`/`initialChanges`/`compiling N Scala sources` excerpt, not
merely a `BUILD SUCCESSFUL` line. `SbtZincRecompileSetProbeTest` PASSED on both Scala legs in this plan's own
gate run.

### Verdict: PASS

---

## SC3 — Fresh, dated scala-cli check

**ROADMAP criterion (verbatim):**

> A fresh, dated check of scala-cli's current release records whether a post-resolution extension point now
> exists; absent one, SCALACLI-02 stays explicitly out of scope with the check's date recorded.

`evidence/57-02-scalacli-release-check.txt` records `SCALACLI-CHECK-DATE: 2026-09-28`, which matches this
closing plan's own execution date (`date -u +%Y-%m-%d` on 2026-09-28) — Task 1's step 0 freshness check
found no date mismatch, so no re-fetch was needed. The check reviewed every scala-cli release from v1.12.2
through the current latest (v1.17.1), local `scala-cli --help-full`, and both the `cli-options`/`directives`
reference docs, examining the one new candidate (`--sloth`/`--sloth-agent`) against a precise definition and
rejecting it (not a third-party-pluggable hook). Recorded verdict:

```
SCALACLI-POST-RESOLUTION-EXTENSION-POINT: none-found
SCALACLI-VERDICT: NO-GO (stays out of scope)
```

### Verdict: PASS

---

## SC4 — Two-interface-bound erasure ground truth, method and class level

**ROADMAP criterion (verbatim):**

> A real kotlinc-compiled, `javap`-dumped erasure descriptor for a genuine two-interface-bound method-level
> and class-level type parameter is recorded as ground truth (feeding Phases 59-60), with zero BOUNDS-shaped
> mapper/emitter code written in this phase.

Both shapes' descriptors are recorded in `57-VERDICT.md` §4 (method level: `MethodAB`/`MethodBA`/mixed/
F-bound; class level: `ClassAB`/`ClassBA` ctor/field/getter/echo), cross-checked against two real kotlinc
versions (2.0.21, 2.4.0) with `BOUNDS-CROSS-VERSION-AGREEMENT: yes`, plus a dotc reference showing a real,
measured order-dependence divergence (`DOTC-DIVERGES-FROM-KOTLINC: yes`).

The frozen-boundary emptiness for the four mapper/emitter files (`JvmErasure.kt`, `JvmDescriptors.kt`,
`KotlinToScala3Mapper.kt`, `Scala3TreePickler.kt`), attribution-filtered to Phase 57's own nine commits
(57-01/57-02/57-03/57-04), is confirmed below in `## Frozen boundary` — zero BOUNDS-shaped code was written
by any Phase 57 plan. (The raw, unfiltered `git diff` over the full closing-time commit range is NOT empty
for `KotlinToScala3Mapper.kt`; see `## Frozen boundary` and `## New findings` for why that is a real,
disclosed, out-of-phase finding and not a Phase 57 violation.)

### Verdict: PASS

---

## Gate

```
KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh
```

`KETTLE_GATE_ALLOW_DIRTY=1` was required and is disclosed here rather than silently used: concurrent Phase
58/59 executors kept the main working tree legitimately dirty throughout this plan's own execution window
(their own uncommitted, in-progress edits — this plan's own file list has zero overlap with them, confirmed
throughout by `git status`/`git diff --cached --name-only` checks before every commit this plan made). The
gate's worktrees are cut from `HEAD` regardless of working-tree dirtiness, so this does not affect what was
tested.

**HEAD the worktrees were cut from:** `8eaae6a1` (immediately after this plan's own `0ae54158` commit,
i.e. `57-VERDICT.md` was committed first, per this task's own step 1 instruction).

**Both legs, real `./gradlew check --rerun-tasks --max-workers=5`, run to completion:**

```
leg=lts     scala=3.3.8  verdict=FAIL  duration=1h22m19s  (BUILD FAILED, 134 actionable tasks: 134 executed)
leg=latest  scala=3.9.0  verdict=FAIL  duration=1h22m48s  (BUILD FAILED, 134 actionable tasks: 134 executed)
```

**Operational note on how this was captured.** The gate's own top-level orchestrator process (the `wait`+
summary-writing part of `scripts/blanket-gate.sh`) was itself interrupted by an unrelated session
interruption partway through the run; its two per-leg supervise subshells (independent background jobs,
per the script's own `set -m` design) were unaffected and ran to real completion, writing their own
`.gate-worktrees/logs/{lts,latest}.status`/`.end` files (both `status=1`, ending
`2026-09-28T16:29:12Z`/`2026-09-28T16:29:41Z` UTC) — confirmed by the real, growing log files and `ps aux`
showing zero remaining `gradlew`/`blanket-gate.sh` processes once both legs' Gradle daemons had gone idle.
Since the script's own final `OVERALL`/`summary.txt` write and worktree-cleanup step never ran, this gate
evidence's numbers below are read directly from each leg's own `.log` file and its worktree's real JUnit
XML (`build/test-results/test/*.xml`) — the same underlying artifacts `scripts/blanket-gate.sh` itself would
have summarized — rather than from `summary.txt`, which still holds a stale 2026-09-25 run and was not
touched by this plan. Both `.gate-worktrees/{latest,lts}` worktrees were then removed by hand
(`git worktree remove --force`) after their JUnit XML was read, matching the state the script's own
cleanup step would have left behind.

**The one failing task on each leg, and nothing else:**

```
$ grep -n "^> Task .*FAILED" .gate-worktrees/logs/latest.log
> Task :kettle-compiler-plugin:test FAILED
$ grep -n "^> Task .*FAILED" .gate-worktrees/logs/lts.log
> Task :kettle-compiler-plugin:test FAILED
```

Per-module JUnit XML counts, both legs (read from each worktree's own `build/test-results/test/*.xml`
before removal):

**Default/latest leg (Scala 3.9.0):**

```
kettle-model:test               139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test               282 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test        540 tests, 0 failures, 0 errors, 0 skipped
kettle-runtime:test               17 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test      532 tests, 4 failures, 0 errors, 0 skipped
kettle-testkit:test              246 tests, 0 failures, 0 errors, 1 skipped
kettle-consumer:test              40 tests, 0 failures, 0 errors, 0 skipped
kettle-gradle-plugin:test         68 tests, 0 failures, 0 errors, 0 skipped
kettle-metadata-frontend:test     93 tests, 0 failures, 0 errors, 0 skipped
```

**LTS leg (Scala 3.3.8, confirmed via `-PscalaTestVersion=3.3.8` on the `lts` leg invocation):**

```
kettle-model:test               139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test               282 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test        540 tests, 0 failures, 0 errors, 0 skipped
kettle-runtime:test               17 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test      532 tests, 4 failures, 0 errors, 3 skipped
kettle-testkit:test              246 tests, 0 failures, 0 errors, 1 skipped
kettle-consumer:test              40 tests, 0 failures, 0 errors, 0 skipped
kettle-gradle-plugin:test         68 tests, 0 failures, 0 errors, 0 skipped
kettle-metadata-frontend:test     93 tests, 0 failures, 0 errors, 0 skipped
```

**Phase 57's own three new probe tests — green on BOTH legs** (from `kettle-gradle-plugin:test`'s own JUnit
XML / log, no `<failure>`/`<error>` child on either leg):

```
SbtBspExportProbeTest > sbt native BSP export and sbt-bloop's bloopInstall export are each classified
  for Kettle substitution visibility(Path) PASSED
MillBspExportProbeTest > a real Mill BSP session is classified for Kettle substitution visibility,
  cross-checked against compileClasspath(Path) PASSED
SbtZincRecompileSetProbeTest > Zinc's own recompile set after a one-class dependency bump is measured
  on a Kettle leg and a no-Kettle control leg(Path) PASSED
```

**The 4 failures, identical on both legs, classified.** All 4 are in `kettle-compiler-plugin:test`, exactly
two tests each in `DifferentialEquivalenceTest` and `NestedClassifierDifferentialTest`:

```
DifferentialEquivalenceTest > the IR oracle and the metadata front-end produce structurally equal
  KModules for the same compile() FAILED
    java.lang.AssertionError: metadata-path KModule diverges from the IR-oracle KModule
DifferentialEquivalenceTest > per-construct attribution -- each of the five locked rung-3 constructs
  matches independently() FAILED
    org.opentest4j.AssertionFailedError: class EnglishGreeter diverges between the IR oracle and the
    metadata path (KClassDecl inequality on a locked construct)
NestedClassifierDifferentialTest > the IR oracle and the metadata front-end produce structurally equal
  KModules for the same compile() FAILED
NestedClassifierDifferentialTest > per-construct attribution -- Node's own nested Impl, Wrapper's
  nested-supertype, and both Tree leaves match independently() FAILED
```

**Classification: PRE-EXISTING regression from an out-of-phase commit, NOT attributable to any Phase 57
plan, and already being fixed by Phase 59 plan 59-01.** Commit `8ff33b52`
("fix(mapper): sort type-param bounds class-first, matching kotlinc erasure order") landed directly in this
session — chronologically AFTER 57-01/57-02/57-03's own execution commits but BEFORE this closing plan —
outside any Phase 57 plan's own task list. It consumed this very phase's own §4 ground truth
(`BOUNDS-ERASURE-RULE`, `57-VERDICT.md` §4) to fix the IR-plugin-path front-end's bound ordering
(`IrModuleExtractor.kt`, `KotlinToScala3Mapper.kt`), but only patched that ONE front-end — the separate
metadata/consumer-path front-end was not touched, so the two front-ends now disagree on interface-bound
ordering for the two differential-oracle fixtures these tests compare, which is exactly what
`DifferentialEquivalenceTest`/`NestedClassifierDifferentialTest` exist to catch. This is a real, genuine,
reproducible finding — not a flake, not something a re-run would clear — and it is Phase 59's own
`59-01` plan's job to fix (Phase 59, not yet executed at the time of this gate, already has `59-CONTEXT.md`
committed naming `8ff33b52` explicitly as a partial fix this exact gap motivates completing).

This finding does NOT invalidate SC4's own guarantee. SC4 requires zero BOUNDS-shaped mapper/emitter code
written IN THIS PHASE (true — `8ff33b52` is not a Phase 57 commit) and the recorded ground truth to be real
(true — the ground truth is exactly what `8ff33b52` correctly used). Golden-byte / round-trip regression
scope is independently confirmed unaffected: `kettle-tasty-emitter:test` (540 tests, includes the module's
own golden/round-trip fixture suite) shows 0 failures on both legs, and `kettle-mapper:test` (282 tests) also
shows 0 failures on both legs — the divergence is confined to the two named differential-oracle test classes
that directly compare the IR-path and metadata-path front-ends against each other, not to any golden-byte
fixture.

**No re-run was performed** for this classification, since the failure is a real, deterministic code
disagreement (not flaky/environmental) — re-running would reproduce the identical result. This matches the
plan's own instruction to classify rather than retry-away a real, attributable failure, and to disclose (not
fix) an out-of-scope finding.

**Cleanup confirmed:** `git worktree list` shows only the main worktree plus two unrelated worktrees this
plan never created or touched (`kettle-lts`, `.claude/worktrees/agent-a11cad7520f52a5f4` — both belong to
other concurrent sessions); `git status --porcelain` on the main tree shows only the four pre-existing,
unrelated dirty files disclosed in `## New findings` below (none of them this plan's own content).

### GATE-VERDICT: real, both legs FAIL for a single, fully-classified, pre-existing, out-of-phase reason;
### Phase 57's own three new tests are green on both legs.

---

## Frozen boundary

**Raw, unfiltered range is NOT phase-57-exclusive.** `BASE` (the commit before 57-01's first real execution
commit) is `22a627dd066e32510c939455fd0aee13e5b1f1a5`. At this plan's own closing time,
`git log --oneline $BASE..HEAD` contains **60 commits**, of which only **9** are Phase 57's own
(`dbc4b121`, `52527c10`, `8a34d09a` — 57-01; `19891297`, `676e1a97`, `b80cbc6f` — 57-02; `2ff3ce38`,
`845ac6db` — 57-03; `0ae54158` — 57-04 Task 1). The other **51** are concurrent, unrelated work from Phase
58 (Contained Mapper & Consumer-Path Fixes, already executing) and Phase 59 (context/research/validation
docs, not yet executing code) landing on the same branch during this plan's own execution window — this
repo's Phase 57/58/59 plans are explicitly parallel-safe by ROADMAP design, and per this plan's own governing
instructions, other executors were expected to keep committing throughout. A raw `git diff --stat
$BASE..HEAD` over that 60-commit range is therefore NOT a valid Phase-57-scope proof by itself (it would
attribute Phase 58/59's own legitimate `src/main` changes to Phase 57) — mirroring this project's own
established `SCOPE-FOREIGN-COMMITS` precedent (`47-GATE-EVIDENCE.md`) for exactly this situation. The proof
below is attribution-filtered to Phase 57's own 9 commits instead, each one's own `git diff-tree` computed
individually and unioned.

**Phase 57's own 9 commits, unioned file list (25 files):**

```
$ for sha in dbc4b121 52527c10 8a34d09a 19891297 676e1a97 b80cbc6f 2ff3ce38 845ac6db 0ae54158; do
    git diff-tree --no-commit-id --name-only -r "$sha"
  done | sort -u
```

23 files under `.planning/**` or `kettle-gradle-plugin/src/test/**`/`kettle-testkit/src/zincBumpFixture*/**`/
`kettle-gradle-plugin/build.gradle.kts`/`kettle-testkit/build.gradle.kts` (Phase 57's own real,
plan-scoped deliverables — probes, fixtures, evidence, verdict). Two `src/main` files also appear:
`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt` (modified) and
`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDoctorTask.kt` (created) — see the
disclosed git-index race below; neither is `kettle-sbt-plugin/src`, `kettle-mill-plugin/src`, or one of the
four named mapper/emitter files.

**Disclosed finding: a git-index race swept two Phase 58 (DOCTOR-01) files into this plan's own commit
`0ae54158`.** This plan's Task 1 ran `git add
.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/57-VERDICT.md` then `git commit`, staging only
that one path — but a concurrently-running Phase 58 executor had already run its own `git add` on
`KettleConsumerGradlePlugin.kt`/`KettleDoctorTask.kt` (its own in-progress `kettleDoctor` Gradle task work)
into the SAME shared git index moments earlier, and had not yet committed. `git commit` (with no `--` file
list) commits the FULL index, not just what a given `git add` most recently touched, so both files landed in
`0ae54158` alongside `57-VERDICT.md`. This is the same class of accidental cross-plan-executor commit
contamination this repository has already disclosed twice before under concurrent execution
(`42-03-SUMMARY.md`, `44-01-SUMMARY.md`, both citing "a git index race between two agents' near-simultaneous
`git add`/`git commit` calls") — and per that established, sanctioned precedent, this plan did NOT rewrite
history to remove them (another agent may still have been mid-commit; `git commit --amend`/`reset` against a
shared branch while a concurrent executor is active is exactly the destructive-rewrite risk this project's
own git-safety convention forbids). The two files' own CONTENT is real, legitimate Phase 58 `DOCTOR-01` work
(`58-05`/`58-06`'s own `kettleDoctor` Gradle task), not anything Phase 57 authored, reviewed, or needed —
confirmed by `git show 0ae54158 --stat` (`KettleDoctorTask.kt` newly created, `KettleConsumerGradlePlugin.kt`
+42/-6) and by neither file appearing in `57-04-PLAN.md`'s own `files_modified` list. Both files are
`kettle-gradle-plugin/src/main`, not `kettle-sbt-plugin/src`/`kettle-mill-plugin/src`/one of the four named
mapper/emitter files, so even attributed at face value to commit `0ae54158` they do not touch any of the
specifically-forbidden paths this task's own acceptance criteria name — only the general `'*/src/main'`
wildcard, which this repo's own `46-GATE-EVIDENCE.md` Finding 4 already measured to be an unreliable,
false-negative-prone pathspec for nested paths (see below).

**Attribution-filtered forbidden-path check — the real answer to "did Phase 57 itself touch anything
forbidden":**

```
kettle-sbt-plugin/src touched by Phase 57's own 9 commits:     NO (zero occurrences)
kettle-mill-plugin/src touched by Phase 57's own 9 commits:    NO (zero occurrences)
JvmErasure.kt touched by Phase 57's own 9 commits:              NO
JvmDescriptors.kt touched by Phase 57's own 9 commits:          NO
KotlinToScala3Mapper.kt touched by Phase 57's own 9 commits:    NO
Scala3TreePickler.kt touched by Phase 57's own 9 commits:       NO
Any other kettle-*/src/main file touched by Phase 57's own commits: only the 2 disclosed
  kettle-gradle-plugin files above, both accidental inclusions of Phase 58's own real content,
  not Phase 57-authored
```

Zero BOUNDS-shaped mapper/emitter code was written by any Phase 57 plan. `57-01-SUMMARY.md`,
`57-02-SUMMARY.md`, `57-03-SUMMARY.md` each independently self-checked `git diff --stat HEAD -- <their own
touched dirs>` clean at every commit they made — this closing plan's own review confirms the same at the
whole-phase level, once foreign commits are correctly excluded.

**For completeness, the raw (unfiltered) `$BASE..HEAD` diffstats — NOT a Phase-57-scope proof, shown only
to make the exclusion visible rather than asserted:**

```
$ git diff --stat $BASE..HEAD -- '*/src/main' kettle-sbt-plugin/src kettle-mill-plugin/src
 kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala         | 37 ++++++++++++++++++++--
 kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala   |  8 ++---
 kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala              | 29 ++++++++++++++++-
 3 files changed, 67 insertions(+), 7 deletions(-)

$ git diff --stat $BASE..HEAD -- kettle-mapper/.../JvmErasure.kt kettle-tasty-emitter/.../JvmDescriptors.kt \
    kettle-mapper/.../KotlinToScala3Mapper.kt kettle-tasty-emitter/.../Scala3TreePickler.kt
 kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt                        |  7 +--
 kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt              | 54 +++++++++---------
 kettle-tasty-emitter/.../classfile/JvmDescriptors.kt                                 | 19 ++++----
 3 files changed, 45 insertions(+), 35 deletions(-)
```

Every one of these six files is touched EXCLUSIVELY by commits outside Phase 57's own 9 (confirmed by the
diff-tree union above containing none of them except the two already-disclosed `kettle-gradle-plugin`
files) — `kettle-sbt-plugin`/`kettle-mill-plugin` by Phase 58's own `DOCTOR-01` cross-tool work (`58-06`),
`KotlinToScala3Mapper.kt` by the out-of-phase `8ff33b52` fix disclosed in `## Gate` above,
`JvmErasure.kt`/`JvmDescriptors.kt` by Phase 58's own `DEFARG-04` default-forwarder work (`58-02`).

---

## New findings

1. **A git-index race swept two out-of-plan `kettle-gradle-plugin` src/main files into this plan's own
   `57-VERDICT.md` commit (`0ae54158`).** Fully described in `## Frozen boundary` above — not reverted, per
   this project's own established precedent for concurrent-execution commit races.
2. **An out-of-phase session commit, `8ff33b52`, consumed this phase's own §4 bounds erasure ground truth
   ahead of Phase 59 and, in doing so, surfaced a genuine, previously-unknown front-end disagreement** (the
   IR-plugin path and the metadata/consumer path now diverge on interface-bound ordering) — 4 real test
   failures on both legs, fully classified in `## Gate` above, already named as Phase 59 plan 59-01's own
   scope in `59-CONTEXT.md` (committed before this gate ran).
3. **The gate's own top-level orchestrator process was interrupted mid-run by an unrelated session
   interruption**, but both leg subshells ran to real, independent completion (`set -m` process-group
   isolation working as designed) — this plan recovered the real result from each leg's own `.status`/`.log`
   files and worktree JUnit XML rather than from the script's own (stale) `summary.txt`. Worth naming for any
   future session-continuity concern: the blanket gate's per-leg work survives a top-level interruption; only
   its own final summary/cleanup step does not.
4. **`kettle-sbt-plugin` currently compiles cleanly** — the `kettle-sbt-plugin` compile regression 57-01
   found and named (`deferred-items.md` item 1, commit `19bf5e21`) was already fixed on `master` before
   57-03 started (`84df7023`, confirmed in `57-03-SUMMARY.md`); this gate's own real run re-confirms it,
   since every `kettle-sbt-plugin`-dependent spike test (`SbtPluginArrowValidationTest`,
   `SbtPluginCacheNoOpTest`, etc.) is present and green in `kettle-gradle-plugin:test`'s own JUnit XML on
   both legs.
5. From the three prior plans' own `## New findings` sections (carried forward, not re-measured here):
   Mill's own BSP server resolves a separate task-output namespace not reading `KettleModule`'s override
   (57-01); a latent class-vs-interface bound-KIND divergence risk in Kettle's current mapper design,
   flagged for Phase 59/60 (57-02, now partially addressed by `8ff33b52` — see finding 2 above); the V1/V2
   `Ledger.kt` byte-identical-source-but-different-compiled-class finding that explains `LedgerUser`'s real
   recompilation (57-03).

---

## What this phase did NOT do

Mirrors `57-VERDICT.md` §5: no BSP-layer fix (even where GO — nothing needed implementing); no Zinc/sbt-plugin
change; no scala-cli integration; no mapper/emitter/pickler code written by any Phase 57 plan (the one
mapper change in the raw diff range, `8ff33b52`, is an out-of-phase session commit, not a Phase 57 plan
deliverable — see `## Frozen boundary`).

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s METALS-01, DELIVER-02, SCALACLI-02 entries, applying `57-04-PLAN.md`'s own
per-requirement rules to the measured verdicts above:

**METALS-01 — TICK.** Rule: "TICK `[x]` Validated if every layer verdict is `GO (already propagates, no
code needed)` or `NO-GO`." Measured: sbt native BSP `GO (already propagates, no code needed)`, sbt Bloop
`GO (already propagates, no code needed)`, Mill BSP `NO-GO`. No layer is `GO (fix owed)`, so the rule's tick
condition is met exactly.

**DELIVER-02 — TICK.** Rule: "`GO` -> TICK `[x]` Validated." Measured: `ZINC-VERDICT: GO`, Kettle leg
recompile set byte-identical to the no-Kettle control leg.

**SCALACLI-02 — TICK.** Rule: "`NO-GO (stays out of scope)` -> TICK `[x]` Validated." Measured:
`SCALACLI-VERDICT: NO-GO (stays out of scope)`, dated 2026-09-28.

All three requirements TICK cleanly under this plan's own rules — none required a `### Blockers/Concerns` or
`### Pending Todos` STATE.md entry (those are only required for `GO (fix owed)`, `ESCALATE`, or
`NO-GO (under-invalidation)` outcomes, none of which occurred here).

```
METALS-01-CALL: TICK
DELIVER-02-CALL: TICK
SCALACLI-02-CALL: TICK
```

Summary: 3 of 3 requirements ticked. REQUIREMENTS.md's Validated count moves from 2 (RUNTIME-01, ERASURE-01)
to 5.

---
*Phase: 57-ergonomics-ground-truth-spikes-verdicts*
*Gate measured: 2026-09-28*
