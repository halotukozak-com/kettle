# Phase 54: Overloaded Suspend/Non-Suspend Pairs - Research

**Researched:** 2026-09-24
**Domain:** Kettle mapper/emitter pipeline (Kotlin `suspend fun` / non-suspend `fun` same-name overload pair) — internal codebase archaeology, not an external library
**Confidence:** HIGH (every claim below is a direct code reading of this repo, cross-checked against the phase's own real test infrastructure; no external-library research applies to this phase)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None recorded as a `## Decisions` section — this phase's CONTEXT.md folds everything into `Claude's Discretion` below (there is no separately-headed "Decisions" section in the source file).

### Claude's Discretion
Codebase scout (prior session) found no founder-level gray area — this phase is expected to be closer to
Phase 51/53's "measure and verify" pattern than new mapper/pickler work:
- The mapper (`KotlinToScala3Mapper.kt`) has no name-keyed collision logic that would drop or merge a
  suspend/non-suspend pair — every `KFunctionDecl` maps independently into a plain `List<Scala3DefDef>`
  (`Scala3ClassDef.methods`/`Scala3ObjectDef.methods`, `kettle-model`'s `Scala3Tree.kt`), with no
  uniqueness invariant enforced on that list.
- `VarargOverloadDisambiguation.descriptorsOf` (`kettle-tasty-emitter`) already computes the suspend
  descriptor correctly (`effectiveReturn = OBJECT` when `isSuspend`, trailing `Continuation` param
  appended) — confirmed still accurate by `VarargOverloadDisambiguationSuspendTest.kt`. Since a suspend
  member's descriptor already diverges from any same-named non-suspend sibling (extra trailing param,
  `Object`-erased return), the two are "naturally" distinguishable at the JVM level the same way
  vararg-vs-array overloads are — `targetNames`' renaming path (used only when facade descriptors
  genuinely collide) is expected to never fire for this case, but that expectation itself should be
  measured against a real fixture, not assumed.
- Whether the real end-to-end proof reuses the `kettle-compiler-plugin` round-trip test harness pattern
  (established in Phase 53's `SuspendClassMemberRuntimeRoundTripTest.kt`) or adds a new dedicated
  `suspendFixture` source set to `kettle-testkit` (mirroring `varargFixture`/`Echo.kt`'s
  `VarargFixtureTest.kt` — the closest existing same-name-overload precedent, proving two colliding
  `merge(...)` overloads both link and execute) is left to the planner/executor's judgment based on which
  is more consistent with this phase's actual measured needs.
- One edge case flagged by the scout, worth a deliberate measure-not-assume check during planning/Wave 0:
  a non-suspend sibling that itself happens to take a trailing `Continuation`-typed parameter or return an
  `Object`-boxed value (a contrived but not impossible shape) — confirm this doesn't produce a genuine
  descriptor collision before assuming the general case is fully covered.
- TASTY itself does not structurally forbid two same-named `DefDef`s in one template (confirmed: the
  mapper's own existing collision-refusal comments describe the failure mode as a real scalac
  double-definition error at the CONSUMER's compile time, i.e. ordinary Scala/JVM overload-uniqueness
  enforcement by the reading compiler — not a TASTY pickle-format restriction). This phase's SC1
  ("confirmed via direct TASTY inspection, not assumed from JVM overload resolution alone") should still
  independently verify this via a real TASTY dump, per the phase's own stated skepticism.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SUSPEND-05 | Overloaded suspend/non-suspend pairs sharing the same declared name derive as two distinguishable, independently callable Scala members — new TASTY-emitter territory (two same-name members differing only by a trailing `using` clause and a union return type), proven via a dedicated test, not assumed to fall out of SUSPEND-02 for free | Mapper-, pickler- and runtime-backing-level code reading below confirms all three pipeline stages already treat a suspend/non-suspend pair as two independent entries with no collision/merge logic; identifies the exact three-tier test shape (mapper-unit, direct-TASTY-inspection, real-JVM execution) needed to *prove* rather than assume this, and names the one blind spot (`JvmErasure.overloadKey` ignores `isSuspend`/`trailingUsingParam`) worth a dedicated regression test even though it is proven harmless today |
</phase_requirements>

## Summary

This phase requires no new production code by default — it is a verification phase in the Phase 51/53
tradition ("measure, don't assume"). Direct reading of all three pipeline stages that could plausibly drop,
merge, or misname a same-named suspend/non-suspend pair (mapper collision guards, `VarargOverloadDisambiguation`
descriptor computation + collision renaming, and `Scala3TreePickler`'s per-`DefDef` emission) confirms **none
of them key on member name alone** — every one of them either operates on the JVM-erased descriptor (which a
suspend member's trailing `Continuation` parameter and `Object`-erased return already diverge on) or emits each
`Scala3DefDef` independently with no cross-member uniqueness check. The one blind spot found —
`kettle-mapper`'s `JvmErasure.overloadKey` (used only by `resolveDefaultOverloadCollisions`'s guard) does **not**
account for `isSuspend`/`trailingUsingParam`, so a suspend member and its same-parameter-list non-suspend twin
compute the *same* erasure key — is proven harmless by the guard's own explicit branch ("a collision between two
REAL, user-declared members is a pre-existing condition this guard deliberately does not change behaviour for —
keep the prior shape"), but is exactly the kind of thing that should get an explicit named regression test rather
than stay an implicit, undocumented invariant.

The phase's two success criteria map to two genuinely distinct proof mechanisms that both need building:
(1) a **direct TASTY inspection** proving Kettle's own emitted (not a reference scalac program's) bytes carry
two `DEFDEF`s under the same name with diverging clause/return shapes, using either the symbol-level
`tastyquery`-backed `TastyInspector` (`kettle-testkit`'s main sourceset) or the byte-tag-level
`AstDecoder`/`TastyDump` (`kettle-tasty-emitter`'s test sourceset, module-local); and (2) a **real end-to-end
JVM round-trip**, reusing either the `kettle-compiler-plugin` harness pattern (Phase 53's
`SuspendClassMemberRuntimeRoundTripTest.kt`) or the `kettle-testkit` fixture-jar pattern
(`VarargFixtureTest.kt`'s `merge` overload precedent). Both existing patterns are real, working, and directly
adaptable — no new test infrastructure category is needed, only a new fixture shape (same name, one `suspend`,
one not) run through existing tooling.

**Primary recommendation:** Treat this as a single measurement/proof plan (mirroring 53-01/53-03's shape): add
one fixture with a same-named suspend/non-suspend pair (plus the flagged edge case — a non-suspend sibling with
a `Continuation`-shaped or `Object`-shaped signature), run it through the real pipeline, assert at the
mapper-unit level that both `Scala3DefDef`s survive `resolveDefaultOverloadCollisions`/`resolveOperatorAliasCollisions`
with `isSuspend` diverging correctly, assert at the TASTY level (via `TastyInspector`/`AstDecoder`) that two
distinct `DEFDEF`s exist with diverging clause/return shape, and assert at the JVM level that both overloads
compile and execute correctly from real Scala consumer code. No mapper/pickler/runtime-backing production code
change is expected unless Wave 0 measurement surfaces a real discrepancy (in which case, fix it narrowly and
name it, following this project's established `UnsupportedConstruct`/`RuntimeBackingKind` naming conventions).

## Standard Stack

Not applicable in the conventional sense — this phase touches zero third-party libraries. The "stack" is
entirely this repository's own existing test/inspection tooling:

| Tool | Location | Purpose | Why It's the Right Tool Here |
|------|----------|---------|-------------------------------|
| `TastyInspector` (wraps `tasty-query`) | `kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt` | Symbol-level semantic view over emitted `.tasty`/`.class` — `topLevelClass`/`moduleClass`, `declaredNames`, `parentNames` | Already visible from `kettle-compiler-plugin`'s test sourceset (`testImplementation(project(":kettle-testkit"))` pulls in `kettle-testkit`'s MAIN sourceset, which is where this class lives) — no new dependency wiring needed. Currently only exposes `declaredNames` (a flat name list, useful for existence but not for clause-shape); may need one new method (e.g. returning `Symbols.Symbol` list per name, or a per-overload signature string) to satisfy SC1's "diverging descriptors" requirement precisely — a small, additive, in-repo change, not new plumbing |
| `AstDecoder` + `TastyDump` | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/` | Byte-tag-level TASTY AST decode — walks `DEFDEF`/`PARAM`/`SPLITCLAUSE`/`GIVEN` tags directly | The tool `TrailingUsingClauseGroundTruthTest.kt` and `UnionReturnTypeShapeAcceptanceTest.kt`'s sibling ground-truth tests already use for exactly this kind of "prove the pickled clause shape, not just that scalac accepts it" claim. **Module-scoped**: only visible from `kettle-tasty-emitter`'s own test sourceset, not from `kettle-compiler-plugin` or `kettle-testkit` tests. If the phase's TASTY-inspection proof needs this depth of detail (multiple `DEFDEF` tags under one name, each with its own clause-tag sequence), the test likely belongs in `kettle-tasty-emitter/src/test`, driven over a hand-built `Scala3SourceUnit` (mirroring `UnionReturnTypeShapeAcceptanceTest`'s own two-suspend-method `FACADE_UNIT`, extended with a same-named non-suspend sibling) rather than a full compiler-plugin pipeline run |
| `DerivedTastyInspector` | `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyInspector.kt` | Narrower TASTY section-framing reader (name-table + section bytes only, no AST decode) | Deliberately does NOT decode individual `DEFDEF` nodes (see its own KDoc) — not sufficient alone for SC1's "diverging descriptors" claim, but confirms the general TASTY-parsing tool family already exists at the `kettle-testkit` layer if a lighter-weight check is all that's needed |
| `KettleEmittedClasspath` / `ScalaOracle` | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/` | Drives the real compiler-plugin pipeline (kotlinc → IR extractor → mapper → emitter) then compiles/executes real Scala consumer code | Exact pattern `SuspendClassMemberRuntimeRoundTripTest.kt` (Phase 53) already uses; directly reusable for a same-named suspend/non-suspend fixture with zero new plumbing |
| `DerivedJarAssembler` / `ConsumerJarOracle` | `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` | Drives the real consumer-side pipeline (plain kotlinc jar → metadata front-end → mapper → emitter → derived jar) then compiles/executes real Scala consumer code against the derived jar | Exact pattern `VarargFixtureTest.kt` already uses for its own same-named-overload (`merge`) collision proof — the closest existing precedent for THIS phase's exact shape (two same-named overloads, one needing disambiguation logic exercised, both independently callable) |

**No installation step** — everything needed already exists as `testImplementation`/`api` dependencies in this
repo's own `build.gradle.kts` files (confirmed: `kettle-compiler-plugin/build.gradle.kts` already declares
`testImplementation(libs.tasty.query)` and `testImplementation(project(":kettle-testkit"))`; `kettle-tasty-emitter`
already has its own `AstDecoder`/`TastyDump` test-support files in-tree).

**Version verification:** Not applicable — no new package versions to pin; this phase consumes only in-repo
code and the already-pinned `tasty-query`/`tasty-core`/Kotlin/Scala versions this project's `gradle.properties`
already fixes (unchanged by this phase).

## Architecture Patterns

### Where a same-named suspend/non-suspend pair passes through the pipeline

```
KFunctionDecl (isSuspend: Boolean, per-declaration)      -- kettle-model/intermediate/KotlinDecls.kt
        │  KotlinToScala3Mapper.mapFunction (kettle-mapper)
        ▼
Scala3DefDef (isSuspend, trailingUsingParam)              -- one INDEPENDENT entry per Kotlin function,
        │                                                    no name-keyed merge/dedup anywhere in the mapper
        │  resolveDefaultOverloadCollisions (erasure-key guard, name-blind to isSuspend but NEVER drops
        │  a real user-declared member — only drops SYNTHESIZED default-forward overloads)
        │  resolveOperatorAliasCollisions (scoped to operatorAlias != null only, never touches isSuspend)
        ▼
Scala3ClassDef.methods / Scala3ObjectDef.methods: List<Scala3DefDef>   -- plain list, no uniqueness invariant
        │  VarargOverloadDisambiguation.descriptorsOf(def)   -- kettle-tasty-emitter
        │    effectiveReturn = if (def.isSuspend) OBJECT else def.returnType
        │    trailing = trailingUsingParam?.type  (appended AFTER own params, AFTER vararg-Seq substitution)
        │    → suspend and non-suspend siblings ALWAYS produce different `host`/`facade` descriptors
        │      whenever the suspend member's trailing Continuation param differs from the non-suspend twin
        ▼
VarargOverloadDisambiguation.targetNames(objectDef.methods)   -- groups by (name, facade-descriptor);
        │  suspend/non-suspend pair never lands in the same group (different facade descriptor) → NEVER
        │  renamed, NEVER flagged as a "could not disambiguate" collision
        ▼
RuntimeBackingSpec.facadeForwarders / classMemberSuspendForwarder
        │  routes suspend defs into a SEPARATE `suspendForwarders` list (RuntimeBackingKind.SUSPEND_FORWARD),
        │  non-suspend defs into the ordinary `forwarders` list — both keyed by
        │  VarargOverloadDisambiguation.keyOf(def) = name + "|" + descriptorsOf(def).host, which ALSO
        │  diverges for the pair (same reason)
        ▼
Scala3TreePickler.pickleObject / pickleDefDef
        │  each Scala3DefDef pickles its OWN name/params/tpt/rhs/flags independently — no name-keyed
        │  uniqueness check anywhere in the pickler; `def.isSuspend` only controls (a) whether the
        │  trailing `using` clause is written and (b) whether the return type is ORtype-wrapped
        ▼
Two independent DEFDEF entries in the SAME TASTY template, same declared name, diverging clause/return shape
```

### Pattern 1: Mapper-unit assertion (mirrors `SuspendMappingTest.kt`, Phase 51-02)
**What:** Hand-construct or drive-through-mapper a Kotlin source with `fun f(...)` / `suspend fun f(...)`
sharing a name, assert the resulting `List<Scala3DefDef>` contains exactly two entries named `f`, one with
`isSuspend = true` and a non-null `trailingUsingParam`, the other with `isSuspend = false` and
`trailingUsingParam = null` — and that neither is silently dropped by `resolveDefaultOverloadCollisions` or
`resolveOperatorAliasCollisions`.
**When to use:** First rung of the proof — cheapest, fastest, isolates the mapper stage.
**Precedent:** `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt`.

### Pattern 2: Direct TASTY inspection (satisfies SC1 literally)
**What:** Either (a) symbol-level via `TastyInspector.declaredNames`/a small new signature-returning method
over the derived class/object, or (b) byte-tag-level via `AstDecoder`/`TastyDump` walking for two `DEFDEF`
nodes named `f` and diffing their `clauseTags()`/return-type child shape (mirrors
`TrailingUsingClauseGroundTruthTest`'s `defDefNamed`/`clauseTags` helpers, but must find TWO matches for
one name instead of asserting `singleOrNull()`).
**When to use:** The phase's own SC1 language ("confirmed via direct TASTY inspection, not assumed from JVM
overload resolution alone") makes this non-optional — a pure end-to-end JVM execution test alone (Pattern 3)
would prove callability but not the specific TASTY-shape claim SC1 asks for.
**Precedent:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TrailingUsingClauseGroundTruthTest.kt`
(byte-tag level, but over a REFERENCE scalac program, not Kettle's own emission);
`UnionReturnTypeShapeAcceptanceTest.kt` (Kettle's own emission, via `Scala3TastyEmitter().writeTo(...)`
over a hand-built `Scala3SourceUnit`, but only proves scalac ACCEPTS the shape, not a byte-level DEFDEF-count
assertion — would need combining with `AstDecoder` to fully satisfy SC1's wording).

### Pattern 3: Real end-to-end JVM round-trip (satisfies SC2)
**What:** Compile a real Kotlin fixture with the same-named pair, run it through the real Kettle pipeline
(either front-end), compile real Scala consumer code calling BOTH overloads, execute on a real JVM, assert
each returns its own distinct correct result (following this project's `run: T` / `Await.result` idiom for
the suspend leg).
**When to use:** Mandatory per SC2's literal wording ("executed on a real JVM, each returning its own correct
result").
**Precedent (compiler-plugin path):** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`.
**Precedent (consumer/testkit-fixture path):** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt`'s
`` `two colliding merge vararg overloads both link and execute with real T-star syntax` `` test — the closest
same-name-overload real-execution precedent in the whole repo (two `fun merge(...)` overloads, both linked
and executed via `ConsumerJarOracle`).

### Anti-Patterns to Avoid
- **Assuming JVM overload resolution alone proves the TASTY shape:** SC1 explicitly forbids this — a test
  that only compiles/runs a Scala consumer and observes correct dispatch (Pattern 3) does not, by itself,
  confirm the FACADE itself carries two distinct pickled `DEFDEF`s versus, say, one `DEFDEF` plus a
  mistakenly-collapsed/renamed second member that happens to still resolve via some other path. Pattern 2 is
  required, not optional, even though Pattern 3 is expected to pass easily given the codebase's actual state.
- **Building new collision-avoidance machinery preemptively:** the vararg-style `targetNames` renaming
  machinery exists specifically for cases where TWO overloads' FACADE descriptors coincide (e.g. two vararg
  overloads whose Seq-erased shape collapses). A suspend/non-suspend pair's descriptors diverge by
  construction (trailing Continuation param, Object-erased return) — there is no reason to route them through
  `targetNames` or invent a parallel mechanism unless Wave 0 measurement finds an actual real-fixture
  collision (see the flagged edge case below).
- **Testing only the "obviously different signature" shape:** the flagged edge case (a non-suspend sibling
  whose OWN real signature already ends in a `Continuation`-typed parameter, or already returns an
  `Object`-erased/boxed type) is the one shape where `descriptorsOf`'s suspend/non-suspend divergence could
  theoretically coincide by accident. Measure it explicitly, don't assume the general case covers it.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Reading a `.tasty` file's AST to find/count `DEFDEF` nodes by name | A new bespoke TASTY byte-walker | `AstDecoder`/`TastyDump` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/`) | Already handles header parsing, name-table decode, and recursive tag-tree construction; `TrailingUsingClauseGroundTruthTest`'s `defDefNamed`/`clauseTags` helpers are a near-verbatim template for this phase's exact need (just relax `singleOrNull()` to allow/require exactly two matches) |
| Symbol-level semantic queries over emitted TASTY (declared member names, signatures) | Hand-rolled classfile/tasty parsing | `TastyInspector` (`kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt`), backed by the real `tasty-query` library | Already wired as a dependency from every module that might need it; extending it with one more method (if needed) is strictly additive, in-repo, low-risk |
| JVM-erasure descriptor computation for a `Scala3DefDef` | A third hand-rolled erasure table | `JvmErasure.descriptorOf`/`overloadKey` (`kettle-mapper`) or `JvmDescriptors.descriptorOf`/`methodDescriptor` (`kettle-tasty-emitter`) — pick whichever the test's OWN module can reach | These are DELIBERATE duplicates of each other (documented in `JvmErasure.kt`'s own KDoc, mirroring `CaseClassRuntimeBacking`/`EnumRuntimeBacking`'s precedent) because of a one-way `api` dependency boundary (`kettle-mapper` cannot see `kettle-tasty-emitter`); do not add a third copy, reuse whichever of the two is already reachable from the new test's module |
| Real Kotlin→Kettle→Scala compile/execute round-trip harness | A new ad-hoc test-fixture compile pipeline | `KettleEmittedClasspath`/`ScalaOracle` (compiler-plugin path) or `DerivedJarAssembler`/`ConsumerJarOracle` (consumer/testkit path) | Both are the project's own, already-hardened, already-used-dozens-of-times harnesses; a hand-rolled third path would duplicate a huge amount of scalac/kotlinc-invocation plumbing for zero benefit |

**Key insight:** This entire phase's tooling need is already built and load-bearing elsewhere in the repo.
The work is fixture design + assembling existing tools into one dedicated proof, not new infrastructure.

## Common Pitfalls

### Pitfall 1: Treating `JvmErasure.overloadKey`'s isSuspend-blindness as a real bug to "fix"
**What goes wrong:** A cursory read of `overloadKey` (it ignores `trailingUsingParam` and does not special-case
`isSuspend`) looks like exactly the kind of gap this phase should close.
**Why it happens:** The function's KDoc doesn't call out the suspend case at all — it predates SUSPEND-02..04.
**How to avoid:** Read `resolveDefaultOverloadCollisions`'s actual fold logic before "fixing" anything: when a
key collision is found and `def.defaultForward == null` (i.e., a REAL user-declared member — which is exactly
what a suspend/non-suspend pair with identical ordinary-parameter lists would be), the function takes the
`seen to (kept + def)` branch — the def is KEPT, not dropped, specifically because "a collision between two
REAL, user-declared members is a pre-existing condition this guard deliberately does not change behaviour
for." So no defs are silently lost. Verify this holds for the specific fixture shape chosen (same ordinary
parameter list on both the suspend and non-suspend member) with a dedicated mapper-unit test rather than either
assuming it's broken or assuming it's fine without a regression test.
**Warning signs:** If a future refactor ever makes `resolveDefaultOverloadCollisions` also drop real,
non-`defaultForward`-tagged members on a key collision, a suspend/non-suspend pair with matching ordinary
parameters would silently lose one member — a named regression test here is cheap insurance against that,
and is a natural Wave 0 task even though no fix is currently needed.

### Pitfall 2: Conflating "one front-end proves it" with "the phase proves it"
**What goes wrong:** SUSPEND-01 established that suspend detection must work through BOTH front-ends
(compiler-plugin's `IrSimpleFunction.isSuspend` and the consumer/metadata path's `KmFunction.isSuspend`).
SUSPEND-05's own success criteria do not explicitly demand testing through both front-ends, but a reader could
assume single-front-end coverage is automatically sufficient evidence for "the whole system."
**Why it happens:** Only one of the two existing precedents (compiler-plugin `SuspendClassMemberRuntimeRoundTripTest`
vs. testkit `VarargFixtureTest`) is easiest to reuse depending on which one the planner picks — picking one
does not by itself re-prove SUSPEND-01's own already-Validated claim, so this is not a hard requirement, but
worth a deliberate, stated choice (and optionally a cheap second-front-end smoke check) rather than an
accidental omission.
**How to avoid:** State explicitly in the plan which front-end(s) the chosen fixture is driven through, and
why that is sufficient for SC1/SC2 as literally written (both success criteria are front-end-agnostic in their
wording — they talk about "a Kotlin type," "two distinguishable Scala members," never naming a front-end).
**Warning signs:** None expected to surface as an actual failure — this is a scope-clarity pitfall, not a
functional one.

### Pitfall 3: Picking a fixture where the non-suspend sibling's own signature accidentally matches a suspend descriptor shape
**What goes wrong:** The flagged edge case — `fun f(c: Continuation<Int>): Any` as the deliberate non-suspend
twin of `suspend fun f(): Int` — is the one shape where `descriptorsOf`'s divergence rule (`effectiveReturn =
OBJECT` + trailing `Continuation` param, ONLY for `isSuspend`) could coincidentally produce matching `host`
descriptors for both members, since the non-suspend member's OWN real parameter is already
`kotlin.coroutines.Continuation` and its own return, if `Any`, already erases to `Object`.
**Why it happens:** `descriptorsOf`'s suspend-only branch appends `trailingUsingParam` AFTER `own` params —
for an ordinary (non-suspend) member, `own` already includes whatever real parameters the user declared,
which could itself end in a `Continuation`-typed parameter with no `trailingUsingParam` involved at all.
**How to avoid:** Include this exact contrived shape as one deliberate fixture case (not skipped as
"unrealistic") and directly assert `descriptorsOf(suspendDef).host != descriptorsOf(nonSuspendDef).host` — OR,
if a real collision is measured, treat it as a genuine, real, located finding requiring its own
`UnsupportedConstruct`-style refusal, exactly the way Phase 51's `SUSPEND_VALUE_CLASS_COMPOUNDING` handled its
own measured edge case, rather than silently ignoring it.
**Warning signs:** A `NoSuchMethodError` or ambiguous-dispatch failure at the JVM-execution rung (Pattern 3)
specifically for this one fixture case, while every "ordinary" same-name pair passes cleanly.

## Code Examples

### Confirmed-accurate suspend descriptor divergence (`VarargOverloadDisambiguation.descriptorsOf`)
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt (L38-55)
fun descriptorsOf(def: Scala3DefDef): ForwarderDescriptors? {
    val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
    val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
    val own = def.params.map { it.type }
    val trailing = listOfNotNull(def.trailingUsingParam?.type)
    val effectiveReturn = if (def.isSuspend) Scala3TypeRef.OBJECT else def.returnType
    val host = JvmDescriptors.methodDescriptor(leading + own + trailing, effectiveReturn, typeParamBounds)
    // ... vararg-only Seq/Array facade divergence below, irrelevant to this phase's baseline case
}
```

### Confirmed collision-safety of `resolveDefaultOverloadCollisions` for real (non-synthesized) members
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt (L1052-1079)
private fun resolveDefaultOverloadCollisions(defs: List<Scala3DefDef>, ownerFullName: String): List<Scala3DefDef> =
    defs.fold(emptySet<String>() to emptyList<Scala3DefDef>()) { (seen, kept), def ->
        val key = JvmErasure.overloadKey(def)
        when {
            key !in seen -> (seen + key) to (kept + def)
            def.defaultForward == null -> seen to (kept + def) // REAL member: always kept, never dropped
            else -> { /* refuse + drop only a SYNTHESIZED default-forward overload */ seen to kept }
        }
    }.second
```

### Existing same-name-pair TASTY-level test template to extend (`TrailingUsingClauseGroundTruthTest`)
```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TrailingUsingClauseGroundTruthTest.kt (L38-48)
private fun defDefNamed(roots: List<AstNode>, defName: String): AstNode {
    val found = mutableListOf<AstNode>()
    fun visit(n: AstNode) {
        if (n.tag == TastyFormat.DEFDEF() && n.name == defName) found += n
        n.children.forEach(::visit)
    }
    roots.forEach(::visit)
    return found.singleOrNull() ?: error("expected exactly one DEFDEF named '$defName', found ${found.size}")
}
// For THIS phase: relax to `found.also { check(it.size == 2) { ... } }` and diff each entry's
// `.clauseTags()` (SPLITCLAUSE/PARAM/EMPTYCLAUSE sequence) plus return-type child shape (ORtype-wrapped
// vs. bare) to confirm the two DEFDEFs genuinely diverge, not merely coexist.
```

## State of the Art

Not externally applicable — no library/ecosystem "old vs current approach" table exists for this internal
phase. The relevant "state of the art" is this repository's own accumulated Phase 49-53 measurement, all of
which already converges on the conclusion this phase needs to re-confirm narrowly:

| Prior phase's finding | Relevance to Phase 54 |
|------------------------|--------------------------|
| 51-01/51-03: `VarargOverloadDisambiguation.descriptorsOf` is suspend-aware, unmodified, zero new emission path needed for suspend forwarding | Directly establishes the descriptor-divergence mechanism this phase's proof leans on |
| 51-02: a suspend member's own default-argument compounding gets a NAMED refusal (`SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`), never silently dropped or silently "worked around" | Precedent for HOW to handle it if Wave 0 measurement finds a real, contrived-edge-case collision (Pitfall 3) — name it, refuse it loudly, don't silently patch around it |
| 53-01/53-03: every class/interface-body suspend member shape (concrete, abstract, interface-default, open/override) was measured against real kotlinc descriptors before being trusted | Same "measure the real descriptor, don't assume from the mapping rule alone" discipline this phase's SC1 explicitly demands |

## Open Questions

1. **Does `TastyInspector` need a new method, or is `AstDecoder`/`TastyDump` (module-scoped to `kettle-tasty-emitter`) the right home for the TASTY-inspection test?**
   - What we know: `TastyInspector.declaredNames` returns a flat name list (would show `["f", "f"]` for the
     pair, proving EXISTENCE of two entries but not their diverging clause/return shape). `AstDecoder`/`TastyDump`
     can inspect clause tags and return-type shape precisely, but only from `kettle-tasty-emitter`'s own test
     sourceset, not from `kettle-compiler-plugin` or `kettle-testkit`.
   - What's unclear: whether SC1 is satisfied by "two distinct DEFDEF nodes exist, one with a trailing PARAM
     tagged GIVEN and an ORtype return, the other without" (achievable today via `AstDecoder` over a hand-built
     `Scala3SourceUnit`, `kettle-tasty-emitter`-local, Pattern 2/`UnionReturnTypeShapeAcceptanceTest`-style) or
     whether it additionally requires this to be observed on TASTY emitted through the FULL real pipeline
     (kotlinc → mapper → emitter, `kettle-compiler-plugin`/`kettle-testkit`-scoped, where only the shallower
     `TastyInspector`/`DerivedTastyInspector` tools are currently reachable).
   - Recommendation: the planner should default to BOTH — a `kettle-tasty-emitter`-local `AstDecoder` test over
     a hand-built two-member `Scala3SourceUnit` (cheapest, most precise, proves the PICKLER's own byte-shape
     claim in isolation) PLUS a real-pipeline test using whichever of `TastyInspector`/`DerivedTastyInspector`
     is sufficient to prove existence-of-two-and-correct-`isSuspend`-dispatch on the ACTUAL kotlinc-derived
     facade (satisfying "not assumed from JVM overload resolution alone" end-to-end, not just in isolation).
     If `TastyInspector.declaredNames`'s flat list proves insufficient for the real-pipeline leg, extend it
     with one additive method rather than reaching for module-local `AstDecoder` from outside its module.

2. **Compiler-plugin path, consumer/testkit-fixture path, or both, for the real-execution proof (SC2)?**
   - What we know: both harnesses are real, working, and directly reusable with no new plumbing (Pattern 3
     above). Phase 53's nearest precedent used the compiler-plugin path; `VarargFixtureTest`'s nearest
     same-name-overload precedent used the testkit-fixture path.
   - What's unclear: CONTEXT.md explicitly leaves this to planner/executor discretion "based on which is more
     consistent with this phase's actual measured needs" — there is no forcing requirement either way.
   - Recommendation: default to the compiler-plugin path (Pattern 3, compiler-plugin variant) for the primary
     proof, since it is the more direct precedent for suspend specifically (Phase 53) and needs zero new
     Gradle source-set wiring; add a testkit-fixture (`suspendFixture`-style) variant only if Wave 0 finds a
     reason the consumer/metadata front-end path needs separate coverage for this specific shape (e.g. if the
     metadata front-end's own `isSuspend` detection has any name-collision-adjacent behavior the IR front-end
     doesn't — no evidence of this today, but it is the one place SUSPEND-01's "both front-ends" framing could
     resurface a front-end-specific gap).

3. **Is a mapper/pickler/runtime-backing production code CHANGE expected at all, or is this purely a proof-writing phase?**
   - What we know: every piece of code read for this research (mapper collision guards, descriptor computation,
     pickler emission, runtime-backing forwarder routing) already treats a suspend/non-suspend pair correctly
     by construction, with no name-keyed logic that could misbehave for this specific shape.
   - What's unclear: whether the flagged edge case (Pitfall 3 — a non-suspend sibling whose own real signature
     already ends in a `Continuation`-typed parameter or `Object`-erased return) actually collides in practice;
     this can only be settled by real measurement, not code reading alone.
   - Recommendation: plan Wave 0 as measurement-first (exactly the 51-01/53-01 pattern) with the fix-if-needed
     step explicitly conditional on what Wave 0 finds, rather than pre-committing to "zero production code
     changes" or "a new refusal is needed" before the fixture is actually run.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module — `libs.junit.jupiter` + `libs.junit.platform.launcher`, consistent across every module referenced in this research |
| Config file | Per-module `build.gradle.kts` (no central JUnit config file); no dedicated Phase 54 config exists yet |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*Suspend*Overload*"` (once the mapper-unit test class exists) — or narrower, per exact new test class name chosen by the plan |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test` (the four modules this phase's proof spans) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|-------------|
| SUSPEND-05 (mapper stage) | Same-named suspend/non-suspend pair survives mapping as two independent `Scala3DefDef`s with correctly diverging `isSuspend`/`trailingUsingParam`, never dropped by `resolveDefaultOverloadCollisions` | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (extend existing class) or a new dedicated test class | ✅ existing file to extend: `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` — new test method(s) needed, Wave 0 |
| SUSPEND-05 SC1 (TASTY shape) | Two distinct `DEFDEF` nodes under one name in Kettle's own emitted TASTY, with diverging clause-tag/return-type shape | unit/acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*<NewTestClassName>*"` | ❌ Wave 0 — new test class, likely `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendOverloadShapeAcceptanceTest.kt` or similar, modeled on `UnionReturnTypeShapeAcceptanceTest.kt` + `AstDecoder` |
| SUSPEND-05 SC2 (real JVM execution) | Both overloads independently callable from real compiled Scala consumer code, each returning its own correct result, on a real JVM | integration/e2e | `./gradlew :kettle-compiler-plugin:test --tests "*SuspendOverload*"` (or `:kettle-testkit:test` if the fixture-jar path is chosen instead) | ❌ Wave 0 — new test class or new test methods on an existing round-trip test class |

### Sampling Rate
- **Per task commit:** the specific new/extended test class's own Gradle test task (module-scoped, `--tests` filtered)
- **Per wave merge:** full module test suites for every module touched (`kettle-mapper`, `kettle-tasty-emitter`, and whichever of `kettle-compiler-plugin`/`kettle-testkit` was chosen for SC2)
- **Phase gate:** all four candidate modules' full suites green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] A Kotlin fixture source with a same-named suspend/non-suspend pair (at minimum: matching ordinary
      parameter lists — the "natural" case — plus the flagged contrived edge case from Pitfall 3) — needed
      before any of the three test tiers above can run
- [ ] Extension of `SuspendMappingTest.kt` (or a new mapper-unit test file) asserting both `Scala3DefDef`s
      survive mapping with correct `isSuspend`/`trailingUsingParam` divergence
- [ ] A new TASTY-shape test (module: `kettle-tasty-emitter`) asserting two `DEFDEF` nodes exist under one
      name with diverging clause/return shape — likely needs `AstDecoder`'s `defDefNamed`-style helper relaxed
      to expect exactly two matches, applied to a hand-built two-member `Scala3SourceUnit` AND/OR TASTY pulled
      from a real pipeline run (see Open Question 1)
      — if the real-pipeline leg needs it, possibly a small additive method on `TastyInspector` (`kettle-testkit`
      main sourceset) to surface per-overload signature detail beyond the current flat `declaredNames`
- [ ] A new or extended real end-to-end JVM round-trip test (module: `kettle-compiler-plugin` per default
      recommendation, or `kettle-testkit` if the fixture-jar path is chosen) proving both overloads execute
      correctly and return distinct correct results

## Sources

### Primary (HIGH confidence — direct code reading of this repository, 2026-09-24)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` — `descriptorsOf`/`targetNames`/`keyOf` (confirmed suspend descriptor divergence and collision-grouping behavior)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `resolveDefaultOverloadCollisions`, `resolveOperatorAliasCollisions` (confirmed no name-keyed drop/merge logic for real members)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` — `overloadKey`/`descriptorOf` (confirmed isSuspend-blindness, confirmed harmless per the guard's own real-member branch)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3ClassDef.methods`/`Scala3ObjectDef.methods` (confirmed plain `List<Scala3DefDef>`, no uniqueness invariant)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `defDef`/`pickleObject` region (confirmed each `DefDef` pickles independently, `isSuspend` only controls trailing-clause and return-type wrapping, no name uniqueness check)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — `facadeForwarders`, `suspendMemberSpec`, `resolveVarargDescriptorCollisions` regions (confirmed suspend forwarders routed to a separate named list, keyed by a descriptor that already diverges from a non-suspend sibling)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TrailingUsingClauseGroundTruthTest.kt` and `UnionReturnTypeShapeAcceptanceTest.kt` — confirmed the existing TASTY-shape-proof tooling and pattern (`AstDecoder`, hand-built `Scala3SourceUnit` + `Scala3TastyEmitter().writeTo`)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt` — confirmed the `tasty-query`-backed symbol-level inspection tool and its current (narrow) API surface
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyInspector.kt` — confirmed the narrower section-framing-only TASTY reader and its deliberate scope limits
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` — confirmed the compiler-plugin real-execution harness pattern (Phase 53 precedent)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` + `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` — confirmed the closest existing same-name-overload real-execution precedent (`merge` collision test)
- `kettle-compiler-plugin/build.gradle.kts`, `kettle-testkit/build.gradle.kts` — confirmed module dependency wiring (`tasty-query`, `kettle-testkit` main sourceset visibility)
- `.planning/REQUIREMENTS.md`, `.planning/STATE.md` — confirmed SUSPEND-05's exact wording and Phase 49-53's own measured findings this phase builds on
- `.planning/phases/54-overloaded-suspend-non-suspend-pairs/54-CONTEXT.md` — user/prior-session decisions and discretion framing

### Secondary (MEDIUM confidence)
None — this phase required no external-library or web research; every claim traces to a primary in-repo source.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Pipeline behavior (mapper/pickler/runtime-backing all treat the pair as independent, no drop/merge): HIGH — directly read every relevant code path, cross-checked against existing passing tests (`VarargOverloadDisambiguationSuspendTest`, `SuspendMappingTest`)
- Test-tooling availability/reuse (TastyInspector/AstDecoder/round-trip harnesses): HIGH — every tool cited is already in-tree, already used for closely analogous proofs
- The one open risk (Pitfall 3's contrived edge case) and the exact TASTY-inspection depth SC1 requires (Open Question 1): MEDIUM — code reading confirms the mechanism but not the real-fixture outcome; genuinely requires Wave 0 measurement, not assumable from this research alone

**Research date:** 2026-09-24
**Valid until:** Stable — this research is scoped to this repository's own current mapper/pickler/runtime-backing implementation (Phases 44-53), not an external, independently-evolving library; re-validate only if a later phase changes `VarargOverloadDisambiguation`, `resolveDefaultOverloadCollisions`, or `Scala3TreePickler`'s per-`DefDef` emission logic.
