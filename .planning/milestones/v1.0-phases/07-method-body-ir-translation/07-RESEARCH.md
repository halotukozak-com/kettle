# Phase 7: Method-Body IR Translation - Research

**Researched:** 2026-08-26
**Domain:** Kotlin-IR-to-TASTY method-body translation; TASTY runtime/typecheck-split semantics
**Confidence:** HIGH (the central architectural tension is resolved by real, repeatable scalac-compile-and-EXECUTE
evidence gathered during this research, not by inference from docs)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

None — this phase has no user-facing/visual decisions; it's backend compiler-plugin plumbing with concrete,
technical success criteria (same category as Phases 1-6, all of which used Claude's Discretion).

### Claude's Discretion

All implementation choices are at Claude's discretion, guided by:

- **A real, load-bearing tension research MUST resolve before planning locks in scope**: `.planning/research/ARCHITECTURE.md`'s
  "Anti-Pattern 4: Full-fidelity method body translation for v1" (written 2026-08-01, before Phase 4's runtime-backing
  work existed) argues that ordinary method bodies in emitted TASTY are NOT executed by Scala 3 consumers — TASTY
  drives typechecking, the real `.class` file (which is Kotlin's own genuinely-compiled bytecode, since Kettle emits
  TASTY as a sidecar alongside kotlinc's normal output) drives execution. Under that reading, a Scala 3 caller invoking
  a non-inline Kotlin method dispatches to Kotlin's real, already-correct bytecode at runtime regardless of what the
  TASTY body tree says — so "produces the correct runtime result" (BODY-01) might already hold today for ordinary
  calls, and the real gap could be narrower than full expression/statement IR translation: e.g., only what's needed
  for scalac to typecheck the body-containing DEFDEF at all (a body-less DEFDEF may stop being valid once other
  signatures reference it in ways that require real body presence), plus BODY-02's `when`→`match` translation
  specifically (which is genuinely TASTY-tree-level, since Scala 3's OWN exhaustiveness checker runs on whatever
  `match` shape is IN the TASTY tree — this part cannot be stubbed). Research should determine, with real
  scalac-compile-and-execute evidence (not assumption), exactly how much body content real Scala 3 callers actually
  need for BODY-01 to hold, and treat "stub what's genuinely unobserved, translate what's genuinely load-bearing" as
  the guiding principle rather than assuming either extreme (full translation, or "bodies don't matter at all")
- Per FEATURES.md: "This is the largest hidden table-stakes item... A `when` expression over a sealed hierarchy needs
  to become a genuine Scala 3 `match` (or the underlying `if`/`isInstanceOf` chain) in the TASTY tree — this is where
  'does downstream Scala code actually get correct exhaustiveness checking and correct runtime behavior' gets decided"
- FEATURES.md also notes: "This mostly falls out 'for free' once (a) sealed-hierarchy translation (table stakes,
  Phase 5, complete) and (b) method-body IR translation (table stakes, this phase) are both correct — Scala 3's own
  compiler performs exhaustiveness checking on `match` against whatever sealed hierarchy TASTY declares... The
  remaining differentiator-tier work is translating Kotlin `when` expressions (which support subject-less boolean
  chains, range checks, multiple labels per branch, and `is` type checks) into the closest faithful Scala 3 `match`
  pattern shape, rather than a generic `if`-chain that would compile but wouldn't get exhaustiveness checking"
- Per PROJECT.md's "Out of Scope": "Byte-for-bit Scala `lazy val` reconstruction..." and coroutines/suspend are
  excluded — this phase's control-flow scope should stay within ordinary `if`/call/`when` constructs explicitly named
  in the ROADMAP success criteria, not attempt full Kotlin-language expression coverage (loops, try/catch, lambdas,
  etc. are not named success criteria and should be treated as likely out of scope unless research finds them
  load-bearing for the two stated criteria)
- Ground-truth empirical measurement before implementing byte-level pickling logic remains this project's core
  discipline (established Phase 2, continued through every phase since) — applies directly here for whatever TASTY
  body-tree shapes get chosen (a real scalac compile-and-dump of hand-written `if`/call/`when`-over-sealed bodies,
  before any pickler code is written)

### Deferred Ideas (OUT OF SCOPE)

- Arrow real-world validation of method-body translation at scale (Phase 8) — this phase proves the mechanism works
  with hand-built/synthetic fixtures covering the two named success criteria; Phase 8 stress-tests it against Arrow's
  actual method bodies
- Full Kotlin-language expression/statement coverage (loops, try/catch, lambdas, coroutines) — explicitly out of
  PROJECT.md's v1 scope beyond what's needed for `if`/call/`when`-over-sealed
- Configurable Scala/Kotlin versions — deferred to Phase 9 (added 2026-08-26), unrelated to this phase's scope
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| BODY-01 | Generated TASTY translates Kotlin method control flow (`if`, calls) faithfully enough for a real Scala 3 caller to get correct typechecking and runtime behavior | **Already satisfied today** by the existing body-less `DEFDEF` emission, for ordinary (non-extension, non-top-level-facade) instance/companion methods whose declaring class carries kotlinc's own real `.class` bytecode — proven by real scalac-compile-and-EXECUTE evidence (see Summary). Phase 7's job is to close this for real with a **permanent** real-Kotlin-through-real-pipeline acceptance test (mirroring 05-06's pattern), not to build an expression-IR translator. Must explicitly scope the acceptance test to instance/companion methods, not top-level/extension functions (see Pitfall: `$package$` facade runtime gap). |
| BODY-02 | A Kotlin `when` expression over a sealed hierarchy is translated into a genuine Scala 3 `match` with working exhaustiveness checking | The **behavioral** half (typecheck + correct runtime result for a caller invoking a `when`-dispatching method) is **already satisfied today** by body-less `DEFDEF`, proven by the same real-execution methodology as BODY-01. The **exhaustiveness-checking** half is **already fully delivered by Phase 5's SEALED/@Child TASTY metadata**, independent of the producing method's body content — a Scala 3 consumer writing their own `match` against any Kotlin-derived sealed hierarchy already gets genuine exhaustiveness checking (proven, `SEALED-01/02/03` closed). The measured ground-truth `MATCH`/`CASEDEF`/`UNAPPLY`/`BIND` TASTY shape (see Code Examples) is retained as reference documentation in case the planner wants defensive/future-proofing body emission, but is not required to hit either literal success criterion. |
</phase_requirements>

## Summary

This research resolves ARCHITECTURE.md's Anti-Pattern 4 tension with real evidence, not inference: **a body-less
`DEFDEF` already satisfies both BODY-01 and BODY-02's literal, stated success criteria today**, for ordinary
Kotlin methods (instance methods, methods on data classes/enums/sealed subtypes) whose declaring class carries
kotlinc's own genuinely-compiled `.class` bytecode. Three real scalac-compile-and-EXECUTE experiments were run
against the actual Kettle pipeline (real kotlinc + `KettlePluginRegistrar` + real scalac 3.3.8, not hand-built
fixtures) during this research:

1. A real Kotlin instance method with `if`/call control flow (`Calc.classify`), emitted with today's body-less
   `DEFDEF`, was called from real Scala 3 source, compiled by real `scalac`, and **executed** — the correct runtime
   result (`"positive|zero|negative:-3"`) was produced. **BODY-01's literal success criterion already holds.**
2. The identical experiment, but with the method's body being a Kotlin `when` expression over a sealed hierarchy
   (`Describer.describe(s: Shape)`), also passed — correct runtime result (`"circle:1.5|square:2.0"`), no
   `AbstractMethodError`/`NoSuchMethodError`/link failure of any kind. **BODY-02's behavioral half also already
   holds**, with zero body-tree translation.
3. A real hand-written Scala 3 `match` over a sealed hierarchy was compiled and its TASTY dumped byte-for-byte
   (reusing Phase 5's `SealedGroundTruthTest` fixture package and `AstDecoder`/`TastyDump`), producing the
   ground-truth `MATCH`/`CASEDEF`/`UNAPPLY`/`BIND`/`TYPED` node sequence a hand-rolled pickler would need if a
   genuine match-tree body were ever required (see Code Examples) — kept as reference, not as a required
   deliverable, since (2) shows it's not needed for either stated success criterion.

**Why this works, mechanically:** TASTY drives typechecking; the JVM `invokevirtual`/`invokestatic` dispatch at
runtime resolves against the real `.class` file's real method body by descriptor match, independent of what (if
anything) the TASTY tree said the body was. Kettle already ships the real, untouched `kotlinc`-compiled `.class`
next to its TASTY sidecar for ordinary classes (Phase 3 architecture) — that bytecode already contains the
correct `if`/`when`/call control flow, compiled by a real, trusted compiler (`kotlinc`), not reimplemented by
Kettle. `match`-exhaustiveness for a Scala 3 caller's OWN `match` expression is a property of the `SEALED`/`@Child`
declaration on the TYPE (Phase 5, already complete) — entirely decoupled from what the producing Kotlin method's
own body looked like. No consuming, non-inline `scalac` compilation ever re-typechecks or re-verifies a callee's
body tree from TASTY; that verification (if it ever happened) occurred once, when the ORIGINAL declaring
compilation unit was typechecked — and for Kettle-emitted TASTY, no such original `scalac` typer pass ever ran,
because Kettle hand-pickles already-resolved Kotlin IR directly.

**A separate, real gap was discovered** (not part of BODY-01/02 as scoped): a top-level Kotlin function or
extension function, called via Kettle's synthetic `$package$` facade module (`KettleClassFileWriter.emptyClass()`,
zero members, no `MODULE$` field), throws `NoSuchFieldError: ... does not have member field '... MODULE$'` at
runtime — the facade module is not runtime-backed the way Phase 4 already backs case classes and enums. This is a
pre-existing, already-implicitly-scoped-out gap (Phase 5's own `SealedHierarchyAcceptanceTest` KDoc already notes
object-subtype runtime backing is out of scope; `Scala3TastyEmitter.writeTo`'s own comments confirm every object
module class, not just `$package$`, gets the same empty-stub treatment). It is newly *confirmed by direct runtime
execution* here, and is highly relevant to Phase 8 (Arrow is extension-function-heavy) — flagged as an Open
Question, not folded into this phase's scope.

**Primary recommendation:** Do NOT build a general Kotlin-expression-IR-to-TASTY-body translator. Scope Phase 7 as
a small, evidence-driven, mostly test-and-documentation phase: (a) promote the real-pipeline BODY-01/BODY-02
experiments run during this research into permanent acceptance tests (Phase-5-05-06-style: "close it with a real
Kotlin-through-real-pipeline round trip," likely with little-to-no production code change needed for the control-flow
half), (b) explicitly scope those acceptance tests to instance/companion methods (not top-level/extension functions,
which hit the separate `$package$` runtime-backing gap), and (c) correct `Scala3DefDef`'s own stale KDoc promise
("Bodies arrive in Phase 7") to state the measured finding rather than silently leaving it unfulfilled.

## Standard Stack

No new stack additions. Reuses the entire existing pipeline unchanged:

| Component | Role in this phase |
|-----------|--------------------|
| `KettleEmittedClasspath` (`kettle-compiler-plugin` test support) | Real kotlinc + `KettlePluginRegistrar` + `TastyAttributionPass` round trip — the harness both new experiments and the eventual permanent acceptance tests use |
| `ScalaOracle` (`kettle-testkit`) | `compile()` for typecheck-only assertions, `invokeObjectMethod()` for real JVM execution — rung 3 of the "three rungs of evidence" pattern |
| `AstDecoder`/`TastyDump` (`kettle-tasty-emitter` test support) | Ground-truth TASTY shape measurement — reused verbatim from Phase 2/3/5 for the `match`-shape dump |
| `SealedGroundTruthTest`'s `kettle.ref` fixture package | Reused as-is for the hand-written `match`-over-sealed-hierarchy ground-truth dump |

No version bumps, no new dependencies. `Scala3DefDef` (kettle-model) and `Scala3TreePickler.defDef()`
(kettle-tasty-emitter) are the only production types in scope, and per the evidence below, likely need **no**
functional change for BODY-01/02's literal success criteria — only possibly a corrected KDoc.

## Architecture Patterns

### Pattern 1: Runtime dispatch is JVM-bytecode-driven, not TASTY-body-driven, for non-inline members

**What:** For any non-`inline` Scala 3 member, the compiled caller's bytecode contains an ordinary
`invokevirtual`/`invokestatic`/`invokeinterface` instruction targeting the callee by JVM descriptor. The JVM
resolves that instruction against the real `.class` file at runtime — TASTY is consulted only during `scalac`'s own
compile-time typechecking of the CALLER, never again at the JVM level. **When to use:** This is the mechanical
reason why body-less `DEFDEF`s already work for BODY-01/02 — it generalizes to any future body-independent
member, and is why "stub the body" is safe specifically for non-inline members.
**Evidence:**
```
// Real Kotlin (Calc.kt), compiled through the real Kettle pipeline with today's body-less DEFDEF emission:
class Calc {
    fun negativeLabel(n: Int): String = "negative:" + n
    fun classify(n: Int): String {
        if (n > 0) { return "positive" }
        else if (n == 0) { return "zero" }
        else { return negativeLabel(n) }
    }
}

// Real Scala 3 consumer, compiled by real scalac against Kettle's emitted classpath, then EXECUTED:
object Consumer {
  def run(): String = {
    val c = new kettle.sample.Calc
    c.classify(5) + "|" + c.classify(0) + "|" + c.classify(-3)
  }
}
// Result: "positive|zero|negative:-3"  (matches expected; scalac compiled clean, JVM executed correctly)
```
This experiment (and the `when`-over-sealed variant below) is the direct, repeatable source of the primary
recommendation. Re-run it verbatim as the eventual permanent `BODY-01`/`BODY-02` acceptance test.

```
// Same methodology, when-over-sealed-hierarchy variant:
sealed interface Shape
data class Circle(val radius: Double) : Shape
data class Square(val side: Double) : Shape

class Describer {
    fun describe(s: Shape): String = when (s) {
        is Circle -> "circle:" + s.radius
        is Square -> "square:" + s.side
    }
}
// Scala 3 caller: d.describe(circleInstance) + "|" + d.describe(squareInstance)
// Result: "circle:1.5|square:2.0" — correct, with today's body-less DEFDEF, zero match-tree translation.
```

### Pattern 2: `match`-exhaustiveness is a property of the SEALED/@Child type declaration, not the body

**What:** Scala 3's own exhaustiveness checker only ever runs when `scalac` is TYPECHECKING SOURCE code that
contains a `match` expression — it consumes the sealed type's `@Child` annotations (Phase 5's job, already
complete: `SEALED-01/02/03`) to enumerate known subtypes. It never independently re-verifies a callee's TASTY body
tree for a non-inline member, because no `scalac` typer pass ever runs over Kettle-hand-pickled body content at
all — Kettle writes already-resolved trees directly, bypassing dotc's typer/pattern-match-checker phases entirely.
**When to use:** This is why BODY-02's "working exhaustiveness checking" half is already delivered in full by
Phase 5, independent of whether the Kotlin `when` that PRODUCED a sealed-typed value is ever translated into a
`match` tree in TASTY. **Trade-off:** if a future feature needs `inline` support (explicitly out of v1 scope,
`FUTURE-01`), this pattern would need revisiting — inlined bodies ARE re-typechecked at the call site, so a
stubbed body would then be genuinely insufficient. Flag this dependency explicitly if inline support is ever
picked up.

### Pattern 3: Ground-truth `match`-over-sealed-hierarchy TASTY shape (reference only, not required)

Measured via a real scalac 3.3.8 compile of a hand-written `match` over a sealed trait + two case-class subtypes
(`kettle.ref.Shape`/`Circle`/`Square`, reusing `SealedGroundTruthTest`'s own fixture package), dumped with
`AstDecoder`/`TastyDump`. Kept here only as a reference for the planner if defensive/forward-looking body
emission is ever chosen despite not being required:

```
DEFDEF "describe"
  PARAM "s": Shape
  IDENTtpt "String"                      // return type
  MATCH
    TERMREFdirect                        // the scrutinee: a reference to PARAM "s"
    CASEDEF
      TYPED
        UNAPPLY
          SELECTin "unapply[Signed(kettle.ref.Circle):kettle.ref.Circle]"
            TERMREF "Circle"             // the companion object
            TYPEREF "Circle$"            // companion's own type, disambiguating the overload
          TYPEREF "Circle"               // the pattern's static type
          BIND "r"                       // one BIND per extracted constructor field
            TYPEREF "Double"
            IDENT "_"                    // wildcard placeholder nested under the BIND
      BLOCK                              // case body
        APPLY  ...  "circle:" + r
    CASEDEF                              // second case, identical shape, for Square
      ...
```

**Key implication if this were ever needed:** every `unapply` reference in the pattern targets the case class's own
companion `unapply` method — which Phase 4's case-class synthesis (DATA-01, already complete) already emits for
every Kotlin data class. A hypothetical match-tree translator would be almost entirely REUSE of already-emitted
companion scaffolding (SELECTin + BIND + TYPED wrapping), not new semantic machinery — consistent with FEATURES.md's
own framing ("this mostly falls out for free"). This is presented as reference/fallback documentation, not a
required deliverable, given Pattern 1/2's evidence.

### Anti-Patterns to Avoid

- **Building a general `IrIf`/`IrWhen`/`IrCall`/`IrGetValue`/`IrConst`-to-TASTY-body translator "to be safe":** The
  real-execution evidence above shows this is unnecessary for either stated success criterion. Per PROJECT.md's own
  "Out of Scope" discipline and this phase's `<decisions>` guidance ("stub what's genuinely unobserved, translate
  what's genuinely load-bearing"), building this machinery anyway would be exactly the anti-pattern
  ARCHITECTURE.md's original Anti-Pattern 4 warned against — effort spent on something invisible to the acceptance
  test. If a future phase (default-parameter value expressions, operator overloading, per FEATURES.md's dependency
  graph) needs general expression-IR translation, build it THEN, scoped to that phase's actual need.
- **Testing BODY-01/02 against a top-level function or extension function:** This would silently conflate a
  genuinely-already-solved problem (control-flow-body correctness) with a genuinely-still-broken, pre-existing,
  separately-scoped problem (the `$package$`/module-facade runtime-backing gap — see Pitfalls). Use an ordinary
  instance or companion method on a real Kotlin class for both acceptance tests.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Runtime-correct method dispatch for non-inline control flow | An expression-IR-to-TASTY-body translator | The real `.class` file kotlinc already compiles correctly, alongside a body-less `DEFDEF` | Proven by direct execution (Pattern 1); JVM dispatch never consults the TASTY body for non-inline members |
| `match` exhaustiveness for a value of Kotlin-sealed type | A separate exhaustiveness-metadata mechanism tied to method bodies | Phase 5's `SEALED`/`@Child` TASTY declaration, already complete | Exhaustiveness is entirely a property of the type declaration a caller's OWN `match` is checked against, not the producing method's body (Pattern 2) |
| Pattern-matching against a case-class subtype, if ever needed | Hand-rolled `unapply`-equivalent dispatch logic | The case class's own companion `unapply` (Phase 4, DATA-01, already emitted) | Confirmed by the ground-truth `UNAPPLY`/`SELECTin` shape (Pattern 3) — reuses existing companion scaffolding |

**Key insight:** Every genuinely-remaining piece of this phase's stated scope is already solved by combining
Phase 3's architecture (real `.class` alongside TASTY sidecar) with Phase 4/5's already-landed work (case-class
`unapply`, sealed `@Child`). The phase's real job is proving this with permanent, real-pipeline evidence and
correcting stale documentation — not new translation machinery.

## Common Pitfalls

### Pitfall 1: Conflating "body-less DEFDEF is fine for control flow" with "any Kettle-synthesized class is fine"

**What goes wrong:** Assuming the BODY-01/02 finding ("bodies don't need translation because the real `.class`
carries correct bytecode") generalizes to EVERY Kettle-emitted class, including ones Kettle itself synthesizes as
EMPTY stubs (`KettleClassFileWriter.emptyClass()` — every object/module class: `Solo$`, `Pair$`,
`Tops$package$`, `Ext$package$`, sealed-object-subtype module classes).
**Why it happens:** The reasoning "real `.class` drives runtime execution, TASTY body doesn't matter" is only true
when the real `.class` in question actually IS kotlinc's genuinely-compiled bytecode. For Kettle's own synthesized
module/facade classes, there is no such real bytecode — Kettle writes an intentionally empty stub with zero
members, no `MODULE$` field.
**How to avoid:** Scope BODY-01/02's acceptance tests to instance/companion methods on ordinary Kotlin classes
(which DO have real kotlinc bytecode). Do not test (or claim coverage for) top-level functions or extension
functions in this phase.
**Warning signs / measured evidence:** A real experiment during this research — a Kotlin top-level extension
function `fun Box.double(): Int = value * 2`, called from Scala 3 through Kettle's `Ext$package$` facade — typechecked
successfully under `scalac` but threw at runtime:
```
Caused by: java.lang.NoSuchFieldError: Class kettle.sample.Ext$package$ does not have member field
'kettle.sample.Ext$package$ MODULE$'
```
This is a **separate, pre-existing gap** (module/facade runtime backing, same category as Phase 4's case-class/enum
runtime backing, but for objects/facades — already implicitly out of scope per Phase 5's own
`SealedHierarchyAcceptanceTest` KDoc: "giving object subtypes a runtime backing is explicitly out of this phase's
scope"), not a BODY-01/02 defect. Flag prominently for Phase 8 risk (Arrow's entire API surface is extension-function-
delivered per FEATURES.md's Arrow stress-test analysis) — recommend the planner explicitly note this as a known,
tracked gap rather than silently discover it during Arrow validation.

### Pitfall 2: `kotlin.NoWhenBranchMatchedException` classpath gap in test harnesses only

**What goes wrong:** A real, exhaustive Kotlin `when`-as-expression still compiles a defensive
`else -> throw NoWhenBranchMatchedException()` branch into the real bytecode (Kotlin's own safety net, independent
of Kettle). A minimal Scala-only JVM invocation classpath (just the Scala runtime + Kettle's emitted classes) does
not carry `kotlin-stdlib`, so this throws `NoClassDefFoundError: kotlin/NoWhenBranchMatchedException` even though
the actual `when` branch taken is correct.
**Why it happens:** Test-harness classpath construction, not a real Kettle/scalac interop issue — real consumers
who depend on a Kettle-built Kotlin library get `kotlin-stdlib` transitively (standard Kotlin-library consumption),
exactly as `EnumRuntimeRoundTripTest` already discovered and worked around for `kotlin.enums.EnumEntriesKt`.
**How to avoid:** Any BODY-02 acceptance test invoking a real `when`-dispatching method must add a kotlin-stdlib
jar (resolved via `Class.forName(...).protectionDomain.codeSource.location`, same idiom as
`EnumRuntimeRoundTripTest.kotlinStdlibJar`) to `ScalaOracle.invokeObjectMethod`'s classpath list.
**Warning signs:** `NoClassDefFoundError`/`ClassNotFoundException` mentioning any `kotlin.*` runtime class during
an execution-rung test — always a test-harness classpath gap, not a Kettle correctness defect, when the missing
class is a real Kotlin stdlib type.

### Pitfall 3: Stale documentation promising work that evidence shows is unnecessary

**What goes wrong:** `Scala3DefDef`'s own KDoc currently states: "No body field: Phase 3 emits signatures only...
Bodies arrive in Phase 7 (BODY-01)." If Phase 7 closes BODY-01/02 without adding a body field (per this research's
recommendation), that KDoc becomes a stale, unfulfilled promise with no explanation.
**How to avoid:** Explicitly update the KDoc to state the measured finding (body-less DEFDEF already satisfies
BODY-01/02's stated success criteria; see 07-RESEARCH.md/07-SUMMARY.md for the evidence) rather than silently
leaving it. This is a small, cheap documentation-correctness task worth including as an explicit plan task.

## Code Examples

See Architecture Patterns 1 and 3 above for the two load-bearing verified examples (real execution round trip;
ground-truth `match` TASTY shape). Both were produced by real scalac 3.3.8 compiles against the real Kettle
pipeline during this research session, not hand-inferred.

## State of the Art

| Old Approach (assumed pre-Phase-7) | Current, Evidence-Backed Approach | When Changed | Impact |
|--------------------------------------|-------------------------------------|---------------|--------|
| ARCHITECTURE.md's Anti-Pattern 4 (2026-08-01): "stub ordinary bodies; reserve real translation for inline/given-macros" — written before Phase 4's runtime-backing work existed, so it wasn't clear whether that runtime-backing precedent changed the calculus | Confirmed correct, WITH a documented boundary condition: it holds for real-kotlinc-backed classes; it does NOT extend to Kettle's own synthesized module/facade stubs (Pitfall 1) | This research, 2026-08-26 | BODY-01/02 planning can proceed as a small, evidence-driven phase rather than a general translator; the module-facade gap needs its own explicit tracking, likely as Phase-8-adjacent risk |
| CONTEXT.md's framing: "Scala 3's own compiler runs exhaustiveness checking against the actual TASTY match tree, this cannot be stubbed away" | Refined: exhaustiveness checking against a SEALED type's `@Child` list is real and unstoppable — but it is a property of the CALLER's own `match` expression against the TYPE declaration (Phase 5), not of the PRODUCING method's body tree, which no non-inline consumer ever re-verifies | This research, 2026-08-26 | The literal claim in CONTEXT.md was directionally right (exhaustiveness IS real and unstubbable) but attached to the wrong tree (type declaration, not method body) — BODY-02's match-tree requirement is not load-bearing for its own stated success criterion |

## Open Questions

1. **Does BODY-01's "a Kotlin method... called from Scala 3" intentionally include top-level/extension functions?**
   - What we know: Instance/companion methods already work today (proven). Top-level/extension functions currently
     fail at runtime due to the `$package$`/module-facade backing gap (Pitfall 1), unrelated to body content.
   - What's unclear: REQUIREMENTS.md's BODY-01 wording doesn't specify instance vs. top-level. CONTEXT.md's own
     scope notes say "Runtime-backing... is explicitly NOT expected to need changes here," which reads as an
     assumption made before this gap was confirmed by direct execution.
   - Recommendation: Scope BODY-01/02's acceptance tests to instance/companion methods only (matches what
     Phase 6 already established as EXT-01/02's typecheck-only boundary), and record the `$package$` runtime-backing
     gap as an explicit, separately-tracked risk item for Phase 8 (Arrow's extension-function-heavy surface) rather
     than silently absorbing it into this phase's scope or silently ignoring it.

2. **Should Phase 7 add a `body` field to `Scala3DefDef` at all, even if unused for BODY-01/02?**
   - What we know: Neither stated success criterion requires it. FEATURES.md's dependency graph notes that a
     FUTURE feature (default-parameter value expressions, explicitly v1.x/P2, `FIDELITY-01`) will need general
     expression-IR translation, reusing whatever machinery this phase might build.
   - What's unclear: Whether pre-building body-translation scaffolding now (even if unexercised by BODY-01/02) is
     worth the complexity given this project's own "don't build unobserved machinery" discipline
     (Anti-Pattern 4's original spirit, reaffirmed by this research).
   - Recommendation: Do not add a body field in Phase 7. Let the future phase that actually needs expression-IR
     translation (default parameters, v1.x) design it against its own concrete requirements, informed by this
     phase's ground-truth `match`-shape measurement (Pattern 3) if that future phase also needs `when`-over-sealed
     translation.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), via Gradle `test` tasks per module |
| Config file | none — Gradle's default JUnit Platform wiring, established Phase 1 |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<TestClass>" -PscalaTestVersion=3.3.8` |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8` (repeat with `-PscalaTestVersion=3.8.4` for the other matrix leg, per project convention) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| BODY-01 | Real Kotlin instance method with `if`/call control flow, called from real Scala 3, typechecks and executes correctly | real-pipeline acceptance (rung 3: real scalac compile + real JVM execution) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.MethodBodyAcceptanceTest" -PscalaTestVersion=3.3.8` | ❌ Wave 0 — promote this research's `ResearchBodylessExperimentTest` methodology into a permanent test class |
| BODY-02 | Real Kotlin `when`-over-sealed-hierarchy dispatch method, called from real Scala 3, typechecks and executes correctly; a Scala 3 consumer's own `match` over the same hierarchy is genuinely exhaustiveness-checked | real-pipeline acceptance (rung 3, reusing Phase 5's exhaustiveness-checking test pattern for the second half) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.WhenOverSealedAcceptanceTest" -PscalaTestVersion=3.3.8` | ❌ Wave 0 — promote this research's `ResearchWhenOverSealedBodylessExperimentTest` methodology; exhaustiveness half already covered by `SealedHierarchyAcceptanceTest`, reuse rather than duplicate |

### Sampling Rate
- **Per task commit:** targeted `--tests` run of the new acceptance test class, one matrix leg (3.3.8)
- **Per wave merge:** whole-module `:kettle-compiler-plugin:test` on both matrix legs (3.3.8 and 3.8.4)
- **Phase gate:** Full downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) green on both legs before `/gsd:verify-work`, matching Phase 5/6's own closing discipline

### Wave 0 Gaps
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt` — permanent BODY-01 acceptance test, promoted from this research's real-execution experiment (instance method, `if`/call control flow, real scalac compile + real JVM execution, asserting the correct runtime result)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt` — permanent BODY-02 acceptance test, promoted from this research's real-execution experiment (instance method dispatching via `when`-over-sealed, real scalac compile + real JVM execution; remember the `kotlin-stdlib` classpath addition for `NoWhenBranchMatchedException`, Pitfall 2)
- [ ] No new test framework/config needed — reuses `KettleEmittedClasspath`, `ScalaOracle`, `AstDecoder`/`TastyDump`, and Phase 5's `SealedGroundTruthTest`/`SealedHierarchyAcceptanceTest` fixtures verbatim

*(All other phase requirements' automated test coverage is already satisfied by existing Phase 1-6 infrastructure — no framework installation needed.)*

## Sources

### Primary (HIGH confidence — real, repeatable evidence gathered directly during this research)
- Real scalac 3.3.8 compile-and-EXECUTE round trip: Kotlin `Calc.classify` (`if`/call control flow), body-less
  `DEFDEF`, real Kettle pipeline (`KettleEmittedClasspath`), real Scala 3 consumer, real JVM execution via
  `ScalaOracle.invokeObjectMethod` — correct result `"positive|zero|negative:-3"`
- Real scalac 3.3.8 compile-and-EXECUTE round trip: Kotlin `Describer.describe` (`when`-over-sealed-hierarchy
  dispatch), body-less `DEFDEF`, same methodology — correct result `"circle:1.5|square:2.0"` (after adding
  `kotlin-stdlib` to the invocation classpath for `NoWhenBranchMatchedException`, a test-harness-only gap)
- Real scalac 3.3.8 compile-and-EXECUTE round trip: Kotlin top-level extension function `Box.double()` through
  Kettle's `Ext$package$` facade — typechecked, but threw `NoSuchFieldError: ... MODULE$` at runtime, confirming
  the module/facade runtime-backing gap is real and separate from BODY-01/02
- Real scalac 3.3.8 compile-and-dump of a hand-written `match` over a sealed hierarchy, reusing
  `SealedGroundTruthTest`'s `kettle.ref` fixture package and `AstDecoder`/`TastyDump` — ground-truth
  `MATCH`/`CASEDEF`/`UNAPPLY`/`BIND`/`TYPED` node sequence recorded in Architecture Patterns, Pattern 3
- Direct source inspection: `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (`Scala3DefDef`
  has no body field; KDoc explicitly defers to Phase 7) and
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`'s `defDef()` (emits no
  body bytes today, confirming the exact current shape)
- Direct source inspection: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt`
  (`writeTo`) and `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt`
  (`emptyClass`) — confirms every object/module class (not just `$package$`) is an intentionally empty stub today

### Secondary (MEDIUM confidence)
- Phase 5's own `SealedHierarchyAcceptanceTest.kt` KDoc, already explicitly noting "runtime behaviour of any sealed
  subtype — out of this phase's scope... scalac's exhaustiveness checking is driven purely by compile-time TASTY
  flags/annotations, no JVM-level marker" — independently corroborates this research's Pattern 2 finding
- `.planning/research/ARCHITECTURE.md`'s Anti-Pattern 4 (2026-08-01) — directionally correct per this research's
  evidence, refined with the module-facade boundary condition (Pitfall 1)

### Tertiary (LOW confidence — training-data knowledge, not independently re-verified this session)
- General knowledge of Kotlin compiler IR internals (`IrWhen`/`IrBranch` unifying `if` and `when` as branch lists,
  `IrCall`/`IrGetValue`/`IrConst` for simple operands) — not independently verified via Context7 or official docs
  this session, and NOT load-bearing for this research's primary recommendation (since general expression-IR
  translation is the explicitly-NOT-recommended path). If a future phase does need this (e.g., default-parameter
  value-expression translation), re-verify against current Kotlin compiler source/docs at that time rather than
  relying on this note.

## Metadata

**Confidence breakdown:**
- Central architectural recommendation (body-less DEFDEF suffices for BODY-01/02): HIGH — proven by real,
  repeatable scalac-compile-and-execute evidence gathered this session, not inferred
- Module/facade runtime-backing gap: HIGH — proven by real execution (`NoSuchFieldError`), though its resolution
  is explicitly out of this phase's recommended scope
- `match` TASTY ground-truth shape (Pattern 3): HIGH for the measured shape itself (real scalac dump); MEDIUM for
  its practical necessity, since evidence shows it's not required for BODY-02's stated criteria
- Kotlin IR node-shape details (IrWhen/IrBranch etc.): LOW — training-data only, not independently re-verified,
  and not load-bearing for the recommendation

**Research date:** 2026-08-26
**Valid until:** 30 days (stable finding, tied to already-frozen Phase 3-6 production code and pinned
Kotlin 2.4.0 / Scala 3.3.8 & 3.8.4 toolchain versions per STACK.md; re-verify if either toolchain version changes)
