# Phase 11: Retroactive Formalization & Row 27 Spike - Research

**Researched:** 2026-08-30
**Domain:** Test-suite hardening + acceptance-test traceability + a measurement-only TASTY pickler spike (Kotlin→Scala 3 compiler plugin)
**Confidence:** HIGH — every claim below is read directly from the shipped test files, `Scala3TreePickler.kt`, the ground-truth test harness, and the milestone research docs. The only MEDIUM areas are the *outcome* of the Row 27 spike (that is the spike's job) and whether adding `runtimeBacking.skipped.isEmpty()` surfaces a latent spurious-skip in one of the operator/named-arg fixtures (treat as TDD: add, run, see).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Phase Boundary (delivers NO new product behavior)

1. **Retroactive formalization** — the 37 ad-hoc post-v1.0 commits (2026-08-29), currently tracked only in
   `FEATURE-PARITY.md`, become tracked v1.1 requirements (FIDELITY-01a, FIDELITY-02, FIDELITY-03, FIDELITY-04,
   FIDELITY-05, FIDELITY-06, FIDELITY-14, FUTURE-07, FUTURE-10, FUTURE-11). Each construct is re-verified
   rung-3 on both matrix legs and its acceptance test is hardened before the requirement ID is ticked.
2. **Acceptance-test hardening** — every formalized construct's acceptance test asserts real JVM execution
   (`ScalaOracle.invokeObjectMethod` returning a concrete value), `out.attribution.runtimeBacking.skipped.isEmpty()`,
   and `out.kettleWarnings.isEmpty()` — never `.compile(...).success` alone. Gaps in the 2026-08-29 tests
   (typecheck-only assertions, missing both-legs coverage) are closed.
3. **Row 27 spike (GENINFER-01)** — a measurement-only investigation producing a written go/no-go verdict on
   generic-constructor type inference, with the evidence Phase 16 needs to scope the fix.

### Locked Decisions

**Retroactive formalization**
- One requirement ID per FEATURE-PARITY construct, reusing the existing IDs (FIDELITY-0x / FUTURE-0x) for
  1:1 traceability with `FEATURE-PARITY.md`. FIDELITY-14 is the new ID for mutable class-body `var`
  properties (FEATURE-PARITY "row 26", previously unnumbered).
- For each construct: locate its existing `*AcceptanceTest`, confirm it runs real kotlinc → real plugin →
  real scalac → **real JVM execution** on **both** legs (3.3.8 and 3.8.4), and harden it if it does not.
  Only after the hardened test is green on both legs does the closing plan tick that requirement ID.
- `internal` visibility (FIDELITY-06): the acceptance test must positively confirm a Scala consumer
  **cannot resolve** an `internal` member (it is absent from emitted TASTY), not merely that public members
  still work.

**Row 27 spike (GENINFER-01) — measurement only, NO production code**
- Deliverables (all four required for the verdict):
  1. Ground-truth cross-scope `SHAREDtype` byte dumps for `class Box[T]` and `class Pair[A, B]` as real
     scalac pickles them, on **both** 3.3.8 and 3.8.4 (inference behavior genuinely differs across the line).
  2. A throwaway-branch prototype of the pickler change (class `TYPEPARAM` shared by address into the
     primary-constructor `DEFDEF` type clause), validated by `TastyQueryReadBackTest` + a real
     `new Box(Circle(1.0))` inference test.
  3. The full acceptance suite run against the prototype branch on **both** legs — a measured regression list
     (every generic class Kettle emits is in the blast radius: all of Arrow, `Mirror` derivation, nested
     sealed hierarchies).
  4. A written go/no-go document with a recommendation and the regression list.
- **"No-go" is an acceptable outcome.** On no-go: `new Box[T](x)` is documented as the permanent form,
  `FEATURE-PARITY.md` row 27 is marked won't-fix, GENINFER-02 is descoped (not failed). Phase 16 then ships
  intersection bounds + class-level f-bounds only.
- Open question the spike should answer if cheap: does a Kettle-emitted generic **data** class already infer
  through its companion `apply`, or does `apply` carry the same fresh-symbol defect?

**Bookkeeping discipline (a tracked past bug)**
- The spike plan (GENINFER-01 measurement) **must not** carry any other requirement ID.
- Only the phase's **designated closing plan** ticks FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, and
  GENINFER-01 in `REQUIREMENTS.md` — and only after each construct's hardened test is green on both legs.
- Diff `REQUIREMENTS.md` after each plan finalizes.

### Claude's Discretion
- Plan decomposition (how many plans, how the formalization work is grouped vs. the spike).
- Exact wording of the go/no-go document and where it lives (suggest
  `.planning/phases/11-retroactive-formalization-row-27-spike/`).
- Which of the 2026-08-29 tests are already rung-3-solid (skip hardening) vs. need work — determined by
  reading each test, not assumed.

### Deferred Ideas (OUT OF SCOPE)
- Implementing the row 27 fix (GENINFER-02) — Phase 16, gated on this phase's verdict.
- f-bounded type parameters (BOUNDS-02) — Phase 16.
- Any new construct support — Phases 12-17.
- Any production change to `Scala3TreePickler.kt` or `Scala3TypeMapping.kt` (the spike is a throwaway
  branch, not a merge); implementing GENINFER-02; anything in Phases 12-18.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description (from REQUIREMENTS.md) | Research Support |
|----|-----------------------------------|------------------|
| **FIDELITY-01a** | Scala 3 named-argument syntax resolves against Kettle-emitted TASTY parameter names (zero production code) | `NamedArgumentAcceptanceTest` — already rung-3 execution on 4 shapes; needs only the `runtimeBacking.skipped` assertion + both-legs re-run. |
| **FIDELITY-02** | A Kotlin `operator fun` matching a Scala convention gets a real executable symbolic alias forwarding to the plain-named method | `OperatorOverloadAcceptanceTest` — rung-3 execution for `plus`/`get`/`invoke`/`unaryMinus` + negative control. **Coverage gap:** requirement lists 11 operators; test exercises 4. Needs `skipped` assertion + broader operator coverage (esp. `set`→`update`, a distinct mechanism). |
| **FIDELITY-03** | Kotlin nullable reference types → plain `T`; a nullable primitive (`Int?`) boxes to its real `java.lang.*` wrapper | `NullableTypeAcceptanceTest` — rung-3 for null-arg / nullable-return / non-null-rejected-at-runtime. **Gap:** never asserts the *boxed wrapper type* for `Int?`; coerces to `String`. Needs `skipped` assertion + an explicit `is java.lang.Integer` assertion. |
| **FIDELITY-04** | Kotlin delegated properties (`by lazy`, custom delegate), both `val` and `var`, readable and writable from Scala via real getter/setter | `DelegatedPropertyAcceptanceTest` (`val` only) + `MutablePropertyAcceptanceTest`'s `DelegatedMutable` case (`var` write side). **Gap:** the `var` half lives in a different file. Needs `skipped` assertion + a self-contained `var`-delegated read/write case here (or a documented split). |
| **FIDELITY-05** | Kotlin companion factory (`companion object { operator fun invoke }`) callable as a factory call site from Scala, incl. a plain class's companion | `CompanionFactoryAcceptanceTest` — **already asserts `kettleWarnings.isEmpty()`, `runtimeBacking.skipped.isEmpty()`, and rung-3 execution** for both the operator-invoke factory and a plain non-operator `create`. Formalization = wording + traceability + both-legs re-run only. |
| **FIDELITY-06** | Kotlin `internal` members absent from the Kettle-emitted TASTY surface entirely | `InternalVisibilityAcceptanceTest` — rung-3 for public members; **positively confirms** `internalFun`/`InternalWidget`/`Widget.internalMethod` fail to compile from a Scala consumer (genuine TASTY absence), exactly as CONTEXT demands. Needs only the `skipped` assertion. |
| **FIDELITY-14** | Mutable class-body `var` properties (outside the primary ctor), delegated or not, pickle as mutable Scala `val` + setter and are assignable from Scala | `MutablePropertyAcceptanceTest` — **already asserts all three signals** + rung-3 (Int, String, delegated var). Ground-truth `MutablePropertyGroundTruthTest` exists. Formalization = new ID + wording + traceability + both-legs re-run only. |
| **FUTURE-07** | Kotlin function literals with receiver (`T.() -> R`) — functional half: receiver as leading positional param, ordinary Scala lambda works at runtime | `FunctionLiteralWithReceiverAcceptanceTest` — rung-3 for `Builder.() -> Unit` and `Int.(Int) -> Int`. Scope matches requirement (DSL ergonomics deferred, row 24). Needs only the `skipped` assertion. |
| **FUTURE-10** | A Kotlin callable/property reference used where a function type is expected, consumable as an ordinary Scala function value | `CallableReferenceAcceptanceTest` — rung-3 for a function-typed param and a fixture-internal `::square`-built `FunctionN`. Reflective half deferred (row 25). Needs only the `skipped` assertion. |
| **FUTURE-11** | A Kotlin `fun interface` (SAM) triggers automatic Scala 3 lambda conversion | `FunInterfaceAcceptanceTest` — rung-3 for top-level SAM, member SAM, and an explicit anonymous-class instance. Needs only the `skipped` assertion. |
| **GENINFER-01** | A written go/no-go decision backed by ground-truth `SHAREDtype` cross-scope byte dumps on both legs, a throwaway-branch prototype validated by `TastyQueryReadBackTest` + a real `new Box(Circle(1.0))` test + the full acceptance suite on both legs, and a measured regression list | Spike blueprint in this doc (§ "Row 27 Spike"). Root cause pre-measured in `GenericConstructorInferenceAcceptanceTest` KDoc + `Scala3TreePickler` Invariant 1. The `Picked`/`Patch`/`resolvePatches` machinery (08-06) is the thing the prototype extends across the `pickleClass`→`primaryConstructor` boundary. Ground-truth technique: copy `ArrowShapeGroundTruthTest` (`ScalaOracle.compile` a native Scala class → `TastyDump.parse` → `AstDecoder.decode`). |
</phase_requirements>

## Summary

Phase 11 is almost entirely a **test-and-bookkeeping phase**, plus **one isolated measurement spike**. There is no
new Kotlin construct, no mapper change, no pickler change that merges. The ten formalization requirements already
have real acceptance tests written during the 2026-08-29 gap-closure work; the research question was "how solid is
each, really?" — answered by reading all ten. The finding: **every one already does rung-3 execution
(`ScalaOracle.invokeObjectMethod` asserting a concrete value) and asserts `out.kettleWarnings.isEmpty()`**. Two of
the ten (`CompanionFactoryAcceptanceTest`, `MutablePropertyAcceptanceTest`) additionally assert
`out.attribution.runtimeBacking.skipped.isEmpty()` — the signal that the 2026-08-29 `facadeForwarders` bug hid in.
The remaining eight are missing only that one assertion. Three of the eight also have a genuine *coverage* gap
against their requirement's literal text: FIDELITY-02 (11 operators specified, 4 exercised), FIDELITY-03 (the
`Int?`→`java.lang.Integer` box is never asserted), FIDELITY-04 (the `var`-delegated half lives in a different
file).

The Row 27 spike is a well-scoped, low-ambiguity measurement task. The root cause is already measured and
documented in `GenericConstructorInferenceAcceptanceTest`'s own KDoc: real scalac shares one `Symbol` between a
generic class's type parameter and its primary constructor's matching one (pickled as a `SHAREDtype` address
back-reference); `Scala3TreePickler.constructorLevelTypeParam` writes a fresh, independent `TYPEPARAM`. The spike
must (a) dump the real `SHAREDtype` shape with the existing `TastyDump`/`AstDecoder` test harness on both legs,
(b) prototype the cross-scope address patch on a throwaway branch by extending the 08-06 `Picked`/`Patch`
machinery from `defDef()` up through `pickleClass()`/`primaryConstructor()`, (c) run the full both-legs suite +
both showcases against the prototype and record every regression, (d) write a verdict doc concrete enough that
Phase 16 can scope GENINFER-02 without re-measuring. A "no-go" is an acceptable, explicitly-planned outcome.

**Primary recommendation:** 3 plans — (1) test hardening (no requirement IDs), (2) Row 27 spike (no requirement
IDs, produces the verdict doc), (3) closing plan (re-run both legs + both showcases, then tick all 11 IDs in
`REQUIREMENTS.md` and update `FEATURE-PARITY.md`, diffing `REQUIREMENTS.md` after). Split plan (1) into two waves
only if the three coverage-gap tests grow.

## Standard Stack

**No new dependencies. No version bumps.** Per `STACK.md`: "v1.1 adds **zero** new production or test
dependency." Phase 11 adds *less* than that — it adds no production code at all.

### Test infrastructure already in place (all load-bearing for this phase)

| Component | Location | Purpose |
|-----------|----------|---------|
| `ScalaOracle` | `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` | Tier-3 harness. `compile(sources, outDir, extraClasspath, options)` → `ScalaCompileResult`; `invokeObjectMethod(classpath, objectFqn, methodName)` → `Any?` (the "execute" half). Runs an isolated in-process dotty `Driver`. |
| `KettleEmittedClasspath.from(tmp, *sources)` | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` | Real kotlinc + real `KettlePluginRegistrar` + `TastyAttributionPass`. Returns `KettleEmittedOutput(classesDir, compilerMessages, attribution)`. `.kettleWarnings` = lines containing `"Kettle:"`. `.attribution.runtimeBacking.skipped: List<String>`. |
| `TastyDump.parse(bytes): TastyFileLayout` | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` | Parses a real `.tasty` file into header + name table + sections. `.section("ASTs")!!.bytes`. |
| `AstDecoder.decode(asts, names): List<AstNode>` / `.render(asts, names)` | `.../emitter/support/AstDecoder.kt` | Grammar-driven `ASTs`-section decoder → tree of `AstNode(tag, name, children, ...)`. **Caveat documented in the file:** for `SHAREDtype`/`SHAREDterm` the nat is a byte address, not a name ref — `AstNode.name` is meaningless there. This is exactly the node the spike measures. |
| `TastyQueryReadBackTest` | `kettle-testkit/src/test/kotlin/dev/kettle/testkit/TastyQueryReadBackTest.kt` | tasty-query 1.8.0 semantic read-back oracle (symbol resolution, case-class flag, companion members, sealed parent linkage). The spike prototype validation target. |
| Matrix-leg control | `-PscalaTestVersion=3.3.8` / `-PscalaTestVersion=3.8.4` Gradle property; CI generates the matrix from `gradle.properties` (`kettleScalaLtsVersion` / `kettleScalaLatestVersion`). | A single test run exercises **one** leg. "Both legs" = run the Gradle command twice. |
| Golden-byte guard | `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` (`GOLDEN_BOX_ASTS`, 86 bytes) + `ClassPicklerTest.kt` | Byte-for-byte tripwire for any pickler change. The spike prototype **will** perturb these on the throwaway branch — that is data, not a failure. |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `TastyDump` + `AstDecoder` for the Row 27 ground truth | javap / `scala3-compiler` `-Xprint:pickler` | The repo's entire measurement discipline is built on `TastyDump`/`AstDecoder` (`ArrowShapeGroundTruthTest`, `CaseClassGroundTruthTest`, `SealedGroundTruthTest`, …). Reuse it — the decoder already knows the `firstNatTreeTag`/`firstASTTreeTag` boundaries and handles `SHAREDtype` as an address. |

**No installation step.** `./gradlew` is the entry point for everything.

## Per-Requirement Acceptance-Test Classification

The core deliverable of the formalization research. Every file is at
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/<Name>.kt`.

| Req | Test file | rung-3 exec? | `kettleWarnings.isEmpty()`? | `runtimeBacking.skipped.isEmpty()`? | Classification |
|-----|-----------|:---:|:---:|:---:|----------------|
| FIDELITY-05 | `CompanionFactoryAcceptanceTest` | ✅ | ✅ | ✅ | **SOLID** — wording/traceability only |
| FIDELITY-14 | `MutablePropertyAcceptanceTest` | ✅ | ✅ | ✅ | **SOLID** — new ID + wording/traceability only |
| FIDELITY-01a | `NamedArgumentAcceptanceTest` | ✅ (4 shapes) | ✅ | ❌ | **NEAR-SOLID** — add 1 assertion |
| FIDELITY-06 | `InternalVisibilityAcceptanceTest` | ✅ + positive absence proof | ✅ | ❌ | **NEAR-SOLID** — add 1 assertion (absence proof already present) |
| FUTURE-07 | `FunctionLiteralWithReceiverAcceptanceTest` | ✅ (2 shapes) | ✅ | ❌ | **NEAR-SOLID** — add 1 assertion |
| FUTURE-10 | `CallableReferenceAcceptanceTest` | ✅ (2 shapes) | ✅ | ❌ | **NEAR-SOLID** — add 1 assertion |
| FUTURE-11 | `FunInterfaceAcceptanceTest` | ✅ (3 shapes) | ✅ | ❌ | **NEAR-SOLID** — add 1 assertion |
| FIDELITY-02 | `OperatorOverloadAcceptanceTest` | ✅ (`plus`/`get`/`invoke`/`unaryMinus` + neg. control) | ✅ | ❌ | **NEEDS HARDENING** — add assertion + broaden operator coverage |
| FIDELITY-03 | `NullableTypeAcceptanceTest` | ✅ (null-arg / nullable-return / runtime-NPE) | ✅ | ❌ | **NEEDS HARDENING** — add assertion + assert `Int?` boxes to `java.lang.Integer` |
| FIDELITY-04 | `DelegatedPropertyAcceptanceTest` | ✅ (`val` lazy + custom delegate) | ✅ | ❌ | **NEEDS HARDENING** — add assertion + a self-contained `var`-delegated read/write case (or document the split to `MutablePropertyAcceptanceTest`) |

### The systematic gap: `runtimeBacking.skipped`

8 of 10 tests assert only `kettleWarnings` (a compiler-plugin diagnostic channel), not
`out.attribution.runtimeBacking.skipped` (the `RuntimeBackingPass` report). `FEATURE-PARITY.md`'s 2026-08-29
footer records exactly why this matters: the `RuntimeBackingSpec.facadeForwarders` bug produced spurious
"expected `Foo.apply`, but that host declares under 'apply': []" skips that *every prior acceptance test missed*
because they asserted on the wrong channel. That bug was fixed the same day, and `CompanionFactoryAcceptanceTest`
/ `MutablePropertyAcceptanceTest` / `DefaultArgumentAcceptanceTest` gained the assertion — but the other eight
never did.

**TDD note for the planner:** adding `assertTrue(out.attribution.runtimeBacking.skipped.isEmpty(), ...)` is not
guaranteed to pass on the first run. FIDELITY-02's operator-alias fixture and FIDELITY-01a's named-arg fixture
are the *exact* shapes (`OPERATOR_ALIAS` / `DEFAULT_FORWARD` synthetic entries) the `facadeForwarders` bug
touched. Write the assertion first, run it, and only then decide whether it's green or whether a real residual
skip needs fixing. Per project memory, the user wants failing tests written before implementation.

### The three real coverage gaps

- **FIDELITY-02** — requirement text enumerates `plus`/`minus`/`times`/`div`/`rem`/`unaryPlus`/`unaryMinus`/
  `not`/`get`/`invoke`/`set`. `OperatorOverloadAcceptanceTest` exercises `plus`, `unaryMinus`, `get`, `invoke`.
  `set`→`update` is a *distinct* mechanism (index assignment) and is completely untested. Minimum hardening: add
  `minus`/`times`/`not`/`unaryPlus` (cheap — same fixture shape) and a `set`→`update` case
  (`g(i) = v`). `FEATURE-PARITY.md` row 22 lists the deliberately-excluded set (`contains`/`compareTo`/`rangeTo`/
  compound-assignment) — the hardened test should name that exclusion explicitly.
- **FIDELITY-03** — `findEven(x: Int): Int?` is exercised, but the consumer coerces the result to `String`
  (`"null,4"`), so the boxed-wrapper claim in the requirement ("boxes to its real `java.lang.*` wrapper class")
  is never actually asserted. Add a case where the Scala consumer binds the `Int?` return to something that
  proves the box — e.g. return it as `Any` and assert `result.isInstanceOf[java.lang.Integer]`, or bind to a
  `java.lang.Integer` val. The pickler change that made this correct is `Scala3TypeMapping`'s
  `NULLABLE_PRIMITIVE_BOXES` table (2026-08-29 footer) — the test should pin its observable effect.
- **FIDELITY-04** — `DelegatedPropertyAcceptanceTest` covers `val` only. The `var`-delegated read/write path is
  proven in `MutablePropertyAcceptanceTest`'s `DelegatedMutable` test (`0->99`). The requirement's literal text
  ("both `val` and `var` … readable and writable") is therefore satisfied *across two files*. Cleanest fix: add
  a `var`-delegated case to `DelegatedPropertyAcceptanceTest` so FIDELITY-04 is self-contained; acceptable
  alternative: a comment in both files documenting the split and the closing plan noting it.

## Row 27 Spike (GENINFER-01)

### What is already known (do not re-derive)

Root cause, from `GenericConstructorInferenceAcceptanceTest`'s KDoc and `Scala3TreePickler`'s class KDoc
(Invariant 1):

- Real scalac reuses **one `Symbol`** for a generic class's type parameter and its primary constructor's
  matching one. Pickling de-duplicates: the constructor `DEFDEF`'s `TYPEPARAM` clause is a `SHAREDtype` (tag
  61) address back-reference to the class-level `TYPEPARAM` node's byte offset in the `ASTs` section.
- `Scala3TreePickler.primaryConstructor()` (line ~298) calls
  `constructorLevelTypeParam(it)` (line ~836) for each `cls.typeParams`, writing a **fresh**
  `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` node — same name, same bounds, **different symbol** once unpickled.
- Fresh-symbol typechecks and *executes* fine (`new Box[Circle](...)` works everywhere). It breaks
  type-argument **inference** only: `new Box(Circle(1.0))` and bare `Box(Circle(1.0))` both fail
  `Found: Circle, Required: Nothing & Box#T`.
- `GenericConstructorInferenceAcceptanceTest` already **PINS** this: three tests — explicit-type-arg works
  (control), `new`-inferred fails (pinned), bare-Creator-Application fails (pinned) — each with an "if this now
  SUCCEEDS, flip the assertion" note. These are the prototype's turn-green targets.

### The mechanism the prototype extends (08-06's `Picked`/`Patch`)

`Scala3TreePickler` is deliberately address-free ("**Invariant 1**"). The *one* existing exception, added in
08-06 and strictly `DEFDEF`-local:

- `defDef()` (line ~405) assigns `val scopeId = patchScopeCounter++` and builds
  `methodTypeParamLabels: name → "defdef$scopeId:name"`.
- Each of the method's own `TYPEPARAM` `Picked`s is labelled at **local offset 0**:
  `picked.copy(labels = picked.labels + (label to 0))` (line ~512).
- A reference to that param (`selfReference()`, line ~1155) emits `TYPEREFdirect` + `addrPlaceholder()`
  (`ByteArray(TastyBuffer.AddrWidth())`) and records a `Patch(placeholderOffset, label)`.
- `concatPicked()` (line ~1045) shifts every label and patch by its piece's start offset as pieces merge;
  `lengthFramedPicked()` shifts by the tag+length prefix width.
- `pickle()` (line ~96) calls `resolvePatches()` (line ~1078) **exactly once** at the top level — "the only
  point where offset 0 truly means the start of the ASTs section" — writing each target address with
  `TastyBuffer.putNat(offset, target, AddrWidth)` (dotc's own primitive).
- **Reusable as-is:** `Picked`, `Patch`, `concatPicked`, `lengthFramedPicked`, `resolvePatches`,
  `addrPlaceholder`, the single top-level resolution point, `patchScopeCounter`.

### What is new for Row 27 (the throwaway-branch prototype)

The reference and its target are in **different children of the `TEMPLATE`** (the class-level `TYPEPARAM` list
vs. the primary-constructor `DEFDEF`'s type-param slot), not within one `defDef()` call. Concretely, from
`STACK.md` §3 and `ARCHITECTURE.md` §3, read against the current source:

1. `pickleClass()` (line ~116): `val typeParams = cls.typeParams.map { classLevelTypeParam(it, cls) }` returns
   plain `ByteArray`s and is folded in via `plain(concat(typeParams))` (line ~139). The prototype must make
   these `Picked`s, each labelled at local offset 0 (e.g. `"class:<name>"`), carried through `concatPicked`
   into the `TEMPLATE`.
2. `primaryConstructor()` (line ~298) returns `ByteArray` and is folded in via `plain(constructor)` (line
   ~139). The prototype must make it return `Picked`, and for each class type parameter emit
   `SHAREDtype` + `addrPlaceholder()` + `Patch(offset, "class:<name>")` **instead of**
   `constructorLevelTypeParam(it)`.
3. Every function between `pickleClass`'s `TEMPLATE` assembly and `primaryConstructor` must thread `Picked`
   (currently: `caseAccessor`, `pickleParents`/`classParentApply`, `valDef`, `mutableSetterDefDef` all return
   `ByteArray`; only `defDef` returns `Picked`). Minimum threading: `primaryConstructor` + the `TEMPLATE`
   `concatPicked` list.
4. Second documented Invariant-1 exception in the class KDoc.

**Open sub-questions the spike must answer (from `STACK.md` "Tertiary / LOW confidence"):**
- Is a class `TYPEPARAM` a **legal `SHAREDtype` target** from a primary-constructor `DEFDEF` type clause, on
  scalac 3.3.8 **and** 3.8.4? (Creator-application / SIP-46 constraint solving differs across the LTS line.)
- Does `SHAREDtype` point at the `TYPEPARAM` **tag byte**, or at its length prefix, or elsewhere? Measure,
  don't assume — `TastyFormat.scala`'s grammar comment says `ASTRef = Nat` = "Byte position in AST payload".
- The `Pair[A, B]` fixture: does a two-parameter class need per-parameter labels/patches (yes — one `Patch`
  per class type param), and does inference then work for partial application?
- **The cheap bonus:** does a Kettle-emitted generic **data** class already infer through its companion
  `apply`/`unapply` (`CaseClassSynthesis.companionMembers`), or does that `apply` share the fresh-symbol
  defect? A one-line Scala consumer test (`val b: Box[Circle] = Box(Circle(1.0))` against a Kotlin
  `data class Box<out T>(val value: T)`) answers it.

### Ground-truth technique (deliverable 1)

New test, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt` (or similar),
copying `ArrowShapeGroundTruthTest`'s exact idiom:

```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt lines ~169-179
private fun compile(fileName: String, source: String, tastyRelPath: String): Compiled {
    val out = Files.createTempDirectory("kettle-row27-shape")
    val result = ScalaOracle.compile(mapOf(fileName to source), out)
    check(result.success) { "reference compile failed:\n" + result.output }
    val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
    return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
}
// then: AstDecoder.decode(asts, names), walk to the primary-ctor DEFDEF, inspect its TYPEPARAM-clause child,
// assert its tag == TastyFormat.SHAREDtype(), and record the nat (the byte address) + the class-level
// TYPEPARAM node's own offset for the diff.
```

Fixtures: native Scala `class Box[T](x: T)` and `class Pair[A, B](a: A, b: B)`. Run the whole file under
`-PscalaTestVersion=3.3.8` and again under `-PscalaTestVersion=3.8.4`; the verdict doc records whether the
`SHAREDtype` structure is byte-structurally identical across legs. This test is **measurement-only, carries no
requirement ID**, and can stay in the tree after the phase (it documents the target for Phase 16) — or be
deleted with the throwaway branch; the planner decides (CONTEXT gives discretion on where artifacts live).

### Regression run (deliverable 3) + verdict doc (deliverable 4)

Against the throwaway branch, on **each** leg, sequentially (concurrent-build hazard):

```
./gradlew build --continue -PscalaTestVersion=3.3.8
./gradlew build --continue -PscalaTestVersion=3.8.4
```

Plus both showcases rebuilt (not typechecked) — see § "Regression-Guard Commands". Record every newly-red test.
The verdict doc (suggested: `.planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md`)
must contain: the go/no-go recommendation; the measured `SHAREDtype` shape on both legs; the exact list of
`pickleClass`/`primaryConstructor`/threading changes the prototype made; the full regression list with each
failure's root cause; an estimate of which existing golden-byte / `*GroundTruthTest` / acceptance tests Phase 16
must update; and the answer to the generic-data-class `apply` sub-question. Concrete enough that Phase 16's
planner scopes GENINFER-02 from it **alone**.

## Plan Decomposition (respecting the bookkeeping discipline)

Recommended (granularity = `standard`):

| Plan | Carries requirement IDs? | Content |
|------|:---:|---------|
| **11-01 Test hardening** | **NO** | Add `runtimeBacking.skipped.isEmpty()` to all 8 tests missing it. Broaden `OperatorOverloadAcceptanceTest` (FIDELITY-02: `minus`/`times`/`not`/`unaryPlus` + `set`→`update`). Add `Int?`→`java.lang.Integer` box assertion to `NullableTypeAcceptanceTest` (FIDELITY-03). Add a `var`-delegated read/write case to `DelegatedPropertyAcceptanceTest` (FIDELITY-04). TDD: assertions first. Split into 11-01a (the 5 near-solid, 1-line) + 11-01b (the 3 coverage gaps) only if 11-01b grows. |
| **11-02 Row 27 spike** | **NO** (not even GENINFER-01) | Ground-truth test (both legs), throwaway-branch prototype, `TastyQueryReadBackTest` + flipped `GenericConstructorInferenceAcceptanceTest` validation, full both-legs regression run + both showcases, verdict doc. Nothing merges to `Scala3TreePickler.kt`. |
| **11-03 Closing** | **YES** — FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, GENINFER-01 | Re-run the hardened suite on **both** legs (`./gradlew build --continue -PscalaTestVersion=3.3.8` then `3.8.4`), rebuild both showcases on both legs, confirm all green. Then: tick the 11 IDs in `REQUIREMENTS.md`, flip the traceability-table rows to Validated, update `FEATURE-PARITY.md`'s dated footer with the row-27 verdict and the formalization. **Diff `REQUIREMENTS.md`** against the plans that actually implemented each requirement's full literal text. |

Sequential execution within the phase (concurrent-Gradle-build hazard, documented 08-05 / 08-10).

## Regression-Guard Commands

### Both matrix legs (sequential — never concurrent)

```
./gradlew build --continue -PscalaTestVersion=3.3.8
./gradlew build --continue -PscalaTestVersion=3.8.4
```

Targeted re-run of just the formalization tests on a leg:

```
./gradlew :kettle-compiler-plugin:test -PscalaTestVersion=3.8.4 \
  --tests 'dev.kettle.plugin.NamedArgumentAcceptanceTest' \
  --tests 'dev.kettle.plugin.OperatorOverloadAcceptanceTest' \
  --tests 'dev.kettle.plugin.NullableTypeAcceptanceTest' \
  --tests 'dev.kettle.plugin.DelegatedPropertyAcceptanceTest' \
  --tests 'dev.kettle.plugin.CompanionFactoryAcceptanceTest' \
  --tests 'dev.kettle.plugin.InternalVisibilityAcceptanceTest' \
  --tests 'dev.kettle.plugin.MutablePropertyAcceptanceTest' \
  --tests 'dev.kettle.plugin.FunctionLiteralWithReceiverAcceptanceTest' \
  --tests 'dev.kettle.plugin.CallableReferenceAcceptanceTest' \
  --tests 'dev.kettle.plugin.FunInterfaceAcceptanceTest'
```

### Both showcases rebuilt (not typechecked)

```
examples/feature-showcase/run.sh      # publishes Kettle, builds kotlin-lib with real kotlinc + real plugin, runs Main.scala
examples/arrow-showcase/run.sh
```

Both `scala-consumer/Main.scala` files pin `//> using scala 3.3.8`. To exercise the 3.8.4 leg, re-run the
consumer step with an override: `scala-cli run scala-consumer/Main.scala --scala 3.8.4` (the kotlin-lib side is
Scala-version-independent — it is Kotlin producing TASTY — so only the consumer run needs the second leg).
Requires `scala-cli` on PATH.

### Tripwire tests (must stay green both legs) — for the spike's regression run

| Test | Why at risk from a pickler-symbol change |
|------|------------------------------------------|
| `kettle-tasty-emitter` `Scala3TreePicklerTest` (`GOLDEN_BOX_ASTS`, 86 bytes) + `ClassPicklerTest` | Byte-for-byte golden guard; the prototype perturbs it (expected, recorded in the verdict) |
| `MirrorAcceptanceTest` (generic data class + nested sealed) | Row 27 changes symbol identity → `Mirror.Product`/`Mirror.Sum` synthesis |
| `NestedSealedHierarchyAcceptanceTest`, `NestedSubtypeAcceptanceTest`, `MultiFileSealedHierarchyAcceptanceTest`, `NestedSealedExhaustivenessAcceptanceTest` | Generic sealed roots / `@Child` resolution |
| `TastyQueryReadBackTest` | Unit-level unpickle of an unchanged generic class must be identical after the prototype |
| `NestedClassShapeAcceptanceTest` + `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS` | `TEMPLATE` child-order / `TYPEPARAM` placement is exactly what the prototype touches |
| `AppliedGenericShapeAcceptanceTest`, `GenericSignatureAcceptanceTest`, `GenericConstructorInferenceAcceptanceTest` | Direct generic-class blast radius |
| `CaseClassGroundTruthTest`, `SealedGroundTruthTest`, `EnumGroundTruthTest`, `Scala3ShapeGroundTruthTest` | Any pickler-node shape change |
| Full downstream gate: all 5 modules, both legs independently | Cross-version unpickle stability (`SHAREDtype` address encoding is version-fragile) |

## Architecture Patterns

### Pattern 1: Verification-first probe (the whole formalization philosophy)

**What:** every 2026-08-29 test's KDoc calls itself a "verification-first probe (the MIRROR-01 precedent)" —
the hypothesis is "this already works with zero/near-zero Kettle code", the test's job is to *prove or
disprove* it by executing the real pipeline. Several probes found real bugs (`PlainAccessorRuntimeBacking`
field-name assumption, `NameTransformer` encoding, `MODULE$` stub, `facadeForwarders` noise).
**When to use:** all of Phase 11's hardening — you are not adding behavior, you are tightening the proof.
**Example:** the `run(...)` helper idiom, identical across all ten files:

```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryAcceptanceTest.kt lines ~52-84
private fun run(tmp: Path, name: String, @Language("Scala") source: String): Any? {
    val out = fixture(tmp)
    assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
    assertTrue(
        out.attribution.runtimeBacking.skipped.isEmpty(),          // <-- the assertion 8 of 10 files are missing
        "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
    )
    val consumerOut = Files.createDirectories(tmp.resolve(name))
    val compiled = ScalaOracle.compile(mapOf("$name.scala" to source), consumerOut,
        extraClasspath = listOf(out.classesDir, kotlinStdlibJar), options = listOf("-Werror"))
    assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
    return ScalaOracle.invokeObjectMethod(                          // <-- the "execute" half — always assert its value
        listOf(consumerOut, out.classesDir, kotlinStdlibJar), "kettle.consumer.factory.$name", "run")
}
```

### Pattern 2: TASTY ground-truth measurement (the spike's deliverable 1)

**What:** `ScalaOracle.compile` a *native Scala* fixture → `TastyDump.parse` → `AstDecoder.decode` → assert on
the flattened tag list / specific node. Never trust training data or research docs for a byte shape.
**When to use:** the Row 27 `SHAREDtype` cross-scope dump.
**Example:** `ArrowShapeGroundTruthTest` (full file read; `compile`/`flatTags`/`defDefNamed` helpers are
directly copyable).

### Anti-Patterns to Avoid

- **Asserting `.compile(...).success` alone** — the pattern behind every past emergency (`MODULE$`,
  FIDELITY-09/10/11, reified + value-class runtime traps). Every requirement tick needs `invokeObjectMethod`
  asserting a concrete value.
- **Asserting only `kettleWarnings`** — the `facadeForwarders` bug lived in the `runtimeBacking.skipped` gap
  for months. Assert both channels.
- **"3.8.4 is green, 3.3.8 will be too"** — inference and unpickle behavior genuinely differ across the LTS
  line. Run both, independently.
- **Merging any `Scala3TreePickler.kt` / `Scala3TypeMapping.kt` change** — the spike is a throwaway branch.
  CONTEXT is explicit.
- **The spike plan (or an intermediate plan) ticking a requirement ID** — a tracked past bug
  (`project_kettle_requirements_bug.md`: executor marked EMIT-01/03 complete after plan 02-01 though they
  depended on 02-04/02-05). Only 11-03 ticks anything.
- **Running two Gradle builds concurrently against this checkout** — documented corruption hazard (08-05, 08-10).

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|-------------|-----|
| Decode a `.tasty` file for the spike | A bespoke reader | `TastyDump.parse` + `AstDecoder.decode` | Already grammar-driven off `TastyFormat` boundary constants; already handles `SHAREDtype`-as-address |
| Cross-scope address patching in the prototype | New offset bookkeeping | Extend the existing `Picked`/`Patch`/`concatPicked`/`resolvePatches` machinery | It already bubbles labels/patches to the single `pickle()` resolution point; `putNat` gives byte-identical encoding to dotc |
| Run Scala against emitted TASTY | Shell out to `scalac` | `ScalaOracle.compile` / `.invokeObjectMethod` | Isolated classloader so the `-PscalaTestVersion=3.3.8` leg really exercises the LTS floor (tasty-query drags 3.8.x onto the classpath otherwise) |
| Semantic unpickle validation of the prototype | Assert on raw bytes only | `TastyQueryReadBackTest` (tasty-query 1.8.0) | Symbol/flag/companion-linkage checks bytes can't express |

**Key insight:** this phase's entire toolset already exists and is battle-tested across 10 phases. Phase 11
writes *test code and a markdown verdict*, nothing else.

## Common Pitfalls

### Pitfall 1: Adding `runtimeBacking.skipped` assertion turns a test red for a real reason
**What goes wrong:** the assertion fails on `OperatorOverloadAcceptanceTest` or `NamedArgumentAcceptanceTest`
because a residual spurious skip survived the 2026-08-29 `facadeForwarders` fix.
**How to avoid:** write the assertion first (TDD), run it, triage. If red, it is a real (small) production bug
in `RuntimeBackingSpec` — fix it in plan 11-01, it is still "no new behavior".
**Warning signs:** the skip message mentions a synthetic `apply`/`$default` entry or `facadeForwarders`.

### Pitfall 2: The spike prototype corrupts the whole `ASTs` section, not just the constructor
**What goes wrong:** wrong `SHAREDtype` address arithmetic shifts every `TastyReader.base`-relative offset →
every class in the unit unpickles garbage, or one leg unpickles and the other throws.
**How to avoid:** label the class `TYPEPARAM` at **local offset 0** of its own `Picked` and let `concatPicked`'s
uniform shifting do the rest (exactly how `defDef` does it, line ~512). Resolve only at `pickle()` top level.
Validate with `TastyQueryReadBackTest` on an *unchanged* generic class — its tree must be identical.
**Warning signs:** `MirrorAcceptanceTest` or a nested-sealed test goes red; 3.3.8 and 3.8.4 disagree.

### Pitfall 3: FIDELITY-04's `var` half silently uncovered
**What goes wrong:** closing plan ticks FIDELITY-04 on the strength of `DelegatedPropertyAcceptanceTest`, which
only tests `val` — the requirement text says "both `val` and `var`".
**How to avoid:** the `var`-delegated write path *is* proven (`MutablePropertyAcceptanceTest.DelegatedMutable`).
Either consolidate into `DelegatedPropertyAcceptanceTest` or have 11-03 explicitly record the two-file split
when diffing `REQUIREMENTS.md`.

### Pitfall 4: Showcases only ever run on 3.3.8
**What goes wrong:** `run.sh` uses the `//> using scala 3.3.8` directive; the 3.8.4 leg of the showcase
rebuild is skipped.
**How to avoid:** re-run the consumer step with `scala-cli run scala-consumer/Main.scala --scala 3.8.4`.

### Pitfall 5: Ticking GENINFER-01 in the spike plan
**What goes wrong:** the measurement plan lists GENINFER-01 in its frontmatter; the executor marks it complete
before the closing plan runs the both-legs re-verification.
**How to avoid:** GENINFER-01 is ticked **only** by 11-03, and only after the verdict doc exists and the
hardened suite is green both legs. The spike plan carries zero IDs.

## Code Examples

### Asserting the FIDELITY-03 boxed primitive (new coverage)

```scala
// Kotlin fixture already has: fun findEven(x: Int): Int? = if (x % 2 == 0) x else null
// Scala consumer that proves the box (not just the value):
package kettle.consumer.nullable
import kettle.sample.findEven
object BoxedReturnConsumer:
  def run: String =
    val v: Any = findEven(4)          // Int? -> java.lang.Integer at the JVM boundary
    v.getClass.getName               // assert == "java.lang.Integer"
```

### Ground-truth assertion shape for the spike (adapt `ArrowShapeGroundTruthTest`)

```kotlin
// Source pattern: kettle-tasty-emitter/.../ArrowShapeGroundTruthTest.kt
val c = compile("Box.scala", "package k\nclass Box[T](val x: T)", "k/Box.tasty")
val ctor = defDefNamed(c.tree, "<init>")
val ctorTypeParamClause = ctor.children.first { it.tag == TastyFormat.TYPEPARAM() || it.tag == TastyFormat.SHAREDtype() }
assertEquals(TastyFormat.SHAREDtype(), ctorTypeParamClause.tag,
    "real scalac shares the class TYPEPARAM by address into the primary-ctor DEFDEF:\n" +
    AstDecoder.render(c.asts, c.names))
// record ctorTypeParamClause's nat (byte address) and the class-level TYPEPARAM node's offset for the verdict doc
```

## State of the Art

| Old approach | Current approach | When changed | Impact on Phase 11 |
|--------------|------------------|--------------|--------------------|
| Acceptance test asserts `.compile().success` | rung-3 `invokeObjectMethod` + concrete value, both legs | v1.0 Phase 8 onward; reconfirmed every 2026-08-29 commit | The 10 tests already do this; Phase 11 adds the third signal (`runtimeBacking.skipped`) |
| Requirement ticked by any contributing plan | Ticked only by the phase's designated closing plan | v1.0 (bug `6c91891`); project memory | Drives the 3-plan decomposition |
| `FEATURE-PARITY.md` as the sole tracker for post-v1.0 work | Tracked v1.1 requirement IDs in `REQUIREMENTS.md` | This phase | The entire "formalization" deliverable |

**Deprecated/outdated:** nothing to remove. Every 2026-08-29 fix stands; Phase 11 only formalizes and hardens.

## Validation Architecture

> `workflow.nyquist_validation` is `true` in `.planning/config.json` — section included.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), Kotlin, via Gradle |
| Config file | per-module `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); matrix leg via `-PscalaTestVersion` |
| Quick run command | `./gradlew :kettle-compiler-plugin:test -PscalaTestVersion=3.8.4 --tests 'dev.kettle.plugin.<Name>AcceptanceTest'` |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=3.3.8` **and** `./gradlew build --continue -PscalaTestVersion=3.8.4` (sequential) + `examples/feature-showcase/run.sh` + `examples/arrow-showcase/run.sh` (both legs for the consumer step) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test type | Automated command | File exists? |
|--------|----------|-----------|-------------------|--------------|
| FIDELITY-01a | Named-arg call resolves against TASTY param names, executes | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.NamedArgumentAcceptanceTest' -PscalaTestVersion=3.8.4` | ✅ (add `skipped` assertion) |
| FIDELITY-02 | `operator fun` symbolic alias executes; plain name unchanged; non-operator gets no alias | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.OperatorOverloadAcceptanceTest'` | ✅ (add `skipped` + `minus`/`times`/`not`/`unaryPlus`/`set` cases) |
| FIDELITY-03 | `String?`→plain; `Int?`→`java.lang.Integer`; non-null rejected at runtime | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.NullableTypeAcceptanceTest'` | ✅ (add `skipped` + boxed-type assertion) |
| FIDELITY-04 | `val` and `var` delegated props readable/writable via real accessors | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.DelegatedPropertyAcceptanceTest'` (+ `MutablePropertyAcceptanceTest` for `var`) | ✅ (add `skipped` + `var`-delegated case) |
| FIDELITY-05 | Companion `operator fun invoke` factory + plain class companion callable, executes | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.CompanionFactoryAcceptanceTest'` | ✅ SOLID |
| FIDELITY-06 | `internal` member absent from TASTY (consumer fails to compile); public member executes | acceptance (rung-3 + negative) | `... --tests 'dev.kettle.plugin.InternalVisibilityAcceptanceTest'` | ✅ (add `skipped` assertion) |
| FIDELITY-14 | Class-body `var` (incl. delegated) assignable from Scala, write mutates the instance | acceptance (rung-3) + ground truth | `... --tests 'dev.kettle.plugin.MutablePropertyAcceptanceTest'` + `:kettle-tasty-emitter:test --tests '...MutablePropertyGroundTruthTest'` | ✅ SOLID |
| FUTURE-07 | `T.() -> R` callable with ordinary Scala lambda, receiver leading, executes | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.FunctionLiteralWithReceiverAcceptanceTest'` | ✅ (add `skipped` assertion) |
| FUTURE-10 | Function-typed value (incl. reference-built) consumable as Scala function, executes | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.CallableReferenceAcceptanceTest'` | ✅ (add `skipped` assertion) |
| FUTURE-11 | `fun interface` accepts a Scala lambda (SAM) and an explicit anon class, executes | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.FunInterfaceAcceptanceTest'` | ✅ (add `skipped` assertion) |
| GENINFER-01 | `SHAREDtype` cross-scope shape measured both legs; prototype validated; regression list; verdict doc | ground truth + spike (measurement-only) | `./gradlew :kettle-tasty-emitter:test --tests '...Row27GroundTruthTest' -PscalaTestVersion=3.3.8` (and `3.8.4`); throwaway-branch full-suite run; verdict `.md` | ❌ Wave 0 — new ground-truth test; verdict doc |

### Sampling Rate
- **Per task commit:** the single hardened/affected test on the fast leg —
  `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<Name>' -PscalaTestVersion=3.8.4`
- **Per plan merge:** `./gradlew build --continue -PscalaTestVersion=3.8.4` (fast leg full gate)
- **Phase gate (11-03, before `/gsd:verify-work`):** `./gradlew build --continue` on **3.3.8** *and* **3.8.4**,
  green, plus both showcases rebuilt on both consumer legs.

### Wave 0 Gaps
- [ ] `Row27GroundTruthTest.kt` (`kettle-tasty-emitter/src/test/...`) — measures the `SHAREDtype` cross-scope
  shape for `Box[T]` and `Pair[A, B]` on both legs. Covers GENINFER-01 deliverable 1. No requirement ID.
- [ ] Row 27 verdict document (`.md` under the phase dir) — covers GENINFER-01 deliverable 4.
- [ ] `runtimeBacking.skipped.isEmpty()` assertion added to 8 acceptance tests (FIDELITY-01a/02/03/04/06,
  FUTURE-07/10/11) — closes the systematic signal gap.
- [ ] FIDELITY-02 operator coverage: `minus`/`times`/`not`/`unaryPlus` + `set`→`update` cases.
- [ ] FIDELITY-03 boxed-primitive type assertion.
- [ ] FIDELITY-04 self-contained `var`-delegated read/write case.
- [ ] No new framework install — JUnit 5 + Gradle + `ScalaOracle` + `TastyDump`/`AstDecoder` all present.

## Open Questions

1. **Does adding `runtimeBacking.skipped.isEmpty()` pass on all 8 tests as-is?**
   - Known: the `facadeForwarders` spurious-skip bug was fixed 2026-08-29 and the fix was covered by
     `DefaultArgumentAcceptanceTest` / `CompanionFactoryAcceptanceTest`.
   - Unclear: whether the operator-alias and named-arg fixtures (untouched by that fix's test coverage) have a
     residual skip.
   - Recommendation: TDD — assertion first, triage red. Any fix is still "no new behavior" and belongs in 11-01.

2. **Is a class `TYPEPARAM` a legal `SHAREDtype` target from a primary-ctor `DEFDEF` clause on BOTH legs?**
   - Known: `SHAREDtype` (tag 61) takes one `Nat` = byte offset into `ASTs`; the 08-06 machinery can produce
     the address.
   - Unclear: whether scalac 3.3.8's constraint solver accepts it for inference the same way 3.8.4 does
     (SIP-46 creator-application behavior differs across the LTS line).
   - Recommendation: this is precisely what the spike measures; a per-leg answer is a required verdict-doc line.

3. **Does a Kettle-emitted generic *data* class already infer through its companion `apply`?**
   - Known: `CaseClassSynthesis.companionMembers` synthesizes `apply`/`unapply`; MIRROR-01 proved `Mirror`
     works for a generic data class with zero Kettle code.
   - Unclear: whether that `apply` shares `constructorLevelTypeParam`'s fresh-symbol defect.
   - Recommendation: one Scala consumer test in the spike (`val b: Box[Circle] = Box(Circle(1.0))` vs a Kotlin
     `data class`); cheap, and CONTEXT explicitly asks for it "if cheap".

4. **Where do the spike's throwaway artifacts live long-term?**
   - CONTEXT gives discretion. Recommendation: keep `Row27GroundTruthTest.kt` in the tree (it documents Phase
     16's target and costs nothing); keep the verdict `.md` in the phase dir; discard the prototype branch.

## Sources

### Primary (HIGH confidence)
- Shipped test files, read in full (2026-08-30): `NamedArgumentAcceptanceTest.kt`, `OperatorOverloadAcceptanceTest.kt`,
  `NullableTypeAcceptanceTest.kt`, `DelegatedPropertyAcceptanceTest.kt`, `CompanionFactoryAcceptanceTest.kt`,
  `InternalVisibilityAcceptanceTest.kt`, `MutablePropertyAcceptanceTest.kt`, `FunctionLiteralWithReceiverAcceptanceTest.kt`,
  `CallableReferenceAcceptanceTest.kt`, `FunInterfaceAcceptanceTest.kt`, `GenericConstructorInferenceAcceptanceTest.kt`
  (all `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/`).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — class KDoc (Invariant 1),
  `pickle()` (~96), `pickleClass()` (~116), `primaryConstructor()` (~298), `defDef()` (~405),
  `classLevelTypeParam()` (~805), `constructorLevelTypeParam()` (~836), `selfAwareConstructorLevelTypeParam()` (~863),
  `concatPicked()`/`lengthFramedPicked()`/`resolvePatches()`/`selfReference()` (~1042-1173).
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt` — the copyable ground-truth
  measurement idiom + `NESTED_CLASS_TYPEDEF_TAGS`.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/{TastyDump,AstDecoder}.kt` — `SHAREDtype`-as-address
  caveat.
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt`; `.../TastyQueryReadBackTest.kt`;
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` (`.kettleWarnings`,
  `.attribution.runtimeBacking.skipped`).
- `.planning/phases/11-.../11-CONTEXT.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`, `.planning/FEATURE-PARITY.md`
  (rows 8/22/23/26/27 + full 2026-08-29 footer), `.planning/config.json`.
- `.planning/research/{SUMMARY,PITFALLS,STACK,ARCHITECTURE}.md`.
- `.github/workflows/ci.yml`, `gradle.properties`, `examples/*/run.sh`, `examples/*/scala-consumer/Main.scala`.
- Project memory: `feedback_tdd_approach.md`, `project_kettle_requirements_bug.md`.

### Secondary (MEDIUM confidence)
- `STACK.md` §3 / `ARCHITECTURE.md` §3 — the specific `pickleClass`/`primaryConstructor` `Picked`-threading list
  for the prototype (derived from source reads, not yet executed).

### Tertiary (LOW confidence — the spike resolves these)
- Whether scalac 3.3.8 **and** 3.8.4 both accept a `SHAREDtype` in primary-ctor `TYPEPARAM` position and then
  infer correctly.
- The exact byte target of the `SHAREDtype` nat (tag byte vs. length prefix).
- Whether the generic-data-class companion `apply` shares the defect.

## Metadata

**Confidence breakdown:**
- Formalization test classification: HIGH — all 10 files read in full; the missing-assertion pattern is unambiguous.
- Row 27 spike blueprint: HIGH on *what to do* (root cause + machinery are documented and read from source); the
  *outcome* is deliberately unknown (that is the spike).
- Regression-guard commands: HIGH — CI, `run.sh`, and `gradle.properties` read directly.
- Plan decomposition / bookkeeping: HIGH — driven by an explicit CONTEXT decision and a tracked past bug.

**Research date:** 2026-08-30
**Valid until:** ~2026-09-30 for the test-harness facts (stable); the spike's LOW-confidence items should be
resolved within this phase, not deferred.
