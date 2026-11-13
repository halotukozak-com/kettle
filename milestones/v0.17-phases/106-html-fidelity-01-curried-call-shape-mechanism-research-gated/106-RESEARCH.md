# Phase 106: html-fidelity-01-curried-call-shape-mechanism-research-gated - Research

> **Superseded in part by planning-time measurement (2026-10-25). The plan objectives, not this file, are
> what executors follow.** The planner measured the open questions directly before choosing a plan structure.
> All of it was done in a disposable detached worktree that was then removed, and the main tree's
> `*/src/main/*` diff is empty.
>
> 1. **`html`'s real overloads are not `html(classes, lang)` / `html(classes, block)`.** The Kotlin source at the
>    `0.12.0` tag is `C.html(content: String = "", namespace: String? = null): T` (`@Deprecated`) and
>    `C.html(namespace: String? = null, block: HTML.() -> Unit = {}): T`. Kettle's two FIDELITY-01 refusals are
>    the block overload's own `html(String)` and `html()` reduced forms, which collide on erasure with the
>    deprecated overload's.
> 2. **Mechanism 1 DOES fix the `html` bare-block call. This contradicts "not fixed by either mechanism alone"
>    above.** A throwaway prototype added one flat overload per k in 1..run-1 that drops the k defaulted
>    parameters just before a defaulted, `kotlin.FunctionN`-typed last parameter, silently pre-filtered on
>    `JvmErasure.overloadKey`. It ran against the real `kotlinx-html-jvm:0.12.0` jar, `scalac 3.9.0 -Werror`,
>    and a real JVM. Results:
>    `createHTML(true,false).html { (h: HTML) => h.text("x") }` gives `<html>x</html>`;
>    `div { (d: DIV) => d.text("other") }` gives `<div>other</div>`; `span { ... }` gives `<span>x</span>`;
>    the SC2 nested bare chain `html { h => h.body { b => b.p { p => p.text(..) } } }`, typed and untyped,
>    renders `<html><body><p>Hello</p></body></html>`. The printed `skipped (7)` / `mapperUnsupported (85)`
>    lists are byte-identical base vs prototype, so the FIDELITY-01 count stays 2.
> 3. **Measured trade-off.** A lone `null` for the leading parameter (`div(null)`, `<div></div>` on base) becomes
>    `Ambiguous overload` between `(classes: String)` and `(block: Function1)`. `div()` and
>    `div(classes = null)` still work (`<div></div>`). `html(null)` was already a runtime
>    `InvocationTargetException` on base (`content` is non-null).
> 4. **Mechanism 2 (open question 3) measured with `scalac 3.9.0`.** A curried `body(classes)(block)` next to
>    the flat `body(classes, block)` is `[E120] Double definition ... have the same type ... after erasure`.
>    Replacing the flat def with the curried one makes `h.body(null) { ... }` compile, but breaks every flat
>    call `h.body(null, (b: BODY) => ())` (`value body: <overloaded> does not take parameters`). Those are
>    today's green single-list fixtures and every existing Scala caller of the flat shape. Coexistence would
>    need a distinct JVM name plus a new forwarder kind in addition to the multi-clause pickler change.
>    This is out of this milestone's scope and disclosed.
> 5. **Blast radius (open question 4, SC1)** of the prototype, fresh runs in the worktree:
>    `:kettle-mapper:test` 419/0 failures, `:kettle-tasty-emitter:test` 751/0,
>    `:kettle-compiler-plugin:test` 666/0 (Arrow coverage ratchet included), `:kettle-testkit:test` 361 tests,
>    3 failures, which are exactly the three kotlinx-html tripwires
>    (`block-overload-gap`, `generic-receiver-omitted-default-gap`, `nested-body-toplevel-collision`). Its new
>    fragment is `value body: <overloaded kotlinx.html.body> does not take parameters`. The prototype added
>    about 608 distinct new overloads: about 560 in kotlinx-html (every tag builder, including multi-attribute
>    ones such as `input`), the rest in koin, ktor, http4k, exposed-core, kotlinx-coroutines and
>    kotlinx-serialization. It also silently suppressed 6 same-erasure candidates, all in http4k
>    (`PolyFilters.CatchAll`, `PolyServerConfig.toServer`, `WebsocketFactory.nonBlocking`), which shows the
>    silent pre-filter is required.
>
> **Verdict: narrower partial fix.** Mechanism 1 lands as this phase's fix, function path only. Mechanism 2,
> the residual `html` erasure collision (count 2), the lone-`null` ambiguity, constructors, and non-prefix
> subsets are precisely disclosed.

**Researched:** 2026-10-25
**Domain:** Kettle's Kotlin-to-Scala-3 mapper/TASTY-emitter — default-argument-overload derivation and the
TASTY parameter-clause (currying) model
**Confidence:** HIGH for the mechanism/blast-radius facts (all independently verified by direct code read and
real-jar `javap`); MEDIUM for the final fix/narrow/disclose verdict, which this document hands to the
phase's own plan as two concretely-scoped candidate mechanisms to measure further, per this phase's own
research-gated Success Criterion 1.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None — this phase carries no `## Decisions` section. All implementation choices are at Claude's discretion.

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/research-gated phase, mirroring
Phase 105's own two-outcome shape and v0.16's `LOGCRASH-01` research-first discipline. Per `REQUIREMENTS.md`'s
own explicit framing, this is this milestone's single HIGHEST-RISK item: "unlike the other four, its fix
touches the mapper's own default-argument-overload derivation shape (flat single-combined-argument-list vs.
two curried lists) for every default-argument function in the engine, not just kotlinx-html's tag builders
... this requirement may turn out to be a much larger engine change than its one-line description suggests,
or may need its own narrower sub-scope once research measures the real blast radius — treat it as a
hypothesis to verify, not a guaranteed fix."

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| HTMLDSL-04 | `kotlinx-html`'s `html` block overload (`FIDELITY-01`) and the curried-call-shape mechanism that generalizes it is fixed, or narrowed-and-disclosed, so the library's own canonical curried call shape resolves for `html` and every duplicated tag name. | This document identifies the exact two code locations that constitute the engine-wide mechanism (`KotlinToScala3Mapper`'s default-overload generator and `Scala3TreePickler.defDef`'s single-clause TASTY emission), measures the full blast radius of each, and hands the plan two concretely-scoped candidate fix mechanisms (a narrow flat-overload widening vs. a genuine multi-clause TASTY model change) plus the exact tripwire fixtures and real-jar signatures needed to verify either one. |

</phase_requirements>

## Summary

The phase description's framing — "flat-arity overloads sharing ONE combined argument list, never two
curried lists" — is confirmed correct at **two independent layers**, each separately verified by direct code
read, not assumed from prose:

1. **The TASTY-pickling layer** (`Scala3TreePickler.defDef`, `kettle-tasty-emitter`): the pickler hardcodes
   exactly one ordinary value-parameter clause per `DefDef` (built from `Scala3DefDef.params`, a flat
   `List<Scala3Param>`). The only multi-clause structure that exists at all is the fixed, three-slot
   `contextParams` → `receiverParam` → `params` sequence — there is no loop over "N value-parameter clauses."
   `Scala3DefDef` itself has no field resembling `paramClauses: List<List<Scala3Param>>`; a project-wide grep
   confirms zero occurrences of any such concept anywhere in `kettle-model`, `kettle-mapper`, or
   `kettle-metadata-frontend`.
2. **The overload-derivation layer** (`KotlinToScala3Mapper.mapFunction`, `kettle-mapper`): the single shared
   mechanism that turns a Kotlin function's defaulted parameters into Scala-callable overloads
   (`defaultOverloadDroppedIndexSets`, `MAX_DEFAULT_SUBSET_CANDIDATES = 64`) only ever emits **flat**
   `Scala3DefDef` copies with a shrunk flat `params` list — never a second clause. The identical mechanism
   (same helper function) also builds constructor default-overloads, so it is genuinely engine-wide, not
   kotlinx-html-specific, exactly as `REQUIREMENTS.md` states.

A genuine fix for the **literal two-curried-argument-list call shape** (`h.body(null) { ... }`, explicit
leading arguments, braces for the trailing block) requires a real TASTY model change at layer 1: `Scala3DefDef`
would need a second, independently-clause-framed value-parameter group, `Scala3TreePickler.defDef` would need
a second `SPLITCLAUSE`-separated clause-emission path, and **every** existing consumer of `def.params` as a
flat JVM-descriptor input (five separate `RuntimeBackingSpec` builder functions, `JvmDescriptors`,
`VarargOverloadDisambiguation.descriptorsOf`, `JvmErasure.kt`) would need to flatten clauses back into one
list for erasure/descriptor purposes, since the compiled JVM method signature stays flat regardless of TASTY
clause grouping (Scala curried methods still erase to one ordinary JVM method). This is a genuinely large,
cross-cutting model change, comparable in shape to adding a brand-new capability (on the order of the
suspend-function or value-class support each got their own multi-phase arc), not a narrow bug fix.

However, direct measurement of the real, published `kotlinx-html-jvm:0.12.0` jar plus the project's own
existing, carefully-worded tripwire-fixture descriptions reveals a **second, much narrower candidate
mechanism** that was not named in the roadmap's one-line description: the overload-derivation algorithm
(layer 2 above) **deliberately excludes** the one specific dropped-parameter subset that the library's own
*bare* canonical call shape (`div { ... }`, `p { ... }`, no explicit `null`) actually needs — "drop every
leading defaulted parameter, keep only the trailing function-typed block parameter" — when that parameter
is inside the same contiguous trailing-defaulted run as the leading ones. This exclusion exists purely to
avoid an *unrelated* same-JVM-type erasure collision scenario (`sum3`-style, documented in the mapper's own
comment) that does not actually apply here, because the kept parameter (a `Function1`) and the already-built
sibling overloads (dropping the function parameter, keeping `String`) have different JVM types. Adding this
one specific subset as a new flat-overload candidate needs **no** TASTY/pickler/model change at all — it
reuses the exact same flat, already-shipped-and-tested mechanism every other reduced-arity overload already
uses. It would make the bare, no-explicit-null canonical shape (which is what the roadmap's own Success
Criterion 2 literally quotes: `createHTML().html { body { p { ... } } }`) resolve for `body`/`div`/`p`/every
non-`html` duplicated tag, without touching the pickler.

It would **not**, by itself, fix `html`'s own pre-existing, independently-disclosed `FIDELITY-01` ambiguity
(two real kotlinx-html overloads — `html(classes: String?, lang: String?)` and
`html(classes: String?, block: HTML.() -> Unit)` — share the same leading defaulted `classes` parameter, so a
Scala call supplying a block always resolves against the `(String, String)` sibling instead, reported
`Found: HTML => Unit; Required: String`), nor the literal explicit-`null`-plus-braces two-list call shape the
`kotlinx-html-nested-body-toplevel-collision` fixture pins. Whether `html`'s own collision is itself
resolvable by the same narrow mechanism, needs the real multi-clause fix, or must be disclosed as a residual
non-fix is the one genuinely open question this phase's own plan must measure before choosing a path.

**Primary recommendation:** Treat this as a two-candidate measurement, not a single fix. Task 1 of the plan
should be a research/measurement task (not yet a production-code change) that (a) runs `javap -p` /
`kotlinc`-metadata reads across kotlinx-html's own ~98 generic-receiver tag-builder functions to classify
exactly which ones have a 2-element contiguous trailing-defaulted run (both `classes` and `block` defaulted,
needing the narrow fix) versus a 1-element one (only `classes` defaulted, where the needed reduced overload
may already exist), and (b) writes the written verdict Success Criterion 1 demands — full fix (multi-clause
TASTY model change), narrower fix (the one flat-subset widening, covering every duplicated tag except
`html`'s own pre-existing ambiguity), or disclosed non-fix — before any production code changes, exactly as
this phase's own Context and the `kettle-measurement-first-planning` skill require.

## Mechanism 1 (narrow candidate): widen the flat-overload-subset generator

### What
`KotlinToScala3Mapper.mapFunction` (and its constructor-overload twin) computes, for a function whose last
value parameter is defaulted, a `trailingDefaultRun` (the longest contiguous run of defaulted parameters
counted from the end) and a `nonTrailingDefaulted` list (every OTHER defaulted parameter, strictly before
that run). It generates one flat overload per trailing-suffix length (1..run) and one per non-empty subset of
`nonTrailingDefaulted` unioned with each suffix — but a subset drawn *only* from inside the trailing run
(other than a full trailing suffix) is never generated, specifically to avoid an erasure collision with an
already-shipped trailing-suffix sibling on a same-JVM-typed signature.

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:2134-2137
val trailingRunStart = params.size - trailingDefaultRun
val nonTrailingDefaulted = (0 until trailingRunStart).filter { valueParameters[it].hasDefault }
val suffixes = listOf(emptySet<Int>()) +
    (1..trailingDefaultRun).map { k -> (params.size - k until params.size).toSet() }
```

For a tag-builder function with signature `fun <T, C: TagConsumer<T>> C.div(classes: String? = null, block:
DIV.() -> Unit = {}): T` — **both** params defaulted, confirmed by the real jar
(`createHTML(true, false).p()`, zero args, is already measured working in
`kotlinx-html-generic-receiver-omitted-trailing-block` — this call shape only compiles if a real, Kettle-derived
zero-arg `p()` overload exists, which requires both `classes` and `block` dropped together) — `params.size ==
2` and `trailingDefaultRun == 2`, so `trailingRunStart == 0` and `nonTrailingDefaulted` is **empty**. The only
suffix-drop overloads generated are: drop `{block}` (→ `div(classes: String)`) and drop `{classes, block}`
(→ `div()`). **There is no generated overload that drops `{classes}` alone while keeping `block`** — exactly
the subset `div { someLambda }` (a single-argument brace call) needs. Scala's trailing-brace sugar for a
single argument therefore resolves against the *existing* `div(classes: String)` overload (the only 1-arg
one), and the lambda fails to typecheck as a `String` — this is the measured, real error
(`kotlinx-html-generic-receiver-omitted-default-gap`'s own `expected.check`: `Required: String`).

### Why the exclusion exists (and why it may not apply here)
The mapper's own comment names the real reason for the exclusion: on a **same-JVM-typed** signature (e.g.
`sum3(a: Int, b: Int = 10, c: Int = 100)`), dropping only the interior `b` would erase to the identical
`(II)I` descriptor an already-generated trailing-suffix sibling (dropping `c`) already owns — a genuine
collision. For kotlinx-html's tag-builder shape, the kept parameter after an interior-only drop is a
`Function1`-typed `block`, and the already-shipped sibling that keeps `classes` instead has a `String`-typed
parameter — **different JVM descriptors, no collision**. The exclusion rule as currently written is
conservative (it excludes the whole category rather than only the colliding instances within it); widening it
to permit "keep the trailing function-typed parameter alone" specifically, while still excluding same-JVM-type
interior drops, is the shape of the narrow candidate fix.

### What it would NOT fix
- `html`'s own two-overload `FIDELITY-01` ambiguity (a pre-existing, separately-disclosed problem, unrelated
  to subset selection — both of `html`'s own source overloads already generate a reduced form; the problem is
  that two *different* Kotlin-source overloads collide at the Scala call site, not that one overload is
  missing a subset).
- The literal two-curried-list call shape with explicit leading arguments (`body(null) { ... }`,
  `kotlinx-html-nested-body-toplevel-collision`'s own pinned shape) — that shape calls with TWO arguments via
  two separate apply-groups, which only a genuinely curried (two-clause) method can satisfy; a wider flat
  1-arg overload does not change how a 2-argument curried-looking call resolves.

### Blast radius if adopted
Entirely contained inside `KotlinToScala3Mapper.mapFunction`'s (and its constructor-overload twin's) existing
`defaultOverloadDroppedIndexSets` candidate-generation logic — no change to `Scala3DefDef`, no change to
`Scala3TreePickler`, no change to any `RuntimeBackingSpec` builder, no change to `JvmDescriptors`. It widens
the SAME shared, engine-wide mechanism every other default-argument function already rides, so it reaches
every library with a trailing-defaulted-function-typed-parameter shape (kotlinx-html's ~98 generic tag
functions, and potentially other libraries with the identical shape — unmeasured, see Open Questions), not
only the ones this phase's success criteria name. Regression risk is the collision-avoidance logic itself:
a plan adopting this must re-verify the `sum3`-style same-JVM-type collision case stays excluded (the
existing collision-avoidance test coverage must be read and kept green, not just the new case added).

## Mechanism 2 (full candidate): genuine multi-clause TASTY support

### What
`Scala3DefDef.params: List<Scala3Param>` and `Scala3TreePickler.defDef`'s pickling of it would need to become
multi-clause-aware: a second ordinary value-parameter clause, `SPLITCLAUSE`-separated from the first,
written only when a function's shape calls for currying. Confirmed by direct read of
`Scala3TreePickler.defDef` (lines ~408-500+): the clause sequence is hardcoded as context-clause →
receiver-clause → (optionally split) → **one** `clause` built from `def.params`, with no loop structure for
additional ordinary clauses.

### Why the compiled bytecode itself would likely stay unaffected
A Scala method with two curried value-parameter clauses still erases, for an ordinary (fully-applied, non-eta-
expanded) call, to a single flat JVM method whose descriptor concatenates every clause's parameter types in
order — curried grouping is a TASTY/source-level concept for dotc's typer and call-site parsing, not a
distinct JVM ABI. This means `RuntimeBackingSpec`'s bytecode-emission layer (the `DefaultForwarderRuntimeBacking`
body-emission code read in this research) may need **no behavioral change at all** — only its various
descriptor-computation call sites need to read a flattened view across all clauses instead of a single
`def.params` list. This is still a real, non-trivial blast radius (every one of the 5 `RuntimeBackingSpec`
builder functions already named in `103-GATE-EVIDENCE.md`'s own "Scope Decision — other descriptor builders"
section reads `def.params` directly, plus `JvmDescriptors`, `VarargOverloadDisambiguation.descriptorsOf`, and
`JvmErasure.kt`), but it is a *mechanical* flattening, not a redesign of the bytecode-emission layer itself —
worth confirming directly (not assuming) before the plan commits to treating this as unboundedly large.

### Design questions a plan choosing this mechanism must answer (genuinely unmeasured by this research)
1. **Which functions get curried, and into how many clauses?** The library's own canonical shape only needs
   2 clauses (leading explicit/defaulted params, then the trailing block) — is a fixed 2-clause split
   (everything-but-last, then last) sufficient for every named consumer, or does some shape need N clauses?
2. **Does the curried form coexist with, or replace, today's flat reduced-arity overloads?** Keeping both
   (today's flat overloads unchanged, PLUS one new always-2-clause primary/overload) avoids regressing any
   already-green fixture, at the cost of one more overload per curryable function — consistent with this
   project's own "additive only" model-change discipline (`kettle-derivation-model-rules` skill).
3. **Does a curried overload's own descriptor collide with the existing flat full-arity `primary` def's
   descriptor?** Measured concern, not yet resolved: a 2-clause method with params `(classes)(block)` and a
   flat method with params `(classes, block)` erase to the IDENTICAL JVM descriptor
   `(Ljava/lang/String;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;` — two TASTY-visible Scala
   overloads sharing one JVM descriptor is a real, measured-elsewhere problem category in this codebase (see
   `VarargOverloadDisambiguation`'s whole existence). A plan choosing this mechanism must decide whether the
   curried shape REPLACES the flat full-arity primary (no duplicate descriptor) or needs its own
   disambiguation, and verify the choice against a real `scalac`/JVM round trip, not just a TASTY dump.

### Blast radius if adopted
`Scala3DefDef` (model field addition), `Scala3TreePickler.defDef` (new clause-emission branch),
`KotlinToScala3Mapper.mapFunction` (deciding which functions get the curried shape and building it), and
every one of: `RuntimeBackingSpec.buildDefaultForwarder`, `buildOperatorAlias`, `buildDirectBoxBridge`,
`buildValueClassMemberBridge`, `buildCtorDefaultForwarder` (`kettle-tasty-emitter`), `JvmDescriptors`,
`VarargOverloadDisambiguation.descriptorsOf`, `JvmErasure.kt` (`kettle-mapper`) — a true engine-wide,
cross-module change touching the two modules (`kettle-model`/`kettle-tasty-emitter`'s pickler,
`kettle-mapper`'s descriptor/erasure layer) that the whole derivation pipeline depends on for every one of the
~2500+ tests across all 7 Gradle modules. This is the shape `REQUIREMENTS.md`'s own risk-framing paragraph
anticipated as "a much larger engine change than its one-line description suggests."

## `html`'s own FIDELITY-01 collision (confirmed, real jar measured)

Measured directly against `kotlinx-html-jvm-0.12.0.jar` (`javap -p`, this session):

```
public static final <T, C extends TagConsumer<? extends T>> T html(C, String, String);
public static final <T, C extends TagConsumer<? extends T>> T html(C, String, Function1<? super HTML, Unit>);
public static java.lang.Object html$default(TagConsumer, String, String, int, Object);
public static java.lang.Object html$default(TagConsumer, String, Function1, int, Object);
```

Two genuinely distinct real Kotlin-source overloads of `html`, both with a leading defaulted `classes:
String?` parameter — one taking a second `String` (`lang`), one taking the block. Kettle's existing,
already-shipped-and-tested whole-jar gate (`KotlinxHtmlRealLibraryConsumerProofTest`) asserts
`htmlDefaultCollisions.size == 2` — this count is **unchanged by either candidate mechanism** above; it is a
pre-existing, independently-disclosed ambiguity at the Scala overload-resolution level (not an
overload-generation gap), confirmed in the class's own KDoc (lines 58-62) and `102-GATE-EVIDENCE.md`'s SC4.
Whether either mechanism incidentally resolves it, needs a dedicated sub-fix, or must be disclosed as a
permanent residual (REQUIREMENTS.md's own "or... narrowed and disclosed" clause) is explicitly open — see
Open Questions.

## Existing Tripwire Fixtures — exact current pin

| Fixture | Call shape pinned | Current `expect` | Exact measured failure | Flips green under... |
|---|---|---|---|---|
| `kotlinx-html-block-overload-gap` | `createHTML().html { (h: HTML) => h.text("x") }` (bare block, `html` only) | `compile-error` | `Required: String` | `html`'s own FIDELITY-01 ambiguity being resolved — NOT fixed by either mechanism above alone |
| `kotlinx-html-generic-receiver-omitted-default-gap` | `createHTML(true,false).div { (d: DIV) => d.text(...) }` (bare block, `div`) | `compile-error` | `Required: String` | Mechanism 1 (narrow flat-subset widening) |
| `kotlinx-html-nested-body-toplevel-collision` | `h.body(null) { (b: BODY) => ... }` nested 3 levels (`html`→`body`→`p`), explicit `null` + braces | `compile-error` | `method body in package kotlinx.html does not take more parameters` | Mechanism 2 only (genuine 2-clause curry) — Mechanism 1 does not change how a 2-argument curried-looking call resolves |

`kotlinx-html-generic-receiver-omitted-trailing-block` (`div("note")`, `p()`) and
`kotlinx-html-nested-chain-generic-body-root`/`kotlinx-html-div-toplevel-collision` (single-combined-list calls
with explicit `null`) are **already green** and must stay green under either candidate — they exercise the
flat mechanism's own already-shipped subsets, which neither candidate removes.

Success Criterion 5's "flipped green (if genuinely fixed) or re-confirmed still red with an updated, accurate
disclosure" language maps onto this table directly: a plan that adopts Mechanism 1 alone flips
`kotlinx-html-generic-receiver-omitted-default-gap` green, must re-confirm `kotlinx-html-block-overload-gap`
and `kotlinx-html-nested-body-toplevel-collision` still red with an UPDATED disclosure (their current
description text already correctly explains the "flat, never curried" mechanism; it would need a correction
noting the subset-widening fix landed but didn't reach these two shapes, and naming the real remaining reason
for each).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Detecting which parameters erase to colliding JVM descriptors when considering a new default-overload subset | A new ad hoc same-type comparison | The existing `JvmDescriptors.descriptorOf`-based comparison already used by `resolveDefaultOverloadCollisions` (the mechanism `102`/`103` cited as already handling `html`'s own FIDELITY-01 detection) | It is the exact mechanism already measured and trusted for this category of problem — mirror it, do not reinvent an equality check |
| Splitting a defaulted-parameter list into clauses for currying | A bespoke parameter-clause splitter inside `KotlinToScala3Mapper` | If Mechanism 2 is chosen, model the split as a genuine `Scala3DefDef` field (`kettle-derivation-model-rules`: additive-only, optional, defaulted) read by the SAME pickler clause-emission code the context-clause/receiver-clause split already uses — mirror the existing `SPLITCLAUSE` pattern, do not invent a second one | The `SPLITCLAUSE`/clause-ordering convention is already measured against real `scalac` (per `Scala3TreePickler`'s own KDoc on intern-order); a new, parallel mechanism risks the same intern-order class of bug that KDoc already warns about |

**Key insight:** Both candidate mechanisms are extensions of machinery this codebase already has and trusts
(the flat-overload-subset generator for Mechanism 1; the clause/`SPLITCLAUSE` pickling convention for
Mechanism 2) — neither needs a new sub-system invented from scratch, which is itself useful evidence that
Mechanism 1's blast radius is genuinely small and Mechanism 2's, while large, is at least mechanical rather
than exploratory.

## Common Pitfalls

### Pitfall 1: Assuming a flat-overload fix also closes the curried-call tripwires
**What goes wrong:** A plan implements Mechanism 1, sees `kotlinx-html-generic-receiver-omitted-default-gap`
flip green, and incorrectly closes `kotlinx-html-nested-body-toplevel-collision` or
`kotlinx-html-block-overload-gap` as fixed too.
**Why it happens:** All three fixtures share the words "flat" and "curried" in their descriptions, inviting
the assumption they are one mechanism.
**How to avoid:** Re-run each tripwire individually after any fix and confirm its own pinned `expected.check`
fragment — a changed fragment (not just "no longer fails") is the signal to update, not remove, the pin.
**Warning signs:** A gate claiming "FIDELITY-01 resolved" without `htmlDefaultCollisions.size` re-measured.

### Pitfall 2: Treating "single $default static bridge" as proof a function has only one defaulted parameter
**What goes wrong:** Concluding from `javap`'s single `<name>$default(...)` entry that only one parameter of
a multi-defaulted-parameter function is actually optional.
**Why it happens:** kotlinc always emits exactly ONE `$default` bridge per function regardless of how many of
its parameters carry Kotlin defaults — the bridge's own `int mask` argument (not the method count) encodes
which subset the caller is omitting.
**How to avoid:** Classify which parameters are genuinely defaulted from the Kotlin source (or
`kotlin.Metadata`'s `Flag.ValueParameter.DECLARES_DEFAULT_VALUE`), the same way
`kettle-measurement-first-planning`'s reified/inline guidance already requires for a different erasure-hiding
case — `javap` alone cannot show it.
**Warning signs:** A blast-radius count derived purely from `grep -c '\$default('` without also checking each
named function's own Kotlin-source default flags.

### Pitfall 3: Scoping the fix to only the 5 named sibling functions instead of the real shared mechanism
**What goes wrong:** A plan writes a kotlinx-html-specific carve-out (e.g. a lookup table of tag names) rather
than fixing the shared `defaultOverloadDroppedIndexSets`/pickler mechanism.
**Why it happens:** The roadmap and fixtures are all phrased in terms of kotlinx-html tag names.
**How to avoid:** Confirm the fix lands in the shared mechanism (`KotlinToScala3Mapper.mapFunction`'s
candidate generator, or `Scala3TreePickler.defDef`'s clause emission) and re-run the cross-library sweep
`103-GATE-EVIDENCE.md`'s own methodology already established (distinct `$default(` skip-line diff across the
whole `*ProofTest*` suite, base vs. HEAD) to confirm the reach matches or exceeds the named consumers.
**Warning signs:** A plan's `files_modified` list containing only kotlinx-html-specific test/fixture files and
no `kettle-mapper`/`kettle-tasty-emitter` production file.

## Code Examples

### Confirming a function's own real defaulted-parameter shape (javap, this session)
```
$ javap -p -classpath <extracted kotlinx-html-jvm-0.12.0.jar> kotlinx.html.Gen_consumer_tagsKt
public static final <T, C extends TagConsumer<? extends T>> T body(C, String, Function1<? super BODY, Unit>);
public static java.lang.Object body$default(TagConsumer, String, Function1, int, Object);
public static final <T, C extends TagConsumer<? extends T>> T html(C, String, String);
public static final <T, C extends TagConsumer<? extends T>> T html(C, String, Function1<? super HTML, Unit>);
```
Confirms: exactly one real JVM method per declared Kotlin overload (no currying in the real compiled jar
either — Kotlin itself has no curried parameter clauses; "curried" is purely about how Kettle's own TASTY
emission groups the Scala-visible clauses it synthesizes, never about the real Kotlin/JVM method shape).

### The exact candidate-generation gap (Mechanism 1), quoted from the live file
```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:2134-2137
val trailingRunStart = params.size - trailingDefaultRun
val nonTrailingDefaulted = (0 until trailingRunStart).filter { valueParameters[it].hasDefault }
val suffixes = listOf(emptySet<Int>()) +
    (1..trailingDefaultRun).map { k -> (params.size - k until params.size).toSet() }
```
When `trailingDefaultRun == params.size` (every parameter, including the trailing block, is defaulted),
`nonTrailingDefaulted` is empty and `suffixes` only ever contains whole-suffix drops — the single-element
"drop everything except the very last parameter" set is never produced for a run longer than 1.

### The TASTY pickler's single-clause hardcoding
```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:462-497
val clause = when {
    def.params.isNotEmpty() -> { /* builds exactly ONE PARAM-clause from def.params */ }
    def.hasParamClause -> { plain(buffer { it.writeByte(TastyFormat.EMPTYCLAUSE()) }) }
    else -> plain(ByteArray(0))
}
```
No loop, no list-of-clauses — `defDef` can emit at most: context clause, receiver clause, then this one
value clause. A second ordinary value clause has no code path at all today.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| N/A — this is an internal derivation-engine question, not an external library/tooling choice | N/A | N/A | N/A |

This phase has no external "state of the art" dimension — the research question is entirely about Kettle's
own derivation-engine internals and the real, pinned `kotlinx-html-jvm:0.12.0` artifact's own compiled shape,
both already directly measured above.

## Open Questions

1. **Does `html`'s own FIDELITY-01 collision get resolved by either mechanism, need its own sub-fix, or stay
   a disclosed residual?**
   - What we know: it is a distinct ambiguity (two real source overloads sharing a leading default), already
     disclosed and pinned in `102`/`103`-GATE-EVIDENCE.md, independent of the subset-generation gap Mechanism
     1 targets.
   - What's unclear: whether Scala 3's own overload-resolution rules offer ANY call shape (with either
     candidate mechanism's overloads available) that disambiguates the two `html` siblings without a source
     change on kotlinx-html's own side (not an option).
   - Recommendation: the phase's own plan should spend one measurement task proving or refuting this
     specifically for `html`, independent of the broader fix, since REQUIREMENTS.md's own wording explicitly
     carries `html`'s FIDELITY-01 collision inside HTMLDSL-04's scope ("`html` block overload (`FIDELITY-01`)
     and the curried-call-shape mechanism that generalizes it").

2. **Which of kotlinx-html's ~98 generic-receiver tag-builder functions have a 1-element vs. 2+-element
   contiguous trailing-defaulted run?**
   - What we know: `div`/`p` are confirmed 2-element (both `classes` and `block` defaulted, proven by the
     already-green zero-arg `p()` fixture); `html` is a distinct 2-overload-collision case, not a subset-gap
     case.
   - What's unclear: whether `body` and the ~95 other generic tag functions are uniformly 2-element (matching
     `div`/`p`) or some are 1-element (where the needed reduced overload, dropping only the leading
     parameter, may already exist and only need a regression check, not a new candidate).
   - Recommendation: a research/measurement task should classify every one of them from Kotlin source (not
     `javap` alone, per Pitfall 2 above) before the plan commits to Mechanism 1's exact scope.

3. **Would Mechanism 2's curried overload collide, on JVM descriptor, with the existing flat full-arity
   `primary` definition?**
   - What we know: a 2-clause `(classes)(block)` method and a flat `(classes, block)` method erase to the
     identical JVM descriptor.
   - What's unclear: whether Kettle would need to REPLACE the flat primary with the curried one (risking
     regressing every already-green single-combined-list fixture) or find a non-descriptor-colliding way to
     offer both — unmeasured by this research, a design decision for whichever plan picks Mechanism 2.
   - Recommendation: if Mechanism 2 is chosen at all, resolve this with a real `scalac`+JVM round trip before
     writing the production fix, not a TASTY-dump-only check.

4. **Does the regression surface named in Success Criterion 4 (kotlinx-datetime's `atStartOfDayIn`/
   `toInstant`, Arrow's and http4k's default-argument surfaces) include any trailing-function-typed-parameter
   shape at all, or are they all plain-value-typed defaults unaffected by either candidate?**
   - What we know: the shared mechanism (`defaultOverloadDroppedIndexSets`) is used by every default-argument
     function in every one of these libraries, so a change to it is reach-tested by the full existing
     `*ProofTest*` suite regardless of parameter shape.
   - What's unclear: whether any of these specific named functions ALSO has a trailing function-typed
     parameter (the only shape either candidate mechanism changes behavior for) — if none do, the regression
     risk to this list is purely "stays green," with zero behavior-change exposure, which simplifies SC4's own
     verification.
   - Recommendation: grep each named function's own real signature (`javap -p` on the pinned jar) for a
     trailing `kotlin.jvm.functions.FunctionN`/SAM-typed parameter before writing SC4's regression-sweep task;
     if none has one, SC4 reduces to "re-run the existing sweep, confirm unchanged."

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Gradle `test` task per module) |
| Config file | none — standard Gradle Kotlin JVM test setup, per-module `build.gradle.kts` |
| Quick run command | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` |
| Full suite command | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| HTMLDSL-04 | `div`/`p`-style bare single-block-arg call resolves (Mechanism 1 target) | consumer fixture | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (fixture `kotlinx-html-generic-receiver-omitted-default-gap`) | ✅ (currently `expect=compile-error`; flips to `expect=success` + real value when fixed) |
| HTMLDSL-04 | Explicit-`null`-plus-braces two-list call resolves (Mechanism 2 target) | consumer fixture | same runner, fixture `kotlinx-html-nested-body-toplevel-collision` | ✅ (currently `expect=compile-error`) |
| HTMLDSL-04 | `html`'s own 2-overload default collision count | whole-jar gate | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ (`assertEquals(2, htmlDefaultCollisions.size)` — must be re-measured and either reduced with a stated reason, or reconfirmed unchanged) |
| HTMLDSL-04 (SC4) | Zero regression across kotlinx-datetime/Arrow/http4k default-argument surfaces | real-library proof suite | `./gradlew :kettle-testkit:test --tests "*ProofTest*" --rerun` | ✅ (existing suite; base-vs-HEAD distinct-`$default(`-skip-line diff per `103-GATE-EVIDENCE.md`'s own methodology) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --rerun` (the two modules
  either candidate mechanism touches)
- **Per wave merge:** full 7-module suite, cache-cleared (`rm -rf ~/.kettle/consumer-cache` first, per
  `kettle-test-authoring`)
- **Phase gate:** full suite green (or every deviation individually attributed, per this project's own
  `*-GATE-EVIDENCE.md` convention) before `/gsd:verify-work`

### Wave 0 Gaps
None — every test file this phase needs already exists (`ConsumerFixtureFactoryTest`,
`KotlinxHtmlRealLibraryConsumerProofTest`, the three tripwire fixtures, the full `*ProofTest*` sweep). The
phase's own plan adds new fixture folders/assertions (per `kettle-test-authoring`'s GREEN-first/RED-first
split: the tripwire-flip tests are RED-first since they target unmodified-today behavior) but needs no new
framework or harness wiring.

## Sources

### Primary (HIGH confidence — direct code read or real-jar measurement, this session)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines ~2082-2155, the
  default-overload candidate generator; constructed and read directly)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (lines ~397-500, the
  `defDef` clause-emission logic)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` and
  `DefaultForwarderRuntimeBacking.kt` (full `DefaultForwarder` data model and body-emission code)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (lines ~254-320, `Scala3DefDef`'s own
  field list — confirms no multi-clause field exists)
- `javap -p` on the real, pinned `kotlinx-html-jvm-0.12.0.jar` (`~/.gradle/caches/modules-2/files-2.1/
  org.jetbrains.kotlinx/kotlinx-html-jvm/0.12.0/...`), this session, for `html`/`body`'s real compiled
  overload and `$default` shapes
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-{block-overload-gap,
  nested-body-toplevel-collision, generic-receiver-omitted-default-gap, generic-receiver-omitted-trailing-block,
  nested-chain-generic-body-root, div-toplevel-collision}/` (every fixture's `setup.properties`/
  `expected.check`/`.scala` source, read directly, this session)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt`
  (lines 1-270, the class KDoc and the `FIDELITY-01` collision-count assertion)
- `.planning/phases/102-.../102-GATE-EVIDENCE.md` and `.planning/phases/103-.../103-GATE-EVIDENCE.md`'s own
  "Scope Decision — curried call shape and html overload collision" sections

### Secondary (MEDIUM confidence)
- `.planning/phases/101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure/101-GATE-EVIDENCE.md`
  (the project's own cited `LOGCRASH-01` precedent) — read in full; notably this precedent resolved as a FULL
  FIX (all three of its success criteria PASS), not a narrowed scope, despite carrying the same "treat as a
  hypothesis to verify" framing. This phase's own verdict should not assume the precedent implies narrowing
  is the expected outcome — it implies measuring honestly and letting the real blast radius decide, which is
  what this document hands the plan the tools to do.

### Tertiary (LOW confidence)
None used — every finding above was independently confirmed by direct code read or real-artifact measurement
this session.

## Metadata

**Confidence breakdown:**
- Mechanism identification (both candidates, their exact code locations, and blast radius): HIGH — every
  claim is backed by a direct `Read` of the production file or a real `javap` run this session.
- `html`'s own FIDELITY-01 collision as a distinct, pre-existing mechanism: HIGH — independently re-measured
  against the real jar and cross-checked against two prior phases' own gate evidence.
- Final fix/narrow/disclose verdict: MEDIUM — this document hands the plan two concretely-scoped, evidence-
  backed candidates and the exact measurement tasks needed to choose between them, but does not itself run
  those final measurement tasks (classifying all ~98 tag functions' own defaulted-parameter shapes, and
  proving/refuting `html`'s own resolvability) — left for the phase's own research-gated plan, per this
  phase's explicit two-outcome, measure-before-deciding shape.

**Research date:** 2026-10-25
**Valid until:** No external dependency is time-sensitive (the pinned `kotlinx-html-jvm:0.12.0` jar and the
current `kettle-mapper`/`kettle-tasty-emitter` source are both already-fixed, version-controlled artifacts) —
valid until either the pinned kotlinx-html version changes or the named source files are modified by an
intervening phase.
