emittedTastyCount: 36
unsupportedCount: 2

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
| reified type parameter | 0 |
| delegated property | 0 |
| default argument | 0 |
| operator overload | 0 |
| type alias | 0 |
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

**Remaining gap, unchanged**:

1. **Sealed hierarchy with an unemittable child (2 of 2, effectively all of what remains).** Both instances
   are `arrow.core.raise.RaiseCancellationException`'s own `@Child` list pointing at a non-public subclass
   (`NoTraceImpl`) Kettle cannot itself emit — SEALED-01's own registry category, already tracked, already
   diagnosable (Kettle emits `RaiseCancellationException` as an ordinary open type instead of a sealed one
   rather than silently mis-picturing its hierarchy). Closing this narrow case would mean either representing
   a non-public sealed-hierarchy member some other way, or accepting Kotlin's own visibility choice as a
   permanent, correctly-diagnosed limitation — it does not generalize.
2. **Every other category: 0.** Real Arrow's surface is now fully representable by Kettle, function-typed
   members included — the honest, durable answer to "how far is Kettle from full Arrow support" narrowed from
   "one dominant, unfixed gap" to "one narrow, already-diagnosed edge case plus the separately-scoped
   `Raise`/context-receiver surface (Phase 10)".
