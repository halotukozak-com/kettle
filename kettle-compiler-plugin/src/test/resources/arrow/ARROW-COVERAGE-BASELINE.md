emittedTastyCount: 34
unsupportedCount: 128

| UnsupportedConstruct | count |
|---|---|
| applied generic type | 0 |
| higher-kinded type | 0 |
| Kotlin function type | 0 |
| nested class | 0 |
| nested-class type reference | 0 |
| method-level type parameter | 0 |
| unrepresentable context/Raise construct | 0 |
| suspend function | 0 |
| reified type parameter | 9 |
| @JvmInline value class | 111 |
| delegated property | 0 |
| default argument | 0 |
| operator overload | 0 |
| type alias | 6 |
| multiple upper bounds | 0 |
| declaration in the default (unnamed) package | 0 |
| name that is not a plain identifier | 0 |
| sealed hierarchy with an unemittable child | 2 |
| member name collision with a synthesized member | 0 |
| unsupported construct | 0 |

Measured (not estimated) on 2026-08-28 against the real vendored arrow-core 2.2.3 subset (08-01,
`ArrowSourceFixture`, 28 `.kt` files), through the real Kettle pipeline, on `-PscalaTestVersion=3.3.8`, AFTER
FIDELITY-07 was fixed the same day: `ArrowEmittedClasspath.output.files.count { it.endsWith(".tasty") }` is
36 (up from 29) and `ArrowEmittedClasspath.output.kettleWarnings.size` is 2 (down from 241).

**FIDELITY-07 fixed, 2026-08-28**: `Scala3TypeMapping.kt` now maps a Kotlin function type (`kotlin.FunctionN`,
the SOURCE-level marker with no real classfile) to the REAL `kotlin.jvm.functions.FunctionN` class instead of
refusing it — javap-verified that class declares exactly ONE abstract method (`invoke`), a genuine Single
Abstract Method (SAM) type, so a plain Scala 3 lambda literal converts to it directly with NO bridging code
anywhere in Kettle. The SAME session also found and fixed a second, closely related gap: `kotlin.collections`
interface types (`List`, `Set`, `Map`, `Collection`, `Iterable`, `Iterator`, and their `Mutable*` siblings) are
Kotlin-compiler-only SOURCE-level views that erase to the REAL `java.util.*` classes on the JVM — the exact
same shape of bug, now also fixed in `Scala3TypeMapping.kt`'s `BUILTINS` table. Together these closed 239 of
the 241 previously-measured refusals: every real Arrow higher-order member (`.map`, `.flatMap`, `.fold`,
`.filter`, `.mapLeft`, `Atomic.update`/`loop`/`tryUpdate`, `Iterable.flattenOrAccumulate`, `Ior.flatten`, and
more) is now representable and — proven with real execution, not just successful compilation, by
`FunctionTypeAcceptanceTest` (`kettle-compiler-plugin`) and `ArrowExtensionFunctionAcceptanceTest`'s own
`mapLeft` test — callable from a real Scala 3 consumer with an ordinary lambda literal.

**What this does NOT close**: `arrow.core.raise`'s own `Raise<E>.() -> A`-shaped members still need
CTXREC-01 (Kotlin context-receiver support, Phase 10) on top of FIDELITY-07's fix — a context-receiver-shaped
function type is architecturally distinct from a plain `kotlin.FunctionN`, not just another instance of the
same gap. `kotlin.Result`'s own JVM erasure (`Object`, not `Result`) surfaced as a new, narrower, unrelated
runtime-backing mismatch specific to Kotlin's inline value-class ABI — not attempted, out of scope for this
fix, and irrelevant to any currently-in-scope requirement (only reachable via the already-excluded `Raise`
surface).

**FUTURE-01 wired up, 2026-08-29 (deliberate rise: 2 → 11, NOT a regression)**: `reified type parameter`
(`UnsupportedConstruct.REIFIED_TYPE_PARAMETER`) existed in the model since Phase 8 but was NEVER actually
checked anywhere — every `inline fun <reified T>` in real Arrow was silently mapped as an ordinary generic
method, typechecking fine from a Scala 3 consumer but THROWING at runtime the moment one was actually called
(`InvocationTargetException`; root-caused and fixed the same day building `examples/feature-showcase`, see
`.planning/FEATURE-PARITY.md` FUTURE-01 and `ReifiedTypeParameterAcceptanceTest`). `KotlinToScala3Mapper.mapFunction`
now refuses these up front instead of silently exposing a runtime trap. Real vendored Arrow uses `reified` in 9
places: `Either.catchOrThrow`/`Either.catch`, `Option.filterIsInstance`, `Map.filterIsInstance`,
`ErrorHandlers.catch` (×2 overloads), `Raise.recover`, `Raise.catch` (×2 overloads) — all 9 were previously
silently broken for any real Scala consumer that called them, now correctly, diagnosably refused instead.
`emittedTastyCount` stays 36 (unchanged): these are function-level exclusions within units that still emit
`.tasty`, not whole-unit failures.

**FUTURE-05 wired up, 2026-08-29 (deliberate rise: 11 → 122, and emittedTastyCount DROP 36 → 33, NEITHER a
regression)**: `@JvmInline value class` (`UnsupportedConstruct.VALUE_CLASS`, new) — root-caused alongside
FUTURE-01 the same day. A Kotlin function taking or returning a value class was silently mapped as an ordinary
class reference, typechecking fine from a Scala 3 consumer and THROWING `InvocationTargetException` at runtime
(measured directly, see `.planning/FEATURE-PARITY.md` FUTURE-05 and `ValueClassAcceptanceTest`) — real cause:
a value class's real `<init>` is private/synthetic (construction goes through a static `constructor-impl`
factory instead), and any function taking one as a parameter gets kotlinc's own undocumented name-mangling
hash suffix on the real compiled method. `Scala3TypeMapping.unrepresentableReason` now refuses every
declaration that references a value class type instead of silently exposing a runtime trap. Real vendored
Arrow turned out to use `arrow.core.NonEmptyList`/`NonEmptySet` (both `@JvmInline value class`) PERVASIVELY —
111 real declarations across Either, Ior, NonEmptyList, map.kt and more were previously silently broken for
any real Scala consumer that called them, now correctly, diagnosably refused instead. `emittedTastyCount`
drops 36 → 33 as a direct, expected consequence: 3 whole source files' top-level surface turned out to be
ENTIRELY NonEmptyList/NonEmptySet-shaped, so their `$package` facade unit is no longer built at all
(`KotlinToScala3Mapper.mapFile` only creates one when at least one method or value survives mapping) — not a
silently-dropped file, a correctly-empty one.

**Phase 12 / TYPEALIAS-01/02, 2026-08-31 (deliberate rise: 122 → 128, emittedTastyCount 33 → 34, NEITHER a
regression)**: `type alias` (`UnsupportedConstruct.TYPE_ALIAS`) was in the model since Phase 8 but never
referenced — a top-level `typealias` was silently dropped by `IrModuleExtractor`'s `else -> Unit` arm and
never reached a point anything could refuse it. Phase 12 (12-02) un-drops it: a public top-level `typealias`
is now a `KTypeAliasDecl` on its `KFileDecl`, mapped by `KotlinToScala3Mapper.mapTypeAlias` onto the file's
`$package` module as a Scala 3 `type` alias. A GENERIC alias (`typealias N<T> = ...`) needs a Scala 3 type
lambda (`LAMBDAtpt`), whose TASTY shape Kettle has not measured, so it is now REFUSED with a located,
categorised diagnostic instead of vanishing. Real vendored Arrow declares 6 generic public typealiases —
`arrow.atomic.Atomic`, `arrow.core.EitherNel`, `arrow.core.IorNel`, `arrow.core.Nel`,
`arrow.core.raise.Effect`, `arrow.core.raise.EagerEffect` — each previously an invisible gap, now diagnosed.
`emittedTastyCount` rises 33 → 34: a source file whose only top-level declaration is a MONOMORPHIC typealias
now produces a `$package` unit that maps successfully, where before it emitted nothing.

**Remaining gap**:

1. **Sealed hierarchy with an unemittable child (2 of 122).** Both instances
   are `arrow.core.raise.RaiseCancellationException`'s own `@Child` list pointing at a non-public subclass
   (`NoTraceImpl`) Kettle cannot itself emit — SEALED-01's own registry category, already tracked, already
   diagnosable (Kettle emits `RaiseCancellationException` as an ordinary open type instead of a sealed one
   rather than silently mis-picturing its hierarchy). Closing this narrow case would mean either representing
   a non-public sealed-hierarchy member some other way, or accepting Kotlin's own visibility choice as a
   permanent, correctly-diagnosed limitation — it does not generalize.
2. **Reified type parameter (9 of 122).** FUTURE-01, reclassified `⛔` Out of scope in
   `.planning/FEATURE-PARITY.md` (2026-08-29, matching FUTURE-03/08/09's own precedent) — a pure
   Kotlin-compiler-internal mechanism (reification only happens via inlining Kotlin SOURCE at each call
   site); no Scala 3 caller can ever trigger that, so there is no representable runtime shape to emit,
   ever, regardless of future Kettle investment. Correctly, permanently out of reach — not a v1-vs-v2 gap.
3. **`@JvmInline value class` (111 of 122, effectively all of what remains).** FUTURE-05, `.planning/FEATURE-PARITY.md`
   — `arrow.core.NonEmptyList`/`NonEmptySet` are both value classes and appear pervasively throughout real
   Arrow's own API surface (parameters and return types across `Either`, `Ior`, `NonEmptyList` itself,
   `map.kt`, and more). Unlike reified generics, this is NOT permanently out of reach — full support (real
   name-mangling, `constructor-impl`/box-unbox awareness) is a genuine, tractable, but materially larger v2+
   feature, deliberately not attempted in the same pass as the correctness fix that makes this row
   diagnosable instead of silently broken.
4. **Every other category: 0.** Real Arrow's surface OTHERWISE remains fully representable by Kettle — the
   honest, durable answer to "how far is Kettle from full Arrow support" is "one structural edge case, one
   permanently-out-of-reach Kotlin-compiler-internal mechanism, and one real, tractable v2+ feature (value
   classes) that now-vs-before is CORRECTLY DIAGNOSED rather than silently broken — plus the separately-scoped
   `Raise`/context-receiver surface (Phase 10, since closed)".
