---
phase: 156-pkg-rename
plan: 01
subsystem: build-tooling
tags: [rename, classifier, census]
requires: []
provides:
  - worktree wt-156-rename on branch rename/halotukozak (cut from master d5669c84)
  - 156-tools/classify.py (census / apply / draft-prose), test_classify.py, test-counts.py
  - baseline-counts.tsv, occurrences.tsv, non-package-hits.tsv, prose-overrides.tsv
affects: [156-02]
key-files:
  created:
    - .planning/phases/156-rename-the-kotlin-scala-package-and-maven-group-from-dev-ket/156-tools/classify.py
    - .planning/phases/156-rename-the-kotlin-scala-package-and-maven-group-from-dev-ket/156-tools/test_classify.py
    - .planning/phases/156-rename-the-kotlin-scala-package-and-maven-group-from-dev-ket/156-tools/test-counts.py
    - .planning/phases/156-rename-the-kotlin-scala-package-and-maven-group-from-dev-ket/156-tools/baseline-counts.tsv
    - .planning/phases/156-rename-the-kotlin-scala-package-and-maven-group-from-dev-ket/156-tools/occurrences.tsv
    - .planning/phases/156-rename-the-kotlin-scala-package-and-maven-group-from-dev-ket/156-tools/non-package-hits.tsv
    - .planning/phases/156-rename-the-kotlin-scala-package-and-maven-group-from-dev-ket/156-tools/prose-overrides.tsv
metrics:
  completed: 2026-11-13
---

# Phase 156 Plan 01: worktree, baseline, classifier and census

Positive-pattern classifier for the `dev.kettle` token (package / Maven group / plugin id / prose), unit-tested, with a clean census (0 UNCLASSIFIED) and reviewed prose and non-package tables.

## Task 1: worktree and baseline

- Worktree `/Users/bartlomiejkozak/IdeaProjects/kettle/.claude/worktrees/wt-156-rename`, branch `rename/halotukozak`, from master `d5669c84`. Main tree untouched (user-dirty files not carried over).
- Baseline source: master CI run 43420717375 (green, head d19f5271, an ancestor of master; later commits are docs/CI only), artifact `test-reports-scala-3.9.0`. The artifact holds Gradle HTML reports, not JUnit XML, so `test-counts.py` parses the summary counters from `build/reports/tests/<task>/index.html`. 18 rows (module x task, including the compiler-plugin `testKt19..testKt24` legs). Totals per row are in `baseline-counts.tsv` (for example compiler-plugin test 986, tasty-emitter 852, mapper 547, testkit 474; skipped: gradle-plugin 25, tasty-emitter 3, testkit 1; failures 0 everywhere).
- Note: the Phase 148 tools directory had no `test-counts.py`; this one was written fresh.

## Task 2: classifier and census

Census over tracked files outside `.planning/` in the worktree:

| Class | Count |
|-------|------:|
| PACKAGE | 4704 |
| PROSE-PACKAGE | 14 |
| MAVEN-GROUP | 54 |
| PROSE-GROUP | 10 |
| PLUGIN-ID | 15 |
| PROSE-PLUGIN-ID | 29 |
| CONST-EXACT | 14 |
| UNCLASSIFIED | 0 |
| TOTAL | 4840 |

Drift versus the 4834 measured in 156-CONTEXT: exactly 6, the regex-escaped forms `dev\\.kettle` (4 lines in `.github/actions/maven-mirror/mirror.init.gradle`, `MillPluginPurityTest.kt:309`, `ToyFixtureHygieneTest.kt:65`) which the context grep did not count. 4840 - 6 = 4834. No `dev_kettle` occurrence exists outside `.planning/`.

`python3 -I test_classify.py`: 9 tests pass (every rule form, `id("dev.kettle.consumer")` vs `import dev.kettle.consumer.ConsumerMain`, `dev.kettle.derived` constant and docs identical, prose through table vs absent/TODO = UNCLASSIFIED, CLI exits 1 on UNCLASSIFIED without writing).

### Review record

- non-package-hits.tsv: **reviewed, 122 rows** (83 CONST-EXACT/PLUGIN-ID/MAVEN-GROUP plus 39 prose-resolved group/plugin-id rows), each against the surrounding text. All consistent with the decisions in the plan.
- prose-overrides.tsv: **reviewed, 51 rows**, zero TODO. Draft defaults I corrected: README.md:49 and docs/MODULES.md:86 (draft said group, text is about plugin ids), and all 14 draft TODO rows resolved (consumer-plugin mentions -> plugin-id-consumer; see below for the rest). Row-by-row result: every `dev.kettle.consumer` mention -> plugin id; `dev.kettle plugin/marker/classloader` -> plugin id; `coordinate/artifacts/jars/module publishes` -> group.
- No row is genuinely ambiguous. Two judgement calls (comment-only, zero behavioural effect), recorded for the user:
  1. kettle-testkit fixture prose in Kotlin sources ("NO `dev.kettle` dependency", "no `dev.kettle` anywhere", 14 rows) -> `package`: the invariant is enforced by the HygieneTests on `dev/kettle` jar entries, a package namespace.
  2. `kettle-testkit/build.gradle.kts` lines 53, 1004, 1101, 1107 ("NO dev.kettle here" next to dependency declarations) -> `group`: it is about dependency coordinates, matching the `ToyFixtureHygieneTest` regex `toyFixture.*dev\.kettle` over the build script (which is a CONST-EXACT group rewrite).

## Deviations from Plan

**1. [Rule 2 - missing classification] Extra positive rules beyond the plan's list.** Without them the gate reported UNCLASSIFIED or silently mis-classified Maven-repo paths as package:
- `repo.resolve("dev/kettle")`, `"no dev/kettle dir under"`, `dev/kettle/kettle-<artifact>`, `<repo>/dev.kettle/`, `repo.resolve("dev.kettle/...")` (MillPluginFixture, SbtPluginFixture, ToolFixtureSupport, MillPluginPurityTest, SbtPluginPurityTest) -> MAVEN-GROUP (Maven/Ivy repo directory layout, `com/halotukozak`).
- `dev.kettle:*` glob -> MAVEN-GROUP; compiler plugin id `dev.kettle.kettle-compiler-plugin` kept out of the dotted-FQN package rule.
- Bare `"dev/kettle"` (followed by quote, bracket or backtick; jar-entry hygiene markers in testkit, `JarHygieneMatchers`) -> PACKAGE.
- Regex-escaped `dev\\.kettle` / `dev\.kettle` tokens recognised; `mirror.init.gradle` (group exclusion regex) and `ToyFixtureHygieneTest` regex are CONST-EXACT group; `MillPluginPurityTest:309` is package.
- KettlePluginCoordinatesTest also has exact rules for its GROUP_ID/GRADLE_PLUGIN_ID assertions.

**2. Baseline from HTML reports** rather than JUnit XML (artifacts contain only HTML), as noted above.

Not handled by the tool (plan 02 should know): test names containing `dev-kettle` (11 occurrences in 10 testkit/gradle-plugin test files) are cosmetic backtick names and are left unchanged; `apply` rewrites content only, directory moves are plan 02's job.

## Known Stubs

None.

## Self-Check

Tools, tables and worktree verified present; main tree `git status` shows only the pre-existing dirty files plus untracked `.gitkeep` files and the new 156-tools/SUMMARY files.
