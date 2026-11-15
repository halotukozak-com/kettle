---
phase: 185-refac3-census-01-inspection-and-metrics-census
plan: 02
requirements-completed: [REFAC3-01]
---

# 185-02 Summary

The plan was marked optional/deferred because the IDE was offline; the `idea` MCP server was reachable this time, so it was executed through `mcp__idea__lint_files` (read-only) instead of the headless `idea.sh inspect` command, which cannot run here (no IDEA launcher under /Applications). That substitution and its limits (IDE's current profile, no inspection ids, no IDE version, 2 sbt Scala files not analysed, `.kts` and `examples/` not covered) are recorded in 185-INSPECTION.md.

## Result (re-measured)
- 134 non-test main source files linted; 948 finding rows in 185-inspection.tsv (453 ERROR, 405 WARNING, 90 WEAK WARNING); every row routed: 935 dropped, 10 to Phase 186, 3 to Phase 188, 0 to 187.
- 582 rows are IDE classpath noise (unresolved Scala 3 compiler classes); 205 are unused members of the ASM facade (deferred to Phase 189).
- Real items for 186: 6 duplicate fragments, 1 redundant argument (`KotlinJarClassifier.indexOfBytes`), 2 unused imports, 1 forwarder only referenced from KDoc. For 188-01: 3 pickler items.
- Dropped-row hand check: 28 rows sampled across all dropped categories.
- Tests: `python3 -I -m unittest discover -s 185-tools` runs 3 tests, OK.

## Safety
No source file was edited, reformatted or renamed; no Gradle run; branch not switched. The main checkout had a pre-existing uncommitted change to `gradle/libs.versions.toml` (the IDE opens that tree); it was not touched.

## Deviations
Headless profile run not performed (see above); the rows are an addendum to SLICE-MAP.md, as the plan states.
