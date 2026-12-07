pin: 2.2.3:5b3db44c73ff1cda844e02828427b6b5b000fee4
emittedTastyCount: 39
unsupportedCount: 0

| UnsupportedConstruct                                               | count |
|--------------------------------------------------------------------|-------|
| nested-class type reference                                        | 0     |
| inner class                                                        | 0     |
| reified type parameter                                             | 0     |
| @JvmInline value class                                             | 0     |
| default argument                                                   | 0     |
| sealed hierarchy with an unemittable child                         | 0     |
| member name collision with a synthesized member                    | 0     |
| class-level applied type-parameter bound                           | 0     |
| f-bounded method type parameter                                    | 0     |

Measured (not estimated) on 2026-08-28 against the real pinned arrow-core 2.2.3 subset (`ArrowSourceFixture`, 28 `.kt` files), through the real Kettle pipeline, on `-PscalaTestVersion=3.3.8`, AFTER
The function-type mapping bug was fixed the same day: `ArrowEmittedClasspath.output.files.count { it.endsWith(".tasty") }` is
36 (up from 29) and `ArrowEmittedClasspath.output.kettleWarnings.size` is 2 (down from 241).

**Function-type mapping fixed, 2026-08-28**: `Scala3TypeMapping.kt` now maps a Kotlin function type (`kotlin.FunctionN`,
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
Kotlin context-receiver support on top of that fix — a context-receiver-shaped
function type is architecturally distinct from a plain `kotlin.FunctionN`, not just another instance of the
same gap. `kotlin.Result`'s own JVM erasure (`Object`, not `Result`) surfaced as a new, narrower, unrelated
runtime-backing mismatch specific to Kotlin's inline value-class ABI — not attempted, out of scope for this
fix, and irrelevant to any currently-in-scope requirement (only reachable via the already-excluded `Raise`
surface).

**Reified type parameter check wired up, 2026-08-29 (deliberate rise: 2 → 11, NOT a regression)**: `reified type parameter`
(`UnsupportedConstruct.REIFIED_TYPE_PARAMETER`) existed in the model early on but was NEVER actually
checked anywhere — every `inline fun <reified T>` in real Arrow was silently mapped as an ordinary generic
method, typechecking fine from a Scala 3 consumer but THROWING at runtime the moment one was actually called
(`InvocationTargetException`; root-caused and fixed the same day building `examples/feature-showcase`, see
`ReifiedTypeParameterAcceptanceTest`). `KotlinToScala3Mapper.mapFunction`
now refuses these up front instead of silently exposing a runtime trap. Real vendored Arrow uses `reified` in 9
places: `Either.catchOrThrow`/`Either.catch`, `Option.filterIsInstance`, `Map.filterIsInstance`,
`ErrorHandlers.catch` (×2 overloads), `Raise.recover`, `Raise.catch` (×2 overloads) — all 9 were previously
silently broken for any real Scala consumer that called them, now correctly, diagnosably refused instead.
`emittedTastyCount` stays 36 (unchanged): these are function-level exclusions within units that still emit
`.tasty`, not whole-unit failures.

**Value class check wired up, 2026-08-29 (deliberate rise: 11 → 122, and emittedTastyCount DROP 36 → 33, NEITHER a
regression)**: `@JvmInline value class` (`UnsupportedConstruct.VALUE_CLASS`, new) — root-caused alongside
the sibling bug the same day. A Kotlin function taking or returning a value class was silently mapped as an ordinary
class reference, typechecking fine from a Scala 3 consumer and THROWING `InvocationTargetException` at runtime (measured
directly, see `ValueClassAcceptanceTest`) — real cause:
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

**Type alias support, 2026-08-31 (deliberate rise: 122 → 128, emittedTastyCount 33 → 34, NEITHER a
regression)**: `type alias` was a registry entry (since removed) but never
referenced — a top-level `typealias` was silently dropped by `IrModuleExtractor`'s `else -> Unit` arm and
never reached a point anything could refuse it. That change un-drops it: a public top-level `typealias`
is now a `KTypeAliasDecl` on its `KFileDecl`, mapped by `KotlinToScala3Mapper.mapTypeAlias` onto the file's
`$package` module as a Scala 3 `type` alias. A GENERIC alias (`typealias N<T> = ...`) needs a Scala 3 type
lambda (`LAMBDAtpt`), whose TASTY shape Kettle has not measured, so it is now REFUSED with a located,
categorised diagnostic instead of vanishing. Real vendored Arrow declares 6 generic public typealiases —
`arrow.atomic.Atomic`, `arrow.core.EitherNel`, `arrow.core.IorNel`, `arrow.core.Nel`,
`arrow.core.raise.Effect`, `arrow.core.raise.EagerEffect` — each previously an invisible gap, now diagnosed.
`emittedTastyCount` rises 33 → 34: a source file whose only top-level declaration is a MONOMORPHIC typealias
now produces a `$package` unit that maps successfully, where before it emitted nothing.

**Method-level f-bound guard wired up, 2026-09-03 (deliberate rise: 128 → 132,
emittedTastyCount UNCHANGED at 34, NOT a regression)**: `f-bounded method type parameter`
(`UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER`, new) — `KotlinToScala3Mapper.mapTypeParam`'s new
`ownerIsMethod` self-reference guard refuses a method/extension-function type parameter whose own upper
bound transitively references itself (`<A : Comparable<A>>`), per the measured problem that `JvmErasure` erases the bounded type-param to `Object` in the module-facade
forwarder's descriptor, which no longer matches kotlinc's real, bound-erased method — the forwarder is
skipped and any real Scala consumer's call was previously silently broken at runtime (or, for these
extension-function cases, never even typechecked correctly against the wrong bound). Real vendored Arrow
declares 9 such f-bounded method type parameters: `Either.compareTo`, `Ior.compareTo`, `Iterable.compareTo`,
`Option.compareTo` (all `operator fun <A : Comparable<A>> ...compareTo`, 4 declarations, PREVIOUSLY
UNREFUSED — a genuinely new correctly-diagnosed gap), plus `NonEmptyList.compareTo`/`.minBy`/`.maxBy`/`.min`/`.max`
(5 declarations that were ALREADY refused before this guard, under `@JvmInline value class` — `NonEmptyList`
is itself a value class, so these methods' OTHER unrepresentable aspects were previously caught further
down the mapper; this guard now catches their f-bounded type parameter FIRST, at an earlier, more precise
stage, replacing that category's warning with this one for the same 5 declarations). Net effect: `@JvmInline
value class` drops 111 → 106 (-5, those 5 re-categorized, not newly fixed), `f-bounded method type parameter`
appears at 9 (new), for a net `unsupportedCount` rise of +4 (128 → 132) — exactly the 4 previously-silent
`compareTo` gaps now correctly, diagnosably refused instead. `emittedTastyCount` is unchanged: these are
function-level exclusions within units that still emit `.tasty`, matching the reified type parameter precedent, not
whole-unit failures. **`class-level applied type-parameter bound` (`UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND`,
new, count 0)**: real vendored Arrow declares no class-level applied f-bound (e.g. `class Sorter<T :
Comparable<T>>`), so this category is present in the table (documenting the registry entry exists) but
contributes zero to Arrow's own coverage.

**Cross-file toplevel merge, 2026-10-24 (emittedTastyCount DROP 34 → 33, NOT a regression)**:
The new `mergeCrossFileToplevelCollisions` mapper pass (added to unblock kotlinx-html's own
cross-file duplicate-toplevel collision) correctly co-locates every overload of a top-level name
declared by several files of one package into the one contributing `$package` facade — and Arrow's own
vendored `arrow.atomic` module turns out to have exactly this shape: `AtomicBoolean$package.tasty` and
`AtomicInt$package.tasty` both declared the same colliding top-level name, and the merge pass now correctly
consolidates them into one `Atomic$package.tasty` instead of emitting two separate, now-redundant units.
`emittedTastyCount` drops 34 → 33 as the direct, expected consequence — a correct consolidation of a
genuine pre-existing collision, not a lost declaration (`ArrowConsumerProofTest` confirms the merged
facade's own callable surface, including the `flatMap` bridge, is unchanged). Measured directly against
this baseline's own `arrow coverage does not regress()` check (`kettle-compiler-plugin`).

**Stale-row removal, 2026-10-26 (emittedTastyCount/unsupportedCount UNCHANGED at 33/132, NOT a regression)**:
an unrelated `chore(model)` commit landed on master between the fix commit and the tripwire-flip
commit, dropping six `UnsupportedConstruct` registry entries that had zero `refuse()` call sites left
(`KOTLIN_FUNCTION_TYPE`, `METHOD_TYPE_PARAMETER`, `SUSPEND_FUNCTION`, `DELEGATED_PROPERTY`,
`OPERATOR_OVERLOAD`, `MULTIPLE_UPPER_BOUNDS` — each already fully supported, per that commit's own message).
`arrow coverage does not regress()`'s own known-label check failed on HEAD because this file's table still
named all six, each already at count 0. A stash-style re-proof (re-running the same test with the
two fixed files reverted to their pre-fix state, on top of the same HEAD otherwise) reproduced the
identical failure, confirming the trailing-block-overload fix is not the cause. The six
zero-valued rows are removed here; every remaining row's own count, and both headline totals, are
unchanged (removed rows contributed zero to the sum either way).

**Remaining gap**:

1. **Sealed hierarchy with an unemittable child (2 of 122).** Both instances
   are `arrow.core.raise.RaiseCancellationException`'s own `@Child` list pointing at a non-public subclass
   (`NoTraceImpl`) Kettle cannot itself emit — its own registry category, already tracked, already
   diagnosable (Kettle emits `RaiseCancellationException` as an ordinary open type instead of a sealed one
   rather than silently mis-picturing its hierarchy). Closing this narrow case would mean either representing
   a non-public sealed-hierarchy member some other way, or accepting Kotlin's own visibility choice as a
   permanent, correctly-diagnosed limitation — it does not generalize.
2. **Reified type parameter (9 of 122).** Out of scope — a pure
   Kotlin-compiler-internal mechanism (reification only happens via inlining Kotlin SOURCE at each call
   site); no Scala 3 caller can ever trigger that, so there is no representable runtime shape to emit,
   ever, regardless of future Kettle investment. Correctly, permanently out of reach — not a v1-vs-v2 gap.
3. **`@JvmInline value class` (111 of 122, effectively all of what remains).** `arrow.core.NonEmptyList`/`NonEmptySet` are both value classes and appear pervasively throughout real
   Arrow's own API surface (parameters and return types across `Either`, `Ior`, `NonEmptyList` itself,
   `map.kt`, and more). Unlike reified generics, this is NOT permanently out of reach — full support (real
   name-mangling, `constructor-impl`/box-unbox awareness) is a genuine, tractable, but materially larger v2+
   feature, deliberately not attempted in the same pass as the correctness fix that makes this row
   diagnosable instead of silently broken.
4. **Every other category: 0.** Real Arrow's surface OTHERWISE remains fully representable by Kettle — the
   honest, durable answer to "how far is Kettle from full Arrow support" is "one structural edge case, one
   permanently-out-of-reach Kotlin-compiler-internal mechanism, and one real, tractable v2+ feature (value
   classes) that now-vs-before is CORRECTLY DIAGNOSED rather than silently broken — plus the separately-scoped
   `Raise`/context-receiver surface (since closed)".

**Re-measured 2026-11-12 after the unsupported-construct lifts (deliberate fall: 132 -> 116, emittedTastyCount 33 -> 34, NOT a regression)**: `type alias` (6) and
`applied generic type` (0) left the enum, the f-bounded method type parameter refusals (9) no longer occur, and
`sealed hierarchy with an unemittable child` fell 2 -> 1 (`RaiseCancellationException` is lifted). `@JvmInline value class` reads 105 because the
generic aliases `Nel`, `EitherNel` and `IorNel` are now refused for their `NonEmptyList` target; the 102 value-class declaration and member refusals are
unchanged, so no Arrow value class was un-refused. `member name collision with a synthesized member` is the single `arrow.core.raise.merge` duplicate
across `Raise.kt` files, present before the lifts too. The per-construct rows list exactly the 15 current `UnsupportedConstruct` labels and sum to
`unsupportedCount` (9 + 105 + 1 + 1 = 116).

**Re-measured 2026-11-18 on the raw upstream sources fetched at the pin (emittedTastyCount 34 -> 39, unsupportedCount 116 -> 50)**: the sources are
no longer a vendored copy but the unmodified upstream files at commit `5b3db44c73ff1cda844e02828427b6b5b000fee4`, so the `pin:` line above ties these numbers to that commit and
`ArrowModuleCompileSmokeTest` fails when it differs from `kettleArrowPin`. The same pipeline run over the previously vendored (reformatted) copy gives the identical
39 emitted and 50 refusals, so the change comes from earlier mapper fixes (for example, generic value classes are derivable now) that had not been written into this file, not from the
switch to raw upstream. Per-construct rows: reified type parameter 9, `@JvmInline value class` 40, sealed hierarchy with an unemittable child 1, member name
collision 0, every other row 0; they sum to `unsupportedCount` (9 + 40 + 1 = 50).

**Re-measured 2026-12-04 (unsupportedCount 50 -> 1, emittedTastyCount unchanged at 39)**: the pipeline run over the same 28 files at the same pin now reports a single refusal,
`ErrorHandlers.catch` (reified type parameter, `ErrorHandlers.kt:88`). The 40 `@JvmInline value class` refusals and the sealed-hierarchy refusal are gone, and the other eight reified
declarations no longer refuse. The per-construct rows sum to `unsupportedCount` (1).

**Suspend lambda in a cloned scope, 2026-12-04 (unsupportedCount 1 -> 0, emittedTastyCount unchanged at 39)**: the scan accepts a suspend lambda that kotlinc compiles into a `SuspendLambda` class of
the host's own, as the derived-jar front end already did, so `ErrorHandlers.catch` (reified `T : Throwable`, a `crossinline` suspend lambda, `ErrorHandlers.kt:88`) derives a `ClassTag` variant.
No row remains.
