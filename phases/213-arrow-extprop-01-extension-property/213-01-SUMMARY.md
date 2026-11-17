---
phase: 213-arrow-extprop-01-extension-property
plan: 01
subsystem: measurement
tags: [arrow, extension-property, scala3, measurement]
requires: []
provides:
  - 213-SHAPES.md: measured shape table (3 Scala versions), emitter target signatures, forwarder shape, decisions for plans 02-05
affects: [213-02, 213-03, 213-04, 213-05]
key-files:
  created:
    - .planning/phases/213-arrow-extprop-01-extension-property/213-SHAPES.md
  modified: []
key-decisions:
  - "Include 8 shapes (generic/non-generic, val/var, nullable, bounded, primitive, class member, interface member); narrow typealias receivers and @JvmName; refuse contextual properties and unrepresentable types"
requirements-completed: []
duration: ~40min
completed: 2026-11-17
---

# Phase 213 Plan 01: Extension property shapes, measured

Every receiver shape in the plan compiles and runs as a Scala 3 `extension` getter (`def value`) and setter (`def value_=`) on Scala 3.3.9, 3.9.0 and 3.10.1, against the original arrow-atomic, arrow-fx-coroutines and arrow-fx-stm jars plus synthetic Kotlin shapes; no shape failed.

## What was measured

- arrow-atomic `value` (generic `var`): `extension [T](self: AtomicReference[T]) def value: T` and `def value_=(x: T): Unit`; `a.value = 2` desugars to `AtomicExt.value_=[Int](a)(2)`; clauses are `[T](self)` for the getter and `[T](self)(x: T)` for the setter; ran on all three versions.
- `errorOrNull` is in arrow-fx-coroutines (`BracketKt`, receiver `ExitCase`), not arrow-core; non-generic `val`, ran on all three.
- arrow-fx-stm `value` is a getter-only member extension of interface `STM`; measured through a synthetic mirror interface (ran on all three); the real jar's `STMFrame` was not instantiated.
- Synthetic shapes: non-generic val/var, nullable receiver, bounded type parameter (`Comparable[? >: T]`), primitive receiver, class member extension, interface member extension: all ran on all three.
- Per-mode data availability read from source: the metadata (`KmProperty`) and IR both carry the receiver, type parameters, setter and facade owner; the missing pieces are model fields (`KPropertyDecl` has no receiver, type parameters or setter name).

Include / narrow / refuse verdicts are the "Decisions for plans 02-05" list in 213-SHAPES.md.

## Deviations from Plan

### Not performed as written (recorded, not worked around)

1. **No Kettle-derived jar was built.** The plan asked to compile against the "real derived" arrow-atomic jar. Today derivation drops extension properties (front end refuses them, IR skips them), so a derived jar has none to compile against; the hand-written Scala target was compiled against the ORIGINAL jar instead. Whether the emitted TASTY is readable from a derived jar is left to plans 03/04. No git worktree or Gradle build was needed, so none was created and none needs removal.
2. **Parameter clauses were read from `-Xprint:typer` and `javap`, not from a raw TASTY dump.**
3. **Synthetic Kotlin shapes were compiled with host `kotlinc` 2.0.21,** not the repo's kctfork route.
4. **First `errorOrNull` probe failed on all three versions** (`ExitCase.Completed.errorOrNull`: `value errorOrNull is not a member of object arrow.fx.coroutines.ExitCase.Completed`, E008) because the name denotes the Java companion statics, not the instance; re-run with `.INSTANCE` passed. The error is kept as evidence in 213-SHAPES.md.

Premise corrections found (important for later plans): `errorOrNull` lives in fx-coroutines (not arrow-core); STM `value` is a getter-only interface member extension; the arrow-atomic receiver is a typealias of `AtomicReference`.

## Self-Check: PASSED

213-SHAPES.md exists and contains the "Decisions for plans" section; no file outside `.planning` was touched (scratch work stayed in the session scratchpad).
