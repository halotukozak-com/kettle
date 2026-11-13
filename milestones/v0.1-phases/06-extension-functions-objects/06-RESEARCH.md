# Phase 6: Extension Functions & Objects - Research

**Researched:** 2026-08-26
**Domain:** Scala 3 TASTY encoding of extension methods; Kotlin IR extension-receiver extraction
**Confidence:** HIGH — the central TASTY-shape questions were answered by actually compiling hand-written
Scala 3 `extension` fixtures with the real, pinned `scala3-compiler_3` (both matrix legs, 3.3.8 LTS and
3.8.4) through this repo's own `ScalaOracle`/`AstDecoder`/`TastyDump` test harness during this research
session, not inferred from training data or from the TASTY grammar spec alone. Every measured fact below
is reproducible with the exact snippets given in `## Code Examples`.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

None — this phase has no user-facing/visual decisions (backend compiler-plugin plumbing only).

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

### Deferred Ideas (OUT OF SCOPE)

- Method-body IR translation (Phase 7) — this phase only needs the extension function's *signature* correctly tagged
  and callable via dot-syntax; translating the actual method body logic faithfully is explicitly Phase 7's BODY-01/
  BODY-02 concern, not this phase's
- Arrow real-world validation of the extension-function surface at scale (Phase 8) — this phase proves the mechanism
  works with hand-built/synthetic fixtures; Phase 8 stress-tests it against Arrow's actual extension-heavy API
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| EXT-01 | Generated TASTY represents Kotlin extension functions as Scala 3 extension methods with correct `Extension` tagging so dot-syntax resolves | `## Architecture Patterns` Pattern 1 gives the exact, measured DEFDEF shape (receiver as parameter clause 1, `EXTENSION` flag at the trailing Modifier* position) plus the exact clause/EMPTYCLAUSE/SPLITCLAUSE rules; `## Code Examples` gives copy-pasteable measured byte sequences for every case (no-own-params, with-own-params, top-level, object member, class member) |
| EXT-02 | Multiple generated extension methods sharing a name can be imported together in one Scala 3 file without spurious ambiguity errors | `## Architecture Patterns` Pattern 3 and `## Common Pitfalls` Pitfall 1 report a REAL, measured compile-and-execute round trip on both matrix legs proving Scala 3's multi-source extension resolution (SIP-54) already works on the LTS floor (3.3.8) — no version-floor risk, no special-casing needed at emission time |
</phase_requirements>

## Summary

Extension functions turned out to be almost entirely a **flag-and-clause-shape problem**, exactly as
FEATURES.md predicted, and this research now has *measured, not inferred* confirmation of the precise shape.
Compiling hand-written Scala 3 `extension` fixtures with the real, pinned `scala3-compiler_3` (via this
repo's own `ScalaOracle` + `AstDecoder`/`TastyDump` harness — the same pattern `SealedGroundTruthTest`/
`EnumGroundTruthTest` already established) shows that Scala 3's `extension (x: T) { def foo(...) = ... }`
syntax **does not survive into TASTY as any special wrapper node**. It desugars, before pickling, into an
ordinary `DEFDEF` — the *same* `DEFDEF` grammar production `Scala3TreePickler.defDef()` already emits for
every other method — with exactly two additions: (1) the receiver becomes an ordinary, unflagged `PARAM` in
the **first** parameter clause, and (2) a single-byte `EXTENSION` modifier (tag 36, already exposed as
`TastyFormat.EXTENSION()`, in the exact same category-1 flag family as `CASE`/`ENUM`/`SEALED`/`TRAIT`/
`ABSTRACT` that `pickleClass()` already writes) is appended to the method's trailing `Modifier*` list, after
the return type and body. There is no grouping construct: two `def`s written under one Scala `extension (x: T)`
clause each pickle as **fully independent** `DEFDEF`s, each carrying its own copy of the receiver `PARAM` —
confirmed directly by compiling a two-method `extension` clause and observing two separate, individually
`EXTENSION`-flagged `DEFDEF`s.

This means Kotlin's own extension-function shape (`fun Box.double(): Int = ...`, where the extension receiver
is one specific IR parameter with `IrParameterKind.ExtensionReceiver`, already a distinct kind Kettle's
`IrModuleExtractor` recognizes today but currently discards into `skippedParameterKinds`) maps almost
1:1 onto this measured Scala 3 shape: read the extension-receiver parameter's type instead of discarding it,
emit it as parameter clause 1, emit Kotlin's own regular value parameters as parameter clause 2 (using the
EXACT SAME clause-shape logic `Scala3TreePickler.defDef()` already has for `hasParamClause`/`EMPTYCLAUSE`,
since Kotlin functions are always fully parenthesized so an extension function with zero "own" parameters
still needs `EMPTYCLAUSE`, not a bare clause omission), and flip on the `EXTENSION` flag. No new
`Scala3ClassDef`/`Scala3ObjectDef` shape is needed, and — critically — **member extension functions declared
inside a class body** (the CONTEXT.md-flagged wrinkle) need *zero* extra logic either: they were measured to
pickle with the identical `PARAM(receiver) ... EXTENSION` shape as a top-level or object-member extension,
simply as one more member `DEFDEF` inside that class's own `TEMPLATE` — the enclosing class's dispatch
receiver is implicit and needs no representation, exactly like every other existing member method Kettle
already emits.

For EXT-02, this research directly executed the ambiguity scenario Pitfall 7 (05-project-level
PITFALLS.md) flagged as a real historical Scala 3 gap (SIP-54): two extension methods named `show`, on two
*different* receiver types, declared in two different objects, both wildcard-imported into one consuming
file. This compiled AND executed correctly (produced the right, receiver-type-disambiguated result) on
**both** `scala3-compiler_3` 3.3.8 (the project's documented LTS floor) and 3.8.4 (latest) — meaning SIP-54
or equivalent multi-source extension resolution is already live on the floor version Kettle targets, so
EXT-02 needs no special-casing or version-floor bump. As a control, two extension methods with the SAME
name **and** the SAME receiver type, imported together, correctly produced a genuine, correctly-diagnosed
`Ambiguous extension methods` compile error — confirming EXT-02's "no *spurious* ambiguity" wording is
exactly right: real name+receiver-type collisions are still (correctly) rejected, and that is not a bug for
Kettle to work around.

Separately, this research also resolves the "& Objects" half of the phase title: REQUIREMENTS.md's own
traceability table maps no requirement ID to Phase 6 for objects, and Phase 3's TYPE-05 ("Generated TASTY
represents Kotlin objects and companion objects as Scala objects with correct companion linkage") is already
`[x]` Complete. Nothing in CONTEXT.md's Decisions/Discretion/Deferred sections names any further object work.
**Confirmed: the "& Objects" phase-title suffix is vestigial — Phase 6 has zero object-specific scope**, and
plans should not budget any work against it.

**Primary recommendation:** Extend the existing `KFunctionDecl`/`Scala3DefDef`/`Scala3TreePickler.defDef()`
pipeline additively with one new optional receiver field each and an `EXTENSION` flag byte, reusing every
other piece of Phases 3-5's infrastructure unchanged (extractor, mapper, `$package` facade synthesis,
`ScalaOracle`/`AstDecoder` test harness) — do not build a new synthesis module, a new `Scala3` tree type, or
any grouping/clause-batching logic; none of it is needed.

## Architecture Patterns

### Pattern 1: The measured `DEFDEF` shape for an extension method (EXT-01's core finding)

**What:** An extension method is an ordinary `DEFDEF` with:
1. **Parameter clause 1 = the receiver**, one plain `PARAM <name> <type>` node — no flag on the param itself,
   no wrapper. Written exactly like any other `PARAM`.
2. **Parameter clause 2 = the extension's own value parameters**, present ONLY when there is a second,
   syntactically-parenthesized clause on the Scala side:
   - If the extension has explicit `()` (even empty) as its own clause — which is **always** true for a
     Kotlin-derived extension function, since Kotlin functions are always fully parenthesized
     (`fun Box.double(): Int = ...` has an implicit-but-real empty `()`  after erasure to Scala's clause
     model) — clause 2 is `EMPTYCLAUSE` when there are zero own parameters, or one flat run of `PARAM` nodes
     (no further `SPLITCLAUSE` between them — Kotlin has only ONE flat value-parameter list per function,
     never curried clauses) when there are one or more.
   - **`SPLITCLAUSE` (tag 46) is written between clause 1 and clause 2 ONLY when clause 2 is non-empty.**
     When clause 2 is `EMPTYCLAUSE`, `EMPTYCLAUSE` itself is written directly after the receiver `PARAM` with
     **no** `SPLITCLAUSE` in between (`EMPTYCLAUSE` is already a distinct, unambiguous tag, so no separator is
     needed before it — `SPLITCLAUSE`'s only job, per `TastyFormat.scala`'s own grammar comment, is
     disambiguating two adjacent **non-empty** clauses of the same kind that would otherwise look like one
     flat parameter list).
3. **Return type**, exactly as for any other `DEFDEF`.
4. **Body** (Phase 7's concern — Phase 6 emits body-less `DEFDEF`s, exactly as every prior phase does for
   signature-only emission; a body-less `DEFDEF` was already measured accepted by both matrix legs in
   earlier phases).
5. **`Modifier*` trailing list gets one new byte: `TastyFormat.EXTENSION()` (tag 36).** This is the *only*
   modifier difference from an ordinary method. It sits in the exact same "flags appended at the very end,
   after the length-framed content is otherwise complete" position `pickleClass()` already uses for
   `CASE`/`ENUM`/`SEALED`/`TRAIT`/`ABSTRACT` — `defDef()` currently has NO trailing flags block at all
   (verified by reading `Scala3TreePickler.kt`: `defDef()`'s `content` ends at `tpt(def.returnType, owner)`
   with no flags byte), so this phase needs to add one, following the identical idiom.

**When to use:** For EVERY Kotlin function whose IR carries an `IrParameterKind.ExtensionReceiver` parameter
— top-level, declared inside an `object`, or declared inside a `class` (member extension function). All
three were independently measured (see `## Code Examples`) to produce the identical `PARAM(receiver) ...
EXTENSION` shape; the only difference between them is which existing `TEMPLATE`/`$package` facade the
`DEFDEF` lands inside, which is ALREADY handled by the existing `mapFile`/`mapClassDef`/`mapObjectDef`
routing — no new routing logic is needed for extension functions specifically.

**Trade-offs:** None identified — this is the simplest possible encoding and matches what
`FEATURES.md`/`ARCHITECTURE.md` predicted (a "tagging/reshaping problem, not a semantic-gap problem").

### Pattern 2: No grouping construct — each `def` under an `extension (x: T)` clause is independently pickled

**What:** Measured directly: a Scala 3 source file with

```scala
extension (m: Money)
  def add(other: Money): Money = Money(m.cents + other.cents)
  def isZero: Boolean = m.cents == 0
```

produces **two separate, sibling `DEFDEF`s** in the enclosing `TEMPLATE`'s member list (`add` and `isZero`),
each with its **own, independently-written** `PARAM(m: Money)` receiver clause and its own `EXTENSION` flag.
There is no shared "extension group" tree node, no single wrapper carrying both methods.

**When to use:** This directly determines the Phase 6 mapper design: `KotlinToScala3Mapper` should map EACH
Kotlin extension function to ONE `Scala3DefDef` independently — there is no need (and no TASTY-level
mechanism) to detect or group multiple Kotlin extension functions that happen to share a receiver type into
one synthetic `extension (x: T) { ... }` construct before pickling. `mapFunction`'s existing per-function
mapping loop already has exactly the right shape for this; it only needs the new receiver field threaded
through.

**Trade-offs:** None — this is strictly simpler than the alternative (grouping), and matches the "each
Kotlin declaration maps independently" philosophy every existing `mapFunction`/`mapProperty` call already
follows.

### Pattern 3: Multi-source extension-method resolution already works on the LTS floor (EXT-02's core finding)

**What:** PITFALLS.md's Pitfall 7 flagged a real, documented historical Scala 3 gap (SIP-54,
"Multi-Source Extension Overloads") where two extension methods sharing a name, imported from different
modules, could produce a spurious "ambiguous reference" error even when their receiver types differed —
and explicitly warned "do not assume it's true of all currently-relevant Scala 3 versions." This research
resolved that open question empirically: compiling and EXECUTING

```scala
class A(val x: Int)
class B(val y: Int)
object AExt:
  extension (a: A) def show: String = a.x.toString
object BExt:
  extension (b: B) def show: String = b.y.toString
object Usage:
  import AExt.*
  import BExt.*
  def run(): String = (new A(1)).show + (new B(2)).show
```

succeeded and returned the correct string `"12"` (proving the RIGHT extension was picked for each receiver,
not merely that it compiled) on **both** `scala3-compiler_3` 3.3.8 (the project's documented LTS floor,
`.planning/research/PITFALLS.md` Pitfall 2 / STACK.md) and 3.8.4 (latest). As a negative control, changing
`B` to also be `A` (same name AND same receiver type, imported together) correctly, deterministically
produced dotc's own `[E008] ... Ambiguous extension methods: both ... Ext2.show(...) and ... Ext1.show(...)`
diagnostic — confirming Scala 3 still (correctly) rejects a GENUINE collision; EXT-02's "no *spurious*
ambiguity" framing is precise and does not require Kettle to somehow avoid real collisions (which would only
arise if the SAME Kotlin module legitimately declared two same-name, same-receiver, same-erased-signature
extension functions — something Kotlin itself already forbids as a redeclaration error upstream, so this
case cannot reach Kettle's emitter with legitimate input).

**When to use:** No version-floor bump is needed for EXT-02; Kettle's already-locked TASTY/Scala-version
floor (3.3.8 LTS per STACK.md/PITFALLS.md) is sufficient. EXT-02's acceptance test should mirror this
research's exact scenario: two Kettle-EMITTED extension methods, same name, different receiver types,
wildcard-imported together into one real Scala 3 consumer file, compiled AND executed (not just
typechecked) with `ScalaOracle`, on both matrix legs — directly reusing the "three rungs of evidence"
pattern.

**Trade-offs:** None — this closes what PITFALLS.md flagged as an open risk with zero mitigation cost.

### Pattern 4: Member extension functions (class-body-declared) need no special handling

**What:** Kotlin supports declaring an extension function as a member of another class
(`class Holder(val prefix: String) { fun Bar.show(): String = prefix + this.z }` — a function with BOTH an
implicit dispatch receiver, the enclosing `Holder` instance, AND an explicit extension receiver, `Bar`).
Measured directly: the Scala 3 equivalent (`class Holder(prefix: String): extension (b: Bar) def
show: String = prefix + b.z`) pickles the `show` `DEFDEF` as an ORDINARY member of `Holder`'s own
`TEMPLATE` — same `PARAM(receiver) ... EXTENSION` shape as the top-level/object case, with **no** additional
node, flag, or second receiver clause representing the enclosing class's `this`. The enclosing class is
simply the `TEMPLATE` owner, exactly as for any other member method.

**When to use:** `IrModuleExtractor.extractFunction` already runs for BOTH top-level functions
(`extractFile`) and class-member functions (`extractClass`'s `irClass.declarations.filterIsInstance
<IrSimpleFunction>()`), and it already explicitly, deliberately ignores `IrParameterKind.DispatchReceiver`
("the implicit `this`... it has no representation in `KFunctionDecl`" — see the class's own KDoc). This is
ALREADY the exactly correct behavior for member extension functions once `ExtensionReceiver` handling is
added generally — **no extra branch, no dispatch-receiver-aware logic, and no new `KClassDecl` field is
needed** to support this CONTEXT.md-flagged wrinkle. It falls out for free from the existing shared
extraction/mapping code path.

**Trade-offs:** None identified. This is a genuine simplification versus what CONTEXT.md's phase-boundary
description implied might need separate handling.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Detecting/grouping Kotlin extension functions that share a receiver type into a synthetic `extension (x: T) { ... }` block before pickling | A grouping pass in the mapper | Independent per-function `DEFDEF` emission, exactly like every other function today | Pattern 2 measured that Scala 3 itself desugars `extension` clauses into fully independent `DEFDEF`s before pickling — there is no TASTY-level grouping construct to reconstruct, so building one would be pure, unnecessary complexity with no observable benefit |
| A new `Scala3ClassDef`/`Scala3ObjectDef`-sibling "extension block" tree type | A new node type in `dev.kettle.model.scala3.Scala3Tree` | Two new additive fields on the EXISTING `Scala3DefDef` (see `## Open Questions` / Code Examples for the exact shape) | The measured shape is a flag plus an extra parameter clause on the existing `DEFDEF` production — introducing a new tree type would force every downstream consumer (pickler, and any future body-translation phase) to fan out on type for no measured benefit, the same reasoning `Scala3ClassDef`'s own KDoc already used to justify keeping case/enum/sealed flags on one type (Decision B, 04-02-PLAN.md) |
| Reconstructing SIP-54's multi-source resolution behavior with custom import-scoping or name-mangling tricks | Any workaround for "spurious" extension-import ambiguity | Nothing — emit ordinary, correctly receiver-typed `DEFDEF`s and trust the target Scala 3 compiler | Pattern 3 measured this already works on the documented LTS floor; building a workaround for a problem that does not reproduce on the targeted version range would be wasted, unverifiable-by-design effort |

**Key insight:** Every "hand-roll" temptation this phase might otherwise invite is already resolved by
either (a) something Scala 3's own compiler already does correctly on the targeted version floor, or (b)
infrastructure Phases 3-5 already built generically enough to reuse without modification.

## Common Pitfalls

### Pitfall 1: Assuming `EMPTYCLAUSE`/`SPLITCLAUSE` placement without measuring the zero-own-params case specifically

**What goes wrong:** The most natural first guess — "the receiver is just `params[0]`, so reuse
`defDef()`'s existing `EMPTYCLAUSE`-when-empty logic unmodified" — is subtly wrong if applied naively,
because the EXISTING `defDef()` logic decides EMPTYCLAUSE-vs-nothing based on `hasParamClause` for the
WHOLE method, not per-clause. A naive implementation could easily emit `PARAM(receiver)` with NO trailing
`EMPTYCLAUSE` even when the extension has zero own parameters — that shape (no trailing clause marker at
all) is what THIS research's very first hand-written fixture (`extension (b: Box) def double: Int = ...`,
Scala's own no-parens-when-truly-zero-arity shorthand) actually produces, and it is measured, valid,
scalac-accepted TASTY — **but it is the WRONG shape for a Kotlin-derived extension function**, because
Kotlin functions are always fully parenthesized. This research separately measured that the
WITH-explicit-parens Scala shape (`extension (b: Box) def double(): Int = ...` — the one that actually
corresponds to Kotlin's `fun Box.double(): Int = ...`) DOES need `EMPTYCLAUSE` after the receiver `PARAM`.
Both shapes independently typecheck and are individually valid TASTY, but they encode different SOURCE-level
arities, and only the `EMPTYCLAUSE` form is the byte-correct translation of a Kotlin extension function with
zero regular parameters.

**Why it happens:** Kotlin's `fun T.foo()` and Scala's `def foo` (parens-free) LOOK equivalent from a "both
are zero-arg" reading, but they pickle to genuinely different clause counts, and it is easy to reach for
whichever shape is simpler to hand-write as a Scala fixture (parens-free) rather than the shape that
actually matches Kotlin's own always-parenthesized convention.

**How to avoid:** The measurement-only ground-truth plan for this phase MUST include the WITH-explicit-parens
fixture (`extension (b: Box) def double(): Int = ...`), not just the parens-free one, and pin
`EXTENSION_EMPTY_OWN_CLAUSE_TAGS` (or similarly named constant, mirroring `SealedGroundTruthTest`'s naming
convention) to the measured `[PARAM, EMPTYCLAUSE]` sequence, not `[PARAM]` alone. `Scala3DefDef`'s existing
`hasParamClause` field (already defaulted `true` everywhere) is the right vehicle — extension functions
should set it exactly as every other Kotlin-derived function already does today (`hasParameterClause = true`
unconditionally in `IrModuleExtractor.extractFunction`), so this pitfall is avoidable by reusing the
existing default rather than introducing new special-casing.

**Warning signs:** A `Scala3TreePickler` unit test that hand-builds a zero-own-param extension `Scala3DefDef`
and asserts a `[PARAM]`-only clause sequence (no `EMPTYCLAUSE`) instead of `[PARAM, EMPTYCLAUSE]`.

### Pitfall 2: The receiver parameter's Kotlin IR name is very likely not a legal, meaningful Scala identifier

**What goes wrong:** Kotlin's IR historically names the synthetic extension-receiver `IrValueParameter`
something like `<this>` (a special, non-identifier name reserved for compiler-internal use — this specific
claim is **MEDIUM confidence, training-data-sourced, not independently re-verified against the pinned
`kotlin-compiler:2.4.0` jar during this research session**, unlike every TASTY-side claim above). If the
extractor/mapper naively reuses this raw IR name as the Scala `PARAM`'s name, it risks emitting an illegal
or confusing name-table entry. Separately, because Phase 6 is signature-only (bodies are Phase 7), the
receiver parameter's chosen name has NO observable effect on Phase 6's own acceptance tests — but Phase 7
will need whatever name Phase 6 picks to correctly reference the receiver inside a translated method body
(e.g. `this.x` needs to become `<chosenName>.x`), so this is a forward-looking decision, not a
Phase-6-only detail.

**Why it happens:** Assuming a Kotlin IR parameter's `.name` is always a safe, human-meaningful, directly
reusable Scala identifier — true for ordinary regular parameters (already handled correctly today via
`toKValueParam()`), not necessarily true for the specially-named extension-receiver parameter.

**How to avoid:** Add a real measurement to this phase's ground-truth/ir-extraction plan: extract a
hand-written Kotlin extension function's IR and print the actual resolved `.name.asString()` of its
`ExtensionReceiver`-kind parameter against the real, pinned `kotlin-compiler:2.4.0` (the same "javap/IR-probe
before assuming" discipline `IrModuleExtractor`'s own KDoc already documents doing for the 2.2/2.3
parameter-API migration). If it is not a legal/stable identifier, synthesize a fixed, deterministic
placeholder name (e.g. `$this` or the Kotlin source's own declared extension-function parameter name if
Kotlin surfaces one — some Kotlin syntax lets an extension function reference its receiver via a
context-like name) and document the choice for Phase 7 to consume unchanged.

**Warning signs:** A pickled extension method's receiver `PARAM` carries a name containing `<` or `>` or
other characters `NameTableWriter`/real scalac would reject or mis-handle.

### Pitfall 3: Generic receiver types are already out of scope via a PRE-EXISTING, unrelated model constraint — do not treat this as new Phase 6 work

**What goes wrong:** Arrow's real extension-function surface is heavily generic-receiver
(`fun <A, B> Either<A, B>.getOrElse(default: () -> B): B`, etc. — noted explicitly in FEATURES.md's
Arrow-kt Stress-Test Analysis). It would be easy to assume Phase 6 must therefore support generic receivers
to be Arrow-ready. It does not need to, and — more importantly — **it currently cannot**, for reasons that
predate this phase entirely: `Scala3TypeMapping.unrepresentableReason()` already rejects any `KTypeRef` that
carries type arguments (`ref.typeArguments.isNotEmpty()` → `"applied generic type ... is not representable"`)
wherever it is consulted (return types, parameter types, receiver types would be no exception once added),
and `KotlinToScala3Mapper.mapFunction()` already separately rejects any function that "declares its own type
parameters" outright. Both of these are Phase 3/4-era, general-purpose limits, not something Phase 6
introduces or must fix.

**Why it happens:** Conflating "Arrow's real API is generic-receiver-heavy" (true, and Phase 8's problem)
with "Phase 6 must therefore add generic-receiver extension support" (not required — EXT-01/EXT-02's
literal success criteria only require dot-syntax resolution and multi-import non-ambiguity for A single
concrete-receiver extension method, which this research's fixtures already fully cover).

**How to avoid:** Scope Phase 6's acceptance fixtures to non-generic (monomorphic) receiver types
(`Box`, `Money`, `A`/`B` in this research's own fixtures) — consistent with every prior phase's own
incremental scoping discipline (e.g. Phase 4 deliberately left `List<String>`-shaped signatures out of
scope). Generic-receiver extension functions should be REPORTED as a diagnostic and skipped, exactly like
every other currently-unrepresentable construct (`Scala3TypeMapping.unrepresentableReason` +
`KotlinToScala3Mapper`'s existing diagnostic-and-bail pattern) — with the exact same message shape used for
functions with their own type parameters today (`"declares its own type parameters, which have no measured
TASTY form in Phase 3"`). Whether generic-receiver extensions get a dedicated future phase is Phase 8's
Arrow-validation problem to surface concretely, not this phase's to solve speculatively.

**Warning signs:** Any Phase 6 plan budgeting work for `APPLIEDtype`/`APPLIEDtpt` receiver-type support, type
parameter propagation from the receiver into the extension method's own signature, or otherwise attempting a
generic-receiver acceptance test — none of that is required by EXT-01/EXT-02's literal wording and none of
it is currently representable by the surrounding infrastructure without separate, unscoped work.

### Pitfall 4: Extension PROPERTIES are a distinct Kotlin/Scala3 construct with no research coverage here — do not silently fold them into EXT-01/EXT-02

**What goes wrong:** Kotlin also supports extension PROPERTIES (`val Box.doubled: Int get() = value * 2`),
a conceptually adjacent but mechanically distinct construct from extension functions (properties are backed
by `IrProperty`/getter-`IrSimpleFunction` pairs, extracted today via a completely separate code path,
`extractProperty`, that has no `skippedParameterKinds` mechanism or any other signal for an extension
receiver at all — an extension property's getter would currently be silently mis-read, since
`extractProperty` reads its return type from `property.getter?.returnType` with no awareness that the
getter might itself carry an `ExtensionReceiver` parameter).

**Why it happens:** "Extension functions and extension properties" is a natural single mental bucket in
Kotlin, and REQUIREMENTS.md's own phase title ("Extension Functions & Objects") could be misread as implying
properties are covered by analogy.

**How to avoid:** REQUIREMENTS.md's traceability table and EXT-01/EXT-02's literal wording both say
"extension **functions**" only — extension properties are out of scope for this phase's success criteria.
Do not extend `extractProperty`/`mapProperty` in this phase. If a Kotlin fixture happens to declare an
extension property, it should continue to be silently mis-handled exactly as it is today (a pre-existing,
separate gap, not a regression this phase introduces) — flagging this explicitly so a future plan doesn't
accidentally conflate "extension property support" with this phase's EXT-01/EXT-02 scope, and so a
verification pass doesn't mistakenly treat an extension-property fixture as an EXT-01 acceptance test.

**Warning signs:** An EXT-01 acceptance-test fixture using `val` instead of `fun`.

### Pitfall 5 (confirms and closes PITFALLS.md Pitfall 7): SIP-54 status must still be verified per-Scala-version at implementation time, not assumed frozen from this research

**What goes wrong:** This research measured SIP-54-equivalent behavior working on 3.3.8 and 3.8.4 as of
2026-08-26. Scala 3's own compiler continues to ship new minor versions; a future re-verification (e.g. if
the project's version floor or ceiling changes) should re-run the exact multi-source-extension fixture in
`## Code Examples` rather than assume this research's finding is permanently valid for every future version.

**Why it happens:** A measured finding can silently go stale if the project's targeted version range changes
without re-running the measurement that justified a design decision.

**How to avoid:** The EXT-02 acceptance test itself (not just this research note) should be the permanent,
re-runs-on-every-CI-matrix-leg proof — exactly per PITFALLS.md's own Pitfall 7 recommendation ("build
integration tests that import two or more generated extension methods with the same simple name ... into a
single Scala 3 file"). As long as that acceptance test stays in the suite and stays green on both matrix
legs, this pitfall self-corrects on any future version bump.

**Warning signs:** An EXT-02 acceptance test that only asserts successful compilation, not successful
EXECUTION with a value-correctness assertion (this research deliberately went further than a bare compile
check, executing `Usage.run()` and asserting the concatenated result was `"12"` — the receiver-disambiguated
correct value, not merely "no error").

## Code Examples

All of the following were compiled and their `.tasty` `ASTs` section decoded with this repo's own
`ScalaOracle.compile` + `TastyDump.parse` + `AstDecoder.render` (`kettle-testkit`/`kettle-tasty-emitter`
test support), on `scala3-compiler_3` 3.8.4 AND (for the shape-defining ones) 3.3.8, during this research
session — not sourced from documentation or memory. Reproduce with a scratch JUnit test under
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/` using the exact pattern
`SealedGroundTruthTest`/`EnumGroundTruthTest` already establish (delete the scratch file after measuring;
the PERMANENT ground-truth test for this phase should live in a new, named class, e.g.
`ExtensionGroundTruthTest`, mirroring those two).

### Extension method, zero own parameters, WITH explicit parens (the byte-correct shape for Kotlin)

Source:
```scala
package kettle.extref7
class Box(val value: Int)
extension (b: Box)
  def double(): Int = b.value * 2
```

Measured `DEFDEF` (inside the `Box$package$` facade `TEMPLATE`, alongside the ordinary `<init>`/
`writeReplace` members every `$package` facade already carries):
```
DEFDEF(130) len=33 name="double"
  PARAM(134) len=7 name="b"
    IDENTtpt(111) name="Box"
      TYPEREF(117) name="Box"
        <back-reference to kettle.extref7>
  EMPTYCLAUSE(45)
  IDENTtpt(111) name="Int"
    TYPEREF(117) name="Int"
      TERMREFpkg(64) name="scala"
  <body — Phase 7's concern, omitted here>
  EXTENSION(36)
```

### Extension method with its own (non-empty) parameter clause

Source:
```scala
extension (b: Box)
  def plus(n: Int): Int = b.value + n
```

Measured:
```
DEFDEF(130) len=40 name="plus"
  PARAM(134) len=7 name="b"
    IDENTtpt(111) name="Box" ...
  SPLITCLAUSE(46)
  PARAM(134) len=7 name="n"
    IDENTtpt(111) name="Int" ...
  IDENTtpt(111) name="Int" ...
  <body>
  EXTENSION(36)
```

### Two `def`s under one `extension (x: T)` clause — each independently pickled, own receiver copy each

Source:
```scala
extension (m: Money)
  def add(other: Money): Money = Money(m.cents + other.cents)
  def isZero: Boolean = m.cents == 0
```

Measured (two SIBLING `DEFDEF`s in the same `TEMPLATE`, each with its OWN `PARAM(m: Money)` and its own
trailing `EXTENSION`):
```
DEFDEF(130) name="add"
  PARAM name="m" ...
  SPLITCLAUSE(46)
  PARAM name="other" ...
  <returnType> <body>
  EXTENSION(36)
DEFDEF(130) name="isZero"
  PARAM name="m" ...
  <returnType — note: NO EMPTYCLAUSE here either, since `isZero` was written parens-free in this fixture;
   a Kotlin-derived `fun Money.isZero(): Boolean` would carry EMPTYCLAUSE per the Pitfall 1 rule>
  <body>
  EXTENSION(36)
```

### Member extension function (declared inside a class body, not an object)

Source:
```scala
class Holder(val prefix: String):
  extension (b: Bar) def show: String = prefix + b.z
```

Measured: `show`'s `DEFDEF` is an ordinary member of `Holder`'s own `TEMPLATE` (sibling of `Holder`'s
`<init>`), with the identical `PARAM(receiver) ... EXTENSION` shape — no second receiver clause, no marker
for the enclosing class:
```
TYPEDEF(131) name="Holder"
  TEMPLATE(...)
    PARAM name="prefix" ...          -- Holder's own primary-constructor param
    <parent constructor call>
    DEFDEF name="<init>" ...
    DEFDEF(130) name="show"
      PARAM(134) name="b"
        IDENTtpt name="Bar" ...
      IDENTtpt name="String" ...
      <body>
      EXTENSION(36)
```

### EXT-02: multi-source extension resolution, executed (not just compiled)

```scala
class A(val x: Int)
class B(val y: Int)
object AExt:
  extension (a: A) def show: String = a.x.toString
object BExt:
  extension (b: B) def show: String = b.y.toString
object Usage:
  import AExt.*
  import BExt.*
  def run(): String = (new A(1)).show + (new B(2)).show
```

`ScalaOracle.compile(...).success == true` AND `ScalaOracle.invokeObjectMethod(..., "kettle.extref3.Usage",
"run") == "12"` on BOTH 3.3.8 and 3.8.4.

Genuine-ambiguity control (same name, SAME receiver type, imported together) — correctly rejected:
```
-- [E008] Not Found Error: ...
   value show is not a member of kettle.extref5.A.
   An extension method was tried, but could not be fully constructed:
       kettle.extref5.Ext2.show(new kettle.extref5.A(1))
       failed with:
           Ambiguous extension methods:
           both kettle.extref5.Ext2.show(new kettle.extref5.A(1))
           and  kettle.extref5.Ext1.show(new kettle.extref5.A(1))
           are possible expansions of new kettle.extref5.A(1).show
```

## Open Questions

1. **Exact `KFunctionDecl`/`Scala3DefDef` model shape for the receiver field**
   - What we know: the receiver needs to carry a name and a `KTypeRef`/`Scala3TypeRef`, needs to become
     parameter clause 1 in the pickler, and (per Pitfall 3) should be rejected via the existing
     `unrepresentableReason` machinery if it carries type arguments or is otherwise unrepresentable, exactly
     like every other type reference today.
   - What's unclear: whether to add a single new field (`extensionReceiver: KValueParam? = null` on
     `KFunctionDecl`, `receiverParam: Scala3Param? = null` on `Scala3DefDef`) or to widen
     `skippedParameterKinds`'s sibling concept into a richer discriminated shape. Given every other addition
     in this codebase's history has been a single additive, defaulted field (see `KotlinDecls.kt`'s and
     `Scala3Tree.kt`'s own KDoc, which explicitly narrates this pattern release after release), the single
     new optional field is almost certainly right, but the planner should confirm against
     `KFunctionDecl.isOutOfScope`'s current definition (`skippedParameterKinds.isNotEmpty()`) so adding
     extension-receiver support correctly STOPS marking extension functions "out of scope" while Context
     parameters (still deferred, per FUTURE-02) correctly continue to be skipped.
   - Recommendation: `KFunctionDecl.extensionReceiver: KValueParam? = null` (reusing the existing
     `KValueParam` type verbatim — a receiver is structurally identical to a regular value parameter, just
     positionally and flag-wise distinct) and `Scala3DefDef.receiverParam: Scala3TypeRef? = null` paired with
     a `Scala3Param`-shaped receiver (or reuse `Scala3Param` directly) plus a new `isExtension: Boolean =
     false` flag consumed by `Scala3TreePickler.defDef()`.

2. **The receiver `IrValueParameter`'s real, resolved `.name` under the pinned `kotlin-compiler:2.4.0`**
   - What we know: training data suggests Kotlin's compiler names this parameter something like `<this>`
     internally (a non-identifier synthetic name) — MEDIUM confidence, not verified this session.
   - What's unclear: the exact resolved name against the pinned 2.4.0 compiler, and whether Kotlin syntax
     ever lets source code give it a different, real identifier.
   - Recommendation: measure this directly (an `IrModuleExtractorTest`-style probe, mirroring how Phase 3
     re-verified `IrType.classifierOrNull`/etc. against the resolved 2.4.0 jar rather than trusting training
     data) as part of this phase's own ground-truth/extraction plan, and pick a safe, deterministic
     synthesized name if the raw IR name is not a legal Scala identifier. This name choice is forward-visible
     to Phase 7 (body translation), so document the choice clearly for that phase to consume.

3. **Whether `defDef()`'s currently-flagless signature needs a general `flags`/`isExtension` parameter, or
   whether extension-specific logic should be a parallel sibling function**
   - What we know: `pickleClass()` already has a `flags` buffer block appended at the very end of its
     content; `defDef()` currently has none.
   - What's unclear: whether to generalize `defDef()` to accept an optional flags/receiver bundle (touching
     every existing call site, all of which already pass `owner: Scala3ClassDef?`) or to branch internally on
     `def.isExtension`/`def.receiverParam != null`.
   - Recommendation: branch internally (mirroring how `pickleClass()` already conditionally writes each flag
     byte based on the `cls.isCase`/`cls.isEnum`/etc. booleans) rather than forcing every existing call site
     to pass a new parameter — this keeps the change additive and matches the codebase's own established
     idiom of "one flags-computing block gated by boolean fields on the model type," not a new pickler
     function signature.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`junit-jupiter`), via Gradle `useJUnitPlatform()` — identical across all six modules |
| Config file | Per-module `build.gradle.kts` (`kettle-tasty-emitter/build.gradle.kts` is the relevant one for pickler-level ground-truth/acceptance tests; `kettle-mapper/build.gradle.kts` for mapper unit tests; `kettle-compiler-plugin/build.gradle.kts` for real-Kotlin-through-real-pipeline acceptance tests) |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*Extension*"` (mapper unit tests, no Scala oracle, fast) |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8` then again with `-PscalaTestVersion=3.8.4` (both matrix legs — mandatory per every prior phase's own closing-plan pattern, e.g. 05-06) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| EXT-01 | A hand-built `Scala3ClassDef`/`Scala3DefDef` with an extension receiver pickles the measured `PARAM ... EXTENSION` shape | unit (pickler) | `./gradlew :kettle-tasty-emitter:test --tests "*ExtensionGroundTruthTest*" --tests "*Scala3TreePicklerTest*"` | ❌ Wave 0 — new `ExtensionGroundTruthTest` (mirrors `SealedGroundTruthTest`) plus new cases in `Scala3TreePicklerTest` |
| EXT-01 | A real Kotlin `fun T.foo(): R = ...` compiles through the real kotlinc+plugin pipeline into TASTY a real scalac resolves via dot-syntax and executes correctly | acceptance (real pipeline, tier-3) | `./gradlew :kettle-compiler-plugin:test --tests "*ExtensionAcceptanceTest*" -PscalaTestVersion=3.3.8` (repeat for 3.8.4) | ❌ Wave 0 — new `ExtensionAcceptanceTest`, mirrors `SealedHierarchyAcceptanceTest` (05-06) |
| EXT-01 | Member extension function (class-body-declared) round-trips identically | acceptance | same file/class as above, additional `@Test` method | ❌ Wave 0 |
| EXT-02 | Two Kettle-emitted extension methods, same name, different receiver types, imported together, compile AND execute with the receiver-disambiguated correct value | acceptance (real pipeline, tier-3) | `./gradlew :kettle-compiler-plugin:test --tests "*ExtensionAmbiguityAcceptanceTest*"` (both matrix legs) | ❌ Wave 0 — new test class |
| EXT-02 | `KotlinToScala3Mapper` maps two Kotlin extension functions with the same name and different receiver types into two independent `Scala3DefDef`s with correct, distinct receiver types | unit (mapper) | `./gradlew :kettle-mapper:test --tests "*ExtensionMappingTest*"` | ❌ Wave 0 — new `ExtensionMappingTest`, mirrors `SealedMappingTest`/`EnumMappingTest` |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test` (fast legs, default `scalaTestVersion`)
- **Per wave merge:** full suite on both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`), exactly per every prior phase's closing pattern
- **Phase gate:** Full suite green on both legs, plus `:kettle-model:checkModelPurity`, before `/gsd:verify-work` — matches 05-06's own closing gate verbatim

### Wave 0 Gaps
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt` — freezes the measured flag/clause-shape constants this research already found (mirrors `SealedGroundTruthTest`/`EnumGroundTruthTest` naming and structure); should re-measure and pin ALL of: zero-own-param-with-parens, non-empty-own-params, multi-def-one-clause, member-extension, and the multi-source-resolution execution scenario, on both matrix legs
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionMappingTest.kt` — covers EXT-01/EXT-02 at the mapper level (receiver-type propagation, generic-receiver rejection per Pitfall 3, extension-property non-handling per Pitfall 4)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt` — real-Kotlin-through-real-pipeline EXT-01 acceptance (top-level, object-member, class-member variants)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt` — real-Kotlin-through-real-pipeline EXT-02 acceptance (multi-source, different-receiver import scenario, executed not just compiled)
- Framework install: none — JUnit 5 + `ScalaOracle`/`AstDecoder`/`TastyDump`/`IrModuleExtractor` test infra is already fully wired in every relevant module; no new dependency needed

## Sources

### Primary (HIGH confidence)
- Real, pinned `org.scala-lang:tasty-core_3:3.8.4` and `3.3.8` (`TastyFormat.scala`, fetched from the local
  Coursier cache's `-sources.jar`) — confirmed `EXTENSION` is Modifier tag 36 (`final val EXTENSION = 36`),
  a plain category-1 flag byte (tags 1-59, no operand), part of the SAME `Modifier` grammar production used
  by `TYPEDEF`/`VALDEF`/`DEFDEF`/`TypeParam`/`TermParam`/`BIND` — sits alongside `CASE`/`SEALED`/`TRAIT`/
  `ABSTRACT`, which `Scala3TreePickler.pickleClass()` already writes via the identical idiom
- Real `scala3-compiler_3` 3.3.8 AND 3.8.4, invoked in-process via this repo's own `ScalaOracle.compile`/
  `invokeObjectMethod`, decoded via this repo's own `TastyDump.parse` + `AstDecoder.render` — SIX
  independent hand-written fixtures compiled and their TASTY `ASTs` sections decoded during this research
  session (see `## Code Examples` for the exact sources and measured node sequences); this is the SAME
  ground-truth-measurement methodology `SealedGroundTruthTest`/`EnumGroundTruthTest`/`CaseClassGroundTruthTest`
  already established for Phases 4-5, applied here for Phase 6 during research rather than deferred entirely
  to planning/execution
- `TastyFormat.EXTENSION()` confirmed present as a public static accessor via `javap -p` against the real
  `tasty-core_3:3.8.4` compiled class, matching the `CASE()`/`ENUM()`/`SEALED()`/`TRAIT()`/`ABSTRACT()`
  accessors `Scala3TreePickler.kt` already calls
- `dev.kettle.model.intermediate.KotlinDecls.kt`, `dev.kettle.model.scala3.Scala3Tree.kt`,
  `dev.kettle.mapper.KotlinToScala3Mapper.kt`, `dev.kettle.plugin.ir.IrModuleExtractor.kt`,
  `dev.kettle.emitter.pickle.Scala3TreePickler.kt` (all read in full during this research) — confirm the
  EXACT current state of `skippedParameterKinds`/`isOutOfScope` gating extension functions out today, the
  precise absence of any flags-block in `defDef()` today, and the established "single additive field per
  phase" model-evolution idiom this phase should continue
- `.planning/REQUIREMENTS.md` — confirms EXT-01/EXT-02 are the only two Phase 6 requirement IDs and that no
  requirement ID maps to "objects" for Phase 6 (TYPE-05, Phase 3, already `[x]` Complete, is the only
  objects-related requirement in the whole v1 scope)

### Secondary (MEDIUM confidence)
- Kotlin IR's extension-receiver parameter naming convention (`<this>`-style synthetic name) — training-data
  knowledge about `SpecialNames`/`IrValueParameterImpl` conventions in the Kotlin compiler, NOT independently
  re-verified against the pinned `kotlin-compiler:2.4.0` jar this session (unlike every TASTY-side claim
  above, which WAS independently re-measured) — flagged explicitly in `## Open Questions` and `## Common
  Pitfalls` Pitfall 2 for the planner to verify directly, following this codebase's own established
  "javap/IR-probe before trusting training data" discipline (`IrModuleExtractor.kt`'s own KDoc narrates
  exactly this precedent for the 2.2/2.3 parameter-API migration)

### Tertiary (LOW confidence)
- None — every claim in this document is either directly measured this session or explicitly flagged MEDIUM
  above with a concrete recommendation for how the planner should close the gap.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new stack; reuses every dependency/tool Phases 1-5 already established
  (`ScalaOracle`, `AstDecoder`, `TastyDump`, `tasty-core`, JUnit 5), all already wired and version-pinned
- Architecture (TASTY shape): HIGH — directly measured against real, pinned `scala3-compiler_3` on both
  matrix legs during this research session, not inferred
- Pitfalls: HIGH for the TASTY-shape and SIP-54/version-floor pitfalls (directly measured); MEDIUM for the
  Kotlin-IR-receiver-naming pitfall (training-data claim, explicitly flagged for the planner to verify)

**Research date:** 2026-08-26
**Valid until:** ~30 days for the TASTY-shape findings (stable format, matches every prior phase's own
validity window) — but the SIP-54/multi-source-resolution finding (Pattern 3 / Pitfall 5) should be
RE-VERIFIED if the project's Scala 3 version floor or ceiling ever changes, independent of any calendar
window, per Pitfall 5's own guidance.
