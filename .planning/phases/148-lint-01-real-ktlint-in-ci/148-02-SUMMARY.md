# Phase 148 Plan 02: ktlint Gradle wiring Summary

`ktlintCheck`, `ktlintFormat`, `ktlintBaseline` and `ktlintUnparseableList` are wired into the root build through a buildSrc
task class (`buildSrc/src/main/kotlin/KettleKtlint.kt`), test-first. Measured from master `fb302cd7`; ktlint-cli 1.8.0 `all`
jar, SHA-256 `369ad2b789f95a011f807e1fcb690ccef80bd7cd014fd139e73ae82dcc0baeab` verified against the jar Gradle resolved
(matches the 148-01 value).

## Commands

- `./gradlew ktlintCheck` (cacheable; fails on any violation; guards the unparseable list both ways; report in
  `build/reports/ktlint/ktlint.txt`).
- `./gradlew ktlintFormat` (uncacheable, rewrites sources in place over the checked set; prints the findings it cannot fix and
  does not fail on them).
- `./gradlew ktlintBaseline` (uncacheable; deletes and regenerates `config/ktlint/baseline.xml`; `ktlintCheck` and the
  other tasks pass `--baseline` only when that file exists).
- `./gradlew ktlintUnparseableList` (rewrites `config/ktlint/unparseable.txt`, sorted, repo-relative, from ktlint's own
  `Not a valid Kotlin file` output).
- `-Pkettle.ktlintPaths=<comma-separated path or glob list>` restricts check, format and baseline to those repo-relative
  paths (an `@Input`, so cached results differ per value); the whole-repo run has no such property.
- None of the four is wired into `check`.

## Results

- Unparseable list regenerated at this plan's execution time: 189 files (planning-time 148-unparseable.txt: 189), byte
  identical to `148-unparseable.txt`; causes are the 148-01 totals (companion blocks 130, collection destructuring 51,
  name-based destructuring 8) since the list did not change.
- Checked set: 1247 files checked plus 189 excluded unparseable = 1436 candidate files (719 non-resource tracked `.kt` +
  716 `src/test/resources` tracked `.kt` = 1435, plus this plan's own untracked `KettleKtlint.kt`); the resolved set was
  compared with `git ls-files` and differs only by that new file. Resource fixtures are linted through ktlint and disabled by
  the new `.editorconfig` sections (`[kettle-*/src/test/resources/**/*.kt]`, `[examples/**/src/test/resources/**/*.kt]`).
- Whole-repo `./gradlew ktlintCheck` on the pre-format tree (expected to fail): `ktlint: checked 1247 files, excluded 189
  unparseable files (config/ktlint/unparseable.txt)`, 1830 violations in 204 files, 0 unparseable-list problems, BUILD FAILED.
  Per module: kettle-mapper 653, kettle-compiler-plugin 338, kettle-tasty-emitter 319, kettle-testkit 247, kettle-consumer 86,
  kettle-model 72, kettle-metadata-frontend 49, kettle-gradle-plugin 45, kettle-util 16, buildSrc 10 (before this plan's own file
  was formatted; 8 of them were in `KettleKtlint.kt`, now clean), examples 3. Top rules: chain-method-continuation 774,
  argument-list-wrapping 295, max-line-length 223, function-signature 211, parameter-list-wrapping 103, function-literal 76,
  indent 30, binary-expression-wrapping 23. 148-01 measured 1638 non-resource violations on its older base; the tree gained
  test code since (+192).
- `verify-ktlint-task.sh`: RED before the implementation (checks 1-6 and 8 FAIL, 7 passes vacuously; task `ktlintCheck` not
  found), then GREEN: 8 of 8 PASS (violation named with file and rule; clean set; stale listed entry "now parses: ...";
  unlisted `companion { }` file fails naming it; resource fixture not linted; config cache stored then reused with no problem
  line, second `:ktlintCheck UP-TO-DATE`, after removing `build/reports/ktlint` `:ktlintCheck FROM-CACHE`; `check --dry-run`
  lists no ktlint task; `ktlintUnparseableList` byte-identical on the committed tree and picks up a new probe).
- Configuration cache on two whole-repo `ktlintCheck` runs (both failing on violations): the only cache line is
  `Configuration cache entry reused.`, no problem line.
- `OFFENDERS` version-literal grep (ci.yml `lint` job logic, run from a scratch script): empty. `grep -rn "as String?"
  --include=*.gradle.kts .`: empty. `:kettle-util:compileKotlin`: 0 `e:`, 0 `w:` lines.
- `ktlintFormat` and `ktlintBaseline` were exercised on a throwaway probe only (format inserted the missing blank lines;
  baseline wrote `config/ktlint/baseline.xml`, then `ktlintCheck` passed with it; the baseline file and probe were removed).
- `javap-parity.py` now normalises nop, offsets (branch, switch and exception-table targets as ordinals), local slots in
  first-use order and constant-pool indices; prints `classes compared=N normalised-noise=M differences=K`,
  `STRUCTURAL-DIFF <class> <member> before: .. | after: ..`; `--raw` keeps the old literal compare. 13 unit tests in
  `test_javap_parity.py` pass (written first; the first run failed on import). Self-compare of `kettle-util` classes:
  `classes compared=24 normalised-noise=0 differences=0`.

## Deviations from Plan

1. [Rule 3] `findStringProperty` does not exist in this tree (only `findTypedProperty`); the property is read with
   `providers.gradleProperty("kettle.ktlintPaths")` in buildSrc, which is the configuration-cache-correct form and needs no cast.
2. [Design] The source `ConfigurableFileCollection` always holds the whole tree; `kettle.ktlintPaths` is a filter applied at
   execution time, and the unparseable list is subtracted at execution time (not configuration time). Reason: a listed file's
   content must stay a task input in every mode, and reading the list at configuration time is not tracked by the cache.
3. [Design] Editorconfig, unparseable list and baseline are `ConfigurableFileCollection` inputs (a missing file is empty, not a
   validation failure), instead of `RegularFileProperty`.
4. [Scope] No `wt-148-02-before` and separate `-after` worktrees: the agent's own worktree served as the after tree, so there
   was no before/after pair for compile hygiene beyond the 0 `w:`/0 `e:` check on `:kettle-util:compileKotlin`.
5. [Plan text] The plan's verify command `python3 -B -I -m unittest test_javap_parity` cannot import the module (`-I` drops
   the working directory from `sys.path`); the working form is
   `python3 -B -I -m unittest discover -s . -p test_javap_parity.py` run in the tools directory.
6. [Plan text] Test-first was done through the plan's behavioural script and through unit tests for the Python normaliser;
   no buildSrc JVM unit-test source set was added (it would add test dependencies to buildSrc); the guard and list
   generation are covered by script checks 3, 4 and 8.
7. [Scope] `gradle/libs.versions.toml` gets `ktlint = "1.8.0"` only; the `all` classifier is added in buildSrc. No
   `settings.gradle.kts`, CI, test-source or other file was touched.
8. `ktlintFormat` does not fail when unfixable findings remain (it prints them and the count); `ktlintCheck` is the failing gate.

## Not proven locally

A CI runner's cold cache, the `lint` job itself (plan 06), a run with the Maven Central jar resolved through repo1 (the jar
was resolved through the JetBrains mirror init script; the SHA-256 equals the 148-01 value), the `javap-parity.py`
normaliser on real before/after class trees (only unit tests and a self-compare), and `ktlintBaseline` on the whole tree.
Positional file arguments are passed as ktlint globs, so a source file name containing glob metacharacters would be
mis-matched and silently unlinted (none exists today).

## Known Stubs

None.

## Self-Check: PASSED
