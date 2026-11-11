# Phase 148 Context: Real ktlint in CI (LINT-01)

Research was skipped by decision; the measurements that replace it were started at planning time (read-only, ktlint 1.8.0 CLI
from Homebrew run on a `git archive` of HEAD 00c693c4 in the session scratchpad; no Gradle) and are re-made by plan 148-01.

## Goal

The `lint` CI job runs an actual Kotlin style check (ktlint) on the repo's existing `.editorconfig` instead of only version and
doc assertions. REQUIREMENTS LINT-01: a `ktlintCheck` Gradle task, violation count measured before any source change, green on
master without mass-reformat noise in feature commits.

## Measured at planning time (HEAD 00c693c4; heuristic until 148-01 repeats it)

- ktlint 1.8.0 with the repo `.editorconfig` (`ktlint_official`, max 120, signature rules at 3 parameters) sees 1131 `.kt` files
  (628 hand-written, 503 under `src/test/resources`) and reports 4606 style violations in 520 files plus 188 files it cannot
  parse (`148-tools/census-planning.tsv`, `unparseable-planning.txt`).
- 3759 violations (388 files) are `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/**` fixture inputs. The other
  847 violations sit in 132 files: kettle-testkit 221, kettle-compiler-plugin 268 (incl. 2 `other`), kettle-tasty-emitter 145,
  kettle-mapper 102, kettle-gradle-plugin 55, kettle-metadata-frontend 40, kettle-model 11, examples 3, buildSrc 2. Per rule
  (non-resource): argument-list-wrapping 197, max-line-length 190, chain-method-continuation 167, function-signature 116,
  parameter-list-wrapping 68, function-literal 24, no-consecutive-comments 12, then single digits (filename 6, kdoc 7,
  import-ordering 7, no-wildcard-imports 4, property-naming 4, ...). Most are autocorrectable; max-line-length, filename,
  no-consecutive-comments, kdoc, property-naming, no-wildcard-imports are not.
- 188 files (30% of hand-written Kotlin; 46 main, 142 test) do not parse: ktlint 1.8.0's embedded compiler rejects name-based
  destructuring, collection-literal destructuring and `companion { }` blocks. They are most of the 2.5 experimental-syntax users
  (six modules compile with `-Xcollection-literals -Xcompanion-blocks-and-extensions`). Violations inside them are UNMEASURED.
- `.idea/ktlint-plugin.xml` (ktlint plugin, DISTRACT_FREE mode) exists but `.idea/` is not tracked (`git ls-files .idea` empty),
  and `.idea/codeStyles/codeStyleConfig.xml` selects IntelliJ's `Default` code style, i.e. IntelliJ's own formatter, not
  `ktlint_official`, is what format-on-save runs unless the plugin's format action is used.
- No formatter or ktlint exists in any `*.gradle.kts` or `buildSrc` (confirmed by search); `docs/CI.md` ends with "The workflow
  runs no ktlint". `lint` in `.github/workflows/ci.yml` is one job with a Scala matrix (`lint (Scala 3 <ver>)`); today
  `kettleScalaLtsVersion` equals `kettleScalaLatestVersion` (3.9.0), so one leg.
- `gradle.properties` already has `org.gradle.configuration-cache=true` and `org.gradle.caching=true`.

## Decisions

D-01 Integration: ktlint CLI jar via a cacheable `buildSrc` task, not the community Gradle plugin (RULES section 5). Version pin
  in `gradle/libs.versions.toml`; 148-01 picks the newest release that is no worse on parse coverage than 1.8.0.
D-02 Resource fixtures (`src/test/resources/**`) are excluded through `.editorconfig` sections (RULES section 2). Claude's
  discretion, flagged for the user in the hand-off.
D-03 Unparseable files are listed in `config/ktlint/unparseable.txt`, excluded explicitly, counted in the task output, and
  guarded both ways (RULES section 3). Roadmap criterion 1 ("measure whether ktlint parses every file") is answered: it does not,
  188 files, recorded.
D-04 Mass formatting: its own commits, plans 148-03..05 split by module so the `javap -c -p -constants` proof is per module, only
  after Phases 144, 146, 149, 150 (Phase 147 for the job wiring). Never mixed with Gradle/CI/docs commits. Baseline
  (`config/ktlint/baseline.xml`) is the fallback while those phases run (MODE B in RULES section 0), removed or reduced to the
  recorded residual by 148-07.
D-05 Non-autocorrectable residue: fixed by behaviour-free hand edits or suppressed in source with `@Suppress("ktlint:standard:<rule>")`
  and a ledger reason; rules are never switched off in `.editorconfig` for count reduction (RULES section 7). `filename` findings
  are suppressed, not renamed: a rename changes the JVM file-class name.
D-06 `ktlintCheck` is not wired into `check`; only the `lint` job runs it, in ONE Scala leg (step-level `if` on the first element of
  `needs.matrix.outputs.scala3-versions`), because Phase 145 forbids multiplying jobs across Scala legs. The invocation needs
  no `-PscalaTestVersion`.
D-07 Configuration-cache and cache-clean requirements are those in RULES section 5 and are checked by the verification script of
  plan 148-02 and again in 148-06.
D-08 IDE: `.idea` is untracked, so nothing can be committed there. `docs/CI.md` gets a "Kotlin style" section stating that
  format-on-save with IntelliJ's own Kotlin formatter must be off for Kotlin (or replaced by the ktlint plugin's format action
  / `./gradlew ktlintFormat`), that `.editorconfig` is the single rule source, and the exact commands. Not verifiable without an
  IDE; recorded as such.
D-09 Scala (`.scala`) is out of scope; scalafmt is a noted non-goal. `*.gradle.kts` stay unchecked (existing `.editorconfig`
  decision).

## Foreign-dirty files (off-limits for every plan, deferred to 148-07)

PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt, NestedClassRouting.kt, KotlinDecls.kt, Scala3Tree.kt,
MinimalClassDef.kt, QualifiedRef.kt, NonEmptyString.kt, QualifiedNameTest.kt, staged deletion of kettle-util `QualifiedName.kt`;
untracked `.planning/phases/149-*` and `150-*` content.

## Plan map

| Plan | Wave | Content |
|------|------|---------|
| 148-01 | 1 | Measurement: per module/rule/file census, parse coverage per ktlint version, unparseable causes, whole-tree trial format with javap parity, integration choice |
| 148-02 | 2 | Gradle wiring in buildSrc: `ktlintCheck`, `ktlintFormat`, `ktlintBaseline`, unparseable guard, `.editorconfig` resource sections; verification script written first |
| 148-03 | 3 | Mass format: kettle-mapper, kettle-model, kettle-metadata-frontend, kettle-tasty-emitter, buildSrc, examples |
| 148-04 | 3 | Mass format: kettle-testkit, kettle-gradle-plugin |
| 148-05 | 3 | Mass format: kettle-compiler-plugin (non-resource) |
| 148-06 | 4 | `lint` job wiring, docs/CI.md Kotlin-style section and IDE notes, build-hygiene skill note |
| 148-07 | 5 | Closing: foreign-dirty retry, baseline reduction, whole-repo javap parity, clean-checkout ktlintCheck, CI hand-off |

Waves 3 holds exactly three parallel executors; 03/04/05 touch disjoint modules. 06 and 07 are sequential.

## User confirmations (2026-11-11)

- D-02 confirmed: src/test/resources fixtures are excluded from ktlint via .editorconfig `ktlint = disabled` sections.
- D-03 confirmed: unparseable Kotlin 2.5 files are listed in config/ktlint/unparseable.txt, excluded and counted; roadmap criterion 1 is stated as partial coverage.
