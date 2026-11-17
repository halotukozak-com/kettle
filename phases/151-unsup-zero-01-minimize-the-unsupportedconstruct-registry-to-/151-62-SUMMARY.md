---
phase: 151
plan: 62
subsystem: value-class
tags: [value-class, generic, direct-position]
requires: [151-48, 151-61]
provides: generic value classes derive in direct parameter, return, receiver and read-only property positions
requirements: [UNSUP-ZERO-01]
completed: 2026-11-16
---

# Phase 151 Plan 62: generic value class in direct position Summary (written 2026-11-17, reconciliation from PR #101)

Written after the fact from PR #101 (merged 2026-11-16 10:56 UTC, merge commit fff46e536), its commits and its body; not an executor report. PR #101 carried plans 62 and 63 together; 151-63-SUMMARY.md covers the second half.

## What shipped

- Generic `@JvmInline` value classes (`Box<T>`, `Box<Box<String>>`, bounded `Box<T : CharSequence>`) derive in direct parameter, return, receiver and read-only property positions of non-suspend, non-abstract functions without defaulted or vararg parameters. The Scala view keeps `Box[...]`; the runtime backing unboxes and boxes around the real mangled method, resolved by mangled name and erased shape.
- Commits (red/green pairs): `1263bed24` test pins, `9e49828b1` feature; follow-ups `46fa06522` (resolve bridge hosts by underlying type and bound), `d4d863b41` (`QueryResult.Unit` now derives), `a3ba31f06` docs, `e0818b850` known-gaps budget lowered to the real pin count, `cea9ee1f4` INNER_CLASS and VALUE_CLASS_MEMBER_BRIDGE reasons aligned, `5dd369aca` mapper predicate refactor.
- Changed: `Scala3TypeMapping.kt`, `FunctionMapping.kt`, `DirectBoxBridgeRuntimeBacking.kt`, `RuntimeBackingSpecBuilders.kt`, `ModuleFacadeRuntimeBacking.kt`; docs `docs/guide/unsupported-constructs.md` and `docs/guide/feature-parity.md`.

## Evidence

- New `GenericValueClassBridgeTest` (9 tests), mapper tests in `ValueClassMappingTest`, plugin-derive fixtures `unsup151-62-*` (parameter, return, receiver, property, each with a `-jar` twin, plus the control `unsup151-62-control-generic-vc-ctor-param`).
- PR body: locally `kettle-mapper` 563 tests, `kettle-model` 260 tests, targeted emitter suites and a 58-fixture subset of the plugin fixtures passed, `ktlintCheck` passed.
- PR #101 check rollup (Scala 3.9.0 legs): build, lint, test-plugin, test-rest, test-gradle-plugin, showcase, collect-reports and the plugin-on-Kotlin 1.9 to 2.4 jobs all SUCCESS. Scala 3.3.9 and 3.10.1 results are not in that rollup and were not checked here.

## Deviations from the plan

- The backing change landed in `DirectBoxBridgeRuntimeBacking.kt`, not in the `ValueClassErasureBridgeRuntimeBacking.kt` / `ValueClassMemberBridgeRuntimeBacking.kt` the plan listed.
- The PR is stacked on #98 and bundles plan 63; one PR for both plans.

## Still refused for generic value classes

Constructor parameters, supertypes, `var`/abstract/overriding properties, suspend or abstract functions, defaulted or vararg parameters, nullable return/receiver/property, context parameters, value-class-owned members, `@JvmField` properties (PR #101 body).

## Requirement bookkeeping

UNSUP-ZERO-01 is not completed by this plan; only plan 39 may complete it.
