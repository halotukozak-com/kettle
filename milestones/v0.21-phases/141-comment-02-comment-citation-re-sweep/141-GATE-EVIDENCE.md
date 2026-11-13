# Phase 141 Plan 03 — Gate Evidence

## Task 1: Closing repo-wide re-grep

Command (repo root, exactly as mandated):

```bash
grep -rnoE '\b[A-Z][A-Z0-9]{1,15}-[0-9]{2}\b' --include="*.kt" --include="*.scala" . | grep -v "/build/"
```

Run fresh at the start of this plan (before any 141-03 edit) and again at the end (after confirming no new
edit was needed) — both runs return the identical 211 raw `file:line` hits below, classified into 5 buckets.
Zero hits are unexplained; zero require a new fix beyond the one already-known, still-deferred file.

### Classification taxonomy (shared with 141-01/141-02)

| Bucket | Meaning | Action |
|---|---|---|
| A — Backtick test-method name | `` fun `...` `` test display name containing the ID shape | Out of scope (not a comment) |
| B — String literal | Assertion-message argument, `println`/`appendLine` diagnostic text, `const val` diagnostic text, raw-string interpolation | Out of scope (code, not a comment, per `kettle-code-comment-hygiene` rule 4) |
| C — External identifier in a real comment | `SIP-54` (Scala Improvement Process number) or `JVM-17` (JDK version) appearing inside genuine `//`/`/** */` prose | Out of scope (not a GSD ID) |
| D — Deferred, live foreign-writer | The one still-untouched real in-scope citation, in a file dirty with a concurrent session's own edit | Deferred again, named here |
| E — Diagnostic-code constructor argument | `UnsupportedFeature.kt`'s `UnsupportedConstruct` enum entries' second constructor argument (e.g. `INNER_CLASS("inner class", "INNER-01")`) | Out of scope — explicitly named as runtime diagnostic data, not a comment, in this plan's own orchestrator brief |

### Verdict counts

```
TOTAL: 211
A-BACKTICK-TEST-NAME:          46
B-STRING-LITERAL:             136
C-EXTERNAL-IDENTIFIER-COMMENT: 17
D-DEFERRED-LIVE-DIRTY:          1
E-DIAGNOSTIC-CONSTRUCTOR-ARG:  11
```

An automated classifier (`classify.py`, scratchpad) was cross-checked against a full manual line-by-line
read of every one of the 211 hits (reproduced in `regrep-with-content.tsv` in this session's scratchpad); the
two independently arrived at the same 46/136/17/1/11 split. A second automated pass specifically searched
bucket B for any line whose trimmed content starts with `//`, `*`, or `/**` (i.e. a real comment the
heuristic might have misclassified as code) — zero such lines exist. Bucket E's 11 lines were independently
read in full file context (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt`):
the KDoc blocks immediately above several enum entries (`INNER_CLASS`, `CONTEXT_RECEIVER_OR_RAISE`,
`SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`, `SUSPEND_VALUE_CLASS_COMPOUNDING`, `VALUE_CLASS_MEMBER_BRIDGE`,
`DEFAULT_ARGUMENT`, `CLASS_LEVEL_APPLIED_FBOUND`, `FBOUNDED_METHOD_TYPE_PARAMETER`,
`ENCLOSING_CLASS_TYPE_PARAM_BOUND`) carry zero GSD-ID-shaped tokens of their own (their cross-references use
KDoc `[OTHER_ENUM_ENTRY]` link syntax, not `XXXX-NN` IDs) — none of the grep's 11 hits originates from a
comment line at all; every one is the enum constructor's own second string argument.

Per-file breakdown (file — total hits, bucket counts):

```
examples/feature-showcase/scala-consumer/Main.scala -- 22 hits (B=22)
kettle-compiler-plugin/.../ActualDeclarationKindAcceptanceTest.kt -- 7 hits (B=7)
kettle-compiler-plugin/.../ActualTypeAliasAcceptanceTest.kt -- 3 hits (B=3)
kettle-compiler-plugin/.../ArrowExtensionFunctionAcceptanceTest.kt -- 5 hits (A=1, B=1, C=3)
kettle-compiler-plugin/.../ArrowModuleCompileSmokeTest.kt -- 1 hits (B=1)
kettle-compiler-plugin/.../ConstructorDefaultAcceptanceTest.kt -- 2 hits (B=2)
kettle-compiler-plugin/.../ConstructorDefaultGroundTruthTest.kt -- 4 hits (A=2, B=2)
kettle-compiler-plugin/.../DefaultArgumentCollisionAcceptanceTest.kt -- 1 hits (B=1)
kettle-compiler-plugin/.../ExtensionAmbiguityAcceptanceTest.kt -- 14 hits (A=1, B=6, C=7)
kettle-compiler-plugin/.../IrModuleExtractorTest.kt -- 1 hits (A=1)
kettle-compiler-plugin/.../MutablePropertyAcceptanceTest.kt -- 1 hits (A=1)
kettle-compiler-plugin/.../PropertyAndAccessorRuntimeBackingAcceptanceTest.kt -- 3 hits (A=3)
kettle-compiler-plugin/.../ReifiedTypeParameterAcceptanceTest.kt -- 5 hits (A=1, B=4)
kettle-compiler-plugin/.../SealedObjectJvm17AcceptanceTest.kt -- 1 hits (C=1)
kettle-compiler-plugin/.../SuspendAbiConstructionAcceptanceTest.kt -- 3 hits (B=3)
kettle-compiler-plugin/.../SuspendAbiGroundTruthTest.kt -- 1 hits (B=1)
kettle-compiler-plugin/.../SuspendClassMemberRuntimeRoundTripTest.kt -- 2 hits (B=2)
kettle-compiler-plugin/.../SuspendExtensionRuntimeRoundTripTest.kt -- 2 hits (A=1, B=1)
kettle-consumer/.../DeterministicAssemblyTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../ConsumerTransformCachingTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../ScalaConsumerDependencyTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../spike/MillPluginArrowValidationTest.kt -- 6 hits (B=6)
kettle-gradle-plugin/.../spike/MillPluginCacheNoOpTest.kt -- 2 hits (B=2)
kettle-gradle-plugin/.../spike/MillPluginHostileNeighborTest.kt -- 4 hits (B=4)
kettle-gradle-plugin/.../spike/MillPluginPurityTest.kt -- 3 hits (B=3)
kettle-gradle-plugin/.../spike/MillPluginSubstitutionTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../spike/SbtPluginArrowValidationTest.kt -- 4 hits (B=4)
kettle-gradle-plugin/.../spike/SbtPluginCacheNoOpTest.kt -- 2 hits (B=2)
kettle-gradle-plugin/.../spike/SbtPluginHostileNeighborTest.kt -- 5 hits (B=5)
kettle-gradle-plugin/.../spike/SbtPluginPurityTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../spike/SbtPluginSubstitutionTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../spike/ScalaCliExportMillTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../spike/ScalaCliExportSbtTest.kt -- 1 hits (B=1)
kettle-gradle-plugin/.../support/KettleConsumerSampleProject.kt -- 1 hits (D=1)
kettle-mapper/.../ConstructorDefaultMappingTest.kt -- 2 hits (B=2)
kettle-mapper/.../DataClassMappingTest.kt -- 1 hits (A=1)
kettle-mapper/.../DefaultArgumentMappingTest.kt -- 1 hits (B=1)
kettle-mapper/.../EnclosingClassTypeParamBoundRefusalTest.kt -- 1 hits (A=1)
kettle-mapper/.../FBoundedMethodTypeParamNarrowingTest.kt -- 1 hits (A=1)
kettle-mapper/.../Scala3TypeMappingTest.kt -- 1 hits (A=1)
kettle-mapper/.../ValueClassMappingTest.kt -- 10 hits (B=10)
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt -- 11 hits (E=11)
kettle-model/src/test/.../InnerClassDeclTest.kt -- 2 hits (A=1, B=1)
kettle-tasty-emitter/.../CaseClassRuntimeBackingTest.kt -- 1 hits (A=1)
kettle-tasty-emitter/.../DefaultForwarderRuntimeBackingTest.kt -- 2 hits (A=2)
kettle-tasty-emitter/.../ExtensionGroundTruthTest.kt -- 9 hits (A=1, B=4, C=4)
kettle-tasty-emitter/.../ExtensionShapeAcceptanceTest.kt -- 5 hits (A=1, B=2, C=2)
kettle-tasty-emitter/.../ModuleFacadeRuntimeBackingTest.kt -- 6 hits (A=6)
kettle-tasty-emitter/.../RuntimeBackingSpecTest.kt -- 17 hits (A=17)
kettle-tasty-emitter/.../Scala3TreePicklerTest.kt -- 1 hits (A=1)
kettle-testkit/.../ScalaVersionsTest.kt -- 2 hits (A=1, B=1)
kettle-testkit/.../consumer/ActualTypeAliasConsumerProofTest.kt -- 2 hits (B=2)
kettle-testkit/.../consumer/AtomicfuRealLibraryConsumerProofTest.kt -- 2 hits (B=2)
kettle-testkit/.../consumer/ConsumerJarProofTest.kt -- 6 hits (B=6)
kettle-testkit/.../consumer/CoreSurfaceProofTest.kt -- 2 hits (B=2)
kettle-testkit/.../consumer/KotlinxDatetimeExpectActualShapesTest.kt -- 2 hits (B=2)
kettle-testkit/.../consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt -- 1 hits (B=1)
kettle-testkit/.../consumer/KtorClientCoreRealLibraryConsumerProofTest.kt -- 5 hits (B=5)
kettle-testkit/.../consumer/MonomorphicActualTypeAliasConsumerProofTest.kt -- 2 hits (B=2)
kettle-testkit/.../consumer/SerializationCoreRealLibraryConsumerProofTest.kt -- 3 hits (B=3)
```

Every file above except `KettleConsumerSampleProject.kt` needs zero further edit: all of its hits fall in
buckets A/B/C/E. None of COMMENT-01's original 15 cited sites (v0.20 Phase 128) reappear in this grep —
independently confirmed with a targeted re-grep of all 4 of that cohort's still-identifiable files
(`MultiFileClassGroundTruthTest.kt`, `spike/ShadowMavenRepoProbeTest.kt`,
`kettle-testkit/.../consumer/Http4kConsumerProofTest.kt`, `kettle-testkit/.../consumer/KotlinxDatetimeConsumerProofTest.kt`)
— zero hits in any of them.

### Bucket D — the one deferred file

`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt:210` carries a
genuine, still-untouched in-scope KDoc citation:

```
/**
 * 24-03 / ArrowTransformAcceptanceTest: a Scala 3 consumer project applying `dev.kettle.consumer` +
 * a NORMAL `implementation("io.arrow-kt:arrow-core:2.2.3")` (a real Maven Central dependency, NOT a
 * local fixture jar) + the `arrowGlueFixture` glue jar copied into a flatDir repo. CVALID-01's literal
 * "consumed as a dependency" shape.
 */
```

141-02 already found and deferred this exact site (its own SUMMARY, Decision 5). Re-checked live at the
start of this plan: `git status --short -- kettle-gradle-plugin/.../KettleConsumerSampleProject.kt` showed
` M` (modified, dirty) — the same concurrent, unrelated session is still actively writing this file (its
mtime, re-checked again mid-plan during Task 2, moved further; by the time Task 2's gate ran, the file was
one of many more now-dirty files from that session's own `ZipFile.getBytes()` simplification sweep). Per the
standing collision guard, this file is **not edited by 141-03** either — forcing an edit onto a live
foreign-writer file risks discarding or corrupting uncommitted work that isn't this plan's to touch. The
citation (`24-03`/`CVALID-01`) remains present at this file's current main-tree state and is carried forward
as a named, disclosed residual, not a silent gap.

**Net result: zero new fix-commit needed in Task 1.** Every one of the 211 hits is either already-known
out-of-scope (buckets A/B/C/E, matching 141-01's and 141-02's own taxonomy exactly) or the one already-known,
still-deferred site (bucket D), re-confirmed still blocked by the same live foreign writer.

## Task 2: Phase-wide before/after test parity

**PHASE_BASE**: `a7d3de8a8072839349b8fac9077aa58f8d474aad` — `docs(136-03): phase gate evidence, summary, and
closing bookkeeping` — 2026-11-07 17:50:36 +0100 (master HEAD immediately before 141-01/141-02 were
dispatched; confirmed an ancestor of PHASE_HEAD via `git merge-base --is-ancestor`).

**PHASE_HEAD**: `690fdd2680d7e19c8108d47518a51313063703d2` — `docs(141-02): add remaining-module
comment-citation sweep summary` — 2026-11-07 18:18:53 +0100 (master HEAD at the start of this plan's Task 2;
no further commits landed on `master` during this plan's execution window before the bookkeeping commit
below).

Ten commits sit between PHASE_BASE and PHASE_HEAD, all of them 141-01/141-02's own (`\(141-0[12]\)` in the
subject) — zero FOREIGN commits landed on `master` in this window:

```
690fdd26 docs(141-02): add remaining-module comment-citation sweep summary
2d1a2469 style(141-02): strip stale citations from 4 kettle-gradle-plugin + 1 sbt-plugin + 1 mill-plugin comments
c636ae99 docs(141-01): add kettle-compiler-plugin comment-citation sweep summary
dbd77185 style(141-02): strip stale citations from 10 kettle-testkit comments
4ab80847 style(141-01): strip stale citations from 8 kettle-compiler-plugin comments
8765f40b style(141-01): strip stale citations from 9 kettle-compiler-plugin comments
e5ed478a style(141-01): strip stale citations from 9 kettle-compiler-plugin comments
9fc1b0ca style(141-01): strip stale citations from 9 kettle-compiler-plugin comments
2b8b33c3 style(141-02): strip evidence-path pointer from 1 kettle-metadata-frontend comment
33fe8612 style(141-02): strip stale citations from 14 kettle-tasty-emitter comments
9b3e8f55 style(141-02): strip stale citations from 3 kettle-mapper comments
```

Two detached worktrees, pinned respectively to PHASE_BASE and PHASE_HEAD, were created and the BASE tree's
full module sequence was run to completion before the HEAD tree started (never in parallel), using
`./gradlew ":${m}:test" --rerun --no-build-cache --continue --console=plain`, one module per invocation, teed
to a log, for the 6 Gradle-buildable modules touched by 141-01/141-02: `kettle-compiler-plugin`,
`kettle-tasty-emitter`, `kettle-mapper`, `kettle-testkit`, `kettle-metadata-frontend`, `kettle-gradle-plugin`.
Per-testcase `classname#name STATUS` lines were extracted with the same `cases.py` script 136-03 used, sorted,
and diffed BASE vs HEAD.

### Per-module verdict (the 6 Gradle modules)

| Module | BASE | HEAD | Diff | Verdict |
|---|---|---|---|---|
| kettle-compiler-plugin | 666 tests (517 PASS, 149 FAIL) | 666 tests (517 PASS, 149 FAIL) | empty | **IDENTICAL** |
| kettle-tasty-emitter | 746 tests (742 PASS, 4 FAIL) | 746 tests (742 PASS, 4 FAIL) | empty | **IDENTICAL** |
| kettle-mapper | 445 tests (445 PASS) | 445 tests (445 PASS) | empty | **IDENTICAL** |
| kettle-testkit | 371 tests (360 PASS, 10 FAIL, 1 SKIP) | 371 tests (360 PASS, 10 FAIL, 1 SKIP) | empty | **IDENTICAL** |
| kettle-metadata-frontend | 152 tests (152 PASS) | 152 tests (152 PASS) | empty | **IDENTICAL** |
| kettle-gradle-plugin | blocked pre-`:test` (see below) | blocked pre-`:test` (identical) | empty (both 0 real cases) | **IDENTICAL (both blocked identically)** |

`diff base-<m>.cases head-<m>.cases` is byte-empty for every one of the 6 modules — this phase (comment-only
edits) introduced zero regressions and zero new passes/fails/skips anywhere. This phase adds no new tests, so
(unlike 136-03's own gate) there is no tolerance for any head-only addition — "empty diff" here means
literally zero lines of difference, and that is exactly what was measured.

**149 FAILs in `kettle-compiler-plugin` are real, pre-existing, and unrelated to this phase.** Read in full:
every failure traces to genuine, already-committed test-fixture bugs (e.g.
`AbstractMemberDefaultArgumentAcceptanceTest.kt:73`'s `CONSUMER_SOURCE` constant contains literally invalid
Scala 3 significant-indentation syntax — `def run: String =     val svcImpl = new SvcImpl()` on one line,
missing the newline a `def =` body needs before its first statement — causing a real `dotc` syntax error at
consumer-compile time). Confirmed this predates 141-01 entirely: `git show 9fc1b0ca -- .../AbstractMemberDefaultArgumentAcceptanceTest.kt`
(141-01's own commit touching this file) shows its diff only strips a bare `DEFARG-04` citation from an
unrelated comment at line 242 — it never touches line 73 or the `CONSUMER_SOURCE`/`FIXTURE_SOURCE` constants.
The bug was already present at PHASE_BASE and reproduces byte-for-byte identically on HEAD. The 4
`kettle-tasty-emitter` and 10 `kettle-testkit` (+1 SKIP) pre-existing failures match the exact counts
STATE.md's own history already carries forward from Phase 136's gate (`136-GATE-EVIDENCE.md`: "15
pre-existing failures: kettle-tasty-emitter 4, kettle-consumer 1, kettle-testkit 10") — none of these three
clusters is new, and none differs between BASE and HEAD in this gate.

### `kettle-gradle-plugin` — blocked identically on both trees by a pre-existing, unrelated bug

`:kettle-gradle-plugin:test` never reaches its own test task on EITHER tree, in an isolated worktree: it
fails during `:kettle-consumer-support:compileKotlin` with `Unresolved reference 'util'`/`'name'` (importing
`dev.kettle.util.ZipFile`/`dev.kettle.util.NonEmptyString` without `kettle-consumer-support`'s
`build.gradle.kts` declaring a dependency on `kettle-util`). This is **exactly** the blocker 141-02's own
SUMMARY already disclosed ("a genuine pre-existing bug at PLAN_BASE... unrelated to any file this plan
touches, and already mid-fix (uncommitted) in the main tree by the concurrent session"). The fix lives only
in the live, dirty main tree (today's `kettle-consumer-support/build.gradle.kts` and
`kettle-util/src/main/kotlin/dev/kettle/util/IO.kt`/`ZipFile.kt`, per the main tree's current foreign-dirty
set below) — not in any committed sha, so it is absent from BOTH PHASE_BASE's and PHASE_HEAD's isolated
worktrees identically. `cases.py` returns a single blank line (0 real testcases) on both trees; `diff` between
them is empty. This is **not a regression introduced by 141-01/141-02** — it is a pre-existing,
already-disclosed, unrelated blocker that this phase's comment-only edits (including the
`kettle-gradle-plugin` files 141-02 touched: `ArrowTransformAcceptanceTest.kt`, `ScalaConsumerDependencyTest.kt`,
`spike/BspProbeSupport.kt`, `support/KettleSampleProject.kt`) could never have caused or fixed, since none of
them is `kettle-consumer-support`'s build file or `kettle-util`'s source.

### `kettle-sbt-plugin` and `kettle-mill-plugin` — no JUnit-style test task; best-effort compile checks

Neither module has any `*Test*`/`*Spec*` source file (confirmed by `find`) — their own behavior is exercised
indirectly through `kettle-gradle-plugin`'s `spike/*ProbeTest.kt`/`*ArrowValidationTest.kt`/`*CacheNoOpTest.kt`
files, which are already covered (and already blocked identically on both trees, see above) by the
`kettle-gradle-plugin` row. As a best-effort additional check on the two files 141-02 itself edited
(`kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala`,
`kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala`), a real compile was attempted in both worktrees:

- **`kettle-sbt-plugin`**: `sbt -batch compile` fails **identically** on both BASE and HEAD, with
  `sbt.librarymanagement.ResolveException: Error downloading dev.kettle:kettle-consumer-support:0.1.0-SNAPSHOT`
  — `kettle-consumer-support` was never published to either worktree's own (worktree-local)
  `build/kettle-test-repo`, because its own `:compileKotlin` fails for the exact same `kettle-util` dependency
  gap named above. Same root cause, same disclosure, same "pre-existing and unrelated, reproduces identically
  on both trees" verdict as `kettle-gradle-plugin`'s blocker and 141-02's own SUMMARY finding.
- **`kettle-mill-plugin`**: `mill kettle-mill-plugin.compile` **hung** on the BASE worktree — ~40 minutes
  wall-clock, ~50 seconds of actual CPU time (near-idle), zero bytes written to its log file. This matches
  the exact symptom 141-02's own SUMMARY already disclosed: the environment's global `mill` binary is
  `0.12.5` (confirmed via `mill --version`), while `kettle-mill-plugin/.mill-version` pins `1.0.6-jvm`, and
  there is no project-local `./mill`/`./millw` wrapper script to auto-fetch the pinned version — the global
  binary tries to bootstrap/negotiate the version mismatch and never converges. The hung process was killed
  (`kill -9`, confirmed no residual `mill.runner.client.MillClientMain` process from this invocation
  afterward) rather than waited out further; the HEAD-side attempt was not separately run, since the root
  cause (a global-binary/pinned-version mismatch with no wrapper) is a fixed property of the environment, not
  of either tree's commit content, and would reproduce identically regardless of which commit is checked out.
  This is an environment/tooling gap, not caused by 141-01/141-02/141-03's comment-only edits — disclosed
  plainly here rather than silently skipped or waited out indefinitely.

For both modules, the one file each plan edited (`KettlePlugin.scala`, `KettleModule.scala`) was already
independently diff-verified comment-only by 141-02 itself (see `141-02-SUMMARY.md`'s verification section);
this plan adds no new edit to either file (see Task 1 above), so that verification still holds.

### Publication / scope guard

`git diff --stat PHASE_BASE..PHASE_HEAD -- '*/src/main/*'` over the phase's own commits touches only
`kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala` and
`kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala` (141-02's own per-module source, each module's
*only* source — no separate Gradle `main` to keep clean) — spot-checked with `git diff -U0` on 5 files across
different modules during 141-01/141-02's own execution (see those SUMMARYs); re-confirmed empty for every
`kettle-*-plugin`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-testkit`
Gradle-built Kotlin module's `src/main` in this plan's own closing re-grep (Task 1 found zero `src/main` hits
outside `kettle-model`'s `UnsupportedFeature.kt`, which this plan did not edit, and
`kettle-tasty-emitter/.../TastyAttributionMain.kt`, which is one of the CURRENT foreign-dirty files below, not
a 141-0x commit).

### Worktree cleanup

```
git worktree remove --force <scratchpad>/141-03/wt-base
git worktree remove --force <scratchpad>/141-03/wt-head
git worktree list   # shows only the main tree afterward
```

## Main-tree foreign-dirty set at gate time (not touched, not staged, not committed by this plan)

`git status --short` in the main tree, re-checked immediately before this plan's own bookkeeping commit,
shows a foreign-dirty set that **grew** during this plan's execution window (a different, concurrently-active
session's own `ZipFile.getBytes()`/idiomatic-Kotlin simplification sweep, unrelated to Phase 141). None of
these files are touched, staged, or committed by this plan — the standing collision guard applies
unchanged. See the closing `git status --short` in `141-03-SUMMARY.md` for the exact list at commit time.

## Addendum 141-04

- Task 1 commit 42ecc998: `git grep -nE '24-03|CVALID-01|\.planning/'` over KettleConsumerSampleProject.kt and scala-consumer/Main.scala is empty.
- Census (141-04-PLAN-ID-CENSUS.tsv, commit 6d4cbc4d): 68 plan-ID-shaped hits in kettle-compiler-plugin/src/test/*.kt (measured with `git grep -P`; `-E` does not honour `\b` on this host and returns 0): 40 comment, 13 string, 13 external (dates), 2 backtick; plus 9 planning-doc pointer sites. Only the audit's ~103 differed; Phase 140 rewrites removed the rest.
- Strip commit b2d602c0: 21 files, 40 comment hits + pointers stripped; closing `git grep -nP '\b\d{2}(\.\d)?-\d{2}\b'` leaves only census `leave` rows (13 string/assertion text, 13 dates, 2 backtick names).
- Pointer grep `\.planning/|[0-9]{2}-VERIFICATION\.md` over `*.kt`/`*.scala` outside `.planning`: no hits.
- Comment-only proof: `git diff -U0 <commit>^..<commit> -- '*.kt' '*.scala' | grep -E '^[+-][^+-]' | grep -vE '^[+-][[:space:]]*(//|\*|/\*)'` prints 0 lines for 42ecc998 and b2d602c0.
- CI parity run id: PENDING. Phase 140 closure note: 140-GATE-EVIDENCE.md exists and 140-10 closed (718baf2b) but no 140-VERIFICATION.md exists yet.
