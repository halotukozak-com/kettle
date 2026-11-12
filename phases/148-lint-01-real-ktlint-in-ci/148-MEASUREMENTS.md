# Phase 148 measurements (plan 148-01)

Measured from detached worktrees of `ae156be33d7c7d78d00f04369eb0c34c12e6787c` (master HEAD when plan 148-01 started), repo
`.editorconfig` unchanged, no source edited. Where this file disagrees with 148-RULES.md or 148-CONTEXT.md, this file wins.

Decisions:

- ktlint version: 1.8.0 (the newest published release; see Versions)
- integration: CLI via buildSrc task (`ktlint-cli-1.8.0-all.jar` exists at classifier `all`; the plan-02 route holds)

## Versions

- Maven Central `maven-metadata.xml` for `com.pinterest.ktlint:ktlint-cli`: repo1.maven.org answered HTTP 429 (IP rate limit) on
  every attempt (metadata, jar HEAD, three retries). Fallback: the Google-hosted Maven Central mirror
  `https://maven-central.storage-download.googleapis.com/maven2/...` (same coordinates). Its metadata lists 1.0.0 .. 1.8.0,
  `<latest>1.8.0</latest>`, `<release>1.8.0</release>`, `lastUpdated 20251215204517`.
- Cross-check against upstream: `https://github.com/pinterest/ktlint/releases/latest` redirects to
  `github.com/ktlint/ktlint/releases/tag/1.8.0` (HTTP 200). So 1.8.0 is the newest release on 2026-11-12; there is NO newer
  version to compare, and the "parse coverage across two versions" comparison of the plan is vacuous (one version).
- Jar: `ktlint-cli-1.8.0-all.jar`, 71,470,431 bytes, SHA-256
  `369ad2b789f95a011f807e1fcb690ccef80bd7cd014fd139e73ae82dcc0baeab`, URL
  `https://maven-central.storage-download.googleapis.com/maven2/com/pinterest/ktlint/ktlint-cli/1.8.0/ktlint-cli-1.8.0-all.jar`
  (HTTP 200, content-type application/java-archive). Run with `java -jar` from a different working directory than its download
  directory. Deviation from the threat-model line "repo1.maven.org only": repo1 was rate-limited; the mirror is a Maven Central
  mirror, the SHA-256 above is recorded so plan 02 can pin it. UNVERIFIED against repo1's own `.sha1`: re-compare when repo1
  answers (plan 02 resolves via Gradle from Maven Central and can add dependency verification).
- Locally installed `ktlint` (Homebrew) also reports 1.8.0.

## Census per module and scope

Command (from the root of `wt-148-01`):
`java -jar ktlint-cli-1.8.0-all.jar --relative --reporter=plain "**/*.kt" "!**/build/**" > 148-01-ktlint-1.8.0.log`
(exit 1, 5.2 s wall, 5731 log lines); `ktlint-census.py summary`:

```
module                      scope     violations files_with_viol unparseable
buildSrc                    main            2    1   0
examples                    main            3    3   0
kettle-compiler-plugin      main            0    0   2
kettle-compiler-plugin      other          17    3   0
kettle-compiler-plugin      resource     3867  426   0
kettle-compiler-plugin      test          321   24  49
kettle-consumer             main            0    0   1
kettle-consumer             test           86    6   0
kettle-consumer-support     main            0    0   1
kettle-consumer-support     test            0    0   1
kettle-gradle-plugin        main            0    0   3
kettle-gradle-plugin        test           35   12  15
kettle-mapper               main           24    3   5
kettle-mapper               test          478   33   6
kettle-metadata-frontend    main            1    1   6
kettle-metadata-frontend    test           44   15   2
kettle-model                main            3    1   4
kettle-model                other          28    2   0
kettle-model                test           40    6   0
kettle-tasty-emitter        main           40    5  19
kettle-tasty-emitter        other          63    1   1
kettle-tasty-emitter        test          190   17  51
kettle-testkit              main            6    2   3
kettle-testkit              other          23    6   0
kettle-testkit              test          218   44  17
kettle-util                 main            0    0   2
kettle-util                 test           16    1   1
TOTAL                                     5505  612 189
```

"other" is `src/testFixtures` (and any non-main/test source set). Resource scope is 3867 of 5505 violations (70 percent).
Non-resource: 1638 violations. Tracked `.kt` files: 741 non-resource, 599 under `src/test/resources`.

## Census per rule

(`ktlint-census.py summary`, whole tree incl. resources) blank-line-before-declaration 1132, statement-wrapping 1032,
function-signature 820, chain-method-continuation 734, argument-list-wrapping 678, max-line-length 304, function-literal 224,
class-signature 129, filename 107, parameter-list-wrapping 101, wrapping 70, binary-expression-wrapping 39, indent 37,
function-naming 22, no-consecutive-comments 12, spacing-between-declarations-with-annotations 10, when-entry-bracing 8, kdoc 7,
import-ordering 7, enum-wrapping 6, property-naming 4, property-wrapping 4, no-wildcard-imports 4, then single-count rules
(no-empty-first-line-in-class-body 3, if-else-wrapping 2, multiline-if-else 2, comment-wrapping, parameter-list-spacing,
paren-spacing, class-naming, modifier-list-spacing, context-receiver-list-wrapping, no-blank-line-before-rbrace 1 each).
Full per module/scope/rule/path data: `148-census.tsv` (1337 rows).

## Parse coverage

- One version only (1.8.0 is the newest): 189 files with `Not a valid Kotlin file` (190 log lines: one file has two errors),
  all tracked (`comm` against `git ls-files '*.kt'` is empty). Broken down by scope: see the unparseable column above (main
  and test; none under resources, none in `buildSrc` or `examples`).
- Per module: kettle-compiler-plugin 51, kettle-consumer 1, kettle-consumer-support 2, kettle-gradle-plugin 18, kettle-mapper 11,
  kettle-metadata-frontend 8, kettle-model 4, kettle-tasty-emitter 71, kettle-testkit 20, kettle-util 3.
- Coverage: 552 of 741 non-resource files parse (74.5 percent); a file ktlint cannot parse is reported nothing else about, so the
  style census above excludes style findings inside those 189 files.
- Consequence: a green `ktlintCheck` is PARTIAL coverage (about 3/4 of the source files). Roadmap criterion 1 must be stated as
  partial.

## Unparseable causes

`148-unparseable-causes.tsv` (path, class, line, source line of the FIRST parse error per file):

| class | files |
|-------|-------|
| COMPANION-BLOCK (`companion { ... }`) | 130 |
| COLLECTION-DESTRUCTURE (`for ([a, b] in`, `val [a, b] =`, lambda `{ [x, y] -> }`, `, [file, units] ->`) | 51 |
| NAME-DESTRUCTURE (`(val a, val b)` in for or lambda parameter) | 8 |
| OTHER | 0 |

The plan's single OTHER row (`ModuleMapping.kt:64`, `flatMapIndexed { fileIndex, [file, units] ->`) is a collection-destructure
lambda parameter that the first classifier regex missed; it is reclassified COLLECTION-DESTRUCTURE. No genuine OTHER remains.
Only the first error per file is classified; a file may hold more than one construct class.

Flags (`grep -rn -e "-X"` over tracked `*.gradle.kts`): `-Xcollection-literals`, `-Xcompanion-blocks-and-extensions` and
`-Xreturn-value-checker=full` appear together in kettle-compiler-plugin, kettle-consumer, kettle-consumer-support,
kettle-coroutines-runtime, kettle-gradle-plugin, kettle-mapper, kettle-metadata-frontend, kettle-model, kettle-runtime,
kettle-tasty-emitter, kettle-testkit, kettle-util (not in buildSrc or the examples). kettle-testkit additionally passes
`-Xmetadata-version=2.0.0 -Xmulti-platform -Xexpect-actual-classes -Xcommon-sources=` for its metadata fixture compiles.
`-Xcollection-literals` maps to COLLECTION-DESTRUCTURE (`[a, b]` patterns); `-Xcompanion-blocks-and-extensions` maps to
COMPANION-BLOCK; `-Xreturn-value-checker=full` and the metadata/multiplatform flags produce no syntax and no parse failure.
NAME-DESTRUCTURE has no `-X` flag in any build file (only a `-Xcontext-parameters` mention in a comment of
kettle-compiler-plugin/build.gradle.kts); it is the Kotlin line 2.5 name-based destructuring syntax.

## Resource fixtures

- Resource scope: `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures`: 3867 violations in 426 of 571 tracked `.kt`
  files; nothing else under `src/test/resources` has a violation. `kettle-compiler-plugin/src/test/resources/arrow/**` (28
  `.kt`) is hidden by the existing `.editorconfig` `ktlint = disabled` section: 0 `arrow/arrow` lines in the log. 599 resource
  `.kt` files in total.
- D-02 safety check: 9 test files in `kettle-compiler-plugin/src/test/kotlin` reference `pluginDeriveFixtures`; the harness
  (`PluginDeriveFixture.kt`) compares each fixture's run output or diagnostic against `expected.check` (462 `expected.check`
  files across 513 `setup.properties` fixture directories). No `expected.check` contains a `file.kt:LINE` or `file.scala:LINE`
  position, so reformatting would not break a position comparison; but the fixtures are compiler INPUT and a whitespace edit is
  not provably behaviour-neutral for every fixture (e.g. string-literal contents), so the exclusion stays. The `ktlint =
  disabled` section for `pluginDeriveFixtures` is plan 02's job. No file was changed.

## Planning-time drift

(`148-tools/census-planning.tsv`, `unparseable-planning.txt` at HEAD 00c693c4 versus `ae156be3`)

- Style violations 4606 -> 5505 (+899); resource scope 3759 -> 3867 (+108); non-resource 847 -> 1638. Non-resource `.kt`
  files 628 -> 741. The tree gained a lot of test code (Phases 144/146/150 and 151 plans) since planning.
- Unparseable 188 -> 189. MISSING (listed at planning time, parses or gone now): `kettle-consumer/.../MultiReleaseJarSupportTest.kt`,
  `kettle-gradle-plugin/.../spike/KettleDoctorCrossToolTest.kt`, `kettle-tasty-emitter/.../support/AstDecoder.kt` (moved to
  testFixtures, see NEW). NEW: `kettle-consumer-support/.../KotlinJarClassifierTest.kt`,
  `kettle-tasty-emitter/.../ClassFileEditorTest.kt`, `kettle-tasty-emitter/src/testFixtures/.../AstDecoder.kt`,
  `kettle-util/.../DeepRecursiveTest.kt`. `148-unparseable.txt` is the list plan 02 copies; the guard must re-measure at the
  time plan 02 runs because later phases keep adding Kotlin 2.5 syntax.

## Trial format

Worktree `wt-148-01-trial`, patterns = `**/*.kt` minus `**/build/**`, `**/src/test/resources/**` and every path of
`148-unparseable.txt` (192 patterns, passed as explicit positional arguments; note that `--patterns-from-stdin` with newline
separated patterns matched NOTHING here, it needs an explicit delimiter, so plan 02 must not rely on it).
`ktlint --format`: exit 1 (residue remains), `git diff --shortstat`: 138 files changed, 1770 insertions, 798 deletions.
Files changed per module: buildSrc 1, kettle-compiler-plugin 17, kettle-consumer 6, kettle-gradle-plugin 7, kettle-mapper 36,
kettle-metadata-frontend 8, kettle-model 8, kettle-tasty-emitter 18, kettle-testkit 36, kettle-util 1. Formatting is bounded:
only 138 of the 552 parseable files change; the remaining 414 are already clean.

## Residue per rule

Re-lint of the trial tree with the same patterns: 172 findings in 81 files, 0 unparseable.

| rule | count |
|------|-------|
| max-line-length | 138 |
| no-consecutive-comments | 12 |
| kdoc | 7 |
| filename | 6 |
| property-naming | 4 |
| no-wildcard-imports | 4 |
| comment-wrapping | 1 |

By module/scope: examples main 3; kettle-compiler-plugin other 2, test 23; kettle-gradle-plugin test 11; kettle-mapper test 29;
kettle-metadata-frontend main 1, test 18; kettle-model test 5; kettle-tasty-emitter main 7, test 45; kettle-testkit other 9,
test 19.

Per-plan residual file counts (plans 03/04/05 per 148-CONTEXT module groups; the `examples` and buildSrc residue are in plan 03):
plan 03: 40 files (max-line-length 93, kdoc 4, no-consecutive-comments 4, filename 4, property-naming 2, comment-wrapping 1);
plan 04: 30 files (max-line-length 27, kdoc 3, no-consecutive-comments 4, no-wildcard-imports 4, property-naming 1);
plan 05: 11 files (max-line-length 18, no-consecutive-comments 4, filename 2, property-naming 1). Exact per-file lists: re-run
the lint command per plan; `ktlint-census.py files <log> <rule>` prints the files per rule.
Foreign-dirty files (`148-tools/foreign-dirty.txt`, 12 entries) that fall in the formatted set: none of the 138 changed files
matches a foreign-dirty path in the worktree list at this HEAD (checked by path match); the entries drop out of plans 03-05 only
if they are still dirty at that time.

GAP FOUND: modules `kettle-consumer` (6 files changed, 86 test violations), `kettle-util` (1 file), `kettle-consumer-support`,
`kettle-runtime` and `kettle-coroutines-runtime` are in NO plan group (03: mapper/model/metadata-frontend/tasty-emitter/
buildSrc/examples; 04: testkit/gradle-plugin; 05: compiler-plugin). Their 7 files must be added to a plan, otherwise
`ktlintCheck` stays red there.

## Behaviour proof

Builds: `./gradlew testClasses --console=plain --offline --continue --no-daemon -Dorg.gradle.configuration-cache=false` in
`wt-148-01-before` and `wt-148-01-trial`. The ONLINE build failed in both trees (HTTP 429 from repo.maven.apache.org on
`org.scala-lang:scala-library:3.8.4`, Maven Central rate limit; it persisted over ~3 minutes of retries); offline most
compile tasks resolved from the local cache or the build cache, but `:kettle-tasty-emitter:compileTestFixturesKotlin` could not
resolve `scala-library:3.8.4`, so the tasty-emitter and compiler-plugin TEST classes and testFixtures were NOT built. Compared:
`buildSrc`, `kettle-compiler-plugin` (main), `kettle-consumer`, `kettle-consumer-support`, `kettle-gradle-plugin`,
`kettle-mapper`, `kettle-metadata-frontend`, `kettle-model`, `kettle-tasty-emitter` (main), `kettle-testkit`, `kettle-util`.
Not compared (CI-PENDING / needs registry access): tasty-emitter and compiler-plugin test and testFixtures classes.

`javap-parity.py <before> <after> ...`: exit 1, final line `classes compared=3385 differences=34`. All 34 are DISASSEMBLY-DIFF
(no CLASS-SET-DIFF): kettle-gradle-plugin 3, kettle-mapper 12, kettle-metadata-frontend 3, kettle-model 1
(`ScalaJvmNamesKt`), kettle-testkit 15 (`FixtureDirectoriesKt` main plus 14 test classes). So the whole-tree trial is NOT
byte-for-byte javap-neutral. Analysis (scratch script, not committed): after dropping `nop`, renumbering jump targets, exception
table offsets, constant pool indices and local-variable slots, 30 of the 34 are identical. Cause: ktlint's
`chain-method-continuation` moves calls of Kotlin `inline` functions (`filter`, `forEach`, `use`, ...) onto separate lines, and
the Kotlin compiler then emits a `nop` per line-number boundary of an inlined call and shifts offsets. These are layout noise.

The remaining 4 differ by one extra or reordered instruction (a temp local spilled and reloaded around an inlined call):
`kettle-mapper` `ClassMemberVarargMappingTest`, `SuspendMappingTest`; `kettle-testkit` `FixtureDirectoriesKt`,
`SqldelightRuntimeRealLibraryConsumerProofTest`. `FixtureDirectories.kt` is the visible example: ktlint turned the
unbraced `if (...) [] else Files.list(root).use { ... }` expression body into a braced if/else (the `multiline-if-else` /
`if-else-wrapping` family), which changes how kotlinc spills the inline `use` argument. Semantics are the same by
construction, but they are not provable with `javap -c` text. NOT bisected per rule (ktlint rule-disable re-runs not done);
the candidate rules are `multiline-if-else`, `if-else-wrapping` and `chain-method-continuation`.

Consequence for plans 03-05: the proof in RULES section 6 ("javap -c text identical") cannot hold for every module as
written. Plans 03-05 must either (a) normalise `nop`, jump/exception offsets and local-slot numbers in `javap-parity.py`
(the scratch normaliser is in the scratchpad, 30 of 34 resolved) and accept an explicit short list of structural-diff classes
covered by the class-scoped test parity of RULES section 6, or (b) hand-edit those four spots. The orchestrator must decide.

## Gradle state

`grep -rn "ktlint\|spotless" $(git ls-files '*.gradle.kts') buildSrc gradle/libs.versions.toml` (worktree at HEAD): no
match. Neither ktlint nor spotless is wired anywhere.
`.github/workflows/ci.yml` job `lint` (line 55, name `lint (Scala 3 ${{ matrix.scala3-version }})`, `needs: matrix`, matrix
over scala3 versions): steps checkout, JDK 21 (temurin), `gradle/actions/setup-gradle@v4` (cache-read-only), then four shell
assertion steps (no Kotlin/Scala 3 version literal hardcoded outside gradle.properties; compatibility table lists every tested
version; requested Scala 3 version is resolved; requested Kotlin version is resolved). No ktlint step yet. Other jobs: build,
test-kt, test-plugin, test-rest, test-gradle-plugin, showcase, collect-reports.

## IDE state

From files only (main tree): `git ls-files .idea` is empty (0). `git check-ignore -v .idea/ktlint-plugin.xml` ->
`.gitignore:4:.idea/`; `.idea/codeStyles/codeStyleConfig.xml` is ignored by the same rule.
`.idea/ktlint-plugin.xml`: `ktlintMode` = `DISTRACT_FREE`, `ktlintRulesetVersion` = `DEFAULT`.
`.idea/codeStyles/codeStyleConfig.xml`: `PREFERRED_PROJECT_CODE_STYLE` = `Default`.
`.editorconfig` keys: `ktlint_code_style = ktlint_official`; ktlint-only keys: `ktlint_class_signature_rule_force_multiline_*`,
`ktlint_function_signature_rule_force_multiline_*`, `ktlint_function_signature_body_expression_wrapping`,
`ktlint_standard_trailing-comma-on-declaration-site`, `ktlint_standard_multiline-expression-wrapping`,
`ktlint_standard_string-template-indent` (all `disabled` except the first four); IntelliJ-honoured keys: `ij_kotlin_allow_trailing_comma*`,
`indent_style`, `indent_size`, `max_line_length`, `charset`, `insert_final_newline`, `trim_trailing_whitespace`.
IntelliJ's own formatter with code style `Default` can format differently from `ktlint_official`; this cannot be measured
without the IDE (NOT verified). The ktlint plugin in DISTRACT_FREE mode formats on reformat-file with the ktlint rules, but the
`.idea` state is per developer and untracked, so no CI or repository file guarantees it.

## Not verified

- repo1.maven.org checksum of the jar (rate-limited; mirror used, SHA-256 recorded).
- Parse coverage across two ktlint versions (only 1.8.0 exists).
- Behaviour parity of kettle-tasty-emitter and kettle-compiler-plugin test/testFixtures classes (dependency resolution blocked
  by the Maven Central 429); tests were not run (by rule, no full suites locally).
- The root cause rule of the four structural javap diffs (not bisected).
- IntelliJ formatter behaviour; GitHub Actions behaviour (CI-PENDING, Actions currently blocked by billing).
- First-error-only classification: a file listed under one cause class may contain others.
