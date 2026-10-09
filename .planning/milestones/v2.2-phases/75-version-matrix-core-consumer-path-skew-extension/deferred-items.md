# Phase 75 -- Deferred Items

Out-of-scope findings surfaced during this phase's own work, logged here rather than fixed (per this
project's own scope-boundary discipline: only issues directly caused by a phase's own changes get fixed in
that phase).

1. **`kettle-compiler-plugin/src/main`'s `KettleTastyPipeline.kt`/`IrModuleExtractor.kt` fail to compile
   against the bumped Kotlin 2.4.20 compiler (BLOCKER, see 75-01-SUMMARY.md for full detail).**
   - `KettleTastyPipeline.kt:74`'s `warn()` helper reads `configuration[CommonConfigurationKeys.
     MESSAGE_COLLECTOR_KEY]` directly -- Kotlin 2.4.20 now gates this behind an opt-in requirement
     (`OPT_IN_USAGE_ERROR`), recommending `CompilerConfiguration.report` instead.
   - `IrModuleExtractor.kt:538`'s `IrProperty.isJvmStatic()` calls the K1-era `hasAnnotation(...)` overload
     twice on the same line -- Kotlin 2.4.20 now flags it "part of K1 API, which is planned to be deprecated
     and reworked" as a hard error, not a warning.
   - Confirmed via a pre-bump (`37c175f8`) detached-worktree `--rerun-tasks` recompile: compiles CLEANLY
     before the bump, fails after it -- a genuine BUMP-REGRESSION, not a pre-existing condition.
   - **Status:** Open, NOT fixed by Plan 75-01 per that plan's own explicit scope boundary ("if it needs a
     change to kettle-compiler-plugin/src/main ... STOP and report it as a blocker ... instead of widening
     scope"). A later Phase 75 plan (or Phase 76/KPLUG-01, since it already owns the kctfork/compiler-plugin
     multi-version seam) needs to adopt the non-deprecated API shapes in both files before any
     `kctfork`-driven test can run on the default (2.4.20) leg again.
   - Full detail: `evidence/75-01-kotlin-bump.txt`'s "Task 2" section.
   - **Resolved (Phase 76):** `KettleTastyPipeline.kt`'s `warn()` moved to
     `CompilerConfiguration.messageCollector` under `@OptIn(MessageCollectorAccess::class)`, and
     `IrModuleExtractor.kt`'s `isJvmStatic()` moved to the `ClassId`-overload `hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic)` -- commit `4b2ce2c7` (76-01). Full default-leg suite reconfirmed
     601/601, 0 failures.

2. **`docs/version-configuration.md`'s `kettleScalaLtsVersion` property-table row still says `3.3.8`, but
   `gradle.properties`'s actual current value is `3.9.0`.**
   - Pre-existing documentation/config drift, unrelated to this plan's Kotlin-only edits (confirmed via
     `./gradlew -q printResolvedVersions`, which reports `kettleScalaLtsVersion=3.9.0` on this plan's own
     commit, and via `gradle.properties` itself, which has carried `kettleScalaLtsVersion=3.9.0` since before
     this plan's first commit).
   - Only the Kotlin-matrix sample block (the five-line `printResolvedVersions` output example) was corrected
     to `3.9.0` in this plan's own Task 2 docs commit, per that task's explicit "update the sample block
     values to the current gradle.properties values" instruction. The property table's own `3.3.8` cell, and
     the "Why 3.LTS/3.NEXT are not usable" section's narrative claim that the LTS-floor leg "deliberately
     stays at `3.3.8`", were left untouched -- out of this plan's own Kotlin-scoped boundary.
   - **Status:** Resolved.
   - **Resolved (Phase 77):** plan 77-02 corrected the property-table cell and the "Why 3.LTS" narrative.

3. **Compiler-plugin per-Kotlin-line test wiring (hand-off to Phase 76 / KPLUG-01).**
   - **What is NOT built in Phase 75 and why:** `kctfork` resolves exactly one
     `kotlin-compiler-embeddable` coordinate onto `:kettle-compiler-plugin`'s `testRuntimeClasspath` per
     Gradle invocation (a normal dependency resolution, not an out-of-process fork the way the
     `JavaExec`-based skew mechanism is) -- Phase 74's own cross-major control measured this directly: a
     mismatched kctfork/compiler pairing throws a hard `NoSuchMethodError` before any Kettle logic runs.
     There is therefore no way to run all three Kotlin lines' compiler-plugin differential tests inside one
     Gradle invocation the way the skew fixture's three jars coexist inside one `:kettle-testkit:test` run.
     Separately, `:kettle-compiler-plugin:compileKotlin` is currently red on the default (`kettleKotlinVersion`)
     leg -- see item 1 above -- so there is nothing to run per-line against yet even on the current pin.
   - **Expected shape:** one Gradle invocation per Kotlin line, crossed with `-PscalaTestVersion` the same
     way the existing Scala dimension already works, inside the EXISTING Scala-leg CI jobs (or a dedicated
     step within them) -- NOT new full-build jobs, and NOT a new YAML matrix axis.
   - **Explicit warning:** the per-line selector MUST be a NEW, test-only property (e.g.
     `-PkctforkKotlinLine=<key>`) that swaps only `kctfork` plus the Kotlin compiler on
     `:kettle-compiler-plugin`'s own test runtime classpath. It must NOT be `-PkotlinVersion` -- that flag
     re-applies a different Kotlin Gradle Plugin to EVERY Kettle module (the superseded "rebuild everything
     per line" model this milestone's own 2026-10-08 architecture correction already walked back once).
   - **Also note:** `.claude/skills/kettle-kotlin-version-matrix-cartesian` and
     `kettle-measurement-spike-scope-invisibility` still describe the superseded model and need correcting
     or retiring -- not done here, left for whoever next touches those skills (likely Phase 76).
   - **Status:** Open, routed to Phase 76 (KPLUG-01). See `ROADMAP.md`'s Phase 76 section for the
     "Inherits from Phase 75" note.
   - **Resolved (Phase 76):** matrix-indexed kctfork catalog aliases (`kctfork-core-kt19`/`kctfork-core-kt20`,
     commit `8bdec76a`, 76-03) plus the `testKt19`/`testKt20`/`testAllKotlinLines` Gradle tasks (76-03/76-05)
     deliver exactly the warned-against shape correctly: the per-line selector became distinct Gradle TASK
     NAMES, not a `-P` flag of any kind (neither the forbidden `-PkotlinVersion` nor the originally-suggested
     `-PkctforkKotlinLine`) -- an even stronger structural guarantee than the warning asked for, since a task
     name can never be left unset by accident the way a `-P` flag can. `.claude/skills/kettle-kotlin-version-matrix-cartesian`
     and `kettle-measurement-spike-scope-invisibility` were reviewed and corrected/confirmed model-neutral in
     76-06.
