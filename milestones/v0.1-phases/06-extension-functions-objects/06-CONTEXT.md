# Phase 6: Extension Functions & Objects - Context

**Gathered:** 2026-08-26 **Status:** Ready for planning

<domain>
## Phase Boundary

Kotlin extension functions translate into genuine Scala 3 extension methods — callable via dot-syntax on the receiver
type, correctly tagged with TASTY's `Extension` modifier so `receiver.method()` resolves the way it would for a native
Scala 3 extension, not merely a static helper method. Multiple generated extension methods sharing the same name,
imported together in one Scala 3 file, must not produce spurious ambiguity errors. This is the mechanism Arrow uses to
deliver almost its entire public API surface (`.map`, `.flatMap`, `.fold`, `.left()`, `.right()`, etc.), making it
directly load-bearing for Phase 8's real-world validation.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This phase has no user-facing/visual decisions — it's backend compiler-plugin plumbing with concrete, technical success
criteria (same category as Phases 1-5, all of which used Claude's Discretion). All implementation choices are at
Claude's discretion, guided by:

- Research findings in `.planning/research/FEATURES.md`: both Kotlin extension functions and Scala 3 extension methods
  compile to a static-ish method with the receiver as an implicit first parameter — "the JVM shapes are structurally
  close... this is a tagging/reshaping problem, not a semantic-gap problem." The gap is entirely about getting the
  TASTY tree tagged with the `Extension` modifier/flag (and, per Scala 3's convention, typically grouped under an
  `extension (x: T)` clause) so dot-syntax resolves — not about inventing new runtime behavior
- Arrow-specific stress test noted in FEATURES.md: Arrow's method surface (`.map`, `.flatMap`, `.fold`) is delivered
  almost entirely via extension functions rather than instance methods, and construction helpers (`.left()`, `.right()`,
  companion-style `of`) mix extension-function and companion-object patterns — this phase's fidelity directly determines
  whether Phase 8's Arrow validation can succeed
- SEALED-01/02/03 (Phase 5) reused Kotlin's own IR-level facts (`IrClass.sealedSubclasses`) rather than reinventing
  discovery logic wherever possible — the same "trust the Kotlin compiler's own model, translate/tag rather than
  reconstruct" approach should be the default instinct here too, given how structurally close the two languages'
  extension-function encodings already are per the research above
- EXT-02's ambiguity-avoidance requirement (multiple same-named extension methods importable together without spurious
  ambiguity) is a Scala 3 overload-resolution/import concern, not an emission-shape concern — likely resolved by
  correct receiver-type-based signature distinction in the emitted TASTY rather than any special-casing at import time

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

- Phase 3's IR extractor, intermediate model (`kettle-model`), semantic mapper (`kettle-mapper`), and pickler
  (`kettle-tasty-emitter`) — this phase adds extension-function-specific extraction/mapping/pickling rules on top
- `.planning/research/ARCHITECTURE.md`'s existing `ExtensionFunctionRule` placeholder already named in the planned
  `kettle-mapper/rules/` package structure — this phase is the first to actually implement it
- `kettle-testkit` (`ScalaOracle`, `TastyInspector`, `KettleEmittedClasspath`) — reuse for acceptance tests, same
  pattern as every prior phase; the "three rungs of evidence" pattern (typecheck-only → reflection-execution →
  real-scalac-compile-and-execute) and "measure real-compiler ground truth before implementing byte-level pickling
  logic" precedent (established Phase 2, continued through Phases 3-5) both apply directly here — the exact TASTY
  `Extension` flag/clause shape should be measured from a real scalac compile of a hand-written `extension` before any
  pickler code is written, not inferred from memory

### Established Patterns

- Ground-truth empirical measurement before implementing byte-level pickling logic
- TDD discipline throughout
- Six-module split with strict dependency direction
- Kotlin's receiver-as-first-JVM-arg convention already established as directly analogous to Scala 3's extension-method
  convention (FEATURES.md) — expect the extractor/mapper work here to be lighter than Phase 5's sealed-hierarchy
  discovery work, since there is no whole-module analysis dependency (each extension function's receiver type is known
  locally, unlike sealed subclass discovery)

### Integration Points

- Extension-function extraction feeds into the same TASTY emission pipeline Phases 3-5 built
- `Extension` TASTY flag/modifier plus whatever grouping-clause shape a real scalac compile measures as canonical;
  EXT-02's ambiguity-avoidance requirement should be proven with a real multi-extension-method-same-name acceptance
  test compiled and imported together in one Scala 3 consumer file, not just unit-tested at the pickler level

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's already captured in PROJECT.md, REQUIREMENTS.md (EXT-01, EXT-02), and the
research documents (`FEATURES.md`, `ARCHITECTURE.md`).

</specifics>

<deferred>
## Deferred Ideas

- Method-body IR translation (Phase 7) — this phase only needs the extension function's *signature* correctly tagged
  and callable via dot-syntax; translating the actual method body logic faithfully is explicitly Phase 7's BODY-01/
  BODY-02 concern, not this phase's
- Arrow real-world validation of the extension-function surface at scale (Phase 8) — this phase proves the mechanism
  works with hand-built/synthetic fixtures; Phase 8 stress-tests it against Arrow's actual extension-heavy API

</deferred>
