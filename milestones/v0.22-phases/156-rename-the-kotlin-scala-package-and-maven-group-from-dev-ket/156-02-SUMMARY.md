---
phase: 156-pkg-rename
plan: 02
subsystem: build-tooling
tags: [rename, package, maven-group]
requires: [156-01]
provides:
  - rename commit 48b7e18d on branch rename/halotukozak (worktree wt-156-rename)
requirements: [PKG-RENAME-01]
metrics:
  completed: 2026-11-13
---

# Phase 156 Plan 02: apply the rename in the worktree

Package `halotukozak.kettle`, Maven group `com.halotukozak`, plugin id `com.halotukozak.kettle`, committed as 48b7e18d on rename/halotukozak (not pushed).

## Result

- 42 directory roots moved with `git mv`; 665 paths now under `halotukozak/kettle`, 0 under `dev/kettle`; git reports 665 renames and 115 in-place modifications (780 files), no deletions.
- Final gate: `git grep -nE 'dev\\*\.kettle|dev/kettle|dev_kettle' -- . ':!.planning'` is empty. Test names with `dev-kettle` (hyphen) were left as planned.
- Services files hold `halotukozak.kettle.plugin.KettleCommandLineProcessor` / `KettlePluginRegistrar`. KettlePluginCoordinates: GROUP_ID `com.halotukozak`, GRADLE_PLUGIN_ID `com.halotukozak.kettle`, PLUGIN_ID `com.halotukozak.kettle.kettle-compiler-plugin`. Root group, sbt organization and mill organization are `com.halotukozak`. `config/ktlint/baseline.xml` is still well-formed.

## Compile and test results (worktree, one module at a time)

- compileKotlin + compileTestKotlin green: util, model, mapper, tasty-emitter, metadata-frontend, compiler-plugin, consumer, consumer-support, gradle-plugin, testkit; runtime and coroutines-runtime also compileScala/compileTestScala green.
- `:kettle-compiler-plugin:classes testClasses` green.
- `:kettle-model:test` green.
- `:kettle-gradle-plugin:test`: 79 run, 35 failed, 25 skipped. All 35 failures contain HTTP 429 "Too Many Requests" from repo.maven.apache.org / plugins.gradle.org (the TestKit consumer builds could not resolve kotlin-stdlib 2.4.21; one test saw `expected:<200> but was:<429>`). Verified programmatically from the JUnit XML: 0 failures without a 429. Environmental rate limiting, not the rename; needs a rerun on CI or a mirror to confirm.

## Deviations from Plan

**1. [Rule 3 - blocker] classify.py path-keyed rules and prose-overrides.tsv keys point at pre-move paths.** `apply` after `git mv` reported 20 UNCLASSIFIED. Ran a scratchpad copy of the tools with `/dev/kettle/` rewritten to `/halotukozak/kettle/` in the path-suffix rules and tsv keys. Master's tools were not modified.

**2. [Rule 1 - bug] Split-token and Maven repo-layout cases the classifier rewrote as package.** Fixed by hand:
- MillPluginFixture.kt: `"repository", "dev", "kettle"` to `"com", "halotukozak"`, and two failure messages `halotukozak/kettle/$NAME*` to `com/halotukozak/$NAME*`.
- MillPluginPurityTest.kt:52, SbtPluginFixture.kt:72, SbtPluginPurityTest.kt:52: `repo.resolve(...)` paths to `com/halotukozak/...`; doc comments at SbtPluginFixture.kt:107 and ToolFixtureSupport.kt:38 likewise; kettle-mill-plugin/build.mill:24 comment.
- kettle-mill-plugin/build.mill:76 and kettle-sbt-plugin/build.sbt:51: `/ "dev" / "kettle" /` to `/ "halotukozak" / "kettle" /` (generated source dir must match the new package).

Left as is: variable names `devKettle` / `m2DevKettle`, and `SbtScratchProject.PROBE_PLUGIN_ORG = "halotukozak.kettle.probe"` (classified as package, self-contained probe).

## Lines over 120 chars (added lines; plan 03 ktlintFormat to wrap)

Source files (Kotlin/Scala), one line each unless noted: MillPluginFixture.kt (3, max 136), RuntimeBackingSpec.kt (197), Scala3TreePickler.kt (183), ValueClassErasureBridgeRuntimeBackingTest.kt (149), NestedClassMappingTest.kt (141), MillPluginPurityTest.kt (128), RuntimeBackingSpecCodec.kt (127), SbtPluginHostileNeighborTest.kt (127), ClassShapeAcceptanceTest.kt (126), ValueClassMemberBridgeRuntimeBackingTest.kt (126), RuntimeBackingPassTest.kt (124), SuspendRuntimeBacking.kt (124), MetadataTypeMapperImpl.kt (124), JarHygieneMatchers.kt (123), TargetNameAcceptanceTest.kt (123), KettlePlugin.scala (123), CaseClassSynthesis.kt (121), KettleConsumerSampleProject.kt (121), KettleConsumerGradlePlugin.kt (121). Other: mirror.init.gradle (4, max 184), markdown docs/README (many table rows, FEATURE_PARITY.md 107 lines, mostly pre-existing wide tables). Total 219 added lines over 120 across 31 files.

## Known Stubs

None.

## Self-Check: PASSED

Commit 48b7e18d exists on rename/halotukozak; git grep gate empty; module logs in the session scratchpad.
