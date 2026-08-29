# Kettle Feature Parity

Tracks, per Kotlin language construct, its target Scala 3 shape in Kettle-emitted TASTY and current support status.
Derived from `REQUIREMENTS.md`/`ROADMAP.md`; update this file whenever a phase closes or a requirement's status changes.
Not a duplicate of REQUIREMENTS.md's traceability table — that tracks requirement IDs against phases; this tracks
Kotlin-language-construct-to-Scala-3-shape mappings against real support status, for at-a-glance fidelity review.

**Status legend:**

- ✅ **Complete** — shipped, verified via real scalac compile + real JVM execution (tier-3 evidence)
- 🚧 **Partial** — some fidelity exists but not full parity (see note)
- 📋 **Planned** — has a requirement ID and a phase, not yet implemented
- 🔭 **Deferred (v2+)** — tracked as a future requirement, no phase assigned yet
- ⛔ **Out of scope** — explicitly excluded, see reason

---

## Core Shapes

| Kotlin construct                       | Target Scala 3 shape                                                    | Status      | Requirement     | Phase |
|----------------------------------------|-------------------------------------------------------------------------|-------------|-----------------|-------|
| `class`/`interface` + inheritance      | Scala 3 `class`/`trait` + inheritance                                   | ✅ Complete | TYPE-02         | 3     |
| Generics with `in`/`out` variance      | Scala 3 `-`/`+` declaration-site variance                               | ✅ Complete | TYPE-03         | 3     |
| Top-level functions/properties         | Scala 3 top-level defs (no exposed wrapper class)                       | ✅ Complete | TYPE-04         | 3     |
| `object` / companion `object`          | Scala 3 `object` with correct companion linkage                         | ✅ Complete | TYPE-05         | 3     |
| `data class`                           | Scala 3 case class (`copy`/`equals`/`hashCode`/`unapply`)               | ✅ Complete | DATA-01         | 4     |
| `enum class`                           | Scala 3 `enum` (`scala.reflect.Enum`, `values`/`valueOf`/`fromOrdinal`) | ✅ Complete | DATA-02         | 4     |
| `sealed class`/`sealed interface`      | Scala 3 `sealed trait` + case-class hierarchy                           | ✅ Complete | SEALED-01/02/03 | 5     |
| Extension functions (`fun T.foo()`)    | Scala 3 extension methods (`EXTENSION` tag, dot-syntax)                 | ✅ Complete | EXT-01/02       | 6     |
| Method bodies (`if`/call control flow) | Correct typecheck + runtime result (body-less `DEFDEF` — see note)      | ✅ Complete | BODY-01         | 7     |
| `when`-over-sealed-hierarchy           | Genuine Scala 3 `match` with working exhaustiveness                     | ✅ Complete | BODY-02         | 7     |

**Note on BODY-01:** Kettle emits a body-less `DEFDEF` for ordinary methods — TASTY drives the caller's typechecking,
but real execution dispatches to kotlinc's own already-correct `.class` bytecode at runtime. This satisfies the
observable success criteria without an expression/statement IR-to-TASTY translator. See
`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`'s `Scala3DefDef` KDoc and
`.planning/phases/07-method-body-ir-translation/07-RESEARCH.md`.

---

## Real-World Validation

| Target                                                                                                               | Status                                                                              | Requirement                      | Phase |
|----------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------|----------------------------------|-------|
| Real Scala 3 project depends on a Kettle-built Kotlin library, `scalac` resolves via TASTY, no Java-interop fallback | 🚧 In Progress (08-10 landing this wave)                                            | ARROW-01                         | 8     |
| Arrow's stable core surface (`Either`, `Option`, `Ior`, extension functions, generics-with-variance)                 | 🚧 In Progress (08-08/08-09 landing this wave; prerequisites 08-04..08-07 complete) | ARROW-02                         | 8     |
| Per-feature automated test suite, not just happy-path                                                                | 🚧 In Progress                                                                      | ARROW-03                         | 8     |
| Module/companion facade classes execute correctly at runtime (`MODULE$` backing)                                     | ✅ Complete (08-05)                                                                 | — (carried forward from Phase 7) | 8     |
| Unsupported-construct handling (skip-with-warning registry)                                                          | ✅ Complete (08-04)                                                                 | —                                | 8     |
| Applied generics + method-level type parameters (unblocks every Arrow signature)                                     | ✅ Complete (08-06)                                                                 | —                                | 8     |
| Nested case classes as companion-object members (`Either.Left`/`Right`, `Ior.Left`/`Right`/`Both`)                   | ✅ Complete (08-07)                                                                 | —                                | 8     |

---

## Build/Toolchain

| Target                                                               | Status     | Requirement       | Phase |
|----------------------------------------------------------------------|------------|-------------------|-------|
| Configurable Scala 3 test-matrix version (vs. hardcoded 3.3.8/3.8.4) | 📋 Planned | Phase 9 (TBD IDs) | 9     |
| Configurable Kotlin compiler version (vs. hardcoded pin)             | 📋 Planned | Phase 9 (TBD IDs) | 9     |
| EXT-02's SIP-54 gap revisited once versions are configurable         | 📋 Planned | Phase 9 (TBD IDs) | 9     |

---

## Extended Fidelity (v1.x, v2+)

| Kotlin construct                                      | Target Scala 3 shape                                   | Status            | Requirement |
|-------------------------------------------------------|--------------------------------------------------------|-------------------|-------------|
| Default/named parameters                              | Scala 3 default/named parameters                       | 🚧 Partial — named args ✅ complete (`NamedArgumentAcceptanceTest`); default VALUES 🚧 trailing-suffix parameters only (`DefaultArgumentAcceptanceTest`), see row 8/9 below | FIDELITY-01 |
| Operator overloading (`operator fun`)                 | Scala symbolic methods                                 | ✅ Complete — a Kotlin `operator fun` matching a recognized Scala convention (`plus`→`+`, `minus`→`-`, `times`→`*`, `div`→`/`, `rem`→`%`, `unaryPlus`/`unaryMinus`/`not`→`unary_+`/`unary_-`/`unary_!`, `get`/`invoke`→`apply`, `set`→`update`) gets a real, executable alias forwarding to the unchanged plain-named method (`RuntimeBackingKind.OPERATOR_ALIAS` patches the alias straight onto the real root class for an ordinary class member; a plain `object`'s or companion's own operator member gets the same alias on its facade/companion class instead); `contains`/`compareTo`/`rangeTo`/compound-assignment operators (`plusAssign`, ...) deliberately excluded — different Scala mechanisms (`Ordered`, `Range`, `var`-rebinding), not a simple rename — `OperatorOverloadAcceptanceTest` | FIDELITY-02 |
| Nullable types (`T?`)                                 | Plain `T` for reference types (Scala's default mode doesn't track nullability); real `java.lang.*` boxed wrapper for a nullable primitive | ✅ Complete | FIDELITY-03 |
| Delegated properties                                  | Plain get/set-backed members                           | 🔭 Deferred (v2+) | FIDELITY-04 |
| Companion factory patterns                            | Scala 3 `apply`                                        | ✅ Complete — not a distinct mechanism: a Kotlin `companion object { operator fun invoke(...) }` is EXACTLY FIDELITY-02's own `invoke`→`apply` operator alias, applied to a companion member (`OperatorAliasRuntimeBacking`'s `GETSTATIC_COMPANION_FIELD` receiver-source case, already implemented for FIDELITY-02); verifying it surfaced the more fundamental finding — a PLAIN (non-case, non-enum) class's own companion got NO runtime backing at all (`Point$.class` a zero-member stub, no `MODULE$` field), a real, reproduced `NoSuchFieldError: MODULE$` at ANY companion call, never caught because the pre-existing companion-linkage test only ever typechecked, never executed — `CompanionFactoryAcceptanceTest` (real kotlinc → real plugin → real scalac → real JVM, both matrix legs) | FIDELITY-05 |
| `internal` visibility modifier                        | Excluded from the emitted TASTY surface entirely        | ✅ Complete       | FIDELITY-06 |
| Inline functions with `reified` type parameters       | (re-typechecked at call sites, no direct TASTY analog) | 🔭 Deferred (v2+) | FUTURE-01   |
| Coroutines/`suspend` functions                        | No direct Scala 3 equivalent                           | ⛔ Out of scope   | FUTURE-03   |
| Scala 2 → TASTY generation                            | (separate generation path, no Kotlin compiler plugin)  | 🔭 Deferred (v2+) | FUTURE-04   |
| `@JvmInline value class`                              | Scala 3 `AnyVal`/opaque type, resolving name mangling  | 🔭 Deferred (v2+) | FUTURE-05   |
| Unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) | Real unboxing (depends on FUTURE-05)                   | 🔭 Deferred (v2+) | FUTURE-06   |
| Function literals with receiver (`T.() -> R`)         | Ordinary Scala lambda, receiver as a leading positional param | ✅ Complete (functional; DSL ergonomics not preserved, see row 24) | FUTURE-07   |
| Compiler contracts (`contracts { ... }`)              | No Scala 3 equivalent                                   | ⛔ Out of scope   | FUTURE-08   |
| `@DslMarker` scope isolation                          | No Scala 3 equivalent                                   | ⛔ Out of scope   | FUTURE-09   |
| Callable/property references (`::foo`, `KProperty`)   | Scala lambda for the function-type case; reflective `KFunction`/`KProperty` still deferred | 🚧 Partial — function-type usage ✅ complete (`CallableReferenceAcceptanceTest`), see row 25 | FUTURE-10   |
| Functional interfaces (`fun interface`, SAM)          | Automatic Scala 3 lambda conversion                    | ✅ Complete       | FUTURE-11   |

---

## JVM Interop Pain Points (full list, added 2026-08-28)

A fuller enumeration of Kotlin/Scala raw-interop friction points, cross-referenced against what Kettle already fixes
(via a `Complete` v1 requirement) versus what remains a real gap (tracked above). Several of these ARE Kettle's core
value proposition — they describe exactly the pain a Scala 3 project hits calling Kotlin bytecode *without* Kettle,
which Kettle's TASTY emission is designed to eliminate.

| #  | Kotlin feature                                                   | Raw-interop pain (without Kettle)                                                           | Kettle status                                                                                                                                                                                                                          |
|----|------------------------------------------------------------------|---------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1  | Suspend functions / coroutines (`suspend`)                       | No native async/future call; requires a `Continuation` or adapter library                   | ⛔ Out of scope (FUTURE-03) — no Scala 3 equivalent exists                                                                                                                                                                             |
| 2  | Reified type parameters (`inline fun <reified T>`)               | Impossible to call with reified generic info — inlining is compiler-internal                | 🔭 Deferred (v2+, FUTURE-01)                                                                                                                                                                                                           |
| 3  | Inline/value classes (`@JvmInline value class`)                  | Method-name mangling (`-impl` suffixes) breaks direct calls                                 | 🔭 Deferred (v2+, FUTURE-05 — new)                                                                                                                                                                                                     |
| 4  | Unsigned primitives (`UInt`, `ULong`, `UByte`, `UShort`)         | Implemented as inline value classes → same mangling, needs explicit boxing                  | 🔭 Deferred (v2+, FUTURE-06 — new)                                                                                                                                                                                                     |
| 5  | Extension functions/properties (`fun T.ext()`)                   | Don't attach to the receiver; must call `FooKt.ext(receiver)` as a static                   | ✅ **Complete** (EXT-01/02) — this is exactly what Kettle fixes                                                                                                                                                                        |
| 6  | Function literals with receiver (`T.() -> R`)                    | Collapses to a plain `(T) => R`, losing receiver/DSL scoping                                | ✅ **Complete** (functional) — Kotlin's own IR/JVM erasure represents `Recv.(A) -> B` IDENTICALLY to `(Recv, A) -> B` (the receiver folded into the leading type-argument slot, zero runtime distinction), so FIDELITY-07's generic `FunctionN` fix already covers it; the Scala caller passes an ordinary lambda with the receiver as a leading positional param (`(recv, a) => ...`), not Kotlin's own implicit-receiver DSL ergonomics (`foo()` implicitly meaning `recv.foo()`) — a real, honest scope distinction, not a false completion — `FunctionLiteralWithReceiverAcceptanceTest`                                                                                                                                                                                                     |
| 7  | Context parameters/receivers (`context(...)`)                    | Raw Kotlin interop: invisible to Scala's given/implicit system, must be passed positionally | ✅ **Complete** — CTXREC-01 (Phase 10); `ContextParameterAcceptanceTest`                                                                                                                                                               |
| 8  | Default argument values                                          | Cannot omit without `@JvmOverloads` (limited Java overload generation)                      | 🚧 **Partial** (FIDELITY-01) — a strict TRAILING run of Kotlin-defaulted parameters (`fun f(a, b = 1, c = 2)`) gets one real, executable Scala overload per dropped suffix length, forwarding via `INVOKESTATIC` to kotlinc's own real `<name>$default`; a non-trailing default (`fun f(a, b = 1, c)`) stays unrepresented (silently extracted as an ordinary required parameter, unchanged), and constructors/`copy()`/abstract members are explicitly out of scope — `DefaultArgumentAcceptanceTest`, `DefaultArgumentGroundTruthTest`                              |
| 9  | Named arguments                                                  | Kotlin parameter names not targetable by Scala's named-arg syntax                           | ✅ **Complete** — Scala 3's `f(y = 2, x = 1)` reads the callee's real parameter names straight out of TASTY, which Kettle already emits; zero production code needed — `NamedArgumentAcceptanceTest`                                 |
| 10 | Compiler contracts (`contracts { ... }`)                         | Smart-casting/conditional guarantees ignored by scalac                                      | ⛔ **Out of scope** (FUTURE-08, reclassified 2026-08-29) — a Kotlin contract is a pure KOTLIN-COMPILER-internal smart-cast hint with ZERO bytecode/TASTY representation of any kind; Scala 3 has no analogous "callee tells caller's flow-typer X" mechanism to target, matching FUTURE-03's own "no Scala 3 equivalent exists" framing rather than a real v1-vs-v2 scope choice                                          |
| 11 | Sealed hierarchy exhaustiveness checking                         | scalac doesn't inspect Kotlin `@Metadata` to check exhaustiveness                           | ✅ **Complete** (SEALED-01/02/03, BODY-02) — this is exactly what Kettle fixes                                                                                                                                                         |
| 12 | Delegated properties (`by delegate`)                             | No native consumption; must go through synthetic `$delegate` fields                         | 🔭 Deferred (v2+, FIDELITY-04)                                                                                                                                                                                                         |
| 13 | `internal` visibility modifier                                   | Compiles to public-with-mangled-name, breaking clean encapsulation                          | ✅ **Complete** — `KotlinToScala3Mapper` already filters every declaration list to `PUBLIC` only; an `internal` member is absent from Kettle-emitted TASTY entirely (cleaner than the row's originally-imagined "package-private" shape) — `InternalVisibilityAcceptanceTest`                                                        |
| 14 | Top-level functions/properties                                   | Must invoke via the synthetic `FileNameKt` wrapper class                                    | ✅ **Complete** (TYPE-04) — properties confirmed broken at runtime 2026-08-28, then fixed the same day (FIDELITY-10 RESOLVED, `getter-name forwarder`)                                                                                 |
| 15 | Null-safety enforcement (`T` vs `T?`)                            | Collapses to Java platform types, bypassing compile-time null-safety                        | ✅ **Complete** (FIDELITY-03) — Scala 3's default (non-`-Yexplicit-nulls`) mode has no type-level null tracking at all, so a reference type genuinely needs no distinction (`null` passed where Kotlin expects non-null `String` is still safely rejected by Kotlin's own compiled `Intrinsics.checkNotNullParameter`); a nullable PRIMITIVE (`Int?`) now correctly boxes to its real `java.lang.Integer`-style wrapper class, a genuine correctness fix found while verifying this row (`fun findEven(x: Int): Int?` previously pickled `Int`, but the real compiled method returns `java.lang.Integer`) — `NullableTypeAcceptanceTest`                                    |
| 16 | Companion members without `@JvmStatic`/`@JvmField`               | Must reference `Class.Companion.method()`, not `Class.method()`                             | ✅ **Complete** (TYPE-05) — real TASTY companion linkage, no `@JvmStatic` workaround needed                                                                                                                                            |
| 17 | Property accessor interop (`val`/`var`)                          | No native field-assignment syntax; must call Java-style `getProp()`/`setProp()`             | ✅ **Complete** — case-class properties via `RuntimeBackingKind.CASE_CLASS` accessors; plain-class properties confirmed broken 2026-08-28, then fixed the same day via new `RuntimeBackingKind.PLAIN_ACCESSORS` (FIDELITY-11 RESOLVED) |
| 18 | `@DslMarker` scope markers                                       | Scope isolation/implicit-receiver restriction ignored                                       | ⛔ **Out of scope** (FUTURE-09, reclassified 2026-08-29) — `@DslMarker` restricts which IMPLICIT RECEIVER is visible in a nested Kotlin lambda-with-receiver block, purely at Kotlin compile time; row 24 (FUTURE-07 residual) already establishes Scala 3 has no implicit-receiver-scoped lambda syntax for a Scala caller to begin with, so there is nothing on the Scala side for this marker to restrict — not a real v1-vs-v2 scope choice                                          |
| 19 | Callable/property references used AS a function type (`val f: (Int) -> Int = ::square`) | `kotlin-reflect` handles don't map to Scala function types/reflection                       | ✅ **Complete** (FUTURE-10, function-type half) — kotlinc compiles a reference used where a function type is expected to a synthetic class implementing `kotlin.jvm.functions.FunctionN` directly, the EXACT shape FIDELITY-07 already covers; the Scala caller's own syntax (an ordinary lambda, SAM conversion) is unaffected by whether the Kotlin side used a reference or a lambda internally — `CallableReferenceAcceptanceTest`                                          |
| 20 | Declaration-site variance (`in`/`out`)                           | Maps to Java wildcards (`? extends T`), often incompatible generics                         | ✅ **Complete** (TYPE-03) — this is exactly what Kettle fixes                                                                                                                                                                          |
| 21 | Functional interfaces / SAM conversion (`fun interface`)         | Kotlin SAM types don't always trigger Scala lambda auto-conversion                          | ✅ **Complete** — a Kotlin `fun interface` compiles to an ordinary one-abstract-method JVM interface, already represented as a Scala 3 trait (TYPE-02); Scala 3's own SAM conversion (the same mechanism FIDELITY-07 proved) does the rest, zero production code — `FunInterfaceAcceptanceTest`                                                                                                       |
| 22 | Operator overloading (`operator fun`)                             | `operator` never changes the compiled JVM method name; Scala dispatches on method name/convention, so `a + b` finds no method | ✅ **Complete** (FIDELITY-02 — new) — `plus`/`minus`/`times`/`div`/`rem`/`unaryPlus`/`unaryMinus`/`not`/`get`/`invoke`/`set` get a real, executable Scala-callable alias (`+`/`-`/`*`/`/`/`%`/`unary_+`/`unary_-`/`unary_!`/`apply`/`apply`/`update`) forwarding to the unchanged plain-named method; `contains`/`compareTo`/`rangeTo`/compound-assignment operators out of scope (different Scala mechanisms, not a simple rename) — `OperatorOverloadAcceptanceTest`                              |
| 23 | Companion factory patterns (`companion object { operator fun invoke(...) }`) | Reads as `Foo(args)` in Kotlin; raw Scala interop sees only `Foo.Companion.invoke(args)`, an ordinary named call, never a factory-call site | ✅ **Complete** (FIDELITY-05 — new) — reuses FIDELITY-02's `invoke`→`apply` alias unchanged; found and fixed the SAME day (2026-08-29) that verifying it surfaced a companion-facade gap (below) with no runtime backing at all for a plain class's companion — `CompanionFactoryAcceptanceTest` |
| 24 | Function literals with receiver DSL ergonomics (`T.() -> R`, implicit-receiver body) | The FUNCTIONAL half is row 6 (Complete) — this row is specifically the ergonomics Scala 3 has no direct syntax for | 🔭 Deferred (v2+, FUTURE-07 residual) — Scala 3 has no literal equivalent to Kotlin's implicit-receiver lambda body; a caller must reference the receiver explicitly, not a representability gap Kettle can close alone |
| 25 | Reflective callable/property references (`KFunction`/`KProperty`, `.name`/`.parameters`/`.call(...)`) | The FUNCTION-TYPE half is row 19 (Complete) — this row is specifically `kotlin-reflect`'s own runtime introspection API | 🔭 Deferred (v2+, FUTURE-10 residual) — a genuinely different, heavier mechanism (the separate `kotlin-reflect` runtime library, no Scala 3 reflection-bridge equivalent attempted) |

**Reading this table:** roughly 55% of the raw-interop pain points a Scala 3 project would hit calling Kotlin
directly are already eliminated by Kettle's v1(.x) feature set (rows 5, 6, 7, 9, 11, 13, 14, 15, 16, 19, 20, 21, 22,
and likely 17), plus two more (row 8, default argument values; row 23, companion factory patterns via row 22's own
mechanism) — see the Extended Fidelity table above for the exact partial/complete breakdown per row. The rest are
real, currently-unaddressed gaps — most now tracked as explicit v2+ requirements (FUTURE-05/06) or reclassified
out-of-scope (FUTURE-08/09) rather than left as an undocumented "known
limitation." One (coroutines/suspend) has no Scala 3 equivalent and stays permanently out of scope; one (context
parameters, row 7) is now Complete (Phase 10, CTXREC-01) — Kotlin's actual stable construct is context PARAMETERS
(`context(name: Type)`), not the deprecated unnamed context receivers this row previously named. Row 9 (named
arguments) is Complete with zero production code (Scala 3's named-arg syntax reads TASTY parameter names, which
Kettle already emits). Row 8 (default argument values) is Partial: a strict TRAILING run of Kotlin-defaulted
parameters gets real, executable Scala overloads; a non-trailing default, a constructor/`copy()`, or an abstract
member stays unrepresented. Row 21 (functional interfaces / SAM conversion) is Complete with zero production code
— a `fun interface` is an ordinary one-abstract-method JVM interface, already a Scala 3 trait, and Scala 3's own
SAM conversion (the same mechanism FIDELITY-07 proved for `kotlin.jvm.functions.FunctionN`) handles the rest. Row 22
(operator overloading) is Complete: `operator fun`'s compiled JVM method name is measurably unchanged by the
modifier (javap-verified against real kotlinc 2.4.0), so a new alias method — real scalac's own
`NameTransformer`-encoded JVM name for a symbolic alias (e.g. `$plus`, not the bare `+` its own TASTY name carries)
— is patched directly onto the real host class alongside the always-unchanged plain-named method. Row 23 (companion
factory patterns) is Complete: verifying it (2026-08-29) surfaced and fixed TWO real bugs in the same session, both
predating this row and unrelated to any single FIDELITY item — (a) a PLAIN (non-case, non-enum) Kotlin class's own
companion object got NO runtime backing at all (`RuntimeBackingSpec.allFor` never built a `MODULE_FACADE` spec for
it), so `Point$.class` was written as a completely empty stub with no `MODULE$` field — ANY companion member call
threw a real, reproduced `NoSuchFieldError: MODULE$` at the consumer's runtime, never caught because the only prior
companion-linkage test typechecked but never executed; (b) `Scala3TastyEmitter.writeTo` named every `.kettle-backing`
sidecar solely after its spec's `rootInternalName`, so when a unit produces MULTIPLE different-kind specs sharing the
same root — e.g. a plain class combining constructor properties (`PLAIN_ACCESSORS`) with a defaulted or operator
member method (`DEFAULT_FORWARD`/`OPERATOR_ALIAS`) and/or a companion (`MODULE_FACADE`), a common Kotlin shape —
`Files.writeString` silently overwrote all but the LAST-written spec's sidecar, so every earlier spec's backing was
lost before `RuntimeBackingPass` ever ran (measured via javap: `class Box(val width: Int, val height: Int) { fun
handle(n: Int, x: Int = 5) }` emitted `handle(int)` but `width()`/`height()` were entirely absent). Fixed by folding
each spec's own `kind` into its sidecar filename unconditionally (`<Root>.<kind>.kettle-backing`), guaranteeing one
file per spec with no separate collision-detection logic — `RuntimeBackingSpecTest`,
`ModuleFacadeRuntimeBackingTest`, `DefaultArgumentAcceptanceTest`'s extended `Box` fixture.

---

## Context Parameters & Mirror Support (Phase 10 — complete 2026-08-28)

| Kotlin construct                            | Target Scala 3 shape                                                                                       | Status                                                                                                                                                     | Requirement | Phase     |
|---------------------------------------------|------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------|-----------|
| Context parameters (`context(name: Type)`)  | Leading Scala 3 `using` clause (`def f(using x: T)(...)`), caller supplies via `given` or explicit `using` | ✅ Complete — `ContextParameterAcceptanceTest` (real Kotlin → real plugin → real scalac → real JVM execution, both matrix legs)                            | CTXREC-01   | 10        |
| Context receivers (`context(Foo)`, unnamed) | —                                                                                                          | ⛔ Not targeted — deprecated upstream; Kotlin 2.4.0 (this project's pin) ships named context PARAMETERS instead, measured by `ContextParameterIrProbeTest` | CTXREC-01   | 10        |
| Kotlin `Raise` DSL                          | (out of scope for CTXREC-01 — a compound of context parameters plus `Raise`'s own DSL surface)             | 🔭 Deferred (v2+)                                                                                                                                          | FUTURE-02   | —         |
| Data class `Mirror` support                 | `scala.deriving.Mirror.Product` (usable by `derives`-style derivation)                                     | ✅ Complete — `MirrorAcceptanceTest`; works with ZERO Kettle-side Mirror code, incl. a generic data class                                                  | MIRROR-01   | 10        |
| Sealed hierarchy `Mirror` support           | `scala.deriving.Mirror.Sum` (usable by `derives`-style derivation)                                         | ✅ Complete — `MirrorAcceptanceTest`; proven flat AND nested/multi-level, root and intermediate node                                                       | MIRROR-01   | 10        |
| Enum `Mirror`-adjacent scaffolding          | `MirroredMonoType`/`values`/`valueOf`/`fromOrdinal` (narrower than full `Mirror`)                          | 🚧 Partial — built for `scala.reflect.Enum` support; MIRROR-01's proof covers sealed hierarchies, not a full `Mirror.Sum` for a Kotlin `enum class`        | —           | 4 (04-06) |

**Note on scope decision (2026-08-27):** Requested by the user while Phase 8 was mid-planning. Deferred to a new Phase
10 rather than expanding Phase 8's scope, since Phase 8's `ARROW-02` already has a locked decision (in
`08-CONTEXT.md`) to exclude `Raise`/context-receiver APIs — Kotlin's context-receiver proposal is still
experimental/evolving upstream, and folding it into Arrow validation would have destabilized a phase already in flight.
This file (`PARITY-01`) was built immediately rather than deferred alongside, since it's pure documentation with no
scope conflict.

**CTXREC-01's shipped encoding:** targets the leading Scala 3 `using`-clause shape (one `GIVEN` flag on an ordinary
`PARAM`), not the literal `Foo ?=> R` context-function VALUE. Both encodings were MEASURED
(`ContextParameterGroundTruthTest`) to erase to the identical JVM descriptor and to support identical caller syntax
(implicit `given` auto-supply AND explicit `f(using x)`), so the `using` form satisfies CTXREC-01's success criterion at
a fraction of the implementation cost.

**MIRROR-01 required ZERO production code** — Scala 3's own typer synthesizes `Mirror` instances from a type's symbol
shape (`isCase` plus companion `apply`/`unapply` arity), which Kettle's DATA-01 / SEALED-01..03 encoding already
produces.

**Context parameter + extension-receiver combination:** MAPPED, not refused, per 10-04-SUMMARY.md's measured verdict — a
function combining `context(...)` with an extension receiver (`context(logger: Logger) fun Box.described(): String`)
populates both `Scala3DefDef.contextParams` and `Scala3DefDef.receiverParam`, and executes correctly
(`ContextParameterAcceptanceTest`'s context+extension-receiver test, returning exactly `"LOG:d|box:5"`).

---

## Out of Scope (v1, permanent unless noted)

| Feature                                                                 | Reason                                                                 |
|-------------------------------------------------------------------------|------------------------------------------------------------------------|
| Coroutines/`suspend` semantic translation                               | No Scala 3 equivalent; open-ended continuation-passing-style transform |
| Kotlin Multiplatform constructs (`expect`/`actual`)                     | Project is explicitly JVM-only                                         |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, etc.) | Target `javac`-facing interop, not Scala 3                             |
| Context receivers / `Raise` DSL (v1 only)                               | Deferred to Phase 10 (CTXREC-01), not permanently excluded             |
| HKT emulation (`Kind<F, A>`)                                            | Historical pre-0.11 Arrow pattern, unused by current Arrow             |
| Scala 2 → TASTY generation                                              | Sequencing choice — Kotlin path ships first                            |
| Byte-for-bit Scala `lazy val` reconstruction                            | Plain forwarding getter/setter is functionally correct                 |
| Compiler contracts (`contracts { ... }`)                                | No Scala 3 equivalent; a pure Kotlin-compiler-internal smart-cast hint with zero bytecode representation |
| `@DslMarker` scope isolation                                            | No Scala 3 equivalent; restricts implicit-receiver scope, a Scala feature that doesn't exist for a Scala caller (see FUTURE-07 row 24) |

---
*Generated: 2026-08-27, from REQUIREMENTS.md/ROADMAP.md as of commit `b882651`.*
*Updated: 2026-08-28 — added the full JVM Interop Pain Points table (FIDELITY-06, FUTURE-05..11) and refreshed Phase 8
progress (08-04 through 08-07 complete).*
*Updated: 2026-08-28 — Phase 8 closed (ARROW-01/02/03 complete). Rows 14 and 17 corrected from "Complete"/"Likely
Complete" to "Partial" after building `examples/arrow-showcase` end-to-end surfaced three real rung-3 runtime gaps (
FIDELITY-09/10/11): no Kotlin property (top-level, plain-class, or case-class-companion-extra-method) has full runtime
backing outside case-class constructor accessors and module-facade functions.*
*Updated: 2026-08-28 — FIDELITY-09/10/11 fixed the same day; rows 14/17 back to "Complete". FIDELITY-12/13 (sealed
hierarchies under JVM 17+, `Option.None` cross-boundary identity) remain open, not row-level pain points from the
original 21-item list, tracked only in REQUIREMENTS.md.*
*Updated: 2026-08-28 — FIDELITY-12 fixed the same day (`PermittedSubclasses` patched onto the real sealed parent).
FIDELITY-13's Kotlin→Scala direction fixed the same day (facade `equals()` override); its Scala→Kotlin direction (real
Kotlin `is None` code on a Scala-constructed value) remains open — the real class is both `final` and
privately-constructed, a larger change than this fix. Still tracked only in REQUIREMENTS.md, not row-level.*
*Updated: 2026-08-28 — FIDELITY-07 fixed the same day: Kotlin function types map to the real
`kotlin.jvm.functions.FunctionN` class (Scala 3's own SAM conversion, no bridging code needed), and
`kotlin.collections.List`/`Set`/`Map`/etc. to their real `java.util.*` erasure (a second gap found the same session).
This was the single dominant real-Arrow representability gap (239 of 241 measured refusals) — the coverage ratchet's
`unsupportedCount` dropped from 241 to 2. Every real Arrow higher-order member (`.map`,
`.flatMap`, `.fold`, `.filter`, `.mapLeft`, ...) is now representable and callable. Still open: `Raise`'s own
context-receiver-shaped function types (Phase 10, `CTXREC-01`) and `kotlin.Result`'s inline-value-class JVM erasure (
narrower, unrelated, only reachable via the already-excluded `Raise` surface). Tracked only in REQUIREMENTS.md, not
row-level (FIDELITY-07 was never one of the original 21-item pain-points list).*
*Updated: 2026-08-28 — Phase 10 closed: CTXREC-01 shipped as the measured `using`-clause encoding targeting Kotlin
2.4.0's stable context PARAMETERS (not the deprecated unnamed context receivers); MIRROR-01 proven with zero production
code, including a generic data class and a nested sealed hierarchy; terminology corrected throughout this file (context
receivers → context parameters) and in `UnsupportedFeature.kt`'s `CONTEXT_RECEIVER_OR_RAISE`
label.*
*Updated: 2026-08-29 — post-v1.0 ad-hoc gap closure (no formal phase/requirement, milestone requirements now tracked
only here): FIDELITY-01 (named args) confirmed complete with zero production code; FIDELITY-01 (default argument
values) partially closed for the trailing-suffix case via real overloads forwarding to kotlinc's own `$default`
method; FUTURE-11 (functional interfaces / SAM conversion) confirmed complete with zero production code; FIDELITY-06
(`internal` visibility) confirmed complete with zero production code — `KotlinToScala3Mapper` already filters every
declaration list to `PUBLIC` only, so an `internal` member was already fully absent from the emitted TASTY surface.*
*Updated: 2026-08-29 — FIDELITY-02 (operator overloading) shipped: `RuntimeBackingKind.OPERATOR_ALIAS` patches a
real, executable Scala-callable alias directly onto the real host class (an ordinary class member's own root class,
or a plain `object`'s/companion's facade), mirroring FIDELITY-01's `DEFAULT_FORWARD` structurally throughout.
`OperatorOverloadAcceptanceTest` (real kotlinc → real plugin → real scalac → real JVM, both matrix legs) surfaced
two real bugs beyond the already-committed model/mapper work: (1) a symbolic alias name needed
`scala.reflect.NameTransformer` encoding for the REAL JVM method Kettle emits (`$plus`, not the bare TASTY name
`+`) — real scalac's own backend applies this encoding at every call site regardless of where the method is
defined; (2) a prefix-unary alias (`unary_-`/`unary_+`/`unary_!`) needed `hasParamClause = false` (no parameter
clause at all), not the default `()`-clause every other Kotlin-derived member correctly carries — Scala 3's
prefix-unary convention rejects a paramful nullary method for bare `-a` syntax. Both fixed in the mapper/
runtime-backing layers this same session (dd1e0a0's own model fields untouched). `get`/`invoke` both alias to
`apply` when unambiguous; a same-owner/same-signature collision between two aliases (e.g. `get` and `invoke` both
targeting `apply(Int)`) drops the later one as `MEMBER_NAME_COLLISION`, keeping the earlier — never aborts the
module. Facade/companion reachability (a plain `object`'s or companion's own `operator` member, e.g. a factory
`companion object { operator fun invoke(...) }`) was confirmed real by re-reading the mapper's own
`mapObjectDef`/`facadeForwarders` wiring, not assumed absent as this task's own prompt speculated.*
*Updated: 2026-08-29 — FIDELITY-05 (companion factory patterns) shipped, verifying it found and fixed two more real
bugs the same day: (1) a plain class's own companion object got no runtime backing at all (`allFor`'s new
`companionFacadeSpec`, a real, reproduced `NoSuchFieldError: MODULE$`); (2) `Scala3TastyEmitter.writeTo` silently
dropped every earlier spec's sidecar whenever two different-kind specs for one unit shared a `rootInternalName` —
now fixed by folding each spec's own `kind` into its sidecar filename unconditionally. A third, smaller bug found
while fixing (1): `ModuleFacadeRuntimeBacking`'s plain-forwarder body emission always read a companion host's
singleton via `GETSTATIC host.INSTANCE` (the plain-`object` shape), never checking `companionOuterInternalName`/
`companionFieldName` the way its sibling `CaseClassRuntimeBacking` already did — the new companion-facade spec was
the first caller to ever reach that branch with a companion host. All three fixed and covered by
`CompanionFactoryAcceptanceTest`, `RuntimeBackingSpecTest`, `ModuleFacadeRuntimeBackingTest`, and
`DefaultArgumentAcceptanceTest`'s extended `Box` fixture (real kotlinc → real plugin → real scalac → real JVM, both
matrix legs).*
*Updated: 2026-08-29 — FUTURE-07 (function literals with receiver) split into its functional half (row 6, now
Complete) and its DSL-ergonomics half (new row 24, still Deferred): Kotlin's own IR/JVM erasure represents
`Recv.(A) -> B` identically to `(Recv, A) -> B` (the receiver folded into the leading type-argument slot, zero
runtime distinction), so FIDELITY-07's generic `FunctionN` fix already covers real execution — a Scala caller just
can't write Kotlin's own implicit-receiver lambda-body sugar, which Scala 3 has no direct syntax for at all —
`FunctionLiteralWithReceiverAcceptanceTest`.*
*Updated: 2026-08-29 — FIDELITY-03 (nullable types) shipped: Scala 3's default (non-`-Yexplicit-nulls`) mode has no
type-level null tracking, so a reference type genuinely needs no `T | Null` distinction — the "undecided" framing
this row originally carried was itself the gap, not a real representability limit. Verifying it found and fixed a
real, separate correctness bug: a nullable Kotlin PRIMITIVE (`Int?`, `Boolean?`, ...) was pickled as the plain
primitive (`scala.Int`) instead of its real compiled boxed wrapper (`java.lang.Integer`) — fixed in
`Scala3TypeMapping` (`NULLABLE_PRIMITIVE_BOXES`, checked before the ordinary `BUILTINS` lookup, zero effect on the
non-nullable path) — `NullableTypeAcceptanceTest`, both matrix legs.*
*Updated: 2026-08-29 — FUTURE-08 (compiler contracts) reclassified from "Deferred (v2+)" to "Out of scope": a
Kotlin `contracts { ... }` block is a pure Kotlin-compiler-internal smart-cast hint with ZERO bytecode/TASTY
representation of any kind, and Scala 3 has no analogous callee-tells-caller's-flow-typer mechanism to target —
this was never a real v1-vs-v2 scope choice, matching FUTURE-03's own "no Scala 3 equivalent exists" framing.
Documentation-only correction, no code change.*
*Updated: 2026-08-29 — FUTURE-09 (`@DslMarker`) reclassified from "Deferred (v2+)" to "Out of scope": it restricts
which implicit receiver is visible in a nested Kotlin lambda-with-receiver block, purely at Kotlin compile time, but
row 24 (FUTURE-07's own residual finding) already establishes Scala 3 has no implicit-receiver-scoped lambda syntax
for a Scala caller to begin with — there is nothing on the Scala side for this marker to restrict. Documentation-only
correction, no code change.*
*Updated: 2026-08-29 — FUTURE-10 (callable/property references) split into its function-type half (row 19, now
Complete) and its reflective-handle half (new row 25, still Deferred): a Kotlin reference used where a function
type is expected (`val f: (Int) -> Int = ::square`) compiles to a synthetic `kotlin.jvm.functions.FunctionN`
class, the exact shape FIDELITY-07 already covers — the Scala caller's own syntax (an ordinary lambda) is
unaffected by whether the Kotlin side used a reference or a lambda internally. `KFunction`/`KProperty`'s own
runtime introspection API (`kotlin-reflect`) remains a genuinely separate, heavier mechanism, not attempted —
`CallableReferenceAcceptanceTest`, both matrix legs.*
*Maintain alongside this file's own conventions — update when a gap is closed or new scope is added. v1.0's
REQUIREMENTS.md was archived to `.planning/milestones/v1.0-REQUIREMENTS.md`; no fresh milestone requirements file
exists yet, so this document is the sole tracker for post-v1.0 gap-closure work until `/gsd:new-milestone` runs.*
