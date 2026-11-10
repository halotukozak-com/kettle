---
phase: 138-fixture-02a-new-compiler-plugin-derive-fixture-infra
plan: 06
subsystem: testing
tags: [fixtures, compiler-plugin, gap-closure]
requires: [138-04]
provides:
  - opt-in emit-time checks for pluginDeriveFixtures (setup.properties keys + expected.warnings)
  - the 38 migrated fixtures whose originals asserted on the derivation step have those assertions back
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/README.md
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveEmitChecksTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/ctordefault-secondary-ctor-refused/expected.warnings
completed: 2026-11-10
---

# Phase 138 Plan 06: Emit-time checks for plugin-derive fixtures Summary

Opt-in per-fixture emit checks (`emitChecks`, `runtimeBackingSkipScope`, `noWarningsMentioning`,
`expectClassWithoutTasty`, `expected.warnings`) restore the derivation-step assertions that the migration in
plans 01-04 had dropped, backfilled onto 38 of the 48 fixtures exactly as their pre-migration originals had them.

## Keys chosen

| Key | Meaning |
| --- | --- |
| `emitChecks=no-kettle-warnings` | Kettle emitted no diagnostics (IR-plugin and arrowCore only; derived-jar mode does not expose them and fails loudly) |
| `emitChecks=no-runtime-backing-skips` | attribution pass skipped no runtime-backing entry |
| `runtimeBackingSkipScope=<text>` | restricts the skips check to entries containing the text |
| `noWarningsMentioning=a,b` | no Kettle warning may contain any listed text |
| `expectClassWithoutTasty=fqn,...` | `.class` emitted, `.tasty` absent (IR-plugin and arrowCore only) |
| `expected.warnings` (file) | blank-line separated paragraphs; each line a substring of exactly one distinct warning; count equals paragraph count; incompatible with `no-kettle-warnings` |

Unknown setup.properties keys, unknown `emitChecks` tokens, a scope without its check, and an unobservable
channel all fail fast (never a vacuous pass).

## Backfill (38 fixtures; 10 untouched because their originals had no emit-time assertions)

- `no-kettle-warnings` + `no-runtime-backing-skips`: 11 valueclass, 11 ctordefault (all but the refused one), 6 actual-* (annotation-class additionally `expectClassWithoutTasty=kettle.kmpkinds.MyAnno`) = 28
- `no-kettle-warnings` only: 3 valueclass (any-typed-position, duration-comparator, construct-companion-apply)
- `noWarningsMentioning`: 4 valueclass (generic-position: inList,unrelated; nullable-representable: boxNullable; nonprim-nonemptylist: namesFirst; interface-impl: bumpOrdinal)
- `ctordefault-secondary-ctor-refused`: `expected.warnings` (Labeled / Labeled.kt / `[default argument; tracked as FIDELITY-01]`, exactly one warning) + `no-runtime-backing-skips`
- `jvmstatic-ir-plugin`, `jvmstatic-derived-jar`: `no-runtime-backing-skips` scoped to `kettle/jvmstatic/Registry` (the original's filter)
- Untouched: 5 arrow-either, 2 unapply-wrong-*, valueclass-name-absent-ok/-bad, valueclass-refused-sibling-unaffected

Every fixture passes with its restored checks; no product behaviour change was exposed.

## Still uncovered

- The plain-JVM control half of the multiplatform annotation-class test (warnings on a second, `actual`-stripped
  compile of the same source): a fixture folder has exactly one derivation, so a paired control cannot be expressed.
  The class-present/tasty-absent half IS covered.

## Verification (detached worktree, Scala 3.9.0, counts from build/test-results XML)

`:kettle-compiler-plugin:test`: 682 cases = 536 PASS / 146 FAIL. Against HEAD a2046e3d (672 = 526 PASS / 146 FAIL):
10 added runner cases (all PASS), 0 outcome changes, failing set identical to the baseline [E018] family. All 48
`PluginDeriveFixtureFactoryTest` cases PASS. Negative control proven: a warning-emitting fixture fails
`no-kettle-warnings` through the real runner.

## Deviations from Plan

None.

## Self-Check: PASSED
