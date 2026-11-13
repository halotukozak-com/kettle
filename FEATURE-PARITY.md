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
`.planning/milestones/v0.1-phases/07-method-body-ir-translation/07-RESEARCH.md`.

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

| Kotlin construct                                      | Target Scala 3 shape                                                                       | Status                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | Requirement |
|-------------------------------------------------------|--------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------|
| Default/named parameters                              | Scala 3 default/named parameters                                                           | ✅ Complete (fast-leg evidence, 2026-09-03) — named args complete (`NamedArgumentAcceptanceTest`); default VALUES now cover the trailing run, a single non-trailing drop (positionally + named), `copy()` partial application (top-level data classes), and constructor omission (primary constructor, top-level classes) — see row 8 above for the full mechanism, evidence tests, and residual scoping (nested-class limitation, silent copy-collision resolution, secondary-constructor refusal, deferred arbitrary-subset omission)                                                                                                                                                                                                                                                                                                                                                               | FIDELITY-01 |
| Operator overloading (`operator fun`)                 | Scala symbolic methods                                                                     | ✅ Complete — a Kotlin `operator fun` matching a recognized Scala convention (`plus`→`+`, `minus`→`-`, `times`→`*`, `div`→`/`, `rem`→`%`, `unaryPlus`/`unaryMinus`/`not`→`unary_+`/`unary_-`/`unary_!`, `get`/`invoke`→`apply`, `set`→`update`) gets a real, executable alias forwarding to the unchanged plain-named method (`RuntimeBackingKind.OPERATOR_ALIAS` patches the alias straight onto the real root class for an ordinary class member; a plain `object`'s or companion's own operator member gets the same alias on its facade/companion class instead); `contains`/`compareTo`/`rangeTo`/compound-assignment operators (`plusAssign`, ...) deliberately excluded — different Scala mechanisms (`Ordered`, `Range`, `var`-rebinding), not a simple rename — `OperatorOverloadAcceptanceTest` | FIDELITY-02 |
| Nullable types (`T?`)                                 | Plain `T` for reference types; real `java.lang.*` boxed wrapper for a nullable primitive   | ✅ Complete                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               | FIDELITY-03 |
| Delegated properties                                  | Plain get/set-backed members                                                               | ✅ Complete — `val` (read-only) delegated properties (`DelegatedPropertyAcceptanceTest`, both `by lazy` and a custom delegate class, `PlainAccessorRuntimeBacking`'s getter-method fallback); `var` delegated properties, once blocked on the separate row-26 mutability gap, now also work — that gap is fixed (`MutablePropertyAcceptanceTest`'s own delegated-var case)                                                                                                                                                                                                                                                                                                                                                                                                                          | FIDELITY-04 |
| Companion factory patterns                            | Scala 3 `apply`                                                                            | ✅ Complete — not a distinct mechanism: a Kotlin `companion object { operator fun invoke(...) }` is EXACTLY FIDELITY-02's own `invoke`→`apply` operator alias, applied to a companion member (`OperatorAliasRuntimeBacking`'s `GETSTATIC_COMPANION_FIELD` receiver-source case, already implemented for FIDELITY-02); verifying it surfaced the more fundamental finding — a PLAIN (non-case, non-enum) class's own companion got NO runtime backing at all (`Point$.class` a zero-member stub, no `MODULE$` field), a real, reproduced `NoSuchFieldError: MODULE$` at ANY companion call, never caught because the pre-existing companion-linkage test only ever typechecked, never executed — `CompanionFactoryAcceptanceTest` (real kotlinc → real plugin → real scalac → real JVM, both matrix legs)  | FIDELITY-05 |
| `internal` visibility modifier                        | Excluded from the emitted TASTY surface entirely                                           | ✅ Complete                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               | FIDELITY-06 |
| Inline functions with `reified` type parameters       | (re-typechecked at call sites, no direct TASTY analog)                                     | ⛔ Out of scope (reclassified 2026-08-29) — pure Kotlin-compiler-internal mechanism (reification is achieved ENTIRELY by kotlinc inlining the function's SOURCE at every call site); a Scala caller can never trigger that, so there is no representable runtime shape, ever — matches FUTURE-03/08/09's own "no Scala 3 equivalent exists" framing. Was previously silently mapped as an ordinary generic method with NO refusal at all (`UnsupportedConstruct.REIFIED_TYPE_PARAMETER` existed but was never checked), a real, reproduced `InvocationTargetException` for any Scala caller who actually called one — now correctly refused with a located warning, `ReifiedTypeParameterAcceptanceTest` | FUTURE-01   |
| Coroutines/`suspend` functions                        | No direct Scala 3 equivalent                                                               | ⛔ Out of scope                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | FUTURE-03   |
| Scala 2 → TASTY generation                            | (separate generation path, no Kotlin compiler plugin)                                      | 🔭 Deferred (v2+)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | FUTURE-04   |
| `@JvmInline value class`                              | Erase-everywhere to the underlying primitive/`String` + mangled-name forwarder             | ✅ Complete (table-stakes, both-legs evidence, confirmed 2026-09-04) — a Kotlin function taking or returning a single-field `@JvmInline value class` over a primitive or `String` is callable from Scala and executes: the value class is erased EVERYWHERE to its underlying type (`target shape: erase-everywhere` — **zero `Scala3TreePickler` change**, the value-class name never reaches emitted TASTY, byte-identical across the whole phase), and `ModuleFacadeRuntimeBacking` resolves kotlinc's undocumented `-<hash>` mangled JVM method name by a compiled-`.class` prefix + erased-descriptor scan (exactly one match → emit; 0 or >1 → located skip). `raw(stretch(3.0)) == 6.0`, `label(greet("bob")) == "hi bob"` from a `-Werror` consumer writing `Double`/`String`, never `Meters`. Scope: TOP-LEVEL functions only (`valclass scope: functions`). Refused with a located `FUTURE-05` diagnostic, never mis-erased: value class at a generic / nullable / `Any` / type-parameter position, non-primitive underlying, nested value class, interface-implementing value class (`iface-impl guard: targeted`), `kotlin.Result` (explicit named diagnostic), a value-class-mangled fun with a Kotlin default parameter, and class-member / property / constructor-param positions — all deferred to v2. Confirmed on both matrix legs at Phase 18 (see `18-03-GATE-EVIDENCE.md`) — `ValueClassAcceptanceTest`, `ValueClassIrProbeTest`, `ValueClassGroundTruthTest`, `17-VALUE-CLASS-VERDICT.md` | FUTURE-05   |
| Unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) | Same erase+mangle mechanism, erasing to the signed underlying (`Int`/`Long`/`Byte`/`Short`) | ✅ Complete (table-stakes, both-legs evidence, confirmed 2026-09-04) — `kotlin.UInt`/`ULong`/`UByte`/`UShort` are stdlib `@JvmInline value class`es (confirmed by direct ASM measurement of the pinned kotlin-stdlib 2.4.0) and ride FUTURE-05's erase+mangle mechanism UNCHANGED (`valclass-02 route: rides-01`), erasing to `kotlin.Int`/`Long`/`Byte`/`Short`; one narrow carve-out (`SANCTIONED_UNSIGNED_PRIMITIVES`) exempts exactly these four from the new interface-impl guard, since they declare `Comparable<T>`. `addU(2,3) == 5`, `wideU(2L,3L) == 5`, `byteU(7) == 7`, `shortU(9) == 9` from a `-Werror` consumer — **the RAW round-trip value only**. Unsigned-correct arithmetic semantics (overflow, unsigned comparison / division) are **permanently out of scope** — a Scala consumer gets the raw bits kotlinc's own unsigned op produced, nothing more. Confirmed on both matrix legs at Phase 18 (see `18-03-GATE-EVIDENCE.md`) — `UnsignedPrimitiveAcceptanceTest` | FUTURE-06   |
| Function literals with receiver (`T.() -> R`)         | Ordinary Scala lambda, receiver as a leading positional param                              | ✅ Complete (functional; DSL ergonomics not preserved, see row 24)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                        | FUTURE-07   |
| Compiler contracts (`contracts { ... }`)              | No Scala 3 equivalent                                                                      | ⛔ Out of scope                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | FUTURE-08   |
| `@DslMarker` scope isolation                          | No Scala 3 equivalent                                                                      | ⛔ Out of scope                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | FUTURE-09   |
| Callable/property references (`::foo`, `KProperty`)   | Scala lambda for the function-type case; reflective `KFunction`/`KProperty` still deferred | 🚧 Partial — function-type usage ✅ complete (`CallableReferenceAcceptanceTest`), see row 25                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              | FUTURE-10   |
| Functional interfaces (`fun interface`, SAM)          | Automatic Scala 3 lambda conversion                                                        | ✅ Complete                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               | FUTURE-11   |
| Type aliases (`typealias Name = Target`)               | Scala 3 top-level `type` alias, on the `<Base>$package` module (no pickler change)         | ✅ Complete — a monomorphic top-level alias resolves transparently in a called signature, through `summon[Mirror.ProductOf[Alias]]`, and through `case Box(v)` pattern matching; a function-type alias (`typealias Handler = (Int) -> String`) is usable as an ordinary Scala function value with no different consumer syntax than the underlying `kotlin.jvm.functions.FunctionN` type. Generic `typealias` (needs type-lambda TASTY) and alias cycles (rejected by kotlinc's own frontend) stay refused/out of scope — `TypeAliasAcceptanceTest`, `TypeAliasGroundTruthTest`, both matrix legs                                                                                                                                                                                                     | TYPEALIAS-01/02 |
| Interface delegation (`class Store : Repo by backing`) | Zero-code — kotlinc's own `DELEGATED_MEMBER` forwarders pass extraction unchanged           | ✅ Complete — required ZERO Kettle production code: kotlinc's forwarders (method, `val`, read/write `var`) are ordinary members with real bodies, and the synthetic `$$delegate_0` field is dropped by the extractor and absent from the emitted TASTY; `Store` is usable where `Repo` is expected. The monomorphic generic-supertype case (`by` to `GRepo<Int>`) is deferred — a latent, pre-existing `Scala3TreePickler` gap in any applied class-path mixin parent, not introduced by this phase — `InterfaceDelegationAcceptanceTest`, `InterfaceDelegationProbeTest`, both matrix legs                                                                                                                                                                                                          | DELEG-01    |
| Multiple upper bounds (`where T : A, T : B`) | Scala 3 intersection upper bound (`T <: A & B`), `ANDtype` | 🚧 Partial — **emission shipped in Phase 15 (2026-09-03)**: a multi-upper-bound type parameter now emits a real Scala 3 `ANDtype` intersection instead of the old `MULTIPLE_UPPER_BOUNDS` refusal (one shared left-nested `andType` writer at all three type-param sites, bare `TYPEREF` operands, single-bound path byte-identical — golden bytes / `TastyQueryReadBackTest` / `MirrorAcceptanceTest` unmoved; real scalac unpickles and typechecks it under `-Werror`, `IntersectionBoundShapeAcceptanceTest`). **BOUNDS-01 itself deferred to v2**: the rung-3 runtime round-trip fails for the requirement's own all-interface headline case (`Comparable<T> & Serializable`) via a Scala-side `new` — Kotlin erases a multi-interface bound to the FIRST bound, Scala's `erasedGlb` is commutative with a lexicographic tie-break, so the two compilers emit different constructor descriptors and a typechecked `new Pick[Person](...)` throws `NoSuchMethodError` at runtime (language-level erasure divergence, not a Kettle bug). It DOES round-trip when ≥1 bound is a class, or via parameter/factory position. Also deferred: Kettle's `JvmErasure` erasing a bounded method type-param to `Object` not the bound. **Class-level f-bounds** (`class Sorter<T : Comparable<T>>`, Phase 16/BOUNDS-02): no longer THROW at emit — a side effect of GENINFER-02's pickler change — but remain REFUSED with a located `CLASS_LEVEL_APPLIED_FBOUND` diagnostic for a real consumer (deferred to v2, 2026-09-03): a separate, pre-existing `classLevelTypeParam` tag-selection bug (writes `APPLIEDtpt`/162 where the semantic `APPLIEDtype`/161 is required — `scala.MatchError: 162` at unpickle time). The `requireNotNull` crash is gone; the feature does not ship. See row 31. | BOUNDS-01 (deferred v2) |
| F-bounded type parameters (`class Sorter<T : Comparable<T>>`, `fun <T : Comparable<T>> maxOf`) | Scala 3 f-bound, ctor `TYPEPARAM` + `TYPEREFdirect` (class-level) / method-level self-referential bound | 🔭 **Deferred to v2 (BOUNDS-02)** — refused with a located diagnostic, both class-level AND method-level, not emitted. Class-level (`Sorter<T : Comparable<T>>`) hits a pre-existing `classLevelTypeParam` tag-selection bug (`APPLIEDtpt`/162 vs the semantic `APPLIEDtype`/161 — `scala.MatchError: 162` at unpickle time), refused by a new `CLASS_LEVEL_APPLIED_FBOUND` mapper guard (before GENINFER-02, this shape uncaught-THREW at emit instead — refusing it is a correctness improvement, not a regression). Method-level (`maxOf<T : Comparable<T>>`) hits Phase 15's own Problem B (`JvmErasure` erasing a bounded method type-param to `Object` in the module-facade forwarder), refused by a new `FBOUNDED_METHOD_TYPE_PARAMETER` mapper guard. A sibling-typed bound (e.g. Arrow's `Atomic.update<V, U : V, R>`, not self-referential) is unaffected — proven both synthetically and against real vendored Arrow (`FBoundAcceptanceTest`, `ARROW-COVERAGE-BASELINE.md`, Phase 16). | BOUNDS-02 (deferred v2) |

---

## JVM Interop Pain Points (full list, added 2026-08-28)

A fuller enumeration of Kotlin/Scala raw-interop friction points, cross-referenced against what Kettle already fixes
(via a `Complete` v1 requirement) versus what remains a real gap (tracked above). Several of these ARE Kettle's core
value proposition — they describe exactly the pain a Scala 3 project hits calling Kotlin bytecode *without* Kettle,
which Kettle's TASTY emission is designed to eliminate.

| #  | Kotlin feature                                                                                        | Raw-interop pain (without Kettle)                                                                                                           | Kettle status                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
|----|-------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1  | Suspend functions / coroutines (`suspend`)                                                            | No native async/future call; requires a `Continuation` or adapter library                                                                   | ⛔ Out of scope (FUTURE-03) — no Scala 3 equivalent exists                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| 2  | Reified type parameters (`inline fun <reified T>`)                                                    | Impossible to call with reified generic info — inlining is compiler-internal                                                                | ⛔ **Out of scope** (FUTURE-01, reclassified 2026-08-29) — no Scala 3 equivalent exists, matching FUTURE-03/08/09's own framing; now correctly refused with a located warning instead of silently exposed as a runtime trap (found while root-causing `examples/feature-showcase`'s original Creator-Applications finding: real vendored Arrow uses `reified` in 9 places, ALL previously silently broken — see `ARROW-COVERAGE-BASELINE.md`) — `ReifiedTypeParameterAcceptanceTest`                                                                                                                                                    |
| 3  | Inline/value classes (`@JvmInline value class`)                                                       | Method-name mangling (`-impl` suffixes) breaks direct calls                                                                                 | ✅ **Complete** (table-stakes — FUTURE-05, Phase 17, both-legs evidence, confirmed 2026-09-04) — a function taking/returning a single-field value class over a primitive or `String` erases EVERYWHERE to the underlying type and forwards to kotlinc's real `-<hash>` mangled method, resolved by a compiled-`.class` prefix + erased-descriptor scan; TOP-LEVEL functions only; `raw(stretch(3.0)) == 6.0`, `label(greet("bob")) == "hi bob"`. Zero `Scala3TreePickler` change. The deep-cut (value class at a generic / nullable / `Any` position, non-primitive underlying, nested value class, interface-implementing value class, `kotlin.Result`, class-member positions, value-class-mangled fun + Kotlin default) stays refused with a located `FUTURE-05` diagnostic, deferred to v2 — confirmed on both matrix legs at Phase 18 (see `18-03-GATE-EVIDENCE.md`) — `ValueClassAcceptanceTest`, `ValueClassIrProbeTest`                                                                                                                                                                                                                                                                                    |
| 4  | Unsigned primitives (`UInt`, `ULong`, `UByte`, `UShort`)                                              | Implemented as inline value classes → same mangling, needs explicit boxing                                                                  | ✅ **Complete** (table-stakes — FUTURE-06, Phase 17, both-legs evidence, confirmed 2026-09-04) — the four unsigned primitives ride FUTURE-05's erase+mangle mechanism UNCHANGED (measured: each IS a `@JvmInline value class`), erasing to the signed underlying (`Int`/`Long`/`Byte`/`Short`) with one narrow `Comparable<T>` carve-out; `addU(2,3) == 5` etc. from a `-Werror` consumer — the RAW round-trip value only. Unsigned-correct arithmetic semantics (overflow, unsigned comparison/division) permanently out of scope. Confirmed on both matrix legs at Phase 18 (see `18-03-GATE-EVIDENCE.md`) — `UnsignedPrimitiveAcceptanceTest`                                                                                                                                                                                                                            |
| 5  | Extension functions/properties (`fun T.ext()`)                                                        | Don't attach to the receiver; must call `FooKt.ext(receiver)` as a static                                                                   | ✅ **Complete** (EXT-01/02) — this is exactly what Kettle fixes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| 6  | Function literals with receiver (`T.() -> R`)                                                         | Collapses to a plain `(T) => R`, losing receiver/DSL scoping                                                                                | ✅ **Complete** (functional) — Kotlin's own IR/JVM erasure represents `Recv.(A) -> B` IDENTICALLY to `(Recv, A) -> B` (the receiver folded into the leading type-argument slot, zero runtime distinction), so FIDELITY-07's generic `FunctionN` fix already covers it; the Scala caller passes an ordinary lambda with the receiver as a leading positional param (`(recv, a) => ...`), not Kotlin's own implicit-receiver DSL ergonomics (`foo()` implicitly meaning `recv.foo()`) — a real, honest scope distinction, not a false completion — `FunctionLiteralWithReceiverAcceptanceTest`                                               |
| 7  | Context parameters/receivers (`context(...)`)                                                         | Raw Kotlin interop: invisible to Scala's given/implicit system, must be passed positionally                                                 | ✅ **Complete** — CTXREC-01 (Phase 10); `ContextParameterAcceptanceTest`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| 8  | Default argument values                                                                               | Cannot omit without `@JvmOverloads` (limited Java overload generation)                                                                      | ✅ **Complete** (FIDELITY-01 finished — DEFARG-01/02/03, both-legs evidence, confirmed 2026-09-04) — the trailing-suffix mechanism from Phase 11 is UNCHANGED, still forwarding via `INVOKESTATIC` to kotlinc's own real `<name>$default`. A NON-trailing single defaulted parameter is now omittable positionally and by name (DEFARG-02): `DefaultForwarderRuntimeBacking.emitBody` interleaves each dropped-parameter dummy at its ORIGINAL declaration position (mask-driven), executed `middleDefault(1, 3) == 5` and `tag("a", "z") == "a-z"` on the fast leg (3.8.4); an erased-signature collision is refused with a located `DEFAULT_ARGUMENT` diagnostic, never abort — `DefaultArgumentAcceptanceTest`, `DefaultArgumentCollisionAcceptanceTest`. `copy()` partial application ships (DEFARG-01) via real reduced-arity `copy` overloads whose omitted arguments are read with `ALOAD 0; GETFIELD this.<field>` — deliberately NOT Scala's own `copy$default$N`/`HASDEFAULT`/`DEFAULTGETTER` TASTY mechanism, which would require new `Scala3TreePickler` work — TOP-LEVEL data classes only (a nested data class such as Arrow's `Either.Left` keeps its single unchanged full-arity `copy`; synthesizing siblings for it crashed real scalac's `patternMatcher`, found and fixed by scoping down, not a residual bug), with a documented same-JVM-type collision limitation (`Point(x: Int, y: Int)`: `copy(x = 10)` works, `copy(y = 20)` does not — the collision resolution is deliberately SILENT, there being no user declaration to refuse) — `CopyPartialApplicationAcceptanceTest`. Constructor defaults ship (DEFARG-03) via reduced-arity constructor overloads delegating `INVOKESPECIAL` into kotlinc's own measured marker+mask `<init>` (never a static `<init>$default` — a JVM `<init>` can never be static), `new Sized(3).area() == 15` on the fast leg, TOP-LEVEL classes only (same suspected-not-re-measured nested-class scoping as DEFARG-01), a Kotlin SECONDARY constructor's defaults refused with a located diagnostic (only the PRIMARY-constructor case, `new Foo(1)`, ships), and the companion-apply form (`Point(1)`, no `new`) stays unrepresented — `ConstructorDefaultAcceptanceTest`, `ConstructorDefaultGroundTruthTest`, `AuxConstructorGroundTruthTest`. Kettle's OWN emitted TASTY carries no `DefaultConstructorMarker` and no `int` mask in any emitted DEFDEF or constructor parameter list, proven by a real TASTY read-back (`ConstructorDefaultAcceptanceTest`'s `the emitted TASTY contains no DefaultConstructorMarker and no int mask`, via `TastyInspector`/tasty-query, never a binary grep). `Scala3TreePickler.kt` stayed byte-identical across the whole phase (`DefaultArgumentGroundTruthTest` unedited). Arbitrary-subset omission via true Scala default-getters and abstract/interface-member defaults remain deferred v2+ — see the dated 2026-09-04 footer for the full both-legs gate evidence.                                                                                                   |
| 9  | Named arguments                                                                                       | Kotlin parameter names not targetable by Scala's named-arg syntax                                                                           | ✅ **Complete** — Scala 3's `f(y = 2, x = 1)` reads the callee's real parameter names straight out of TASTY, which Kettle already emits; zero production code needed — `NamedArgumentAcceptanceTest`                                                                                                                                                                                                                                                                                                                                                                                                                                       |
| 10 | Compiler contracts (`contracts { ... }`)                                                              | Smart-casting/conditional guarantees ignored by scalac                                                                                      | ⛔ **Out of scope** (FUTURE-08, reclassified 2026-08-29) — a Kotlin contract is a pure KOTLIN-COMPILER-internal smart-cast hint with ZERO bytecode/TASTY representation of any kind; Scala 3 has no analogous "callee tells caller's flow-typer X" mechanism to target, matching FUTURE-03's own "no Scala 3 equivalent exists" framing rather than a real v1-vs-v2 scope choice                                                                                                                                                                                                                                                           |
| 11 | Sealed hierarchy exhaustiveness checking                                                              | scalac doesn't inspect Kotlin `@Metadata` to check exhaustiveness                                                                           | ✅ **Complete** (SEALED-01/02/03, BODY-02) — this is exactly what Kettle fixes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
| 12 | Delegated properties (`by delegate`)                                                                  | No native consumption; must go through synthetic `$delegate` fields                                                                         | ✅ **Complete** (FIDELITY-04) — a delegated property (`by lazy`, a custom delegate class) is readable AND, once row 26's mutability gap closed, writable from Scala: kotlinc compiles its accessor(s) to ordinary `getX()`/`setX(...)` methods regardless of what's inside (the delegation is hidden in the method BODY, invisible at the JVM signature level), so `PlainAccessorRuntimeBacking` falls back to `INVOKEVIRTUAL`ing the real getter/setter when no same-named backing field exists — `DelegatedPropertyAcceptanceTest`, `MutablePropertyAcceptanceTest`                                                                       |
| 13 | `internal` visibility modifier                                                                        | Compiles to public-with-mangled-name, breaking clean encapsulation                                                                          | ✅ **Complete** — `KotlinToScala3Mapper` already filters every declaration list to `PUBLIC` only; an `internal` member is absent from Kettle-emitted TASTY entirely (cleaner than the row's originally-imagined "package-private" shape) — `InternalVisibilityAcceptanceTest`                                                                                                                                                                                                                                                                                                                                                              |
| 14 | Top-level functions/properties                                                                        | Must invoke via the synthetic `FileNameKt` wrapper class                                                                                    | ✅ **Complete** (TYPE-04) — properties confirmed broken at runtime 2026-08-28, then fixed the same day (FIDELITY-10 RESOLVED, `getter-name forwarder`)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| 15 | Null-safety enforcement (`T` vs `T?`)                                                                 | Collapses to Java platform types, bypassing compile-time null-safety                                                                        | ✅ **Complete** (FIDELITY-03) — Scala 3's default (non-`-Yexplicit-nulls`) mode has no type-level null tracking at all, so a reference type genuinely needs no distinction (`null` passed where Kotlin expects non-null `String` is still safely rejected by Kotlin's own compiled `Intrinsics.checkNotNullParameter`); a nullable PRIMITIVE (`Int?`) now correctly boxes to its real `java.lang.Integer`-style wrapper class, a genuine correctness fix found while verifying this row (`fun findEven(x: Int): Int?` previously pickled `Int`, but the real compiled method returns `java.lang.Integer`) — `NullableTypeAcceptanceTest`   |
| 16 | Companion members without `@JvmStatic`/`@JvmField`                                                    | Must reference `Class.Companion.method()`, not `Class.method()`                                                                             | ✅ **Complete** (TYPE-05) — real TASTY companion linkage, no `@JvmStatic` workaround needed                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| 17 | Property accessor interop (`val`/`var`)                                                               | No native field-assignment syntax; must call Java-style `getProp()`/`setProp()`                                                             | ✅ **Complete** — case-class properties via `RuntimeBackingKind.CASE_CLASS` accessors; plain-class properties confirmed broken 2026-08-28, then fixed the same day via new `RuntimeBackingKind.PLAIN_ACCESSORS` (FIDELITY-11 RESOLVED)                                                                                                                                                                                                                                                                                                                                                                                                     |
| 18 | `@DslMarker` scope markers                                                                            | Scope isolation/implicit-receiver restriction ignored                                                                                       | ⛔ **Out of scope** (FUTURE-09, reclassified 2026-08-29) — `@DslMarker` restricts which IMPLICIT RECEIVER is visible in a nested Kotlin lambda-with-receiver block, purely at Kotlin compile time; row 24 (FUTURE-07 residual) already establishes Scala 3 has no implicit-receiver-scoped lambda syntax for a Scala caller to begin with, so there is nothing on the Scala side for this marker to restrict — not a real v1-vs-v2 scope choice                                                                                                                                                                                            |
| 19 | Callable/property references used AS a function type (`val f: (Int) -> Int = ::square`)               | `kotlin-reflect` handles don't map to Scala function types/reflection                                                                       | ✅ **Complete** (FUTURE-10, function-type half) — kotlinc compiles a reference used where a function type is expected to a synthetic class implementing `kotlin.jvm.functions.FunctionN` directly, the EXACT shape FIDELITY-07 already covers; the Scala caller's own syntax (an ordinary lambda, SAM conversion) is unaffected by whether the Kotlin side used a reference or a lambda internally — `CallableReferenceAcceptanceTest`                                                                                                                                                                                                     |
| 20 | Declaration-site variance (`in`/`out`)                                                                | Maps to Java wildcards (`? extends T`), often incompatible generics                                                                         | ✅ **Complete** (TYPE-03) — this is exactly what Kettle fixes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 21 | Functional interfaces / SAM conversion (`fun interface`)                                              | Kotlin SAM types don't always trigger Scala lambda auto-conversion                                                                          | ✅ **Complete** — a Kotlin `fun interface` compiles to an ordinary one-abstract-method JVM interface, already represented as a Scala 3 trait (TYPE-02); Scala 3's own SAM conversion (the same mechanism FIDELITY-07 proved) does the rest, zero production code — `FunInterfaceAcceptanceTest`                                                                                                                                                                                                                                                                                                                                            |
| 22 | Operator overloading (`operator fun`)                                                                 | `operator` never changes the compiled JVM method name; Scala dispatches on method name/convention, so `a + b` finds no method               | ✅ **Complete** (FIDELITY-02 — new) — `plus`/`minus`/`times`/`div`/`rem`/`unaryPlus`/`unaryMinus`/`not`/`get`/`invoke`/`set` get a real, executable Scala-callable alias (`+`/`-`/`*`/`/`/`%`/`unary_+`/`unary_-`/`unary_!`/`apply`/`apply`/`update`) forwarding to the unchanged plain-named method; `contains`/`compareTo`/`rangeTo`/compound-assignment operators out of scope (different Scala mechanisms, not a simple rename) — `OperatorOverloadAcceptanceTest`                                                                                                                                                                     |
| 23 | Companion factory patterns (`companion object { operator fun invoke(...) }`)                          | Reads as `Foo(args)` in Kotlin; raw Scala interop sees only `Foo.Companion.invoke(args)`, an ordinary named call, never a factory-call site | ✅ **Complete** (FIDELITY-05 — new) — reuses FIDELITY-02's `invoke`→`apply` alias unchanged; found and fixed the SAME day (2026-08-29) that verifying it surfaced a companion-facade gap (below) with no runtime backing at all for a plain class's companion — `CompanionFactoryAcceptanceTest`                                                                                                                                                                                                                                                                                                                                           |
| 24 | Function literals with receiver DSL ergonomics (`T.() -> R`, implicit-receiver body)                  | The FUNCTIONAL half is row 6 (Complete) — this row is specifically the ergonomics Scala 3 has no direct syntax for                          | 🔭 Deferred (v2+, FUTURE-07 residual) — Scala 3 has no literal equivalent to Kotlin's implicit-receiver lambda body; a caller must reference the receiver explicitly, not a representability gap Kettle can close alone                                                                                                                                                                                                                                                                                                                                                                                                                    |
| 25 | Reflective callable/property references (`KFunction`/`KProperty`, `.name`/`.parameters`/`.call(...)`) | The FUNCTION-TYPE half is row 19 (Complete) — this row is specifically `kotlin-reflect`'s own runtime introspection API                     | 🔭 Deferred (v2+, FUTURE-10 residual) — a genuinely different, heavier mechanism (the separate `kotlin-reflect` runtime library, no Scala 3 reflection-bridge equivalent attempted)                                                                                                                                                                                                                                                                                                                                                                                                                                                        |
| 26 | Mutable class-body properties (`var` outside a primary constructor)                                   | Found 2026-08-29 verifying row 12 (FIDELITY-04): every `var` body property, delegated or not, used to pickle as an immutable Scala `val` | ✅ **Complete** (fixed 2026-08-29, same day as found) — `Scala3ValDef.isMutable` (ground-truth measured, `MutablePropertyGroundTruthTest`: real scalac pickles a class-body `var` as a `MUTABLE`-flagged VALDEF plus a separate sibling `DEFDEF x_= (x$1: T): Unit` flagged `MUTABLE`+`FIELDaccessor`); `Scala3TreePickler.mutableSetterDefDef` reproduces it; `PlainAccessorRuntimeBacking`'s new setter counterpart backs it with real `PUTFIELD`/`INVOKEVIRTUAL setX(...)` bytecode — the setter's REAL JVM method name is NameTransformer-encoded (`x_$eq`, not the bare TASTY name `x_=`), the exact same FIDELITY-02 finding reproduced on a new construct — `MutablePropertyAcceptanceTest` (both matrix legs), which also closes row 12/FIDELITY-04's own `var`-delegated-property scope note as a bonus |
| 27 | Type-argument INFERENCE against a GENERIC class's primary constructor (`new Box(x)`, or bare `Box(x)` — Scala 3 "Creator Applications", SIP 46 — without `new`) | Found 2026-08-29 building `examples/feature-showcase`, then root-caused: BROADER than construction sugar — real scalac cannot infer the type argument AT ALL against a Kettle-emitted generic class's constructor, `new` or not | ✅ **Complete** (GENINFER-02, Phase 16, both-legs evidence, confirmed 2026-09-04) — real scalac pickles the primary constructor's own type-parameter clause as a `SHAREDtype` address back-reference to the SAME symbol the enclosing class's own type parameter already is (dotc's typed trees literally reuse one `Symbol` for both); `Scala3TreePickler.primaryConstructor` now returns `Picked` and pickles the primary constructor exactly like a generic method — its own `patchScopeCounter` scope, each class type parameter re-emitted as a FRESH labelled `TYPEPARAM` via `selfAwareConstructorLevelTypeParam`, value-parameter types via a new `selfAwareCtorParamTpt` helper — a ~DEFDEF-local change, structurally the SECOND narrow address-bookkeeping exception 08-06 already established (NOT the materially bigger cross-scope symbol-sharing departure this row originally assumed would be required). `new Box(Circle(1.0))`, bare `Box(Circle(1.0))` (Creator Applications), and `Pair(Tag("k"), Circle(2.0))` (both type args inferred) all resolve and execute (`1.0`, `1.0`, `"k:2.0"`, `-Werror`, fast leg 3.8.4); `new Box[Circle](...)` (explicit type argument) still works unchanged; 0 existing golden-byte movement (a new `GOLDEN_GENERIC_CTOR_ASTS` was ADDED, not edited in). Full detail: `.planning/milestones/v0.2-phases/16-generic-constructor-type-inference-f-bounds/16-02-SUMMARY.md`, `16-04-SUMMARY.md`. **Confirmed on both matrix legs (2026-09-04)** — the milestone's one Invariant-1-adjacent / pickler-symbol change is now proven clean on 3.3.8 too (see `18-03-GATE-EVIDENCE.md`), closing the #1 Phase-18 item. `new Box[Circle](...)` remains a correct, always-working alternative form, used throughout `examples/feature-showcase` and every OTHER acceptance test in this suite that predates this fix |
| 28 | Type aliases (`typealias Name = Target`) | A Kotlin `typealias` is erased entirely at the JVM level — invisible to a raw-interop Scala caller, who sees only the expanded underlying type at every use site, never the alias name | ✅ **Complete** (TYPEALIAS-01/02 — new) — a monomorphic top-level alias is emitted as a real Scala 3 top-level `type` alias on the `<Base>$package` module (the pre-existing `Scala3TreePickler.typeAlias()` route, NO pickler change) and resolves transparently: nameable in a called consumer signature, transparent to `summon[Mirror.ProductOf[Alias]]`, and transparent to `case Box(v)` pattern matching; a function-type alias is usable as an ordinary Scala function value with the identical syntax the non-aliased `kotlin.jvm.functions.FunctionN` shape already uses. A generic alias is refused with a located diagnostic (the type-lambda TASTY gap), and kotlinc's own frontend rejects alias cycles before Kettle ever sees them — `TypeAliasAcceptanceTest`, `TypeAliasGroundTruthTest`, real kotlinc → real plugin → real scalac → real JVM, both matrix legs |
| 29 | Interface delegation (`class Store : Repo by backing`) | A delegated member is an ordinary forwarder method with no interface-level story a raw-interop Scala caller can rely on beyond "it happens to be there" — nothing marks it as fulfilling `Repo`'s contract from the caller's side | ✅ **Complete** (DELEG-01 — new) — required ZERO Kettle production code: kotlinc's own `DELEGATED_MEMBER` forwarders (method, `val`, and read/write `var`) are ordinary `IrSimpleFunction`s/`IrProperty`s with real bodies that pass `IrModuleExtractor.isEligibleMember()` unchanged, so Kettle already sees them as it sees any other member; the synthetic `$$delegate_0` field is dropped by the extractor and absent from every emitted `.tasty`; a `Store` value is accepted wherever a `Repo` is expected. The monomorphic generic-supertype case (`by` to `GRepo<Int>`) is deferred out of this phase — real scalac's TASTY reader cannot unpickle Kettle's emitted applied class-path mixin parent for ANY `class X : SomeInterface<Concrete>` (a latent, pre-existing pickler gap, not introduced here) — `InterfaceDelegationAcceptanceTest`, `InterfaceDelegationProbeTest`, both matrix legs |
| 30 | Inner classes (`inner class Inner(...)` inside `class Outer(...)`) | A Kotlin `inner class` carries an implicit outer-instance reference (`Outer$Inner`'s real `<init>` takes the outer FIRST); the prior extractor silently dropped it — a raw-interop Scala caller got a wrong-arity constructor call with no diagnostic of any kind, a silent runtime trap | ✅ **Complete** (INNER-01 — new, single-level only) — "Option B": the outer instance is folded into `primaryConstructorParams` as an ordinary leading value parameter at extraction time (`IrModuleExtractor` reads `irClass.isInner`, collision-safe `OUTER_BASE_NAME`), so `KotlinToScala3Mapper`/`Scala3TreePickler`/runtime-backing need zero further changes — the exact same principle as the pre-existing extension-receiver fold; `Scala3TreePickler.kt` is byte-identical to its pre-Phase-13 state. Real scalac resolves `new Outer.Inner(o, n)` under `-Werror`; omitting the outer argument fails to compile (closing the silent wrong-arity trap at compile time, not just diagnosing it after the fact); `InnerClassAcceptanceTest` proves correct outer+inner state by real JVM execution, both legs. Generic-outer inner classes (`GOuter<P> { inner class GInner<Q> }`), `inner data class`, multi-level nesting, and `inner` inside a companion/`object` are refused with a located, categorized `INNER_CLASS` diagnostic instead of silently dropped — `InnerClassIrProbeTest`, `InnerClassMappingTest`, `InnerClassShapeAcceptanceTest` |

**Reading this table:** roughly 80% of the raw-interop pain points a Scala 3 project would hit calling Kotlin directly
are already eliminated by Kettle's v1 (.x)/v0.2 feature set (rows 3, 4, 5, 6, 7, 8, 9, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, and
likely 17), plus row 23 (companion factory patterns via row 22's own mechanism), plus rows 27 (generic-constructor
type-argument inference, fast-leg evidence), 28 (type aliases), 29 (interface delegation), and 30 (inner classes) via
Phases 12-13-16 (TYPEALIAS-01/02, DELEG-01, INNER-01, GENINFER-02) — see the
Extended Fidelity table above for the exact partial/complete/deferred breakdown per row. Row 8 (default argument values) moved
from Partial to fully Complete on 2026-09-03 (Phase 14, DEFARG-01/02/03, fast-leg evidence — see its own dated
footer entry below), raising the count from roughly 55% (this figure's prior value, last recomputed before rows
24-30 existed) to 70%. Row 27 (generic-constructor type-argument inference) moved from 🔭 Deferred to ✅ Complete
on 2026-09-03 (Phase 16, GENINFER-02, fast-leg evidence — see this file's own dated footer entry below), raising
the count from roughly 70% (21/30 Complete rows) to roughly 73% (22/30 Complete rows). Rows 3 (`@JvmInline value class`)
and 4 (unsigned primitives) moved from 🔭 Deferred to ✅ Complete on 2026-09-04 (Phase 17, VALCLASS-01/02, table-stakes
pass-through, fast-leg evidence — see this file's own dated footer entry below), raising the count from roughly 73%
(22/30) to roughly 80% (24/30 Complete rows). Phase 18 (Milestone Validation) does not change this count — it confirms
rows 3, 4, 8, and 27 (already Complete on fast-leg evidence) on the 3.3.8 leg too, and adds no new row. The rest are
real, currently-unaddressed gaps — most now tracked as explicit v2+ requirements (the value-class deep-cut) or reclassified
out-of-scope (FUTURE-01/08/09) rather than left as an undocumented "known limitation." Row 2 (reified type
parameters) moved from silently-broken to correctly, diagnosably out of scope the same day it was found broken —
see this file's own dated footer entry. Row 12 (delegated properties) is
now fully Complete — `val` delegated properties, and (once row 26's mutability gap closed the same day it was found)
`var` ones too. Row 26 (mutable class-body properties) is itself now Complete: every `var` class-body property,
delegated or not, is both readable and writable from Scala. One (coroutines/suspend) has no Scala 3
equivalent and stays permanently out of scope; one (context parameters, row 7) is now Complete (Phase 10, CTXREC-01) —
Kotlin's actual stable construct is context PARAMETERS (`context(name: Type)`), not the deprecated unnamed context
receivers this row previously named. Row 9 (named arguments) is Complete with zero production code (Scala 3's named-arg
syntax reads TASTY parameter names, which Kettle already emits). Row 8 (default argument values) is now Complete
(Phase 14, DEFARG-01/02/03, both-legs evidence confirmed 2026-09-04, originally fast-leg-only 2026-09-03): the strict TRAILING run of Kotlin-defaulted parameters
still gets real, executable Scala overloads (unchanged); a single NON-trailing default, `copy()` partial application
(top-level data classes), and constructor omission (primary constructor, top-level classes) are now also
representable — see row 8's own cell above for the full mechanism and residual scoping. Only abstract/interface-
member defaults and arbitrary-subset omission via true Scala default-getters remain deferred v2+. Row 21
(functional interfaces / SAM conversion) is
Complete with zero production code — a `fun interface` is an ordinary one-abstract-method JVM interface, already a Scala
3 trait, and Scala 3's own SAM conversion (the same mechanism FIDELITY-07 proved for `kotlin.jvm.functions.FunctionN`)
handles the rest. Row 22 (operator overloading) is Complete: `operator fun`'s compiled JVM method name is measurably
unchanged by the modifier (javap-verified against real kotlinc 2.4.0), so a new alias method — real scalac's own
`NameTransformer`-encoded JVM name for a symbolic alias (e.g. `$plus`, not the bare `+` its own TASTY name carries)
— is patched directly onto the real host class alongside the always-unchanged plain-named method. Row 23 (companion
factory patterns) is Complete: verifying it (2026-08-29) surfaced and fixed TWO real bugs in the same session, both
predating this row and unrelated to any single FIDELITY item — (a) a PLAIN (non-case, non-enum) Kotlin class's own
companion object got NO runtime backing at all (`RuntimeBackingSpec.allFor` never built a `MODULE_FACADE` spec for it),
so `Point$.class` was written as a completely empty stub with no `MODULE$` field — ANY companion member call threw a
real, reproduced `NoSuchFieldError: MODULE$` at the consumer's runtime, never caught because the only prior
companion-linkage test typechecked but never executed; (b) `Scala3TastyEmitter.writeTo` named every `.kettle-backing`
sidecar solely after its spec's `rootInternalName`, so when a unit produces MULTIPLE different-kind specs sharing the
same root — e.g. a plain class combining constructor properties (`PLAIN_ACCESSORS`) with a defaulted or operator member
method (`DEFAULT_FORWARD`/`OPERATOR_ALIAS`) and/or a companion (`MODULE_FACADE`), a common Kotlin shape —
`Files.writeString` silently overwrote all but the LAST-written spec's sidecar, so every earlier spec's backing was lost
before `RuntimeBackingPass` ever ran (measured via javap: `class Box(val width: Int, val height: Int) { fun
handle(n: Int, x: Int = 5) }` emitted `handle(int)` but `width()`/`height()` were entirely absent). Fixed by folding
each spec's own `kind` into its sidecar filename unconditionally (`<Root>.<kind>.kettle-backing`), guaranteeing one file
per spec with no separate collision-detection logic — `RuntimeBackingSpecTest`,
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

| Feature                                                                 | Reason                                                                                                                                 |
|-------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------|
| Coroutines/`suspend` semantic translation                               | No Scala 3 equivalent; open-ended continuation-passing-style transform                                                                 |
| Kotlin Multiplatform beyond the JVM `actual` target (JS/Native/`.klib`, Android `.aar`) | Kettle reads only the compiled JVM `actual` target, supported since v0.10 (KMP-01..07); `.klib` and `.aar` are tracked as KMP-08/KMP-09 |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, etc.) | Target `javac`-facing interop, not Scala 3                                                                                             |
| Context receivers / `Raise` DSL (v1 only)                               | Deferred to Phase 10 (CTXREC-01), not permanently excluded                                                                             |
| HKT emulation (`Kind<F, A>`)                                            | Historical pre-0.11 Arrow pattern, unused by current Arrow                                                                             |
| Scala 2 → TASTY generation                                              | Sequencing choice — Kotlin path ships first                                                                                            |
| Byte-for-bit Scala `lazy val` reconstruction                            | Plain forwarding getter/setter is functionally correct                                                                                 |
| Compiler contracts (`contracts { ... }`)                                | No Scala 3 equivalent; a pure Kotlin-compiler-internal smart-cast hint with zero bytecode representation                               |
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
*Updated: 2026-08-29 — post-v0.1 ad-hoc gap closure (no formal phase/requirement, milestone requirements now tracked
only here): FIDELITY-01 (named args) confirmed complete with zero production code; FIDELITY-01 (default argument values)
partially closed for the trailing-suffix case via real overloads forwarding to kotlinc's own `$default`
method; FUTURE-11 (functional interfaces / SAM conversion) confirmed complete with zero production code; FIDELITY-06 (
`internal` visibility) confirmed complete with zero production code — `KotlinToScala3Mapper` already filters every
declaration list to `PUBLIC` only, so an `internal` member was already fully absent from the emitted TASTY surface.*
*Updated: 2026-08-29 — FIDELITY-02 (operator overloading) shipped: `RuntimeBackingKind.OPERATOR_ALIAS` patches a real,
executable Scala-callable alias directly onto the real host class (an ordinary class member's own root class, or a plain
`object`'s/companion's facade), mirroring FIDELITY-01's `DEFAULT_FORWARD` structurally throughout.
`OperatorOverloadAcceptanceTest` (real kotlinc → real plugin → real scalac → real JVM, both matrix legs) surfaced two
real bugs beyond the already-committed model/mapper work: (1) a symbolic alias name needed
`scala.reflect.NameTransformer` encoding for the REAL JVM method Kettle emits (`$plus`, not the bare TASTY name
`+`) — real scalac's own backend applies this encoding at every call site regardless of where the method is defined; (2)
a prefix-unary alias (`unary_-`/`unary_+`/`unary_!`) needed `hasParamClause = false` (no parameter clause at all), not
the default `()`-clause every other Kotlin-derived member correctly carries — Scala 3's prefix-unary convention rejects
a paramful nullary method for bare `-a` syntax. Both fixed in the mapper/ runtime-backing layers this same session (
dd1e0a0's own model fields untouched). `get`/`invoke` both alias to
`apply` when unambiguous; a same-owner/same-signature collision between two aliases (e.g. `get` and `invoke` both
targeting `apply(Int)`) drops the later one as `MEMBER_NAME_COLLISION`, keeping the earlier — never aborts the module.
Facade/companion reachability (a plain `object`'s or companion's own `operator` member, e.g. a factory
`companion object { operator fun invoke(...) }`) was confirmed real by re-reading the mapper's own
`mapObjectDef`/`facadeForwarders` wiring, not assumed absent as this task's own prompt speculated.*
*Updated: 2026-08-29 — FIDELITY-05 (companion factory patterns) shipped, verifying it found and fixed two more real bugs
the same day: (1) a plain class's own companion object got no runtime backing at all (`allFor`'s new
`companionFacadeSpec`, a real, reproduced `NoSuchFieldError: MODULE$`); (2) `Scala3TastyEmitter.writeTo` silently
dropped every earlier spec's sidecar whenever two different-kind specs for one unit shared a `rootInternalName` — now
fixed by folding each spec's own `kind` into its sidecar filename unconditionally. A third, smaller bug found while
fixing (1): `ModuleFacadeRuntimeBacking`'s plain-forwarder body emission always read a companion host's singleton via
`GETSTATIC host.INSTANCE` (the plain-`object` shape), never checking `companionOuterInternalName`/
`companionFieldName` the way its sibling `CaseClassRuntimeBacking` already did — the new companion-facade spec was the
first caller to ever reach that branch with a companion host. All three fixed and covered by
`CompanionFactoryAcceptanceTest`, `RuntimeBackingSpecTest`, `ModuleFacadeRuntimeBackingTest`, and
`DefaultArgumentAcceptanceTest`'s extended `Box` fixture (real kotlinc → real plugin → real scalac → real JVM, both
matrix legs).*
*Updated: 2026-08-29 — FUTURE-07 (function literals with receiver) split into its functional half (row 6, now Complete)
and its DSL-ergonomics half (new row 24, still Deferred): Kotlin's own IR/JVM erasure represents
`Recv.(A) -> B` identically to `(Recv, A) -> B` (the receiver folded into the leading type-argument slot, zero runtime
distinction), so FIDELITY-07's generic `FunctionN` fix already covers real execution — a Scala caller just can't write
Kotlin's own implicit-receiver lambda-body sugar, which Scala 3 has no direct syntax for at all —
`FunctionLiteralWithReceiverAcceptanceTest`.*
*Updated: 2026-08-29 — FIDELITY-03 (nullable types) shipped: Scala 3's default (non-`-Yexplicit-nulls`) mode has no
type-level null tracking, so a reference type genuinely needs no `T | Null` distinction — the "undecided" framing this
row originally carried was itself the gap, not a real representability limit. Verifying it found and fixed a real,
separate correctness bug: a nullable Kotlin PRIMITIVE (`Int?`, `Boolean?`, ...) was pickled as the plain primitive (
`scala.Int`) instead of its real compiled boxed wrapper (`java.lang.Integer`) — fixed in
`Scala3TypeMapping` (`NULLABLE_PRIMITIVE_BOXES`, checked before the ordinary `BUILTINS` lookup, zero effect on the
non-nullable path) — `NullableTypeAcceptanceTest`, both matrix legs.*
*Updated: 2026-08-29 — FUTURE-08 (compiler contracts) reclassified from "Deferred (v2+)" to "Out of scope": a Kotlin
`contracts { ... }` block is a pure Kotlin-compiler-internal smart-cast hint with ZERO bytecode/TASTY representation of
any kind, and Scala 3 has no analogous callee-tells-caller's-flow-typer mechanism to target — this was never a real
v1-vs-v2 scope choice, matching FUTURE-03's own "no Scala 3 equivalent exists" framing. Documentation-only correction,
no code change.*
*Updated: 2026-08-29 — FUTURE-09 (`@DslMarker`) reclassified from "Deferred (v2+)" to "Out of scope": it restricts which
implicit receiver is visible in a nested Kotlin lambda-with-receiver block, purely at Kotlin compile time, but row 24 (
FUTURE-07's own residual finding) already establishes Scala 3 has no implicit-receiver-scoped lambda syntax for a Scala
caller to begin with — there is nothing on the Scala side for this marker to restrict. Documentation-only correction, no
code change.*
*Updated: 2026-08-29 — FUTURE-10 (callable/property references) split into its function-type half (row 19, now Complete)
and its reflective-handle half (new row 25, still Deferred): a Kotlin reference used where a function type is expected (
`val f: (Int) -> Int = ::square`) compiles to a synthetic `kotlin.jvm.functions.FunctionN`
class, the exact shape FIDELITY-07 already covers — the Scala caller's own syntax (an ordinary lambda) is unaffected by
whether the Kotlin side used a reference or a lambda internally. `KFunction`/`KProperty`'s own runtime introspection
API (`kotlin-reflect`) remains a genuinely separate, heavier mechanism, not attempted —
`CallableReferenceAcceptanceTest`, both matrix legs.*
*Updated: 2026-08-29 — FIDELITY-04 (delegated properties) partially shipped: a `val` delegated property (`by lazy`, a
custom delegate class) is now readable from Scala. Verification-first probe found a real gap, not a free win:
`PlainAccessorRuntimeBacking` assumed a class-body property's backing field is always named exactly the property name
(true for a trivial body property, false for a delegated one — `val x by lazy {...}` compiles a field literally named
`x$delegate`, holding the wrapped `Lazy<T>`, never a same-named `T`-typed field). Fixed by falling back to
`INVOKEVIRTUAL`ing the real JavaBean-style getter method (`getX()`) whenever no same-named field exists — a pure GETTER
fix, zero effect on the already-working case-class/trivial-body-property path. Investigating it surfaced a separate,
broader, NOT-yet-fixed gap (new row 26): `Scala3ValDef` carries no mutability flag at all, and `KPropertyDecl.isMutable`
(already extracted from Kotlin IR) is never read by `KotlinToScala3Mapper.mapProperty`, so EVERY class-body `var`
property — delegated or not — currently pickles as an immutable Scala `val`; a real Scala 3 consumer's assignment to
one fails to typecheck with `[E052] Reassignment to val`. Deliberately scoped out of this fix (needs a mutability flag
on the TASTY model, a real setter DEFDEF, and a setter runtime-backing forwarder) — `DelegatedPropertyAcceptanceTest`,
both matrix legs.*
*Updated: 2026-08-29 — `examples/feature-showcase/` added: a real, independently-buildable example (same
two-module shape as `examples/arrow-showcase`) demonstrating every ✅ Complete/🚧 Partial row of this file's Core
Shapes and Extended Fidelity tables in one place, real kotlinc → real Kettle plugin → real scalac → real JVM.
Building it (not merely typechecking it — the same discipline that found FIDELITY-09..13 building
`arrow-showcase`) surfaced two more real findings, neither tied to a single row:
- **Fixed the same day**: `RuntimeBackingSpec.facadeForwarders`'s ordinary passthrough-forwarder loop walked a
  default-forward/operator-alias `def`'s own SYNTHETIC entry too (its `defaultForward`/`operatorAlias` field
  non-null) — e.g. a top-level defaulted function's reduced-arity overload, or a companion's `invoke`→`apply`
  alias — always failing its own verify() check with a confusing "expected `Foo.apply`, but that host declares
  under 'apply': []" runtime-backing skip. Harmless in isolation (the correct forwarder, from the dedicated
  `defaultForwarders`/`operatorAliases` lists, still got built right after), but real signal noise in a build
  log, unnoticed because every prior acceptance test asserted on `out.kettleWarnings` (a different,
  compiler-plugin-side diagnostic channel) rather than `out.attribution.runtimeBacking.skipped` (this pass's
  own report) — a genuine test-coverage gap, not just a production one. Fixed by skipping any
  `defaultForward`/`operatorAlias`-carrying `def` in the ordinary forwarder loop; new regression assertions
  added to `DefaultArgumentAcceptanceTest`/`CompanionFactoryAcceptanceTest`. Both matrix legs, full five-module
  downstream gate green.
- **New row 27, still open**: Scala 3's own "Creator Applications" (bare `Foo(args)`, no `new`, for ANY class
  with a visible primary constructor) works for a Kettle-emitted NON-generic plain class but mis-infers the
  type argument for a Kettle-emitted GENERIC one (`Box(Circle(1.0))`: `Required: Nothing & Box#T`) — confirmed
  a genuine Kettle gap, not a Scala 3 limitation, by reproducing the identical native-Scala generic class
  constructing correctly bare with real, unmodified scalac. `new Box[Circle](...)` is the correct, always-safe
  workaround, used throughout the example; root cause not yet investigated.*
*Updated: 2026-08-29 — Row 26 (mutable class-body properties) shipped, same day as found: `Scala3ValDef` gained an
`isMutable` field, ground-truth measured against real scalac (`MutablePropertyGroundTruthTest`) — a class-body
`var x: T` pickles as a `MUTABLE`-flagged VALDEF plus a separate sibling `DEFDEF x_= (x$1: T): Unit` flagged both
`MUTABLE` and `FIELDaccessor`, which `Scala3TreePickler.mutableSetterDefDef` now reproduces. `PlainAccessorRuntimeBacking`
gained the write-side mirror of FIDELITY-04's own getter fallback: a same-named field first (`PUTFIELD`), then the
real JavaBean-style `setX(...)` method (`INVOKEVIRTUAL`) — covering a delegated `var` too, closing FIDELITY-04's own
open scope note as a bonus, confirmed by `MutablePropertyAcceptanceTest`'s own delegated-var case. One more real bug
found verifying it (the FIDELITY-02 pattern recurring on a new construct): the setter's real compiled JVM method name
is NameTransformer-encoded (`x_$eq`), not the bare `x_=` name TASTY itself carries — a real consumer's compiled call
site found `NoSuchMethodError: Counter.label_$eq(...)` against the FIRST version of this fix, which used the bare
name. `MutablePropertyAcceptanceTest`, `MutablePropertyGroundTruthTest`, both matrix legs, full five-module downstream
gate green. Row 12 (delegated properties) is now fully Complete as a direct consequence.*
*Updated: 2026-08-29 — row 27 re-scoped and root-caused, not fixed. Originally framed as pure "Creator
Applications" (bare `Foo(args)`) ergonomics; measured to be broader — real scalac cannot infer a Kettle-emitted
generic class's constructor type argument AT ALL, `new` or not (only `new Box[Circle](...)`, an explicit type
argument, works). Root cause: real scalac shares ONE symbol between a class's own type parameter and its primary
constructor's matching one (pickled as a `SHAREDtype` address back-reference); `Scala3TreePickler` instead writes
the constructor's own type parameter as a fresh, disconnected symbol — consistent with the pickler's own documented
"never do address bookkeeping" invariant, and proven fine for typechecking/execution generally, but not for
inference specifically. A real fix needs genuine cross-scope address-based symbol sharing, a real architectural
departure from that invariant — deliberately not attempted this pass. `GenericConstructorInferenceAcceptanceTest`
pins the current (broken) behavior with an explicit "if this now succeeds, update this row" note, both matrix legs,
so a future fix has a concrete target and this finding can't silently drift.*
*Updated: 2026-08-29 — FUTURE-01 (reified type parameters) investigated intending a quick "no direct TASTY analog"
documentation-only reclassification (the FUTURE-03/08/09 pattern); found instead that it was a real, previously
undocumented CORRECTNESS DEFECT, not merely an unimplemented feature: `UnsupportedConstruct.REIFIED_TYPE_PARAMETER`
existed in the model since Phase 8 but was never actually checked anywhere, so `inline fun <reified T>` was silently
mapped as an ordinary generic method — typechecking fine from a real Scala 3 consumer, then throwing
`InvocationTargetException` at runtime the moment it was actually called (measured directly: `className[String]()`
against a Kettle-emitted `inline fun <reified T> className(): String = T::class.java.simpleName`). Root cause:
reification is achieved ENTIRELY by kotlinc inlining the function's SOURCE at every call site; the function's own
separately-compiled fallback method (kept for Java interop) carries no runtime type info a Scala caller could ever
supply. Fixed: `KTypeParam.isReified` (threaded from `IrTypeParameter.isReified`) lets
`KotlinToScala3Mapper.mapFunction` refuse the whole function up front with a located, categorised warning, matching
the established skip-with-warning pattern — `ReifiedTypeParameterAcceptanceTest`, both matrix legs. Verifying against
real vendored Arrow found the SAME silent breakage in 9 real places (`Either.catchOrThrow`/`catch`,
`Option.filterIsInstance`, `Map.filterIsInstance`, `ErrorHandlers.catch` ×2, `Raise.recover`, `Raise.catch` ×2) — all
9 now correctly, diagnosably refused instead; `ARROW-COVERAGE-BASELINE.md`'s `unsupportedCount` rises 2 → 11
deliberately (documented there, not a regression). Row 2/FUTURE-01 reclassified `⛔` Out of scope: reification has no
Scala 3 equivalent, ever, matching FUTURE-03/08/09's own framing.*
*Updated: 2026-08-29 — FUTURE-05 (`@JvmInline value class`) investigated alongside FUTURE-01/reified in the same
session: a Kotlin function taking or returning a value class was silently mapped as an ordinary class reference,
typechecking fine from a real Scala 3 consumer and genuinely THROWING `InvocationTargetException` at runtime the
moment it was actually called. Measured root cause: a value class's real `<init>` is private/synthetic
(construction goes through a static `constructor-impl` factory instead), and any function taking one as a
parameter gets kotlinc's own undocumented internal name-mangling hash suffix on the real compiled method. Fixed:
`KTypeRef.isValueClass` lets `Scala3TypeMapping.unrepresentableReason` refuse every declaration referencing a
value-class type, with a located warning, instead of exposing a runtime trap — `ValueClassAcceptanceTest`, both
matrix legs. Full mangling/box-unbox support remains genuinely NOT attempted (row stays Deferred, not Complete) —
this fix is specifically the "safe vs. silently broken" correctness question, not new representability. FUTURE-06
(unsigned primitives) turns out to be covered by the SAME fix with zero additional code: `kotlin.UInt`/`ULong`/etc.
are themselves `@JvmInline value class`es, confirmed by direct measurement. Verifying against real vendored Arrow
found `arrow.core.NonEmptyList`/`NonEmptySet` used pervasively (111 real declarations previously silently broken,
now correctly refused) — see `ARROW-COVERAGE-BASELINE.md`'s own dated entry for the full account.*
*Updated: 2026-08-30 — **Phase 11 (Retroactive Formalization & Row 27 Spike) closed; zero production code changed
across the entire phase.** Two halves:*
*(a) **v0.2 formalization.** The 2026-08-29 post-v0.1 gap-closure work is now tracked v0.2 scope as
FIDELITY-01a/02/03/04/05/06/14 and FUTURE-07/10/11 in `.planning/REQUIREMENTS.md` (all `[x]` Validated), each
re-verified rung-3 on BOTH matrix legs (`./gradlew build --continue` green on 3.3.8 and 3.8.4 run sequentially;
both `examples/feature-showcase` and `examples/arrow-showcase` rebuilt — not typechecked — clean on the 3.3.8
consumer leg via `run.sh` and the 3.8.4 leg via `scala-cli --scala 3.8.4`; a named green acceptance test per ID
on each leg). Three concrete test-hardening deltas landed in 11-01: (1) every one of the ten formalization
acceptance tests now asserts `out.attribution.runtimeBacking.skipped.isEmpty()` alongside
`out.kettleWarnings.isEmpty()` at every fixture-emission site — the diagnostic channel the
`RuntimeBackingSpec.facadeForwarders` bug hid in, previously asserted by only 2 of 10; (2) row 22 / FIDELITY-02
broadened from 4 exercised operators to 9 — added `minus`/`times`/`unaryPlus`/`not` (unary_bang convention) plus
the distinct `set`→`update` index-assignment path; (3) row 8 / FIDELITY-03 now asserts a Kotlin `Int?` return
arrives as runtime class `java.lang.Integer` directly rather than through a string coercion; and row 12 /
FIDELITY-04's `var`-delegated half is now proven inside `DelegatedPropertyAcceptanceTest`'s own self-contained
`setValue`/`getValue` read-then-reassign case rather than split across two files.*
*(b) **Row 27 spike (GENINFER-01).** Verdict = **GO** — full detail in
`.planning/milestones/v0.2-phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md`. Backed by
`Row27GroundTruthTest` (permanent, MEASUREMENT ONLY — cross-scope type-parameter byte dumps for `Box[T]` and
`Pair[A, B]`, green on 3.3.8 and 3.8.4 independently), a throwaway-branch prototype validated by the full
both-legs gate + `TastyQueryReadBackTest` + flipped PINNED acceptance assertions, and a measured
named-tripwire regression list (0 newly-red tests, 0 golden-byte movement). The pre-spike hypothesis was
corrected: real scalac writes a FRESH primary-constructor `TYPEPARAM` + `TYPEREFdirect` (the existing 08-06
DEFDEF-local `Picked`/`Patch`/`resolvePatches` mechanism), NOT the cross-scope `SHAREDtype` back-reference the
research and the row-27 KDoc assumed — so the Phase 16 fix is a ~53-line DEFDEF-local change, smaller and safer
than the roadmap assumed. Per-leg inference-acceptance answer: on 3.3.8 **yes**, on 3.8.4 **yes**. **No
production pickler code changed** (`Scala3TreePickler.kt` / `Scala3TypeMapping.kt` byte-identical to pre-spike;
prototype branch `spike/row-27-shared-typeparam` deleted). Row 27 stays 🔭 Deferred with GENINFER-02 now scoped
for Phase 16 from this verdict; the generic data-class companion `apply` already infers on the unmodified
baseline (both legs), so the defect is `primaryConstructor`-specific.*
*Maintain alongside this file's own conventions — update when a gap is closed or new scope is added. v0.1's
REQUIREMENTS.md was archived to `.planning/milestones/v0.1-REQUIREMENTS.md`; no fresh milestone requirements file exists
yet, so this document is the sole tracker for post-v0.1 gap-closure work until `/gsd:new-milestone` runs.*
*Updated: 2026-08-31 — Phase 12 (Type Aliases & Interface Delegation) closed: TYPEALIAS-01, TYPEALIAS-02, DELEG-01
Validated in `.planning/REQUIREMENTS.md`, backed by the full both-legs gate (`./gradlew build --continue` green
sequentially on 3.3.8 and 3.8.4) and all four showcase rebuilds (`examples/feature-showcase/run.sh`,
`examples/arrow-showcase/run.sh`, and both `scala-cli --scala 3.8.4` consumer runs) — not just typechecked. New
rows 28 (type aliases) and 29 (interface delegation) added above, plus matching Extended Fidelity rows. **Type
aliases (12-01/12-02):** a package-level monomorphic `type Name = Box` pickles as a bare `TYPEDEF` (no `TEMPLATE`)
inside the file's `<Base>$package$` module-class `TEMPLATE` (`TypeAliasGroundTruthTest`, ground truth, both legs);
`KTypeAliasDecl` + `KFileDecl.topLevelTypeAliases` + `IrModuleExtractor`'s `is IrTypeAlias` arm (replacing the
prior silent `else -> Unit` drop) + `KotlinToScala3Mapper.mapTypeAlias` route the alias onto the `$package`
module's `typeAliases`, reusing the pre-existing `Scala3TreePickler.typeAlias()` verbatim — `Scala3TreePickler.kt`
byte-identical to its pre-Phase-12 state. Real scalac resolves the emitted alias transparently: nameable in a
called consumer signature, through `summon[Mirror.ProductOf[Alias]]`, and through `case Box(v)` pattern matching,
each proven by real JVM execution under `-Werror` (`TypeAliasAcceptanceTest`); a `typealias Handler = (Int) ->
String` is usable as an ordinary Scala function value via Scala 3's own SAM conversion of
`kotlin.jvm.functions.Function1`, with no different consumer syntax than the non-aliased type. A generic alias is
refused with a located, categorized diagnostic (the type-lambda TASTY gap Kettle doesn't attempt), propagating
`Scala3TypeMapping`'s underlying unrepresentable-target reason verbatim for a bad-target alias; alias cycles need
no Kettle-side handling at all — kotlinc's own frontend rejects `typealias A = B; typealias B = A` before IR is
ever built. Verifying against real vendored Arrow found 6 generic typealiases (`Atomic`, `EitherNel`, `IorNel`,
`Nel`, `Effect`, `EagerEffect`) that were previously silently dropped and are now correctly, diagnosably refused —
`ARROW-COVERAGE-BASELINE.md`'s `unsupportedCount` deliberately bumped 122→128. **Interface delegation (12-01):**
measured to need ZERO Kettle production code — kotlinc's `DELEGATED_MEMBER` forwarders (`find`/`getCount`/
`getCursor`/`setCursor` on `class Store : Repo by b`) are ordinary `public` methods carrying neither
`ACC_SYNTHETIC` nor `ACC_BRIDGE`, passing `IrModuleExtractor.isEligibleMember()` unchanged exactly like any other
member; the synthetic `$$delegate_0` field holding the backing instance is an `IrField`, dropped by the
extractor's `else -> Unit` arm and confirmed absent from every emitted `.tasty` by a raw ASCII-byte scan
(`InterfaceDelegationProbeTest`). `InterfaceDelegationAcceptanceTest` proves DELEG-01's "full surface" by real JVM
execution on both legs: a delegated method (`store.find(7)` → `"row7"`), a delegated `val` (`store.count` →
`3`), a delegated `var` read AND written through its forwarders (`0` → write `9` → re-read `9`, proving the
setter forwards too, not just the getter), and a `Store` accepted wherever a `Repo` is expected. **Deferred out of
Phase 12** (found while proving DELEG-01, not before): the monomorphic generic-supertype case (`class GStore :
GRepo<Int> by b`) — real scalac cannot unpickle Kettle's emitted TASTY for it (`scala.MatchError: 162`,
`APPLIEDtpt`, while unpickling `GStore`/`GBacking`); Kettle's `Scala3TreePickler` emits an applied *class-path
mixin parent* inside-out (`IDENTtpt name APPLIEDtpt(...)` rather than the measured `APPLIEDtpt(IDENTtpt name,
args)`). This is a latent, pre-existing pickler gap affecting ANY `class X : SomeInterface<Concrete>`, not
introduced by Phase 12 and not limited to delegation — deliberately not fixed here, per the phase's premise of not
touching the risky pickler surface; tracked as a new open finding, not a Phase 12 requirement. Also still
deferred (v2+, unchanged from `REQUIREMENTS.md`): generic `typealias` (needs type-lambda TASTY); diamond
delegation with conflicting forwarders; `by` to a generic interface with variance conflicts. Full detail in
`.planning/milestones/v0.2-phases/12-type-aliases-interface-delegation/12-01-SUMMARY.md`, `12-02-SUMMARY.md`, and
`12-03-SUMMARY.md`.*
*Updated: 2026-09-03 — Phase 13 (Inner Classes) closed: INNER-01 Validated in `.planning/REQUIREMENTS.md`, backed
by the full both-legs gate (`./gradlew build --continue` green sequentially on 3.3.8 and 3.8.4, 0 failures) and all
four showcase rebuilds (`examples/feature-showcase/run.sh`, `examples/arrow-showcase/run.sh`, and both `scala-cli
--scala 3.8.4` consumer runs). New row 30 (inner classes) added above. **Inner classes (13-01/13-02/13-03),
"Option B":** measured (13-01, `InnerClassGroundTruthTest`/`InnerClassIrProbeTest`) that a Kotlin `inner class`'s
real `<init>` takes the outer instance as an ordinary LEADING constructor argument on the JVM (`Outer$Inner`,
never a path-dependent prefix) — the same shape real scalac uses for a native Scala inner class — so the fix folds
that outer `DispatchReceiver` into `primaryConstructorParams` at extraction time (`IrModuleExtractor` reads
`irClass.isInner`, a collision-safe `OUTER_BASE_NAME`) exactly like the pre-existing extension-receiver fold,
letting `KotlinToScala3Mapper`, `Scala3TreePickler`, and runtime-backing reuse existing machinery completely
unchanged — `Scala3TreePickler.kt` byte-identical to its pre-Phase-13 state, confirmed by `git diff --stat`.
`KotlinToScala3Mapper` gains an inner-class branch placed BEFORE the existing nested-class/`Either.Left`
companion-member routing (unregressed, reconfirmed by the mandatory `NestedClassShapeAcceptanceTest`/
`ArrowEitherAcceptanceTest`/`ArrowIorAcceptanceTest`/`NestedSubtypeAcceptanceTest` re-run on both legs), refusing
every sub-case not attempted (generic outer, `inner data class`, multi-level nesting, `inner` in a
companion/`object`) with a located, categorized `INNER_CLASS` diagnostic surfaced through kotlinc's own message
collector — never silently dropped, never aborting the module. `InnerClassShapeAcceptanceTest` (13-02) proved real
scalac resolves the emitted shape at compile time (`new Outer.Inner(o, 5)` compiles under `-Werror`; omitting the
outer argument fails to compile — the compile-time replacement for the pre-fix silent wrong-arity
`NoSuchMethodError`); `InnerClassAcceptanceTest` (13-03) closes INNER-01 itself by real JVM execution on both legs,
reading both outer and inner state back from a correctly-wired instance. **Found during the closing full-gate
run:** `InnerClassIrProbeTest`'s 13-01-pinned "no fixture produces a diagnostic" assertion had gone stale the
moment 13-02 gave the generic-outer refusal a real located diagnostic — fixed by asserting no diagnostic for the
two supported shapes and a required diagnostic for the refused one, matched by fully-qualified name (the bare
`"Inner"` needle otherwise false-positived as a substring of `"GInner"`'s own diagnostic). Deferred (v2+, unchanged
from `REQUIREMENTS.md`): full path-dependent `inner class` (`val i = new o.Inner(...)` via `SELECTtpt`);
multi-level nested `inner`; `inner` in a companion/`object`. Full detail in
`.planning/milestones/v0.2-phases/13-inner-classes/13-01-SUMMARY.md`, `13-02-SUMMARY.md`, and `13-03-SUMMARY.md`.*
*Updated: 2026-09-03 — Phase 14 (Default Argument Values, Full) closed: DEFARG-01, DEFARG-02, DEFARG-03 Validated
(fast leg) in `.planning/REQUIREMENTS.md`. **Per `.planning/STATE.md`'s "v0.2 Phases 14-17 — fast-leg-only
execution" policy** (locked user decision, 2026-09-03, to speed up the remainder of the milestone), this tick is
**provisional on FAST-LEG evidence only** (`-PscalaTestVersion=3.8.4`); the 3.3.8 leg is deferred to Phase 18
(Milestone Validation), which becomes the single both-legs gate for everything Phases 14-17 ship. Evidence gathered
by 14-05: the mandatory regression guard (`DefaultArgumentGroundTruthTest` — the Phase 11 FIDELITY-01a ABI freeze —
plus `Scala3TreePicklerTest`'s golden bytes, `CaseClassGroundTruthTest`, `NestedClassShapeAcceptanceTest`,
`TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`,
`ArrowOptionAcceptanceTest`, `ARROW-COVERAGE-BASELINE.md`) green with `--rerun` on the fast leg and confirmed
byte-identical / unmoved on disk throughout the whole phase; `DefaultArgumentAcceptanceTest`'s diff since
pre-Phase-14 (commit `eed70ac`) reviewed line by line — only 14-02's planned extension (new `tag` fixture, four new
positive tests, the non-trailing test renamed from a negative to a positive assertion, KDoc updated), with
`invokeObjectMethod`/`-Werror`/`runtimeBacking.skipped` counts unchanged (2/2/3) and `must NOT compile` now `0`
(the planned inversion landed). `./gradlew build --continue -PscalaTestVersion=3.8.4` green (BUILD SUCCESSFUL,
1118 tests across all 6 modules); every Phase-14 test class independently re-run with `--rerun` and confirmed
green: `ConstructorDefaultGroundTruthTest` (10), `DefaultArgumentAcceptanceTest` (10),
`DefaultArgumentCollisionAcceptanceTest` (3), `CopyPartialApplicationAcceptanceTest` (7),
`ConstructorDefaultAcceptanceTest` (7), `DefaultArgumentMappingTest` (6), `DataClassMappingTest` (14),
`ConstructorDefaultMappingTest` (6), `AuxConstructorGroundTruthTest` (6), `DefaultForwarderRuntimeBackingTest` (4),
`CaseClassRuntimeBackingTest` (15), `RuntimeBackingSpecTest` (42), `CtorDefaultForwarderRuntimeBackingTest` (4).
ROADMAP success criterion 4 (no `DefaultConstructorMarker`/int mask in Kettle's own emitted TASTY) is proven by a
real `TastyInspector`/tasty-query signature read-back, never a binary grep:
`ConstructorDefaultAcceptanceTest > the emitted TASTY contains no DefaultConstructorMarker and no int mask`, which
decodes every declared `<init>` term symbol's signature for `kettle.sample.Sized`/`Middle` and asserts neither the
substring `DefaultConstructorMarker` nor a parameter count exceeding the primary constructor's own arity; every
Phase-14 acceptance test (`DefaultArgumentAcceptanceTest`, `DefaultArgumentCollisionAcceptanceTest`,
`CopyPartialApplicationAcceptanceTest`, `ConstructorDefaultAcceptanceTest`) additionally asserts
`runtimeBacking.skipped` non-empty-checked (>= 1 occurrence each). All four showcases REBUILT (not typechecked) on
the 3.8.4 consumer leg: `examples/feature-showcase/run.sh`'s publish steps + `scala-cli run
scala-consumer/Main.scala --scala 3.8.4` (Main.scala pins 3.3.8 by its own `//> using scala` directive; the
explicit CLI flag overrides it) printed its full expected program output (`p1.copy(x = 10, y = p1.y) =
Point(x=10, y=4)`, `r.resize(newWidth = 10).area() = 50`, ... "Done."); same for
`examples/arrow-showcase` (`p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)`, the full Either/Option/Ior section,
... "Done."). Neither showcase source was edited (that is VALID-01, Phase 18). `Scala3TreePickler.kt` was **NOT**
modified by any of 14-01 through 14-04 — confirmed byte-identical on disk throughout the whole phase (`git status
--porcelain` clean every task) — Phase 14 stayed entirely inside its ROADMAP boundary of not touching the pickler.
**Measured ground truth (14-01, `ConstructorDefaultGroundTruthTest`/`AuxConstructorGroundTruthTest`, verbatim):**
kotlinc 2.4.0 compiles a defaulted constructor parameter exactly like a defaulted function — a synthetic second
`<init>` (e.g. `Sized`'s full sorted set `(II)V`, `(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V`) reached by
`INVOKESPECIAL`, never a static `<init>$default` (a JVM `<init>` can never be `INVOKESTATIC`d); marker FQN
`kotlin.jvm.internal.DefaultConstructorMarker`; the mask-bit convention for value-parameter index `i` is `1 shl i`
(non-trailing included); reflective construction of `Sized`'s marker+mask `<init>` with `(w=3, h=999 garbage,
mask=2, marker=null)` proved `area() == 15`, the REAL default, dummy ignored. A native Scala auxiliary constructor's
DEFDEF signature (params + flags, body excluded) is byte-identical to an ordinary method's modulo name/return-type
node, and carries no `STABLE` flag — the basis for `aux ctor route: methods-list`. **The three
`14-DEFARG-VERDICT.md` lines**: `ctor default abi: marker-mask`, `aux ctor route: methods-list`, `secondary ctor
scope: refuse`. **Executed acceptance values** (fast leg, 3.8.4): `middleDefault(1, 3)` = `middleDefault(a = 1, c =
3)` = `5`; `tag("a", "z")` = `"a-z"`; `clash(1,2,3,4) + clash(1,2,3)` (collision consumer) = `18`;
`Person("ann",30).copy(name="bob")` = `"bob:30"`, `.copy(age=31)` = `"ann:31"`, `.copy()` = `"ann:30|true"`;
`Point(1,2).copy(x=10)` = `"10:2"` while `Point(1,2).copy(y=20)` deliberately fails to compile (same-JVM-type
collision — both fields are `Int`, only the trailing drop survives, silently); `new Sized(3).area()` = `15`; `new
Middle(1, 3)` / `new Middle(a = 1, c = 3)` both = `5`; `new Point(1)` then `x + y` = `3`; `kettle.sample.Point(1)`
(companion-apply form, no `new`) fails to compile — a scoped, documented gap, not a regression.
**Deviations/deferrals carried forward, all previously found-and-fixed or found-and-documented by 14-01..14-04, not
new findings of this closing plan:** (1) DEFARG-01 and DEFARG-03 are both scoped to TOP-LEVEL classes only — a
nested data class (Arrow's own `Either.Left`/`Right`) keeps its single unchanged full-arity `copy`/`<init>`;
synthesizing more than one sibling of the same kind inside a nested class's TEMPLATE was found (14-03) to crash
real scalac's `patternMatcher` phase (`dotty.tools.dotc.core.MissingType` on the nested class's own
owner-qualified name), fixed by scoping down rather than chasing the pickler-level root cause — DEFARG-03 mirrors
the same scoping as a conservative, NOT re-measured precaution against the identical risk shape; (2) DEFARG-01's
`copy` overload collision filter is deliberately SILENT (no user declaration exists to refuse — contrast DEFARG-02's
diagnosed guard for a real Kotlin declaration); (3) DEFARG-02's shipped scope is exactly one non-trailing defaulted
parameter per call, by position or name; a defaulted parameter INSIDE the trailing run is covered by the trailing
overloads already, not a new sibling; abstract/extension/contextual functions stay excluded; an erased-signature
collision is refused with a located `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic (first-seen wins); (4)
DEFARG-03's secondary-constructor case is refused with a located `DEFAULT_ARGUMENT` diagnostic — a Kotlin secondary
constructor is entirely invisible to Kettle's pipeline today, so supporting its defaults would first require
representing/emitting the secondary constructor at all, beyond this phase's boundary; only the PRIMARY-constructor
case (`new Foo(1)`) ships, matching DEFARG-03's own requirement text and the INNER-01/Phase-13 precedent (a working
implementation or a safe, located refusal); (5) the companion-apply factory form (`Point(1)`, as opposed to `new
Point(1)`) is not extended with DEFARG-01-style reduced-arity overloads and stays a documented gap. Still deferred
v2+, unchanged: abstract/interface-member defaults; arbitrary-subset omission via true Scala default-getters (needs
an expression translator Phase 7 deliberately avoided). Full detail in
`.planning/milestones/v0.2-phases/14-default-argument-values-full/14-01-SUMMARY.md` through `14-05-SUMMARY.md`, and
`14-DEFARG-VERDICT.md`.*

*Updated: 2026-09-03 — Phase 15 (Complex Type-Parameter Bounds) closed; **BOUNDS-01 deferred to v2** (user
decision). What shipped: the `ANDtype` intersection-bound *emission*. `15-01` ground truth
(`IntersectionBoundGroundTruthTest`, both legs) measured real scalac's native `T <: A & B` shape and wrote
`15-ANDTYPE-VERDICT.md` (`andtype hi-position: other`, `andtype nesting: left-associative`). `15-02`
implemented it: `Scala3TypeParam.additionalUpperBounds` (additive, empty ⇒ byte-identical single-bound
path), `KotlinToScala3Mapper.mapTypeParam` builds the intersection instead of `refuse(MULTIPLE_UPPER_BOUNDS)`
(the parallel `typeParamIsMappable` size-cap relaxed too, or multi-bounded sealed children silently refuse),
one shared left-nested `andType`/`upperBoundTree` writer at all three type-param sites with **bare `TYPEREF`
operands** (a readback experiment found bare `ANDtype` is accepted in the `TYPEBOUNDStpt` slot too, so the
slot-dependent `APPLIEDtpt(scala.&)` fallback the verdict's Table A hedged on is not needed — one writer
suffices). `Scala3TreePickler.kt` +64 lines; three production files total (`Scala3Tree.kt`,
`KotlinToScala3Mapper.kt`, `Scala3TreePickler.kt`); all golden-byte / `TastyQueryReadBackTest` /
`MirrorAcceptanceTest` / `*GroundTruthTest` guards green and byte-unmoved; `IntersectionBoundShapeAcceptanceTest`
(211 lines) proves real scalac 3.8.4 unpickles the emitted `ANDtype` for a method- and class-level type
parameter under `-Werror`, with one-bound-only negative controls; the four stale `MULTIPLE_UPPER_BOUNDS`
refusal test sites flipped (reified-type-param substitute for the ones whose KDoc forbids deleting the
negative case). Fast-leg full gate green.
**Why BOUNDS-01 itself is deferred (not ticked):** the rung-3 *runtime* round-trip fails for the
requirement's own all-interface headline case (`where T : Comparable<T>, T : Serializable`) through a
Scala-side `new`. Kotlin erases a multi-interface bound to the FIRST declared bound; Scala's
`TypeErasure.erasedGlb` is commutative with a lexicographic full-name tie-break (`compiler/src/dotty/tools/
dotc/core/TypeErasure.scala`), so `Named & Aged` erases to `Aged` for scalac but `Named` for kotlinc — a
typechecked `new Pick[Person](p, p)` throws `NoSuchMethodError: Pick.<init>(Aged, Aged)` at runtime. This is
a language-level erasure divergence, not a Kettle bug, and emitted `ANDtype` operand order can't fix it
(`erasedGlb` is commutative). It DOES round-trip when ≥1 bound is a class (both compilers agree "classes ≤
traits") or when the value is produced by a Kotlin factory / passed positionally rather than `new`-ed in
Scala. Separately, Kettle's own `kettle-mapper/.../JvmErasure.descriptorOf` unconditionally erases a
`Scala3TypeRef.typeParam` to `Object` — so a *bounded* method type-param's module-facade forwarder descriptor
mismatches kotlinc's real (bound-erased) method and gets `runtimeBacking.skipped`. Both gaps → v2
(`REQUIREMENTS.md` § v2+). Also flagged (likely pre-existing, unrelated to `ANDtype`): an `abstract class`
used as a bound produced a corrupt `.tasty` (`open class` as a bound is fine). Full detail in
`.planning/milestones/v0.2-phases/15-complex-type-parameter-bounds/15-01-SUMMARY.md`, `15-02-SUMMARY.md`, `15-03-SUMMARY.md`,
and `15-ANDTYPE-VERDICT.md`.*

*Updated: 2026-09-03 — Phase 16 (Generic-Constructor Type Inference & F-Bounds) closed on FAST-LEG evidence,
per `.planning/STATE.md`'s "v0.2 Phases 14-17 — fast-leg-only execution" policy (locked user decision
2026-09-03). Row 27 flips from 🔭 Deferred to ✅ **Complete** — GENINFER-02 ONLY (constructor
type-argument inference against a single-type-parameter generic class; Box/Pair inference). **What shipped
(GENINFER-02):** real scalac pickles a generic class's primary constructor's type-parameter clause as a
`SHAREDtype` address back-reference to the SAME symbol its enclosing class's own type parameter already is;
`Scala3TreePickler.primaryConstructor` now returns `Picked` and pickles the primary constructor exactly like a
generic method — its own `patchScopeCounter` scope (`ctorTypeParamLabels`), each class type parameter
re-emitted as a FRESH labelled `TYPEPARAM` via `selfAwareConstructorLevelTypeParam`, value-parameter types via
a new `selfAwareCtorParamTpt` helper — the SECOND narrow DEFDEF-local address-bookkeeping exception,
structurally identical in kind to 08-06's (NOT the materially bigger cross-scope symbol-sharing departure row
27 originally assumed would be needed) — the ONE Invariant-1-adjacent change of the whole v0.2 milestone.
Executed values (fast leg, 3.8.4, `-Werror`): `new Box(Circle(1.0))` = `1.0`; bare `Box(Circle(1.0))` (Creator
Applications) = `1.0`; `Pair(Tag("k"), Circle(2.0))` (both type args inferred) = `"k:2.0"`; the explicit-type-
argument control `new Box[Circle](...)` unchanged = `1.0`. 0 existing golden-byte / `Row27GroundTruthTest` /
`TastyQueryReadBackTest` / `MirrorAcceptanceTest` / Arrow-suite movement — a new `GOLDEN_GENERIC_CTOR_ASTS` was
ADDED (a generic class with a `T`-typed ctor value parameter, the one shape the pre-existing golden never
covered), not edited into an existing golden. **What did NOT ship: BOUNDS-02, deferred to v2 IN FULL** — both
the class-level (`class Sorter<T : Comparable<T>>`) AND method-level (`fun <T : Comparable<T>> maxOf`) forms
are refused with a located `UnsupportedConstruct` diagnostic, not emitted, mirroring BOUNDS-01's own Phase-15
precedent. Two distinct root causes, neither touched by this phase: class-level hits a pre-existing
`classLevelTypeParam` tag-selection bug (writes `APPLIEDtpt`/162 where the semantic `APPLIEDtype`/161 is
required — `scala.MatchError: 162` at unpickle time; GENINFER-02's own pickler change incidentally stopped
this shape from THROWING at emit, a side effect, not a fix — a new `CLASS_LEVEL_APPLIED_FBOUND` mapper guard
now refuses it before it reaches the broken tag path); method-level hits Phase 15's own Problem B
(`JvmErasure` erasing a bounded method type-param to `Object` in the module-facade forwarder), refused by a
new `FBOUNDED_METHOD_TYPE_PARAMETER` mapper guard. See the multiple-upper-bounds row above and the new
f-bounded-type-parameter row (Extended Fidelity table) for the per-row detail. Also note: the STATE.md 12-03
open item (an applied class-path mixin parent hitting the identical `scala.MatchError: 162`) is the SAME
underlying `classLevelTypeParam` tag defect found here — generalized, not fixed, by Phase 16 (a mapper guard
refuses the broken shape instead of emitting it; the tag itself is deferred to v2). **Evidence**: full fast-leg
gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`, 1141 tests, 0 failures, 6 modules) plus the
complete mandatory regression guard re-run `--rerun` (33 test classes, 240 tests, 0 failures, byte-unmoved on
disk) plus both showcases rebuilt (not typechecked) clean on the 3.8.4 consumer leg —
`.planning/milestones/v0.2-phases/16-generic-constructor-type-inference-f-bounds/16-04-GATE-EVIDENCE.md`. **This tick is
FAST-LEG-PROVISIONAL**: the both-legs (3.3.8) confirmation of GENINFER-02 — full `./gradlew build` gate + the
full regression guard + both showcases on 3.3.8 — is explicitly flagged the **#1 Phase-18 item**, because
GENINFER-02 is the milestone's one Invariant-1-adjacent / pickler-symbol change and unambiguous regression
attribution is the whole reason Phase 16 was a dedicated, single-feature phase. Full detail:
`.planning/milestones/v0.2-phases/16-generic-constructor-type-inference-f-bounds/16-01-SUMMARY.md` through `16-04-SUMMARY.md`,
`16-PROTOTYPE-FINDINGS.md`, and `11-ROW-27-VERDICT.md`.*

*Updated: 2026-09-04 — Phase 17 (Value Classes & Unsigned Primitives) closed on FAST-LEG evidence, per
`.planning/STATE.md`'s "v0.2 Phases 14-17 — fast-leg-only execution" policy (locked user decision 2026-09-03).
**Ship-or-refuse fork outcome: FULL SHIP.** Extended Fidelity rows `@JvmInline value class` (FUTURE-05) and
Unsigned primitives (FUTURE-06), and JVM-Interop-Pain-Points rows 3 and 4, all move from 🔭 Deferred (v2+) to
✅ **Complete** (table-stakes pass-through) — updated IN PLACE, not duplicated. The "roughly N%" pain-points
figure is recomputed 73% (22/30) → **80% (24/30 Complete rows)** — a real, disclosed change.*

*Target-shape decision (`17-VALUE-CLASS-VERDICT.md`, measured 17-01, not re-litigated later): `target shape:
erase-everywhere`. A single-field `@JvmInline value class` over a primitive or `String` is erased EVERYWHERE
to its underlying type at the mapper's position-scoped `mapFunction` return + value-parameter sites — the
value-class name reaches emitted TASTY nowhere. **Rationale: zero `Scala3TreePickler` change.** The
alternative (`opaque type`, surfacing the name) would need genuinely new `OPAQUE` (tag 35) pickler support on
the milestone's last feature phase; `AnyVal` is strictly worse (Scala's own erasure/boxing rules to
reconcile with kotlinc's). `Scala3TreePickler.kt` was confirmed **byte-identical across the entire phase**
(17-01 → 17-04); last touched by 16-02.*

*Mangled-name resolution mechanism: kotlinc mangles a value-class-erased method to `<name>-<hash>` (the hash
keys off the erased value-class parameter shape, not the full descriptor — measured: `stretch`/`raw`/`asAny`
all share `-WBzxQrk`). `ModuleFacadeRuntimeBacking` resolves the real host method by scanning the compiled
`.class` for a member whose name starts `<name>-` and whose descriptor equals the already-erased forwarder
descriptor — exactly one match → emit `INVOKESTATIC`/`INVOKEVIRTUAL` on the resolved name; 0 or >1 →
`runtimeBacking.skipped += <located reason>`, never mis-emitted bytecode. `MANGLED_METHOD_HAS_UNMANGLED_BRIDGE
== false` for the fixtures — the scan is a clean single hit.*

*Real executed round-trip values (fast leg, 3.8.4, `-Werror` consumer): `raw(stretch(3.0)) == 6.0`,
`label(greet("bob")) == "hi bob"` (value class over `Double` / `String`); `addU(2,3) == 5`,
`wideU(2L,3L) == 5`, `byteU(7) == 7`, `shortU(9) == 9` (`UInt`/`ULong`/`UByte`/`UShort`). VALCLASS-02 rides
VALCLASS-01's erase+mangle mechanism UNCHANGED (`valclass-02 route: rides-01`) — the four stdlib unsigned
types carry `valueClassUnderlying == kotlin.Int/Long/Byte/Short` from IR and need no unsigned-specific path;
ONE narrow carve-out (`SANCTIONED_UNSIGNED_PRIMITIVES`) exempts exactly those four from the new interface-impl
guard, since they declare `Comparable<T>`. Unsigned values are the RAW round-trip bits only —
**unsigned-correct arithmetic (overflow, unsigned comparison / division) is permanently out of scope.***

*Guards added, each proven refused with a located `FUTURE-05` diagnostic by a real fixture (ROADMAP criterion
4): value class at a generic / nullable / `Any` / type-parameter position; **non-primitive underlying**
(`value class Names(val all: List<String>)`, the Arrow `NonEmptyList` shape); **nested value class**
(underlying itself a value class); **interface-implementing value class** (`Ordinal : Comparable<Ordinal>` —
`iface-impl guard: targeted`, reads `classSymbol.owner.superTypes`, a `17-CONTEXT.md` scope decision even
though 17-01 measured a direct-position `bumpOrdinal(o: Ordinal)` would functionally erase); **`kotlin.Result`**
(explicit named diagnostic, dotted-name matched). Also refused: a value-class-mangled fun with a Kotlin
default parameter (`<name>$default` is itself mangled); class-member / property / constructor-param positions
(`valclass scope: functions` — the `.class`-scan forwarder is `ModuleFacadeRuntimeBacking`-only for the
shipped tick). All of these remain deferred to v2.*

*Arrow baseline confirmation: `ARROW-COVERAGE-BASELINE.md`'s `@JvmInline value class` refusal row is
**106**, byte-unmoved (NOT 111 — Phase 16 / 16-03 re-categorized 5 `NonEmptyList` `compareTo`-shaped refusals
to `f-bounded method type parameter`; the plan's original text said 111, pre-Phase-16 stale). Real vendored
Arrow's pervasive `NonEmptyList` / `NonEmptySet` (both non-primitive-underlying `@JvmInline value class`es)
stay correctly refused by the underlying-type allowlist — the table-stakes erase does not reach them.*

*Deviations across the phase (all found-and-fixed or found-and-documented by 17-01..17-03, not new findings of
the closing plan): (17-02) `fun asAny(m: Meters): Any` was shipping and kotlinc BOXED the return — now
refused (`Any` / type-parameter return position); (17-03) the naive interface-impl guard also caught the four
unsigned primitives, breaking VALCLASS-02 — fixed with the `SANCTIONED_UNSIGNED_PRIMITIVES` carve-out; two
self-inflicted concurrent-`./gradlew` slips (17-01, 17-03), both caught and recovered with no corruption.*

*Evidence: full fast-leg gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`, BUILD SUCCESSFUL, 1194
tests across 6 modules, 0 failures) + every Phase-17 test class and the complete mandatory regression guard
re-run `--rerun` (26 classes, 209 tests, 0 failures, byte-unmoved on disk — incl. Phase 15's
`IntersectionBoundGroundTruthTest` / `ANDtype` and Phase 16's `Row27GroundTruthTest` /
`GenericConstructorInferenceAcceptanceTest`, both re-confirmed unmoved) + both showcases REBUILT (not
typechecked) clean on the 3.8.4 consumer leg —
`.planning/milestones/v0.2-phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md`. **This tick is
FAST-LEG-PROVISIONAL**: the both-legs (3.3.8) confirmation of VALCLASS-01/02 — full `./gradlew build` gate +
the full regression guard + both showcases on 3.3.8 — is batched into Phase 18 alongside DEFARG-01/02/03,
BOUNDS-01/02, and GENINFER-02. Full detail:
`.planning/milestones/v0.2-phases/17-value-classes-unsigned-primitives/17-01-SUMMARY.md` through `17-04-SUMMARY.md`,
`17-VALUE-CLASS-VERDICT.md`.*

*Updated: 2026-09-04 — Phase 18 (Milestone Validation) closed: v0.2 "Extended Kotlin Fidelity" SHIPPED.*
*The milestone's single both-legs gate ran: full `./gradlew build --continue` on 3.3.8 (the NEW
information — no phase had run this leg since Phase 13) and 3.8.4 (re-confirmation), the complete
mandatory regression guard (`--rerun`, byte-checked on disk) on both legs, and both `feature-showcase` and
`arrow-showcase` rebuilt (not typechecked) clean on both consumer legs — full verbatim evidence in
`.planning/milestones/v0.2-phases/18-milestone-validation/18-03-GATE-EVIDENCE.md`. Every "Fast-leg-provisional" /
"3.3.8 confirmation is a Phase-18 item" sentence added by Phases 14-17's own footers is now closed out:
DEFARG-01/02/03, GENINFER-02, and VALCLASS-01/02 are confirmed on BOTH matrix legs. `examples/feature-showcase`
now demonstrates every one of DEFARG-01/02/03, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01, and
GENINFER-02 with real `assert(...)` calls in `scala-consumer/Main.scala` (not just `println`), gated by a
non-zero exit on any wrong value, and both showcases are now wired into `.github/workflows/ci.yml`'s
matrixed build job. BOUNDS-01 and BOUNDS-02 remain deferred to v2, unchanged. The "roughly 80% (24/30
Complete rows)" pain-points figure is UNCHANGED by this phase — Phase 18 validates, it does not add new
construct coverage. v0.2 is complete: 22/22 tickable requirements Validated, 2 (BOUNDS-01/02) deferred to
v2.*

---

## Consumer-Side (v0.3)

**v0.3 "Consumer-Side TASTY Generation" — a Scala 3 project generates Kettle-quality TASTY from an
already-published, PLAIN Kotlin JVM artifact (`.class` + `kotlin-metadata-jvm` `@Metadata`), with NO
cooperation from the library's author and NO Kettle step in the Kotlin build.** Phases 19-24. All 22 v0.3
requirements Validated at Phase 24's close (2026-09-06) — see `.planning/REQUIREMENTS.md`'s own
Traceability table for the phase-by-phase mapping; this section is the construct-level companion, per this
file's own house style (Core Shapes / Extended Fidelity above).

| Requirement | Status | Evidence pointer |
|---|---|---|
| **CSPIKE-01** — go/adjust-scope verdict, both foundation blockers measured | ✅ Validated | `19-SPIKE-VERDICT.md` (verdict: GO) |
| **EXTRACT-01** — `@Metadata` declaration-surface reconstruction | ✅ Validated | `20-GATE-EVIDENCE.md` criterion 1 — `MetadataClassExtractor`/`MetadataModuleExtractor`/`MetadataMemberExtractor`/`MetadataTypeMapperImpl` |
| **EXTRACT-02** — JVM-level facts via ASM (`PermittedSubclasses` etc.) | ✅ Validated (PermittedSubclasses: captured, unconsumed — see the deferred note below) | `20-GATE-EVIDENCE.md` criterion 1 — `AsmClassFacts`/`JvmSignatureFacts` |
| **EXTRACT-03** — classpath-wide classifier resolver | ✅ Validated | `20-GATE-EVIDENCE.md` criterion 2 — `ClasspathIndex`/`ResolvedClassifier` |
| **EXTRACT-04** — metadata-version-skew lenient reading | ✅ Validated (both legs) | `22-GATE-EVIDENCE.md` criterion 3; re-exercised against a REAL second kotlinc major in `24-GATE-EVIDENCE.md` criterion 2 |
| **EXTRACT-05** — differential-equivalence oracle (IR path vs metadata path) | ✅ Validated | `20-GATE-EVIDENCE.md` criterion 4 — `KModuleNormalizer` + `DifferentialEquivalenceTest`; extended every phase since (`24-GATE-EVIDENCE.md` criterion 4: 5 classes, 19 tests, green both legs, zero divergence the whole milestone) |
| **EXTRACT-06** — `checkFrontendPurity` module-boundary tripwire | ✅ Validated | `20-GATE-EVIDENCE.md` criterion 5b; green every phase close through `24-GATE-EVIDENCE.md` |
| **DJAR-01** — derived-jar assembly (`.class` + `TASTY` attribute + `.tasty` + runtime-backing) | ✅ Validated (both legs) | `21-GATE-EVIDENCE.md` criterion 1 — `DerivedJarAssembler.assemble()` |
| **DJAR-02** — runtime-backing forwarders, zero `runtimeBacking.skipped` for shipped constructs | ✅ Validated (both legs) | `21-GATE-EVIDENCE.md` criterion 3 |
| **DJAR-03** — deterministic derived jar (byte-identical for byte-identical inputs) | ✅ Validated | `21-GATE-EVIDENCE.md` criteria 1 and 4 |
| **DJAR-04** — signed / multi-release jar hygiene | ✅ Validated (both legs, FULL support, not the refusal fallback) | `22-GATE-EVIDENCE.md` criterion 4 — `SignedJarHygiene.kt` + `MultiReleaseJarSupport.kt` |
| **DELIVER-01** — Gradle artifact-transform delivery, no manual step | ✅ Validated (both legs) | `23-GATE-EVIDENCE.md` criterion 1 — `KettleDerivedJarTransform` + `KettleConsumerGradlePlugin` |
| **DELIVER-02** — generated once, cached, invalidated correctly | ✅ Validated (both legs) | `23-GATE-EVIDENCE.md` criterion 2 — `ConsumerTransformCachingTest` |
| **DELIVER-03** — headless pipeline, independent of the Gradle plugin | ✅ Validated (both legs) | `23-GATE-EVIDENCE.md` criterion 3 — `checkConsumerPurity` |
| **CPARITY-01** — core v0.1 surface (classes/interfaces, variance, objects/companions, top-level defs) | ✅ Validated (both legs) | `20-GATE-EVIDENCE.md` criterion 3 — `CoreSurfaceProofTest` |
| **CPARITY-02** — data classes / enums | ✅ Validated (both legs) | `21-GATE-EVIDENCE.md` criterion 2 — `DataEnumSealedProofTest` |
| **CPARITY-03** — sealed hierarchies, exhaustiveness | ✅ Validated (both legs) | `21-GATE-EVIDENCE.md` criterion 2 — `DataEnumSealedProofTest` + `SealedRefusalTest` |
| **CPARITY-04** — extension functions + context parameters | ✅ Validated (both legs) | `22-GATE-EVIDENCE.md` criterion 1 |
| **CPARITY-05** — `scala.deriving.Mirror` derivation | ✅ Validated (both legs) | `22-GATE-EVIDENCE.md` criterion 2 — `MirrorFormalValidationTest` |
| **CPARITY-06** — v0.2 fidelity surface, additive, "refuse more, ship less" | ✅ Validated (both legs) | `24-GATE-EVIDENCE.md` criterion 3 + `24-REACH-LEDGER.md` (full per-construct table below) |
| **CVALID-01** — Arrow as its own real published jars, `-Werror` + execution, `-Ycheck` ≥1 leg | ✅ Validated (both legs, `-Ycheck:all` on BOTH legs) | `24-GATE-EVIDENCE.md` criterion 1 — `ArrowConsumerProofTest` (headless) + `ArrowTransformAcceptanceTest` (end-to-end via the real Gradle plugin) |
| **CVALID-02** — version-skew slice, two kotlinc majors, both legs + `-Ycheck` | ✅ Validated (both legs) | `24-GATE-EVIDENCE.md` criterion 2 — `VersionSkewConsumerProofTest` (a REAL kotlinc 1.9.25 vs the pinned 2.4.0) |

**Coverage: 22/22 v0.3 requirements Validated.** No v0.3 requirement deferred to v2 in full — the two
partials below are named, sub-item-level exceptions within an otherwise-Validated requirement (EXTRACT-02)
or a documented v0.2-boundary limitation orthogonal to any requirement's verdict.

### CPARITY-06 per-construct outcome (from `24-REACH-LEDGER.md`)

| # | v0.2 construct | Outcome | One-line evidence |
|---|---|---|---|
| 1 | Nullable types / nullable-primitive boxing | **SHIPPED** both legs | `new NullableHolder("abc", null)` → `3`; `firstNonBlank(null,"y")` → `"y"` |
| 2 | Class-member operators (`operator fun plus`) | **SHIPPED** both legs | `(Vec(1,1) + Vec(2,2)).x` → `3` |
| 3 | Delegated & mutable properties | **SHIPPED** both legs | `Config`: `"L1"` → `"L1\|9"` after `level_=(9)` |
| 4 | Companion factory methods | **SHIPPED** both legs | `Widget(5).id + Widget.blank().id` → `5` |
| 5 | Default arguments (shipped omission set) | **SHIPPED** both legs; 2 call shapes **REFUSED** (located, matches IR path's own v0.2 scoping) | `new Prefs()`/`("light")`/`("light",20)` → `"dark/14/false\|light/14/false\|light/20/false"` |
| 6 | `typealias` (monomorphic, incl. alias-to-nested-type) | **SHIPPED** both legs; generic alias **REFUSED** (matches IR path) | `greetByName("K").length` → `4`; `LeafAlias` pattern-match → `21` |
| 7 | Interface delegation | **SHIPPED** both legs, zero front-end code; generic-supertype case **REFUSED** (`APPLIEDtpt`/162, pre-existing) | `new CachingRepo(new InMemory).get("hello")` → `5` |
| 8 | Inner classes (single-level, non-generic outer) | **SHIPPED** both legs; generic-outer case **LOCATED SKIP** | `new Outer.Inner(o, 5).describe()` → `"x:5"` |
| 9 | `@JvmInline value class` + unsigned primitives (top-level-`fun` slice) | **SHIPPED** both legs; every deeper shape **REFUSED** (located `FUTURE-05`) | `render(mint(42L))` → `"user-42"`; `twice(21)` (UInt) → `42` |
| 10 | Generic-constructor type inference | **SHIPPED** in v0.2 (front-end-agnostic); `class X : Interface<Concrete>` residual **REFUSED** (asserted, not fixed) | `AppliedIntRepo : GRepo<Int>` fails loudly with the pre-existing `scala.MatchError: 162` |

**Verdict: "refuse more, ship less" — the pre-blessed CPARITY-06 close.** All 10 construct groups have a
SHIPPED slice, both legs; 1 LOCATED SKIP (generic-outer inner class); a bounded set of REFUSED cases, every
one a pre-existing v1 representability limit matching the IR-plugin path exactly (never a new gap
introduced by the consumer-side path). The `MetadataTypeMapper.classifierRef` dot-vs-`$` nested-classifier
gap (carried since Phase 20) is **CLOSED** (24-01), unblocking Arrow's own nested `Either.Left`/`Ior.Both`
shapes and the `LeafAlias = Tree.Leaf` alias-to-nested-type case above.

### EXTRACT-02 `PermittedSubclasses` — still-deferred, measured reason

`AsmClassFacts.permittedSubclassesOf` is proven never-throws but remains **captured, not consumed** by any
mapping logic — unchanged since Phase 20's own partial close. **Measured reason (24-RESEARCH.md §6,
re-confirmed at Phase 24's close):** the real published `arrow-core-jvm-2.2.3.jar` is **Java 8 bytecode
(class major 52)** — JEP 409 sealing (`PermittedSubclasses`) is only emitted by javac/kotlinc at
`-jvm-target 17+`, so Arrow's own real `sealed` hierarchies (`Option`/`Either`/`Ior`) carry **no
`PermittedSubclasses` attribute anywhere**; Kotlin `sealed` at JVM target 8 lives entirely in `@Metadata`,
which the front-end already reads faithfully (EXTRACT-01). No CVALID-01 construct and no CPARITY-06 reach
construct this milestone forces the assembler to consume or patch a real `PermittedSubclasses` attribute —
the Phase-21 consumer-path sealed fixture has no `object` subclass, and per 24-RESEARCH.md's own guidance a
bespoke jvm-21-sealed-`object` fixture was deliberately NOT built solely to close this partial, since a
sealed hierarchy with an `object` subclass is a v0.1 CPARITY-03 concern (already Validated for the
plain-class case), not a v0.2 CPARITY-06 reach item. Cleanly deferrable past v0.3; not a blocker for any
requirement's Validated status (EXTRACT-02 itself is Validated, with this sub-item named explicitly rather
than silently claimed closed — exactly as it was at Phase 20's own close).
