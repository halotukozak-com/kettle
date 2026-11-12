---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 06
subsystem: mapper
tags: [type-alias, lift, kettle-mapper]
requires: [151-01, 151-02]
provides: generic typealias lift (class a) in the mapper
affects: [kettle-mapper, kettle-compiler-plugin tests]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/TypeAliasMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/PlatformTypeAliasMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-06-* (5 folders)
metrics:
  completed: 2026-11-12
---

# Phase 151 Plan 06: lift generic TYPE_ALIAS Summary

The mapper no longer refuses a generic `typealias` whose target is a Kotlin-compiled type: `KTypeAliasDecl.toScala3` now maps it with its type parameters, and the existing emitter LAMBDAtpt writer pickles it. An alias is refused only when its target is itself unrepresentable, with the target's own reason.

## What changed

- `ModuleMapping.kt`: removed the `typeParameterNames.isNotEmpty() && !expandsToPlatformClass` refusal and updated the KDoc. `UnsupportedConstruct.TYPE_ALIAS` is untouched (enum constant, docs and `UnsupportedFeature.kt` belong to the closing plan).
- Mapper tests (Kotest matchers): the pinned "generic alias is refused ... type lambda" test became two positive tests (`Handler<T> = (T) -> Unit`, `Table<K, V> = Map<K, List<V>>`) plus a negative control (generic alias to a generic value class keeps the value-class refusal and yields no alias). `PlatformTypeAliasMappingTest` "still refused" test flipped to a positive mapping test. The "file whose only alias is refused" test now uses a still-unrepresentable target (non-identifier nested reference).
- Fixtures (`pluginDeriveFixtures/unsup151-06-*`): `generic-function-alias`, `generic-map-alias` (each plugin mode and `-jar` derived-jar mode, `expect=success`, `-Werror`), and `control-alias-to-refused-target` (exact `expected.warnings`: the generic value class and the alias naming it).

## RED evidence (before the mapper change, worktree detached at base)

- `:kettle-mapper:test --tests '*TypeAliasMappingTest*'`: 14 run, 4 failed; the three positive tests fail at `unsupported.shouldBeEmpty()` (a refusal is present), the control fails because the construct is `TYPE_ALIAS` instead of `VALUE_CLASS`.
- Fixtures (`PluginDeriveFixtureFactoryTest`, trimmed to the new folders): plugin mode fails with `type alias kettle.sample.Handler: a generic type alias needs a Scala 3 type lambda (LAMBDAtpt) ...`; derived-jar mode fails with scalac `value Handler is not a member of kettle.sample`. The failure is the refusal in both modes.

## GREEN evidence

- `:kettle-mapper:test` (full module): BUILD SUCCESSFUL; before/after parity: the only changed tests are the flipped/added alias tests above, every other mapper test is unchanged and green.
- Fixtures: 5/5 pass in both modes (function alias returns `n=3`, map alias returns `7`; the Table consumer uses `java.util.Map`/`java.util.List` because Kotlin `Map`/`List` map to the JVM collections, which is the existing mapping, not new behavior). Run through the compiler-plugin test task's own toolchain (scalac 3.9.0), offline with the force36 init script; the run covered only the new fixture folders (the other 418 were set aside in the worktree only).
- `ArrowIorAcceptanceTest` and `ArrowModuleCompileSmokeTest`: green after the assertion fix below.

## Deviations from Plan

**1. [Rule 1 - consequence of the lift] `ArrowIorAcceptanceTest` pinned the lifted refusal.** `IorNel<A, B> = Ior<Nel<A>, B>` is still refused, but now with the target's reason (`arrow.core.NonEmptyList is a @JvmInline value class declaring its own type parameter(s)`) instead of the blanket "type lambda" text. Changed the one `shouldContain` and its comment/clue; the test file is outside `files_modified` but is not owned by any other plan and is a direct pin of this lift.

**2. Single commit.** Per the orchestrator's instruction RED and GREEN are in one commit instead of two (the RED evidence above was captured before the mapper change).

**3. ARROW-COVERAGE-BASELINE.md not edited.** Its `type alias | 6` row will drop when arrow is re-measured (IorNel and similar are still refused, now as `VALUE_CLASS`); `ArrowModuleCompileSmokeTest` stayed green, so the row is stale but not enforced. The closing plan owns it.

## CI-PENDING

- Real-library proofs (ktor-server-core TYPE_ALIAS 3, arrow-fx-coroutines 2, kotest-assertions-core 1 expected to drop; no other category may move) were not run locally (heavy consumer proofs, cleared `~/.kettle/consumer-cache`, network). Command per library: `./gradlew --offline --init-script <force36> :kettle-testkit:test --tests '*KtorServerCoreRealLibraryConsumerProofTest*'` (and the Kotest / arrow-fx counterparts). Unmeasured: whether the three real aliases map or are refused for another reason (their targets may involve value classes).
- Plugin-mode and derived-jar-mode fixtures ran only on the local pinned toolchain of the test task; CI run of the full `PluginDeriveFixtureFactoryTest` is needed to confirm no other fixture regressed (none references a generic alias per grep).

## What still fails after this lands

- An alias (generic or not) whose target is unrepresentable (generic value class, non-identifier nested reference) is refused with the target's reason; `TYPE_ALIAS` is no longer emitted by the mapper at all, so the closing plan can retire the constant once CI is green.
- No marker constant or `skipped.isEmpty()` assertion pinning the alias skip was found outside the tests listed above.

## Known Stubs

None.

## Self-Check: PASSED
