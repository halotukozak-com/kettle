# Phase 37 Gate Evidence — Lens & F-Bound Erasure Fixes

**Measured:** 2026-09-13 · **Requirements:** LENS-01, FBOUND-01
**Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), kotlinc 2.0.21, Scala 3 matrix: default leg
(nominal "3.8.4" filename label, actual resolved `kettleScalaLatestVersion` 3.9.0) + LTS floor 3.3.8
**Execution discipline:** every Gradle invocation run strictly sequentially, never concurrently against this
checkout

This is Phase 37's designated closing-plan gate (37-07), backing all five of ROADMAP.md "### Phase 37"'s
success criteria and the two — and only two — requirement ticks of this phase, **LENS-01** and
**FBOUND-01**. Every quoted line below comes from a committed file under
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/`, never a SUMMARY's paraphrase.

**Ground-truth before implementation.** `37-RESEARCH.md` recorded the real `kotlinc`+`javap` target
descriptor for a self-referencing F-bound (`fun <T : Comparable<T>> maxOf` →
`(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`) before any code changed; plan
37-05 Task 1 independently RE-MEASURED that same ground truth this session (`evidence/
37-05-kotlinc-javap-erasure.txt`), confirming it verbatim rather than trusting the prior research alone.
Plan 37-01 Task 1 recorded the RED throw (`evidence/37-01-red-before-fix-scala-3.8.4.txt`) BEFORE Task 2's
pickler fix. Plan 37-06 Task 1 pinned the multi-bound-vs-single-bound narrowing boundary
(`FBoundedMethodTypeParamNarrowingTest`, RED on the single-bound case) BEFORE Task 2 narrowed the mapper's
own refuse guard.

---

## SC1 — the enclosing-class-type-parameter-bound construct is ACTUALLY SUPPORTED end-to-end

## Verdict: PASS

**ROADMAP criterion (verbatim):** "[CORRECTED 2026-09-12, Phase 36 finding] Deriving real
`org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}` no longer throws `IllegalArgumentException` at
Kettle's own emission time WAS this criterion's original wording — Phase 36 discovered v1.4 Phase 31
already added a `kettle-mapper` refuse that intercepts this construct before it reaches emission, so it no
longer throws today (trivially true, not the real gap). The corrected criterion: the enclosing-class-
type-parameter-bound construct is ACTUALLY SUPPORTED end-to-end (real `owner` threaded into the pickler's
`defDef` type-param-bound writing, per 37-CONTEXT.md) — not merely non-throwing — and the now-obsolete
`ENCLOSING_CLASS_TYPE_PARAM_BOUND` mapper refuse is removed/narrowed accordingly."

**(a) The RED throw, from `evidence/37-01-red-before-fix-scala-3.8.4.txt`** — BEFORE the fix, the exact
enclosing-class-bound shape threw at emission:

```
EnclosingClassTypeParamBoundShapeAcceptanceTest > scalac resolves a method type parameter bounded by the enclosing class's own type parameter(Path) FAILED
    java.lang.IllegalArgumentException: type-parameter reference 'OUT' has no enclosing class to qualify it
        at dev.kettle.emitter.pickle.Scala3TreePickler.typeRef(Scala3TreePickler.kt:1146)
        at dev.kettle.emitter.pickle.Scala3TreePickler.selfAwareTypeRef(Scala3TreePickler.kt:1395)
        ...
        at dev.kettle.emitter.pickle.Scala3TreePickler.defDef(Scala3TreePickler.kt:616)
```

3 tests completed, 2 failed (the two positive enclosing-class-bound shapes); the third, class-level
anti-vacuity control was ALREADY green before any fix, confirming it is a live discriminator.

**(b) The GREEN golden-byte-movement audit, from `evidence/37-01-golden-movement-scala-3.8.4.txt`** — AFTER
`defDef` threads its real `owner` into `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`:

```
BUILD SUCCESSFUL
test classes: 55 (was 54) | tests: 441 (was 438) | failures: 0 | errors: 0 | skipped: 0
UNEXPECTED: 0
```

The only non-zero deltas (+1 class, +3 tests) are attributed by name to
`EnclosingClassTypeParamBoundShapeAcceptanceTest`'s own three cases; every pre-existing golden-array suite
(`Scala3TreePicklerTest`'s `GOLDEN_BOX_ASTS`/`GOLDEN_GENERIC_CTOR_ASTS`, every `*GroundTruthTest`) stayed
byte-identical.

**(c) The mapper refuse fully removed and the four flipped mapper tests, plus the real-http4k anti-vacuity
proof, from `evidence/37-03-http4k-lens-refusals-gone.txt`** — real, unmodified
`org.http4k:http4k-core:6.58.0.0` now derives with an EMPTY enclosing-class-bound refusal set AND all three
previously-refused types still emit real `.tasty`:

```
actualEnclosingBoundRefusals = emptySet<String>()   -- assertEquals(emptySet<String>(), actual, ...) PASSED

org/http4k/lens/LensExtractor.tasty  -- PRESENT
org/http4k/lens/LensInjector.tasty   -- PRESENT
org/http4k/lens/BiDiLens.tasty       -- PRESENT
```

`Http4kConsumerProofTest`: 6 tests, 0 skipped, 0 failures, 0 errors. `KotlinToScala3Mapper.kt`'s entire
`ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse block and its `enclosingClassTypeParamNames` threading mechanism
are fully removed (37-03-SUMMARY.md: zero surviving readers, confirmed by grep + compile-guided removal);
the `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND` enum entry itself is retained, unused, per this
project's own "keep a currently-unused registry entry documented" convention.

---

## SC2 — a Scala 3 consumer constructs and invokes http4k's typed `Lens` API, compiling and executing on a real JVM

## Verdict: PARTIAL

**ROADMAP criterion (verbatim):** "A Scala 3 consumer constructs and invokes http4k's typed `Lens` API
(`Query.string()`, `Path.of()`, `Body.auto()`), compiling and executing on a real JVM."

**Achieved rung: COMPILE (Rung C).** From `evidence/37-04-lens-rung3-scala-3.8.4.txt` and
`evidence/37-04-lens-rung3-scala-3.3.8.txt`: a real Scala 3 consumer against real, unmodified
`org.http4k:http4k-core:6.58.0.0` compiles `-Werror` clean, zero `enclosing class` diagnostics, through
THREE escalating rungs — A (bare `BiDiLens[Request,String]` reference), B (the literal LENS-01
`fun <R : OUT> inject(...)` acceptance surface), and **C (SC2's own literal `Query.string()`/`Path.of()`
DSL construction)**. The permanent regression test asserting Rung C is green on BOTH Scala 3 matrix legs:

```
3.9.0 default leg: 7/7 tests, 0 failures/errors
3.3.8 LTS floor:   7/7 tests, 0 failures/errors
```

**NOT achieved: EXECUTE (Rung D — real JVM execution).** Real JVM execution of that same Rung-C surface is
honestly BLOCKED by two gaps, root-caused down to the actual derived-jar bytecode (not just a surface
diagnostic), NEITHER of which is LENS-01 or FBOUND-01:

1. **An unnamed, newly-discovered gap (no existing v1.5 requirement ID).** From
   `evidence/37-04-lens-rung3-scala-3.8.4.txt`: the derived `org/http4k/lens/Query$.class` module-facade's
   real `super_class` is `java/lang/Object`, NOT `BiDiLensSpec` — a JVM `VerifyError`
   (`Type 'org/http4k/lens/Query$' ... is not assignable to 'org/http4k/lens/BiDiLensSpec'`) despite clean
   compile-time typechecking from the `.tasty` signature. **BLOCKED BY: UNKNOWN** (no requirement ID covers
   it today; handed to Phase 38/41 per `37-04-SUMMARY.md`'s own "Next Phase Readiness" note).
2. **COMPANION-02** (already-named, Phase 38's own scope). From the same evidence file: the derived
   `org/http4k/core/Request$.class` module facade's forwarded member set is `invoke`/`apply` only —
   `Request.create(...)` (the exact shape `REQUIREMENTS.md`'s own `Response.create(...)` example names) is
   never forwarded, confirmed against real `Request$Companion` bytecode via `javap`.

**Body.auto() (SC2's third named example) was not attempted at all** — per `37-04-SUMMARY.md`'s own
key-decisions, it belongs to a separate `http4k-format-*` artifact never resolved into this plan's
classpath; an artifact-availability fact, not a Kettle engine gap, recorded as such rather than invented or
substituted.

**Why this is a PARTIAL, not a PASS, and why that is correct per this plan's own design:** LENS-01 itself
is fully proven at every rung within its own literal scope — SC1's compile-time construct support, and
SC2's own named `Query.string()`/`Path.of()` DSL construction compiling cleanly. The remaining gap between
"compiles" and "compiles AND executes" is two OTHER, independently-diagnosed, already-scoped-elsewhere
defects (an unnamed `Query$` supertype-backing gap for Phase 38/41 to pick up, and COMPANION-02, Phase 38's
own named requirement) — not a LENS-01/FBOUND-01 shortfall. Recording this as PASS would misattribute
Phase 38's own unclosed scope to this phase's work; recording it as PARTIAL, with both blockers named, is
the honest verdict this plan's own `<honesty_requirement>` demands.

---

## SC3 — a bounded method type parameter is no longer erased to `Object` in the forwarder's descriptor

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A bounded method type parameter (`fun <T : Comparable<T>> maxOf(...)`)
is no longer erased to `Object` in the module-facade forwarder's descriptor."

**(a) kotlinc ground truth, from `evidence/37-05-kotlinc-javap-erasure.txt`** — the real, independently
re-measured (not merely cited) target:

```
$ kotlinc -version
info: kotlinc-jvm 2.0.21 (JRE 21.0.10)

public final <T extends java.lang.Comparable<? super T>> T maxOf(T, T);
    descriptor: (Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;

TARGET DESCRIPTOR: (Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;
This matches 37-RESEARCH.md's own prior claim verbatim -- no discrepancy to record.
```

Two controls in the same file confirm nothing else moved: an unbounded type parameter still erases to
`(Ljava/lang/Object;)Ljava/lang/Object;`, and an ordinary (non-self-referencing) bound still erases to
`(LNamed;)LNamed;`.

**(b) The javap-measured EMITTED forwarder descriptor, from `evidence/37-06-maxof-rung3-scala-3.8.4.txt`**
— Kettle's own real, derived module-facade forwarder now matches kotlinc's target EXACTLY:

```
the javap-measured real forwarder descriptor
(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;
```

matching kotlinc's own descriptor from (a) exactly — no longer `(Ljava/lang/Object;Ljava/lang/Object;)
Ljava/lang/Object;` (the pre-fix, erased-to-`Object` shape SC3 names).

**(c) The golden-byte-movement audit, from `evidence/37-05-golden-movement-scala-3.8.4.txt`** —
`typeParamBounds` threaded through `JvmDescriptors`/`JvmErasure`/`RuntimeBackingSpec`'s forwarder call site
with zero unattributed movement:

```
BUILD SUCCESSFUL
test classes: 55 (0 delta) | tests: 446 (was 441, +5) | failures: 0 | errors: 0 | skipped: 0
UNEXPECTED: 0
```

The `+5` delta is attributed by name to `JvmDescriptorsTest`'s five new RED-then-GREEN cases; every
runtime-backing and golden-array suite this change could plausibly disturb (`RuntimeBackingSpecTest`,
`ModuleFacadeRuntimeBackingTest`, `Scala3TreePicklerTest`'s golden ASTs, every `*GroundTruthTest`) stayed
green.

---

## SC4 — a consumer call to a bounded-method-type-parameter function succeeds at runtime

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A consumer call to a bounded-method-type-parameter function succeeds at
runtime instead of failing with a descriptor mismatch."

From `evidence/37-06-maxof-rung3-scala-3.8.4.txt` and `evidence/37-06-maxof-rung3-scala-3.3.8.txt` — a real
Scala 3 consumer EXECUTES `kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7)` on a real JVM, returning the
concrete value `7`, on BOTH matrix legs:

```
a single-bound f-bounded method type parameter compiles and executes from real Scala 3 (FBOUND-01) -- PASSED

  package kettle.consumer
  object Run3:
    def run: Int = kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7)

`compiled.success == true`; `ScalaOracle.invokeObjectMethod` executes `kettle.consumer.Run3.run` on a real
JVM and returns the concrete value `7`.
```

Both legs' `FBoundAcceptanceTest` JUnit-XML counts: `tests="4" skipped="0" failures="0" errors="0"`,
identical on 3.8.4 and 3.3.8 — the correct full-matrix signature (no version-conditional behavior in this
test set).

**Why `java.lang.Integer`, not the plan's illustrative `Int`:** a real, pre-existing, Kettle-unrelated
Scala 3 fact — `scala.Int` is never itself a subtype of `java.lang.Comparable[Int]`, only its boxed
`java.lang.Integer` form is — confirmed by a standalone `dotc` probe in the same evidence file (even
`java.util.Collections.max(List(1,2,3).asJava)` fails identically). Documented explicitly rather than
mistaken for an unresolved Kettle gap.

---

## SC5 — both regression fixtures and the real http4k-core re-derivation pass on both Scala 3 matrix legs

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Both regression fixtures and the real http4k-core re-derivation pass on
both Scala 3 matrix legs."

**(a) The full blanket gate, both legs, from `evidence/37-07-blanket-gate-scala-3.8.4.txt`** (default leg —
5 module-scoped commands PLUS the root `check` whole-build sweep across all nine subprojects) **and
`evidence/37-07-blanket-gate-scala-3.3.8.txt`** (LTS floor — the same 5 module-scoped commands):

```
Default leg:  255 classes / 1690 tests / 0 failures / 0 errors / 0 skipped -- FULLY GREEN across the whole build.
LTS leg:      204 classes / 1396 tests / 0 failures / 0 errors / 3 pre-existing, version-gated skips
              (ExtensionAmbiguityAcceptanceTest, unchanged since Phase 30) across the same 5 commands.
```

Every command `BUILD SUCCESSFUL`, run strictly sequentially, never concurrently against this checkout.

**(b) Phase 36's own re-pointed regression fixture stays green, from `evidence/37-02-robustness-green.txt`**
— `PerUnitEmissionRobustnessTest`, re-pointed by this phase's own 37-02 onto `LensInjector`'s CLASS type
parameter `IN` (`primaryConstructor`'s deliberate `owner = null` path, which 37-01's own fix leaves
untouched):

```
<testsuite name="dev.kettle.consumer.PerUnitEmissionRobustnessTest" tests="4" skipped="0" failures="0" errors="0" ...>
```

ALL FOUR tests GREEN — ROBUST-01's regression coverage survives LENS-01's own fix, by design (37-02's
whole reason to exist).

**(c) The real http4k-core re-derivation, both legs, from `evidence/37-04-lens-rung3-scala-3.8.4.txt`/
`-3.3.8.txt` and `evidence/37-06-maxof-rung3-scala-3.8.4.txt`/`-3.3.8.txt`** — both already cited in full
under SC2/SC4 above: the real, unmodified `org.http4k:http4k-core:6.58.0.0`-backed Rung-C consumer test
(7/7, both legs) and the real `MaxOf` rung-3 compile+execute proof (4/4, both legs) are each independently
green on 3.9.0-default AND 3.3.8-LTS.

---

## Frozen Boundary

From `evidence/37-07-frozen-boundary.txt` (anchor `c404567778c4433eaa5084f90fba9aa5d5aedbc8`, Phase 37's
own planning commit):

```
git diff --name-only c404567778c4433eaa5084f90fba9aa5d5aedbc8..HEAD -- '*/src/main/*'

kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
```

**SIX `src/main` files, not the five this plan's own `<interfaces>` block enumerated.** The five
frozen-boundary-expected files (`Scala3TreePickler.kt`, `JvmDescriptors.kt`, `RuntimeBackingSpec.kt`,
`KotlinToScala3Mapper.kt`, `JvmErasure.kt`) are ALL present. The sixth, `Scala3TypeMapping.kt`, is plan
37-06's own PLAN-AUTHORIZED prerequisite fix — a single `BUILTINS` row
(`kotlin.Comparable -> java.lang.Comparable`), landed in its own separate commit `bd60b5f`, explicitly
flagged in advance by `37-05-SUMMARY.md` ("FOUND, NOT FIXED (flagged for plan 37-06)") and closed by
`37-06-SUMMARY.md` — without it FBOUND-01's own end-to-end rung-3 proof could not have passed even after
37-05's `descriptorOf` fix landed. Named here rather than silently folded into "the five" or omitted.

Eight test-only files changed outside `kettle-mapper`/`kettle-tasty-emitter`'s own `src/main`, each
attributed to its own originating plan (`PerUnitEmissionRobustnessTest.kt` → 37-02;
`Http4kConsumerProofTest.kt` → 37-03 + 37-04; `FBoundAcceptanceTest.kt` → 37-06;
`EnclosingClassTypeParamBoundRefusalTest.kt` → 37-03; `FBoundedMethodTypeParamNarrowingTest.kt` (new) →
37-06; `Scala3TypeMappingTest.kt` → 37-06; `EnclosingClassTypeParamBoundShapeAcceptanceTest.kt` (new) →
37-01; `JvmDescriptorsTest.kt` → 37-05) — full detail in `evidence/37-07-frozen-boundary.txt`. Zero files
touched in any other Kettle engine module (`kettle-model`, `kettle-metadata-frontend`,
`kettle-consumer-support`, `kettle-gradle-plugin`, `kettle-sbt-plugin`, `kettle-mill-plugin`).

---

## Scope Held

What this phase DELIBERATELY did NOT do, per its own frozen-boundary and requirement-scope discipline:

- **The multi-bound `erasedGlb` divergence stays refused**, unresolved (a v2 item, per `15-02-SUMMARY.md`
  "Problem A" — Scala's lexicographic `TypeErasure.erasedGlb` tie-break vs. Kotlin's first-bound erasure).
  37-06's own `FBoundedMethodTypeParamNarrowingTest` pins this as a permanent, dedicated negative case: a
  multi-bound self-referencing method type parameter (`where T : Comparable<T>, T : Serializable`) is still
  refused by `FBOUNDED_METHOD_TYPE_PARAMETER`, narrowed (`remainingBounds.size > 1`), never deleted.
- **`descriptorOf`'s bounds map was NOT widened** to constructor descriptors or `JvmErasure.overloadKey`
  (the DEFARG-02 collision guard). 37-05's own `typeParamBounds` parameter threads into exactly ONE call
  site — `RuntimeBackingSpec`'s module-facade method-forwarder — per `37-RESEARCH.md`'s own
  "Anti-Patterns to Avoid" (do not widen speculatively); the three ctor-descriptor call sites and
  `overloadKey` deliberately keep the empty-map default (confirmed: `grep -c typeParamBounds
  RuntimeBackingSpec.kt == 2`).
- **`primaryConstructor` deliberately keeps `owner = null`.** 37-01's own fix threads the real enclosing
  owner ONLY into `defDef`'s type-param-bound chain — a class is not its own enclosing class, and
  `ctorTypeParamLabels` already resolves a class's own-type-parameter self-references before `typeRef`'s
  owner branch is reached. This asymmetry is deliberate and LOAD-BEARING: 37-02's own re-point of
  `PerUnitEmissionRobustnessTest`'s regression trigger onto `LensInjector`'s CLASS type parameter `IN`
  depends on this path still throwing. A future phase that also threads a real owner through
  `primaryConstructor` will correctly make this fixture's `skipped` assertions fail loudly again — the
  refreshed STALENESS MARKER in `PerUnitEmissionRobustnessTest.kt`'s own class KDoc says so explicitly.
- **The `ENCLOSING_CLASS_TYPE_PARAM_BOUND` `UnsupportedConstruct` enum entry is retained-but-unused** —
  fully removed from `KotlinToScala3Mapper.kt`'s own refusal logic (37-03), the entry itself is kept per
  this project's own "keep a currently-unused registry entry documented" convention rather than deleted.
  `FBOUNDED_METHOD_TYPE_PARAMETER`, by contrast, is NOT unused: it remains actively live, narrowed
  (`remainingBounds.size > 1`) rather than deleted, for the still-refused multi-bound case named above.
- **Rung-D real JVM execution of SC2's literal `Query`/`Path`/`Body` surface was measured but NOT forced to
  a pass or a hard failure** — see SC2's own PARTIAL verdict above; the two blocking gaps (the unnamed
  `Query$` supertype-backing defect, and COMPANION-02) are named and handed forward to Phase 38/41 rather
  than silently absorbed into this phase's own scope.
