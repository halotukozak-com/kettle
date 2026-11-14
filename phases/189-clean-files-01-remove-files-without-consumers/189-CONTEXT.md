# Phase 189: Remove Files Without Consumers - Context

Milestone v0.27 item (1). The repository has 4,022 tracked files. A name-pattern search for stray artefacts (`.gitkeep`, `*.log`, `*.bak`, `*.orig`, `*.tmp`, scratch) found nothing tracked except the two intended test helpers `MillScratchProject.kt` and `SbtScratchProject.kt`, so the census must look at consumers, not names: a file is unneeded when nothing reads it.

## Measured at planning time
- Root tracked files: .editorconfig, .gitignore, .scalafmt.conf, README.md, build.gradle.kts, gradle.properties, gradlew(.bat), renovate.json, settings.gradle.kts (all needed).
- Ignored local-only items at the root: .bsp, .gate-worktrees, .gradle, .idea, .kotlin, .metals, .openidea, .scala-build, out, build. They are not tracked, so they are a local tidy (plan 191-02), not a repository change.
- `docs/` has 11 pages and Phase 166 reshuffles it (v0.24); DECIDED: this phase EXCLUDES docs/ from the census and from removal until Phases 166 and 167 are merged (a follow-up run after they land can include it).
- `scripts/` holds only blanket-gate.sh.
- `.claude/` is not tracked (git ls-files .claude is empty), so skills under it are local residue (Phase 190 handles them separately, outside the PR).
- Candidates the census must examine: fixture folders under test resources not referenced by any test (`kettle-compiler-plugin/src/test/resources/**`, `kettle-consumer*/src/**`, `examples/**`), baseline files (ARROW-COVERAGE-BASELINE.md has 16 planning citations), unused Gradle version-catalog entries, unused buildSrc helpers, unused `config/` files, unreferenced CI scripts under `.github/scripts`.

## Proof
Each removal group is one commit: a clean build of the touched modules plus equal per-testcase counts before and after (test-counts.py). A fixture folder counts as unreferenced only if its name appears nowhere in sources, build files, scripts or CI (grep for the folder name and for the path pieces a test builds dynamically, for example directory listings: a test that globs a directory makes every file in it referenced).
