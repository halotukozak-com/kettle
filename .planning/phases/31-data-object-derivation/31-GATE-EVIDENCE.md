# Phase 31 Gate Evidence — Data Object Derivation

**Measured:** 2026-09-10 · **Requirements:** DATAOBJ-01, DATAOBJ-02
**Matrix legs:** Scala 3.8.4 (default) and Scala 3.3.8 (LTS) — run **strictly sequentially**, never concurrently
**Tools:** Gradle 9.6.1, Java 21 (Homebrew), real `org.http4k:http4k-core:6.58.0.0` (Maven Central), real
`org.jetbrains.kotlin:kotlin-stdlib:2.4.0`, real `org.scala-lang:scala3-compiler_3` 3.8.4 and 3.3.8

This is Phase 31's designated closing-plan gate (31-06), backing all three of ROADMAP.md "### Phase 31"'s
success criteria and the two — and only two — requirement ticks of this phase, **DATAOBJ-01** and
**DATAOBJ-02**. Every quoted number and line below comes from a committed file under
`.planning/phases/31-data-object-derivation/evidence/` or a command output recorded there — never a
SUMMARY's paraphrase.

**Ground-truth before implementation.** 31-RESEARCH.md established the root cause (the two `require` guards
at `KotlinDecls.kt:404`/`:408`) BEFORE any fix was written, reproduced end-to-end against real, unmodified
`org.http4k:http4k-core:6.58.0.0`. 31-04's own dedicated ground-truth task (`31-NESTED-OBJECT-VERDICT.md`)
measured native dotc TASTY shape for a nested singleton BEFORE writing any `kettle-mapper`/
`kettle-tasty-emitter` code. This is the same "ground-truth plan before implementation" convention v1.1
Phase 11 / v1.2 Phase 19 / v1.3 Phase 26 / v1.4 Phase 30 followed. Waves 1–5 (31-01 through 31-05) built the
regression bar RED, then turned it GREEN in three successive, independently-measured steps (the `kettle-model`
fix, the nested-sealed-child object route, the enclosing-class-type-parameter refusal); this gate re-measures
on both legs and closes the phase.

---

## SC1 — a bare `data object` derives

## Verdict: PASS

**ROADMAP criterion (verbatim):** "`KotlinDecls.kt:404`'s `require` guard is fixed to account for `kind ==
KDeclKind.OBJECT`, confirmed by a real bare `data object` fixture deriving successfully — real scalac
compile + real JVM execution of a singleton reference (not just a passing unit assertion)."

**The fix (`31-03-model-fix-scala-3.8.4.txt`, quoted from `31-03-SUMMARY.md`'s own committed diff):**

```diff
-        require(!isData || primaryConstructorParams.isNotEmpty()) {
+        require(!isData || primaryConstructorParams.isNotEmpty() || kind == KDeclKind.OBJECT) {
             "$simpleName is a data class but has no primary-constructor parameters; Kotlin requires a data " +
                 "class primary constructor to have at least one parameter"
         }
-        require(!isData || kind == KDeclKind.CLASS) {
+        require(!isData || kind == KDeclKind.CLASS || kind == KDeclKind.OBJECT) {
             "$simpleName is marked data but its kind is $kind"
         }
```

**SC1's own wording says "line 404" but the real fix needed BOTH `:404` and `:408`.** 31-CONTEXT.md flagged
this up front ("*Note: also `:408` per the finding above — SC1's intent is 'a `data object` derives', not
'exactly one line changed'*"); 31-RESEARCH.md's § Summary measured it directly: `:404` fires first
(`primaryConstructorParams.isNotEmpty()`), `:408` (`kind == KDeclKind.CLASS`) is the second guard behind it
encoding the same "data ⇒ class" assumption, and both had to learn `data object`. SC1's own INTENT — "a
`data object` derives" — is met; the literal "one line" framing is corrected.

**Derivation + rung-3 proof, from `evidence/31-03-model-fix-scala-3.8.4.txt`:**

```
report: patched=5 created=0 alreadyAttributed=0 runtimeBacking.backed=4 runtimeBacking.skipped=0
derived .tasty entries: [kettle/dataobj/BareSingleton.tasty, kettle/dataobj/Body2.tasty,
  kettle/dataobj/Dot.tasty, kettle/dataobj/Line.tasty, kettle/dataobj/Shape2.tasty]
```

```
BareSingleton.greet()                         => "hi from BareSingleton"    (asserted equal, PASSED)
```

**`DataObjectRequireTest` (kettle-model, both directions of the guard) — 5/5 PASS** (`evidence/31-06-gate-
scala-3.8.4.txt`, `evidence/31-06-gate-scala-3.3.8.txt` — both legs). **`DataObjectFixtureTest`'s `bare`
method — real scalac `-Werror` compile + real JVM execution, PASSED on both legs** (`evidence/31-06-gate-
scala-3.3.8.txt`, `evidence/31-06-gate-scala-3.8.4.txt`). Literal executed value:

**`hi from BareSingleton`**

---

## SC2 — a `data object` in a sealed hierarchy is exhaustively matchable

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A `data object` nested inside a sealed hierarchy (matching http4k's own
shape — a `sealed interface` with `data object` cases) derives successfully and participates correctly in
exhaustive Scala 3 pattern matching, real-scalac-compiled and real-JVM-executed."

**Both halves proven — top-level-sibling AND class-body-nested.**

**Half 1 — top-level sibling** (`Shape2`/`Dot`/`Line`), from `evidence/31-03-model-fix-scala-3.8.4.txt`:

```
Shape2 exhaustive match (Dot, Line(3))        => "dot|line(3)"              (asserted equal, PASSED)
```

**Half 2 — class-body-nested** (http4k's OWN real shape: `sealed class Body2 { data object Mem; data object
Str }`, i.e. `Body2.Mem`/`Body2.Str`), from `evidence/31-04-nested-green-scala-3.8.4.txt`:

```
The consumer source compiled real scalac -Werror over:

  package kettle.consumer.dataobj
  import kettle.dataobj.Body2
  object Body2Consumer {
    private def describe(b: Body2): String = b match {
      case Body2.Mem => "mem"
      case Body2.Str => "str"
    }
    def run(): String = describe(Body2.Mem) + "|" + describe(Body2.Str)
  }

-- an EXHAUSTIVE match over Body2.Mem/Body2.Str with NO non-exhaustiveness warning under -Werror.
...
LITERAL EXECUTED VALUE: mem|str
```

**`-Werror` makes a non-exhaustiveness warning a hard compile failure**, so "participates correctly in
exhaustive pattern matching" is MECHANICALLY ENFORCED by the real scalac invocation itself — not asserted
by inspecting the derived tree. Both matches above (`Shape2`'s and `Body2`'s) compiled `-Werror` clean.

**Post-fix `mapperUnsupported` for the nested case shows zero `kettle.dataobj.*` refusals** (from
`evidence/31-04-nested-green-scala-3.8.4.txt`):

```
report: patched=5 created=0 alreadyAttributed=0 runtimeBacking.backed=9 runtimeBacking.skipped=0
mapperUnsupported (0):
```

Before 31-04's fix, this same list carried exactly `NESTED_CLASS` × 2 (`Mem`/`Str`) + `SEALED_HIERARCHY_
NOT_EMITTABLE` × 1 (`Body2`) — quoted verbatim in `evidence/31-03-model-fix-scala-3.8.4.txt`. 31-04's
nested-sealed-child object route (`kettle-model` + `kettle-mapper` + `kettle-tasty-emitter`) closed it to
zero.

Literal executed values: **`dot|line(3)`** (top-level sibling), **`mem|str`** (class-body nested).

---

## SC3 — real, unmodified http4k-core:6.58.0.0 derives end to end

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Real, unmodified `org.http4k:http4k-core:6.58.0.0` — containing real
`BodyMode$Memory`/`GzipCompressionMode$Memory` `data object` singletons nested in sealed hierarchies —
derives cleanly end-to-end (the WHOLE jar, not just the one type), confirmed by a real scalac compile and
real JVM execution referencing these singletons."

**Resolved `http4kProbe` file list** (`evidence/31-05-http4k-green-scala-3.8.4.txt`):

```
http4k-core-6.58.0.0.jar
kotlin-stdlib-2.4.0.jar
annotations-13.0.jar
```

**Full derivation report** (real, unmodified `org.http4k:http4k-core:6.58.0.0`, from `evidence/31-05-http4k-
green-scala-3.8.4.txt`):

```
RESULT: derivation SUCCEEDED (no throw -- the whole jar derives end to end)
frontEndDiagnostics.size = 75  (pre-existing, dev.forkhandles:result4k/values4k are provided-scope, absent
  by design -- same framing OkHttpConsumerProofTest uses for okhttp's own skipped=261)
skipped.size = 118  (runtime-backing forwarder skips -- same forkhandles-provided-scope root cause)
report: patched=154 created=0 alreadyAttributed=53 runtimeBacking.backed=298 runtimeBacking.skipped=118

TOTAL .tasty ENTRIES IN THE DERIVED JAR (SC3's denominator) = 207
DO ALL 207 UNITS NOW EMIT? YES. (31-RESEARCH.md step 9 measured units=207 ok=204 fail=3 pre-fix;
  all 207 now produce a .tasty entry, confirmed.)
```

**The `.tasty` denominator is 207** — up from the pre-fix `204/207` (3 units, `LensExtractor`/
`LensInjector`/`BiDiLens`, threw during emission and aborted their own unit's emission entirely).

**Exactly three `ENCLOSING_CLASS_TYPE_PARAM_BOUND` declaring types** (from `evidence/31-05-http4k-green-
scala-3.8.4.txt`):

```
ENCLOSING_CLASS_TYPE_PARAM_BOUND (8 entries -- EXACTLY 3 distinct declaring types):
  org.http4k.lens.LensExtractor.get.R          (bound references enclosing 'IN')
  org.http4k.lens.LensExtractor.restrictFrom.NEXT (bound references enclosing 'IN')
  org.http4k.lens.LensInjector.invoke.R        (bound references enclosing 'OUT')
  org.http4k.lens.LensInjector.inject.R        (bound references enclosing 'OUT')
  org.http4k.lens.LensInjector.set.R           (bound references enclosing 'OUT')
  org.http4k.lens.LensInjector.of.R            (bound references enclosing 'OUT')
  org.http4k.lens.LensInjector.restrictInto.NEXT (bound references enclosing 'OUT')
  org.http4k.lens.BiDiLens.invoke.R            (bound references enclosing 'IN')
-- reduces to exactly: {org.http4k.lens.LensExtractor, org.http4k.lens.LensInjector, org.http4k.lens.BiDiLens}
```

**No `NESTED_CLASS`/`SEALED_HIERARCHY_NOT_EMITTABLE` entry names `BodyMode`, `ParamMeta`, or
`ServerConfig`** — their sealed hierarchies survive mapping intact (`Http4kConsumerProofTest` assertion (a),
PASSED, `evidence/31-06-gate-scala-3.8.4.txt` and `-3.3.8.txt`).

**Real scalac compile + real JVM execution — `BodyMode` (SC3's own named example)**, from `evidence/31-05-
http4k-green-scala-3.8.4.txt`:

```
package kettle.consumer.http4k
import org.http4k.core.BodyMode
object Http4kDataObjectConsumer {
  private def describe(m: BodyMode): String = m match {
    case BodyMode.Memory => "memory"
    case BodyMode.Stream => "stream"
  }
  def run(): String = describe(BodyMode.Memory) + "|" + describe(BodyMode.Stream)
}
result.success = true (compiles -Werror, exhaustive match, no warning)
EXECUTED VALUE (real JVM): memory|stream
```

**Whole-jar real-dotc TASTY sweep**, from `evidence/31-05-http4k-green-scala-3.8.4.txt`:

```
reader: dotty.tools.dotc.core.tasty.TastyPrinter.main(String[]) [static forwarder] on scala 3.8.4
total .tasty entries (denominator) = 207
failure count = 0
```

Every derived `.tasty` entry in the whole, real, unmodified http4k-core:6.58.0.0 jar loads under the real
dotc reader with ZERO failures — SC3's "the WHOLE jar" clause proven, not just the one type. Confirmed on
BOTH matrix legs this gate (`evidence/31-02-http4k-tasty-sweep-scala-3.8.4.txt` and `-3.3.8.txt`: both show
`total .tasty entries (denominator) = 207`, `failure count = 0`).

Literal executed value: **`memory|stream`**. Also present in the derived jar: **`Wildcard`** (the real bare
top-level `data object`, `.tasty` entry present, denominator-counted, though its own EXECUTION is discussed
separately below).

**Note on the original single-literal target.** 31-05-PLAN.md's own original artifact spec expected one
combined real-JVM-executed literal, `memory|stream|Wildcard`. Mid-31-05-Task-2, the real, previously-
unmeasured `Wildcard` execution defect below was found; the coordinator's explicit decision that session
split the probe in two: `BodyMode.Memory`/`.Stream` (SC3's own literally-named example) stays REQUIRED and
hard-asserted, executing to `memory|stream`; `Wildcard` is RECORDED, not hard-asserted (`31-05-SUMMARY.md`
key-decisions; `evidence/31-05-http4k-green-scala-3.8.4.txt` line 8). The single joined literal
`memory|stream|Wildcard` was never actually produced by a real execution — it is superseded by the split
proof above, which is the true, measured rung-3 evidence.

### Correction to SC3's own wording

**`GzipCompressionMode$Memory` is NOT a `data object`.** SC3's own literal wording (carried from
31-CONTEXT.md's earlier draft) names `BodyMode$Memory`/`GzipCompressionMode$Memory` as the real nested
`data object` singletons. 31-RESEARCH.md § Pitfall 3, `javap`-measured this session's own research pass:

> `org.http4k.filter.GzipCompressionMode` — `public abstract class` (sealed); its `$Memory`/`$Mixed`/
> `$Streaming` subclasses are **ordinary classes** (`public GzipCompressionMode$Memory(int)`, no `INSTANCE`,
> no synth `equals`) — **NOT `data object`s**. 31-CONTEXT.md's "`GzipCompressionMode$Memory` `data object`"
> characterisation is **inaccurate**; only `BodyMode$Memory`/`$Stream` are `data object`s.

**The REAL `data object`s SC3 was met against** — all `javap`-confirmed genuine `data object` bytecode
(`static final INSTANCE`, private no-arg `<init>`, `static {}`, synthesised `equals`/`hashCode`/`toString`,
NO `componentN`/`copy`):

- `org.http4k.core.BodyMode.Memory` / `BodyMode.Stream` — nested in `sealed class BodyMode`'s own class
  body (the "nested" shape, SC2/SC3's real target) — the pair this document hard-asserts above.
- `org.http4k.lens.ParamMeta.FileParam` — nested in `sealed class ParamMeta`.
- `org.http4k.server.ServerConfig.StopMode.Immediate` — nested in `sealed interface StopMode`.
- `org.http4k.core.Wildcard` — the real BARE top-level `data object` (31-RESEARCH.md § Pitfall 3;
  `javap`-confirmed `public final class Wildcard implements SimpleRange<Object>`, from Kotlin's own
  `data object Wildcard : SimpleRange<*>`).

SC3's SUBSTANCE — "the WHOLE jar derives, the real singletons compile and execute" — is met: `BodyMode`'s
own real nested `data object`s (SC3's own literally-intended target, once corrected) real-scalac-compile
`-Werror` and real-JVM-execute to `"memory|stream"`, and the whole 207-entry jar loads under the real dotc
reader with zero failures.

### What "cleanly" means here

SC3 requires the WHOLE jar to derive "cleanly end-to-end". The bounded, documented skip set this derivation
carries — all located, categorised, non-fatal refusals under Kettle's "skip with warning, never abort"
contract, never silent:

1. **`ENCLOSING_CLASS_TYPE_PARAM_BOUND`** — exactly 3 declaring types (`org.http4k.lens.LensExtractor`,
   `LensInjector`, `BiDiLens`), 8 individual method-type-parameter refusals. A method/constructor type
   parameter bounded by its ENCLOSING CLASS's own type parameter is refused per-member (not per-class, not
   per-unit) — the class itself, and every OTHER member on it, still derives.
2. **`org.http4k.lens.*` param-object companion refusals** (`DEFAULT_ARGUMENT`, `VALUE_CLASS`,
   reified-type-parameter, `NESTED_CLASS` on `StringParam`/`ObjectParam`/`BooleanParam`/`IntegerParam`/
   `FileParam`/`NumberParam`/`NullParam`) — pre-existing v1.0-v1.2 08-07-scope exclusions, unrelated to
   `data object`, and unrelated to `BodyMode`/`ParamMeta.FileParam`/`ServerConfig.StopMode` (a DIFFERENT
   `FileParam` — `org.http4k.lens.ParamMeta.FileParam`, itself a real `data object`, is unaffected).
3. **`CLASS_LEVEL_APPLIED_FBOUND`** and the whole-jar `frontEndDiagnostics`/`skipped` counts (75/118) — the
   pre-existing `dev.forkhandles:result4k`/`values4k` `provided`-scope absence (identical framing to
   `OkHttpConsumerProofTest`'s own `skipped=261` for okhttp), plus type-alias/`LAMBDAtpt`, member-name
   collisions, and one `SEALED_HIERARCHY_NOT_EMITTABLE` on `org.http4k.server.StopMode` (a DIFFERENT type
   from `ServerConfig.StopMode` — the outer `server` package's own top-level `StopMode`, not the nested
   `data object` parent) — all pre-existing, unrelated to this plan's scope, full text in
   `evidence/31-02-http4k-mapper-unsupported-scala-3.8.4.txt`.
4. **`Wildcard`'s own execution** — a 4th, BOUNDED, clean refusal category surfaced by 31-05's own
   investigation, NOT a jar-aborting throw. `Wildcard`'s `.tasty` entry derives and is counted in the
   207-entry denominator; the entry LOADS under the real dotc reader with zero failures (the whole-jar sweep
   above). Only `Wildcard`'s own EXECUTION (a real Scala consumer referencing `Wildcard.toString`, or
   upcasting it) hits a distinct, previously-unmeasured `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag-confusion
   defect at `Wildcard`'s own class-PARENT position (`implements SimpleRange<Object>`) — see "Routed forward"
   below. This is recorded, not asserted, in `Http4kConsumerProofTest`, mirroring `OkHttpConsumerProofTest`'s
   exact `okhttp3/Handshake` precedent (30-02).

A jar-ABORTING throw that 31-05 could not cleanly refuse would have STOPPED the phase at 31-05 for a user
scope decision, and execution would not have reached this closing plan. SC3's "WHOLE jar derives" is
satisfied by "derives with a bounded, named, routed skip set" — not by "zero skips". Every entry in this
skip set is located (file:line or declaring type), categorised (`UnsupportedConstruct` enum value or a
provided-scope absence), and NOT silent.

---

## Both-legs gate

Run **strictly sequentially** — the 3.3.8 leg started only after the 3.8.4 leg fully finished. Never two
Gradle invocations concurrently.

| leg | command | exit | result | classes | tests | failures | errors | skipped |
|---|---|---|---|---|---|---|---|---|
| **3.8.4** (default) | `:kettle-model:test … :kettle-compiler-plugin:test --rerun-tasks` | 0 | `BUILD SUCCESSFUL in 21m 4s`, 65/65 actionable | 216 | 1529 | 0 | 0 | 0 |
| **3.3.8** (LTS) | same + `-PscalaTestVersion=3.3.8` | 0 | `BUILD SUCCESSFUL in 19m 22s`, 65/65 actionable | 216 | 1529 | 0 | 0 | 3 |

Every one of the 8 gated `:test` tasks executed for real on BOTH legs (`--rerun-tasks` forced genuine fresh
execution — zero `UP-TO-DATE`/`FROM-CACHE`, per this project's own 30-04 precedent for the cached-no-op
hazard).

**Per-module counts (both legs, from `<module>/build/test-results/test/*.xml`):** kettle-model 7/131,
kettle-mapper 19/199, kettle-tasty-emitter 52/424, kettle-metadata-frontend 14/81, kettle-consumer 6/33,
kettle-consumer-support 2/19, kettle-testkit 39/191, kettle-compiler-plugin 77/451. Zero failures, zero
errors on both legs.

**Delta vs Phase 30's own 210/1492 baseline (`30-GATE-EVIDENCE.md` § "Both-legs gate"):** +6 classes
(`DataObjectRequireTest` [kettle-model], `MetadataDataObjectExtractionTest` [kettle-metadata-frontend],
`DataObjectFixtureTest` + `Http4kConsumerProofTest` [kettle-testkit], `NestedObjectSealedChildTest` +
`EnclosingClassTypeParamBoundRefusalTest` [kettle-mapper]), +37 tests, 0 new failures, on BOTH legs.

**The 3 skipped tests on the 3.3.8 leg** are confirmed to be the SAME pre-existing suite as Phase 30's own
3-skip baseline: `dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest` (kettle-compiler-plugin), Scala-
version-gated (`@Enabled` only on the 3.8.x line). The 3.3.8 skip set has NOT grown for a new reason.

**`DerivedTastyLoadSweep.readerDescription` resolved the SAME dotc entry point on BOTH legs**
(`evidence/31-06-gate-scala-3.3.8.txt`):

```
3.8.4: reader: dotty.tools.dotc.core.tasty.TastyPrinter.main(String[]) [static forwarder] on scala 3.8.4
3.3.8: reader: dotty.tools.dotc.core.tasty.TastyPrinter.main(String[]) [static forwarder] on scala 3.3.8
```

No divergence — both legs use the static `TastyPrinter.main(String[])` forwarder, never the module-object
fallback.

**Explicit pass record for all six Phase-31 test classes, BOTH legs** (`evidence/31-06-gate-scala-3.8.4.txt`,
`evidence/31-06-gate-scala-3.3.8.txt`):

| Test class | Module | 3.8.4 | 3.3.8 |
|---|---|---|---|
| `DataObjectFixtureTest` | kettle-testkit | 4/4 PASS | 4/4 PASS |
| `Http4kConsumerProofTest` | kettle-testkit | 4/4 PASS | 4/4 PASS |
| `DataObjectRequireTest` | kettle-model | 5/5 PASS | 5/5 PASS |
| `MetadataDataObjectExtractionTest` | kettle-metadata-frontend | 2/2 PASS | 2/2 PASS |
| `NestedObjectSealedChildTest` | kettle-mapper | 8/8 PASS | 8/8 PASS |
| `EnclosingClassTypeParamBoundRefusalTest` | kettle-mapper | 10/10 PASS | 10/10 PASS |

**Gradle-plugin transform regression subset** (`evidence/31-06-gradle-plugin-regression.txt`, default leg
only): the identical ten-class `--tests` list 30-04 used, `dev.kettle.gradle.spike.*` excluded (same reason
30-04 recorded — see Deviations). Exit 0, `BUILD SUCCESSFUL in 29m 35s`, **10 classes / 30 tests / 0
failures / 0 errors / 0 skipped** — byte-identical result shape to Phase 30's own baseline run of the same
ten classes.

---

## Frozen boundary

Full detail in `evidence/31-06-frozen-boundary.txt`.

**Anchor derivation (git-log-derived, never a hardcoded SHA):**

```
$ git log --format=%H --reverse -- .planning/phases/31-data-object-derivation/ | head -1
d541b2399102da874a32a3010b24dbe80018d57e   ("docs(31): phase context -- Data Object Derivation")
$ git rev-parse d541b2399102da874a32a3010b24dbe80018d57e^
b1f9245be01f818ec9b4fb927ed9cc338ca0bef3   ("docs(v1.4): add Phase 35 -- Scala 3.9 LTS matrix bump (user decision)")
```

**Anchor: `b1f9245be01f818ec9b4fb927ed9cc338ca0bef3`** — the parent of Phase 31's own first commit.

**CHECK 1 — the six frozen `src/main` paths (five delivery-layer modules + `kettle-metadata-frontend`) must
show an empty diff:**

```
$ git diff --stat b1f9245..HEAD -- \
    kettle-consumer/src/main kettle-consumer-support/src/main kettle-gradle-plugin/src/main \
    kettle-sbt-plugin/src/main kettle-mill-plugin/src/main kettle-metadata-frontend/src/main
(no output)
```

Byte-unchanged across the WHOLE phase (31-01 through 31-05, plus this closing plan). All five delivery-layer
modules remain frozen; `kettle-metadata-frontend/src/main` was never touched — 31-02's own measurement
confirmed the front end already extracts a `data object`'s `isData`/`kind` correctly.

**CHECK 2 — the three engine modules 31-CONTEXT.md's own conditional clause put IN scope
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`) list EXACTLY the files 31-03/31-04/31-05 changed:**

```
$ git diff --stat b1f9245..HEAD -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main
 kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt        | 185 ++++++++++++++++++---
 kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt    |  32 +++-
 kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt      |  13 +-
 kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt |  21 +++
 kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt             |  57 ++++++-
 kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt |  42 ++++-
 kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt     |  20 ++-
 (+ 3 pre-existing empty `.gitkeep` placeholders deleted, 0 bytes, harmless housekeeping)
 10 files changed, 335 insertions(+), 35 deletions(-)
```

**Named file by file, exactly three modules, seven real content files:**

- **`kettle-model`** (3 files): `KotlinDecls.kt` (31-03 — the 2-line data-object require relaxation),
  `UnsupportedFeature.kt` (31-05 — new `ENCLOSING_CLASS_TYPE_PARAM_BOUND` constant), `Scala3Tree.kt`
  (31-04 — `Scala3ObjectDef.init`'s `nestedObjects`/`nestedClasses` partition).
- **`kettle-mapper`** (2 files): `KotlinToScala3Mapper.kt` (31-04 nested-sealed-child route + 31-05
  `enclosingClassTypeParamNames` threading), `SealedHierarchySynthesis.kt` (31-04 — owner-qualified TERM
  `@Child` for nested object children).
- **`kettle-tasty-emitter`** (2 files): `RuntimeBackingSpec.kt` (31-04 — `standaloneNestedModuleSpecsFor`),
  `Scala3TreePickler.kt` (31-04 — `moduleClass` emits standalone `nestedObjects` entries).

Exactly matches 31-CONTEXT.md's own conditional-scope prediction: `kettle-model` CERTAIN;
`kettle-mapper`/`kettle-tasty-emitter` IN scope only if measurement showed the representation path genuinely
broken downstream — both conditions were met (`31-NESTED-OBJECT-VERDICT.md`'s own measurement); see
Deviations §1 below.

---

## Deviations

### 1. `kettle-tasty-emitter/src/main` was unfrozen (authorization-cited, not silent)

31-CONTEXT.md § "Frozen boundary this phase" predicted `kettle-model` alone as CERTAIN, and named
`kettle-mapper`/`kettle-tasty-emitter` as IN scope **only if research shows the representation path is
genuinely broken downstream** — explicitly instructing "do not pre-emptively edit them; investigate first."

31-04 Task 1's own dedicated measurement (`31-NESTED-OBJECT-VERDICT.md` § "Measured: Kettle's current
layers") confirmed the representation path IS genuinely missing/broken downstream, at two exact, quoted,
file:line locations:

- `Scala3TreePickler.moduleClass`'s nested-emission loop (`:701-709`, pre-31-04) iterated ONLY
  `obj.nestedClasses`; a `nestedObjects` entry with no matching `nestedClasses` sibling was silently
  unreachable — never visited by the loop at all.
- `RuntimeBackingSpec.nestedSpecsFor` (`:559-560`, pre-31-04) walked `objectDef.nestedClasses.filter {
  it.isCase }`; no `MODULE_FACADE` runtime-backing spec was ever produced for a standalone nested module
  class.

The condition 31-CONTEXT.md set was met by MEASUREMENT, not assumption; `kettle-tasty-emitter/src/main`
entered scope per that clause. Also authorized by ROADMAP.md § "Cross-cutting rules for every v1.4 phase":
*"Frozen-engine boundary LIFTED, precisely scoped. `kettle-model/src/main`, `kettle-mapper/src/main`,
`kettle-tasty-emitter/src/main`, and `kettle-metadata-frontend/src/main` are IN scope for real edits this
milestone … because that's exactly where all five bugs live."* Every OTHER module's `src/main` (the five
delivery-layer modules) remained frozen throughout — proven above.

### 2. The phase's scope was three code changes, not "a one-line `require` guard"

ROADMAP/REQUIREMENTS frame DATAOBJ-01 as "a one-line `require` guard in `KotlinDecls.kt:404`". The real
closure needed: (a) TWO `require`s in `kettle-model` (`:404` + `:408`), (b) a nested-sealed-child object
route across `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` (31-04), and (c) a new, narrow
`kettle-mapper` refusal for a method/constructor type parameter bounded by an enclosing class type parameter
(31-05). 31-CONTEXT.md flagged the optimism up front ("ROADMAP/REQUIREMENTS characterise this as 'a one-line
`require` guard' — that's optimistic"); 31-RESEARCH.md measured the full scope before any of 31-03/31-04/
31-05 were written.

### 3. The Gradle-plugin regression subset excluded `dev.kettle.gradle.spike.*`

Same reason 30-04 recorded: the sbt/Mill/scala-cli real-subprocess suite (~hours of runtime, plus the known
Phase-26-owned `ExternalLauncher.launch()` stream-read-before-`waitFor` hang, `27-GATE-EVIDENCE.md` §6).
`kettle-gradle-plugin/src/main` is byte-frozen this phase (frozen-boundary check above), so a `kettle-model`/
`kettle-mapper`/`kettle-tasty-emitter` change cannot regress the spike suite specifically; the ten included
real-GradleRunner derived-jar/transform classes are the genuine regression surface for Phase 31's
tree-content change (a new nested module member) and its runtime-backing change.

---

## Routed forward (NOT fixed here)

### 1. The `fun <R : EnclosingClassTypeParam>` generics bug → v1.5 (user decision 2026-09-09)

**What it is.** A method or constructor type parameter whose bound references an ENCLOSING CLASS's own type
parameter — e.g. `class LensInjector<IN, OUT> { fun <R : OUT> invoke(...): R }` — crashes
`Scala3TreePickler.typeRef` (`kettle-tasty-emitter`, ~`:1035`). **Root cause:** `defDef` calls
`selfAwareConstructorLevelTypeParam` with `owner = null`, so the bound's `TYPEREF` for the class type-param
has no enclosing class to qualify against. With no per-unit `try/catch` in
`DerivedJarAssembler.assembleFromModule`'s emit loop, one such member historically aborted the WHOLE jar.

**Why not fixed here.** Distinct generics gap, not one of v1.4's five findings — per the "no speculative
gap-hunting" rule it is not fixed in v1.4. Phase 31 instead handles it with a narrow `kettle-mapper` `refuse`
(new `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`, 31-05) so the jar derives with exactly 3
documented skips instead of aborting.

**Where it's tracked.** `.planning/research/post-v1.4-candidates.md` § "Thread 2" (user decision 2026-09-09),
folded into § "Thread 1" family A1 (the `APPLIEDtpt`/162-vs-161 + `owner=null` root-cause family) and
`.planning/research/unsupported-construct-triage.md` § A1.

**Known downstream cost (Phase 34).** Phase 34's `examples/consumer-showcase/` real-http4k demo CANNOT use
http4k's typed `Lens` API — `Query.string().required(...)`, `Body.auto()`, and the generic `LensExtractor`/
`LensInjector`/`BiDiLens` accessor methods are all on the refused-member list. http4k's core routing /
`Request` / `Response` / `Status` / `Method` model is UNAFFECTED and still demonstrable — Phase 34 can show a
real, unmodified http4k-core-based routing demo, just not the typed-Lens layer.

### 2. `Wildcard`'s applied-type PARENT-position `APPLIEDtpt`/162 finding → v1.5 (same decision, new
   manifestation, wave-5 discovery)

**What it is.** While closing out DATAOBJ-02/SC3 in 31-05, `Http4kConsumerProofTest`'s `Wildcard` probe hit
real scalac crashing on `org.http4k.core.Wildcard`'s own definition. `javap`-confirmed: `public final class
Wildcard implements org.http4k.core.SimpleRange<java.lang.Object>` (from Kotlin's `data object Wildcard :
SimpleRange<*>`, the star-projection erasing to `Object`). `SimpleRange<T>`'s own bound is ordinary
(non-applied), so this is genuinely a DIFFERENT emission site than `CLASS_LEVEL_APPLIED_FBOUND`'s
type-parameter-bound case — the SAME 162-vs-161 tag family, but at a class's own PARENT-type reference, not
a type-parameter bound.

**Why not fixed here.** Fixing the pickler's tag-selection logic is `kettle-tasty-emitter/src/main` work,
outside 31-05's authorized `kettle-mapper`-only scope for that plan, and outside any differential-equivalence
gate. `Http4kConsumerProofTest`'s `Wildcard` sub-probe is RECORDED, not hard-asserted, mirroring
`OkHttpConsumerProofTest`'s exact `okhttp3/Handshake` precedent (30-02) — `BodyMode.Memory`/`.Stream`
(SC3's own literally-named example, hard-asserted above) remain the required proof.

**Where it's tracked.** Already folded into `.planning/research/post-v1.4-candidates.md` § "Thread 2"
sibling finding ("A sibling finding, same session — `Wildcard`'s applied-type PARENT position") and
`.planning/research/unsupported-construct-triage.md` § A1 by the orchestrator, commit `4beb131` — cited
here, not re-derived. That commit broadens A1's own framing from "any applied class-level upper BOUND" to
"any applied-type position at class-definition scope, parents included".

### 3. `case object`/`Mirror.Singleton` fidelity for a Kotlin `data object` → v1.5 (31-04's measured
   deferral)

Phase 31 emits a **plain** Scala 3 `object` for BOTH a top-level and a nested Kotlin `data object` — matching
what Kettle already emits for a top-level Kotlin `object`/`data object` (`mapObjectDef` never reads
`isData`). `31-NESTED-OBJECT-VERDICT.md` § "Verdict: emitted shape" measured this deliberately, against real
native dotc TASTY for both a plain-`object` and a `case object` nested-singleton variant, and found:
`@Child`'s TERM-argument shape is BYTE-IDENTICAL between the two — case-ness buys nothing for exhaustiveness,
the only thing any Phase 31 success criterion requires. What a `case object` WOULD add — `Product`/
`Serializable`/`Singleton` parents plus six synthesized methods (`hashCode`/`toString`/`canEqual`/
`productArity`/`productPrefix`/`productElement`/`productElementName`) — is UNMEASURED new `kettle-tasty-
emitter` TASTY ground truth this phase deliberately did not add on top of the one unplanned emitter touch
Deviation §1 already required. No Phase 31 success criterion (SC1/SC2/SC3 — "derives", "participates in
exhaustive pattern matching", "real JVM execution referencing these singletons") requires `case object`
fidelity. `31-NESTED-OBJECT-VERDICT.md` § "Deferred to v1.5" records the FULL measured spec (module `CASE`
flag ordering, parent wiring, all six methods' exact semantics including the measured `hashCode` constant
`77237` for `"Mem"`) as the concrete implementation target for whichever future phase picks this up.

---

## Evidence index

| Evidence file | Wave | What it proves |
|---|---|---|
| `evidence/31-01-fixture-javap.txt` | 31-01 | `javap`-confirmed real `data object` bytecode signature for all three fixture shapes |
| `evidence/31-01-fixture-{bare,sealed-sibling,nested}-scala-3.8.4.txt` / `-3.3.8.txt` | 31-01→31-06 | synthetic fixture derivation reports, both legs |
| `evidence/31-01-fixture-{bare,sealed-sibling,nested}-consumer-scala-3.8.4.txt` / `-3.3.8.txt` | 31-01→31-06 | real scalac compile + real JVM execution results for each fixture shape, both legs |
| `evidence/31-01-fixture-shape-guard-scala-3.8.4.txt` / `-3.3.8.txt` | 31-01→31-06 | `DerivedTastyLoadSweep.readerDescription` — confirms the real dotc `TastyPrinter` entry point on each leg |
| `evidence/31-02-http4k-derivation-scala-3.8.4.txt` / `-3.3.8.txt` | 31-02→31-06 | real http4k-core derivation report, both legs (refreshed by 31-05/this gate's own runs) |
| `evidence/31-02-http4k-mapper-unsupported-scala-3.8.4.txt` / `-3.3.8.txt` | 31-02→31-06 | full `mapperUnsupported` list for the real http4k-core jar, both legs |
| `evidence/31-02-http4k-dataobject-probe-scala-3.8.4.txt` / `-3.3.8.txt` | 31-02→31-06 | `BodyMode`/`Wildcard` probe compiler output, both legs |
| `evidence/31-02-http4k-tasty-sweep-scala-3.8.4.txt` / `-3.3.8.txt` | 31-02→31-06 | whole-jar real-dotc TASTY sweep, 207/0 failures, both legs (SC3) |
| `evidence/31-03-model-fix-scala-3.8.4.txt` | 31-03 | post-`require`-relaxation re-measurement: `hi from BareSingleton`, `dot\|line(3)`, nested case's full E006 transcript (SC1, SC2-sibling) |
| `evidence/31-03-http4k-post-model-fix-scala-3.8.4.txt` | 31-03 | http4k re-measurement after the model fix: extraction no longer throws, aborts one stage later at the emitter (handoff to 31-04/31-05) |
| `evidence/31-04-native-scala-nested-object.txt` / `-case-object.txt` | 31-04 | real native dotc `TastyPrinter` dumps, plain-object vs case-object ground truth |
| `evidence/31-04-nested-green-scala-3.8.4.txt` | 31-04 | nested-sealed-child object route rung-3 proof: `mem\|str` (SC2 nested) |
| `evidence/31-04-http4k-post-nested-scala-3.8.4.txt` | 31-04 | http4k re-measurement after the nested route: `BodyMode` maps cleanly, remaining blocker isolated to `fun<R:OUT>` |
| `evidence/31-05-http4k-green-scala-3.8.4.txt` | 31-05 | `Http4kConsumerProofTest` fully green (4/4): `memory\|stream` (SC3), 207/207 units emit, exactly 3 refused types, whole-jar sweep 0/207 failures, `Wildcard` routed-forward finding |
| `evidence/31-06-gate-scala-3.8.4.txt` | 31-06 | full engine gate, default leg — exit 0, 216 classes / 1529 tests / 0 failures, per-module counts, all six Phase-31 test classes PASSED |
| `evidence/31-06-gate-scala-3.3.8.txt` | 31-06 | full engine gate, LTS leg — exit 0, 216 / 1529 / 0 failures / 3 pre-existing skips, same six Phase-31 test classes PASSED, `DerivedTastyLoadSweep` reader-parity confirmation |
| `evidence/31-06-gradle-plugin-regression.txt` | 31-06 | Gradle-transform subset — exit 0, 10 classes / 30 tests / 0 failures; `spike.*` exclusion + reason |
| `evidence/31-06-frozen-boundary.txt` | 31-06 | git-log-derived anchor `b1f9245`; six frozen `src/main` paths empty diff; three changed engine modules = 7 real files, named |
| `31-NESTED-OBJECT-VERDICT.md` | 31-04 | the measured verdict authorizing the emitter unfreeze; native dotc ground truth; the `case object` deferral spec |

Every file under `.planning/phases/31-data-object-derivation/evidence/` relevant to this gate appears above.

---

## Summary

- **SC1 — a bare `data object` derives — PASS.** Both `KotlinDecls.kt` guards (`:404` + `:408`) relaxed;
  real scalac `-Werror` compile + real JVM execution: `"hi from BareSingleton"`.
- **SC2 — exhaustive pattern matching in a sealed hierarchy — PASS.** Both the top-level-sibling
  (`"dot|line(3)"`) and the class-body-nested (`"mem|str"`, http4k's own real shape) cases compile `-Werror`
  clean and execute. Post-fix `mapperUnsupported` for the nested case: zero `kettle.dataobj.*` entries.
- **SC3 — real http4k-core:6.58.0.0 derives end to end — PASS.** 207/207 units emit; `BodyMode.Memory`/
  `.Stream` (SC3's own corrected real example) real-scalac-compile + real-JVM-execute to `"memory|stream"`;
  whole-jar real-dotc TASTY sweep: 0 failures out of 207 entries, both legs. `GzipCompressionMode$Memory`'s
  factual error corrected; the bounded, documented skip set (3 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` types,
  pre-existing `org.http4k.lens.*` param-object refusals, pre-existing provided-scope absences, `Wildcard`'s
  own execution) is named and categorised, never silent.
- **Both-legs gate — green.** 3.8.4: exit 0, `21m 4s`, 216 classes / 1529 tests / 0 failures. 3.3.8: exit 0,
  `19m 22s`, 216 / 1529 / 0 failures / 3 pre-existing version-gated skips. Run strictly sequentially, every
  `:test` task forced fresh (`--rerun-tasks`). Gradle-transform subset: exit 0, 10 classes / 30 tests / 0
  failures.
- **Frozen boundary — held.** Only `kettle-model` (3 files), `kettle-mapper` (2 files), and
  `kettle-tasty-emitter` (2 files) changed among all nine modules' `src/main`, proven against git-log-derived
  anchor `b1f9245`; five delivery-layer modules + `kettle-metadata-frontend` — empty diff.
- **The `kettle-tasty-emitter` unfreeze is an authorization-cited deviation**, not silently absorbed — the
  31-CONTEXT.md conditional clause's condition was measured true by `31-NESTED-OBJECT-VERDICT.md`.
- **Two findings routed forward to v1.5 by name**, not silently absorbed: the `fun <R:EnclosingClassTypeParam>`
  generics bug (with Phase 34's known Lens-API downstream cost) and the `Wildcard` applied-type
  PARENT-position `APPLIEDtpt`/162 finding (already folded into the shared v1.5 triage documents by the
  orchestrator, commit `4beb131`). Plus the `case object`/`Mirror.Singleton` fidelity deferral, with its full
  measured spec on record.
- **DATAOBJ-01 and DATAOBJ-02 are the ONLY requirement IDs Phase 31 ticks** — see the `REQUIREMENTS.md` edit
  in 31-06's Task 3.
