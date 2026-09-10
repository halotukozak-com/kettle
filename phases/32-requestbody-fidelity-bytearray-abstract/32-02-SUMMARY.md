---
phase: 32-requestbody-fidelity-bytearray-abstract
plan: 02
subsystem: testing
tags: [kotlin, scala3, tasty, bytearray, abstract-flags, okhttp, requestbody, kettle-testkit, consumer-proof, dependency-scoped-gate]

requires:
  - phase: 32-requestbody-fidelity-bytearray-abstract
    plan: 01
    provides: "requestBodyFixture source set + RequestBodyEvidence recorder + okhttpProbe reuse wiring + RequestBodyFixtureTest (the SYNTHETIC half this plan's real-library half pairs with)"
  - phase: 30-corrupted-classfile-root-cause-fix
    provides: "okhttpProbe configuration (reused VERBATIM -- no edit), DerivedTastyInspector, OkHttpConsumerProofTest record-before-assert + sibling-file pattern"
  - phase: 31-data-object-derivation
    provides: "Http4kConsumerProofTest -- the second-phase-real-library-proof-coexisting-with-Phase-30 pattern; the Wildcard APPLIEDtpt/162 record-not-fix precedent"
provides:
  - "RequestBodyConsumerProofTest -- the REAL-LIBRARY half of ROADMAP Phase 32 SC4, driving the real unmodified okhttp-jvm:5.5.0 through the real DerivedJarAssembler; 6 @Test, 1 RED (m3, BYTEARRAY-02), 5 GREEN"
  - "RE-MEASURED real okhttp3.RequestBody surface (ASM): 15 create overloads / 7 taking byte[] (both MATCH research) / 7 create$default bridges (research said 6 -- minor miss); the 6-method abstract/concrete/final table (EXACT match); zero properties"
  - "MEASURED pre-fix engine baseline for the 7 gate-relevant modules (177 classes / 1338 tests / 0 fail / 0 err / 0 skip, default leg, exit 0) -- 32-05's golden-byte-movement diff target"
  - "MEASURED dependency-scoped gate split: BOTH LEGS = kettle-tasty-emitter / kettle-compiler-plugin / kettle-testkit; DEFAULT LEG ONLY = kettle-model / kettle-mapper / kettle-metadata-frontend / kettle-consumer / kettle-consumer-support"
  - "FINDING: okhttp3.MediaType hits the pre-existing APPLIEDtpt/162 (A1 family) -- blocks the ABSTRACT-02 real-library subclass proof; routed to v1.5; carried in v1.4 by the synthetic RequestBodyFixtureTest + m1's ASM measurement"
affects: [32-03, 32-04, 32-05, 32-06]

tech-stack:
  added: []
  patterns:
    - "sibling real-library consumer-proof file (RequestBodyConsumerProofTest) coexisting with Phase 30's frozen OkHttpConsumerProofTest without touching it -- same pattern Http4kConsumerProofTest established in Phase 31"
    - "the test RE-MEASURES the real library's own bytecode surface with ASM before asserting against it, so the bar cannot go vacuous if the library's shape changes"
    - "pre-existing out-of-scope APPLIEDtpt/162 defect on a class in the reachable closure: RECORD it, PIN its exact signature, route to v1.5, carry the requirement's proof elsewhere (Wildcard precedent, 31-02)"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-okhttp-red-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-okhttp-surface-measurement-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-okhttp-derivation-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-okhttp-create-cluster-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-okhttp-ref-control-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-okhttp-abstract-subclass-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-okhttp-abstract-anti-vacuity-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-prefix-baseline.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-02-gate-scope.txt
  modified: []

key-decisions:
  - "methods 5 & 6 re-cast from `RED-then-GREEN abstract-subclass probe` to `pinned-blocker records` -- ANY Scala subclass of the real okhttp3.RequestBody is pre-empted by the pre-existing okhttp3.MediaType APPLIEDtpt/162, which 32-04 does not fix. The plan's method-5/6 design was infeasible against real okhttp; this is the Wildcard (31-02) precedent applied."
  - "createDefault bridge count asserted at the MEASURED 7, not research's transcribed 6 (15 create / 7 byte[] both MATCH -- the load-bearing numbers)"
  - "method 3 passes MediaType as bare `null` (never selects a member on it) so its RED is a CLEAN `kotlin.type.ByteArray` with zero MediaType/162 conflation"
  - "method 4 (bare RequestBody type reference) PASSES -- recorded as a measured refinement of BYTEARRAY-01, not a silent softening"

patterns-established:
  - "RequestBodyConsumerProofTest: Phase 32's real-okhttp sibling of OkHttpConsumerProofTest / Http4kConsumerProofTest"

requirements-completed: []

duration: 3h
completed: 2026-09-10
---

# Phase 32 Plan 02: RequestBody Fidelity -- Wave-0 Real-Library Half Summary

**`RequestBodyConsumerProofTest` drives the real unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0` through the real `DerivedJarAssembler`, re-measuring the real jar's own `RequestBody` bytecode surface with ASM (15 `create` overloads / 7 taking `byte[]` -- both matching research; the 6-method abstract/concrete/final table -- exact match) and landing the BYTEARRAY half of ROADMAP SC4 RED for exactly `Cannot resolve reference to type kotlin.type.ByteArray`. The ABSTRACT half's real-library subclass proof turned out to be pre-empted by a pre-existing `okhttp3.MediaType` `APPLIEDtpt`/162 crash (the same A1 generics family as Phase 30's `Handshake` and Phase 31's `Wildcard`, a new emission site, routed to v1.5) -- so it is carried in v1.4 by the synthetic `RequestBodyFixtureTest` (32-01) plus this test's ASM flag measurement. Also captured: the pre-fix engine baseline (177 classes / 1338 tests / 0 fail, default leg) and the MEASURED dependency-scoped gate split.**

## Performance

- **Duration:** ~3 h (5 real okhttp derivation+compile cycles iterating the probe shapes around two pre-existing blockers; one 19-min engine baseline)
- **Tasks:** 2
- **Files created:** 10 (1 test, 9 evidence); 0 modified

## Task Commits

1. **Task 1: RequestBodyConsumerProofTest + roll-up + 6 per-method evidence** -- `557db7f` (test)
2. **Task 2: pre-fix engine baseline + MEASURED gate split** -- `f1d8a57` (test)
3. **Plan metadata:** _this commit_ (docs)

## VERBATIM: the six per-method verdicts

```
1. the real okhttp RequestBody surface still has the measured 15 create overloads and 6-method abstractness split   PASSED
2. the real okhttp-jvm jar derives and contains the RequestBody tasty entries                                       PASSED
3. every RequestBody create overload resolves and is callable                                                       FAILED  <- Wave-0 RED, BYTEARRAY-02
4. referencing RequestBody at all resolves                                                                          PASSED  <- measured refinement
5. a Scala subclass of the real RequestBody is blocked by the pre-existing okhttp3 MediaType APPLIEDtpt-162 crash    PASSED  <- pinned-blocker record
6. a bare subclass of the real RequestBody fails only on the MediaType blocker with no ByteArray conflation          PASSED  <- non-conflation guard
```

`./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.RequestBodyConsumerProofTest"` -> exit **1**, 1 failed (method 3).

Plan verification step 1 expected "exactly THREE failures (3,4,5), or TWO if method 4 passes". MEASURED: **ONE** failure -- both the method-4-passes refinement AND the method-5/6 re-cast (see Deviations) apply. Method 3 alone carries the Wave-0 RED.

## VERBATIM: RE-MEASURED real `okhttp3.RequestBody` surface (ASM, method 1)

| quantity | 32-RESEARCH.md transcription | MEASURED (real jar) | verdict |
|---|---|---|---|
| `RequestBody$Companion` `create` overloads | 15 | **15** | MATCH |
| ...of which take `byte[]` (`[B`) | 7 | **7** | MATCH |
| `create$default` bridges | "6 of them" | **7** | DISCREPANCY -- real jar wins; research prose omitted one byte[]-first defaulted overload's bridge |

```
okhttp3.RequestBody -- 6 methods (non-synthetic, non-<init>, instance):
  contentLength()J                  abstract=false  final=false     (open, real body   -- must stay NON-abstract)
  contentType()Lokhttp3/MediaType;  abstract=true   final=false     (genuinely abstract -- must STAY abstract)
  isDuplex()Z                       abstract=false  final=false     (open, real body   -- must stay NON-abstract)
  isOneShot()Z                      abstract=false  final=false     (open, real body   -- must stay NON-abstract)
  sha256()Lokio/ByteString;         abstract=false  final=true      (FINAL, real body  -- must stay NON-abstract)
  writeTo(Lokio/BufferedSink;)V     abstract=true   final=false     (genuinely abstract -- must STAY abstract)
RequestBody non-static non-synthetic instance fields: []   (ZERO properties)
```

The 6-method table is an **EXACT match** to 32-RESEARCH.md § "Real Library Investigation" and to REQUIREMENTS.md ABSTRACT-02's verbatim claim. Zero properties confirms the `valDef()` half of 32-04's fix is unprovable against the real library (provable only against 32-01's synthetic `AbstractBody`).

## VERBATIM: pre-fix real okhttp-jvm derivation report (method 2)

```
report: patched=130  created=0  alreadyAttributed=14  runtimeBacking.backed=186  runtimeBacking.skipped=261
frontEndDiagnostics.size = 26
skipped.size = 261
mapperUnsupported.size = 24
total .tasty entries in the derived jar = 144
RequestBody tasty entries present: okhttp3/RequestBody.tasty
  (NO separate okhttp3/RequestBody$Companion.tasty -- companion lives inside RequestBody.tasty,
   reached from Scala as `okhttp3.RequestBody.create(...)`, no `.Companion` selector.)
```

`skipped` shows the runtime-backing pass SEEING the same BYTEARRAY-01 defect the dotc unpickler sees -- one root cause, two symptoms:

```
kettle: okhttp3/RequestBody$.create expected
  okhttp3/RequestBody$Companion.create(Lokhttp3/MediaType;Lkotlin/ByteArray;II)Lokhttp3/RequestBody;
  but that host declares under 'create': [... create([BLokhttp3/MediaType;II) ..., create([B) ...]
  ^^^ Kettle emitted `Lkotlin/ByteArray;` (unresolvable class) where the real bytecode has `[B`.
```

## VERBATIM: root-caused RED signature 1 -- BYTEARRAY-02 (method 3)

Consumer source (companion reached as `okhttp3.RequestBody.create(...)`; MediaType passed as bare `null`):

```scala
object RequestBodyCreateConsumer {
  def run(): String = {
    val bs = Array[Byte](1, 2, 3, 4, 5)
    val a = okhttp3.RequestBody.create("hello", null)                          // non-byte[], String, 2-arg
    val b = okhttp3.RequestBody.create(okio.ByteString.encodeUtf8("world"), null) // non-byte[], ByteString, 2-arg
    val c = okhttp3.RequestBody.create(bs, null)                               // byte[], 2-arg
    val e = okhttp3.RequestBody.create(bs, null, 0, 5)                         // byte[], 4-arg
    val f = okhttp3.RequestBody.create(bs)                                     // byte[], 1-arg
    "" + a.contentLength() + "|" + b.contentLength() + "|" + c.contentLength() + "|" +
      e.contentLength() + "|" + f.contentLength()
  }
}
```

3 `byte[]`-taking overloads at arities 1 / 2 / 4, plus 2 non-`byte[]` ones. `result.success = false`, **5 errors, ALL FIVE verbatim:**

```
Cannot resolve reference to type kotlin.type.ByteArray.
The classfile defining the type might be missing from the classpath.
```

One per `create` call -- **including the non-`byte[]` String/ByteString ones** -- confirming the real-dotc overload-group-completion poisoning 32-RESEARCH.md § Bug 1 measured. NO other error; NO `scala.MatchError: 162`. Turns GREEN with 32-03.

## VERBATIM: root-caused RED signature 2 -- ABSTRACT-02 ("needs to be abstract")

The exact signature ABSTRACT-02 owns (32-RESEARCH.md § Bug 2):

```
class <Sub> needs to be abstract, since it has N unimplemented members.
  def contentLength(): Long = ???
  def isDuplex(): Boolean = ???
  def isOneShot(): Boolean = ???
  def sha256(): okio.ByteString = ???
```

**Against the real okhttp-jvm this is NOT REACHABLE in v1.4.** See Deviations -> Finding. Demonstrated against the SYNTHETIC `AbstractBody` fixture in `RequestBodyFixtureTest` (32-01) instead; the real jar's flags are confirmed by method 1's ASM measurement above.

## VERBATIM: pre-existing out-of-scope okhttp defects, PRESENT/ABSENT

```
Phase 30 okhttp3/Handshake  scala.MatchError: 162 (APPLIEDtpt) ............ ABSENT  (every method's output -- RequestBody's closure does not drag Handshake in)
APPLIEDtpt/162 family on ANOTHER okhttp class ............................ PRESENT: okhttp3/MediaType  (methods 5 & 6; SAME A1 family, NEW emission site, PRE-EXISTING, v1.5)
Phase 31 ENCLOSING_CLASS_TYPE_PARAM_BOUND (fun <R : EnclosingClassTypeParam>) ... ABSENT
```

## VERBATIM: MEASURED dependency-scoped gate split (`32-02-gate-scope.txt`)

Raw `grep -c` proof:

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

| matrix scope | modules | reason |
|---|---|---|
| **BOTH LEGS** (3.8.4 + 3.3.8) | kettle-tasty-emitter, kettle-compiler-plugin, kettle-testkit | resolve the real Scala oracle -- *GroundTruthTest / *ConsumerProofTest suites compile real Scala; output depends on the consumer's scalac version |
| **DEFAULT LEG ONLY** (3.8.4) | kettle-model, kettle-mapper, kettle-metadata-frontend, kettle-consumer, kettle-consumer-support | pure Kettle-output unit suites -- 0 scalaOracle refs, no scalac invoked |

Corrections recorded (32-VALIDATION.md NOT edited -- 32-06's gate doc carries them):
1. 32-VALIDATION.md's own flagged correction confirmed with raw proof: `kettle-tasty-emitter` DOES resolve `scalaOracle` (7 refs) -> BOTH LEGS.
2. The rule text's parenthetical names "kettle-consumer" as scalac-invoking -- MEASURED 0 refs -> DEFAULT LEG ONLY. The scalac-invoking engine modules are `kettle-tasty-emitter` + `kettle-compiler-plugin` (+ `kettle-testkit`).

Module-scope: `kettle-model` is touched (32-04's `isAbstract` field), so its reverse-dependency set is nearly the whole project -- the module-scope half excludes only `kettle-consumer-support`. The genuine saving is the matrix-scope half.

## VERBATIM: pre-fix engine baseline (`32-02-prefix-baseline.txt`)

`./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test --rerun-tasks` -> **exit 0**, BUILD SUCCESSFUL in 18m 58s (default leg).

| module | classes | tests | fail | err | skip |
|---|---|---|---|---|---|
| kettle-model | 7 | 131 | 0 | 0 | 0 |
| kettle-mapper | 19 | 199 | 0 | 0 | 0 |
| kettle-tasty-emitter | 52 | 424 | 0 | 0 | 0 |
| kettle-metadata-frontend | 14 | 81 | 0 | 0 | 0 |
| kettle-consumer | 6 | 33 | 0 | 0 | 0 |
| kettle-consumer-support | 2 | 19 | 0 | 0 | 0 |
| kettle-compiler-plugin | 77 | 451 | 0 | 0 | 0 |
| **TOTAL** | **177** | **1338** | **0** | **0** | **0** |

Identical to Phase 31's own per-module figures (no src/main change yet). `kettle-testkit` deliberately excluded (32-01/32-02 made it intentionally RED). This is the number 32-05's golden-byte-movement audit diffs its post-fix default-leg run against: *"Any test that moves ... must be individually classified and explained; a batch-accepted diff is a plan violation."*

## Deviations from Plan

### Finding (Rule 3 -- blocking issue, worked around; needs 32-04/32-06 awareness)

**The ABSTRACT-02 real-library subclass proof (methods 5 & 6) is pre-empted by a pre-existing `okhttp3.MediaType` `APPLIEDtpt`/162 crash and cannot be the RED-then-GREEN bar the plan envisaged.**

- **Found during:** Task 1, iterating method 5/6's probe shape (5 real okhttp derive+compile cycles).
- **What was measured:** ANY Scala subclass of the real derived `okhttp3.RequestBody` -- even a bare `class X extends okhttp3.RequestBody` with no overrides and no source mention of `MediaType` -- fails to compile BEFORE dotc's "needs to be abstract" check. Completing `RequestBody`'s genuinely-abstract `contentType(): MediaType` reads `okhttp3/MediaType.tasty`, which crashes real dotc 3.8.4 with `dotty.tools.dotc.core.UnpicklingError: ... scala.MatchError: 162 (of class java.lang.Integer)`. `162` == `APPLIEDtpt` (tree tag).
- **Classification:** the SAME pre-existing `APPLIEDtpt`/162 A1 generics family already catalogued in `.planning/research/unsupported-construct-triage.md` § A1 and `post-v1.4-candidates.md` § A -- the family that already includes Phase 30's `okhttp3/Handshake` and Phase 31's `Wildcard`/`Lens`. `okhttp3.MediaType` is a **PREVIOUSLY-UNMEASURED emission site** of it. The engine is byte-identical to what Phases 30/31 shipped, so this is unambiguously pre-existing -- it was simply never probed (nothing before subclassed a `RequestBody`-like abstract class whose abstract method returns a 162-triggering type). **NOT a sixth v1.4 gap** -- v1.4's "no speculative gap-hunting" rule routes A1-family manifestations to v1.5, and `Wildcard` set the exact precedent (31-02: recorded-not-fixed, phase closed).
- **Not fixed:** the A1/APPLIEDtpt-162 fix is explicitly v1.5 (its own "big multi-phase chunk" per the triage doc), touches the frozen `kettle-tasty-emitter` pickler tag-selection paths, and 32-04's `isAbstract`-threading fix does NOT address it.
- **How ABSTRACT-02 is carried in v1.4:**
  1. **javap-side** (real bytecode flags) -- `RequestBodyConsumerProofTest` method 1: ASM against the REAL unmodified jar confirms `contentLength`/`isDuplex`/`isOneShot` non-abstract, `sha256` FINAL, `contentType`/`writeTo` abstract. This is one half of ABSTRACT-02's own two-part wording.
  2. **real-scalac-subclass side** -- `RequestBodyFixtureTest` (32-01) method `a Scala subclass implements only the genuinely abstract members`: a real scalac subclass of a real-`RequestBody`-shaped Kotlin fixture (`AbstractBody`), compiled + executed clean, NO MediaType-style blocker. RED now (6 concrete members wrongly listed unimplemented); GREEN with 32-04.
  3. Methods 5 & 6 here are re-cast as **pinned-blocker records**: method 5 asserts a `writeTo`-only subclass fails EXACTLY with the characterised `okhttp3/MediaType` `scala.MatchError: 162` and carries NO `kotlin.type.*` conflation; method 6 does the same for a bare no-override subclass. Both PASS. If either ever COMPILES, the v1.5 A1 fix has landed and they must be re-opened as the full ABSTRACT-02 real-library RED/GREEN bar.
- **Impact on downstream plans:**
  - **32-04**: cannot "turn method 5 green" against real okhttp (the 32-01-SUMMARY next-phase note said it should). 32-04's ABSTRACT-02 real-library exit criterion is satisfied by (a) the synthetic `RequestBodyFixtureTest` method going green + (b) `RequestBodyConsumerProofTest` method 1 (ASM) staying green + (c) methods 5 & 6 staying green as pinned-blocker records. 32-04 must NOT attempt to fix the MediaType/162.
  - **32-06**: `32-GATE-EVIDENCE.md` must record ABSTRACT-02's real-library half as "javap-side + synthetic-subclass proven; real-okhttp-subclass blocked by pre-existing okhttp3.MediaType APPLIEDtpt/162, routed to v1.5" and must NOT block phase close on methods 5/6 (they are GREEN as blocker records).
  - **v1.5 routing**: add `okhttp3.MediaType` as a named manifestation site under the A1/APPLIEDtpt-162 family in `.planning/research/post-v1.4-candidates.md` / `unsupported-construct-triage.md` (a coordinator/closing-plan action, not this plan's).

### Other deviations (test-authoring correctness -- Rule 1)

**1. [Rule 1] `create$default` bridge count asserted at MEASURED 7, not research's 6.**
- Method 1's ASM measurement of the real jar found 7 `create$default` bridges; 32-RESEARCH.md's prose transcribed "6 of them". The load-bearing numbers (15 `create` overloads, 7 taking `byte[]`) both MATCH exactly. Assert the measured 7 (real jar wins); discrepancy recorded loudly in `32-02-okhttp-red-scala-3.8.4.txt` and the test message.

**2. [Rule 1] companion reached as `okhttp3.RequestBody.create(...)`, not `okhttp3.RequestBody.Companion.create(...)`.**
- The plan's `<action>` Scala snippets used `.Companion.create(...)` / `okhttp3.MediaType.Companion.parse(...)`. MEASURED: real scalac reports `value Companion is not a member of object okhttp3.RequestBody` -- Kettle maps the Kotlin companion so its members are directly on the Scala companion object (exactly as the synthetic `RequestBodyFixtureTest` in 32-01 already does: `kettle.requestbody.ByteBody.create(...)`). Dropped every `.Companion` selector.

**3. [Rule 1] method 3 passes `MediaType` as bare `null` (no member selection).**
- The plan's snippet did `val mt = okhttp3.MediaType.Companion.parse("text/plain")`. Any member selection on `okhttp3.MediaType` -- or even a `val mt: okhttp3.MediaType` type ascription -- forces reading `okhttp3/MediaType.tasty` -> the pre-existing 162 crash, muddying method 3's RED. Passing bare `null` keeps method 3's RED a CLEAN `kotlin.type.ByteArray` (5x) with zero MediaType/162 conflation.

**4. [Rule 1] method 4 (`referencing RequestBody at all resolves`) PASSES -- recorded as a measured refinement.**
- Per the plan's own instruction: "If method 4 unexpectedly PASSES, record that as a measured refinement of BYTEARRAY-01's 'referencing the RequestBody type at all no longer fails' clause". `classOf[okhttp3.RequestBody].getName` resolves + executes to `okhttp3.RequestBody` today, despite the broken `create` overloads -- the poisoning is companion-reaching-path specific, not "any reference to the type".

### Not deviations (explicitly followed)

- `okhttpProbe` reused verbatim -- `kettle-testkit/build.gradle.kts` byte-unchanged (`git diff --name-only` empty).
- `OkHttpConsumerProofTest.kt` byte-unchanged.
- Zero `src/main` changes in any module (`git diff --name-only -- '*/src/main/*'` empty).
- No `gsd-tools` state-mutating command run. No requirement ticked. REQUIREMENTS.md unchanged.
- Sequential builds only; no `ExternalLauncher.launch()` hang observed.

## Issues Encountered

- The plan's `<verify>` `<automated>` one-liners use `test "$(... | wc -l)" = "0"` which fails on macOS/BSD (`wc -l` leading whitespace). Normalised with `tr -d ' '` (as 32-01's executor did); all underlying assertions genuinely hold: `src/main` diff empty, `OkHttpConsumerProofTest.kt` diff empty, `build.gradle.kts` diff empty, `@Test` count == 6, no `assertRoundTrips`, both evidence files present with the required grep tokens.
- `frontEndDiagnostics.size = 26` on the real okhttp derivation (vs Phase 30's own figure for a different reachable set) -- expected, out of scope, not asserted against (OkHttp's real surface is far larger than this phase's `RequestBody` scope).

## Self-Check: PASSED

All 10 claimed files exist on disk. Both task commits (`557db7f`, `f1d8a57`) present in `git log`. `RequestBodyConsumerProofTest.kt` -- 6 `@Test`, reads `kettle.okhttpJvm.files`, calls `DerivedJarAssembler.assemble` + `RequestBodyEvidence.record`, no `assertRoundTrips`. `git diff --name-only -- '*/src/main/*'` prints nothing.

## Next Phase Readiness

- ROADMAP SC4's ByteArray half: committed, re-runnable, RED against real unmodified okhttp-jvm for exactly `kotlin.type.ByteArray`. 32-03 turns method 3 GREEN.
- ROADMAP SC4's abstract half: javap-side proven (method 1 ASM); real-scalac-subclass side carried by synthetic `RequestBodyFixtureTest` (32-01) -- 32-04 turns that GREEN. Real-okhttp subclass blocked by pre-existing `okhttp3.MediaType` APPLIEDtpt/162 -> v1.5 (methods 5 & 6 pin it).
- 32-05: diff post-fix default-leg run against the 177/1338/0/0/0 baseline in `32-02-prefix-baseline.txt`.
- 32-06: apply the measured gate split (BOTH LEGS: tasty-emitter/compiler-plugin/testkit; DEFAULT ONLY: model/mapper/metadata-frontend/consumer/consumer-support); do NOT block close on `RequestBodyConsumerProofTest` methods 5/6 (GREEN as blocker records).
- **BLOCKER for coordinator to route:** add `okhttp3.MediaType` to the v1.5 A1/APPLIEDtpt-162 family manifestation list.
