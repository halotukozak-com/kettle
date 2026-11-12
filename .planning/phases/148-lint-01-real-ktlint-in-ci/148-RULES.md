# Phase 148 shared rules (LINT-01)

Every Phase 148 plan reads this file first. Precedence: `148-MEASUREMENTS.md` (written by plan 148-01) overrides any number or
choice here that it contradicts; this file overrides a plan's prose only where the plan is silent.

Directory `P` = `.planning/phases/148-lint-01-real-ktlint-in-ci`. Tools in `P/148-tools/`: `ktlint-census.py` (parses a ktlint
`--reporter=plain --relative` log into censuses), `javap-parity.py` (behaviour-unchanged proof for formatting-only commits),
`foreign-dirty.txt`, `census-planning.tsv` and `unparseable-planning.txt` (planning-time measurements, HEAD 00c693c4, ktlint
1.8.0 CLI). Parity helpers from other phases (they exist today): test snapshot/compare
`.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py` (`snapshot <module-dir> <prefix>` and
`compare <before> <after>`), class filters
`.planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-tools/scope-tests.py`
(`scope-tests.py <module> <files...>` prints `--tests` filters). Always run Python as `python3 -B -I` (never write
`__pycache__`; a committed `__pycache__` is a defect).

## 0. Scheduling and the two modes

ktlint output depends on exact line layout, and Phases 144, 146, 149 and 150 still rewrite test and main Kotlin sources. So:

- Plans 148-01 (measure) and 148-02 (Gradle wiring) change no formatting and may run at any time.
- Plans 148-03, 148-04, 148-05 (mass formatting) run ONLY after Phases 144, 146, 149 and 150 are complete. Each of them has the
  ordering gate below in its Preconditions; any `ls` error means STOP, edit nothing, report to the orchestrator.
- Plan 148-06 (CI wiring) runs after Phase 147 (the `lint` job it extends) and after 148-02. In MODE A (default) it also runs
  after 148-03..05, so the tree is clean and the check lands green with no baseline.
- MODE B (fallback, only if the orchestrator must land LINT-01 while 144/146/149/150 are still running): run 01, 02, 06 and let
  06 generate `config/ktlint/baseline.xml` from HEAD at that moment (baseline entries are keyed by file, line, column and rule,
  so any later edit of a baselined line invalidates its entry and turns the job red; Mode B therefore needs no
  other phase to commit a `.kt` change between the baseline commit and the push). 03-05 then run later and 07 shrinks the
  baseline to the residual ledger (empty if every residual is fixed or suppressed in source).

Ordering gate (Preconditions of 03, 04, 05; run from the main tree):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
ls .planning/phases/144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests/144-18-SUMMARY.md
ls .planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-06-SUMMARY.md
ls .planning/phases/149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v/149-VERIFICATION.md
ls .planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-VERIFICATION.md
ls .planning/phases/148-lint-01-real-ktlint-in-ci/148-02-SUMMARY.md
```

At planning time (2026-11-11) the first four are MISSING by design; the `ls` commands in this file were each run against the
repository at planning time and every path outside Phases 144/146/149/150 and later 148 outputs exists.

Phase 147 gate (Preconditions of 06):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
ls .planning/phases/147-ci-par-01-parallel-ci-jobs/147-07-SUMMARY.md
grep -n '^  lint:' .github/workflows/ci.yml
```

## 1. Scope

Checked: tracked `*.kt` under every module's `src/**` (main, test, testFixtures), `buildSrc/src/**` and `examples/**`, EXCEPT
(a) `src/test/resources/**` fixture sources (section 2), (b) the vendored arrow trees already disabled in `.editorconfig`,
(c) files ktlint cannot parse (section 3, listed in `config/ktlint/unparseable.txt`). Not checked, by design: `*.gradle.kts`
(`.editorconfig` already disables them), `*.scala` (scalafmt is a noted NON-GOAL of this phase: `.scalafmt.conf` stays run by
nothing), `*.java`, YAML.

## 2. Resource fixtures are excluded (Claude's discretion, flagged for user review)

Planning-time measurement: 3759 of 4606 violations (388 of 520 files; plan 148-01 re-measured 3867 of 5505 violations in 426 of 612 files, so these exclusions are a hard requirement of the ktlint task and `.editorconfig`) are in `kettle-compiler-plugin/src/test/resources/
pluginDeriveFixtures/**` (475 `.kt` files). They are compiler INPUT, not Kettle source; tests compare their output and
diagnostics positions against `expected.*` files beside them, and reformatting them is not behaviour-neutral by
construction. The exclusion uses the mechanism `.editorconfig` already uses for the vendored arrow trees (a
`ktlint = disabled` section), so the IDE ktlint plugin and the CLI agree. Plan 148-01 re-measures; plan 148-02 writes the
section.

## 3. Unparseable files are recorded, never silently skipped

Planning-time measurement: ktlint 1.8.0 reports `Not a valid Kotlin file` for 188 of the 628 non-resource `.kt` files (46 main,
142 test). Causes seen: name-based destructuring `for ((val a, val b) in ...)`, collection-literal destructuring
`for ([a, b] in ...)`, `val [a, b] = ...`, lambda `{ [_, vp] -> ... }`, and `companion { ... }` blocks (flags
`-Xcollection-literals` and `-Xcompanion-blocks-and-extensions` in six modules, Kotlin line 2.5.0-Beta2). The file list is
committed as `config/ktlint/unparseable.txt`. Two mechanisms keep it honest: (1) `ktlintCheck` excludes exactly the listed
files and reports their count; (2) a guard in the same task re-runs ktlint on ONLY the listed files and fails when a listed file
now parses (stale entry: delete it, it is covered from then on) or when an unlisted file fails to parse (new entry needs a
recorded reason). The list shrinks when ktlint catches up with the Kotlin line; plan 148-01 measures the newest ktlint release
available at execution time.

## 4. Hard constraints (copy into every executor's mind)

1. Never run `gsd-tools` write subcommands (state advance-plan / update-progress / record-session / record-metric, roadmap
   update-plan-progress, phase complete, milestone complete, commit). Read-only `gsd-sdk query` is fine. Never edit
   `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`. Never push. Never post any GitHub comment.
2. Run Gradle ONLY inside your own detached worktrees under the session scratchpad (the directory named in your environment as
   the scratchpad; never `/tmp`), never in `/Users/bartlomiejkozak/IdeaProjects/kettle`. At most 3 executors run per wave.
   Never run the whole-repo test suite; CI does that after the orchestrator pushes.
3. Foreign dirty files in the main tree are OFF-LIMITS (never edit, stage, stash, restore or commit): PluginDeriveFixture.kt,
   PluginDeriveFixtureFactoryTest.kt, NestedClassRouting.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt, QualifiedRef.kt,
   NonEmptyString.kt, QualifiedNameTest.kt, the staged deletion of kettle-util `QualifiedName.kt`, plus untracked
   `.planning/phases/149-*` and `150-*` content (full list: `P/148-tools/foreign-dirty.txt`). Snapshot `git status --short`
   before starting and again before committing; every line that is not yours is foreign. A planned file that is foreign-dirty is
   NOT formatted: drop it from the commit and record it under "Deferred: foreign-dirty"; plan 148-07 retries it. Worktrees are
   cut from `master` HEAD and never contain foreign edits.
4. Commit only with the temp-index recipe in section 8. Literal pathspecs. Never `git commit -- $VAR`, never
   `git add -A` / `git add .`, never `--amend`. Verify with `git show --stat --format=%h HEAD` that only your paths appear.
   Never commit `__pycache__`, scratch files or worktree-local build output.
5. Every commit message ends with the trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
6. No emojis. Cut comment volume; never cite GSD phase, plan, requirement or decision IDs in code or Gradle-script comments.
7. A mass-format commit contains ONLY whitespace/layout changes to `.kt` files (plus the plan's own SUMMARY and ledger under
   `P/`), never a behaviour edit, never a Gradle/CI/docs change, and is never combined with a feature change. Proof is section 6.
8. Executors run on Sonnet; at most three in parallel; each plan stays inside its file list.

## 5. ktlint integration (decision, validated by 148-01)

ktlint CLI (`com.pinterest.ktlint:ktlint-cli`, classifier `all`, exact version pin in `gradle/libs.versions.toml` key
`ktlint`) run through a cacheable task class in `buildSrc` (`KtlintCheckTask`, plus `ktlintFormat` and `ktlintBaseline`
registrations), not the community Gradle plugin. Reasons: ktlint embeds its OWN Kotlin compiler for parsing, so neither route
tracks `kettleKotlinVersion`; the plugin adds a plugin-version coupling and a worker classloader for no parsing benefit; the CLI
jar is one pinned coordinate resolved through the existing `detachedJarProbe` helper in `buildSrc/KettleGradleHelpers.kt`.
Plan 148-01 re-verifies this against the measured parse results and the newest published versions; if 148-01 finds the CLI
unusable (for example the `all` jar missing at the chosen version) it records the switch in `148-MEASUREMENTS.md` and plan 02
follows it.

Task contract (Gradle-hygiene requirements recorded for this phase):
- Configuration cache: the task reads no `Project` at execution time, takes the ktlint classpath as a `ConfigurableFileCollection`,
  the file set as a `ConfigurableFileCollection`, the editorconfig/baseline/unparseable list as `RegularFileProperty`, and
  `ExecOperations` by `@Inject`. `./gradlew ktlintCheck --console=plain` run twice in one worktree must print `Configuration cache
  entry stored` then `Configuration cache entry reused` and no line matching `cache problem` (case-insensitive);
  `... | grep -i "configuration cache"` shows only those two kinds of line.
- Cache-clean: `@CacheableTask`, `@PathSensitive(RELATIVE)` inputs, a declared report output file under `build/reports/ktlint/`;
  the second run says `UP-TO-DATE`; after `clean` with the build cache on, `FROM-CACHE`. The task never writes into the source
  tree except `ktlintFormat` (not cacheable, not part of `check`).
- No planning citations and no `as String?` casts in Gradle files (use `findStringProperty` from the buildSrc helpers).
- `ktlintCheck` is NOT wired into `check` (decision D-06): `test-rest` runs `./gradlew build`, which includes `check`, once per
  Scala leg, so wiring it would run ktlint in every Scala leg of a test job. The `lint` CI job is the only caller, on one leg
  (plan 06); locally `./gradlew ktlintCheck` and `./gradlew ktlintFormat` are the commands.

## 6. Behaviour-unchanged proof for a formatting commit

Ktlint changes whitespace and line breaks. Plan 148-01 measured that the class files are NOT identical under literal `javap -c`: of 3385 classes 30 differ only by `nop`, instruction offsets and local-variable slots, and 4 (ClassMemberVarargMappingTest, SuspendMappingTest, FixtureDirectoriesKt, SqldelightRuntimeRealLibraryConsumerProofTest) hold one spilled temporary local around an inline call (candidate rules multiline-if-else, if-else-wrapping, chain-method-continuation). So the proof is the NORMALISING `javap-parity.py` built by plan 148-02 (nop, offsets, branch targets as ordinals and local slots in first-use order normalised; opcodes, constants, invoked members, field references and member order untouched): it must print `differences=0`; every remaining STRUCTURAL-DIFF class is bisected by candidate rule and hand-fixed, or accepted in an ACCEPTED-STRUCTURAL table of the plan's parity file only when it is the one-spilled-temporary-local shape and the class-scoped test parity exits 0. Any other structural difference reverts the hunk. For the module set the plan
formats: build the module at the pre-format commit in `wt-148-NN-before` and at the formatted tree in `wt-148-NN-after`
(`./gradlew :<module>:testClasses --console=plain` for each module; `kettle-testkit` and `kettle-compiler-plugin` also need
nothing more than `testClasses`), then run `javap-parity.py <before-module-dir> <after-module-dir> ...` for every formatted
module; it must print `differences=0` (identical class sets, identical normalised `javap -c -p -constants` text, string constants included) or list only accepted structural classes. Then the
class-scoped test parity of the changed TEST classes: `scope-tests.py` output as `FILTERS`, `./gradlew :<module>:cleanTest
:<module>:test $FILTERS --continue --no-daemon --rerun-tasks` in both trees, `test-counts.py snapshot` and `compare` exit 0.
Compile hygiene: `:<module>:compileKotlin :<module>:compileTestKotlin` print 0 `e:` lines and the same multiset of `w:` lines
(normalise path and line/column) before and after.

## 7. Residual ledger (non-autocorrectable findings)

After `ktlintFormat`, some findings remain (long unsplittable lines, `no-consecutive-comments`, `kdoc`, `property-naming`,
`no-wildcard-imports`, `filename`). Each remaining finding gets a row in `P/148-NN-residual.tsv`
(`path<TAB>rule<TAB>count<TAB>disposition<TAB>reason`) with disposition:
- FIXED: a hand edit that cannot change behaviour (wrap a comment, split a signature, reorder an import, rename a local
  `private val` with a ktlint-clean spelling). A rename of a public or file-class name (`filename` rule: the file class
  `FooKt` is part of the JVM name) is NEVER a FIX.
- SUPPRESSED: `@Suppress("ktlint:standard:<rule>")` on the narrowest declaration, or `@file:Suppress(...)` for file-level rules
  (`filename`). `Suppress` has SOURCE retention, so class files are unchanged; the `javap-parity.py` run proves it. The reason is
  recorded in the ledger and nowhere in code (no comment).
Never `ktlint = disabled` a rule in `.editorconfig` to make a count smaller; rule changes are a user decision.

## 8. Executor method

Setup (once per plan; `NN` is the plan number; `SCR` is the session scratchpad directory):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
git status --short > $SCR/148-NN-main-status-before.txt
git worktree add --detach $SCR/wt-148-NN-before master
git worktree add --detach $SCR/wt-148-NN-after master
P=.planning/phases/148-lint-01-real-ktlint-in-ci
TOOLS=/Users/bartlomiejkozak/IdeaProjects/kettle/$P/148-tools
COUNTS=/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py
SCOPE=/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-tools/scope-tests.py
```

`-before` stays untouched at HEAD; `-after` receives the edits. Both are cut from the same commit (record `git rev-parse HEAD` in
the SUMMARY). Start the before-side `testClasses` build in the background as soon as the worktree exists and poll with `ls`
on `build/classes`, never `sleep`-loop in the foreground.

Commit recipe (temp index, literal paths). The main tree index holds a foreign staged deletion, so never `git commit` from it.
Before it, confirm every one of your paths is clean in the main tree (`git status --short -- <path> <path> ...` prints nothing;
a path that prints is foreign-dirty: drop it, record it):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
OLD=$(git rev-parse HEAD)
export GIT_INDEX_FILE=$SCR/148-NN.index
git read-tree $OLD
for F in <path1> <path2> <path3>; do      # paths typed out literally, no variable lists, no globs
  BLOB=$(git hash-object -w -- $SCR/wt-148-NN-after/$F)
  git update-index --add --cacheinfo 100644,$BLOB,$F
done
TREE=$(git write-tree)
NEW=$(git commit-tree $TREE -p $OLD -m "<type>(148-NN): <summary>" -m "Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>")
unset GIT_INDEX_FILE
git update-ref -m "148-NN" refs/heads/master $NEW $OLD
git restore --source=HEAD --staged --worktree -- <path1> <path2> <path3>
git show --stat --format=%h HEAD
git status --short > $SCR/148-NN-main-status-after.txt
```

`update-ref` with `$OLD` is a compare-and-swap: if another plan committed meanwhile, rerun from `OLD=` (blobs are reused).
Format plans have many files: type them literally in a plan-local script file under `$SCR` (generated by `git diff --name-only`
in the after worktree, then pasted as a literal list into the commit script; no glob, no variable pathspec to git itself).
The SUMMARY, ledgers and evidence files are part of the same commit. Compare the two status snapshots: the only difference may
be your own paths vanishing from "modified". Then remove both worktrees (`git worktree remove --force`). `git show --stat HEAD`
must list only the plan's files.

## 9. SUMMARY format

Hand-written, committed with the plan: HEAD commit measured from, per-task evidence (command and key output lines), the residual
ledger totals, "Deferred: foreign-dirty", "Not proven locally" (what only CI can prove), and for format plans the
`javap-parity.py` and `compare` outputs verbatim.
