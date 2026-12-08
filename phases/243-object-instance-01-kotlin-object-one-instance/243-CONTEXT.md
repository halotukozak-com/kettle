# Phase 243: Kotlin object, one instance — Context

**Domain boundary:** how a Kotlin `object` (and companion object) is described to Scala, in both delivery modes. Issues #369, #380, #381, #396.

## Decisions (user, 2026-12-08)

- Design B: `X` is the class plus a value resolving to Kotlin's own `X.INSTANCE`. No second instance. The alternative (`X$ extends X`) was measured and rejected: it changed pure-Kotlin behaviour and broke kotlinx.serialization of sealed objects.
- Objects with nested declarations keep the nested types in a module class without a module value; scalac picks the value because one member is flagged `OBJECT`. This was found by experiment; the fixtures on every Scala leg are the guard.
- The work ships before v1.0.0.

## Claude's discretion

Engine-internal shapes (model kinds, emitter structure), as long as there is one instance and pure Kotlin behaves as before.

## Code context

Prototype: branch `spike/object-as-val` (local). Findings, matrix and gaps: `243-RESEARCH.md`.
