# Phase 54 Gate Evidence — Overloaded Suspend/Non-Suspend Pairs (SUSPEND-05)

**Measured:** 2026-09-24 (plans 54-01, 54-02, closed by this plan 54-03) · **Requirements:** SUSPEND-05 ·
**Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, Scala 3 default (LTS) leg 3.3.8 (per `54-VALIDATION.md`'s own
"blanket both-legs gate reserved for Phase 55" precedent, mirroring 51/52/53's own scope note).

This is Phase 54's designated closing-plan gate (54-03), backing both of `ROADMAP.md`'s "#### Phase 54"
success criteria. Every quoted line below comes from this plan's own committed task commits
(`a0600ac4`/`ca9a333d`/`5a69f686` from 54-01, `f419e80f`/`491ff897` from 54-02) or this plan's own closing
gate re-run — never a paraphrase presented as measurement.

---

## Wave 0 ground truth

54-02's `SuspendOverloadRuntimeRoundTripTest` measured the pinned toolchain's real diagnostic for a
suspend/non-suspend pair sharing IDENTICAL own params (`same(id: Int)`), quoted verbatim from
`54-02-SUMMARY.md`:

> `kotlinc rejects a suspend and non-suspend pair with identical own params`: real diagnostic, quoted verbatim
> (`e: ... Conflicting overloads: suspend fun same(id: Int): String` / `e: ... Conflicting overloads: fun
> same(id: Int): String`). Confirms 54-01's structural assumption that only DIFFERING own-param pairs are
> legal Kotlin.

This means every legal pair this phase's fixtures exercise (`load`, `tally`, `edge`, `fetch`, `Svc.get`,
`Svc.describe`, `Api.ping`) necessarily differs in its own declared params — kotlinc itself enforces this,
Kettle never sees the identical-params shape.

**kotlinc's real host descriptors for every fixture pair**, measured by real ASM over the compiled facade and
class files (`54-02-SUMMARY.md`, "ground truth — kotlinc host descriptors for every pair"):

```
facade methods: [load (I)Ljava/lang/String;, load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
  tally (Ljava/util/List;)I, tally (Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
  fetch (I)Ljava/lang/String;, fetch (ILkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;]
Svc methods: [<init> (I)V, getBase ()I, get ()I, get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;,
  describe ()Ljava/lang/String;, describe (Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, base ()I]
```

Exactly the descriptors 54-01 predicted at the pickler level (below), now confirmed as kotlinc's own real
bytecode. `out.kettleWarnings` and `out.attribution.runtimeBacking.skipped` both empty for this fixture.

**The `overloadKey` collision fact for `tally`** (mapper-unit level, `54-01-SUMMARY.md`, mapper measurement
case 2 — own params erase identically): `JvmErasure.overloadKey(suspendDef) == JvmErasure.overloadKey(plainDef)`
measured TRUE — an explicit, named regression pinning that the key ignores the trailing `Continuation`, so
`List<String>` and `List<Int>` own-param lists erase to the identical string. Both members are nonetheless
kept: both `defaultForward` fields are null, and `resolveDefaultOverloadCollisions`'s real-member branch
(`def.defaultForward == null -> seen to (kept + def)`, confirmed by code inspection of
`KotlinToScala3Mapper.kt` L1058-1061) never drops or merges a real, non-synthesized member on a key
collision — the collision is real and pinned, but harmless.

**Verdict on RESEARCH.md's "no src/main change expected" premise: CONFIRMED.** `54-01-SUMMARY.md`'s own
self-check: `git diff --stat HEAD -- '*/src/main/*'` empty after both 54-01 commits. `54-02-SUMMARY.md`'s own
self-check: the only `src/main` change across the whole plan is `kettle-testkit/src/main/kotlin/dev/kettle/
testkit/TastyInspector.kt`, additive-only (the new `signedNamesOf` query, +7 lines). This closing plan's own
`git diff --stat` over the full phase commit range (below, "Frozen boundary") confirms the same fact across
both plans combined.

---

## SC1 — two distinguishable members, confirmed via direct TASTY inspection

> A Kotlin type with two same-named members — one `suspend fun f(...)`, one non-suspend `fun f(...)` —
> derives as two distinguishable Scala members, confirmed via direct TASTY inspection, not assumed from JVM
> overload resolution alone.

**(a) 54-01's AstDecoder proof over Kettle's own emitted bytes** (`SuspendOverloadShapeAcceptanceTest`,
`54-01-SUMMARY.md`, TASTY measurement):

1. **DEFDEF count**: `AstDecoder.decode` over `Scala3TastyEmitter().emit(PAIR_FACADE_UNIT).tastyBytes` finds
   exactly 2 DEFDEF nodes named `load`, exactly 2 named `edge`, exactly 2 named `tally`.
2. **GIVEN/ORtype divergence**: for every pair, exactly one member's own PARAM children carry a GIVEN flag
   tag, and that same member's subtree contains `TastyFormat.ORtype()`; the other member's subtree contains
   none. `clauseTags()` differs between the two members of every pair.
3. **Descriptor divergence** (`VarargOverloadDisambiguation.descriptorsOf`), measured host descriptors:
   - `load` plain: `(I)Ljava/lang/String;` — `load` suspend: `(ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`
   - `edge` plain: `(Lkotlin/coroutines/Continuation;)Ljava/lang/String;` — `edge` suspend: `(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`
   - `tally` plain: `(Ljava/util/List;)I` — `tally` suspend: `(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`

   `keyOf` yields 6 distinct strings; `VarargOverloadDisambiguation.targetNames(methods)` is empty — no
   forced rename fires for any pair.
4. **Real scalac acceptance**: a `-Werror` consumer (`kettle.consumer.UsePairs`) calling both members of
   every pair against `PairFacade`'s own emitted TASTY compiled successfully on the first run.

**(b) 54-02's `signedNamesOf` output on the real derived facade** (`SuspendOverloadRuntimeRoundTripTest`,
`54-02-SUMMARY.md`, "SC1 signed names"), quoted in full:

```
signedNamesOf(facade, "load")  = [load[with sig (scala.Int,java.lang.String,kotlin.coroutines.Continuation):java.lang.Object @load],
                                   load[with sig (scala.Int):java.lang.String @load]]
signedNamesOf(facade, "tally") = [tally[with sig (java.util.List):scala.Int @tally],
                                   tally[with sig (java.util.List,kotlin.coroutines.Continuation):java.lang.Object @tally]]
signedNamesOf(facade, "fetch") = [fetch[with sig (scala.Int,kettle.sample.Gate,kotlin.coroutines.Continuation):java.lang.Object @fetch],
                                   fetch[with sig (scala.Int):java.lang.String @fetch]]
signedNamesOf(Svc, "get")      = [get[with sig ():scala.Int @get],
                                   get[with sig (scala.Int,kotlin.coroutines.Continuation):java.lang.Object @get]]
signedNamesOf(Svc, "describe") = [describe[with sig ():java.lang.String @describe],
                                   describe[with sig (kettle.sample.Gate,kotlin.coroutines.Continuation):java.lang.Object @describe]]
signedNamesOf(Api, "ping")     = [ping[with sig ():java.lang.String @ping],
                                   ping[with sig (scala.Int,kotlin.coroutines.Continuation):java.lang.Object @ping]]
```

Every pair: exactly 2 signed names, 2 distinct, and exactly one carries `kotlin.coroutines.Continuation` as a
parameter with `java.lang.Object` as its result component — proven by direct TASTY inspection of the real
derived facade file (`TastyInspector.open` over the real emitted classpath), not by dispatch or inference
from JVM overload resolution.

### Verdict: PASS

---

## SC2 — both overloads independently callable on a real JVM

> Both overloads are proven independently callable from real Scala code, executed on a real JVM, each
> returning its own correct result.

All real JVM executions, `-Werror` consumers, both members of every pair called in one compilation unit
(`54-02-SUMMARY.md`, "SC2 results"):

| Test | Result |
| --- | --- |
| `SC2 -- top-level load pair, plain and suspend each return their own result` | `sync:7\|true:async:7x` |
| `SC2 -- erasure-colliding tally pair dispatches by element type` | `3\|true:6` |
| `SC2 -- top-level fetch pair, suspend member genuinely suspends and resumes` | `sync-fetch:5\|false:async-fetch:5@kettle-resumer` |
| `SC2 -- class member get pair` | `40\|true:42` |
| `SC2 -- class member describe pair, suspend member genuinely suspends and resumes` | `plain:40\|false:suspended:40@kettle-resumer` |
| `SC2 -- interface pair dispatched through the interface type` | `pong\|true:pong3` |
| `SC2 -- consumer call sites target two distinct real host methods` | see call-site descriptors below |

Both CPS outcomes are covered: `fetch` and `describe` measured `false` at the moment `Future.isCompleted` was
read (proving the thread had not resumed yet, the genuine-suspension path), then the correct resumed value
after `gate.open()`. `load`, `tally`, `get`, and `Api.ping` measured the did-not-suspend fast path (`true:`).

**Distinct call-site descriptors**, measured by ASM over the compiled consumer bytecode (owner-agnostic
assertion, since the plan flagged this as unknown ahead of time):

```
Load call sites:   [INVOKEVIRTUAL kettle/sample/SuspendOverloads$package$.load (I)Ljava/lang/String;,
                     INVOKEVIRTUAL kettle/sample/SuspendOverloads$package$.load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;]
SvcGet call sites: [INVOKESPECIAL kettle/sample/Svc.<init> (I)V,
                     INVOKEVIRTUAL kettle/sample/Svc.get ()I,
                     INVOKEVIRTUAL kettle/sample/Svc.get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;]
```

Top-level pair calls target Kettle's own `SuspendOverloads$package$` facade module class; class-member pair
calls target kotlinc's own `Svc` class directly, with no intermediate facade needed — both real host owners
were recorded, not assumed.

### Verdict: PASS

---

## Front-end differential

`54-02-SUMMARY.md`, "Front-end differential", quoted:

> `both front-ends report the same suspend pair for every name`: both the IR oracle (`result.extractedModules
> .single()`) and the metadata front-end (`MetadataModuleExtractor.extractFrom(...)`) report exactly 2
> `KFunctionDecl`s with `isSuspend` values `{true, false}` for every one of load/tally/fetch (top-level),
> Svc.get/Svc.describe, and Api.ping — and `.map()`-ing each module independently produces the identical
> two-Scala3DefDef/one-suspend split. No divergence between front-ends for this construct (unlike SUSPEND-01's
> suspend-function-TYPE finding, which this plan does not touch).

---

## Edge-case measurement

The flagged edge case: `fun edge(c: Continuation<Int>): String` next to `suspend fun edge(): Int` — identical
parameter descriptors, differing only in return type.

**Outcome A** — measured on the real pipeline (`54-02-SUMMARY.md`, "Edge-case measurement"):

- `out.kettleWarnings` naming `edge`: `[]`
- `out.attribution.runtimeBacking.skipped` naming `edge`: `[]`
- `out.attribution.runtimeBacking.verified` naming `edge`: `[]` (the plain `edge` member has no suspend
  backing to verify; the suspend `edge()` alone would appear here if it needed a backing check — it does
  not, since it has no compounding construct)
- kotlinc's real two `edge` descriptors: `edge (Lkotlin/coroutines/Continuation;)Ljava/lang/String;` and
  `edge (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;` — sharing the identical parameter list,
  differing only in return type
- `signedNamesOf(facade, "edge")` = `[edge[with sig (kotlin.coroutines.Continuation):java.lang.Object @edge],
  edge[with sig (kotlin.coroutines.Continuation):java.lang.String @edge]]` — 2 distinct signed names
- real JVM execution: the `-Werror` consumer compiles and `EdgePair.run` returns `"plain-edge|true:7"`,
  proving both members independently callable in one compilation unit

This confirms, on the real pipeline, what 54-01 already found clean at the mapper/pickler level (mapper
measurement case 3, `54-01-SUMMARY.md`): "both survive with NO refusal... The mapper's ordinary parameter
path maps a user-declared `Continuation<T>` type reference exactly like any other reference type — no
special-casing, no divergence from the plan's predicted shape."

**Planning-time evidence, not re-measured by 54-02:** `54-01-PLAN.md`'s own objective section records that
the planning session measured, against kotlinc 2.0.21, that a THIRD edge variant — the same pair but with
`Any?` as the plain twin's return type instead of `String` — is REJECTED by kotlinc as `platform declaration
clash`, so that variant never reaches Kettle at all. Neither 54-01 nor 54-02 re-measured this specific
`Any?`-returning diagnostic on the pinned toolchain (their own fixtures use `String`/`Int` returns, not
`Any?`); it is recorded here as the planning session's own real measurement, not this phase's gate
measurement, and is not needed to back SC1/SC2 since the fixtures actually exercised (`edge` with `String`/
`Int` returns) already prove the Continuation-param edge case end to end.

---

## Gate

```
./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks
```

`kettle-testkit` is included because 54-02 changed its main sourceset (`TastyInspector.signedNamesOf`).
`kettle-consumer` is included because it depends on the mapper and emitter. Per-module counts, read from the
JUnit XML under each module's `build/test-results/test/`:

```
kettle-model:test           139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test           271 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test    534 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test  518 tests, 1 failure, 0 errors, 0 skipped
kettle-testkit:test          244 tests, 0 failures, 0 errors, 1 skipped
kettle-consumer:test          37 tests, 0 failures, 0 errors, 0 skipped
```

`kettle-mapper` grew by exactly 5 tests over `53-GATE-EVIDENCE.md`'s own count (266 → 271), matching 54-01's
5 new `SuspendMappingTest` cases. `kettle-tasty-emitter` grew by exactly 4 (530 → 534), matching 54-01's new
`SuspendOverloadShapeAcceptanceTest` class. `kettle-compiler-plugin` grew by exactly 12 (506 → 518), matching
54-02's new `SuspendOverloadRuntimeRoundTripTest` class. `kettle-model`, `kettle-testkit`, and
`kettle-consumer` counts are byte-identical to `53-GATE-EVIDENCE.md`'s own — this phase touched none of
those three modules' own sourcesets beyond `kettle-testkit`'s additive `TastyInspector.kt`.

**The one failure, identified and disclosed, not silently hidden:**

```
$ grep -rl 'failures="1"' kettle-compiler-plugin/build/test-results/test/*.xml
kettle-compiler-plugin/build/test-results/test/TEST-dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest.xml

testcase: "SC2 did-not-suspend -- Unit-returning abstract interface member(Path)"
failure: org.opentest4j.AssertionFailedError: expected: <true:()> but was: <true:kotlin.Unit>
```

This is `SuspendClassMemberRuntimeRoundTripTest` — Phase 53's own test class, not any Phase 54-authored test
— reproducing byte-for-byte the SAME finding `53-GATE-EVIDENCE.md`'s own "SC2 — abstract interface member"
section already disclosed, argued, and closed: a `kettle-runtime` `FutureContinuation.callSuspend[T]`
adapter-layer gap (Phase 50's module) where a `Unit`-returning suspend call resumes with Kotlin's real
`kotlin.Unit.INSTANCE` rather than Scala's `()`. It is pre-existing (present before this phase's own first
commit `a0600ac4`), already disclosed and named as a follow-up candidate in `53-GATE-EVIDENCE.md`, unrelated
to overloaded suspend/non-suspend pairs, and not touched, caused, or fixable by anything in this phase's own
`src/main` scope (confirmed by the frozen-boundary diff below).

**Every Phase 54-authored test is green:** `SuspendOverloadRuntimeRoundTripTest` (12/12, `kettle-compiler-
plugin`), the extended `SuspendMappingTest` (17/17 total, including the 5 new pair cases, `kettle-mapper`),
and `SuspendOverloadShapeAcceptanceTest` (4/4, `kettle-tasty-emitter`) all pass with zero failures.

The `kettle-testkit` skip (1) is the same pre-existing, env-property-gated `ContextReuseCanaryTest` wall-clock
spike test `53-GATE-EVIDENCE.md` already disclosed as unrelated to its own phase.

**The repo-wide both-legs blanket gate is deliberately NOT run here** — reserved for Phase 55, per
`54-VALIDATION.md`'s own scope note, mirroring the same precedent Phases 51-53 established.

---

## Frozen boundary

Computed from `git log`/`git diff --stat`, not asserted — attribution-filtered to this phase's own
plan-execution commit range (`BASE=a0600ac4^`, immediately before 54-01's first commit, through the tip of
54-01/54-02's own commits, `491ff897`; this closing plan's own commits, including a housekeeping commit that
added 54-02's previously-uncommitted `54-02-SUMMARY.md`, are excluded from the phase-authorship diff below
since they are this plan's own docs work, not 54-01/54-02's).

```
$ git log --oneline a0600ac4^..491ff897
491ff897 test(54-02): prove SC2 real JVM execution for every suspend/non-suspend pair
f419e80f test(54-02): prove real-pipeline suspend/non-suspend pair ground truth
5a69f686 docs(54-01): complete wave-0 measurement plan
ca9a333d test(54-01): pin pickler-level suspend/non-suspend DEFDEF pair shape
a0600ac4 test(54-01): pin mapper-unit survival of suspend/non-suspend name pairs
```

```
$ git diff --stat a0600ac4^..491ff897 -- ':!.planning'
 .../plugin/SuspendOverloadRuntimeRoundTripTest.kt  | 747 +++++++++++++++++++++
 .../kotlin/dev/kettle/mapper/SuspendMappingTest.kt | 120 ++++
 .../emitter/SuspendOverloadShapeAcceptanceTest.kt  | 259 +++++++
 .../kotlin/dev/kettle/testkit/TastyInspector.kt    |   7 +
 4 files changed, 1133 insertions(+)
```

**Confirms:** `src/main` changes across the WHOLE phase are confined to exactly ONE file —
`kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt` — additive only (+7 lines, the new
`signedNamesOf` query). `KotlinToScala3Mapper.kt` (`kettle-mapper`), `RuntimeBackingPass.kt`/
`RuntimeBackingSpec.kt` (`kettle-tasty-emitter`), and every other `src/main` file have ZERO changes anywhere
in this phase — both 54-01 and 54-02 measured Outcome A everywhere they looked (natural pairs, the
erasure-colliding `tally` pair, the Continuation-param `edge` edge case), which needs no mapper/pickler
change. Every other touched file sits under `*/src/test/*`.

**Zero `REQUIREMENTS.md`/`STATE.md` edits by 54-01/54-02**:

```
$ git log -p a0600ac4^..491ff897 -- .planning/REQUIREMENTS.md .planning/STATE.md
(empty)
```

**`ROADMAP.md` was touched exactly once by 54-01, only its own progress row** (`0/3` → `1/3`, `Planned` →
`In Progress`; its own plan-list checkbox flipped `[ ]` → `[x]` with a `COMPLETE 2026-09-24` suffix) — no
premature SUSPEND-05 tick, no premature Phase 54 completion mark, matching the same disclosed, narrow
precedent 51-04/52-02/53-03 all established. **54-02 made no `ROADMAP.md`/`REQUIREMENTS.md`/`STATE.md` edit
at all** — its own progress-row update was never made (an omission relative to 54-01's own precedent, not a
premature tick; this closing plan's own Task 2 supersedes the row regardless of its prior value).

---

## New findings

1. **RESEARCH.md's "matching ordinary parameter lists" natural case is not legal Kotlin.** `54-RESEARCH.md`
   line 401 (Wave 0 checklist) and `54-01-PLAN.md`'s own objective both originally framed a same-named pair
   with IDENTICAL own params as a — or the — natural/baseline case to fixture. 54-02 measured kotlinc's real
   rejection of exactly that shape (`Conflicting overloads`, quoted above under "Wave 0 ground truth"): no
   real Kotlin input has this shape. The real matching-erasure case this phase actually fixtures and proves
   is `tally(xs: List<String>)` / `suspend tally(xs: List<Int>)` — own params that DIFFER in source but erase
   to the same JVM descriptor, not own params that are textually identical.
2. **The pre-existing Phase 53 `kotlin.Unit` vs Scala `()` finding reproduces identically in this phase's own
   closing gate**, see "Gate" above — not a new finding, restated here only because it is the sole failure
   this phase's gate run produced, and it needed an explicit "this is not ours" disposition rather than
   silent omission.

No other divergence from `54-RESEARCH.md` was found — every other measured shape (natural differing-param
pairs, the `overloadKey` collision, the Continuation-param edge case, class/interface member pairs) matched
the research document's own predicted shape exactly.

---

## What this phase did NOT do

- A Scala-side IMPLEMENTATION of a Kotlin interface with an overloaded suspend/non-suspend pair — out of
  scope, because SUSPEND-05 members are "called, not implemented" (the same "called, not implemented" scope
  boundary SUSPEND-04 established for class/interface members generally).
- Nested-class suspend/non-suspend pairs — not exercised or fixed here, the same limit Phase 53's own
  `RuntimeBackingSpec.allFor` non-recursion already carries.
- The `kettle-testkit` metadata-path fixture jar as a standalone artifact — the "Front-end differential"
  section above covers the front-end-parity question directly against the real IR/metadata extractors,
  without needing a separate fixture jar.
- The milestone-level end-to-end acceptance fixture and the repo-wide both-legs blanket gate — reserved for
  Phase 55 (SUSPEND-08), per `54-VALIDATION.md`'s own scope note.
- Fixing `kettle-runtime`'s `Unit`-boxing gap in `FutureContinuation.callSuspend[T]` (the pre-existing Phase
  53 finding reproduced in this phase's own gate) — out of this phase's own `src/main` scope entirely (a
  different, already-shipped Phase 50 module); already disclosed and named as a follow-up candidate by
  `53-GATE-EVIDENCE.md`, not re-litigated or silently re-dropped here.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SUSPEND-05 entry, quoted verbatim:

> **SUSPEND-05**: Overloaded suspend/non-suspend pairs sharing the same declared name derive as two
> distinguishable, independently callable Scala members — new TASTY-emitter territory (two same-name
> members differing only by a trailing `using` clause and a union return type), proven via a dedicated test,
> not assumed to fall out of SUSPEND-02 for free

**Backed by SC1 + SC2, both PASS.** SC1 (two distinguishable members, confirmed via direct TASTY inspection —
both Kettle's own emitted bytes at the pickler level, `AstDecoder`-decoded, AND the real kotlinc-derived
facade, `signedNamesOf`-inspected — never assumed from JVM overload resolution alone) and SC2 (both overloads
independently callable, executed on a real JVM, both CPS outcomes, across top-level, erasure-colliding, class
member, and interface member shapes, every returned result matching its own expected value exactly) together
measure exactly what SUSPEND-05's own wording requires. The one flagged edge case — a non-suspend sibling
whose own descriptor already shares the Continuation-param shape with its suspend twin — measured Outcome A
on both the pickler level (54-01) and the real pipeline (54-02): zero warnings, zero runtime-backing skips,
two distinct real signed names, real JVM execution of both members. The `overloadKey` collision this phase
was asked to pin as a named regression was pinned and confirmed harmless. This phase's own gate reproduced
exactly one failure, already disclosed by `53-GATE-EVIDENCE.md` as a pre-existing, out-of-scope,
`kettle-runtime`-module finding unrelated to overloaded pairs — no Phase 54-authored test failed.

**The call: SUSPEND-05 is ticked `[x]`/Validated.**

Both success criteria measured `PASS`, each proven by this phase's own real, named tests plus a six-module
gate re-run whose sole failure is a pre-existing, already-disclosed, unrelated finding. No blocking condition
was found: overloaded suspend/non-suspend pair mapping is proven correct at the mapper-unit, pickler-byte,
and real-JVM-execution level across every legal shape kotlinc actually accepts, with zero `src/main` changes
needed anywhere in the phase.

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
EDGE-CASE-OUTCOME: A (existing mapper/pickler code already handles the Continuation-param edge with no bypass, zero src/main change)
SUSPEND-05-CALL: TICK
```
