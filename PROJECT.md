# Kettle

## What This Is

Kettle is a Kotlin compiler plugin (with a Scala 2 counterpart planned) that generates TASTY — Scala 3's typed AST
serialization format — from compiled Kotlin (and eventually Scala 2) libraries. This lets Scala 3 projects depend on
Kotlin/Scala 2 JVM libraries with full native language fidelity instead of falling back to lossy plain-Java interop.

## Core Value

A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves and typechecks it
directly from the generated TASTY — extension methods, data classes, and sealed class hierarchies behave as if they were
native Scala 3 constructs, with no Java-interop fallback needed.

## Requirements

### Validated

(None yet — ship to validate)

### Active

- [ ] Kotlin compiler plugin hooks into `kotlinc` compilation and emits a `.tasty` file alongside normal `.class` output
- [ ] Generated TASTY represents regular Kotlin classes/interfaces and inheritance
- [ ] Generated TASTY represents Kotlin data classes as Scala 3 case classes
- [ ] Generated TASTY represents Kotlin sealed classes/interfaces as Scala 3 sealed hierarchies usable in exhaustive
  pattern matching
- [ ] Generated TASTY represents Kotlin extension functions as Scala 3 extension methods
- [ ] Generated TASTY represents Kotlin objects/companion objects as Scala objects
- [ ] Generated TASTY represents generics with correct variance (in/out)
- [ ] Generated TASTY represents Kotlin enum classes as Scala 3 enums
- [ ] Generated TASTY represents top-level Kotlin functions and properties
- [ ] A real Scala 3 project can add a Kotlin library built with Kettle as a dependency and `scalac` resolves/typechecks
  it via generated TASTY (end-to-end acceptance test)
- [ ] Comprehensive automated test suite covering each supported Kotlin feature (explicit user priority — extensive test
  coverage per feature, not just happy-path)
- [ ] Validation suite runs Kettle against real-world Kotlin libraries (e.g. Arrow) rather than synthetic examples only,
  to catch fidelity gaps in extension functions, sealed hierarchies, and generics under real usage

### Out of Scope

- Scala 2 → TASTY generation (`.class` + Scala 2 pickled metadata reader, no compiler plugin) — deferred until the
  Kotlin generation path is proven; sequencing choice, not a rejection
- Full coverage of every Kotlin language feature in v1 (e.g. coroutines/suspend functions, inline/reified generics,
  delegated properties) — "everything that's possible" is the long-term goal, but v1 scope is the feature set above;
  broader coverage expands iteratively

## Context

- Repository: `kettle` (github.com/halotukozak/kettle)
- A prior iteration of this same idea existed in this repo with extensive planning history (phases through v1.0–v4.0,
  including a working `TastyEmitter`, wrapper type-alias fallback, extension-generation, detection-registry, and
  coverage-validation phases). That planning history — and the code it described — was intentionally wiped by the user
  (`git commit -m "reset all"`) to start fresh. It remains recoverable from git history if ever needed, but is not being
  reused; this project starts clean.
- Two distinct generation paths by design:
    - **Kotlin → TASTY**: implemented as a Kotlin compiler plugin with full compiler/IR access during compilation
      (richer type fidelity than post-hoc bytecode reading)
    - **Scala 2 → TASTY** (future): implemented as a post-hoc reader working only from `.class` files and Scala 2's
      pickled metadata — no compiler plugin involved
- Real-world validation target: [Arrow](https://arrow-kt.io) — a Kotlin functional-programming library named explicitly
  as a test subject; it exercises sealed hierarchies, extension functions, and generics heavily, making it a good
  fidelity stress test beyond synthetic unit tests

## Constraints

- **Platform**: JVM only — both Kotlin and Scala compile to JVM bytecode
- **Kotlin generation approach**: Kotlin compiler plugin (full compiler/IR access), not bytecode-only reading — chosen
  for richer type fidelity
- **Scala 2 generation approach (future)**: `.class` file + Scala 2 pickled metadata only, no compiler plugin
- **Testing**: heavy emphasis on automated test coverage, per-feature test suites — explicit user directive ("rob dużo
  testów" — do lots of tests)
- **Sequencing**: Kotlin → TASTY ships before Scala 2 → TASTY

## Key Decisions

| Decision                                                                   | Rationale                                                                                                               | Outcome   |
|----------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|-----------|
| Kotlin path ships before Scala 2 path                                      | Kotlin compiler plugin has full compiler access, likely faster to reach high fidelity and prove the TASTY emission core | — Pending |
| Kotlin generation via compiler plugin, not bytecode-only                   | Full compiler/IR access enables broader feature fidelity (generics, sealed hierarchies, extension functions)            | — Pending |
| Scala 2 generation via `.class` + metadata only, no compiler plugin        | User's explicit architectural choice                                                                                    | — Pending |
| Previous planning history discarded, fresh start                           | User chose to reset rather than carry forward prior artifacts                                                           | — Pending |
| Success measured by real Scala 3 project compiling against generated TASTY | Concrete, falsifiable acceptance test rather than unit-test-only validation                                             | — Pending |

---
*Last updated: 2026-08-01 after initialization*
