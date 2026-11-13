---
phase: 138-fixture-02a-new-compiler-plugin-derive-fixture-infra
plan: 01
status: complete
requirements: [FIXTURE-02a]
tags: [fixtures, compiler-plugin, derive, test-infra]
key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixtureFactoryTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/README.md
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/ (6 fixture folders)
    - .planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-BEFORE-plugin.cases
    - .planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-BEFORE-testkit.cases
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualDeclarationKindAcceptanceTest.kt
completed: 2026-11-10
---

# 138-01 pluginDeriveFixtures infrastructure + ActualDeclarationKindAcceptanceTest migration

## Result

A new fixture family, `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/`, is discovered by the
`@TestFactory` in `PluginDeriveFixtureFactoryTest` and run by `PluginDeriveFixtureRunner` with no Gradle wiring.
Each folder holds `setup.properties`, the Kotlin `.kt` source, the Scala consumer `.scala` source, and
`expected.check`. The folder contract is documented in `pluginDeriveFixtures/README.md`.

The runner implements two modes (`new-plugin-derive`, `new-plugin-derive(derived-jar-mode)`), the `arrowCore`
escape hatch, and four outcomes (`success`, `compile-error`, `crash`, `runtime-error`). A present-but-blank
`scalaOptions=` parses to an empty list, which is distinct from an absent key (default `-Werror`).

The six `ActualDeclarationKindAcceptanceTest` call sites (class with ctor val and companion, fun, val, object,
interface passed back, annotation class) became six fixture folders. The Kotlin class now keeps only the
tasty-parity test.

## Commits

- `66c3adf1` captures the BEFORE baseline at base `7b19fd04`. Files: `138-BEFORE-plugin.cases` (666 cases: 517
  PASS, 149 FAIL) and `138-BEFORE-testkit.cases` (408 cases: 397 PASS, 10 FAIL, 1 SKIP).
- `3d321804` adds the infrastructure and the migration (34 files, +792/-200): `PluginDeriveFixture.kt`,
  `PluginDeriveFixtureFactoryTest.kt`, `README.md`, six fixture folders, and the reduced
  `ActualDeclarationKindAcceptanceTest.kt`. The commit and its 34-file list were verified against git before
  this SUMMARY was written.

## Parity (after-run)

- `PluginDeriveFixtureFactoryTest`: 6 dynamic tests, all PASS.
- `ActualDeclarationKindAcceptanceTest`: 1 test (tasty parity), PASS.
- Full `:kettle-compiler-plugin:test`: 666 cases, 517 PASS, 149 FAIL. The 149 failures are the same pre-existing
  `[E018]` collapsed-embedded-Scala family seen in the BEFORE baseline. The only differences are the 6 old
  `ActualDeclarationKindAcceptanceTest` cases removed and the 6 new dynamic cases added.

## Modes and outcomes proven

- `new-plugin-derive`: proven by all six committed fixtures, outcome `success`.
- `new-plugin-derive(derived-jar-mode)`: proven only by a temporary, uncommitted single-file fixture (class
  `Box`, Scala `new Box(21).doubled()` = 42, through `compilePlainFixtureJar` + `DerivedJarAssembler.assemble`).
  No committed folder exercises derived-jar mode yet.
- `compile-error`, `crash`, `runtime-error` and blank `scalaOptions=` handling are implemented and documented
  in the README but not exercised by any committed fixture.

## Deviations from Plan

**1. [Process] Draft adopted from an earlier cut-off attempt.** The implementation was adopted nearly verbatim
from an earlier attempt that was cut off. It compiled on the first try. The `expected.check` `PLACEHOLDER`
lines were filled from the observed `actual:` lines, and one sentence was removed from a fixture description.

**2. [Disclosed coverage loss] Assertions the fixture mechanism cannot express.** The original multiplatform
`actual annotation class` test also asserted that `MyAnno.class` is present and `MyAnno.tasty` is absent on both
the multiplatform and plain-control outputs. The old tests also ran emit-time asserts (no Kettle warnings, no
runtime-backing skips). The fixture mechanism has no way to express these, so for the six migrated sites they no
longer run. The surviving tasty-parity test keeps its own copy of the equivalent checks.

Recommendation: 138-05 should decide whether to extend the mechanism (for example optional emitted-file and
warning assertions) or keep one residual Kotlin test covering these checks. This was not fixed here to avoid
expanding scope.

## Known Stubs

None.

## Self-Check: PASSED

Verified: commits `66c3adf1` and `3d321804` exist on master; the 34-file list of `3d321804` matches the
files-created/modified list above; the BEFORE baseline files are present in the phase directory.
