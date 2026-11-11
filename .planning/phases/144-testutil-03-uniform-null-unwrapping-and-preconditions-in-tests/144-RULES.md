# Phase 144 shared rules (TESTUTIL-03: uniform null unwrapping and preconditions in tests)

Every Phase 144 plan reads this file first. It holds the scope, the hard constraints, the executor method, the mapping per
construct, the smart-cast pitfalls and the ledgers every plan must report. Precedence: `144-MEASUREMENTS.md` (written by plan
144-01) overrides any statement here that it contradicts; this file overrides a plan's prose only where the plan is silent.
The locked user decisions are in `144-CONTEXT.md` and are not reopened.

Planning census base: HEAD 263870b0 (before Phase 150 executes). Phase 150 rewrites the same test files (its `assertNotNull`
rewrites already introduce `shouldNotBeNull()`), so every number below is a planning-time estimate; plan 144-01 re-measures at
the HEAD it runs on (after 150-01), and every batch plan re-inventories its own files after the Phase 150 batches of its module
have landed (section 0). Tools live in
`.planning/phases/144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests/144-tools/` (`census.py`,
`classify-error.py`, `batch-lists.py`, `gen-plans.py`, `schedule.py`, `residual.py`, `scope-tests.py`, `foreign-dirty.txt`, `batch-lists.tsv`). The Phase 143
parity tool is `.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py` (`snapshot` and `compare`, always run
with `python3 -B -I`).

## 0. Scheduling: per-module gating behind Phase 150 (amendment 2026-11-11)

Phase 144 and Phase 150 rewrite the same test files, so a Phase 144 plan never runs concurrently with a Phase 150 plan that edits
a file it edits and never starts before the Phase 150 batch plans of its own module have landed. Gates (each is "the
`150-NN-SUMMARY.md` exists", checked by an `ls` in the plan's Preconditions; STOP and report if one is missing):

| Phase 144 plan(s) | Module(s) | Gated on Phase 150 plans | Also gated on |
|-------------------|-----------|--------------------------|---------------|
| 144-01 census | none edited | 150-01 only (re-measured per module later: every batch plan re-inventories its own files first) | - |
| 144-02 matchers | kettle-model testFixtures, kettle-testkit main (new files only) | 150-02, 150-04, 150-05, 150-06 (reuse their catalogue, add only missing shapes) | 144-01 |
| 144-03, 144-04 | kettle-gradle-plugin | 150-20, 150-33 | 144-01 |
| 144-05, 144-06, 144-07 | kettle-tasty-emitter | 150-07, 150-08, 150-09, 150-10, 150-23, 150-24, 150-25 | 144-01 |
| 144-08, 144-09, 144-10 | kettle-mapper | 150-11, 150-12, 150-13, 150-26 | 144-01 |
| 144-11, 144-12 | kettle-compiler-plugin | 150-14, 150-15, 150-27, 150-28 | 144-01, 144-02 |
| 144-13 .. 144-16 | kettle-testkit | 150-16, 150-17, 150-29, 150-30, 150-31 | 144-01, 144-02 |
| 144-17 | kettle-metadata-frontend, kettle-model | 150-18, 150-19, 150-32 | 144-01 |
| 144-18 | kettle-consumer, kettle-consumer-support, kettle-util (empty class filter: whole light module runs unfiltered), parity-only runs of kettle-metadata-frontend (2 classes) and kettle-testkit (3 classes) that use JarEntries | 150-21, 150-33 | 144-01 |
| 144-19 closing | repo-wide | 150-22 (150-VERIFICATION.md exists) | 144-01 .. 144-18 |

Plans 150-23 .. 150-33 (amendment 2026-11-12) are the withClue pruning pass the user ordered after the migration batches: 150-23 .. 150-25 prune kettle-tasty-emitter, 150-26 kettle-mapper, 150-27 and 150-28 kettle-compiler-plugin, 150-29 .. 150-31 kettle-testkit, 150-32 kettle-metadata-frontend and kettle-model, 150-33 the residual files of kettle-gradle-plugin, kettle-consumer-support, kettle-consumer and kettle-util. They edit the same test files as the Phase 144 batches of their module, so every Phase 144 batch is gated on the pruning plans of its module (the gate column above; `external_dependencies` and a Preconditions `ls` line in each Phase 144 plan), which makes a Phase 144 executor start from files whose withClue messages are already minimal and keeps each diff reviewable. The closing plan 150-22 depends on all of them and on 150-34 (depth-test assertions, wave 13) and moved to wave 14. (Plan 150-22 itself touches only kettle-util `QualifiedNameTest.kt`, which no Phase 144 batch lists.) Worktrees are cut from
`master` HEAD at the start of each plan, so the 150 edits of a module are always in its base. At most 3 executors run at the same
time across BOTH phases (a wave of Phase 150 plus any Phase 144 plans placed beside it never exceeds 3).

The `wave:` value in a Phase 144 frontmatter is a position in the COMBINED numbering used by Phase 150's own waves (150-02 and
150-03 are wave 2, 150-04 .. 150-06 wave 3, 150-07 .. 150-09 wave 4, and so on up to 150-22 in wave 14; the pruning plans 150-23 .. 150-33 sit in waves 9-12 and the depth-test sweep 150-34 in wave 13); it was assigned by
`144-tools/schedule.py --assign` as the earliest wave after all gates with a free slot under the cap of 3, so waves of Phase 144
may be non-contiguous. `schedule.py --check` verifies, over ALL Phase 144 and Phase 150 plans, that any two plans whose
`files_modified` overlap are ordered by (transitive) dependency, and prints the cap per wave. The combined table (generated, rerun
the script after any plan change):

| Wave | Plans (Phase 150 + Phase 144) | Count | Modules touched |
|------|-------------------------------|-------|-----------------|
| 1 | 150-01 | 1 |  |
| 2 | 144-01 150-02 150-03 | 3 | kettle-compiler-plugin, kettle-gradle-plugin, kettle-mapper, kettle-metadata-frontend, kettle-model, kettle-tasty-emitter, kettle-testkit |
| 3 | 150-04 150-05 150-06 | 3 | kettle-metadata-frontend, kettle-model, kettle-tasty-emitter, kettle-testkit |
| 4 | 150-07 150-08 150-09 | 3 | kettle-tasty-emitter |
| 5 | 150-10 150-11 150-12 | 3 | kettle-mapper, kettle-tasty-emitter |
| 6 | 150-13 150-14 150-15 | 3 | kettle-compiler-plugin, kettle-mapper |
| 7 | 150-16 150-17 150-18 | 3 | kettle-model, kettle-testkit |
| 8 | 150-19 150-20 150-21 | 3 | kettle-consumer, kettle-consumer-support, kettle-gradle-plugin, kettle-metadata-frontend, kettle-util |
| 9 | 150-23 150-26 150-32 | 3 | kettle-mapper, kettle-metadata-frontend, kettle-model, kettle-tasty-emitter |
| 10 | 150-24 150-27 150-29 | 3 | kettle-compiler-plugin, kettle-tasty-emitter, kettle-testkit |
| 11 | 150-25 150-28 150-30 | 3 | kettle-compiler-plugin, kettle-tasty-emitter, kettle-testkit |
| 12 | 144-02 150-31 150-33 | 3 | kettle-consumer, kettle-consumer-support, kettle-gradle-plugin, kettle-model, kettle-testkit |
| 13 | 144-08 144-09 150-34 | 3 | kettle-compiler-plugin, kettle-mapper, kettle-metadata-frontend, kettle-model, kettle-tasty-emitter |
| 14 | 144-10 144-17 150-22 | 3 | kettle-mapper, kettle-metadata-frontend, kettle-model, kettle-util |
| 15 | 144-05 144-06 144-07 | 3 | kettle-tasty-emitter |
| 16 | 144-03 144-04 144-11 | 3 | kettle-compiler-plugin, kettle-gradle-plugin |
| 17 | 144-12 144-13 144-14 | 3 | kettle-compiler-plugin, kettle-testkit |
| 18 | 144-15 144-16 144-18 | 3 | kettle-consumer, kettle-consumer-support, kettle-testkit, kettle-util |
| 19 | 144-19 | 1 |  |

Cost of the cap: Phase 150's waves 3-8 already hold 3 plans each, so Phase 144 plans can only run in wave 2 (one free slot) and from wave 12 onwards (waves 9-11 are full with the pruning plans; waves 12-14 have free slots beside 150-31, 150-33, 150-34 and 150-22) unless the orchestrator holds back later Phase 150 plans. Phase 144 therefore runs waves 12-19 after Phase 150 as currently planned; delaying a Phase 150 wave frees its three slots for ready Phase 144 batches of the same module group (rerun `schedule.py --assign`).

## 1. Scope

Constructs (census kinds): `!!` (bang); `requireNotNull(` and `checkNotNull(` (reqnn); `check(`; `require(`; `error(`; `?: error(`
(elvis_err, a subset of `error`) and `?: fail(` (elvis_fail); `assumeTrue`/`assumeFalse`/`assumingThat` (assume, stays).
Planning-time census (HEAD 263870b0, `census.py`): test sources 276 files; `!!` 594, requireNotNull 198 (checkNotNull 0),
check 228, require 10, error 277 (253 of them `?: error`), `?: fail` 2, assume 8, one `!!` inside a `${...}` string template.
Production sources (`src/main`, 49 files: require 100, reqnn 31, `error` 20, check 8, `!!` 3) are OUT OF SCOPE and recorded in a
ledger only; so are the three files under `resources` directories (Kotlin held as test input data). The roadmap's initial numbers
(649/198/228/27/310/289/20) included production and resource files.

Edited scope: tracked `.kt` files under `<module>/src/test/**` and `<module>/src/testFixtures/**`, excluding any `resources`
directory. Anything under `src/main` (including `kettle-testkit/src/main`, a production helper source set) is not edited.

Decision (plan check 2026-11-11, user absent, default under granted autonomy): `kettle-testkit/src/main` is production testkit-main code even where a construct is an assertion made on behalf of tests (for example the `check(...)` calls at about lines 102-133 and the `check(Files.exists(...))` in `ConsumerJarOracle.kt`). Such sites are NOT edited by any plan; each is recorded in `144-prod-ledger.tsv` with the reason `produkcyjny helper testkit-main, poza zakresem wg CONTEXT`, and the ledger is reported to the user as an open decision (rewrite them in a later phase, or keep).

STAYS (never rewrite, never count as a gap; each goes into a ledger with its reason). Since the amendment of 2026-11-11 an
`error(..)` in an unreachable branch is NOT a keep any more: it is replaced (section 5.4). Only the reasons below keep a site:
- EXCEPTION-TYPE: a `check`/`require`/`error`/`!!`/`requireNotNull` whose thrown exception type is observed by a test
  (`shouldThrow<IllegalStateException>`, `shouldThrow<IllegalArgumentException>`, `shouldThrow<NullPointerException>`,
  `assertThrows`-style helper such as `dev.kettle.util.assertThrows`, `runCatching`, `catch (e: IllegalStateException)`). Changing
  the construct changes the thrown type (to `AssertionError`) and the test's outcome. Find these by grepping the module's test
  tree for the exception type names before editing a helper that uses the construct.
- NPE-SUBJECT: a `!!` that is the subject of the test (`shouldThrow<NullPointerException> { x!! }`).
- SOURCE-STRING: constructs inside string literals compiled as input (the census masks strings, so these never appear; the
  one `${...}` template site is read by hand).
- `assume*` calls and `Assumptions` imports: JUnit `Assumptions` skips, it does not fail (decision 3). The count of `assume*`
  calls is unchanged by this phase.
- Name clashes: a file or module that declares its own `fun check(`, `fun require(`, `fun error(` or `fun requireNotNull(`
  (member or top-level helper). A call that resolves to such a helper is not the Kotlin stdlib construct. Plan 144-01 lists the
  declarations (`git grep -nE 'fun (<[^>]*> )?(check|require|error|requireNotNull|checkNotNull)\('`); an executor verifies a
  suspicious hit by reading the file's imports and declarations.

## 2. Hard constraints (copy into every executor's mind)

1. Never run `gsd-tools` write subcommands (state advance-plan, update-progress, record-session, record-metric, roadmap
   update-plan-progress, phase complete, milestone complete, commit). Read-only `gsd-sdk query` is fine. Never edit
   `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`. Never push. Never post any GitHub comment.
2. Run Gradle ONLY inside your own detached worktree under the session scratchpad (the directory named in your environment as the
   scratchpad; never `/tmp`), never in `/Users/bartlomiejkozak/IdeaProjects/kettle`. At most 3 executors run per wave.
3. Foreign dirty files in the main tree are OFF-LIMITS (never edit, stage, stash, restore, or commit). Dirty test sources at the
   replan (2026-11-11): `ContextParameterIrProbeTest.kt` and `ExtensionReceiverIrProbeTest.kt` (kettle-compiler-plugin; the first is
   in batch 11). The earlier snapshot (PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, NestedClassRouting.kt,
   KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt, NonEmptyString.kt, QualifiedNameTest.kt, the staged deletion
   of kettle-util `QualifiedName.kt`) was committed meanwhile but stays off-limits whenever it shows as dirty again; untracked
   `.planning/phases/149-*` content likewise. The dirty set at execution time is the only truth: snapshot `git status --short`
   before starting and again before committing; every line that is not yours is foreign. A batch file that is dirty at commit time
   stays unmigrated (recorded under "Deferred: foreign-dirty") and plan 144-19 picks it up once clean. The list is also in
   `144-tools/foreign-dirty.txt`. Worktrees are cut from `master` HEAD and never contain the foreign edits.
4. Commit only with the temp-index recipe in section 4. Literal pathspecs only. Never `git commit -- $VAR`, never
   `git add -A` / `git add .`, never `--amend`. Verify with `git show --stat --format=%h HEAD` that only your paths appear.
5. Every commit message ends with the trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
6. No emojis. Cut comment volume; never cite GSD phase, plan or requirement IDs in code comments. Kettle idiom rules apply
   (plain idiomatic Kotlin, no clever constructs, for+if over filter/forEach chains, no `!!` left where `shouldNotBeNull()` yields
   the value).
7. Never weaken a test: each rewrite checks exactly what the original checked. Never delete, rename or reorder a test method,
   never change an `@Test` annotation. Per-testcase outcome (PASS/FAIL/ERROR/SKIP) must be identical before and after.
8. Do not run full module suites (CI does that after the orchestrator pushes). Use the class-scoped runs in section 3.
   Each plan takes its own fresh before-run: baselines from other plans or from Phase 143/150 are never reused, because the
   tree drifts between plans (Phase 150 and earlier Phase 144 plans change the same modules).

## 3. Executor method

Setup (once per plan; `NN` is the plan number; `SCR` is your session scratchpad directory):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
git status --short > $SCR/144-NN-main-status-before.txt
git worktree add --detach $SCR/wt-144-NN-after master
git worktree add --detach $SCR/wt-144-NN-before master
P=.planning/phases/144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests
TOOLS=/Users/bartlomiejkozak/IdeaProjects/kettle/$P/144-tools
COUNTS=/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py
BL=$SCR/wt-144-NN-after/$P/144-baselines
mkdir -p $BL
```

`-before` stays untouched and produces the baseline; `-after` receives the edits. Both are cut from the same commit (record
`git rev-parse HEAD` in the SUMMARY). If master moves while you work (another plan committed), your baselines stay valid as long
as that commit touched none of your plan's modules; otherwise re-cut both worktrees and rerun before continuing.

Class-scoped parity run (the module test task is `test`; one run per module the plan names; replace `<module>`):

```
cd $SCR/wt-144-NN-before
FILTERS=$(python3 -I $TOOLS/scope-tests.py <module> <the plan's files of that module, space separated>)
eval ./gradlew :<module>:cleanTest :<module>:test $FILTERS --console=plain --continue --no-daemon --rerun-tasks
python3 -I $COUNTS snapshot $SCR/wt-144-NN-before/<module> $BL/<module>-144-NN.before
```

Start the before run first, in the background, as soon as the worktree exists (it does not depend on your edits). Run
`scope-tests.py` from the after worktree (same output) and run the after side only when all edits compile. After side: same command
in `wt-144-NN-after`, snapshot to `$BL/<module>-144-NN.after`, then
`python3 -I $COUNTS compare $BL/<module>-144-NN.before $BL/<module>-144-NN.after` must exit 0 (no `--allow-added-class`: Phase
144 adds no test class). `scope-tests.py` prints one `--tests` filter per class (trailing `*` selects nested classes) and, for
listed support or fixture files without test annotations, the test classes of the module that mention them. A filter that matches
no class is harmless as long as at least one filter matches. kettle-gradle-plugin takes ~20 min for its whole suite: run before and
after concurrently in the background and poll with `ls` on the results directory, never `sleep`-loop in the foreground. Tests that
need a network or a tool that is missing in the worktree (Scala/Mill/sbt probes) are SKIP in both runs; that is parity, not a gap.

A file under `src/testFixtures` (only `kettle-util/.../JarEntries.kt` at planning time) is consumed by other modules: the batch plan that
owns it (144-18; actual consumers by grep of `testFixtures(project(":kettle-util"))` plus use of `classBytesFromJar`: kettle-metadata-frontend and kettle-testkit; kettle-gradle-plugin is not a consumer; kettle-util itself has an empty filter, so the whole light module runs or is skipped, never an empty `--tests` set) names the consuming modules for a parity-only run (`scope-tests.py <consumer-module> <fixture file>` selects the consumer's
test classes that mention the file's declarations; no consumer file is edited and no consumer baseline is committed beyond the
plan's own).

Compile hygiene: take a pre-edit log in the before worktree
(`./gradlew :<module>:compileTestKotlin --console=plain --rerun 2>&1 | tee $SCR/144-NN-compile-before.log`) and a post-edit log in
the after worktree. The `e:` count must be 0 after; the multiset of `w:` lines (normalise the worktree path and line/column) must
not gain any line. `-Xreturn-value-checker=full` is on in every Kettle module: Kotest matchers are ignorable, but check
`withClue` (measured in plan 144-01) and any Kettle-written helper that returns a value (it needs `@IgnorableReturnValue`, skill
kettle-return-value-checker-warnings). Compile after every 3-5 edited files and fix before continuing.

Site inventory for your files (run in the after worktree before editing): `python3 -I $TOOLS/residual.py <your files>` prints
every site of your kinds with its line; `python3 -I $TOOLS/classify-error.py` needs a detail file, so for the `error` kind use
`python3 -I $TOOLS/census.py --detail $SCR/144-NN-detail.tsv >/dev/null` then
`python3 -I $TOOLS/classify-error.py $SCR/144-NN-detail.tsv | grep -F -f <(your file list)`. Both tools read files relative to the
current directory, so run them from the worktree root, never the main tree (the main tree holds foreign edits).

## 4. Commit recipe (temp index, literal paths)

The main tree index holds a foreign staged deletion, so never `git commit` from it. After all verification passed in the after
worktree, and after confirming that every one of your paths is clean in the main tree
(`git status --short -- <path> <path> ...` prints nothing; a path that prints is foreign-dirty: leave that file unmigrated,
record it under "Deferred: foreign-dirty", and drop it from the commit):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
OLD=$(git rev-parse HEAD)
export GIT_INDEX_FILE=$SCR/144-NN.index
git read-tree $OLD
for F in <path1> <path2> <path3>; do      # paths typed out literally, no variable lists, no globs
  BLOB=$(git hash-object -w -- $SCR/wt-144-NN-after/$F)
  git update-index --add --cacheinfo 100644,$BLOB,$F
done
TREE=$(git write-tree)
NEW=$(git commit-tree $TREE -p $OLD -m "<type>(144-NN): <summary>" -m "Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>")
unset GIT_INDEX_FILE
git update-ref -m "144-NN" refs/heads/master $NEW $OLD
git restore --source=HEAD --staged --worktree -- <path1> <path2> <path3>
git show --stat --format=%h HEAD
git status --short > $SCR/144-NN-main-status-after.txt
```

`update-ref` with `$OLD` is a compare-and-swap: if it fails because another plan committed meanwhile, rerun the whole block from
`OLD=` (a fresh `read-tree` of the new HEAD; blobs are reused; because plans own disjoint files this is safe). The SUMMARY, the
plan's `144-NN-keep.tsv` and the four baseline files are part of the same commit (write them before hashing). The `restore` line
puts your files into the main working tree and index without touching any other path. Compare the two status snapshots: the only
difference may be your own paths vanishing from "modified" and nothing else. Then `git worktree remove --force` both worktrees.

## 5. Mapping per construct

Imports (add only what the file uses; keep the file's import ordering convention; delete imports that became unused):
`io.kotest.matchers.nulls.shouldNotBeNull`, `io.kotest.assertions.withClue`, `io.kotest.matchers.shouldBe`,
`io.kotest.matchers.shouldNotBe`, `io.kotest.matchers.booleans.shouldBeTrue` / `shouldBeFalse`,
`io.kotest.matchers.types.shouldBeInstanceOf`, `io.kotest.matchers.collections.shouldHaveSize` / `shouldBeEmpty` /
`shouldNotBeEmpty` / `shouldContain`, `io.kotest.matchers.string.shouldContain` / `shouldStartWith` / `shouldEndWith`,
`io.kotest.matchers.comparables.shouldBeGreaterThan`, `io.kotest.matchers.file.shouldExist` / `shouldBeADirectory`,
`io.kotest.matchers.paths.shouldExist` / `shouldBeADirectory` (confirm names against `144-MEASUREMENTS.md`).

### 5.1 `!!` and `requireNotNull` / `checkNotNull` (decision 1)

Message policy: the `withClue` rows below apply only when the old message carries a reason, a measured value or a loop-element identity (150-RULES section 8). A message that restates the unwrap (`"x must not be null"`) is dropped and the bare `shouldNotBeNull()` stays.

| Original | Replacement |
|----------|-------------|
| `x!!` (value used) | `x.shouldNotBeNull()` (returns the non-null value) |
| `a!!.b`, `a.b!!.c`, `m[k]!!`, `f()!!` | `a.shouldNotBeNull().b`, `a.b.shouldNotBeNull().c`, `m[k].shouldNotBeNull()`, `f().shouldNotBeNull()` |
| `a?.b!!`, `a?.b!!.c` | `a?.b.shouldNotBeNull()`, `a?.b.shouldNotBeNull().c` |
| `val y = requireNotNull(x)` | `val y = x.shouldNotBeNull()` |
| `requireNotNull(x) { "msg" }` (value used or not) | `withClue("msg") { x.shouldNotBeNull() }` (a lambda message with interpolation: `withClue({ "..." })`, see 144-MEASUREMENTS for the lazy overload) |
| `requireNotNull(x)` as a statement, `x` smart-cast afterwards | bind: `val xNotNull = x.shouldNotBeNull()` and use the new name afterwards, or, if 144-MEASUREMENTS proves the contract smart-casts a stable `val`/parameter, the statement form `x.shouldNotBeNull()` is allowed for a local `val` or a parameter only |
| `checkNotNull(x)` | same as `requireNotNull(x)` (none at planning time) |
| `x!! shouldBe y` | `x.shouldNotBeNull() shouldBe y` (the infix operand stays a call expression, no parentheses needed) |
| `x?.let { ... }!!` | `x?.let { ... }.shouldNotBeNull()` |

### 5.2 `x ?: error(..)` and `x ?: fail(..)` (decision 1)

| Original | Replacement |
|----------|-------------|
| `val p = System.getProperty("k") ?: error("k is not set - run via Gradle")` | `val p = withClue("k is not set - run via Gradle") { System.getProperty("k").shouldNotBeNull() }` |
| `(a ?: b) ?: error("m")` or `a ?: b ?: error("m")` | `withClue("m") { (a ?: b).shouldNotBeNull() }` (parenthesise a left side that contains `?:`, `if`, `when`, `as`, `to`, a comparison or an infix call) |
| `x ?: error(\n    "multi-line message")` | the same shape with the message text moved into `withClue(...)` verbatim |
| `x?.let { ... } ?: error("m")` | `withClue("m") { x?.let { ... }.shouldNotBeNull() }` |
| `x ?: fail("m")` | identical to the `error` form (the clue keeps `m`) |
| `x ?: error(..)` in a property initialiser, `companion object`, top-level `val`, default argument, or `by lazy` | same replacement (it is an expression); the failure type changes from `IllegalStateException` to `AssertionError`; if a test observes the type, the site is EXCEPTION-TYPE and stays |

The message is never dropped for this construct: these messages carry instructions or reasons (which task to run, which fixture is
missing), not a restatement of values, so they stay verbatim as the `withClue` text (section 8). A message that is a `String`
template keeps its template text. A message that was a function-call expression keeps the call.

### 5.3 `check(cond)` / `require(cond)` (decision 2)

The condition becomes a matcher on the underlying value, not a boolean. Never write `(cond).shouldBeTrue()` when a value matcher
exists. `{ "msg" }` messages follow section 8 (drop only when the message merely restates the compared values).

| Condition | Replacement |
|-----------|-------------|
| `a == b` | `a shouldBe b` (check the static types, section 7) |
| `a != b` | `a shouldNotBe b` |
| `x is T` | `x.shouldBeInstanceOf<T>()` (returns the smart-cast value; bind it when `x` is used as `T` afterwards) |
| `x !is T` | `(x is T).shouldBeFalse()` (`shouldNotBeInstanceOf` FAILS on null, so it is NOT equivalent) |
| `x != null` | `x.shouldNotBeNull()` (bind when `x` is smart-cast afterwards) |
| `x == null` | `x.shouldBeNull()` |
| `c.isEmpty()` / `c.isNotEmpty()` | `c.shouldBeEmpty()` / `c.shouldNotBeEmpty()` |
| `c.size == n` | `c shouldHaveSize n` |
| `e in c`, `c.contains(e)` (collection or string) | `c shouldContain e` |
| `s.startsWith(p)` / `s.endsWith(p)` | `s shouldStartWith p` / `s shouldEndWith p` |
| `a > b`, `a >= b`, `a < b`, `a <= b` | `a shouldBeGreaterThan b`, `shouldBeGreaterThanOrEqualTo`, `shouldBeLessThan`, `shouldBeLessThanOrEqualTo` |
| `f.exists()`, `Files.exists(p)`, `Files.isDirectory(p)`, `f.isDirectory` | `f.shouldExist()`, `p.shouldExist()`, `p.shouldBeADirectory()` (use the `paths` or `file` matcher that matches the receiver type) |
| `flag`, `x.success`, `!flag` | `flag.shouldBeTrue()`, `x.success.shouldBeTrue()`, `flag.shouldBeFalse()` (a plain boolean property has no richer matcher) |
| `a && b` | one matcher statement per conjunct, in the original order |
| `a \|\| b` | no single value matcher: keep one statement `(a \|\| b).shouldBeTrue()`, record it in the ledger "Boolean fallback" |
| `false` (unconditional) | `fail("msg")` from `io.kotest.assertions.fail` (returns Nothing) |

`check` and `require` appear in two places: (1) helper code that validates the helper's own arguments and (2) assertions on a
produced result. Both are converted (decision 2), except EXCEPTION-TYPE sites. A helper whose `require` guards an argument that
a caller can pass wrongly by design (a test of that helper's argument validation) is EXCEPTION-TYPE by definition.

### 5.4 `error(..)` (decision 2 as amended 2026-11-11: every test-side `error` is replaced)

Every `error(..)` in a test source is converted unless it is an EXCEPTION-TYPE site (section 1). The replacement is chosen in this order:
1. a Kotest matcher on the underlying value, 2. a domain matcher from the catalogue of section 10 (they exist to replace
hand-written lookups and expectation blocks, each has its own test including the failure message), 3. `io.kotest.assertions.fail("m")`
(type `Nothing`, keeps control flow) or `withClue("m") { ... }` where no value matcher fits.

| Shape | Replacement |
|-------|-------------|
| `x ?: error("m")` | `withClue("m") { x.shouldNotBeNull() }` (5.2) |
| `else -> error("m")` / `"name" -> error("m")` in a `when` that must stay exhaustive or an expression | `else -> fail("m")` (keeps the branch an expression of type `Nothing`) |
| `error("unreachable")` after `Assumptions.assumeTrue(false, ..)` or a loop | `fail("unreachable")` |
| `error("m")` as the tail of a lookup helper (`return` from inside a loop, then `error("x not found (found: $found)")`) | a catalogue lookup matcher (section 10) when the helper is a KModule or annotation lookup; otherwise restructure the helper to return a nullable result and finish with `withClue("m") { result.shouldNotBeNull() }`, or keep the loop and end with `fail("m")` |
| `error("m")` inside a lambda such as `map.merge(k, v) { a, b -> error("..") }` | `fail("m")` (the lambda result type is `Nothing`, same as before) |
| `error("no response ... transcript: $t")` with a diagnostic dump | `fail("...")` with the message text verbatim (lazy interpolation is not needed, a plain call evaluates it only on the failing path) |
| `if (cond) error("m")` / `if (!cond) error("m")` | the matcher on the condition (5.3), message by section 8 |
| a `when` branch such as `"productIterator" -> error("not needed by this test")` | `"productIterator" -> fail("not needed by this test")` |
| a site inside a function whose caller is wrapped in `shouldThrow<IllegalStateException>`/`runCatching`/`catch` | EXCEPTION-TYPE: stays, ledger row |

`fail` is `io.kotest.assertions.fail`. A member or top-level function named `fail` in scope (the fixture result builders in
`PluginDeriveFixture`, `ScalaExecFixture`, `TastyDumpFixture`, `ConsumerFixture`, the sbt/Mill probes) shadows an imported top-level
`fail`: call `io.kotest.assertions.fail(..)` fully qualified, or import with an alias, and verify with the compile that the resolved
function is the Kotest one (a member `fail(message: String)` usually returns `Unit` or a result, not `Nothing`, which breaks `else ->` typing).

### 5.5 `assume*`

`Assumptions.assumeTrue/assumeFalse/assumingThat` and their imports stay byte-identical. A `check`/`require` placed next to an
`assume*` call is converted on its own merits. The count of `assume*` calls is 8 at planning time and must be unchanged.

## 6. Smart-cast and typing pitfalls (the reason this phase is not a regex job)

1. `shouldNotBeNull()` returns the value; it does not narrow the receiver variable unless the Kotest contract (measured in
   144-MEASUREMENTS) says so, and never for a `var`, a property, or a value captured in a lambda. Bind the result at the FIRST use:
   `val y = x.shouldNotBeNull()` and use `y` from then on. Do not leave a later `x!!` or `x.member` that relied on the check.
2. `!!` inside a lambda (`list.map { it.foo!! }`, `also { it.x!! }`, `assertSoftly`, `withClue { ... }`): `it.foo.shouldNotBeNull()`
   is fine inside the lambda; but a smart cast established INSIDE a `withClue { ... }` block is lost outside it (and vice versa
   a cast established before the block is lost inside when the variable is a `var`). Bind the unwrapped value to a local val
   outside the block and use it afterwards.
3. Nullable receivers in chains: `a?.b!!.c` unwraps the whole safe-call result; `a?.b.shouldNotBeNull().c` keeps that. Do not
   move the unwrap to `a`, which would turn a null `b` with non-null `a` into a pass.
4. `x ?: error("..")` in expression position (argument, initialiser, return value, string template, default argument): the
   replacement is an expression too; `withClue(..) { .. }` returns its block value (it is `inline` with a generic result). Do not
   turn it into a statement plus a later use of `x`.
5. `check`/`require` conditions become matchers on the UNDERLYING value, not on the comparison result. `check(x.size == 3)`
   becomes `x shouldHaveSize 3`, never `(x.size == 3).shouldBeTrue()`. `check(a == b)` keeps the operands, order and static
   types (`shouldBe` is effectively untyped: `longValue shouldBe 1` fails at runtime, write `1L`; see section 7).
6. A `check`/`require`/`requireNotNull` used only for its smart-cast effect (`check(x is Foo)` then `x.fooMember`): bind
   (`val foo = x.shouldBeInstanceOf<Foo>()`) and use the bound name; `shouldBeInstanceOf<T>()` returns the smart-cast value.
7. `x.shouldNotBeNull()` as the last expression of a lambda returning Unit is fine; as a statement it is ignorable. Check that a
   `withClue(..) { .. }` statement does not raise a new "unused return value" warning (a `w:` line gained fails the compile gate;
   144-MEASUREMENTS records whether it does and the fallback).
8. Failure TYPE changes: `IllegalStateException`/`IllegalArgumentException`/`NullPointerException` become `AssertionError`. The
   per-testcase parity run catches a changed outcome, but a helper that is called inside `runCatching`, `try/catch (e: Exception)`,
   `shouldThrow<..>` or a cleanup `finally` can change behaviour silently. For every helper with such a construct grep its call
   sites for those wrappers before editing (EXCEPTION-TYPE, section 1).
9. `?: error("m")` in a top-level or `companion object` initialiser: the failure surfaces as an initialiser error either way; a
   test that is SKIP-vs-FAIL sensitive to this shows up in the parity run.
10. The Kotlin `check`/`require` overloads with a `Boolean` contract also smart-cast on `check(x != null)`; after the conversion
    the contract is gone (rule 1). Search the lines after every converted `check(x != null)` / `require(x is T)` for uses of `x`.
11. Do not introduce a new `!!`, `requireNotNull`, `error` or `check` anywhere while editing. Do not change a production file.
12. `fail` shadowing: a member or top-level `fail` declared in the file, its class hierarchy or its package wins over the import
    `io.kotest.assertions.fail`. Check the resolution of every converted `error(..)`/`check(false)`; fully qualify when a clash exists.
    A `fail(..)` that stays `Unit`-typed would turn an `else` branch into a non-exhaustive or wrongly typed expression.
13. Lazy messages: `error("m")` evaluates `m` only when it fires, `withClue("m")` evaluates it at the call. Use `withClue({ ... })`
    whenever the message is not a plain string literal (a template over a possibly failing expression, a function call, a
    transcript dump); for a plain literal either form is fine.

## 7. Type-safety ledger (shouldBe is effectively untyped)

For every `check(a == b)` / `require(a == b)` rewritten to `a shouldBe b` and every `check(a != b)` rewritten to `shouldNotBe`,
read the static types of both operands and record in the SUMMARY "Type ledger" every site where they differ in any way (numeric
width, `NonEmptyString`/`Name`/`NonEmptyList` vs `String`/`List`, nullable vs non-null, `List` vs `Array`/`Sequence`, `Set` vs `List`,
expected typed `Any`). `shouldNotBe` sites need identical static types on both sides or an explicit conversion first (a mismatch
passes vacuously). A SUMMARY with an empty ledger says "no mismatched-type site found" and names how many sites it checked (0 is
a valid count for a plan with no `==`/`!=` condition).

## 8. Messages

Keep a message that carries a reason, a compiler output dump, a rendered artifact, an instruction or a measured value:
`withClue("...") { ... }`; a lazy message `{ "..." }` becomes `withClue({ "..." }) { ... }` (confirm the overload in MEASUREMENTS).
Drop a message only when it merely restates the compared values (the matcher prints actual and expected), for example
`check(result is Backed) { "expected Backed, got $result" }` becomes `result.shouldBeInstanceOf<Backed>()`. For `?: error` and
`requireNotNull(x) { msg }` the message is always kept (section 5.2). Wrap only the one assertion.

## 9. Ledgers every plan reports (SUMMARY and `144-NN-keep.tsv`)

The plan's committed `144-NN-keep.tsv` has one row per site that STAYS in the plan's files, as
`path<TAB>kind<TAB>stripped line text<TAB>reason` (kind is the census kind: bang, reqnn, check, require, error, elvis_fail;
reason is EXCEPTION-TYPE or NPE-SUBJECT only; an unreachable `error(..)` and a boolean-fallback site are rewritten, so they never appear here). `residual.py --ledger ...` consumes these files. The SUMMARY adds: Boolean fallback table, Type ledger
(section 7), Exception-type sites examined (helper, wrapper found or not), Smart-cast rebinds (file, count), Name clashes found,
Production-source sites seen (never edited).

## 10. Domain matchers (plan 144-02) and reuse of the Phase 150 catalogue

Domain matchers replace a hand-written lookup or expectation that ended in `error(..)`, `check(..)` or `requireNotNull(..)`,
modelled on `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFactsMatchers.kt` (Kotest `Matcher<T>` factory, `infix` wrapper
that applies `should`, `@IgnorableReturnValue` where callers ignore the result, a failure message that names the missing element
and what was found, and a unit test of its own that checks both the pass case and the failure-message fragments). Sources of
matchers, in the order a batch executor looks:
1. the Matcher catalogue sections of the Phase 150 SUMMARYs 150-02 (UnsupportedFeature), 150-04 (Scala3 tree), 150-05 (KModule shapes,
   MetadataDiagnostic) and 150-06 (ClassFacts, RuntimeBackingSpec). They are reused, never duplicated; their locations are
   `dev.kettle.model.testing` (kettle-model testFixtures; visible to model, mapper, metadata-frontend, tasty-emitter and
   compiler-plugin tests), `dev.kettle.testkit`, `dev.kettle.emitter.support`, `dev.kettle.metadata.support`.
2. the Matcher catalogue of the SUMMARY of plan 144-02 (lookup matchers for KModule class/function by name and for annotation
   values, only the shapes the Phase 150 catalogue lacks).
3. Kotest's own matchers.
A matcher must not assert less than the block it replaces: facts it does not cover stay as separate `shouldBe` lines.

## 11. SUMMARY format (hand-written, committed with the plan)

Sections, in this order: What changed (files, constructs rewritten per kind with counts before/after, scripted-rewrite disclosure
with the shapes and the evidence that proves them: compile plus parity); Evidence (commit hash both worktrees were cut from, per
module before/after totals table tests/failures/errors/skipped for the scoped run, `compare` exit code, compile `e:`/`w:` counts
before and after); Residual (`residual.py` over the plan's files with the plan's keep ledger: `UNEXPLAINED 0`); Kept sites
(ledger summary); Ledgers from section 9; Matchers used from the catalogue (name, site count); Deferred: foreign-dirty; Deviations; Unverified (say what was not run: IDE inspections,
a failing-assertion render of new `withClue`/matcher text, full-module runs).


## 12. Inspectors and boolean assertions (added 2026-11-12)
Section 12 of the Phase 150 rules applies unchanged: inspectors (`forSingle` returns the element, so `single { p }` plus `!!` becomes `val x = xs.forSingle { ... }`; `forSome` is NOT "any"; empty receivers pass `forAll`/`forNone` vacuously), and the boolean rule (`shouldBeTrue()` only for real flags; a recurring predicate becomes a named matcher). In this phase the relevant cases are `first { p }` / `single { p }` / `find { p }` followed by `!!`, `requireNotNull` or `?: error(..)`: prefer `forSingle { ... }` when the predicate is an assertion, `shouldNotBeNull()` on `firstOrNull { p }` when it is a plain lookup.

## Addenda from plan check (2026-11-11)

- Message evaluation: `error("m")` evaluates `m` only when the value is null, but `withClue("m")` evaluates it eagerly. Use the lazy form `withClue({ ... })` whenever the message is not a plain string literal.
- EXCEPTION-TYPE survey: besides `shouldThrow<T>`, `runCatching` and `catch`, also search `assertFailsWith`, `assertFails`, `shouldThrowAny`, `shouldThrowExactly`, `shouldThrowMessage`, and grep `src/main` for `catch (e: Exception)` / `catch (_: Exception)` that a test-side lambda could run inside, because Kotest throws `AssertionError`, which those catches miss.
- Waves are binding sequencing: the orchestrator runs plan waves in declared order even though batch plans list only 144-01 in `depends_on`.
- Closing plan 19 diffs and full-module compares: scope the `src/main` diff and the BASE-versus-HEAD compares to the Phase 144 commits only (compare against a worktree with just the 144 edits reverted), so unrelated commits made in between do not cause false failures.
