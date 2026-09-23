# Pitfalls Research: Kotlin Suspend-Function ABI Support (v1.7)

**Domain:** Adding `suspend fun` / CPS-ABI mapping to Kettle's two-front-end (Kotlin-IR compiler plugin +
consumer-side metadata/ASM reader) → shared `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` pipeline,
plus a new `kettle-runtime` bridge module.
**Researched:** 2026-09-23
**Confidence:** MEDIUM-HIGH overall — the JVM/CPS ABI facts are HIGH confidence (JetBrains's own
`coroutines-codegen.md` internal doc, `kotlinlang.org` API docs, real `TastyFormat.scala` bytes read
from this machine's own cached `tasty-core_3` sources jar, and this project's own source code read
directly). The *architectural risk analysis* connecting those facts to Kettle's specific two-front-end
shape is this researcher's own synthesis — MEDIUM confidence, flagged per-item below, and every synthesis
item names the concrete ground-truth measurement that would raise it to HIGH before implementation.

## Critical Pitfalls

### Pitfall 1: Assuming ABI shape varies with tail-call optimization or "does this function ever suspend"

**What goes wrong:**
An implementer builds detection logic (in the IR front-end, the metadata front-end, or the mapper) that
tries to determine whether a given `suspend fun` "really" suspends or is tail-call-optimized, and lets that
determination change the EMITTED Scala 3 signature — e.g. skipping the `Continuation` parameter or using a
plain (non-union) return type for functions that "provably never suspend."

**Why it happens:**
Kotlin's own backend genuinely DOES two different things internally for tail-call-optimized suspend
functions (no continuation class, no state machine, near-zero-cost dispatch) vs. state-machine ones — it's
natural to assume this internal difference leaks into the external, callable JVM signature, especially
right after this project's own A1 tag-confusion family taught the lesson "the same source construct can
pickle differently depending on position."

**How to avoid:**
It does NOT leak. JetBrains's own `coroutines-codegen.md` states this explicitly: "no difference in
external method signatures between functions that provably never suspend versus those that do... the
bytecode signature remains consistent." EVERY suspend function — tail-call-optimized or not, ultimately
synchronous or not — compiles to `fun f(..., $completion: Continuation<T>): Any?` at the JVM boundary. Apply
ONE mechanical transformation rule (append `Continuation[T]` as the last parameter, erase return to
`T | COROUTINE_SUSPENDED`) unconditionally to every `isSuspend` declaration; do not special-case based on
suspend-point analysis. This matches the milestone's own "Level 1... mapped mechanically" scope framing —
the mechanical-mapping choice is *correct*, not a simplification to later revisit.

**Warning signs:**
Any code path that inspects a suspend function's *body* (call graph, suspension-point analysis, tail-call
detection) to decide the *signature* to emit is over-engineering against a distinction that provably does
not exist at the ABI level.

**Phase to address:** Ground-truth research/spike phase, before any mapper code is written — a single
written verdict line ("ABI shape is suspend-point-shape-invariant, confirmed by both a synchronous-fast-path
and a real-suspend fixture compiling to byte-identical descriptors") is enough to close this permanently, in
the same style as this project's own `*-VERDICT.md` convention.

---

### Pitfall 2: Treating "which Kotlin compiler version" as the real ABI-drift risk surface

**What goes wrong:**
Effort goes into defending against subtle Continuation-position/return-type drift across Kotlin 1.9.25 →
2.4.0 (this project's own real tested matrix), when the actual historical breaking change in this exact
ABI shape happened *outside* that range and has a different, easily-detectable signature.

**Why it happens:**
"ABI drift across compiler versions" sounds like a spectrum-of-subtle-differences problem, prompting
version-range-conditional logic in the mapper. The real history is closer to a step function.

**How to avoid:**
The one confirmed, real breaking change in this ABI's history is the "experimental coroutines" era
(`kotlin.coroutines.experimental.*`, Kotlin 1.1–1.2, opt-in `-Xcoroutines=enable`) vs. "release coroutines"
(`kotlin.coroutines.*`, stable since 1.3, experimental support dropped entirely in 1.6). That's a full
PACKAGE rename, not a subtle shape change. Coroutines are listed among Kotlin's stable, backward-compatible
components since 1.3 — inside this project's actual 1.9.25–2.4.0 matrix, the core
`(..., Continuation<T>): Any?` shape is HIGH-confidence stable. The one thing genuinely worth a defensive
check: when either front-end reads a `Continuation`-typed reference (IR type or `@Metadata`/ASM-read
descriptor), verify its package is `kotlin.coroutines.Continuation`, not
`kotlin.coroutines.experimental.Continuation` — if the latter ever appears (an ancient dependency, or a
`.klib`/multiplatform artifact somehow in scope), REFUSE with a located diagnostic rather than silently
emitting a broken facade. Don't build compiler-*version*-range conditionals; build a package-*identity*
guard instead, which is cheap and catches the one real historical break directly.

**Warning signs:** Any `if (kotlinVersion >= X)` branching around suspend-function mapping is a smell — the
real invariant to check is the Continuation type's fully-qualified name, not a version number.

**Phase to address:** Front-end detection phase (wiring `isSuspend`) — add the package-identity guard
alongside the `isSuspend` read itself, as a one-line refuse-with-diagnostic, not a separate phase.

---

### Pitfall 3: Assuming either front-end observes the real, post-transform compiled ABI "for free"

**What goes wrong:**
An implementer assumes the metadata/consumer front-end (which already reads real compiled `.class` bytecode
via ASM for other purposes — erased descriptors, mangled names, per `EXTRACT-02`) will "just see" the real
`(..., Continuation<T>): Any?` descriptor for a suspend function the same way it sees other JVM-level facts,
while the IR/compiler-plugin front-end is the only one that has to predict it. Both assumptions are wrong in
different ways, and treating them as parallel is the actual mistake.

**Why it happens:**
The milestone context itself frames the asymmetry as "IR before transform" vs. "bytecode after transform,"
which is true for *what the two front-ends' underlying data sources represent overall*, but is misleading
for suspend functions specifically: Kotlin's own `@Metadata` (`KmFunction`) does NOT carry the
Continuation-appended, `Any?`-returning shape — WebSearch-verified across multiple independent sources
(kotlinlang.org's own `kotlinx-metadata-jvm` docs discussion, and a real Spring Framework engineering PR
that explicitly had to hard-code "a suspend function always compiles to a JVM method whose last parameter
is `kotlin.coroutines.Continuation`" as a fact NOT derivable from `KmFunction.valueParameters`/`returnType`
alone). `KmFunction` reflects the *declared, Kotlin-source-level* signature (real parameter list, real
return type `T`, `isSuspend = true` as a separate flag) for BOTH front-ends' underlying data — MEDIUM
confidence (WebSearch-verified, not independently confirmed against this project's own
`kotlin-metadata-jvm` dependency by direct inspection during this research pass).

**How to avoid:**
Neither front-end gets the real ABI shape from its "natural" reader (`IrSimpleFunction` / `KmFunction`) —
both must apply the SAME mechanical transformation rule described in Pitfall 1. The genuine asymmetry is in
how EASILY each front-end can obtain independent ground truth to verify that rule against:
- The **metadata/consumer front-end already has ASM access to the real, already-compiled `.class` file** in
  production code (not just tests) — it can read the REAL compiled method descriptor
  (`(I...)Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`) directly via ASM instead of re-deriving it,
  the same way it already resolves other JVM-only facts. Consider making this front-end's suspend-function
  handling READ the real descriptor as its primary source of truth rather than deriving it mechanically —
  this gives it free protection against any unanticipated interaction (e.g. with value-class parameter
  mangling) that the mechanical rule might get subtly wrong.
- The **IR/compiler-plugin front-end has no such option in production code** — it runs before the JVM
  backend's coroutine-lowering phase, so it cannot read its own eventual compiled output at extraction time.
  It must derive the ABI mechanically and earn confidence entirely through up-front ground-truth testing.
  BUT the SAME Gradle build that runs the plugin also eventually produces the real compiled `.class` file
  (that IS the point of the compiler-plugin path) — so a TEST (not production code) can compile a real
  suspend-fn fixture and javap/ASM-read the actual post-build output as an oracle, cross-checked against
  what the plugin's IR-extraction-time prediction would emit. This is exactly this project's own established
  "Ground-truth freeze tests" pattern (`*IrProbeTest`/`*GroundTruthTest`, precedent: `EXT-01`, `CTXREC-01`)
  applied to a new construct — write it BEFORE the mapper implementation, not after.

**Warning signs:** A plan that says "the metadata front-end mechanically derives the suspend ABI the same
way the IR front-end does" without discussing why it wouldn't just read ASM directly is leaving free
ground-truth on the table. A plan that treats the IR front-end's mechanical derivation as low-risk because
"the metadata front-end will catch it" is wrong — they're not cross-validating each other; they're two
independent predictions unless a test explicitly wires one against real compiled output.

**Phase to address:** Ground-truth research/spike phase for the IR side (a same-build javap/ASM oracle
test); front-end detection/mapping implementation phase for the metadata side (design decision: read ASM
directly vs. derive mechanically, made explicitly, not by default).

---

### Pitfall 4: Scope-boundary confusion between suspend function *declarations* and suspend function *types*

**What goes wrong:**
Real-world validation (this project always validates against real libraries, per its own retrospective
pattern) surfaces a Kotlin API like `fun registerCallback(cb: suspend () -> Unit)` or
`fun onEach(action: suspend (T) -> Unit): Flow<T>` — a suspend function TYPE used as a parameter — and
someone either (a) tries to make Level 1's mechanical mapping cover it, discovering mid-implementation that
it's an entirely different transformation, or (b) it silently falls through the existing
`KOTLIN_FUNCTION_TYPE`/`FunctionN` mapping (already shipped, FIDELITY-07) with the `suspend` modifier
silently dropped — the exact "silent, unsound pass-through" bug class this milestone exists to eliminate,
just for a different construct than the one in scope.

**Why it happens:**
"Suspend function support" reads as one feature; it's actually two structurally unrelated ones. A `suspend
fun` DECLARATION gets its OWN signature transformed (Pitfall 1's rule). A suspend function TYPE used as a
value/parameter (`suspend (T) -> R`) is a completely different mechanism — Kotlin represents it as a regular
`FunctionN`-family SAM type with the Continuation folded into ITS invoke signature, unrelated to whether the
declaring function itself is marked `isSuspend`. This milestone's target scope (per PROJECT.md: "any plain
`suspend fun`... mapped mechanically") is explicitly about declarations, but nothing stops a real library's
higher-order-function surface from being the first thing a validation pass hits.

**How to avoid:**
Explicitly scope-fence this at spec time: Level 1 covers `IrSimpleFunction.isSuspend`/`KmFunction.isSuspend`
DECLARATIONS only. Any parameter/property/return whose TYPE is a suspend function type (not the declaring
function itself) should hit the EXISTING `KOTLIN_FUNCTION_TYPE` refusal/mapping path, and that path should
be checked (not assumed) to still correctly refuse — or correctly ignore — a `suspend`-flagged function type
rather than mapping it as if `suspend` weren't present. Write one throwaway fixture with a suspend-typed
higher-order parameter early (research/spike stage) specifically to confirm this boundary behaves as
intended, not because it's in scope to fix, but because it's the single most likely thing to be
mis-triaged as "this milestone's bug" mid-implementation otherwise.

**Warning signs:** A real-library validation fixture that has `suspend (...) -> ...`-typed parameters
(common in Kotlin idioms — Ktor routing handlers, coroutine callback APIs) failing or silently mis-deriving,
being investigated as a Level-1 regression instead of a separately-scoped, pre-existing
`KOTLIN_FUNCTION_TYPE` gap.

**Phase to address:** Research/spike phase (define + fixture the boundary); validation/E2E phase (confirm a
real library's suspend-typed higher-order surface degrades the SAME way it did before this milestone, no
worse).

---

### Pitfall 5: Compounding-feature interactions not independently ground-truthed

**What goes wrong:**
The mapper/emitter correctly handles a bare `suspend fun f(x: Int): String`, but silently mis-emits (wrong
parameter order, wrong descriptor) for `suspend fun`s that ALSO use context parameters (`CTXREC-01`),
default arguments (`DEFAULTBRIDGE-01`'s `$default` bridge convention), an extension receiver (`EXT-01`), or
a `@JvmInline value class` parameter (`VALCLASS-01`/mangled names) — each of which already independently
reorders or injects synthetic parameters into the real compiled signature, and each of which required its
OWN dedicated ground-truth measurement phase when it shipped.

**Why it happens:**
Every one of those four features was hard-won, one at a time, over four separate milestones (v1.0's
CTXREC-01, v1.1's EXT-01/value-class work, v1.5's DEFAULTBRIDGE-01) — this project's own history is direct
evidence that "two independently-correct features composed" is exactly where this codebase's bugs have
repeatedly lived (A5/COMPANION, A6/LENS, A7/FBOUND, A10/AppliedIntRepo were all found via real-library
composition, not isolated construct testing). There is no reason to expect suspend + any of these four to be
exempt, and Kotlin's own compiler applies the Continuation-append transformation as the LAST step of
backend lowering — meaning it has to interact with whatever synthetic parameters the OTHER four features
already injected, in an order this project has never had to reason about before.

**How to avoid:**
Do not assume "Level 1... arbitrary plain suspend fun" implicitly means "suspend fun with no other advanced
feature." Make the scope decision EXPLICIT: either (a) ground-truth-measure each real combination
(suspend+context-param, suspend+default-arg, suspend+extension-receiver, suspend+value-class-param) before
claiming it's covered by "arbitrary," each via its own small fixture + javap/ASM real-descriptor read, same
discipline as the standalone case; or (b) explicitly REFUSE combinations not yet measured, with a located
diagnostic naming the specific unsupported combination — this project's own precedented, user-blessed
"refuse more, ship less" pattern (v1.1, v1.2 CPARITY-06) — rather than letting the mechanical rule apply
blindly to a combination nobody checked. Silent wrong-order emission is strictly worse than a clean refusal;
a `suspend fun` with default arguments is a genuinely common real-world Kotlin shape (many public APIs use
both), so this is not a hypothetical edge case to defer casually.

**Warning signs:** A real-library validation target (per this project's own "just try it" gap-finding
pattern) has a `suspend fun` with a default parameter or an extension receiver, and it's the FIRST time
that combination is exercised — treat this as an expected, not surprising, finding.

**Phase to address:** Ground-truth research phase (measure each combination or explicitly descope it);
mapper implementation phase (refuse un-measured combinations with a named diagnostic, not silence).

---

### Pitfall 6: `resumeWith` failure-path mishandling in the `kettle-runtime` `Future` bridge

**What goes wrong:**
`kettle-runtime`'s `Future`-based adapter is built assuming the only two outcomes of calling a derived
suspend facade are "returned synchronously" (fast path) and "returned `COROUTINE_SUSPENDED`, later resumed
successfully" — and the bridge's own `Continuation` implementation's `resumeWith` only handles the success
case, silently swallowing, misrepresenting, or crashing on an asynchronous FAILURE delivered later via
`Continuation.resumeWith(Result.failure(throwable))`.

**Why it happens:**
Kotlin's own CPS protocol genuinely has three outcomes for a suspending call, not two: synchronous success,
synchronous throw (an ordinary JVM exception propagating out of the direct call before any suspension —
easy to get right, it's just a normal `try`/`catch`), and asynchronous failure (the callee suspends,
returns `COROUTINE_SUSPENDED`, and LATER calls `resumeWith(Result.failure(...))` — possibly from a
completely different thread, arbitrarily later). `Continuation<T>.resumeWith` takes a `kotlin.Result<T>`,
not a bare `T` — a bridge that pattern-matches only on the success branch of that `Result` (or assumes
`resumeWith` is only ever called with success because "that's the happy path being tested") will not surface
the failure at all, or will surface it as a wrong/generic error once the direct-call exception handler is no
longer on the stack to catch it.

**How to avoid:**
`kettle-runtime`'s `Continuation[T]` implementation backing the `Future` adapter must handle BOTH branches
of the real `kotlin.Result<T>` explicitly: `isSuccess` → `Promise.success(value)`,
`isFailure`/`exceptionOrNull()` → `Promise.failure(throwable)`. The synchronous-throw path (an exception
raised before ever suspending) is separate and needs its own `try`/`catch` around the direct call itself,
since that exception surfaces as an ordinary JVM throw on the calling thread, not via `resumeWith` at all.
Test both explicitly, with real fixtures (see Pitfall 10) — a fixture that suspends and then resumes with a
thrown exception on a background thread is the one this project has the least precedent handling (nothing
in Kettle's existing test suite exercises cross-thread, later-delivered failures).

**Warning signs:** A `kettle-runtime` test suite with only "suspends and succeeds later" and "returns
synchronously" cases, no "suspends and FAILS later" case, is missing a real, common, and Kotlin-idiomatic
outcome (e.g. any suspend function wrapping a network/IO call).

**Phase to address:** `kettle-runtime` implementation phase; validation/E2E phase (a real vendored fixture
that suspends then fails asynchronously, per Pitfall 10's mechanism).

---

### Pitfall 7: Sentinel-comparison and sentinel-binding correctness

**What goes wrong:**
Two related but distinct bugs: (a) `kettle-runtime` re-implements `COROUTINE_SUSPENDED` as its own new
singleton (e.g. a Scala `case object`) instead of binding the REAL Kotlin runtime singleton, breaking
reference identity against what real compiled suspend functions actually return; (b) even when correctly
bound, the binding accesses it the wrong way — as a raw static field read — when the real compiled access
path is a synthetic Kotlin top-level-property ACCESSOR METHOD.

**Why it happens:**
(a) is an easy trap for anyone designing the Scala-side API in isolation without checking the real Kotlin
runtime class first — "the sentinel" sounds like something to model freshly in idiomatic Scala. (b) happens
because `COROUTINE_SUSPENDED` is declared as a Kotlin top-level `val` in `kotlin.coroutines.intrinsics`, and
Kotlin's own convention (which this project already has extensive, correct experience with — every
top-level Kotlin `val`/`fun` compiles to a static member of a synthesized file-facade class) compiles it to
a call like `kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()` (WebSearch-verified,
MEDIUM confidence — consistent with, but not independently re-derived from, this project's own established
top-level-property-facade handling), NOT a directly-readable public static field. A hand-written binding
that assumes `GETSTATIC` on some `COROUTINE_SUSPENDED` field will not link.

**How to avoid:**
Bind `kettle-runtime`'s sentinel reference to the REAL class, via the real accessor, ground-truthed with
`javap`/reflection against the actual `kotlin-stdlib` jar on the classpath (same discipline as every other
new-shape measurement this project does) rather than assumed. Once correctly bound to the real singleton,
reference-identity comparison is automatically correct for free: `COROUTINE_SUSPENDED` is a plain Kotlin
`object`/`val` with no custom `equals`, so default `Any`/`Object` equality (which both Kotlin's `==` and
Scala's default `==`/`equals` fall back to for a type with no overridden `equals`) IS reference identity —
there is no live bug here IF the binding itself is correct, but this is exactly the kind of correctness
that's easy to assume rather than verify with a real "is this really the same object" identity-preserving
test.

**Warning signs:** Any `kettle-runtime` source that defines its own `object`/value for
`COROUTINE_SUSPENDED` rather than importing/binding the real `kotlin.coroutines.intrinsics` one is the bug,
full stop — check for this specifically during code review, since it will compile and even superficially
"work" in a same-JVM unit test that never crosses a real compiled suspend-function boundary.

**Phase to address:** `kettle-runtime` implementation phase — a single `javap`-backed ground-truth check
before writing the binding; a reference-identity assertion test (`theSentinel eq
IntrinsicsKt.getCOROUTINE_SUSPENDED()` or equivalent) as a permanent regression pin.

---

### Pitfall 8: Double-resume and cross-thread safety in the bridge's `Continuation` implementation

**What goes wrong:**
Kotlin's `Continuation` contract forbids calling `resumeWith` more than once, but does NOT enforce this at
the type level — it's a documented, caller-trusted invariant. A misbehaving or unusual real-world suspend
function (or, more mundanely, a test double written while validating this milestone) that calls
`resumeWith` twice will make `kettle-runtime`'s bridge either throw an uncaught exception on a background
thread (if backed by a `scala.concurrent.Promise`, whose `complete`/`success`/`failure` throw
`IllegalStateException` on an already-completed promise) or silently corrupt state (if backed by a naive
mutable var).

**Why it happens:**
`resumeWith` can legitimately be called from an arbitrary later thread (a `java.util.Timer` thread, an
executor thread, anything the suspending function's own internals chose) — this is normal, not exceptional,
CPS behavior, and it's exactly why `kettle-runtime`'s bridge exists (to make that asynchronous callback
ergonomically consumable as a `Future`). The failure mode isn't the cross-thread call itself (Scala's
`Promise` is already thread-safe for that); it's an UNCAUGHT exception surfacing on a thread the calling
Scala code has no visibility into or control over if `resumeWith` is ever invoked more than once by a buggy
callee.

**How to avoid:**
Use `scala.concurrent.Promise` (already thread-safe for the legitimate single-completion case) and
explicitly decide, up front, what happens on a double-`resumeWith`: swallow-and-log (defensive, matches "a
well-behaved suspend fun never does this, so this is belt-and-suspenders") vs. let it propagate loudly. Pick
deliberately rather than by accident of whichever `Promise` method happens to throw. Document the choice —
this is exactly the kind of "looks done but isn't" gap that a happy-path-only test suite will never surface.

**Warning signs:** A `kettle-runtime` `Continuation` implementation with no explicit handling for
"`resumeWith` called when already completed" — check by grep for `Promise.complete`/`.success`/`.failure`
calls with no surrounding `Try`/`isCompleted` guard.

**Phase to address:** `kettle-runtime` implementation phase.

---

### Pitfall 9: Forced-boxing/erasure-descriptor mismatch for suspend-function return types

**What goes wrong:**
Kettle's derived TASTY/classfile-backing for a suspend function's return type does NOT force the JVM
descriptor to `Ljava/lang/Object;` for every case — e.g. it reuses whatever generic erasure logic already
exists for a primitive-returning method elsewhere in the mapper (which might correctly emit an unboxed `I`
descriptor for an ordinary, non-suspend `Int`-returning method), producing a facade/forwarder whose
descriptor does not match the REAL compiled Kotlin method, which unconditionally boxes and returns
`Ljava/lang/Object;` for EVERY suspend function regardless of declared return type (because the function
must be able to return the `COROUTINE_SUSPENDED` object reference too).

**Why it happens:**
This is structurally the SAME bug class this project has hit repeatedly and already has a name for:
`COMPANION-01/02`, `FBOUND-01`, and `A10` (`AppliedIntRepo`'s `NoSuchMethodError`) were all real,
independently-discovered `NoSuchMethodError`/`VerifyError` bugs caused by Kettle's own erasure/
descriptor-computation logic (`JvmErasure`, `RuntimeBackingSpec`) not matching the REAL compiled descriptor
in some special-cased position. Suspend-function return types are a textbook new instance of "the JVM
descriptor Kettle should compute is NOT simply the erasure of the Kotlin declared type" — it's always
`Object`, unconditionally, a rule with no precedent elsewhere in this codebase's existing erasure logic
(which generally tries to preserve primitive-ness where the real bytecode does too).

**How to avoid:**
Explicitly special-case suspend-function return-type erasure in whatever code computes forwarder/facade
descriptors (`JvmErasure` and any `RuntimeBackingSpec` path that touches a suspend member): ALWAYS
`Ljava/lang/Object;`, never the primitive/specific descriptor of the declared return type, regardless of
what T is. Add a dedicated regression fixture with a PRIMITIVE-returning suspend function (e.g. `suspend fun
answer(): Int`) specifically because primitive-return cases are exactly where a "preserve primitive-ness"
default would silently produce the wrong descriptor — this is the single highest-value fixture to add given
this project's own bug history.

**Warning signs:** A `NoSuchMethodError`/`VerifyError` on JVM execution of a primitive-returning suspend
function facade specifically (while a `String`/reference-returning one works) is the exact symptom this
project has seen before under a different name; treat it as a strong signal this bucket recurred, not a
one-off.

**Phase to address:** Mapper/emitter implementation phase — one dedicated primitive-return fixture,
proven via real JVM execution (this project's own rung-3 bar), not typecheck-only.

---

### Pitfall 10: Over- or under-applying the A1 "semantic flag" TASTY-emission lesson to the new union type

**What goes wrong:**
Two opposite mistakes, both plausible given this project's very recent, very expensive A1 tag-confusion
history (`APPLIEDtpt`/162 vs `APPLIEDtype`/161, a full dedicated milestone phase, v1.4 Phase 34.1): (a)
assuming `ORtype` needs the SAME tree-tag/semantic-tag split that `APPLIEDtype`/`APPLIEDtpt` needed, and
burning research time hunting for a non-existent `ORtpt` opcode; or (b) over-correcting the other way —
assuming OR/AND types are simple enough to need NO position-sensitive handling at all, and not checking
whether the union's own OPERANDS (in particular, `COROUTINE_SUSPENDED`'s own type reference, a stable
singleton-object path) still need correct semantic-vs-tree-position handling where THEY are nested.

**Why it happens:**
This researcher independently read this machine's own cached `tasty-core_3-3.8.4-sources.jar` (the real
dotc TASTY format constants) and confirmed: `ANDtype` = 165 and `ORtype` = 167 each have exactly ONE opcode
— the format's own reserved-but-unused slots at 166 and 168 confirm there is deliberately no separate
`-tpt` variant for either, unlike `APPLIEDtype`(161)/`APPLIEDtpt`(162), `REFINEDtype`(159)/`REFINEDtpt`(160),
or `TYPEBOUNDS`(163)/`TYPEBOUNDStpt`(164) which DO have paired variants. Kettle's own already-shipped
`ANDtype` support (v1.1 Phase 15, `MULTIPLE_UPPER_BOUNDS`) confirms this in production code too — both its
`andType` (tree-position) and `andTypePicked` (self-aware/generic-position) helper functions route through
the SAME single `TastyFormat.ANDtype()` tag with no branch on a `-tpt` variant. So (a) is a real, avoidable
time-sink: `ORtype`'s own tag selection is genuinely simpler than `APPLIEDtype`'s was, and treating it as
equally fraught would be over-caution. BUT the recursive call pickling each OPERAND inside the AND/OR still
threads a `semantic: Boolean` flag through — meaning each operand's OWN shape (if it happens to be an
applied/generic type, or a qualified path reference) still needs correct position-sensitive handling,
inherited from whatever context the union itself appears in (return-type/`tpt` position for this
milestone's specific use, per the `DEFDEF` grammar's `<returnType>` slot).

**How to avoid:** Reuse the ALREADY-SHIPPED `andType`/`andTypePicked` pattern as the direct template for
`orType`/`orTypePicked` (same single-opcode, no `-tpt`-variant shape) — do not budget separate research time
hunting for a nonexistent `ORtpt` tag. DO still write a real golden-byte + real-scalac-readback acceptance
test (this project's own established `IntersectionBoundShapeAcceptanceTest`-style pattern, applied to a new
`UnionReturnTypeShapeAcceptanceTest` or equivalent) BEFORE assuming full symmetry with `ANDtype`, since this
project's own "measured, not assumed" discipline exists precisely because superficially-similar new TASTY
shapes have surprised it before (the reserved-slot fact reduces risk here; it does not eliminate the value
of a real readback test).

**Warning signs:** A plan or research pass that proposes threading a `semantic`/position flag through TWO
NEW opcodes (`ORtype` tree- and type-position variants) instead of one is solving a problem this format
doesn't have. Conversely, a plan that reuses `andType`'s shape for `orType` WITHOUT a real scalac-readback
test because "it's obviously the same as AND" is skipping the one cheap check that would catch a mistake if
this researcher's opcode-table reading turns out to have missed some other TASTY-side subtlety (e.g.
dotc's own type-checker treating `T | COROUTINE_SUSPENDED` specially somewhere `T & B` wouldn't be, since
union types participate in exhaustiveness/pattern-match narrowing in ways intersection types don't).

**Phase to address:** TASTY-emitter implementation phase, directly modeled on the already-shipped `ANDtype`
phase's own shape; one golden-byte + real-scalac-readback acceptance test before declaring it done.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|-----------------|------------------|
| Skip the primitive-return-type suspend fixture (Pitfall 9), test only `String`/reference-returning suspend functions | Faster first green test | A real, silent `NoSuchMethodError` on the first real Kotlin library with a primitive-returning suspend API (common — `suspend fun count(): Int`-shaped APIs are everywhere) | Never — this project's own bug history makes this the single highest-probability regression |
| Declare `kettle-runtime`'s `Continuation[T]` invariant instead of matching real Kotlin's `Continuation<in T>` contravariance | Simpler Scala 3 type signature to write first | Scala callers implementing a custom `Continuation[T]` (e.g. to hand-drive a facade without the `Future` adapter) find the API less permissive than idiomatic Kotlin usage; a real usability gap, not a correctness bug | Acceptable to ship invariant-first IF the derived facades only ever consume `kettle-runtime`'s OWN `Future`-adapter-constructed continuations (users never write their own) — revisit if a future milestone exposes raw `Continuation` construction to users |
| Skip the compounding-feature ground-truth measurements (Pitfall 5) and ship "Level 1" scoped strictly to zero-arg-list-shape suspend functions with no context params/defaults/value classes | Smaller, faster milestone | Silent wrong-order emission risk if the mapper's mechanical rule is applied blindly outside the measured cases, OR a confusing "why did this refuse" experience if refusal diagnostics aren't equally thorough | Acceptable ONLY if paired with an explicit, tested refusal (not silent skip) for every un-measured combination — the shortcut is skipping the MEASUREMENT, never skipping the REFUSAL |

## Integration Gotchas

Front-end-specific mistakes connecting the two suspend-ABI-observing front-ends to the shared pipeline.

| Integration | Common Mistake | Correct Approach |
|-------------|-----------------|-------------------|
| IR/compiler-plugin front-end | Deriving the post-transform ABI mechanically with no same-build cross-check against the real compiled `.class` output | Add a same-build javap/ASM oracle TEST (production code stays IR-only, by design — see the closed architectural-door note on Scala 3 plugins physically not applying here, but that's about delivery, not about ground-truthing a test) |
| Metadata/consumer front-end | Re-deriving the suspend ABI mechanically even though this front-end already has ASM access to the real compiled descriptor in PRODUCTION code | Prefer reading the real compiled descriptor directly via the existing ASM integration (already used for `EXTRACT-02`'s erased-descriptor/mangled-name reads) over re-deriving it — free protection against unanticipated interactions |
| Both front-ends' `isSuspend` wiring | Assuming `KmFunction.isSuspend`/`IrSimpleFunction.isSuspend` alone is sufficient without separately confirming NEITHER exposes the Continuation-appended parameter list "for free" (Pitfall 3) | Explicitly document, in code comments or a ground-truth test, that BOTH front-ends see the pre-transform declared shape and BOTH need the SAME mechanical rule applied downstream in the mapper — don't duplicate divergent transformation logic per front-end |
| `kettle-mapper` (shared) | Writing suspend-ABI transformation logic twice, once per front-end's own IR/model shape, instead of once against the shared `kettle-model` intermediate representation | Confirm the transformation (append Continuation, union return) is a SINGLE `kettle-mapper` function operating on the shared IR, matching this project's own "front-end-agnostic mapper" architecture already proven by `CTXREC-01`/`EXT-01` |

## Performance Traps

Not a primary concern for Level 1 (mechanical, non-Dispatcher-aware mapping), but one real trap exists.

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|-----------------|
| `kettle-runtime`'s `Future` adapter creating a false impression of asynchrony for a suspend function that does SYNCHRONOUS blocking I/O internally (e.g. `Thread.sleep()` rather than a real suspension point) | The calling thread blocks for the full duration despite the API returning a `Future`; surprising latency/thread-starvation under load if many such calls run on a constrained thread pool | Document clearly in `kettle-runtime`'s own API docs that wrapping a call in `Future` does not retroactively make synchronous callee code non-blocking — only genuinely suspending functions (real `COROUTINE_SUSPENDED` returns) benefit | Any real Kotlin library whose "suspend" functions are suspend-in-name-only (a known real-world Kotlin anti-pattern, not something Kettle can detect or fix) |

## Security Mistakes

No traditional security surface (no network/auth/data handling in this milestone's own scope), but two
availability/robustness issues in the same spirit — an uncaught background-thread exception or a resource
leak is this domain's closest analog to a security mistake (it's an availability defect a caller cannot see
coming).

| Mistake | Risk | Prevention |
|---------|------|------------|
| Double-`resumeWith` left unhandled in `kettle-runtime`'s bridge (Pitfall 8) | An uncaught `IllegalStateException` on an arbitrary background thread the calling code has no visibility into — effectively an unrecoverable, silent crash of whatever thread pool the misbehaving suspend function's internals used | Explicit, deliberate handling (swallow-and-log or propagate) of an already-completed `Promise`, chosen and documented, not left to whichever `Promise` method happens to throw |
| `kettle-runtime`'s bridge holding a strong reference to the `Continuation`/`Promise` pair indefinitely if a suspend function never resumes (e.g. a genuinely broken or hung callee) | A resource leak (unbounded held references) for any facade caller that doesn't independently apply a timeout | Out of Level 1's own explicit scope (no `Dispatchers`/cancellation is in scope per PROJECT.md), but worth ONE line in `kettle-runtime`'s docs: callers needing a timeout must wrap the returned `Future` themselves (`Future.firstCompletedOf` with a timeout future, or similar) — Kettle does not provide cancellation |

## UX Pitfalls

API-ergonomics mistakes for `kettle-runtime` consumers specifically (this milestone's "users" are Scala 3
developers calling derived suspend facades).

| Pitfall | User Impact | Better Approach |
|---------|-------------|-------------------|
| Exposing the raw `Continuation[T] using`-parameter signature as the ONLY callable form, with no `Future`-returning convenience wrapper actually wired to real derived facades | Every caller has to hand-write a `Continuation` implementation just to invoke a trivial suspend function — technically correct, practically unusable, and exactly the gap the milestone's own `kettle-runtime` module exists to close | Confirm the `Future` adapter is actually reachable FROM a real derived facade (not just tested in isolation against a hand-written fixture) — this is the milestone's own stated "Real, end-to-end proof" bar, not optional polish |
| Silently accepting a suspend function combined with an un-measured feature (context params, defaults — Pitfall 5) rather than refusing with a clear message | A user gets a facade that compiles and links but calls the WRONG underlying method/parameter position at runtime — a `NoSuchMethodError`/`VerifyError`/silently-wrong-argument bug that's extremely hard to self-diagnose from the Scala side | Refuse with a diagnostic naming the exact unsupported combination (this project's own precedented pattern), so the failure is a clear compile/derivation-time message, not a runtime mystery |

## "Looks Done But Isn't" Checklist

- [ ] **Suspend detection wired in both front-ends:** Often missing the actual USE of the flag downstream —
  verify `isSuspend` is not just READ but actually CHANGES the emitted signature (this milestone's own
  starting bug was exactly "the flag exists in the registry but is never checked anywhere").
- [ ] **`Continuation` type binding:** Often bound to a freshly-derived Kettle facade of
  `kotlin.coroutines.Continuation` (going through the normal derivation pipeline) instead of a REAL,
  hand-verified binding to the actual stdlib interface — verify with `javap`/real-JVM linkage that the
  emitted TASTY reference resolves to the genuine `kotlin-stdlib` class, not a derived shadow of it.
- [ ] **`COROUTINE_SUSPENDED` sentinel:** Often re-implemented as a fresh Scala value instead of bound to
  the real singleton via its real accessor method — verify with a reference-identity (`eq`) test against
  the real `IntrinsicsKt.getCOROUTINE_SUSPENDED()` call, not just a structural-equality test that would pass
  even for a wrong binding.
- [ ] **Union return type erasure:** Often correctly picklet in TASTY but wrong at the classfile-descriptor
  level for the forwarder/facade (Pitfall 9) — verify with a PRIMITIVE-returning suspend fixture
  specifically, via real JVM execution, not typecheck-only.
- [ ] **Async failure path:** Often only the "suspends and succeeds later" path is tested — verify a real
  fixture that suspends and later FAILS (via `resumeWith(Result.failure(...))`) on a different thread
  surfaces correctly through `kettle-runtime`'s `Future` adapter as `Future.failed`, not silently lost.
- [ ] **Real end-to-end suspend proof:** Often only the ABI SHAPE is asserted statically (types line up,
  compiles clean) without an actual JVM execution proving BOTH the fast path (returns without suspending)
  AND the slow path (genuinely suspends, resumes later, possibly cross-thread) — this milestone's own stated
  acceptance bar explicitly calls this out, matching this project's decade-long "rung-3, not typecheck-only"
  discipline.

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|-----------------|------------------|
| Union-type TASTY emission wrong in a subtle position (Pitfall 10) | LOW | This touches the SAME pickler file (`Scala3TreePickler.kt`) and follows the SAME already-proven fix pattern (a `semantic`-style flag threaded through the relevant call sites) as the A1 family — this project already has a working playbook and a golden-byte differential-equivalence harness to confirm zero unintended movement elsewhere |
| Descriptor mismatch causing a `NoSuchMethodError`/`VerifyError` at runtime (Pitfall 9) | LOW-MEDIUM | Exactly matches this project's own repeated `COMPANION-01/02`/`FBOUND-01`/`A10` fix shape: locate the specific `JvmErasure`/`RuntimeBackingSpec` code path computing the wrong descriptor, add the special case, add a regression fixture, re-run rung-3 against the real triggering shape |
| A real-library combination surfaces an un-measured suspend+other-feature interaction post-ship (Pitfall 5) | LOW | This project's own precedented outcome for exactly this situation: a located, honest refusal with a clear diagnostic is an acceptable interim ship state (matches "refuse more, ship less"); track as a numbered follow-up item, do not treat as a milestone blocker unless it's the milestone's own stated acceptance-bar library |
| `kettle-runtime`'s bridge crashes a background thread on double-resume (Pitfall 8) | LOW | Contained to one module, one class; add the guard, add a regression test that deliberately double-resumes a test `Continuation`, done |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|-------------------|----------------|
| 1. TCO/never-suspends doesn't change ABI | Ground-truth research/spike phase | A written verdict line + byte-identical descriptor comparison between a TCO and non-TCO fixture |
| 2. Package-identity guard, not version-range logic | Front-end detection phase | A refuse-with-diagnostic unit test feeding a `kotlin.coroutines.experimental.Continuation`-shaped fixture (synthetic, since no real dependency in the matrix uses it) |
| 3. Front-end ground-truth asymmetry | IR research/spike phase (oracle test) + metadata front-end implementation phase (ASM-read design decision) | A same-build javap/ASM cross-check test (IR side); an explicit code comment/design note recording the ASM-vs-derive decision (metadata side) |
| 4. Suspend-function-TYPE scope boundary | Research/spike phase (fixture the boundary) | A fixture with a `suspend (...) -> ...`-typed parameter, confirmed to degrade identically to pre-milestone behavior |
| 5. Compounding-feature interactions | Ground-truth research phase (measure or explicitly refuse each) | A fixture per combination (context param, default arg, extension receiver, value class), each either passing real JVM execution or refusing with a named diagnostic |
| 6. `resumeWith` failure-path handling | `kettle-runtime` implementation phase | A fixture that suspends then fails asynchronously on a background thread, asserted as `Future.failed` |
| 7. Sentinel binding + comparison | `kettle-runtime` implementation phase | A `javap`-backed real-class binding + a reference-identity (`eq`) regression test |
| 8. Double-resume/cross-thread safety | `kettle-runtime` implementation phase | A deliberate double-`resumeWith` unit test with an explicit, documented outcome |
| 9. Forced-boxing descriptor mismatch | Mapper/TASTY-emitter implementation phase | A primitive-returning suspend fixture, proven via real JVM execution (rung-3), not typecheck-only |
| 10. Union-type TASTY tag selection | TASTY-emitter implementation phase | A golden-byte + real-scalac-readback acceptance test, modeled directly on the shipped `IntersectionBoundShapeAcceptanceTest` |

## Sources

- [Kotlin coroutines-codegen.md (JetBrains, official compiler-internal doc)](https://github.com/JetBrains/kotlin/blob/master/compiler/backend/src/org/jetbrains/kotlin/codegen/coroutines/coroutines-codegen.md) — HIGH confidence: Continuation-param-as-final-parameter, `Any?` return erasure, tail-call-vs-state-machine internal distinction with NO external signature difference, `==` identity check on `COROUTINE_SUSPENDED`, API-version-gated `nullOutSpilledVariable()` detail.
- [kotlinlang.org: Stability of Kotlin components](https://kotlinlang.org/docs/components-stability.html) — coroutines listed as a stable, backward-compatible component since 1.3.
- [kotlinlang.org: `suspendCoroutine`](https://kotlinlang.org/api/latest/jvm/stdlib/kotlin.coroutines/suspend-coroutine.html) — confirms `kotlin.coroutines.suspendCoroutine` ships in `kotlin-stdlib`, not `kotlinx-coroutines`, and that `resume`/`resumeWithException` may be called synchronously or later from a different thread.
- [Bytecode behind coroutines in Kotlin (jonnyzzz.com)](https://jonnyzzz.com/blog/2017/04/26/corotines-or-state-machine/) and search-aggregated confirmation of `IntrinsicsKt.getCOROUTINE_SUSPENDED()` as the real compiled access path for the sentinel — MEDIUM confidence (WebSearch-aggregated, not independently `javap`-verified during this research pass; flagged in Pitfall 7 as needing a real ground-truth check before implementation).
- [kotlinx-metadata-jvm `KmFunction`/`isSuspend`/`valueParameters` docs](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-function/) plus a real Spring Framework engineering PR ([spring-framework#37299](https://github.com/spring-projects/spring-framework/pull/37299)) that independently had to hard-code the same "Continuation isn't in `KmFunction`'s own parameter list" fact — MEDIUM confidence, cross-source agreement, used as the basis for Pitfall 3.
- This project's own real source, read directly during this research pass: `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` (`SUSPEND_FUNCTION`/`FUTURE-03` registry entry), `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (existing `ANDtype`/context-parameter/`using`-clause machinery, directly reusable), and this machine's own cached `tasty-core_3-3.8.4-sources.jar` → `dotty/tools/tasty/TastyFormat.scala` (real opcode table: `ANDtype=165`, reserved `166`, `ORtype=167`, reserved `168` — confirming no `-tpt` variant exists for either, unlike `APPLIEDtype=161`/`APPLIEDtpt=162`) — HIGH confidence, primary-source read, not training-data recall.
- `.planning/PROJECT.md` (this project's own Key Decisions table, requirements history, and v1.7 milestone brief) and `.planning/RETROSPECTIVE.md` (Top Lessons 1-10, and the A1/COMPANION/FBOUND/A10 bug-history narrative) — HIGH confidence, this project's own record.
- `.planning/research/unsupported-construct-triage.md` — HIGH confidence, this project's own record, source of the D1/`SUSPEND_FUNCTION` locked-scope note and the "realistic deliverable is `kettle-runtime` manual interop helpers" framing this milestone now acts on.

---
*Pitfalls research for: Kotlin suspend-function ABI mapping onto Kettle's two-front-end TASTY-generation
architecture (v1.7 milestone)*
*Researched: 2026-09-23*
