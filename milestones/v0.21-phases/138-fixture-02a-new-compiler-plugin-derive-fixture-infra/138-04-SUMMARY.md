---
phase: 138-fixture-02a-new-compiler-plugin-derive-fixture-infra
plan: 04
status: complete
requirements: [FIXTURE-02a]
tags: [fixtures, compiler-plugin, value-class, scale-proof]
key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/valueclass-* (21 folders)
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
completed: 2026-11-10
---

# 138-04 ValueClassAcceptanceTest migration (scale proof)

## Result

`ValueClassAcceptanceTest` (20 migrated `@Test` methods) became 21 fixture folders. The mechanism was used with
zero infra changes. The class keeps only the Arrow baseline refusal-count check (reads a baseline `.md`, no
compile); it reports 1 test. All fixtures use `mode=new-plugin-derive`.

Folders (10 + 11): `valueclass-{meters-dual-channel, string-underlying-greet, name-absent-ok, name-absent-bad,
generic-position, refused-sibling-unaffected, nested-direct-position, nested-companion-apply,
nullable-representable, nullable-roundtrip}` and `valueclass-{nonprim-nonemptylist, interface-impl,
nested-interface-intermediate, nested-nullable-generic, nested-interface-nullable-generic, nullable-both-cases,
any-typed-position, any-position-param-return, duration-comparator, ordinal-dispatch,
construct-companion-apply}`. Every `expected.check` came from the observed run output (`PLACEHOLDER` first).
Running total of fixture folders in the phase: 48 (27 + 21).

## Commits

- `e86bcddb` first half: 10 folders plus reduced Kotlin class (41 files).
- `fba35847` remaining: 11 folders plus final Kotlin class (45 files).

The Kotlin file was not dirty in the main tree; work happened in a detached worktree, copied with `diff -r`/`cmp`
verification, committed via a temporary index. Foreign dirty/staged paths were left alone (e.g.
`ValueClassIrProbeTest.kt`, `ValueClassErasureBridgeRuntimeBacking.kt`, `buildSrc/settings.gradle.kts`,
kettle-testkit `ScalaVersion*.kt`).

## Newly proven

- The mechanism scales to the heaviest file: 21 folders, no infra change, all PASS first time the actuals were pasted.
- Shared-helper convention (`assertNestedBoxedRoundTrip`) generalizes a third time: two `@Test` callers became
  two folders with identical Scala body and different `.kt`.
- `expect=compile-error` with blank `scalaOptions=` (name-absent-bad).
- `crash` and `runtime-error` are STILL unproven by any committed fixture (no ValueClass site needs either).

## Verification (detached worktree, Scala 3.9.0, counts from build/test-results XML)

`:kettle-compiler-plugin:test --continue --rerun`: 672 cases = 526 PASS / 146 FAIL.
Against the frozen BEFORE baseline (666 = 517 PASS / 149 FAIL): 42 removed (20 ValueClass, 8 ConstructorDefault,
6 ActualDeclarationKind, 4 ArrowEither, 2 DataClassUnapply, 2 JvmStatic; 39 PASS + 3 baseline `[E018]` FAIL),
48 added (all PASS, all `PluginDeriveFixtureFactoryTest`), 0 outcome changes among the remaining cases.
Arithmetic (cumulative on 138-03's 525/146): 525 - 20 + 21 = 526 PASS; FAIL unchanged at 146; total 671 - 20 + 21 = 672.
`PluginDeriveFixtureFactoryTest` reports 48 dynamic cases.

## Deviations from Plan

**1. [Count] 21 folders from 20 methods.** The name-absent method has two independent compiles (ok/bad).

**2. [Exclusions] Only the one planned exclusion** (Arrow baseline refusal count). No runtime-conditional-branch
methods were found; none newly excluded.

**3. [Disclosed coverage loss] Emit-time asserts no longer run.** 14 of the 20 old tests (12 directly,
2 via the shared helper) asserted `kettleWarnings.isEmpty()` (derive with zero diagnostics) and 11 (9 plus the
2 helper callers) also asserted zero `runtimeBacking.skipped`
(forwarder resolves kotlinc's mangled name rather than being skipped). Fixtures prove the end result (compiles under
-Werror and executes to the right value) but not those two clean-emission contracts. The negative assertions
"X is not named in any warning" (generic-position, nullable-representable, nonprim, interface-impl,
refused-sibling) are likewise covered only indirectly by the consumer compiling and running. The five "not refused" checks (generic-position, nullable-representable, nonprim, interface-impl) were
warning-text filters, not full emptiness asserts.
Largest loss: the value-class derivation "zero diagnostics + zero skips" contract across the whole value-class area.
138-05 should decide on optional emit-time assertions or a residual Kotlin test.

**4. [Behavioural changes, stricter]** `nested-direct-position` and `any-position-param-return` had two
invocations of separate entry points; each folder has one `entryPoint`, so the Scala now exposes `run` combining
both (`6|6`, `9.0|10.5`); both checks still run. `nullable-representable` was typecheck-only; it now also executes
(`boxNullable(null)` -> `null`). `duration-comparator` asserted `(result as Int) > 0`; the Scala consumer now returns
`compareTo(...) > 0` (`true`).

**5. [Finding] name-absent-bad's stated premise is stale.** The old test claimed `kettle.sample.Meters` is
unresolvable ("never reaches TASTY"). The measured diagnostic is `Found: kettle.sample.Meters / Required: Double`
(E007 type mismatch): `Meters` now resolves as a derived class but is not accepted where the erased `Double` is
expected. The old `assertFalse(success)` passed for that different reason. The fixture description and
`expected.check` (`Found:    kettle.sample.Meters`) record the real behaviour.

**6. [Minor]** `.kt` files are named per fixture (e.g. `Meters.kt`) instead of `VC.kt`; Scala objects/packages kept
verbatim; shared `kotlinStdlibJar` and all fixture constants removed with their users; class KDoc reduced.

No auth gates. No stubs.

## 138-05 readiness

Nothing blocks 138-05.

## Self-Check: PASSED

Commits `e86bcddb` and `fba35847` exist; all 21 `valueclass-*` folders and the Kotlin file in the main tree are
byte-identical to the worktree versions that ran green; counts come from the test-results XML of the full-module run.
