---
phase: 153-warn-zero-01-zero-compiler-warnings-and-kotest-in-place-of-j
plan: 2
subsystem: build
tags: [warnings, guard, compat-lines, sbt, mill, examples, ci]
requirements: [WARN-ZERO-01]
status: complete locally (CI confirmation pending; WARN-ZERO-01 not ticked)
completed: 2026-11-12
---

# Phase 153 Plan 02: warnings the guard did not cover Summary

The compat Kotlin lines, the sbt and Mill plugins and two of three examples now compile warning-free with warnings fatal, and the Node 20 and CDS infrastructure warnings are fixed. Not zero: ktlint, the examples' consumer-showcase compile, the Scala 3.3.x and 3-next legs.

## Per item

| Item | Before | After |
|---|---|---|
| 1. kettle-compiler-plugin compat lines (compileMainKt21/22/23) | 3 `w:` (`IrType.isNullable()` deprecated), lines exempt from the guard | 0, exemption removed |
| 1. all 15 compile*Kotlin tasks of kettle-compiler-plugin, `--rerun-tasks` | 3 | 0 |
| 2. `-PkotlinVersion` pinned lines | guard skipped | measured, see below |
| 3. kettle-sbt-plugin (sbt 1.10.7, Scala 2.12.20) | 0 compiler, 1 sbt `versionScheme` warning at publish | 0, plus `-deprecation -feature -unchecked -Xlint -Werror` |
| 3. kettle-mill-plugin (Mill 1.0.6, Scala 3.7.4) | 0 | 0, plus `-deprecation -feature -unchecked -Werror` |
| 3. examples/consumer-showcase (Scala 3.3.8) | 8 feature warnings (implicit `Conversion`) | 0 warnings, `-Werror` added; the module still does not compile (error below) |
| 3. examples/coroutines-showcase (Scala 3.9.0) | 0 | 0, `-Werror` added |
| 3. examples/feature-showcase kotlin-lib (Kotlin 2.4.0) | 0 | 0 |
| 3. examples/feature-showcase scala-consumer (scala-cli, 3.3.8) | 0 | 0, `//> using options ... -Werror` added |
| 4. `setup-java v4 is deprecated` and Node 20 action warning | present in every job | actions bumped (below) |
| 4. JVM CDS notice in test-rest (4 occurrences in the green run) | 4 | 0 in the reproduced test |
| 5. ktlint 1.8.0, whole repo | not measured | 5886 violations plus 2 unparseable files |
| Default leg after `clean`: Kotlin main, test, testFixtures, Scala main, test | 0 | 0 (`w:` 0, `[Warn]` 0, Gradle deprecation 0) |

## What changed

1. `IrType.isNullable()` in `org.jetbrains.kotlin.ir.types` is deprecated from the 2.1 line; the replacement `org.jetbrains.kotlin.ir.util.isNullable` exists from 2.1 (checked with `javap` on the 1.9.25, 2.0.21 and 2.1.21 jars; 2.2.21 and 2.3.21 have it as well). The shared `compatPre22` seam spans lines 19 to 23, so the call moved into two new per-line seam directories: `compatIrTypeLegacy` (lines 19, 20) and `compatIrTypeUtil` (lines 21, 22, 23). No `@Suppress`. Root `build.gradle.kts` lost the `compileMainKt\d+Kotlin` exemption.
2. `-PkotlinVersion` pinned lines cannot be measured because no older line compiles Kettle at all: 1.9.25 fails at plugin resolution (`org.jetbrains.kotlin.plugin.power-assert` 1.9.25 does not exist), 2.0.21 fails in the build script (`PowerAssertCompilationFilter` import), 2.4.21 fails with `UNSUPPORTED_FEATURE` in `:kettle-util:compileTestKotlin` and `:kettle-model:compileKotlin` (the sources use 2.5 syntax). CI never compiles with a pinned older line; the version-matrix legs are the `compileMainKtNN`/`testKtNN` compat compilations of item 1, which are now guarded. The guard now skips only when `-PkotlinVersion` differs from `kettleKotlinVersion`; CI's `-PkotlinVersion="$KOTLIN"` assertion step (pinned to the default) is guarded. Verified: `-PkotlinVersion=2.5.0-Beta2 compileKotlin compileTestKotlin --rerun-tasks` gives 0 warnings.
3. All three launchers exist locally. The build-local repo needs `kettle-model`, `kettle-util`, `kettle-consumer-support` (plus the rest for the examples) published with `publishAllPublicationsToKettleTestRepoRepository`. Central answers 429 to sbt, Mill and scala-cli too: used `set ThisBuild / resolvers += "jb" at "https://cache-redirector.jetbrains.com/maven-central"` for sbt and `COURSIER_REPOSITORIES="ivy2Local|https://cache-redirector.jetbrains.com/maven-central"` for Mill and scala-cli. The `/opt/homebrew/bin/mill` launcher is 0.12.5 and cannot read the plugin's `.mill-version` 1.0.6, so `~/.cache/mill/download/1.0.6 --no-daemon compile` was used (already cached, nothing installed). sbt plugin gained `ThisBuild / versionScheme := Some("early-semver")` (the publish-time sbt warning). consumer-showcase `Main.scala` gained `import scala.language.implicitConversions` (cause of the 8 feature warnings: `given Conversion` use sites).
4. `ci.yml` (only the `uses:` versions): `actions/checkout@v7`, `actions/setup-java@v6`, `gradle/actions/setup-gradle@v5`, `actions/upload-artifact@v7`, `actions/download-artifact@v8`. All are `using: node24` (verified in each tag's `action.yml`, latest releases checked with `gh api .../releases/latest`); the runner in the green run is 2.338.2, the node24 minimum is 2.327.1. setup-gradle stays on v5 on purpose: v6 is the current major but its release notes say upgrading to v6 accepts the Gradle Terms of Use for the proprietary `gradle-actions-caching` component, a licensing decision for the owner (v5 is node24 and has no such change). upload/download-artifact were bumped too because the same Node 20 warning in the green run lists `upload-artifact@v4`. `punycode` DEP0040 comes from the Node runtime inside an action: noted, not chased (it may disappear with node24 actions; not verified).
   The CDS notice (`OpenJDK 64-Bit Server VM warning: Sharing is only supported for boot loader classes because bootstrap classpath has been appended`) is printed by the `kettle-testkit` test JVM, once per test that runs the real mockk jar: mockk attaches a ByteBuddy agent that appends to the bootstrap classpath. `-Xshare:auto` is the default and does not help; reproduced locally with `MockkRealLibraryConsumerProofTest` (3 occurrences before) and 0 after `jvmArgs("-Xshare:off")` on `kettle-testkit`'s `tasks.test`. It disables CDS in that one test fork (slightly slower JVM start), which is the only fix there is: accepted as suppression of the cause, not of the message.
5. ktlint 1.8.0 is installed (`/opt/homebrew/bin/ktlint`). Run with the repo's `.editorconfig` over `**/*.kt` and `**/*.kts`, excluding build, out, target, .gradle and .planning. 5886 violations: kettle-compiler-plugin 4439, kettle-mapper 664, kettle-tasty-emitter 390, kettle-testkit 267, kettle-consumer 87, kettle-model 76, kettle-gradle-plugin 63, kettle-metadata-frontend 57, kettle-util 19, rest under 10. Top rules: blank-line-before-declaration 1208, statement-wrapping 1060, chain-method-continuation 862, function-signature 844, argument-list-wrapping 712, max-line-length 314. Two files do not parse with ktlint 1.8.0 (`DefaultArgumentMappingTest.kt:264`, `CrossFileToplevelMergeTest.kt:376`: collection-literal syntax), and the root `build.gradle.kts`/`settings.gradle.kts` are linted although `.editorconfig` disables `**/*.gradle.kts` (the glob does not match root-level files). Phase 148 not implemented; ktlint zero is blocked on it. Raw output is in the session scratchpad only.

## Still not zero or not measurable

- ktlint: 5886 violations plus 2 unparseable files (Phase 148 owns the check, the config decisions and the reformat).
- `examples/consumer-showcase` does not compile at this base: `Main.scala:330` `value getRoutes is not a member of org.http4k.routing.RoutingHttpHandler` (`varargRoutesProof`). Pre-existing and independent of this plan (reproduced after publishing everything from this tree); warnings in it are 0 and the `-Werror` guard is in place, but a green compile of this example is unverified. The derivation also prints many `Kettle: skipped kettle: ...` and `dev.kettle.metadata.MetadataDiagnostic@...` lines: tool diagnostics, not compiler warnings, but noise and the second looks like a missing `toString`.
- `examples/` are not built by CI except feature-showcase; the new `-Werror` options in consumer-showcase and coroutines-showcase are never exercised by CI.
- `-PkotlinVersion` pinned to a Kotlin line other than the default: not measurable (Kettle does not compile on them); the guard is skipped there.
- Scala legs 3.3.x and 3-next: owned by Phase 145-01 (branch measure-145), not touched here; this plan's Scala count is the default leg only. The examples' `-Werror` on 3.3.8 was exercised for feature-showcase and consumer-showcase (warning-free), nothing else on 3.3.x.
- CI changes (action bumps, `-Xshare:off`) are unverified until a CI run: the new majors run on the local runner version by metadata only.
- `punycode` DeprecationWarning: noted.
- kettle-sbt-plugin has no test sources and kettle-mill-plugin's `compile` only; their test compiles are not applicable.
- Gradle publish of the test repo and `~/.ivy2/local` (feature-showcase kotlin-lib) were written during measurement; nothing tracked.

## Deviations from Plan

None beyond the plan's own scope: upload/download-artifact were bumped in addition to the three actions named in the task because the same warning lists them.
