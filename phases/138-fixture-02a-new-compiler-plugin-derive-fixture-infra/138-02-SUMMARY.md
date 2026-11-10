---
phase: 138-fixture-02a-new-compiler-plugin-derive-fixture-infra
plan: 02
status: complete
requirements: [FIXTURE-02a]
tags: [fixtures, compiler-plugin, compile-error, derived-jar-mode]
key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unapply-wrong-arity/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unapply-wrong-type/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/jvmstatic-ir-plugin/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/jvmstatic-derived-jar/
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassUnapplyAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/JvmStaticObjectMemberAcceptanceTest.kt
completed: 2026-11-10
---

# 138-02 DataClassUnapply compile-error legs and JvmStatic mode pair

## Result

This plan is the first to exercise `expect=compile-error`, a blank `scalaOptions=`, and
`mode=new-plugin-derive(derived-jar-mode)` through committed fixture folders.

- `unapply-wrong-arity` and `unapply-wrong-type` are `expect=compile-error` fixtures with `scalaOptions=` present
  but blank, so the options list is empty (no `-Werror`), as in the original `consumerResultWithoutWerror`. Both
  pass. The observed diagnostics were `Wrong number of argument patterns for kettle.sample.Point; expected: (Int, Int)`
  (E107) and `Found:    (kettle.consumer.bad.D.a : Int)` (E007). Each is copied from the run's own output into
  `expected.check`.
- `jvmstatic-ir-plugin` and `jvmstatic-derived-jar` share byte-identical `Registry.kt`, `Consumer.scala` and
  `expected.check` (`42|hello|7|companion`); only `mode=` differs. Both pass. The derived-jar folder is the first
  committed proof of derived-jar mode.
- `DataClassUnapplyAcceptanceTest` is edited, not deleted. It keeps its 4 compile-success-only methods, the
  `consumerResult`, `pointFixture` and `shapesFixture` helpers and the KDoc (reworded to point at the fixtures).
  The 2 migrated methods and the now-unused `consumerResultWithoutWerror` are gone.
- `JvmStaticObjectMemberAcceptanceTest` keeps only the ASM `INVOKESTATIC` test. `deriveRegistryJar`,
  `readMethodStaticness`, `FIXTURE` and `kotlinStdlibJar` still have live callers; the unused `CONSUMER` constant,
  the unused imports and the stale `Task N` banner comments were removed.

## Exclusion category introduced here: "compile-success-only, no real runtime backing to invoke"

`DataClassUnapplyAcceptanceTest`'s 4 other methods (`a val destructuring binds both fields`, `a pattern match
destructures the data class`, `unapply is callable directly and returns the class itself`, `nested destructuring
works`) are NOT migrated. The class KDoc states `Point.unapply(p)` "would throw `NoSuchMethodError` if actually
EXECUTED, because Kettle authors `Point$.class` as an empty carrier with no real `unapply` body yet". `expect=success`
always invokes the entry point, so migrating them would change what they prove. The nested test also asserts the
`.tasty` file set, which the fixture mechanism cannot express.

## Verification

Run in a detached worktree at `aa62d940` (the commit holding the 138-01 summary): `./gradlew
:kettle-compiler-plugin:test --continue --rerun`, counts read from `build/test-results` XML.

- `PluginDeriveFixtureFactoryTest`: 10 dynamic cases, all PASS (6 from 138-01 plus 4 here).
- `DataClassUnapplyAcceptanceTest`: 4 `@Test` methods remain. `JvmStaticObjectMemberAcceptanceTest`: 1 remains.
- Full module: 666 cases, 517 PASS, 149 FAIL, identical totals to the frozen BEFORE baseline (`66c3adf1`).
  Per-case diff against `138-BEFORE-plugin.cases`: 10 removed (the 6 `ActualDeclarationKindAcceptanceTest` cases
  from 138-01, 2 `DataClassUnapplyAcceptanceTest`, 2 `JvmStaticObjectMemberAcceptanceTest`), 10 added (the dynamic
  fixture cases, all PASS), 0 outcome changes among the other 656 cases. The 149 FAIL cases are the same
  collapsed-embedded-Scala `[E018]` family as at base.

Neither migrated file was dirty in the main tree, so the changes landed as plain edits and were checked
byte-identical (`cmp`/`diff -r`) with the versions that ran green.

## Commits

- `db37d83b` DataClassUnapply: 2 compile-error fixtures plus the Kotlin class edit (9 files).
- `4d561b99` JvmStatic: 2 mode-paired fixtures plus the Kotlin class edit (9 files).

## Deviations from Plan

**1. [Disclosed coverage loss] Emit-time asserts no longer run for the two JvmStatic sites.** The old tests also
asserted zero `kettle/jvmstatic/Registry` runtime-backing skips (`attribution.runtimeBacking.skipped` /
`derived.report.runtimeBacking.skipped`) before compiling the consumer. The fixture mechanism cannot express that.
The negative legs previously asserted only `errorCount >= 1`; the fixtures assert a specific diagnostic substring,
which is stricter. Recommendation (same as 138-01): 138-05 decides whether to extend the mechanism with optional
emit-time assertions or keep one residual Kotlin test for them.

**2. [Cleanup] Removed dead code and stale banner comments** in the two edited Kotlin files (unused `CONSUMER`,
imports, `Task N` banners), because the migration made them dead.

No auth gates. No foreign dirty files were touched; the only foreign paths seen in the shared index were the
staged `buildSrc/settings.gradle.kts`, `kettle-testkit` `ScalaVersion*.kt` and `kettle-util` `AssertThrows.kt`,
left uncommitted.

## Known Stubs

None.

## Self-Check: PASSED

Commits `db37d83b` and `4d561b99` exist; the four fixture folders and two edited Kotlin files match the worktree
versions that ran green; counts above come from the test-results XML of that run.
