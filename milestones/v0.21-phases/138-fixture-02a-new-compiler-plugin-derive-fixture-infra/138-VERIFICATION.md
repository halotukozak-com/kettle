---
phase: 138-fixture-02a-new-compiler-plugin-derive-fixture-infra
verified: 2026-11-10T00:00:00Z
status: passed
score: 4/4 roadmap success criteria verified; plus commit footprint, migration integrity, negative control, disclosed-gap accuracy and bookkeeping
---

# Phase 138: FIXTURE-02a New Compiler-Plugin-Derive Fixture Infrastructure Verification Report

**Phase Goal:** A new `ConsumerFixture`-family folder mechanism exists and is proven for Cluster 1's shape (deriving a literal inline Kotlin source through the real compiler-plugin pipeline), with the same `setup.properties` + real-source + `expected.check` contract, before the bulk migration wave (Phase 139) commits to the design.
**Requirements:** FIXTURE-02a
**Verified:** 2026-11-10 (independent verifier; fresh Gradle runs in own detached worktree at master `b95c9d77`)
**Status:** passed (no blocker; decision items below)
**Re-verification:** No, initial verification

## Goal Achievement

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | All 18 cited commits resolve and touch only `kettle-compiler-plugin/src/test/` or `.planning/` | VERIFIED | `git show --name-only` on all 18 SHAs (66c3adf1, 3d321804, aa62d940, db37d83b, 4d561b99, 6953c0d6, 132b2a86, e2863208, ed1b9737, e86bcddb, fba35847, a2046e3d, b5456afe, 0e2f8d41, 3136de1f, c4cd5080, 84158dbe, b95c9d77) resolves; the filter `grep -v -E '^(kettle-compiler-plugin/src/test/\|\.planning/)'` printed nothing for any of them. No `*/src/main/*`, no `*.gradle.kts`. (`7b19fd04..HEAD` does show one `*.gradle.kts` touch, `a868e93f test(143-03)` on `kettle-metadata-frontend/build.gradle.kts`; it is a Phase 143 commit, not one of the 18, and outside the two gated modules.) |
| 2 | SC1: new fixture family (`pluginDeriveFixtures`) designed and implemented with the `setup.properties`/`expected.check` contract, both modes | VERIFIED | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt` (448 lines): `PluginDeriveMode { IR_PLUGIN, DERIVED_JAR }`, `PluginDeriveExpect { SUCCESS, COMPILE_ERROR, CRASH, RUNTIME_ERROR }`, `setup.properties` parsing with fail-fast `error(...)` on missing/unknown keys, real `DerivedJarAssembler.assemble` call for derived-jar mode, `.kt` + `.scala` sources read from the folder (not inline strings), `PluginDeriveFixtureFactoryTest.kt` (41 lines) as the `@TestFactory`. 50 entries under `src/test/resources/pluginDeriveFixtures/` = README + 49 folders. |
| 3 | SC2: mechanism proven on a pilot batch of real Cluster 1 sites | VERIFIED | Fresh run, see XML table: `PluginDeriveFixtureFactoryTest` 49 dynamic cases, 0 failures. Modes by `setup.properties` count: `expect=success` 43, `compile-error` 5, `runtime-error` 1, `crash` 0; one `new-plugin-derive(derived-jar-mode)` fixture (`jvmstatic-derived-jar`); `arrowCore=true` on 5 `arrow-either-*`. |
| 4 | SC3: pilot originals deleted only once folder fixtures are green, with a real count | VERIFIED | `@Test` counts, base `7b19fd04` vs HEAD: ActualDeclarationKind 7 -> 1, DataClassUnapply 6 -> 4, JvmStatic 3 -> 1, ConstructorDefault 9 -> 1, ArrowEither 7 -> 3, ValueClass 21 -> 1 = 42 removed (6+2+2+8+4+20), which equals the 42 Kind-A lines in `138-GATE-EVIDENCE.md`. Each remaining Kotlin test is a named exclusion (parity test, 4 compile-success-only unapply tests, ASM `INVOKESTATIC` test, `DefaultConstructorMarker` test, ArrowEither discovery + 2 runtime-conditional tests, Arrow baseline-count test). 48 migrated folders + 1 runtime-error folder, all green in my run. |
| 5 | SC4: before/after re-run of every touched module with identical counts apart from migration | VERIFIED (spot-checked, whole 683-case module not re-run by instruction) | `138-BEFORE-plugin.cases` 666 lines / 149 FAIL; `138-AFTER-plugin.cases` 683 lines / 146 FAIL; `comm -13` of the two FAIL sets is empty (AFTER failures are a subset of BEFORE). 666 - 42 + 59 = 683 and 149 - 3 = 146 reconcile. None of the six migrated Kotlin classes has any FAIL line in AFTER. In my own run no test failed at all, so the FAIL set of my run (empty) is trivially a subset of the 146 baseline. Testkit: the phase changed zero `kettle-testkit` files (`git diff` footprint confined to `kettle-compiler-plugin/src/test` + `.planning`), gated anyway with an empty BEFORE/AFTER diff per the evidence. |
| 6 | Migration integrity: expectations not silently weakened beyond what is disclosed | VERIFIED | Compared 5 fixtures to the original at `7b19fd04`: `valueclass-nullable-roundtrip` (original asserted no kettle warnings, zero runtime-backing skips, `-Werror` compile, result `Meters(v=7.0)\|null`; fixture has `emitChecks=no-kettle-warnings,no-runtime-backing-skips`, `-Werror` default, `expected.check` identical); `ctordefault-secondary-ctor-refused` (original: exactly one warning, names `Labeled`, located in `Labeled.kt`, carries `[default argument; tracked as FIDELITY-01]`, zero skips, primary ctor runs to `x:2`; fixture has `expected.warnings` with those three paragraphs, `emitChecks=no-runtime-backing-skips`, `x:2`); `actual-fun` (zero warnings, zero skips, `jvm`); `valueclass-string-underlying-greet` (`hi bob`, checks present); `unapply-wrong-arity` (compile-error, blank `scalaOptions`, message `Wrong number of argument patterns for kettle.sample.Point; expected: (Int, Int)`). All faithful. The disclosed deviations are real: 11 folders carry no emit key at all (5 arrow-either, `unapply-wrong-*`, `valueclass-name-absent-ok/-bad`, `valueclass-refused-sibling-unaffected`, plus the new `runtime-error-consumer-throws`) = 10 migrated + 1 new, matching "10 of 48". 4 more fixtures (`valueclass-interface-impl`, `-generic-position`, `-nullable-representable`, `-nonprim-nonemptylist`) use `noWarningsMentioning` instead of `emitChecks`, which is a scoped weaker-than-global check; this is within the disclosed "38 fixtures carry emit checks" (the 38 include the `noWarningsMentioning` and `runtimeBackingSkipScope` users). |
| 7 | Negative control: breaking an expectation makes the fixture FAIL | VERIFIED | In own worktree, `actual-fun/expected.check` changed `jvm` -> `jvmBROKEN`, `:kettle-compiler-plugin:test --rerun --tests '*PluginDeriveFixtureFactoryTest'`: tests=49, failures=1, the failing case is `actual-fun`, message `IllegalStateException: actual output did not match expected.check. expected: jvmBROKEN actual: jvm`. Edit reverted (`git checkout`), worktree removed. The emit-check side has its own negative controls in `PluginDeriveEmitChecksTest` (10 PASS, including "fails a warning-emitting fixture under no-kettle-warnings"). |
| 8 | Disclosed gaps are real and complete | VERIFIED | (a) Plain-JVM control half uncovered: a fixture folder runs exactly one derivation (`PluginDeriveFixture.kt` derives once per folder); `ActualDeclarationKindAcceptanceTest` keeps only the tasty-parity test, so the control compile with `actual` stripped is not reproduced. (b) `EmitObservation.kettleWarnings`/`files` are `null` in derived-jar mode (`Derivation(derived.jar, EmitObservation(null, skips, null))`, `PluginDeriveFixture.kt:303`), documented as "a `null` channel ... fails loudly instead of passing vacuously"; `PluginDeriveEmitChecksTest` "a check that needs an unobservable channel fails loudly" passes. (c) `expect=crash`: zero `setup.properties` use it, the branch exists (`PluginDeriveFixture.kt:387-400`) and is unproven, as stated. (d) 11 folders without emit keys (see row 6). |
| 9 | Bookkeeping matches reality | VERIFIED | REQUIREMENTS: `[x] FIXTURE-02a` (line 266), `[ ] FIXTURE-02b`, `[ ] FIXTURE-03`; traceability FIXTURE-02a `Complete`, 02b/03 `Pending`. ROADMAP: Phase 138 `[x]` (line 576), `**Plans**: 6/6 plans complete`, 138-01..138-06 all `[x]`, 138-06 listed with `b5456afe`, `0e2f8d41`, `3136de1f`; Phase 139 still `[ ]`. STATE.md: 5617 lines, frontmatter present (`gsd_state_version`, `milestone: v0.21`), Current Position rewritten for Phase 138, "v0.21 is NOT closed: Phases 136 (partial) and 139-146 remain". |

## JUnit XML (fresh run, own worktree, `--rerun`, master `b95c9d77`)

Command: `./gradlew :kettle-compiler-plugin:test --rerun` with the eight `--tests` filters. BUILD SUCCESSFUL in 2m 15s.

| Class | tests | skipped | failures | errors | Expected | Match |
|-------|-------|---------|----------|--------|----------|-------|
| `fixture.PluginDeriveFixtureFactoryTest` | 49 | 0 | 0 | 0 | 49 | yes |
| `fixture.PluginDeriveEmitChecksTest` | 10 | 0 | 0 | 0 | 10 | yes |
| `ActualDeclarationKindAcceptanceTest` | 1 | 0 | 0 | 0 | 1 | yes |
| `DataClassUnapplyAcceptanceTest` | 4 | 0 | 0 | 0 | 4 | yes |
| `JvmStaticObjectMemberAcceptanceTest` | 1 | 0 | 0 | 0 | 1 | yes |
| `ConstructorDefaultAcceptanceTest` | 1 | 0 | 0 | 0 | 1 | yes |
| `ArrowEitherAcceptanceTest` | 3 | 0 | 0 | 0 | 3 | yes |
| `ValueClassAcceptanceTest` | 1 | 0 | 0 | 0 | 1 | yes |

ArrowEitherAcceptanceTest: `what kettle emitted for arrow Either()` PASS; `a curated Either member is reachable, or its gap is diagnosed` PASS; `a match missing the Left case is genuinely diagnosed` PASS (the latter two are the runtime-conditional tests; both pass on this machine).

## ROADMAP Success Criteria

| SC | Verdict | Evidence |
|----|---------|----------|
| SC1 New fixture family designed and implemented | PASS | Rows 2 |
| SC2 Proven on a pilot batch | PASS | Row 3 (49 green cases, both modes, compile-error, runtime-error) |
| SC3 Originals deleted only after folders green, real count | PASS | Row 4 (42 removed = 42 listed; 49 green) |
| SC4 Before/after re-run, identical aside from migration | PASS (single Scala 3.9.0 leg, per the ROADMAP correction note; not an all-green build) | Row 5 |

## Anti-Patterns / Findings

- No blocker. No TBD/FIXME/XXX introduced in the phase's test-only footprint (not exhaustively grepped; footprint is test/resources plus planning).
- WARNING (disclosed, accepted): `expect=crash` is implemented but has no committed fixture; the first Phase 139 site that needs it will be its first real exercise.
- WARNING (disclosed): plain-JVM control half of the multiplatform annotation test, `no-kettle-warnings` and `expectClassWithoutTasty` in derived-jar mode are not covered; derived-jar fixtures cannot assert Kettle warnings.
- Discrepancy (cosmetic): the BEFORE baseline was captured at `66c3adf1` from base `7b19fd04`, but `a868e93f` (Phase 143-03, touching `kettle-metadata-frontend` build and tests) sits in `7b19fd04..HEAD`. It affects neither gated module's test set.
- Discrepancy (cosmetic): `138-GATE-EVIDENCE.md` verdict line says "AFTER run at c4cd5080"; commits after it (`84158dbe`, `b95c9d77`) are evidence/docs only, so the measured tree equals the verified tree for tests.
- Note: STATE.md YAML frontmatter has multi-line `milestone_name`/`status` scalars that strict YAML parsers reject; pre-existing (recorded in 134-VERIFICATION), not introduced by this phase.

## Decision Items for the User (not failures)

1. Accept `expect=crash` as implemented-but-unproven until a real scalac internal-assertion site appears in Phase 139's migration list (otherwise a contrived crash fixture would need inventing).
2. The 146 plugin / 10 testkit failures remain the frozen `[E018]` baseline, deferred to the last project phase by earlier user decision; SC4 is a parity gate, not an all-green claim.

## Human Verification Required

None.

## Gaps Summary

No gaps. Goal achieved: the folder-based plugin-derive fixture family exists, runs in both modes, is proven on 49 real fixtures replacing 42 original tests with zero unexplained before/after difference, and the disclosed limitations match the code.

---

_Verified: 2026-11-10_
_Verifier: Claude (gsd-verifier)_
