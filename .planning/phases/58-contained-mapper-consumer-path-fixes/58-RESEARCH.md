# Phase 58: Contained Mapper & Consumer-Path Fixes - Research

**Researched:** 2026-09-28
**Domain:** Kettle's internal Kotlin→Scala-3-TASTY engine (kettle-mapper, kettle-tasty-emitter,
kettle-metadata-frontend, kettle-consumer-support) — four independent, low-file-contention residuals
**Confidence:** HIGH for DOCTOR-01 and EXTRACT-07's integration points and FIDELITY-15's root cause (all
directly grounded in this session's own source reads); MEDIUM for DEFARG-04 (mapper-side gate is HIGH
confidence, but the emitter-side/real-ABI shape for an INTERFACE member's `$default` bridge is explicitly
unverified pending a required ground-truth spike — this is a known, intentional gap per the phase's own
success criteria, not a research shortfall)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- Same class of problem `DEFAULTBRIDGE-01` (v1.5 Phase 39) already solved for the CONCRETE-member case is
  the direct precedent DEFARG-04 extends, not a fresh design. An abstract member has no method body to
  synthesize a `$default$N` bridge from — the fix must decide what an abstract-with-defaults declaration
  erases to with no concrete implementation to hang the bridge off. Verification per ROADMAP SC1: `javap`
  against at least two real Kotlin/JVM target compilations, plus real JVM execution — not typecheck-only.
- EXTRACT-07: capture already lives in `kettle-metadata-frontend/.../AsmClassFacts.kt` (front-end-specific,
  consumer-path-only). Consumption means cross-referencing `AsmClassFacts`'s captured list against
  `kettle-mapper`'s `SealedHierarchySynthesis.kt` exhaustiveness logic, as a fallback/cross-check against
  Kotlin's own `@Metadata` sealed-subclass list (which can be incomplete/absent pre-Java-17 bytecode).
  **Explicit precedence rule required.** Per `PITFALLS.md`'s risk register, no real library case has yet
  been found where `@Metadata` and `PermittedSubclasses` actually disagree. If none is found during this
  phase either, a "prove it can't happen under real toolchains, document the precedence rule anyway, add a
  regression fixture pinning the chosen behavior" outcome is an ACCEPTABLE, complete result for this item —
  mirroring SPEED-06's NO-GO precedent. Do not force new disagreement-handling code if no disagreement case
  is measurable. Verified against a real JVM-17+-targeted Kotlin library on the consumer path, not a
  synthetic fixture alone if a real one is findable.
- FIDELITY-15: confirmed shared-mapper naming choice, not a front-end population gap — `KPropertyDecl.jvmGetterName`
  is already populated correctly by both front-ends; the ordinary (non-companion) class-member property
  accessor emission path just doesn't currently choose the JVM-real getter name for a NESTED class's
  property the way it apparently does for a TOP-LEVEL one. Fix: extend the SAME forwarder-emission pattern
  already used three times to ordinary nested-class properties — not a new mechanism. Verified via real JVM
  execution against real kotlinc-compiled `getX()`, not typecheck-only.
- DOCTOR-01: integration point is `kettle-consumer-support` (`KotlinJarClassifier.kt`, `DerivedJarCache.kt`)
  — the one tool-agnostic module built in v1.3 specifically so classification/caching logic is shared
  unchanged across every delivery layer. New surface: a read-only reporting function/class inside
  `kettle-consumer-support` (no new classification or caching logic), plus one thin new entry point per
  delivery layer that calls it and prints the result — a new Gradle task (`kettleDoctor`), a new sbt task,
  a new Mill target — each delegating to the shared function, never re-deriving the decision independently.
  Report shape is fixed by ROADMAP SC4 itself: "would-substitute / would-skip / cache-hit / cache-miss, and
  why" — identical-shaped across all three delivery layers for the same real dependency set. This
  specification is locked; exact CLI presentation is Claude's discretion.

### Claude's Discretion

- Exact CLI invocation shape per tool for DOCTOR-01 (Gradle task name/flags, sbt task name, Mill target
  name) — follow each tool's own idiomatic convention, not a forced uniform flag; the uniform requirement is
  the REPORT'S shape, not the invocation syntax.
- Whether EXTRACT-07's real-library JVM-17+ test target is a purpose-built minimal fixture or a real
  published library, if researcher/planner finds one exercising the shape — either satisfies ROADMAP SC2 as
  long as it is genuinely JVM-17+-targeted with `PermittedSubclasses` in the real bytecode.
- Plan/wave grouping across the four items — no forced split; planner may group them however is most
  efficient.
- If EXTRACT-07 turns up an unresolvable `@Metadata`/`PermittedSubclasses` disagreement in a real library
  that the precedence rule can't cleanly settle: escalate to the user rather than silently picking a
  resolution.

### Deferred Ideas (OUT OF SCOPE)

None — discussion stayed within phase scope (no interactive discussion was needed; see 58-CONTEXT.md).

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DEFARG-04 | Default argument values on abstract members (interface/abstract-class methods) are supported, extending v1.1's concrete-member-only default-argument mechanism | This document's DEFARG-04 section pinpoints the EXACT mapper-side gate (`KotlinToScala3Mapper.mapFunction`, `if (isAbstract \|\| contextParams.isNotEmpty()) { return listOf(primary) }`, line ~1400) that must be relaxed, and shows the emitter-side `defaultForwardSpec` mechanism (`RuntimeBackingSpec.kt` lines 550-568) already has NO `isAbstract` filter today — meaning the emitter side may already be structurally ready, PENDING a required real-`javap` ground-truth spike (per Pitfall 10, PITFALLS.md) to confirm where kotlinc actually places an interface member's own `$default` bridge |
| EXTRACT-07 | `PermittedSubclasses` captured by the consumer-side extractor is actually consumed — sealed-hierarchy exhaustiveness checking holds for a real JVM-17+-targeted Kotlin library on the consumer path | This document's EXTRACT-07 section traces the exact wiring path (`AsmClassFacts.permittedSubclassesOf` → new `KClassDecl` field → `MetadataClassExtractor.extractClass`'s `isSealed` block → `KotlinToScala3Mapper`'s `SealedHierarchySynthesis.unrepresentableReason` call site) and identifies an ALREADY-EXISTING, real, JVM-21-targeted, in-repo `sealed class Shape` fixture (`examples/feature-showcase/kotlin-lib`) purpose-built for the sibling FIDELITY-12 finding, reusable here without a new fixture |
| FIDELITY-15 | A nested plain (non-`data`) class's `val` property accessor name matches kotlinc's real compiled getter convention, not Kettle's own divergent naming choice | This document's FIDELITY-15 section corrects CONTEXT.md's own mechanism attribution with a direct code read: the real gap is `RuntimeBackingSpec.nestedSpecsFor`'s `objectDef.nestedClasses.filter { it.isCase }` — a nested PLAIN (non-case) class gets ZERO runtime backing at all (not even the field-read fast path), unlike a top-level plain class's own `RuntimeBackingKind.PLAIN_ACCESSORS` spec. The closest existing sibling mechanism to extend is `PlainAccessorRuntimeBacking`/`RuntimeBackingKind.PLAIN_ACCESSORS` (already fully general, case-ness-agnostic), not the `@JvmName`-forwarder pattern CONTEXT.md names |
| DOCTOR-01 | A uniform `kettle doctor`/`--dry-run` diagnostic works across Gradle, sbt, Mill, listing which dependencies would be substituted and why | This document's DOCTOR-01 section reads all three delivery layers' current classpath-substitution call sites (`KettleClasspathOverride.scala` for both sbt and Mill, `KettleDerivedJarTransform.kt` for Gradle) and specifies the exact new `kettle-consumer-support` report function + per-tool entry-point wiring, reusing `KotlinJarClassifier`/`DerivedJarCache` read-only |

</phase_requirements>

## Summary

All four items are genuinely contained, engineering-shaped extensions of already-proven Kettle mechanisms,
confirmed by direct reads of every file this phase touches. Three of the four (EXTRACT-07, FIDELITY-15,
DOCTOR-01) have HIGH-confidence integration points with a clear, mechanical fix shape; DEFARG-04's mapper-side
half is equally HIGH-confidence, but its emitter-side/real-ABI half is genuinely, honestly unresolved pending
a `javap` ground-truth spike the phase's own success criterion already demands — this document does not
paper over that uncertainty with a guessed answer.

**Primary recommendation:** Sequence DEFARG-04's Wave 0 ground-truth spike first (cheapest, most likely to
reshape its own plan), then EXTRACT-07/FIDELITY-15/DOCTOR-01 in any order — ARCHITECTURE.md's own research
already confirmed zero cross-item file contention, and this session's reads reconfirm that: DEFARG-04 touches
`KotlinToScala3Mapper.kt`+`RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt`; EXTRACT-07 touches
`AsmClassFacts.kt`+`MetadataClassExtractor.kt`+`KotlinDecls.kt`+`SealedHierarchySynthesis.kt`+`KotlinToScala3Mapper.kt`
(a different function than DEFARG-04's); FIDELITY-15 touches `RuntimeBackingSpec.kt`'s `nestedSpecsFor` (a
different function than DEFARG-04's `defaultForwardSpec`) + reuses `PlainAccessorRuntimeBacking.kt` unchanged;
DOCTOR-01 touches only `kettle-consumer-support` plus three delivery-layer plugin files, none shared with the
other three items.

## User Constraints Correction Needed at Plan Time

CONTEXT.md's own architecture-research framing for FIDELITY-15 (extend the `@JvmName`/companion-forwarder
pattern) does not precisely match what this session's direct code read found (see FIDELITY-15 section below).
The underlying diagnosis (shared-mapper naming choice, nested-class-specific gap, extend an existing pattern
rather than build a new mechanism) is still correct — only the SPECIFIC sibling mechanism to extend differs
from CONTEXT.md's literal wording. Flagged here per this document's own "Investigation, Not Confirmation"
discipline; the planner should read the FIDELITY-15 section below rather than CONTEXT.md's mechanism
attribution alone.

## DEFARG-04: Default Argument Values on Abstract Members

### The proven baseline: DEFAULTBRIDGE-01 (v1.5 Phase 39)

Read in full: `.planning/milestones/v1.5-phases/39-default-parameter-bridge-exposure/39-RESEARCH.md` and
`39-04-SUMMARY.md`. DEFAULTBRIDGE-01 generalized Kettle's existing `$default`/mask-and-marker mechanism
(v1.1 Phase 14, `DefaultForwarderRuntimeBacking`) to also cover EXTENSION functions (`receiverParam != null`)
by (1) relaxing `KotlinToScala3Mapper.mapFunction`'s `if (receiverParam == null)` gate and (2) adding a new
`DefaultReceiverSource.LOAD_LEADING_PARAM` case to `RuntimeBackingSpec.buildDefaultForwarder`/
`DefaultForwarderRuntimeBacking.emitBody` so the new reduced-arity forwarder loads the extension receiver
from its own leading local slot instead of `this`/`GETSTATIC`. Landed in exactly two commits (`bbbc0e7c`,
`bdd27331`) across four `src/main` files. This is the exact "relax one more gate, generalize one receiver-
acquisition mechanism" shape DEFARG-04 is expected to mirror — **the SAME function, `mapFunction`, gates
BOTH `receiverParam == null` (already relaxed by Phase 39) AND `isAbstract` (still unrelaxed, DEFARG-04's own
target)**, confirmed by direct reading of the current code (see below).

### The exact current gate (HIGH confidence, directly read this session)

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`, inside `KFunctionDecl.map`,
immediately after constructing `primary` (~line 1400):

```kotlin
// Default-value overloads: non-abstract, no context parameter, and EITHER no
// extension receiver OR a JVM-static owner. ...
if (isAbstract || contextParams.isNotEmpty()) {
    return listOf(primary)
}
val forwarders = mutableListOf<Scala3DefDef>()

if (receiverParam == null || jvmOwnerIsStatic) {
    // trailing-run + single-non-trailing default-overload synthesis loops (unchanged since Phase 39)
    ...
}
```

`isAbstract` here is the SAME flag Phase 53 (v1.7, `SuspendClassInterfaceMembers`) already measured and
confirmed correctly distinguishes an abstract interface member (no body) from a concrete/interface-DEFAULT
member (has a body) — sourced identically for both, `IrModuleExtractor.kt:401` (compiler-plugin path) and
`MetadataMemberExtractor.kt:114` (consumer path). **Today, ANY abstract member — including one with a
default parameter value — gets ONLY the full-arity `primary` `Scala3DefDef`; no reduced-arity overload is
ever synthesized for it.** This is DEFARG-04's whole root cause on the mapper side, confirmed HIGH confidence
by direct reading, matching CONTEXT.md's own framing exactly.

### The emitter side is structurally more ready than CONTEXT.md's framing suggests — but genuinely unverified

`RuntimeBackingSpec.kt`'s `allFor` function (read in full this session, ~lines 430-660) builds THREE separate
specs directly from `classDef?.methods` with **no `isAbstract` filter at all** on any of them:

```kotlin
// defaultForwardSpec (~line 550): filters only `it.name != CONSTRUCTOR_NAME`, no isAbstract check
val defaultForwardSpec = classDef?.methods?.filter { it.name != CONSTRUCTOR_NAME }
    ?.mapNotNull { def -> buildDefaultForwarder(def, host = rootInternalName, receiverSource = DefaultReceiverSource.ALOAD_THIS) }
    ...

// operatorAliasSpec (~line 574): same shape, no isAbstract check
// suspendMemberSpec (~line 617): filters only `it.isSuspend`, no isAbstract check -- and its own KDoc
//   says explicitly: "never filters on isAbstract: an interface's abstract suspend member needs the
//   exact same real-descriptor verification a concrete one does" (v1.7 Phase 53 precedent)
```

This means: **if** `KotlinToScala3Mapper.mapFunction`'s gate is relaxed to also synthesize a reduced-arity
`Scala3DefDef` with `defaultForward` set for an abstract interface member, `defaultForwardSpec` will
UNCONDITIONALLY try to build a `DefaultForwarder` for it, targeting `host = rootInternalName` (the interface's
own JVM internal name) via `DefaultReceiverSource.ALOAD_THIS` — patching the new reduced-arity method DIRECTLY
onto the interface's own `.class` file (the same `ClassFileEditor.augment` mechanism `PlainAccessorRuntimeBacking`/
`operatorAliasSpec` already use for real, already-compiled classes/interfaces). **Whether this actually
produces correct, executable bytecode depends entirely on where kotlinc's real compiled `$default` bridge for
an interface's own default-valued abstract member lives** — this is the one genuinely open, unverified
question, and it is explicitly NOT something this research session could resolve without a real `kotlinc`
compile + `javap` (exactly what ROADMAP SC1 already requires as the phase's own acceptance bar).

### Two competing hypotheses for the ground-truth spike to resolve

Kotlin's language rules (confirmed via WebSearch, MEDIUM confidence — not yet independently `javap`-verified
against the pinned kotlinc 2.4.0 this session) permit an ordinary (non-functional/non-SAM) interface to
declare a default parameter value on an abstract member; a functional (SAM) interface's single abstract
member cannot. An overriding class must NOT repeat the default (Kotlin compiler error if it tries) — callers
that go through the interface's own static type get the interface's own declared default. This means DEFARG-04's
shape is genuinely legal, real-world Kotlin — the open question is purely about the COMPILED ABI shape:

- **Hypothesis A — the `$default` bridge lives ON THE INTERFACE ITSELF**, as a real JVM default method
  (consistent with the pinned kotlinc's `-jvm-default=all` default already measured in v1.7 Phase 53 for
  interface DEFAULT-*method*-body members: `Greeting$DefaultImpls` IS emitted alongside the real interface
  default method, but every call site resolves against the real default method directly, not the
  `$DefaultImpls` bridge). If Hypothesis A holds, `defaultForwardSpec`'s existing, unmodified mechanism is
  very likely SUFFICIENT once the mapper gate is relaxed — a small, DEFAULTBRIDGE-01-shaped fix.
- **Hypothesis B — the `$default` bridge is synthesized PER CONCRETE IMPLEMENTING CLASS**, not on the
  interface (plausible because an interface's abstract member has literally no default-computing bytecode
  location of its own beyond a genuine JVM default method, and if the default expression is anything other
  than a compile-time constant, Kotlin may choose to synthesize the fill-in logic once per concrete
  implementor instead). If Hypothesis B holds, DEFARG-04 needs a materially different mechanism: patching
  EVERY concrete implementing class Kettle also derives (not the interface), which is a bigger scope than
  CONTEXT.md's framing implies and would need its own new plan shape.

**Neither hypothesis should be assumed.** The Wave 0 spike this phase's own ROADMAP SC1 already mandates
("javap against at least two real Kotlin/JVM target compilations") is the correct, and only, way to resolve
this — compile a minimal real fixture (`interface Svc { fun bar(x: Int = 5): String }` + a concrete
implementing class with no override) at ≥2 Kotlin/JVM target combinations (e.g. the pinned kotlinc 2.4.0 at
JVM target 1.8 and JVM target 17/21, mirroring `examples/feature-showcase/kotlin-lib`'s own
`jvmToolchain(21)`/`JvmTarget.JVM_21` convention already used elsewhere in this repo for target-sensitive
fixtures), then `javap -p -c` both the interface's own `.class` and the implementing class's own `.class` to
see where `bar$default` actually lands, on which class, with what receiver-loading shape.

### Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Does this abstract member have a real Kotlin default value?" | A new detection mechanism | `KValueParam.hasDefault`/`param.declaresDefaultValue` — already correctly populated for BOTH abstract and concrete members by both front-ends (unchanged since v1.1 Phase 14) | Confirmed by DEFAULTBRIDGE-01's own research: the metadata flag already carries this fact regardless of modality |
| "What's the real `$default` bridge ABI shape?" | Re-deriving the mask/marker convention from scratch | The EXISTING `DefaultForwarderRuntimeBacking`/`RuntimeBackingSpec.buildDefaultForwarder` mechanism, `DefaultReceiverSource.ALOAD_THIS` (already used for ordinary class-member defaults, `defaultForwardSpec`) | The mask/marker calling convention itself is not modality-specific — only WHERE the bridge method lives is the open question |

### Common Pitfalls (from PITFALLS.md Pitfall 10, HIGH confidence — this project's own risk register)

**What goes wrong:** Assuming DEFAULTBRIDGE-01's mechanism generalizes unchanged to the abstract-member case
without a fresh `javap` measurement, because the backlog wording groups it with the already-shipped
concrete-member case.
**How to avoid:** `javap`-dump a real interface with a default-valued abstract member compiled at more than
one relevant Kotlin/JVM target before assuming DEFAULTBRIDGE-01's mechanism generalizes unchanged (this is
this document's own recommended Wave 0 spike above).
**Warning signs:** A fix verified against only one kotlinc version's compiled output; reusing
`defaultForwardSpec`'s forwarder-lookup code path with no interface/abstract-specific branch, verified only
by typecheck.

## EXTRACT-07: PermittedSubclasses Consumption

### The exact wiring path (HIGH confidence, every hop directly read this session)

1. **Capture (already shipped, unconsumed):** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt`:
   `fun permittedSubclassesOf(node: ClassNode): List<String> = node.permittedSubclasses.orEmpty()` — the
   `PermittedSubclasses` attribute (JEP 409, Java 17+), never throws, currently called from nowhere in
   `kettle-mapper` or `kettle-metadata-frontend`'s own class-extraction path.
2. **Population gap (needs one new field + one new call site):** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`,
   inside `extractClass`, the EXISTING `isSealed`/`sealedSubclasses` block (~lines 202-207):
   ```kotlin
   val isSealed = kmClass.modality == Modality.SEALED
   val sealedSubclasses = if (isSealed) {
       kmClass.sealedSubclasses.map { className -> className.toKSealedSubclass() }
   } else {
       emptyList()
   }
   ```
   The natural insertion point is a sibling line here: `val permittedSubclasses = if (isSealed) AsmClassFacts.permittedSubclassesOf(classFile.node) else emptyList()`,
   threaded into the `KClassDecl(...)` constructor call a few lines below (~line 246-276) as a NEW field —
   `KClassDecl` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:323-399`) currently
   has NO field carrying this fact at all. `kettle-compiler-plugin`'s `IrModuleExtractor.kt` (the OTHER
   generation path) would leave this new field at its default (empty list) unconditionally — per
   ARCHITECTURE.md §8, the compiler-plugin path has full IR access and never needed this bytecode-level
   signal, so no change is needed there.
3. **Consumption (the actual new logic):** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt`'s
   `unrepresentableReason(decl, childMappingFailureReason, childIsEmittable)`, called from
   `KotlinToScala3Mapper.kt` (~line 843-848) inside `mapClassDef`'s sealed-handling block. This is a
   STATELESS, independently-testable object (per its own KDoc) — the natural fit is a NEW function
   (`permittedSubclassesDisagreement(decl, permittedSubclasses): String?` or similar) called alongside
   `unrepresentableReason`, cross-referencing `decl.sealedSubclasses.map { it.type... }`'s JVM-internal-name
   projection against the new `permittedSubclasses` field.

### The precedence rule this phase must state explicitly (per CONTEXT.md's own locked decision)

`@Metadata`'s `KmClass.sealedSubclasses` is Kettle's PRIMARY, version-independent source (works even on
pre-Java-17 bytecode, e.g. real Arrow's Java-8-targeted jars, which carry no `PermittedSubclasses` attribute
at all). `PermittedSubclasses` is a JVM-BYTECODE-LEVEL, Java-17+-only attribute that is JVM-VERIFIER-ENFORCED
(a subclass not listed there literally cannot extend the sealed type at the bytecode level, unlike
`@Metadata` which is advisory/reflection-only). The natural, safety-preferring precedence rule — consistent
with this project's "never emit a false-safe exhaustive match" discipline already coded into
`SealedHierarchySynthesis.unrepresentableReason`'s own KDoc ("emitting SEALED plus a @Child pointing at a
declaration Kettle never emits is strictly worse than emitting an ordinary open type") — is:

- When `PermittedSubclasses` is ABSENT (pre-Java-17 target): `@Metadata`'s list is authoritative, unchanged
  behavior (matches every real jar this project has tested against to date, e.g. Arrow).
- When `PermittedSubclasses` is PRESENT and its JVM-internal-name set EXACTLY MATCHES `@Metadata`'s
  sealed-subclass set (translated to JVM internal names): no divergence, proceed unchanged. This is the
  expected, common case.
- When `PermittedSubclasses` is PRESENT and DIVERGES from `@Metadata` (either list has an entry the other
  lacks): treat this as the genuinely novel case PITFALLS.md flags as unmeasured (Pitfall 11) — the
  SAFEST documented rule, absent a real measured disagreement to design against, is to refuse to emit
  `SEALED` at all when the two disagree (fall back to an ordinary open type, exactly
  `unrepresentableReason`'s own existing "strictly worse to over-claim exhaustiveness" logic), rather than
  picking one source to trust blindly. This should be written as an explicit, named, tested rule (a new
  `UnsupportedConstruct`-style diagnostic or an `unrepresentableReason` string), not left implicit.

### A real, already-in-repo fixture likely satisfies ROADMAP SC2 without building a new one

`examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Shapes.kt`:

```kotlin
/** A Kotlin `sealed class` -> a Scala 3 `sealed trait` + case-class hierarchy, with real JVM
 *  `PermittedSubclasses` (needed for exhaustiveness checking without a `case _ =>` fallback). */
sealed class Shape

data class Circle(val radius: Double) : Shape()
data class Rectangle(val width: Double, val height: Double) : Shape()
data class Triangle(val base: Double, val height: Double) : Shape()
```

Compiled at real JVM 21 (`examples/feature-showcase/kotlin-lib/build.gradle.kts`: `kotlin { jvmToolchain(21);
compilerOptions { jvmTarget.set(JvmTarget.JVM_21) } }`, with the build file's own header comment explicitly
naming the reason: "FIDELITY-12: at 17+, kotlinc emits a real JVM `PermittedSubclasses` attribute the JVM
verifier checks against Kettle's own synthesized facade classes. This showcase's own Shape hierarchy exercises
exactly that path."). This fixture was built for a DIFFERENT, already-shipped item (FIDELITY-12, the
EMISSION-side fix ensuring a Kettle-synthesized facade class doesn't trip the JVM verifier against a real
sealed parent's `PermittedSubclasses` list — see `ClassFileEditor.addPermittedSubclass`/`PermittedSubclassPatch`,
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` lines 319-388, already
shipped and tested) — but it is a REAL, kotlinc-compiled, JVM-21-targeted `sealed class` with three real
subclasses, published as an ordinary jar consumed by a companion `scala-consumer` scala-cli project in the
same example directory. **Recommendation:** the planner should verify at plan/execution time whether
`feature-showcase`'s own `scala-consumer` routes through the metadata-frontend CONSUMER path (vs. the
compiler-plugin path) — if so, this fixture likely satisfies ROADMAP SC2's "real JVM-17+-targeted Kotlin
library on the consumer path" bar directly, with zero new fixture-authoring cost, and Claude's Discretion
(CONTEXT.md) already explicitly permits either choice.

### Reusable, already-tested precedent for reading `PermittedSubclasses` correctly

`ClassFileEditor.addPermittedSubclass` (same file as above) already contains a proven, ASM-`visitPermittedSubclass`-based
read of a real class's `PermittedSubclasses` attribute (used to check "already listed" vs. "no attribute at
all" before patching) — this is a working, already-tested example of the exact ASM mechanic
`AsmClassFacts.permittedSubclassesOf` already wraps, useful as a cross-check/test-writing reference, though it
serves a different (emission-side) purpose and should not be conflated with EXTRACT-07's consumption logic.

### Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Does this class carry a real `PermittedSubclasses` attribute?" | A new ASM ClassNode visitor | `AsmClassFacts.permittedSubclassesOf` (already exists, already tested, never throws) | Exact mechanism EXTRACT-07 wires in, not re-derives |
| "How do I compare a `KSealedSubclass`'s type to a `PermittedSubclasses` entry?" | A new dotted-name-to-JVM-internal-name converter | Whatever existing name-translation Kettle already uses elsewhere for the SAME translation (check `JvmDescriptors.internalNameOf`/similar before writing a new one) | `PermittedSubclasses` entries are JVM internal names (`kettle/ref/Circle`); `KSealedSubclass.type` is a `KTypeRef` with a dotted name — this translation almost certainly already exists somewhere in the mapper/emitter boundary |

## FIDELITY-15: Nested Plain Class `val` Property Accessor

### Correction to CONTEXT.md's own mechanism attribution (documented per this document's "Investigation, Not
### Confirmation" discipline — the underlying diagnosis is right, the specific sibling pattern named is not)

CONTEXT.md (echoing ARCHITECTURE.md §9) frames this as extending the `@JvmName`/companion-value-forwarder
pattern (`KotlinToScala3Mapper.kt:1481-1483`, `RuntimeBackingSpec.kt` companion value forwarders ~lines
936-956). Direct code reading this session shows those THREE existing forwarder instances
(`@JvmName`-method forwarding, companion-constant forwarding, companion-factory forwarding) are ALL scoped to
`objectDef.methods`/`objectDef.values` — i.e., TOP-LEVEL/module-facade or COMPANION-object members, resolved
via a naming-CONVENTION helper (`kotlinGetterName(name) = "get" + name.capitalized()`), not by reading
`jvmGetterName`'s actual string value at all. **This is not the closest sibling mechanism for FIDELITY-15.**

### The actual, closest-fit existing mechanism: `RuntimeBackingKind.PLAIN_ACCESSORS`

`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`'s `allFor` (~lines
508-527) already handles a **TOP-LEVEL** plain (non-case, non-enum) class's own constructor `val`/`var`
properties correctly:

```kotlin
classDef.values.isNotEmpty() -> {
    RuntimeBackingSpec(
        kind = RuntimeBackingKind.PLAIN_ACCESSORS,
        rootInternalName = rootInternalName,
        moduleInternalName = "",
        simpleName = unit.rootName,
        accessors = classDef.values.map {
            Accessor(it.name, JvmDescriptors.descriptorOf(it.type), isMutable = it.isMutable)
        },
    )
}
```

`PlainAccessorRuntimeBacking.apply` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt`,
read in full) consumes this: for each `Accessor`, it tries a SAME-NAMED FIELD first (`GETFIELD`, works for
any ordinary constructor `val` since Kotlin always backs one with a same-named field), then falls back to
`INVOKEVIRTUAL`-ing the real JavaBean-style getter method (`kotlinGetterName(name)`) when no matching field
exists (the delegated-property case). **This mechanism is entirely case-ness-agnostic and already correct —
it is simply never invoked for a NESTED class at all.**

### The actual root cause: `nestedSpecsFor`'s `it.isCase` filter excludes every nested PLAIN class

`RuntimeBackingSpec.kt`'s `nestedSpecsFor` (~lines 733-752), the function that walks
`Scala3ObjectDef.nestedClasses` (nested classes are modelled as members of their outer's companion object,
per `Scala3Tree.kt:13`'s own KDoc) to build runtime-backing specs for them:

```kotlin
private fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
    objectDef.nestedClasses.filter { it.isCase }.flatMap { cls ->
        // builds a RuntimeBackingKind.CASE_CLASS spec using cls.caseAccessors ...
    } + standaloneNestedModuleSpecsFor(objectDef)
```

**`filter { it.isCase }` means a nested PLAIN (non-data) class gets ZERO entries from this function at all —
no `RuntimeBackingSpec` of ANY kind is ever built for it.** Its `val` properties (pickled as ordinary
`Scala3ClassDef.values` VALDEFs by `Scala3TreePickler` regardless of case-ness, per `PlainAccessorRuntimeBacking`'s
own KDoc) get no accessor method patched onto the nested class's real `.class` file whatsoever — not even the
GETFIELD fast path a nested CASE class's constructor properties get via `CASE_CLASS`'s `caseAccessors`. This
is the concrete, `NoSuchMethodError`-shaped gap ROADMAP SC3 describes.

### Recommended fix shape (mechanical, low-risk — extends an existing, unmodified-elsewhere function)

Generalize `nestedSpecsFor`'s filter to ALSO build a `RuntimeBackingKind.PLAIN_ACCESSORS` spec for a nested
class that is NOT a case class but DOES have non-empty `values` — reusing `PlainAccessorRuntimeBacking.apply`
completely unchanged (it already does not care about case-ness). The natural shape:

```kotlin
private fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
    objectDef.nestedClasses.flatMap { cls ->
        val nestedRef = Scala3TypeRef("", cls.simpleName, owner = requireNotNull(cls.owner))
        val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
        val ownSpecs = when {
            cls.isCase -> listOf(/* existing CASE_CLASS spec, unchanged */)
            cls.values.isNotEmpty() -> listOf(
                RuntimeBackingSpec(
                    kind = RuntimeBackingKind.PLAIN_ACCESSORS,
                    rootInternalName = nestedRootInternalName,
                    moduleInternalName = "",
                    simpleName = cls.simpleName,
                    accessors = cls.values.map { Accessor(it.name, JvmDescriptors.descriptorOf(it.type), isMutable = it.isMutable) },
                ),
            )
            else -> emptyList()
        }
        val nestedCompanion = objectDef.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }
        ownSpecs + (nestedCompanion?.let { nestedSpecsFor(it) }.orEmpty())
    } + standaloneNestedModuleSpecsFor(objectDef)
```

(Illustrative — the planner/executor should confirm exact field names/ordering against the current file at
implementation time; `RuntimeBackingPass`'s own consumer of `allFor`'s returned list should need zero changes,
since it already iterates a flat `List<RuntimeBackingSpec>` regardless of where each entry came from.)

### Why the CONTEXT.md-named `@JvmName`/companion pattern is a plausible BUT incorrect diagnosis to act on directly

If the planner instead builds a companion-value-forwarder-shaped fix (a NEW forwarder method under the
Kotlin-source name, calling through to `getName()` via the naming-CONVENTION helper), it would (a) duplicate
`PlainAccessorRuntimeBacking`'s already-correct field-vs-getter fallback logic in a second place, and (b)
inherit that pattern's OWN naming-convention guess (`"get" + capitalize(name)`) rather than
`PlainAccessorRuntimeBacking`'s more robust field-first/getter-fallback resolution — a strictly worse fix for
the SAME bug. The `PLAIN_ACCESSORS` extension is both simpler and more correct.

### Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "How do I back a plain class's constructor `val` with real bytecode?" | A new field/getter-resolution mechanism for nested classes specifically | `PlainAccessorRuntimeBacking.apply` (unchanged — already case-ness- and nesting-agnostic) | It is ALREADY general; the only gap is that `nestedSpecsFor` never calls it for a non-case nested class |
| "What real getter name does a nested class's property use?" | A `jvmGetterName`-reading lookup at this layer | `PlainAccessorRuntimeBacking`'s existing same-named-field-first / `kotlinGetterName`-fallback resolution, run against the NESTED class's own real bytecode (`readFieldDescriptors`/`readInstanceMethodDescriptors` on the nested `.class`, not the outer's) | The mechanism already resolves this correctly for a top-level plain class; a nested class's own compiled `.class` file (e.g. `Outer$Inner.class`) has the identical field/getter shape kotlinc always produces for ANY plain class's constructor property, nested or not |

## DOCTOR-01: `kettle doctor`/`--dry-run` Diagnostic

### The three delivery layers' current substitution decision logic (all read in full this session)

Every delivery layer's OWN substitution decision already reduces to the same three-step decision Kettle needs
to REPORT, not re-derive:

1. **`KotlinJarClassifier.isKotlinRuntimeJar(file)`** → true: pass through unchanged ("would skip — Kotlin
   runtime jar").
2. **`!KotlinJarClassifier.carriesKotlinMetadata(file)`** → true: pass through unchanged ("would skip — no
   Kotlin metadata").
3. Otherwise: **`DerivedJarCache.contentHash(file)` + `DerivedJarCache(cacheRoot).lookup(hash, kettleVersion, scalaVersion)`**
   → non-null: "would substitute — cache hit"; null: "would substitute — cache miss, would derive".

Confirmed identically in:
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala` (`substitute`, called for
  both `Compile`/`Runtime` `managedClasspath`) — takes `entries: Seq[Attributed[File]]` + `kettleVersion` +
  `scalaVersion` + `cacheRoot`.
- `kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala` (referenced identically by
  `KettleModule`'s `compileClasspath`/`runClasspath` overrides).
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt` (the SAME
  classification order, but Gradle's own artifact-transform mechanism means there is no equivalent
  "walk a list of files" entry point — a `kettleDoctor` Gradle task needs to resolve
  `compileClasspath`/`runtimeClasspath` `Configuration`s directly, e.g. `configuration.files` or
  `configuration.resolvedConfiguration.resolvedArtifacts`, to get the same `List<File>` shape the other two
  tools already have as `entries`/`compileClasspath()`/`runClasspath()`).

### Recommended new component (mirrors ARCHITECTURE.md §4's own already-HIGH-confidence recommendation,
### reconfirmed by this session's direct reads)

One new, read-only function in `kettle-consumer-support` (new file, e.g. `KettleDoctorReport.kt`), signature
shape:

```kotlin
data class DoctorEntry(
    val fileName: String,
    val decision: Decision, // WOULD_SUBSTITUTE, WOULD_SKIP_RUNTIME_JAR, WOULD_SKIP_NO_METADATA
    val cacheStatus: CacheStatus, // HIT, MISS, NOT_APPLICABLE
    val reason: String,
)

object KettleDoctorReport {
    fun of(
        entries: List<File>,
        kettleVersion: String,
        scalaVersion: String,
        cacheRoot: File,
    ): List<DoctorEntry> = entries.map { file -> /* the same three-step decision above, read-only */ }
}
```

No `ConsumerMain` invocation, no actual derivation, no cache writes — purely `KotlinJarClassifier`/
`DerivedJarCache.lookup` calls (never `.store`). Each delivery layer's new entry point supplies its own
already-resolved classpath file list + already-known `kettleVersion`/`scalaVersion`/`cacheRoot` (all three
already computed today by each plugin for the REAL substitution path — `KettleBuildInfo.kettleVersion`/
`KETTLE_VERSION`, `scalaVersion.value`/`scalaVersion()`/`ScalaPluginExtension.scalaVersion`, `kettleCacheRoot`/
`DerivedJarCache.defaultCacheRoot()`), formats `List<DoctorEntry>` as the report, and prints it.

### Per-tool wiring (Claude's Discretion per CONTEXT.md — idiomatic per tool, uniform report shape)

- **Gradle** (`kettle-gradle-plugin`, likely in `KettleConsumerGradlePlugin.kt` or a sibling): register a new
  `project.tasks.register("kettleDoctor")` task. Resolve `configurations.named("compileClasspath")`/
  `("runtimeClasspath")` (the SAME two configuration names `KettleConsumerGradlePlugin.apply` already
  attributes), read their resolved files, call `KettleDoctorReport.of(...)` per configuration, print both.
  Must NOT trigger the `KettleDerivedJarTransform` itself (report-only) — resolving a configuration's plain
  `.files`/`.resolvedConfiguration` without requesting the `dev.kettle.derived=true` attribute avoids invoking
  the transform.
- **sbt** (`kettle-sbt-plugin`, `KettlePlugin.scala`): new `taskKey[Unit]("kettleDoctor")` (or similar),
  implemented via a FRESH `Classpaths.managedJars(config, classpathTypes.value, update.value)` call (mirroring
  `scopedOverride`'s own existing non-cyclic pattern) for both `Compile`/`Runtime`, then
  `KettleDoctorReport.of(...)` per scope, printed via `streams.value.log.info`.
- **Mill** (`kettle-mill-plugin`, `KettleModule.scala`): new `def kettleDoctor: T[String] = Task { ... }`
  target, reading `super.compileClasspath()`/`super.runClasspath()` (the pre-override entries — mirrors
  `KettleClasspathOverride.substitute`'s own `entries` parameter shape), calling the shared report function,
  returning/printing formatted text via `Task.log`.

### Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Is this jar a Kotlin runtime jar / does it carry metadata?" | A second denylist/metadata-scan per tool | `KotlinJarClassifier.isKotlinRuntimeJar`/`carriesKotlinMetadata` (unchanged) | The exact reason `kettle-consumer-support` exists (SHARE-01/02/03) |
| "Is this a cache hit or miss?" | A second content-hash/cache-key computation | `DerivedJarCache.contentHash`/`.lookup` (read-only — never `.store`) | Same triple-key (`jarContentHash`, `kettleVersion`, `scalaVersion`) every real substitution path already uses |
| "How do I get this tool's resolved classpath file list without triggering derivation?" | A parallel resolution mechanism | Gradle: a plain `Configuration.files` read outside the `dev.kettle.derived` attribute request; sbt/Mill: the pre-override `entries`/`compileClasspath()`/`runClasspath()` values already available before `KettleClasspathOverride.substitute` runs | Each tool already computes this list for its OWN real substitution; doctor mode just intercepts before the substitution decision is acted on |

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module (unchanged project-wide convention) |
| Config file | none dedicated — standard Gradle `test` task per subproject, per this repo's existing `build.gradle.kts` files |
| Quick run command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test :kettle-consumer-support:test` (the four modules this phase's `src/main` changes land in) |
| Full suite command | `./gradlew check` (root sweep, both Scala 3 matrix legs per this project's established convention — see e.g. `39-GATE-EVIDENCE.md`/`53-GATE-EVIDENCE.md` for the exact two-leg pattern) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DEFARG-04 | Wave 0 ground-truth spike: real kotlinc `javap` of an interface abstract member with a default parameter, ≥2 Kotlin/JVM targets | ground-truth spike (manual `javap`, captured as a committed evidence file) | `javap -p -c` against a purpose-built fixture compiled twice (mirrors `examples/feature-showcase/kotlin-lib`'s own `jvmToolchain`/`JvmTarget` pattern for a second target) | ❌ Wave 0 — no existing fixture combines an interface abstract member with a default parameter |
| DEFARG-04 | Mapper gate relaxation: `isAbstract` no longer unconditionally blocks default-overload synthesis | unit | `./gradlew :kettle-mapper:test --tests '*Default*'` (extend `DefaultArgumentMappingTest.kt`) | ⚠️ Partial — existing file, no abstract-member case yet |
| DEFARG-04 | Real derive → compile → JVM execution, both matrix legs, interface member callable with default filled in | integration (real kotlinc → plugin/metadata-frontend → scalac → JVM) | new or extended acceptance test in `kettle-compiler-plugin`/`kettle-testkit`, modeled on Phase 53's `CoreSurfaceProofTest`/`Greeter`/`EnglishGreeter` interface-implementation shape | ❌ Wave 0 |
| EXTRACT-07 | `AsmClassFacts.permittedSubclassesOf` threaded into a new `KClassDecl` field via `MetadataClassExtractor` | unit | `./gradlew :kettle-metadata-frontend:test --tests '*Sealed*'` (extend or sibling `DataEnumSealedExtractionTest.kt`) | ⚠️ Partial — existing sealed-extraction test file, no `PermittedSubclasses` field assertion yet |
| EXTRACT-07 | Precedence rule (absent / agree / disagree) implemented and tested in `SealedHierarchySynthesis`/`KotlinToScala3Mapper` | unit | `./gradlew :kettle-mapper:test --tests '*Sealed*'` (extend `SealedMappingTest.kt`/`NestedObjectSealedChildTest.kt`) | ⚠️ Partial — existing sealed-mapping tests, no `PermittedSubclasses`-precedence case yet |
| EXTRACT-07 | Real JVM-17+-targeted consumer-path library, exhaustiveness checked against real bytecode attribute | integration (real-jar rung-3) | reuse `examples/feature-showcase/kotlin-lib`'s `Shape` hierarchy if its own `scala-consumer` confirmed on the metadata-frontend path, OR a new purpose-built fixture otherwise; new consumer-path test in `kettle-metadata-frontend`/`kettle-testkit` | ❌ Wave 0 (fixture routing confirmation needed first) |
| FIDELITY-15 | `nestedSpecsFor` builds a `PLAIN_ACCESSORS` spec for a non-case nested class | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests '*Nested*'` (extend `NestedClassShapeAcceptanceTest.kt`, modeled on the existing `NestedSealedExhaustivenessAcceptanceTest.kt`/`SealedGroundTruthTest.kt` shape) | ⚠️ Partial — existing nested-class shape test file, no plain (non-case) nested-property accessor case yet |
| FIDELITY-15 | Real JVM execution, real kotlinc `getX()` called correctly for a nested plain class property | integration (real kotlinc → derive → compile → JVM) | new acceptance-test method in an existing consumer-proof-shaped test class (`kettle-testkit`) | ❌ Wave 0 |
| DOCTOR-01 | `KettleDoctorReport.of` shared function, unit-tested against `KotlinJarClassifier`/`DerivedJarCache` read-only | unit | `./gradlew :kettle-consumer-support:test --tests '*Doctor*'` (new, modeled on `KotlinJarClassifierTest.kt`/`DerivedJarCacheTest.kt`) | ❌ Wave 0 |
| DOCTOR-01 | Identical-shaped report across Gradle/sbt/Mill for the same real dependency set | integration (per-tool) | Gradle: `./gradlew :kettle-gradle-plugin:test --tests '*Doctor*'` (modeled on `ConsumerTransformAcceptanceTest.kt`'s real-fixture-project shape); sbt/Mill: real fixture-project invocations of the new task/target, captured as committed evidence transcripts, matching this project's own `39-02-defaultbridge-rung3-*.txt`-style evidence convention | ❌ Wave 0 |
| All four (SC4/no regression) | Existing DEFARG-01/02/03, sealed, nested-class, and consumer-support fixtures/tests still pass unchanged | unit + integration | `./gradlew check` (existing suites; zero assertion changes expected in pre-existing files) | ✅ exists — must stay green |

### Sampling Rate

- **Per task commit:** the relevant module's own `./gradlew :<module>:test`
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test :kettle-consumer-support:test` together, plus whichever delivery-layer module(s) DOCTOR-01's wave touches
- **Phase gate:** full blanket gate (`./gradlew check`, both Scala 3 matrix legs), matching this project's own established closing-plan convention (e.g. `39-GATE-EVIDENCE.md`, `53-GATE-EVIDENCE.md`), before `/gsd:verify-work`

### Wave 0 Gaps

- [ ] DEFARG-04: a purpose-built Kotlin fixture — `interface Svc { fun bar(x: Int = 5): String }` plus a
  concrete non-overriding implementor — compiled at ≥2 Kotlin/JVM target combinations, `javap -p -c`'d, both
  outputs committed as evidence (per this project's own `39-02-defaultbridge-rung3-scala-3.9.0.txt`-style
  convention) BEFORE any mapper/emitter code changes land.
- [ ] EXTRACT-07: confirmation of whether `examples/feature-showcase/kotlin-lib`'s `scala-consumer` genuinely
  routes through the metadata-frontend consumer path (vs. compiler-plugin path) — if not, a new minimal
  purpose-built JVM-17+-targeted sealed fixture (per Claude's Discretion, either is acceptable).
- [ ] EXTRACT-07: the new `KClassDecl.permittedSubclasses` (or similarly-named) field, its `MetadataClassExtractor`
  population call site, and its `SealedHierarchySynthesis`-adjacent precedence-rule consumption function —
  none exist yet.
- [ ] FIDELITY-15: a real, committed Kotlin fixture with a NESTED plain (non-data, non-case) class carrying at
  least one constructor `val` property, exercised through the derive → compile → JVM pipeline.
- [ ] DOCTOR-01: `KettleDoctorReport` (new file, `kettle-consumer-support`) and its unit tests; three new
  per-tool task/target definitions and their own fixture-project-backed acceptance tests.

*(No item in this phase has zero Wave 0 gaps — every one needs at least one new fixture and/or new test file,
consistent with this being genuinely new (if contained) engineering work, not a pure verification phase.)*

## Sources

### Primary (HIGH confidence — read directly this session)

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines ~820-935, ~1330-1510 —
  sealed-hierarchy mapping, the `isAbstract`/`receiverParam` default-overload gate, `KPropertyDecl.map`)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt` (full file)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (lines 245-399 — `KPropertyDecl`,
  `KSealedSubclass`, `KClassDecl`)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (lines ~416-456, ~630-710 —
  `Scala3ValDef.jvmGetterName`'s own KDoc scoping note, `Scala3ObjectDef.nestedClasses`)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt` (full file)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` (lines 180-278)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (lines ~200-240,
  ~395-660, ~730-960, ~1220 — `Accessor`, `allFor`, `nestedSpecsFor`, `facadeForwarders`' value/field
  forwarders, `kotlinGetterName`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt` (full file)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` (lines 319-388 —
  `addPermittedSubclass`/`PermittedSubclassPatch`)
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` (full file)
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/DerivedJarCache.kt` (full file)
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala`,
  `KettleClasspathOverride.scala` (full files)
- `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala` (full file)
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt`,
  `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt` (full files)
- `examples/feature-showcase/kotlin-lib/build.gradle.kts`,
  `examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Shapes.kt` (full files)
- `.planning/milestones/v1.5-phases/39-default-parameter-bridge-exposure/39-RESEARCH.md`, `39-04-SUMMARY.md`
  (DEFAULTBRIDGE-01's own root cause + fix, full documents)
- `.planning/milestones/v1.7-phases/53-suspend-class-interface-members/53-RESEARCH.md` (interface
  default-method/`-jvm-default=all` ABI findings, `isAbstract` correctness confirmation) plus `STATE.md`'s own
  narrated correction (`Greeting$DefaultImpls` IS emitted, harmless)
- `.planning/phases/58-contained-mapper-consumer-path-fixes/58-CONTEXT.md`,
  `.planning/REQUIREMENTS.md`, `.planning/research/ARCHITECTURE.md` (§§4,7,8,9), `.planning/research/PITFALLS.md`
  (Pitfalls 10, 11, and the shared "Integration Gotchas"/"Looks Done But Isn't" tables)

### Secondary (MEDIUM confidence)

- WebSearch: Kotlin's own language rules for default parameter values on interface abstract members
  (permitted for ordinary interfaces, disallowed for a functional/SAM interface's single abstract member;
  overriding members must omit the default) — consistent with, but not yet independently `javap`-verified
  against, the pinned kotlinc 2.4.0 this phase must measure directly.

### Tertiary (LOW confidence)

None flagged — every claim above is either a direct source read this session or an explicitly-labeled,
not-yet-verified hypothesis (DEFARG-04's Hypothesis A/B) awaiting the phase's own mandated ground-truth spike.

## Metadata

**Confidence breakdown:**
- DEFARG-04 mapper-side gate: HIGH — directly read, exact line, exact condition.
- DEFARG-04 emitter-side/real ABI shape: MEDIUM — structurally plausible (defaultForwardSpec has no
  isAbstract filter), but the decisive fact (where kotlinc places an interface member's own `$default`
  bridge) is unverified pending the phase's own required spike.
- EXTRACT-07 wiring path: HIGH — every hop directly read.
- EXTRACT-07 precedence rule: MEDIUM — the recommended rule (refuse-to-seal on disagreement) is argued from
  this project's own existing safety discipline, not yet tested against a real disagreement case (none found
  in this project's history either, per PITFALLS.md Pitfall 11).
- FIDELITY-15: HIGH — root cause and fix shape both directly confirmed by reading the exact filter
  (`nestedSpecsFor`'s `it.isCase`) and the exact reusable sibling mechanism (`PlainAccessorRuntimeBacking`).
- DOCTOR-01: HIGH — every delivery layer's current decision logic directly read; new component shape is a
  straightforward, low-risk read-only wrapper.

**Research date:** 2026-09-28
**Valid until:** ~30 days (stable internal-engine research, matching this project's own established
convention for similar phases) — re-verify the pinned Kotlin/Scala versions (`gradle/libs.versions.toml`:
`kotlin = "2.4.0"`) are unchanged if planning/execution is delayed past that window.

---

*Phase: 58-contained-mapper-consumer-path-fixes*
*Research completed: 2026-09-28*
*Ready for planning: yes*
