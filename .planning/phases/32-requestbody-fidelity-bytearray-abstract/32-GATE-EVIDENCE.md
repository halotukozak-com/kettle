# Phase 32 Gate Evidence — RequestBody Fidelity: ByteArray Overloads & Abstract/Concrete Flags

**Measured:** 2026-09-10 · **Requirements:** BYTEARRAY-01, BYTEARRAY-02, ABSTRACT-01, ABSTRACT-02
**Matrix legs:** Scala 3.8.4 (default) and Scala 3.3.8 (LTS) — run **strictly sequentially**, never concurrently
**Tools:** Gradle 9.6.1, Java 21 (Homebrew), real `com.squareup.okhttp3:okhttp-jvm:5.5.0` (Maven Central),
real `org.jetbrains.kotlin:kotlin-stdlib:2.4.0`, real `org.scala-lang:scala3-compiler_3` 3.8.4 and 3.3.8

This is Phase 32's designated closing-plan gate (32-06), backing all four of ROADMAP.md "### Phase 32"'s
success criteria and the four — and only four — requirement ticks of this phase, **BYTEARRAY-01**,
**BYTEARRAY-02**, **ABSTRACT-01** and **ABSTRACT-02**. Every quoted number and line below comes from a
committed file under `.planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/` or
`32-GOLDEN-MOVEMENT.md` — never a SUMMARY's paraphrase.

The phase closed two independently root-caused bugs that happen to share one real triggering shape
(`okhttp3.RequestBody`'s overloaded `create(...)` factory cluster): **BYTEARRAY-01/02** — a missing
`kotlin.ByteArray`-family entry in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`'s
type-mapping table, which pickled an unresolvable `kotlin.ByteArray` TASTY reference and poisoned every
sibling overload of the same method name (real dotc overload-completion semantics, not Kettle-side refusal);
and **ABSTRACT-01/02** — Kettle's `defDef()`/`valDef()` never writing a body term for any member, which real
dotc's `TreeUnpickler.normalizeFlags` reads as "no definition" and marks `Deferred` (abstract) regardless of
any explicit flags byte. The whole fix touches exactly four `src/main` files across three modules:
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (the 8-entry primitive-array table),
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (threading `isAbstract`),
`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (the new `isAbstract` field), and
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (the conditional
placeholder-rhs write + explicit `ABSTRACT` flag).

**This is a RETRY of 32-06.** A prior run of this plan hit a genuine RED on the Scala 3.3.8 leg in
`RequestBodyConsumerProofTest` (2 methods): the "MediaType blocker" pinning assertions string-matched only
`"okhttp3/MediaType.tasty"` (3.8.4's own diagnostic wording); real dotc 3.3.8 names the same underlying
`scala.MatchError: 162` entry `"okhttp3/MediaType.class"` instead — the same cross-version
diagnostic-wording phenomenon already documented for Phase 30's `Handshake` finding. The prior run correctly
stopped without fixing anything (per this plan's own ZERO CODE CHANGES constraint) and reported it. The
orchestrator diagnosed and fixed it in commit `190bcc7` ("fix(32): broaden MediaType APPLIEDtpt/162
diagnostic match across Scala matrix legs"), broadening the match to accept either suffix, and verified
real-green on both legs (6/6 each) before handing this plan back. This retry re-ran the FULL gate from
scratch on that commit — see `## Deviations` #5 for the full record of this test-assertion correction.

---

## SC1 — a `kotlin.ByteArray`-typed parameter derives to a resolvable TASTY reference

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A `kotlin.ByteArray`-typed parameter derives to a resolvable TASTY
reference (not the unresolvable `kotlin.type.ByteArray`), confirmed by a real fixture method taking a
`ByteArray` param compiling and executing on a real JVM."

**Real evidence** (`evidence/32-03-bytearray-green-scala-3.8.4.txt`, quoted in `32-03-SUMMARY.md`):
`RequestBodyFixtureTest` method `all three ByteBody create overloads resolve and execute` drives a synthetic
`kettle.requestbody.ByteBody` fixture (`create(String)`/`create(ByteArray)`/`create(IntArray)`) through the
real production `DerivedJarAssembler.assemble` + real scalac 3.8.4 `-Werror` + real JVM execution.

Literal executed value (assertEquals, PASSED):

```
s:hello|b:3|i:4
```

**The fix covers all EIGHT primitive-array types, not just `ByteArray`** (32-RESEARCH.md § "Common Pitfalls"
Pitfall 3 — "Fixing only `kotlin.ByteArray`, leaving 7 identical latent bugs" — was the explicit hazard this
guards against). `RequestBodyFixtureTest` method `all eight primitive array types resolve and execute`
drives the synthetic `AllArrays` object (one method per Kotlin primitive-array type: `ByteArray`, `IntArray`,
`LongArray`, `ShortArray`, `FloatArray`, `DoubleArray`, `CharArray`, `BooleanArray`). Literal executed value
(assertEquals, PASSED):

```
1|2|3|4|5|6|7|8
```

**Byte-level name-table proof** (32-03-SUMMARY.md, "VERBATIM: byte-level name-table proof"):
`AllArrays.tasty`: `Array` present, `Byte`/`Int`/`Long`/`Short`/`Float`/`Double`/`Boolean`/`Char` (elements)
all present; all eight `<X>Array` names **absent**; `kotlin` **absent**. `ByteBody.tasty`: `Array` present,
`Byte`/`Int` present, `ByteArray`/`IntArray` **absent**, `kotlin` **absent**. Verified programmatically by a
`strings`-style scan of the derived TASTY bytes, not merely inferred from a successful compile.

**SC1: PROVEN.** A `kotlin.ByteArray` parameter derives to a resolvable `scala.Array[Byte]` TASTY reference;
the fixture compiles and executes on a real JVM; the byte-level name table is clean of the old unresolvable
shape; the fix's breadth (all eight primitive-array types) is independently proven, not merely claimed.

---

## SC2 — every overload of a poisoned method name is callable again

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A regression fixture with multiple overloads of the same method name,
where one previously carried a broken `ByteArray` reference, confirms ALL overloads remain callable from
Scala after the fix — not just the previously-broken one — via real scalac overload resolution and real JVM
execution."

**Pre-fix** (`32-01-SUMMARY.md`, quoted verbatim):

```
-- Error: ByteBodyConsumer.scala:5:32
5 |    kettle.requestbody.ByteBody.create("hello").describe() + "|" +
  |                                ^
  |      Cannot resolve reference to type kotlin.type.IntArray.
  |      The classfile defining the type might be missing from the classpath.
```

Calling ONLY the clean `create(String)` overload alone was already broken, because its BROKEN SIBLINGS
existed — proof the poisoning affects the whole overload-name group, not just the byte[]-taking member.

**Post-fix** (`RequestBodyFixtureTest` method `the clean String overload alone is poisoned today and clean
after the fix`, `evidence/32-03-bytearray-green-scala-3.8.4.txt`): PASSED. Literal executed value:
`"s:hello"` — the CLEAN `create(String)` overload, called ALONE, now compiles and executes, proving the
whole-group poisoning is resolved, not merely the byte[]-taking overloads. Method `all three ByteBody create
overloads resolve and execute` (PASSED, `"s:hello|b:3|i:4"`) explicitly confirms the CLEAN overload IS
included alongside the two previously-broken ones — satisfying "not just the previously-broken one".

**Real-okhttp overload-cluster** (`RequestBodyConsumerProofTest` method `every RequestBody create overload
resolves and is callable`, `evidence/32-05-rung3-all-sc-scala-3.8.4.txt`): PASSED. Real, unmodified
`okhttp3.RequestBody`'s 6 Kotlin-metadata-visible, MediaType-first `create(...)` overloads exercised — 3
taking `byte[]` (`create(MediaType?, ByteArray)`, `create(MediaType?, ByteArray, Int)`,
`create(MediaType?, ByteArray, Int, Int)`) plus 2 non-`byte[]` ones (`create(MediaType?, String)`,
`create(MediaType?, ByteString)`). Literal executed value:

```
5|5|5|5|5
```

### Why no sibling-overload protection logic exists

32-RESEARCH.md § "Overload-poisoning mechanism: CONFIRMED real dotc semantics, not Kettle refusal": Kettle's
`Scala3TypeMapping.unrepresentableReason(ref)` returns `null` for `kotlin.ByteArray` today (it was never on
the refusal list) — the broken overload was always emitted into TASTY, exactly like every other overload,
unconditionally. Poisoning happens ENTIRELY inside real dotc's own overload-resolution/symbol-completion
machinery: to resolve `create("hello")` against an overloaded `create` name, dotc must complete every
alternative's signature to rank them, and completing the `ByteArray`-typed alternative threw before ranking
could finish. This means the fix is PURELY "make every candidate's reference resolvable" — no additional
"don't let one broken overload take down its siblings" logic was built or is needed; once the type-mapping
fix landed, dotc's own real semantics already did the right thing.

**"One root cause, two symptoms, one fix"** (32-03-SUMMARY.md): the SAME fix that resolved the TASTY
reference also drove the runtime-backing `TastyAttributionPass`'s own `skipped` list to empty for
`kettle/requestbody/` entries.

```
BEFORE (32-01, evidence/32-01-fixture-red-scala-3.8.4.txt): skipped (10):
  kettle: kettle/requestbody/AllArrays$.bytes expected kettle/requestbody/AllArrays.bytes(Lkotlin/ByteArray;)I,
    but that host declares under 'bytes': [bytes([B)I]
  ... (7 more AllArrays entries, one per primitive-array type)
  kettle: kettle/requestbody/ByteBody$.create expected .../create(Lkotlin/ByteArray;)..., but that host
    declares under 'create': [create(Ljava/lang/String;)..., create([B)..., create([I)...]
  kettle: kettle/requestbody/ByteBody$.create expected .../create(Lkotlin/IntArray;)..., same host list

AFTER (32-03, evidence/32-03-bytearray-green-scala-3.8.4.txt): skipped, kettle/requestbody/*: 0 entries
  (synthetic fixture: 10 -> 0, fully empty; real okhttp-jvm: 261 -> 255, zero remaining entries mention
  'create' — the 6 remaining RequestBody-substring matches are pre-existing toRequestBody/asRequestBody
  extension-function mapping gaps, unrelated to BYTEARRAY, unchanged by this fix)
```

The mapper's own erasure (`kettle-mapper/JvmErasure.kt` + its `kettle-tasty-emitter/classfile/
JvmDescriptors.kt` mirror) already correctly special-cased `scala.Array[T]` to erase to `[<T>` — it was
simply never being HANDED an `Array` shape before this fix. One root cause (the missing type-mapping table
row), two independent symptoms (the TASTY reference AND the runtime-backing match), one fix.

**SC2: PROVEN.** All overloads of the same name remain callable after the fix — both the synthetic
regression fixture (the clean control PASSES alone; all three together PASS) and the real, unmodified
`okhttp3.RequestBody`'s own 6-overload MediaType-first `create` family (3 byte[]-taking + 2 non-byte[])
resolve and execute via real scalac + real JVM.

---

## SC3 — concrete and final methods are non-abstract in derived TASTY

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Concrete methods with real default bodies, and `final` methods, are
emitted as non-abstract in derived TASTY, confirmed via bytecode inspection (`javap`-style) of the derived
class showing the flag matches the real compiled bytecode, plus a real Scala subclass compiling without
being forced to reimplement them."

**Half 1 — `javap`-style bytecode inspection** (`evidence/32-01-fixture-javap.txt`, real `javap -p` of the
compiled synthetic `AbstractBody` fixture, quoted verbatim):

```
public abstract class kettle.requestbody.AbstractBody {
  private final java.lang.String tag;
  private final java.lang.String derivedLabel;
  public kettle.requestbody.AbstractBody(java.lang.String);
  public final java.lang.String getTag();
  public abstract java.lang.String contentTypeLike();
  public abstract void writeToLike(java.lang.StringBuilder);
  public abstract java.lang.String getKindLike();
  public long contentLengthLike();          <- NOT abstract, NOT final in the real bytecode
  public boolean isDuplexLike();            <- NOT abstract, NOT final in the real bytecode
  public boolean isOneShotLike();           <- NOT abstract, NOT final in the real bytecode
  public final java.lang.String sha256Like();   <- FINAL in the real bytecode
  public final java.lang.String getDerivedLabel();
}
```

### Why javap alone would not have proven this

32-RESEARCH.md § "Don't Hand-Roll" row 3 (quoted verbatim): "`javap -p` against the real derived classfile is
necessary but NOT sufficient (classfile bytecode is IGNORED by dotc once a `TASTY` attribute is present) —
the real oracle is a REAL scalac subclass-compile probe... `javap` alone would have missed this bug entirely,
since the real compiled `.class` bytecode is completely correct (real kotlinc output) — the corruption is
TASTY-only, invisible to `javap`." Real dotc's `TreeUnpickler.normalizeFlags` (`dotty/tools/dotc/core/tasty/
TreeUnpickler.scala:515-521`) computes the `Deferred` (abstract) flag purely from rhs (body) absence for any
term member outside the narrow `Param|ParamAccessor` exemption — dotc reads TASTY, never the classfile's own
`ACC_ABSTRACT`, once TASTY exists. A test that stopped at `javap` alone would have PASSED even with the
false-abstract TASTY bug fully present. This is why the real subclass-compile probe below is the
LOAD-BEARING half of SC3, not a formality.

**Half 2 — the real Scala subclass-compile probe** (`RequestBodyFixtureTest` method `a Scala subclass
implements only the genuinely abstract members`, `evidence/32-05-rung3-all-sc-scala-3.8.4.txt`): a real Scala
3.8.4 subclass overriding ONLY the three genuinely-abstract members (`contentTypeLike()`, `writeToLike(...)`,
`kindLike`) compiles `-Werror` clean (`result.success = true`) with ZERO of the six concrete members
(`contentLengthLike`, `isDuplexLike`, `isOneShotLike`, `sha256Like`, `tag`, `derivedLabel`) wrongly listed as
unimplemented, and executes on a real JVM. Literal executed value (assertEquals, PASSED):

```
text/plain|-1|false|false|sha256:t1|t1|label:t1|k
```

**Anti-vacuity method** (`RequestBodyFixtureTest` method `a Scala subclass that omits a genuinely abstract
member is still rejected`): a subclass that OMITS the genuinely-abstract `kindLike` is STILL REJECTED
(`result.success = false`, output names `kindLike`) — proving the fix did not over-broaden to make
genuinely-abstract members concrete too.

**The fix covers PROPERTIES as well as methods** (the `valDef()` half, 32-RESEARCH.md Open Question 3):
`tag` (a plain-class constructor `val`) and `derivedLabel` (a class-body `val`) are the two members that
prove it — both were wrongly listed as unimplemented pre-fix (`32-01-SUMMARY.md`'s pre-fix "needs to be
abstract" block: `val derivedLabel: String = ???`, `val tag: String = ???`) and are correctly absent
post-fix. **Real `okhttp3.RequestBody` could not have proven this half**: `RequestBodyConsumerProofTest`
method 1's ASM measurement confirms `RequestBody non-static non-synthetic instance fields = []` — the real
library declares ZERO properties. `AbstractFlagGroundTruthTest` (`kettle-tasty-emitter`, 13 tests) is the
emitter's own direct mechanical proof that `valDef()`'s placeholder-rhs/ABSTRACT-flag logic is exercised
identically to `defDef()`'s, independent of any real-library gap in coverage.

**SC3: PROVEN.** Both halves hold: `javap`-style inspection confirms the real compiled bytecode's own
abstract/final flags (which were always correct — the bug was TASTY-only, invisible to `javap`); the real
Scala subclass compiles without being forced to reimplement the concrete members, AND still correctly
rejects a subclass omitting a genuinely-abstract one; the property half (`valDef()`) is proven by the
synthetic fixture since the real library offers no property to test against.

---

## SC4 — real, unmodified okhttp-jvm's `RequestBody` companion

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Real, unmodified `com.squareup.okhttp3:okhttp-jvm`'s `RequestBody`
companion — a dozen-plus overloaded `create(...)` factories including several taking `byte[]` — derives such
that every overload resolves and is callable, and `contentLength()`/`isDuplex()`/`isOneShot()`/`sha256()`
are confirmed non-abstract matching real `javap` output against the real class, via a real scalac compile +
real JVM execution."

**Re-measured real `okhttp3.RequestBody$Companion` `create` overload surface** (`RequestBodyConsumerProofTest`
method 1, real ASM bytecode measurement against the real, unmodified `okhttp-jvm:5.5.0` jar — re-measured,
not merely quoted from research):

```
MEASURED create overloads = 15
MEASURED create overloads taking byte[] ([B) = 7
MEASURED create$default bridges = 7   (32-RESEARCH.md transcribed "6 of them" — DISCREPANCY, real jar wins,
  recorded loudly rather than silently corrected; the 7th is the defaulted-parameter bridge for
  create(byte[], MediaType, int, int))
```

**Re-measured real `okhttp3.RequestBody` 6-method abstract/concrete/final table** (exact match to
32-RESEARCH.md's own transcription and to REQUIREMENTS.md ABSTRACT-02's verbatim claim):

```
contentType()Lokhttp3/MediaType;   abstract=true   final=false   (genuinely abstract — must STAY abstract)
writeTo(Lokio/BufferedSink;)V      abstract=true   final=false   (genuinely abstract — must STAY abstract)
contentLength()J                  abstract=false  final=false   (open, real body — non-abstract)
isDuplex()Z                       abstract=false  final=false   (open, real body — non-abstract)
isOneShot()Z                      abstract=false  final=false   (open, real body — non-abstract)
sha256()Lokio/ByteString;         abstract=false  final=true    (FINAL, real body — non-abstract)
RequestBody non-static non-synthetic instance fields = []  (ZERO properties)
```

**Compiled overload spellings and executed content-length string** (method 3, the 6 real, Kotlin-metadata-
visible, MediaType-first `create(contentType: MediaType?, ...)` overloads): `create(MediaType?, String)`,
`create(MediaType?, ByteString)`, `create(MediaType?, ByteArray)`, `create(MediaType?, ByteArray, Int)`,
`create(MediaType?, ByteArray, Int, Int)`, `create(MediaType?, File)`. Literal executed value (assertEquals,
PASSED):

```
5|5|5|5|5
```

**Bare-reference control** (method 4, `referencing RequestBody at all resolves`): PASSED. Literal executed
value: `okhttp3.RequestBody` — a bare `classOf[okhttp3.RequestBody].getName` resolves and executes, even
though the companion-reaching path has its own, now-fixed, overload-completion story.

### ABSTRACT-02's real-library half — how it is proven, and the blocker that reshaped it

A real Scala subclass of the real derived `okhttp3.RequestBody` **cannot** be the RED→GREEN bar — ANY
subclass (even a bare one with no overrides) fails first on `dotty.tools.dotc.core.UnpicklingError:
scala.MatchError: 162` reading `okhttp3/MediaType.tasty` (the `APPLIEDtpt`/162 A1 family — a
previously-unmeasured emission site, engine byte-identical to Phases 30/31, unambiguously pre-existing,
routed to v1.5; `okhttp3/Handshake` stayed absent from `RequestBody`'s closure as 32-CONTEXT.md predicted).
ABSTRACT-02's real-library proof is therefore carried by (a) `RequestBodyConsumerProofTest` method 1 — ASM
measurement of the real jar's actual abstract/concrete/final flags (the `javap`-side of ABSTRACT-02's own
wording, quoted above), and (b) `RequestBodyFixtureTest`'s `a Scala subclass implements only the genuinely
abstract members` — a real-scalac subclass of a real-`RequestBody`-shaped Kotlin fixture (no `MediaType` in
its closure), RED pre-32-04 / GREEN post-32-04. `RequestBodyConsumerProofTest` methods 5/6 PASS by pinning
the failure to *exactly* the `MediaType`/162 blocker with no `kotlin.type.*`/ByteArray conflation. **The
phase does not block on methods 5/6, and this gate document does not claim a real-okhttp `RequestBody`
subclass compiles** — ABSTRACT-02's real-library proof is via ASM measurement + the synthetic
`RequestBodyFixtureTest` subclass (NOT a real-okhttp subclass, blocked by the separate, routed-to-v1.5
`okhttp3.MediaType` finding).

**A note on the plan's own originally-anticipated literal.** 32-02-PLAN.md's own `<action>` originally
expected a real-okhttp subclass probe executing to `-1|false|false|true` (`contentLength()`/`isDuplex()`/
`isOneShot()` plus one more boolean signal). 32-02's own measurement found this literal is **not
producible against the real, unmodified jar** — the MediaType/162 blocker above pre-empts the subclass from
ever compiling, so no such execution ever happens. This is not a softened or fabricated result: the
literal is recorded here only to document that the plan's own originally-anticipated evidence shape was
superseded by the measured pinned-blocker-record design (32-02-SUMMARY.md § Deviations → Finding), exactly
as `-1|false|false|true` was intended to prove — non-abstractness of `contentLength()`/`isDuplex()`/
`isOneShot()` — which is instead proven by method 1's ASM measurement (the 6-method table, above) and by
`RequestBodyFixtureTest`'s synthetic subclass (`text/plain|-1|false|false|sha256:t1|t1|label:t1|k`, SC3).

### Exactly two members remain genuinely abstract

`contentType()` and `writeTo(...)`. `RequestBodyFixtureTest`'s anti-vacuity method (the synthetic fixture's
own `a Scala subclass that omits a genuinely abstract member is still rejected`) proves a subclass omitting
a genuinely-abstract member is still REJECTED — "nothing more, nothing less" is mechanically enforced on the
synthetic bar, not asserted. `RequestBodyConsumerProofTest` method 6 (the real-okhttp bare-subclass anti-
vacuity/non-conflation guard) independently confirms a bare, override-free subclass of the real
`okhttp3.RequestBody` fails identically with zero `kotlin.type.*` conflation, for exactly the MediaType/162
reason.

**SC4: PROVEN**, with the load-bearing evidence composed across two test files exactly as 32-02's own
Deviations record specifies: every Kettle-derivable `create(...)` overload (6 of the real jar's 15 methods
named `create`, all Kotlin-metadata-visible; the other 9 are JVM-only `toRequestBody`/`asRequestBody`
extension-function bridges never declared `create` in Kotlin metadata) resolves and is callable via real
scalac + real JVM execution (`5|5|5|5|5`); `contentLength()`/`isDuplex()`/`isOneShot()`/`sha256()` are
confirmed non-abstract matching real, re-measured ASM/`javap`-equivalent output against the real, unmodified
class; and the "real Scala subclass compiling" half of ABSTRACT-02's own bar is proven against the synthetic
`AbstractBody` fixture (SC3, above) because the real-library subclass path is pre-empted by a pre-existing,
unrelated, already-routed-to-v1.5 defect this plan does not fix and is not required to fix.

---

## Dependency-scoped gate — first use of the v1.4 rule

**The rule, verbatim** (ROADMAP.md § "Cross-cutting rules for every v1.4 phase"): *"Module scope: run
`:test` for the module(s) this phase edited `src/main` in + their build-graph reverse-dependencies +
`kettle-testkit`; a module the frozen-boundary proof shows byte-unchanged AND with no changed dependency may
be skipped, and `GATE-EVIDENCE.md` must list exactly which suites ran / were skipped and why. Matrix scope:
scalac-version-sensitive suites (anything invoking the real Scala oracle — `kettle-testkit` consumer-proof /
oracle tests, `kettle-consumer`) run on BOTH legs (3.3.8 + 3.8.4) sequentially; pure Kettle-output unit
suites (`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` golden-byte + tree-shape tests, no scalac
invocation) run ONCE on the default leg."*

Phase 32 is the **first phase in this project's history** to apply this rule (Phase 31 kept the full
blanket both-legs gate). Phase 33 is the rule's second and last user.

### Measured basis (32-02, `evidence/32-02-gate-scope.txt`)

Raw `grep -c scalaOracle`/`grep -c scalaTestVersion` proof, per module's `build.gradle.kts`:

```
kettle-model              scalaOracle 0   scalaTestVersion 0
kettle-mapper             scalaOracle 0   scalaTestVersion 0
kettle-tasty-emitter      scalaOracle 7   scalaTestVersion 8
kettle-metadata-frontend  scalaOracle 0   scalaTestVersion 0
kettle-compiler-plugin    scalaOracle 7   scalaTestVersion 7
kettle-consumer           scalaOracle 0   scalaTestVersion 0
kettle-consumer-support   scalaOracle 0   scalaTestVersion 0
kettle-testkit            scalaOracle 7   scalaTestVersion 8
```

### Correction to 32-VALIDATION.md's stated assumption

32-VALIDATION.md § "Dependency-Scoped Gate — how it applies to THIS phase" already carried a
planner-flagged CORRECTION note stating `kettle-tasty-emitter` "DOES resolve the Scala oracle (~7
`scalaOracle` refs)". 32-02's raw measurement CONFIRMS that correction with proof:
`kettle-tasty-emitter/build.gradle.kts`'s `grep -c scalaOracle` == 7, NOT 0. Therefore
`kettle-tasty-emitter:test` is NOT "pure Kettle-output, no scalac invoked" — its `*GroundTruthTest` suites
(`EnumGroundTruthTest`, `CaseClassGroundTruthTest`, `AbstractFlagGroundTruthTest`, and siblings) compile real
Scala with real scalac and compare — and it runs on BOTH matrix legs, alongside `kettle-testkit` and
`kettle-compiler-plugin`. A SECOND correction: the rule text's own parenthetical names `kettle-consumer` as
scalac-invoking; MEASURED `kettle-consumer` resolves 0 `scalaOracle` refs and invokes no scalac — it is
DEFAULT-LEG-ONLY. 32-VALIDATION.md is an approved, dated artifact and was NOT edited; this gate document
carries the corrected table.

### Per-module table

| Module | Legs run | Reason | Result |
|---|---|---|---|
| `kettle-model` | DEFAULT LEG ONLY (3.8.4) | 0 `scalaOracle` refs — pure Kettle-output unit suite, no scalac invoked | 7 classes / 135 tests / 0 fail |
| `kettle-mapper` | DEFAULT LEG ONLY (3.8.4) | 0 `scalaOracle` refs — pure Kettle-output unit suite, no scalac invoked | 19 classes / 233 tests / 0 fail |
| `kettle-tasty-emitter` | **BOTH LEGS** (3.8.4 + 3.3.8) | 7 `scalaOracle` refs — `*GroundTruthTest` suites compile real Scala and compare; output depends on the consumer's scalac version (correction to 32-VALIDATION.md's own stated assumption) | 3.8.4: 53c/437t/0f · 3.3.8: 53c/437t/0f |
| `kettle-metadata-frontend` | DEFAULT LEG ONLY (3.8.4) | 0 `scalaOracle` refs — pure metadata-extraction unit suite, no scalac invoked | 14 classes / 81 tests / 0 fail |
| `kettle-compiler-plugin` | **BOTH LEGS** (3.8.4 + 3.3.8) | 7 `scalaOracle` refs — consumer-proof / extension acceptance tests compile real Scala; output depends on the consumer's scalac version | 3.8.4: 77c/451t/0f · 3.3.8: 77c/451t/0f/3-skip |
| `kettle-consumer` | DEFAULT LEG ONLY (3.8.4) | 0 `scalaOracle` refs — drives `DerivedJarAssembler` but invokes NO scalac; pure Kettle-output (corrects the rule text's own parenthetical, which named `kettle-consumer` as scalac-invoking) | 6 classes / 33 tests / 0 fail |
| `kettle-consumer-support` | DEFAULT LEG ONLY (3.8.4) | 0 `scalaOracle` refs — standalone module, no scalac, no inter-module dependency on `kettle-model` | 2 classes / 19 tests / 0 fail |
| `kettle-testkit` | **BOTH LEGS** (3.8.4 + 3.3.8) | 7 `scalaOracle` refs — every `*ConsumerProofTest`/`*FixtureTest` compiles + executes real Scala; output depends on the consumer's scalac version | 3.8.4: 41c/203t/0f · 3.3.8: 41c/203t/0f |

**What the rule actually saved.** Because `kettle-model/src/main` is touched (the new `isAbstract` field),
its transitive reverse-dependency set is `{kettle-mapper, kettle-metadata-frontend, kettle-tasty-emitter,
kettle-consumer, kettle-compiler-plugin, kettle-testkit, kettle-gradle-plugin}` — every module except
`kettle-consumer-support`. **The module-scope half of the rule excludes almost nothing** (only
`kettle-consumer-support`, itself frozen and with no dependency on `kettle-model`). **The genuine saving is
the matrix-scope half**: five suites (`kettle-model`, `kettle-mapper`, `kettle-metadata-frontend`,
`kettle-consumer`, `kettle-consumer-support`) run ONCE instead of TWICE. `kettle-gradle-plugin` is a delivery
plugin (frozen all of v1.4) and is covered by the frozen-boundary byte-unchanged proof
(`evidence/32-06-frozen-boundary.txt`), not this gate.

### Both-legs results, commands, exit codes, per-module counts, delta vs Phase 31's baseline

Run **strictly sequentially** — the 3.3.8 leg started only after the 3.8.4 leg fully finished. Never two
Gradle invocations concurrently.

| leg | command | exit | result |
|---|---|---|---|
| **3.8.4** (default, all 8 modules) | `:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test :kettle-consumer:test :kettle-consumer-support:test :kettle-testkit:test :kettle-compiler-plugin:test --rerun-tasks` | 0 | `BUILD SUCCESSFUL in 21m 9s`, 67/67 actionable |
| **3.3.8** (LTS, 3 scalac-invoking modules) | `:kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks -PscalaTestVersion=3.3.8` | 0 | `BUILD SUCCESSFUL in 15m 30s`, 53/53 actionable |

**3.8.4 (all 8 modules):** 219 classes / 1592 tests / 0 failures / 0 errors / 0 skipped.
**3.3.8 (3 scalac-invoking modules):** 171 classes / 1091 tests / 0 failures / 0 errors / 3 skipped.

**Did the 3.3.8 skip set grow?** NO. Exactly 3 skips, all `dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest`
(`kettle-compiler-plugin`), Scala-version-gated (`@Enabled` only on the 3.8.x line) — the SAME pre-existing
suite Phase 30's `30-04-PLAN.md` and Phase 31's `31-06-PLAN.md` both recorded as their own 3.3.8-leg skip
baseline (`31-GATE-EVIDENCE.md`: "confirmed to be the SAME pre-existing suite as Phase 30's own 3-skip
baseline"). Phase 32 did not grow this set for a new reason.

**Delta vs Phase 31's own recorded both-legs baseline** (`31-GATE-EVIDENCE.md` § "Both-legs gate": 3.8.4 —
216 classes / 1529 tests / 0 failures; 3.3.8 — same + 3 pre-existing skips): +3 classes (`AbstractFlagGroundTruthTest`
[`kettle-tasty-emitter`], plus `RequestBodyFixtureTest` + `RequestBodyConsumerProofTest` [`kettle-testkit`] —
counted against Phase 31's OWN both-legs total since Phase 31 ran the full blanket gate; Phase 32's own
default-leg total of 219 classes additionally includes the five modules that here run once), significant
test-count growth (32-03's `Scala3TypeMappingTest` table coverage, 32-04's `KotlinToScala3MapperTest`/
`Scala3TreeTest` `isAbstract`-threading coverage, the new fixture/consumer-proof methods), 0 new failures on
either leg.

**Explicit pass record, both legs, the new Phase-32 scalac-invoking test classes:**

| Test class | Module | 3.8.4 | 3.3.8 |
|---|---|---|---|
| `RequestBodyFixtureTest` | `kettle-testkit` | 6/6 PASS | 6/6 PASS |
| `RequestBodyConsumerProofTest` | `kettle-testkit` | 6/6 PASS | 6/6 PASS |
| `AbstractFlagGroundTruthTest` | `kettle-tasty-emitter` | 13/13 PASS | 13/13 PASS |

`RequestBodyConsumerProofTest` 6/6 GREEN on the 3.3.8 leg is the exact test-class-and-leg combination the
prior run of this plan found genuinely RED (2 methods). This retry's from-scratch re-run confirms commit
`190bcc7`'s cross-leg diagnostic-wording fix holds.

**Gradle-plugin transform regression subset** (`evidence/32-06-gradle-plugin-regression.txt`, default leg
only): the identical ten-class `--tests` list 30-04/31-06 used, `dev.kettle.gradle.spike.*` excluded (same
reason those plans recorded). Exit 0, `BUILD SUCCESSFUL in 8m 13s`, **10 classes / 30 tests / 0 failures /
0 errors** — byte-identical result shape to Phase 31's own baseline run of the same ten classes.

---

## Golden-byte movement — an authorized, reasoned departure from Phase 31's bar

Phase 31 held a "zero golden-byte movement" bar because its change was **additive**: a new nested module
member appeared alongside byte-for-byte-unchanged existing output, so any movement at all would have been a
red flag. Phase 32 deliberately does NOT hold that bar, because its `defDef()`/`valDef()` change emits a
byte that was **never there before** for EVERY non-abstract member across the whole test suite — a real,
intentional, widespread byte-shape change, not a localized addition. Widespread movement is the CORRECT
expected outcome here, not a symptom; the risk this manages is that a single genuinely-unrelated regression
could hide inside a "lots of tests moved, that's expected" narrative if the movement were batch-accepted
rather than individually inspected.

`32-GOLDEN-MOVEMENT.md` is the full audit. Its `## Summary counts`, quoted verbatim:

```
Total moved assertions: 9
PLACEHOLDER_RHS_INSERTED: 9
ABSTRACT_FLAG_ADDED: 0
BOTH: 0
UNEXPECTED: 0
```

9 + 0 + 0 = 9, matching the entry count exactly. All 9 movements are in ONE file
(`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt`), all classified
`PLACEHOLDER_RHS_INSERTED` (neither `BOX_UNIT` nor `SOLO`, the two fixtures whose golden constants moved, has
any abstract member, so only the placeholder-rhs half of the fix is exercised).

**`## Uniformity check` closing statement**, quoted verbatim: "All 9 movements are explained by the same
one-byte insertion at the same structural position; zero scattered or inconsistent diffs."

**The three-site `UNITconst` grep** (`32-GOLDEN-MOVEMENT.md` § "Step B"), quoted verbatim:

```
$ grep -n 'UNITconst' kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
541:        // reads (name -> params -> tpt -> rhs (MAY be empty) -> modifiers). It is a single `UNITconst` byte
561:                    buffer { it.writeByte(TastyFormat.UNITconst()) }
627:     * The placeholder (`TastyFormat.UNITconst()`, a single byte, no length framing) is written strictly
645:                    if (!value.isAbstract) it.writeByte(TastyFormat.UNITconst())
682:                buffer { it.writeByte(TastyFormat.UNITconst()) } +
```

Three actual write sites (561 `defDef()`, 645 `valDef()`, 682 `mutableSetterDefDef()`); two KDoc prose
mentions (541, 627) that write nothing — confirmed by reading all five matched lines individually, not by
trusting the grep count alone (a measured shell-collision quirk: `grep -c 'TastyFormat.UNITconst()'` returns
4, not 3, because line 627's KDoc happens to also quote that exact substring in backticked prose — recorded,
not silently reconciled, per `32-GOLDEN-MOVEMENT.md`'s own "measured quirk" note).

**`## Not moved (and why that matters)` list**, quoted (condensed): `caseAccessor` (a `data class`'s
constructor accessor, TASTY `PARAM` tag — `normalizeFlags`' `tag != PARAM` guard structurally exempts it
regardless of any flags byte), `enumCaseValDef` (an enum case's companion `val` — has no `isAbstract` fact at
all, deliberately untouched, routed to v1.5), `moduleValue` (a companion object's own VALDEF — already
writes a real `constructorApply` initializer, so its rhs was never empty), and both constructor DEFDEF
writers (`primaryConstructor`, `moduleConstructor` — constructor-named, structurally exempt from
`normalizeFlags`' `!name.isConstructorName` guard). `AbstractFlagGroundTruthTest`'s own byte-equality guards
(13 tests) mechanically re-prove all five stay untouched — if any had moved, it would have been `UNEXPECTED`
and stopped the plan. None did.

**No assertion was weakened and every movement was individually inspected, not batch-accepted.** Both
literal byte-array diffs (`GOLDEN_BOX_ASTS` 86→88 bytes, `SOLO_PRE_ENUM_ASTS` 72→73 bytes) were decoded with
`AstDecoder` and compared node-by-node, never eyeballed — `32-GOLDEN-MOVEMENT.md` § "Uniformity check" shows
the full before/after node trees for both.

---

## Cross-phase interaction with Phase 30's KettlePadding fix

`evidence/32-04-padding-invariant-scala-3.8.4.txt`, quoted verbatim:

```
Total derived `.tasty` entries (SC4 denominator): 144 (unchanged from Phase 30's own recorded 144)
`.tasty` entries whose ASTs section ends on 0x09 (== TastyFormat.ABSTRACT):
  count = 3 (UNCHANGED from Phase 30's own recorded 3)
    okhttp3/WebSocketListener.tasty
    okhttp3/internal/concurrent/Task.tasty
    okhttp3/internal/dns/MemoryCache.tasty
DELTA versus Phase 30's recorded 3: +0
```

The explicit `ABSTRACT` flag half of Phase 32's fix (Open Question 2, KEPT — see Routed forward #3 below)
was NOT reverted; the count staying at 3 is explained by WHERE each `0x09` byte physically lands, not by the
flag's absence: `Scala3TreePickler.pickleClass`'s own pre-existing CLASS-level `ABSTRACT` write is written
AFTER the whole `template` in file order, so for `WebSocketListener`/`Task`/`MemoryCache` (each an abstract
Kotlin class with no companion/trailing annotation) it remains the genuinely LAST byte of the file
regardless of any new MEMBER-level `ABSTRACT` byte nested inside that same `template`. This plan's new byte
IS being written (indirect confirmation: the synthetic `AbstractNoCompanion.tasty` regression fixture's own
byte length moved 232 → 233, +1, measured during the same task's run) — it simply never lands at the
physical end of these three specific files, since any member-level flag byte is always strictly BEFORE the
class-level flags byte in file order.

`OkHttpConsumerProofTest`'s own "every derived tasty ... carries the trailing zero-length KettlePadding
section" method — unconditionally asserted over ALL 144 entries, not just the 3 named ones — PASSED: every
entry's own TASTY section list is exactly `[ASTs, KettlePadding]` with a zero-length trailing section, and
NO entry's physical final byte is `0x09`. Phase 30's fix (the unconditional trailing zero-length
`KettlePadding` section) is what makes Phase 32's new member-level `ABSTRACT` byte safe, exactly as the
pre-existing class-level hazard was already made safe — measured, not assumed.

---

## Frozen boundary

`evidence/32-06-frozen-boundary.txt`, quoted verbatim.

**Anchor derivation (git-log-derived, never a hardcoded SHA):**

```
$ git log --format=%H --reverse -- .planning/phases/32-requestbody-fidelity-bytearray-abstract/ | head -1
d5a04963c799c6991d0943e55fa41690b37ebd1a   ("docs(32): phase context -- RequestBody Fidelity: ByteArray Overloads & Abstract/Concrete Flags")
$ git rev-parse d5a04963c799c6991d0943e55fa41690b37ebd1a^
9a28460da1542274600cdae3d266c86f41e556ae   ("docs(31): verification PASSED (3/3 SCs) -- independent re-check of gate evidence")
```

**Anchor: `9a28460da1542274600cdae3d266c86f41e556ae`** — the parent of Phase 32's own first commit.

**CHECK 1 — the eight frozen `src/main` paths (five delivery-layer modules + `kettle-metadata-frontend` +
`kettle-compiler-plugin/src/main` + `kettle-testkit/src/main`) must show an empty diff:**

```
$ git diff --stat 9a28460da..HEAD -- \
    kettle-consumer/src/main kettle-consumer-support/src/main kettle-gradle-plugin/src/main \
    kettle-sbt-plugin/src/main kettle-mill-plugin/src/main kettle-metadata-frontend/src/main \
    kettle-compiler-plugin/src/main kettle-testkit/src/main
(no output)
```

Byte-unchanged across the WHOLE phase (32-01 through this closing plan, including commit `190bcc7`'s
diagnostic-wording fix, which touched only `kettle-testkit/src/test`). `kettle-testkit/src/test` DOES carry
real, authorized changes this phase (`RequestBodyFixtureTest.kt`, `RequestBodyConsumerProofTest.kt`,
`RequestBodyEvidence.kt`, and `190bcc7`'s fix) — this check is deliberately scoped to `src/main` only, per
this plan's own instruction, not to the whole `kettle-testkit` module.

**CHECK 2 — the three engine modules 32-CONTEXT.md's own conditional clause put IN scope
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`) list EXACTLY the files 32-03/32-04 changed:**

```
$ git diff --stat 9a28460da..HEAD -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main
 kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt              | 11 +++
 kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt                 | 66 +++++++++++++++++++
 kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt                   | 38 +++++++++++
 kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt  | 73 +++++++++++++++++++++-
 4 files changed, 187 insertions(+), 1 deletion(-)
```

**CHECK 3 — belt-and-braces, a global since-anchor `src/main` sweep lists EXACTLY those same four files:**

```
$ git diff --name-only 9a28460da..HEAD -- '*/src/main/*'
kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
```

**Named file by file, exactly three modules, four real content files:**

- **`kettle-model`** (1 file): `Scala3Tree.kt` (32-04 — `isAbstract: Boolean = false` added to
  `Scala3DefDef` and `Scala3ValDef`), +38/-0.
- **`kettle-mapper`** (2 files): `Scala3TypeMapping.kt` (32-03 — the 8-entry `PRIMITIVE_ARRAY_ELEMENTS`
  table + one `toScala3` lookup line), +66/-0; `KotlinToScala3Mapper.kt` (32-04 — `isAbstract` threaded into
  `mapFunction`'s `Scala3DefDef(...)` and `mapProperty`'s `Scala3ValDef(...)` construction), +11/-0.
- **`kettle-tasty-emitter`** (1 file): `Scala3TreePickler.kt` (32-04 — conditional placeholder-rhs writes in
  `defDef()`/`valDef()`, unconditional in `mutableSetterDefDef()`, plus the explicit `ABSTRACT` flag writes
  kept per the `-Ycheck:all` A/B measurement), +73/-1.

Exactly matches 32-CONTEXT.md's own conditional-scope prediction: `kettle-mapper`/`kettle-tasty-emitter`
near-certain; `kettle-model` confirmed needed (not assumed) by 32-RESEARCH.md's own measurement;
`kettle-metadata-frontend` confirmed NOT needed by the same measurement.

---

## Deviations

### 1. `kettle-model/src/main` was unfrozen

32-CONTEXT.md's "Frozen boundary this phase" said `kettle-model` was "unlikely to need a change... but
confirm rather than assume." 32-RESEARCH.md confirmed it DOES (the new `isAbstract` field on
`Scala3DefDef`/`Scala3ValDef`, since `KFunctionDecl`/`KPropertyDecl` already carried the fact but Kettle's
own Scala-side intermediate did not). Cited authorization: ROADMAP.md § "Cross-cutting rules for every v1.4
phase" — "Frozen-engine boundary LIFTED, precisely scoped" names all four engine modules
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`) as in scope this
milestone.

### 2. `kettle-metadata-frontend/src/main` was NOT touched

32-CONTEXT.md listed `kettle-metadata-frontend/src/main` as conditionally in scope ("IN SCOPE ONLY IF
research shows the concrete/abstract/final fact ... is missing/wrong at EXTRACTION time"). 32-RESEARCH.md
measured `isAbstract` as already correctly extracted at BOTH front ends
(`kettle-metadata-frontend/MetadataMemberExtractor.kt` and `kettle-compiler-plugin/IrModuleExtractor.kt`) —
a narrowing, recorded rather than assumed. `evidence/32-06-frozen-boundary.txt` CHECK 1 confirms
`kettle-metadata-frontend/src/main` is byte-unchanged across the whole phase.

### 3. The golden-byte-movement bar differs from Phase 31's

Cross-reference the `## Golden-byte movement` section above — a deliberate, authorized, individually-
inspected departure (widened byte shape, not a localized addition), not an oversight.

### 4. The Gradle-plugin regression subset excluded `dev.kettle.gradle.spike.*`

Same reason 30-04 and 31-06 recorded: the sbt/Mill/scala-cli real-subprocess suite takes hours of real
external-tool runtime and carries the known Phase-26-owned `ExternalLauncher.launch()`
stream-read-before-`waitFor` hang (`27-GATE-EVIDENCE.md` §6). `kettle-gradle-plugin/src/main` is byte-frozen
this whole phase (frozen-boundary check above), so a `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
change cannot regress the spike suite specifically.

### 5. The cross-leg MediaType diagnostic-wording test-assertion fix (`190bcc7`)

**Recorded here for transparency, even though it is not a "routed forward" finding — it is already
resolved, discovered and fixed during this phase's closing.** A prior run of this closing plan hit a genuine
RED on the Scala 3.3.8 leg in `RequestBodyConsumerProofTest` (methods 5/6, the "MediaType blocker"
pinning assertions). The assertions string-matched only `"okhttp3/MediaType.tasty"` — 3.8.4's own diagnostic
wording for the same underlying `scala.MatchError: 162` entry. Real dotc 3.3.8 names the identical
underlying entry `"okhttp3/MediaType.class"` instead — the SAME cross-version diagnostic-wording phenomenon
already documented for Phase 30's `Handshake` finding (`30-GATE-EVIDENCE.md` § 7 notes 3.8.4 routes via
`Handshake.tasty`, 3.3.8 via `Handshake.class`, for the identical `162` crash). This was the FIRST time
`RequestBodyConsumerProofTest` ran on the 3.3.8 leg (32-02 measured/ran it default-leg-only during Wave 0,
by design — the RED-by-design workflow). The prior run of this plan correctly STOPPED without fixing
anything (per its own ZERO CODE CHANGES constraint) and reported the finding. The orchestrator broadened the
match to accept either suffix (commit `190bcc7`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/
RequestBodyConsumerProofTest.kt`, +8/-2 lines) and verified real-green on BOTH legs (6/6 each) before handing
this plan back for the clean re-run this document reports. **Not a regression, not a new engine gap** — a
too-narrow test assertion, exposed because this was the first time that test class ran against the 3.3.8
leg. This gate's own from-scratch re-run of both legs (`evidence/32-06-gate-scala-3.8.4.txt`,
`evidence/32-06-gate-scala-3.3.8.txt`) confirms `RequestBodyConsumerProofTest` 6/6 GREEN on both legs against
the fixed commit.

---

## Routed forward (NOT fixed here)

### 0. `okhttp3.MediaType`'s `APPLIEDtpt`/162 crash → v1.5

Found by 32-02. ANY Scala subclass of the real derived `okhttp3.RequestBody` fails to read
`okhttp3/MediaType.tasty` (3.8.4) / `okhttp3/MediaType.class` (3.3.8, same underlying entry, different
diagnostic wording — see Deviations #5) with `scala.MatchError: 162` before reaching the abstract-member
check. It is a previously-unmeasured emission site of the SAME `APPLIEDtpt`/162 A1 generics family already
carrying Phase 30's `Handshake` and Phase 31's `Wildcard`/`Lens` (engine byte-identical to those milestones —
unambiguously pre-existing, not a sixth v1.4 gap). Same handling as `Wildcard`: recorded-not-asserted
(`RequestBodyConsumerProofTest` methods 5/6 pin it exactly, on both legs). Already added to
`.planning/research/post-v1.4-candidates.md` § Thread 2 and `unsupported-construct-triage.md` § A1 by the
orchestrator — cited here, not re-derived. ABSTRACT-02's real-library proof is consequently the ASM
measurement + the synthetic-fixture subclass (see SC4 above), not a real-okhttp subclass.

### 1. Generic `kotlin.Array<T>` → v1.5

32-RESEARCH.md Open Question 1. Not named by BYTEARRAY-01/02's text; ROADMAP's "no speculative
gap-hunting" rule; and the genuinely unmeasured design question (a recursive `KTypeRef` element, plus
nullability/boxing, variance and the `[Ljava/lang/Object;`-vs-`[Ljava/lang/String;` erasure choice) — the
only non-HIGH (MEDIUM) confidence claim in 32-RESEARCH.md. Pinned, not fixed, by a named test in
`Scala3TypeMappingTest.kt` (`generic kotlin Array is deliberately NOT primitive-array-mapped -- pinned,
routed to v1_5`).

### 2. `enumCaseValDef()`'s body-less enum-case VALDEF → v1.5

The same latent rhs-absence shape as ABSTRACT-01, but it carries no `isAbstract` fact (its input is a
`Scala3EnumCase`, not a `Scala3ValDef`), has no named requirement, and has no measured symptom (enum-case
singletons are never subclassed). Deliberately not folded into the fix, per the same no-speculative-
gap-hunting rule.

### 3. Open Question 2 — the explicit `ABSTRACT` flag

**Verdict: KEPT.** `evidence/32-04-ycheck-probe-scala-3.8.4.txt`: a real `-Ycheck:all` A/B measurement
(Leg A: explicit flag present, the code as committed; Leg B: the flag-write lines temporarily commented out,
placeholder-rhs halves untouched in both legs) produced BYTE-IDENTICAL diagnostic output — zero errors, zero
warnings, the same 22-line phase trace, in both legs. The pre-specified revert criterion ("any diagnostic
present in Leg A absent in Leg B") was NOT met, so the flag stays, per 32-RESEARCH.md's own recommendation:
symmetry with `pickleClass`'s own class-level write, removing doubt about which mechanism is load-bearing.
The decision was made against a criterion pre-specified before the measurement, not rationalised after it.

---

## Evidence index

| Evidence file | What it proves |
|---|---|
| `evidence/32-01-fixture-javap.txt` | `javap`-confirmed real bytecode signature for all three synthetic fixture shapes (ByteBody, AllArrays, AbstractBody) |
| `evidence/32-01-fixture-red-scala-3.8.4.txt` | pre-fix synthetic-fixture derivation report + RED evidence for both root causes |
| `evidence/32-01-fixture-{bytebody-overloads,bytebody-clean-control,all-primitive-arrays,abstract-subclass,abstract-subclass-anti-vacuity,shape-guard}-scala-{3.8.4,3.3.8}.txt` | per-method RequestBodyEvidence recordings, both legs (3.3.8 versions first produced by this closing plan's gate run) |
| `evidence/32-02-okhttp-red-scala-3.8.4.txt` | pre-fix real-okhttp derivation report + RED evidence for BYTEARRAY-02 |
| `evidence/32-02-okhttp-{surface-measurement,derivation,create-cluster,ref-control,abstract-subclass,abstract-anti-vacuity}-scala-{3.8.4,3.3.8}.txt` | per-method RequestBodyConsumerProofTest evidence, both legs |
| `evidence/32-02-prefix-baseline.txt` | pre-fix 7-module engine baseline (177c/1338t/0f, default leg) — 32-05's golden-byte-movement diff target |
| `evidence/32-02-gate-scope.txt` | the MEASURED dependency-scoped gate split (`grep -c scalaOracle` per module) this gate document's table is built from |
| `evidence/32-03-bytearray-green-scala-3.8.4.txt` | BYTEARRAY-01/02's full rung-3 post-fix measurement: literal executed values, byte-level name-table proof, BEFORE/AFTER `skipped` comparison |
| `evidence/32-04-ycheck-probe-scala-3.8.4.txt` | Open Question 2's A/B `-Ycheck:all` measurement — KEPT verdict |
| `evidence/32-04-padding-invariant-scala-3.8.4.txt` | Phase 30's `[ASTs, KettlePadding]` invariant re-proven under the widened ABSTRACT-byte surface |
| `evidence/32-05-postfix-full-suite-scala-3.8.4.txt` | both full-suite runs (RED then GREEN), per-module counts, delta-vs-baseline table |
| `evidence/32-05-rung3-all-sc-scala-3.8.4.txt` | all four SC sections at rung 3, twelve per-method verdicts, four carry-forward findings |
| `evidence/32-06-gate-scala-3.8.4.txt` | this closing plan's default-leg gate, all 8 modules, 219c/1592t/0f |
| `evidence/32-06-gate-scala-3.3.8.txt` | this closing plan's LTS-leg gate, 3 scalac-invoking modules, 171c/1091t/0f/3-skip, plus the 5-suite once-only table |
| `evidence/32-06-gradle-plugin-regression.txt` | Gradle-transform subset, default leg, 10c/30t/0f |
| `evidence/32-06-frozen-boundary.txt` | git-log-derived anchor `9a28460da`; eight frozen paths empty diff; four changed engine files named |
| `32-GOLDEN-MOVEMENT.md` | the complete golden-byte-movement audit: 9 entries, all `PLACEHOLDER_RHS_INSERTED`, `UNEXPECTED: 0` |

---

## Summary

- **SC1 — a `kotlin.ByteArray` parameter derives to a resolvable reference — PASS.** `s:hello|b:3|i:4`
  (three-overload cluster); `1|2|3|4|5|6|7|8` (all eight primitive-array types); byte-level name-table proof.
- **SC2 — every overload of a poisoned method name is callable again — PASS.** `s:hello` (clean overload,
  alone); `5|5|5|5|5` (real okhttp's own 6-overload cluster). No sibling-overload protection logic needed —
  real dotc semantics do the right thing once every candidate resolves.
- **SC3 — concrete and final methods are non-abstract in derived TASTY — PASS.** `javap`-side confirms real
  bytecode was always correct (the bug was TASTY-only); real subclass compiles clean:
  `text/plain|-1|false|false|sha256:t1|t1|label:t1|k`; anti-vacuity guard still rejects a genuinely-abstract
  omission; property half (`valDef()`) proven since real `RequestBody` has zero properties to test against.
- **SC4 — real, unmodified okhttp-jvm's `RequestBody` — PASS.** 15 `create` overloads / 7 taking `byte[]` /
  7 `create$default` bridges (real jar corrects research's "6"); 6-method abstractness table exact match;
  `5|5|5|5|5` executed. Real-library subclass proof pre-empted by the pre-existing `okhttp3.MediaType`
  `162` crash, routed to v1.5 — carried instead by ASM measurement + the synthetic fixture subclass.
- **Dependency-scoped gate — green, first use of the v1.4 rule.** All 8 modules default leg (219c/1592t/0f);
  3 scalac-invoking modules both legs (3.3.8: 171c/1091t/0f/3-skip, unchanged skip reason); Gradle-transform
  subset (10c/30t/0f). Genuine saving: 5 suites run once instead of twice (matrix-scope half); module-scope
  half excludes almost nothing since `kettle-model` is touched.
- **Golden-byte movement — inspected, uniform, authorized departure.** 9 entries, all
  `PLACEHOLDER_RHS_INSERTED`, `UNEXPECTED: 0`, mechanically decoded and diffed, no assertion weakened.
- **Cross-phase interaction with Phase 30 — measured, not assumed.** 0x09-terminated count unchanged at 3
  (delta +0); explained by class-level-vs-member-level flag ordering, confirmed by an independent +1-byte
  measurement on the synthetic fixture.
- **Frozen boundary — held.** Only `kettle-model` (1 file), `kettle-mapper` (2 files), and
  `kettle-tasty-emitter` (1 file) changed among all nine modules' `src/main`, proven against git-log-derived
  anchor `9a28460da`; five delivery-layer modules + `kettle-metadata-frontend` + `kettle-compiler-plugin` +
  `kettle-testkit` — empty diff.
- **Five findings routed/recorded**, not silently absorbed: `okhttp3.MediaType`'s `APPLIEDtpt`/162 (v1.5,
  A1 family), generic `kotlin.Array<T>` (v1.5), `enumCaseValDef()` (v1.5), Open Question 2's KEPT verdict,
  and the cross-leg MediaType diagnostic-wording test-assertion fix (`190bcc7`, already resolved — recorded
  as a deviation for transparency, not a routed-forward finding).
- **BYTEARRAY-01/02 and ABSTRACT-01/02 are the ONLY requirement IDs Phase 32 ticks** — see the
  `REQUIREMENTS.md` edit in 32-06's Task 3.
