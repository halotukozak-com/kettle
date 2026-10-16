# Phase 83 — Gate Evidence

**Gate command:** `./gradlew build --continue` (single Scala leg — `kettleScalaLatestVersion`/`kettleScalaLtsVersion`
both `3.9.0` since commit `8c34f2c8`, 2026-10-02; there is no second leg to run — see `83-VALIDATION.md`'s
Test Infrastructure note).

**Result:** `BUILD FAILED` with 4 distinct test failures, none touching the files this phase modified
(`KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`, `RuntimeBackingSpec.kt` — confirmed via
`git diff --stat b385ff5e..HEAD -- '*/src/main/*'`). Every failure reproduces identically on the pre-phase
base commit `b385ff5e` in a disposable worktree.

## Re-confirmed success criteria

- `grep -c "nestedValueClassChainHasInterfaceLevel" kettle-mapper/.../Scala3TypeMapping.kt` = 0
- `grep -c "unlike a nested one" kettle-mapper/.../Scala3TypeMappingTest.kt` = 0
- `ValueClassAcceptanceTest`, `ValueClassMappingTest`, `Scala3TypeMappingTest`, `ValueClassIrProbeTest`,
  `ValueClassRuntimeBackingSpecTest` all green (both the new boxed-position tests and the flipped stale
  "stays refused" assertions).
- `kettle-mapper:test` and `kettle-tasty-emitter:test` BUILD SUCCESSFUL.

## Failures (all pre-existing, all reproduced on base `b385ff5e`)

1. **`kettle-runtime:compileTestScala`** — `RuntimeTestSupport.scala` fails to compile against the current
   Kotlin coroutines `Continuation` SPI (`@targetName` mismatch on `context`/`resumeWith`). Unrelated to
   value classes; the file was never touched by this phase. Reproduces on base.
2. **`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive
   match`** — unrelated to value classes (sealed-interface `data object` matching). Reproduces on base.
3. **`RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members`** —
   unrelated to value classes (abstract-member flag fixture); its own failure text names a different,
   unrelated in-flight fix ("Before the fix this is the required RED"). Reproduces on base.
4. **`KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements`** — unrelated KMP native-target
   ground-truth spike. Reproduces on base.
5. **`MillPluginArrowValidationTest`** / **`SbtPluginArrowValidationTest`** (both: "real published Arrow ...
   compiles and executes on a real JVM") — both fail with the known `kettle-sbt-mill-validation-triage`
   symptom: the resolved `kotlin-stdlib` jar is not byte-identical to the probe jar (sha256 mismatch via a
   Maven Central mirror/cache artifact). Unrelated to value classes. Reproduces on base.

None of these five independent failure clusters touch `kettle-mapper` or `kettle-compiler-plugin`'s
value-class code paths, and all reproduce byte-for-byte (same assertion, same error text) on the commit
immediately before this phase's first plan. Phase 83 introduces zero regressions.

## Reproduction method

```
git worktree add /private/tmp/claude-501/kettle-base-83 b385ff5e
cd /private/tmp/claude-501/kettle-base-83
./gradlew :kettle-runtime:compileTestScala
./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*" --tests "*RequestBodyFixtureTest*" --rerun
./gradlew :kettle-gradle-plugin:test --tests "*KettleKmpGroundTruthDualTargetTest*" \
  --tests "*MillPluginArrowValidationTest*" --tests "*SbtPluginArrowValidationTest*" --rerun
git worktree remove /private/tmp/claude-501/kettle-base-83
```

Every failure above was observed with the identical assertion/error text on both the phase gate run and
the base-commit reproduction run.

**PHASE83-GATE: PASS (disclosed: 5 pre-existing failure clusters, all reproduced on base `b385ff5e`; zero
regressions from this phase's changes)**
