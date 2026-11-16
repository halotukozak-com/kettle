---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 68
requirements: [UNSUP-ZERO-01]
completed: 2026-11-16
---

# 151-68 Summary: clone marker-bearing anonymous classes

UNSUP-ZERO-01 stays unticked; only plan 39 completes it.

## Delivered

- `AnonymousClassCloner` builds `Owner$f$1$ct` for object expressions and crossinline lambdas that still hold reified markers. Constructors take the raw and boxed classes as extra arguments, store them in private fields, and the markers read the fields. Nested and sibling classes are cloned transitively.
- The rewriter swaps `NEW`/`<init>` for the clone; the module facade pass writes the clones next to the facade class.
- An as-cast to `T?` is accepted; a nullable is-check stays refused.
- Measured on real jars: kotest-assertions-core ClassTag variants 20 to 43; jackson-module-kotlin unchanged at 5.
- Merged to `main` with green CI.

## Not covered

Suspend lambdas, singleton lambdas, superclasses generic in a type variable (Jackson `TypeReference<T>`), and functions with a `$default` sibling. Default-valued parameters are plan 69.
