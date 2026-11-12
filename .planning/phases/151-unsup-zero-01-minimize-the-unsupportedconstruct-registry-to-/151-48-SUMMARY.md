---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 48
subsystem: mapper
tags: [value-class, type-parameter, name-mangling, unsupported-construct]
requires: [151-03, 151-26]
provides:
  - a function taking or returning a `@JvmInline` value class AND returning a bare type parameter (`fun <T> f(m: Meters): T`) derives and runs; a type parameter bounded by a table-stakes value class (`fun <T : Meters> g(m: T): T`) derives and runs
affects: [151-31]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-48-*/
completed: 2026-11-12
---

# Phase 151 Plan 48: Value class plus bare type-parameter return Summary

Mapper-only lift; no emitter change. SPIKE-B 1.5 classed the shape (b): the host descriptor is always
`(D)Ljava/lang/Object;` and the callee returns a boxed Object, so the existing mangled-host forwarder plus the generic
result cast is already correct.

## What changed

- `FunctionMapping.refuseCompoundingShapes`: removed the `valueClassInSignature && returnType.isTypeParameterRef`
  refusal. The value-class parameter erases to its underlying type and resolves to the mangled host through the existing
  `valueClassMangledHost` path; the type-parameter return is mapped as the plain `T` it is.
- `FunctionMapping.withValueClassBoundedTypeParamsErased` (new, applied at the start of `toScala3`): a type parameter
  whose single non-null bound is a table-stakes value class can only stand for that class, and kotlinc compiles every
  direct occurrence like the value class itself (host `boundT-<hash>` with descriptor `(D)D`). Such a parameter is
  replaced by its bound and dropped, so the ordinary value-class erasure applies. It is skipped when the parameter also
  occurs nullable, nested in a type argument, in a context parameter or in another parameter's bound; those shapes keep
  their previous mapping.
- `unsup151-26-control-value-class-default-bare-type-param` flipped by `git mv` to
  `unsup151-48-value-class-default-bare-type-param` (positive run shape, `expected.warnings` and the refusing consumer
  removed).

## Measurements (local, offline, force36, pinned compiler of the worktree build)

Fixtures `PluginDeriveFixtureFactoryTest` with all other fixture folders parked outside the worktree (restored before
the commit): 4 tests, 0 failures (log `scratchpad/p151-48-fix.log`).

| Shape | Scala view | Observed | Final class |
|---|---|---|---|
| `bareT<String>(1.5)` | `def bareT[T](m: Double): T` | `1.5` | (b) lifted |
| `bareTInt<Int>(2.0)` | same | `2` | (b) lifted |
| `bareTMeters<Meters>(3.0)` returns `Meters(6.0)` | same, `T = Meters` (the boxed class) | `.value` = `6.0`, no ClassCastException | (b) lifted |
| `boundT(4.0)` for `fun <T : Meters> boundT(m: T): T` | `def boundT(m: Double): Double` (T dropped, Meters erased like every direct position) | `4.0` | (b) lifted |
| `asT<Double>(3.0)` and `asT<Double>(3.0, 2)` with a default parameter | reduced-arity overload through plan 26's `$default` bridge | `3.0` and `6.0` | (b) lifted |

T=Meters is sound because the host always returns the box and the Scala `Meters` is the boxed class, so the generic
cast matches. The bounded case is not callable as `boundT[Meters](...)`: its Scala type is the erased `Double`
signature, the same view every other direct value-class position has.

## RED evidence

Mapper RED (before any production change), `:kettle-mapper:test --tests '*ValueClassMappingTest*'`: 56 tests, 3 failed:
the bare type-parameter return and the default-plus-bare cases at `diagnostics.shouldBeEmpty()` (the refusal text
"takes or returns a @JvmInline value class AND returns a type parameter"), and the bounded case at the erased
parameter assertion (found `T`, expected `scala.Double`) (log `scratchpad/p151-48-red.log`). Fixture RED was not run
separately; RED and GREEN ship in one commit per the run instruction.

## Parity (kettle-mapper, base worktree at 14127b4e vs working tree, Phase 143 test-counts tool)

| | tests | failures |
|---|---|---|
| before | 504 | 0 |
| after | 506 | 0 |

Differences: two renamed-and-flipped cases (`stays refused` to `maps` for the bare return and for default-plus-bare)
and two added cases (value-class-bounded type parameter; type-parameter return without a value class keeps its plain
host name). Nothing else differs.

## VALUE_CLASS reference audit

No enum entry is deleted. `git grep -nw VALUE_CLASS -- '*/src/main/*'` after the change: `ClassDefMapping.kt:201`,
`CompanionSynthesis.kt:286`, `FunctionMapping.kt:329` (suspend plus value class plus default) and `:402`
(value-class vararg), `Scala3TypeMapping.kt:239`, and the declaration in `UnsupportedFeature.kt:70`.

## Deviations from Plan

1. **Bounded case lifted in the mapper by substitution, no unbox/box forwarder.** The plan expected an unbox/box
   forwarder; since every direct value-class position already erases to the underlying type in the Scala view, dropping
   the bounded parameter and erasing it as the bound reuses that machinery with no emitter change.
2. **RED and GREEN in one commit** (run instruction).
3. Jar-mode twins set `emitChecks=no-runtime-backing-skips` only (that mode does not expose Kettle warnings, as in plan 26).

## Real libraries

CI-PENDING: no census library is measured with this shape; the lift is evidenced by fixtures only. Pinned-compiler
confirmation of the descriptors is the full `PluginDeriveFixtureFactoryTest` run in CI (GitHub Actions is blocked by
billing, so CI-PENDING).

## Still fails after this lands

- Suspend value-class function with a default parameter (still refused; (b), needs its own lift plan).
- Value-class vararg (plan 28), value-class bridges (29), generic value class (30), non-public value-class constructor (31).
- A value-class-bounded type parameter that also occurs nullable or nested (for example `List<T>`) keeps its previous
  mapping; no census library uses it.

## Self-Check: PASSED
