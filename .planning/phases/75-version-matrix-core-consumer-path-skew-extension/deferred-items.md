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
   - **Status:** Open, unassigned to any phase. Not a KOTVER-01/02 blocker.
