# Plan 166-01 summary

## Done
- Link checker written test-first (8 unittest cases, failed with ImportError before the implementation, OK after). Files: `scratchpad/tools/check_md_links.py`, `scratchpad/tools/test_check_md_links.py` (to be committed as `.planning/tools/`). Run: `python3 -I .planning/tools/check_md_links.py docs README.md`.
- Baseline before any move: `ok: 12 files, 59 links` (no broken link). Saved in `scratchpad/baseline-links.txt`.
- Reference inventory (from `grep -rIn` of the 11 page paths, base = origin/main e9af640e2): README.md (many, text), gradle.properties lines 23 and 50 (comments), `KettlePlugin.scala:68`, `UnsupportedFeature.kt:31`, `ScalaCliExportMillTest.kt:102` and `ScalaCliExportSbtTest.kt:114` (string in assertion message), `DefaultArgumentGroundTruthTest.kt:23`, `ExtensionAmbiguityAcceptanceTest.kt:71`, example READMEs and `Main.scala` files (comments), fixture READMEs `consumerFixtures/README.md:55` and `pluginDeriveFixtures/README.md:109` (text; no test reads them: tests only mention them in comments), `build.gradle.kts:22` and `kettle-gradle-plugin/build.gradle.kts:121` (bare `ARCHITECTURE.md` in comments), `ARROW-PIN.md:116`.
- Executable references: only `.github/workflows/ci.yml` (lint job greps `docs/COMPATIBILITY.md`; path filter names it) and `.github/scripts/test_select_tests.py:93` (`docs/COMPATIBILITY.md`); `select_tests.py` treats `docs/**` and `*.md` as NOTHING. No test or script reads any other docs page.
- Architecture headings (8): The problem; Modules at a glance; Three generation paths, one shared core; The shared pipeline in detail; Caching (`DerivedJarCache`); Classpath substitution, per build tool; Scope locks; Version matrix.
- Layout and the 11-row mapping table: as in the plan; unchanged.

## Deviations
- The checker and its tests live in the scratchpad, not in `.planning/tools`, because the isolated worktree cannot write there; the orchestrator commits them.
- No `BASELINE.md` was written as a file; its content is in this summary.
