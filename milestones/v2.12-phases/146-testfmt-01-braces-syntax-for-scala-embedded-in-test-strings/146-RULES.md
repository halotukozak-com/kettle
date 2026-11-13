# Phase 146 shared rules (TESTFMT-01)

Every Phase 146 plan reads this file first. Precedence: `146-MEASUREMENTS.md` (written by plan 146-01) overrides any statement
here that it contradicts; this file overrides a plan's prose only where the plan is silent.

Tools live in `.planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-tools/`: `census.py`,
`check-braces.py`, `scope-tests.py`, `batch-lists.py`, `batch-lists.tsv` (frozen at planning time), `census-planning.tsv`,
`foreign-dirty.txt`, `gen-plans.py`. The Phase 143 parity tool is
`.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py` (`snapshot` and `compare`). Always run Python as
`python3 -B -I` (`-B`: never write `__pycache__`; a committed `__pycache__` is a defect).

## 0. Scheduling: Phase 146 runs LAST

The user placed this phase last. No Phase 146 plan may start before Phases 138-144 and 150 are complete, because they rewrite or
relocate the same test files and strings. Every plan's Preconditions check these files in the main tree; any `ls` error means STOP
and report to the orchestrator without editing anything:

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
ls .planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-VERIFICATION.md
ls .planning/phases/144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests/144-18-SUMMARY.md
ls .planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-VERIFICATION.md .planning/phases/139-fixture-02b-bulk-migration-wave/139-VERIFICATION.md .planning/phases/140-fixture-02b-closing-final-re-grep/140-VERIFICATION.md
ls .planning/phases/141-comment-02-comment-citation-re-sweep/141-04-SUMMARY.md .planning/phases/142-dedup-11-repo-wide-helper-deduplication/142-VERIFICATION.md .planning/phases/143-testutil-02-kotest-matchers/143-VERIFICATION.md
```

Waves are binding sequencing: the orchestrator runs waves in declared order even though batch plans list only 146-01 in
`depends_on`. Within Phase 146 the batch plans touch disjoint files and may share a wave (at most 3 executors per wave).

## 1. Scope

In scope: Scala source held in Kotlin strings in tracked `.kt` files under `<module>/src/test/**`, `<module>/src/testFixtures/**`
and `kettle-testkit/src/main/**` (the census scans that last set so a leftover string there is seen; at planning time it holds
none). Forms: triple-quoted raw strings (marked `//language=Scala`, `@Language("Scala")`, or recognised by Scala-only syntax),
escaped one-line strings that carry `\n` and a block header, and block headers appended line by line
(`appendLine("object X:")`). Census classes: SCALA-MARKED, SCALA-HEUR (hand-reviewed, sample at least 30 rows plus every row of
a file with `compiled=0`), ESCAPED.

Out of scope, never touched: `.scala` files and any Scala in resources; Kotlin, Java, JSON, YAML and build-script text in strings;
`kettle-*/src/main` production sources other than the testkit census scan; expected-output golden text (section 4); the
foreign-dirty files listed in section 2.

## 2. Hard constraints (copy into every executor's mind)

1. Never run `gsd-tools` write subcommands (state advance-plan, update-progress, record-session, record-metric, roadmap
   update-plan-progress, phase complete, milestone complete, commit). Read-only `gsd-sdk query` is fine. Never edit
   `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`. Never push. Never post any GitHub comment.
2. Run Gradle ONLY inside your own detached worktrees under the session scratchpad (the directory named in your environment as the
   scratchpad; never `/tmp`), never in `/Users/bartlomiejkozak/IdeaProjects/kettle`. At most 3 executors run per wave.
3. Foreign dirty files in the main tree are OFF-LIMITS (never edit, stage, stash, restore, or commit): PluginDeriveFixture.kt,
   PluginDeriveFixtureFactoryTest.kt (kettle-compiler-plugin fixture), NestedClassRouting.kt (mapper), KotlinDecls.kt and
   Scala3Tree.kt (model), MinimalClassDef.kt and QualifiedRef.kt (tasty-emitter), NonEmptyString.kt and QualifiedNameTest.kt
   (util), the staged deletion of kettle-util `QualifiedName.kt`, plus untracked `.planning/phases/149-*` content. Snapshot
   `git status --short` before starting and again before committing; every line that is not yours is foreign. A planned file
   that is foreign-dirty is NOT migrated: drop it from the commit, record it under "Deferred: foreign-dirty", the closing plan
   retries it. Worktrees are cut from `master` HEAD and never contain foreign edits; read signatures from your worktree.
4. Commit only with the temp-index recipe in section 8. Literal pathspecs only. Never `git commit -- $VAR`, never
   `git add -A`/`git add .`, never `--amend`. Verify with `git show --stat --format=%h HEAD` that only your paths appear. Never
   commit `__pycache__`, scratch files or worktree-local build output.
5. Every commit message ends with the trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
6. No emojis. Cut comment volume; never cite GSD phase, plan or requirement IDs in code comments; no explanatory comment is added
   for the brace rewrite.
7. Never weaken a test. A rewrite changes only the Scala text inside a string. Never delete, rename or reorder a test method,
   never change an `@Test` annotation, never touch the Kotlin code around a string except the pure line-number expectations that
   section 6 allows. Per-testcase outcome (PASS/FAIL/ERROR/SKIP) must be identical before and after.
8. Do not run full module suites in a batch plan (CI does that after the orchestrator pushes); use the class-scoped runs in
   section 8. Plan 146-01 (one full kettle-testkit run) and plan 146-06 (full kettle-testkit before/after) are the only exceptions.
9. Executors on Sonnet; at most three in parallel; each plan stays within its file list (about 25 files cap, 2-3 tasks).

## 3. Mapping: significant indentation to braces

The goal is that no construct whose meaning depends on line breaks remains, so a formatter that joins or re-indents lines cannot
change the program. Rewrite rules (indentation of the body is preserved; the closing brace sits at the header's indentation;
the opening brace stays on the header line; never put `{` immediately after a Kotlin `$`):

| Indentation form | Braces form |
|------------------|-------------|
| `object A:` / `class A(x: Int):` / `trait T:` / `enum E:` / `abstract class`, `case class` with a body | `object A {` ... `}` (same for class, trait, enum; `enum E {` keeps `case A, B` lines) |
| `new T:` / `new T(args):` anonymous body | `new T {` ... `}` |
| `given Ord[Int] with` (`with` at line end) | `given Ord[Int] with {` ... `}` |
| `extension (x: T):` | `extension (x: T) {` ... `}` |
| `def f(x: Int): R =` followed by a multi-line body or a body starting with a definition (`val`, `def`, `import`, `type`, `given`, `class`, ...) | `def f(x: Int): R = {` ... `}` |
| `val x =` / `lazy val x =` / `var x =` followed by a block body | `val x = {` ... `}` |
| `if c then` + multi-line body, `else` + multi-line body | `if (c) {` ... `} else {` ... `}`; an `else if` chain stays an `else if (c) {` chain |
| `while c do` / `for x <- xs do` + multi-line body | `while (c) {` ... `}` / `for (x <- xs) {` ... `}`; `for ... yield` with a block becomes `for (...) yield {` |
| `try` / `catch` / `finally` blocks | `try {` ... `} catch {` case lines `} finally {` ... `}` |
| `x match` + case lines | `x match {` ... `}`; the body of a `case ... =>` needs no braces |
| lambda-colon `xs.foreach: x =>` / `foo:` argument block | `xs.foreach { x =>` ... `}` / `foo {` ... `}` |
| `end X` markers | deleted (they are only legal after an indentation block or a brace block of the same name; braces make them redundant) |
| `def f = expr`, `def f =` + ONE-line expression body, one-line `if a then b else c`, `case x => expr` | unchanged: a join cannot change their meaning, and the check script does not flag them |
| One-line collapsed fixture `object A: def f = 1` / `class A: val x = 1` / `given T with def f = 1` | multi-line braced form: `object A {` newline `  def f = 1` newline `}` (one statement per line in the original's logical order; the original joined statements stay in order) |

Scala keywords, names, literals, string literals, comments and the order of statements are never altered. A `//` comment on a
header line stays at the end of the header line, after the brace. Brace style is K&R (`{` on the header line), never Allman.
Mixed forms are not left behind: if any block of a string was rewritten, every indentation-significant opener of that string is.
`-no-indent` is not added to any compiler option. `-rewrite`/`-source` flags are not used; the rewrite is made by hand (or by a
script whose output the executor reads in full), because the compiler's own indent-to-brace rewrite is not available inside
strings.

## 4. Compiled strings versus textual strings

Classify EVERY Scala string of the plan's files before editing (sink trace: follow the `val`/`const val`/parameter/function
result to where the text is consumed) and record the class in the SUMMARY string ledger (`path:line`, class, proof):

- COMPILED: the text reaches a real Scala compiler in a test that this plan's class-scoped run executes (ScalaExecFixture,
  ScalaOracle, TastyDumpFixture, ConsumerFixture compile, PluginDeriveFixture, `scala-cli`, scalac/dotty on a written `.scala`
  file). A wrong rewrite fails the test (E018, parse errors). Proof: the parity run is green.
- EXTERNAL-TOOL: the text is a build or script file for sbt, Mill or scala-cli (`build.sbt`, `build.mill`, Scala CLI script
  directives). Rewrite as for COMPILED only if the file actually uses indentation constructs the census flagged; proof is the
  test run when the tool exists on the machine. A test that is SKIPPED locally (missing sbt/mill/scala-cli binary or assumption
  not met) proves nothing: list it in the SUMMARY under "Not proven locally" and in the closing plan's CI hand-off. Do not skip
  the rewrite because of that.
- TEXT-INPUT: the text is only inspected as text (parsed by Kettle's own metadata or mapper code, hashed, written to a jar,
  compared for equality with another string built from the same source). A rewrite is applied to the input AND to every expected
  string that is derived from it by copy (find them by searching the test for a distinctive line of the string). Equality after
  the rewrite must hold in the same test; the parity run is the proof.
- GOLDEN-STAYS: the string is EXPECTED OUTPUT produced by Kettle's emitter or by a Scala tool and compared textually (rendered
  Scala printer output, TASTy dump text). Its form is dictated by the producer, so it is NOT rewritten; add a row
  `path<TAB>start_line<TAB>GOLDEN-STAYS` to the plan's `146-NN-keep.tsv`. If the producer's output form itself would have to
  change, STOP and report instead of editing production code.
- NOT-SCALA: a heuristic false positive (Java, Kotlin, text). Leave it, record `path<TAB>start_line<TAB>NOT-SCALA` in the keep
  file. Every file with `compiled=0` in the census gets its strings read by hand.

## 5. Strings, templates and margins

- Raw strings with `trimIndent()` / `trimMargin()`: added lines (closing braces) keep the string's common indentation (the same
  leading spaces as the header line) and, for `trimMargin`, the `|` prefix. Compare the resulting margin before and after: the
  Scala text after trimming must differ only by the allowed tokens (section 7, `--tokens`).
- Kotlin templates: a raw string with `$name` or `${...}` keeps its templates byte for byte; never write `{` right after a `$`;
  an existing `${'$'}` escape is untouched. Interpolated strings are compiled, so run the class (section 8).
- Escaped strings (`"object X:\n  def f = 1"`) and line-by-line builders (`appendLine("...")`, `listOf("..", "..").joinToString("\n")`)
  are rewritten in the same style on the same lines; keep the escape forms (`\n`, `\"`) as they are. A one-line escaped fixture
  that becomes several statements stays ONE Kotlin string (use `\n` inside) unless the file already splits similar strings.
- Do not reflow, re-wrap or re-indent anything the rules in section 3 do not touch; do not "fix" unrelated Scala style.
- A raw string that Kettle's own parser or a TASTy position check consumes by line is a position-sensitive string, section 6.

## 6. Position-sensitivity and line numbers

A braces rewrite adds one closing-brace line per converted block and splits collapsed lines, so every later line in the string
moves. Before editing a file, list every assertion or expected text in it (and in the helpers it calls) that depends on a
position: diagnostics with `file.scala:LINE[:COL]`, `[E0xx]` compiler messages with line numbers, TASTy/Position tables,
`LineNumberTable`, `startLine`/`line`/`column` values, "at line N" strings, sourcemap-style output. The census flags files with
such patterns in column `pos` (heuristic; the executor greps each edited file again and reads the hits). Method for each such
assertion: (1) record BEFORE the edit what the run produces; (2) after the edit recompute from the AFTER run; (3) change only the
expected number, to the value the AFTER run produces and the string layout explains (state the added/shifted lines), never a
range, regex or removal; (4) record every change in the SUMMARY "Position ledger" (`path:line`, old, new, cause). A position
assertion that cannot be explained by the string layout is a regression: revert that file's edit and report. If an assertion
spans a Scala string and a Kotlin literal that must stay in sync, edit both.

Where possible, avoid shifting: put an opening brace on the header line, remove `end` markers (this removes lines), and when a
rewrite would otherwise shift a position-checked line, state it in the ledger rather than padding with blank lines.

## 7. The residual and sanity check (IntelliJ formatting survival)

IntelliJ cannot be run by an executor, so survival of formatting is verified by a script instead of a reformat. It proves that no
construct remains whose meaning an indentation or line-join change could alter:

```
python3 -B -I .planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-tools/check-braces.py \
  --balance --tokens $SCR/wt-146-NN-before --ledger <phase>/146-NN-keep.tsv <the plan's files, literal>
```

Run from the after worktree root. It reports `RESIDUAL path:line counter=n` for each remaining indentation-significant
construct, `UNBALANCED` for a Scala string with unequal `{`/`}` counts, and `TOKENS path:line +tok -tok` when the multiset of
Scala tokens differs from the before checkout beyond `{`, `}`, `end` markers and a header's trailing `:`/`with`/`then`/`do`.
A plan is complete only when it prints nothing (exit 0) except rows explained by the keep file. A TOKENS line is investigated
(it means an edit went beyond the mapping, for example a re-typed word); a justified difference is written to the SUMMARY. The
closing plan runs the check repo-wide with `--all`. The check also scans escaped one-line strings and builder lines (`"object X:\n  def f = 1"`, `appendLine("object Y:")`, `appendLine("  def run: String =")`) and reports them as `RESIDUAL path:line esc_open=1` / `esc_eq=1` (an `esc_eq` hit on a harmless one-expression `def` is ledgered, not braced). `check-braces.py --selftest` runs the regression files `detector-selftest.kt.txt`, `detector-selftest-ok.kt.txt` and `detector-selftest-tokens.txt` (every construct form must be FLAGGED, the braces forms must not be, converted lambda-colons must not raise TOKENS rows) and every plan runs it. The check's detectors are the census counters; it is a heuristic over the
patterns of section 3 and is part of the evidence, not a replacement for the compile run. The simulated collapse argument is
recorded once in the closing SUMMARY: joining a header line ending in `{` with its first body line still yields valid Scala,
which is exactly why braces survive a formatter that collapses lines.

## 8. Executor method

Setup (once per plan; `NN` is the plan number; `SCR` is your session scratchpad directory):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
git status --short > $SCR/146-NN-main-status-before.txt
git worktree add --detach $SCR/wt-146-NN-after master
git worktree add --detach $SCR/wt-146-NN-before master
P=.planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings
TOOLS=/Users/bartlomiejkozak/IdeaProjects/kettle/$P/146-tools
COUNTS=/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py
BL=$SCR/wt-146-NN-after/$P/146-baselines
mkdir -p $BL
```

`-before` stays untouched at HEAD and produces the baseline (a FRESH before-run per plan; never reuse another plan's
baseline); `-after` receives the edits. Both are cut from the same commit (record `git rev-parse HEAD` in the SUMMARY).
Class-scoped parity run (the module test task is `test`; replace `<module>`):

```
cd $SCR/wt-146-NN-before
FILTERS=$(python3 -B -I $TOOLS/scope-tests.py <module> <the plan's listed files for that module, space separated>)
eval ./gradlew :<module>:cleanTest :<module>:test $FILTERS --console=plain --continue --no-daemon --rerun-tasks
python3 -B -I $COUNTS snapshot $SCR/wt-146-NN-before/<module> $BL/<module>-146-NN.before
```

Start the before run first, in the background, as soon as the worktree exists; run `scope-tests.py` from the after worktree (same
output) and run the after side only when all edits pass `check-braces.py`. After side: same command in `wt-146-NN-after`,
snapshot to `$BL/<module>-146-NN.after`, then `python3 -B -I $COUNTS compare $BL/<module>-146-NN.before $BL/<module>-146-NN.after`
must exit 0 (no `--allow-added-class`: this phase adds no test class). `scope-tests.py` prints one `--tests` filter per class
(trailing `*` selects nested classes) and, for listed support or fixture files without test annotations
(for example `KettleConsumerSampleProject.kt`, `SbtPluginFixture.kt`, `MillPluginFixture.kt`, `RuntimeContract.kt`), the test classes
of the module that mention them; a filter that matches no class is harmless as long as at least one matches. Slow module
kettle-gradle-plugin: run before and after concurrently in the background and poll with `ls` on the results directory, never
`sleep`-loop in the foreground. A class whose testcases are all SKIPPED in both runs is recorded in "Not proven locally".

Compile hygiene: a rewrite changes strings only, so `:<module>:compileTestKotlin` must stay at 0 `e:` and an identical
multiset of `w:` lines (normalise path and line/column); take the pre-edit log in the before worktree
(`./gradlew :<module>:compileTestKotlin --console=plain --rerun 2>&1 | tee $SCR/146-NN-compile-before.log`) and a post-edit log
in the after worktree.

Commit recipe (temp index, literal paths). The main tree index holds a foreign staged deletion, so never `git commit` from it.
After all verification passed, and after confirming that every one of your paths is clean in the main tree
(`git status --short -- <path> <path> ...` prints nothing; a path that prints is foreign-dirty: leave it unmigrated, record it,
drop it from the commit):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
OLD=$(git rev-parse HEAD)
export GIT_INDEX_FILE=$SCR/146-NN.index
git read-tree $OLD
for F in <path1> <path2> <path3>; do      # paths typed out literally, no variable lists, no globs
  BLOB=$(git hash-object -w -- $SCR/wt-146-NN-after/$F)
  git update-index --add --cacheinfo 100644,$BLOB,$F
done
TREE=$(git write-tree)
NEW=$(git commit-tree $TREE -p $OLD -m "<type>(146-NN): <summary>" -m "Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>")
unset GIT_INDEX_FILE
git update-ref -m "146-NN" refs/heads/master $NEW $OLD
git restore --source=HEAD --staged --worktree -- <path1> <path2> <path3>
git show --stat --format=%h HEAD
git status --short > $SCR/146-NN-main-status-after.txt
```

`update-ref` with `$OLD` is a compare-and-swap: if it fails because another plan committed meanwhile, rerun the whole block from
`OLD=` (blobs are reused). The SUMMARY, the keep file and the baselines are part of the same commit (write them before
hashing). Compare the two status snapshots: the only difference may be your own paths vanishing from "modified". Then
`git worktree remove --force` both worktrees. `git show --stat HEAD` must list only the plan's files: no `__pycache__`.

## 9. Ledgers every batch plan reports (SUMMARY and `146-NN-keep.tsv`)

- String ledger: every Scala string of the plan's files, `path:line`, census class, sink class (section 4), openers converted,
  proof (test class run, or the keep row).
- Position ledger (section 6): changed expected numbers, or "no position-dependent assertion in these files" with the grep
  command and its hit count.
- Keep file `146-NN-keep.tsv` (tab separated: path, string start line, reason), reasons GOLDEN-STAYS, NOT-SCALA, or an explained
  other; the file exists even when empty (header comment only).
- Not proven locally: classes skipped in both runs, EXTERNAL-TOOL strings whose tool was absent.
- Check-script output (empty), parity table per module (tests/failures/errors/skipped before and after, `compare` exit code),
  compile `e:`/`w:` counts before and after.
- Deferred: foreign-dirty files.

## 10. SUMMARY format (hand-written, committed with the plan)

Sections, in this order: What changed (files, openers converted per construct kind, scripted-rewrite disclosure with the
evidence that proves it: check script plus parity); Evidence (commit hash both worktrees were cut from, a before/after totals
table, `compare` exit code, compile counts); String ledger; Position ledger; Residual check output; Not proven locally; Kept
sites; Deferred: foreign-dirty; Deviations; Unverified (say what was not run: IDE reformat, full-module runs, CI).
