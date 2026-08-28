# Milestones

## v1.0 Kotlin-to-Scala 3 TASTY Bridge (Shipped: 2026-08-28)

**Phases completed:** 10 phases, 68 plans
**Timeline:** 2026-04-08 → 2026-08-28
**Scale:** ~45,300 lines of Kotlin/Scala across `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
`kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`; 459 files changed, +117,340/-45 lines
over the milestone's git range; 908 commits.

**Delivered:** A Kotlin compiler plugin that emits real Scala 3 TASTY, letting a Scala 3 project depend on a
Kotlin library — including Arrow — with native fidelity: case-class `apply`/`unapply`/`copy`, exhaustive
sealed-hierarchy `match`, dot-syntax extension methods, `Mirror`-based `derives` typeclass derivation, and
`given`/`using`-clause context parameters, all real-scalac-compiled and real-JVM-executed, not just
typechecked.

**Key accomplishments:**
1. A three-tier verification harness (structural parse, semantic diff, real-scalac round trip) plus a
   zero-compiler-dependency purity guard enforced by a Gradle task, not manual review (Phase 1).
2. A standalone TASTY pickler proven against real `scalac` (3.3.8 and 3.8.4) before any Kotlin IR involvement
   (Phase 2).
3. A real `KotlinCompilerPluginSupportPlugin` (`dev.kettle`) wiring the full extraction → mapping → emission
   pipeline through a real Gradle build (Phase 3).
4. Kotlin data classes and enum classes translated into genuine Scala 3 case classes/enums, executed on a
   real JVM via a real Scala 3 consumer (Phase 4).
5. Multi-file, nested Kotlin sealed hierarchies exhaustiveness-checked correctly in Scala 3 `match` at every
   level, not just the root (Phase 5).
6. Kotlin extension functions (top-level, object-member, class-member) resolving via Scala 3 dot-syntax, with
   cross-file same-name ambiguity resolved via SIP-54 on the 3.8.4 leg (Phase 6).
7. Method bodies correct at runtime via body-less `DEFDEF` + real kotlinc bytecode dispatch — no expression
   translator needed to satisfy the observable success criteria (Phase 7).
8. End-to-end validation against Arrow's real stable surface (`Either`, `Option`, `Ior`, extension functions,
   generics-with-variance) — the project's own stated acceptance bar — plus same-day fixes for three real
   rung-3 runtime gaps (FIDELITY-09/10/11) and the dominant Kotlin-function-type/collection-erasure gap
   (FIDELITY-07, 239 of 241 measured refusals) found while building `examples/arrow-showcase` (Phase 8).
9. Scala 3 and Kotlin compiler versions made configurable Gradle properties instead of hardcoded, with CI
   matrix generation and a hardcode guard (Phase 9).
10. Kotlin context parameters (`context(name: Type)`) translated into a leading Scala 3 `using` clause,
    invocable via `given` or explicit `using`, plus proof that `scala.deriving.Mirror` already works for
    Kettle-emitted types with zero dedicated Kettle-side code (Phase 10).

**Known gaps (deliberately out of v1.0 scope, tracked for a future milestone):** default/named parameters,
operator overloading, nullable-type semantics, delegated properties, `internal` visibility, `@JvmInline value
class`/unsigned primitives, function literals with receiver, functional interfaces/SAM conversion, and the
`Raise` DSL's own context-receiver-shaped surface — see `.planning/milestones/v1.0-REQUIREMENTS.md` and
`.planning/FEATURE-PARITY.md`'s Extended Fidelity table.

---
