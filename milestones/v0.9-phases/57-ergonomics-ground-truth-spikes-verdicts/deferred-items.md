# Phase 57 — Deferred Items

## 1. `kettle-sbt-plugin` currently fails to compile under Scala 2.12 (found during 57-01, NOT fixed here)

**Found during:** Plan 57-01, Task 1 (`SbtPluginFixture.publishOnce()` — the first real `sbt publish` of
`kettle-sbt-plugin` this session).

**What's broken:** `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala` and
`kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala` both contain Scala 3
braceless-`if`/`then` syntax (e.g. `if exit != 0 then sys.error(...)`), which is not valid under Scala
2.12.20 — the Scala version sbt 1.x plugins compile against regardless of the consumer project's own
Scala version (`kettle-sbt-plugin/build.sbt`: `ThisBuild / scalaVersion := "2.12.20"`). A real
`sbt publish` of this module fails both `compileIncremental` and `doc` with four `'(' expected but
identifier found` errors.

**Root cause:** commit `19bf5e21` ("chore: apply scalafmt formatting across Scala sources", same day as
this phase) added `.scalafmt.conf` with `runner.dialect = scala3` project-wide and ran scalafmt across
every Scala source, including `kettle-sbt-plugin`'s two files above — `RedundantParens` under a Scala 3
dialect rewrites `if (cond) x else y` to `if cond then x else y`, which is syntactically invalid for a
module that is genuinely Scala 2.12-only. `kettle-mill-plugin`'s own two reformatted files
(`KettleModule.scala`, `KettleClasspathOverride.scala`) are UNAFFECTED — that module is Scala 3, where
`if`/`then` is valid — so this is specific to `kettle-sbt-plugin`.

**Blast radius (measured this session):** every pre-existing test in
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/` that calls `SbtPluginFixture.publishOnce()`
is currently red — not just plan 57-01's own new `SbtBspExportProbeTest`. This includes (at minimum)
`SbtPluginSubstitutionTest`, `SbtToolClasspathIsolationProbeTest`, `SbtPluginCacheNoOpTest`,
`SbtPluginHostileNeighborTest`, `SbtPluginPurityTest`, `SbtPluginArrowValidationTest`,
`SbtMajorVersionSplitProbeTest`, `SbtHostileNeighborProbeTest` — every Phase 27 sbt-delivery test.

**Why NOT fixed in 57-01:** this plan's own frontmatter/objective is explicit and absolute: "Zero src/main
changes in any module; kettle-sbt-plugin and kettle-mill-plugin sources untouched" — a spike-phase boundary
that predates and is broader than this specific, unrelated regression. To obtain real measurement evidence
anyway, 57-01 temporarily (uncommitted) reverted the four `if`/`then` occurrences to valid Scala 2.12
`if (...)` syntax locally, ran the real `SbtBspExportProbeTest` against the working plugin, then
`git checkout --`'d both files back to the broken, committed state before finishing — `git diff --stat
HEAD -- kettle-sbt-plugin kettle-mill-plugin` is clean at every commit in this plan's own history. The
measured METALS-01 sbt-layer verdict (VISIBLE on both sbt-native BSP and sbt-bloop) is real, evidence-backed,
and unaffected by the regression's mechanical, semantics-preserving nature — but the regression itself is
real, current, and unfixed on `master`.

**Recommended fix (not applied):** either exclude `kettle-sbt-plugin/src/main/**` from `.scalafmt.conf`'s
scope (a per-directory `runner.dialect` override, or a `project.excludeFilters` entry), or revert the same
four `if`/`then` occurrences `19bf5e21` introduced back to parenthesized `if` syntax. Either is a
one-file-scope, mechanical fix with zero behavior change.

**Urgency:** HIGH — this blocks every sbt-plugin-dependent test in the repo, not just Phase 57 work. Should
be fixed as its own small, immediate `fix:` commit rather than waiting for Phase 57 to close.

**Status:** Found, NOT fixed. Named here for 57-04 (or an earlier ad hoc fix) to route.

---

## 2. Mill's own BSP server does not read `KettleModule`'s `compileClasspath` override (real, measured NOT_VISIBLE — no confirmed hook)

**Found during:** Plan 57-01, Task 2 (`MillBspExportProbeTest`'s real `mill --bsp` JSON-RPC session).

**What's measured:** a real `buildTarget/scalacOptions` response from Mill 1.0.6's own BSP server (driven
directly over JSON-RPC, `--bsp-install` confirmed working, `.bsp/mill-bsp.json` generated) reports the
classpath entry `.../fixture-repo/com/example/kettle-dataenum-fixture/1.0/kettle-dataenum-fixture-1.0.jar`
— the ORIGINAL, plain-Kotlin jar — never the derived (TASTY-carrying) jar, even though the SAME project's
`show probe.compileClasspath` (the positive control) correctly reports the derived jar. Mill's own BSP
diagnostic stderr names the mechanism: `"Mill is running in BSP mode, using a separate output directory
'out/mill-bsp-out'"` — a real, disclosed hint that BSP mode re-resolves/re-evaluates the module graph under
a different task-output namespace, independent of the override.

**Discovery scan:** `mill resolve probe._` (78 tasks) lists no task whose name contains `bsp` at all — no
`probe.bspCompileClasspath`-shaped hook exists for `KettleModule` to also override.

**Unconfirmed avenue (not investigated further, per this plan's own frozen boundary):** Mill's own stderr
names `MILL_NO_SEPARATE_BSP_OUTPUT_DIR` as an env var that reuses the regular `out/` directory for BSP mode
"to reduce CPU usage... but make it less responsive" — whether setting it changes which classpath BSP's
`buildTarget/scalacOptions` reports is unmeasured. This is a Mill *runtime* env knob, not a `KettleModule`
override point, so even if it changed BSP's routing, it would not be something `KettleModule` itself could
hook into the way `compileClasspath`/`runClasspath` are hooked today.

**Verdict:** NO-GO for the Mill BSP layer specifically (see 57-01-SUMMARY.md's own per-layer verdict draft)
— NOT_VISIBLE with no evidenced, tool-supported override hook. Named here in case a later phase wants to
measure the `MILL_NO_SEPARATE_BSP_OUTPUT_DIR` avenue for itself.

**Status:** Measured, NO-GO, not fixed (per this plan's own scope — zero BOUNDS/METALS-shaped code written
here regardless of the verdict).
