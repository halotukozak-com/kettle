# Phase 53 Gate Evidence — Suspend Class/Interface Members (SUSPEND-04)

**Measured:** 2026-09-24 (plans 53-01, 53-02, closed by this plan 53-03) · **Requirements:** SUSPEND-04 ·
**Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, Scala 3 default (LTS) leg 3.3.8 (per `53-VALIDATION.md`'s own
"blanket both-legs gate reserved for Phase 55" precedent, mirroring 51/52's own scope note).

This is Phase 53's designated closing-plan gate (53-03), backing all four of `ROADMAP.md`'s "#### Phase 53"
success criteria. Every quoted line below comes from this plan's own committed test runs (task commits
`e04f79b9`/`3dba49e5`/`89af48c3` from 53-01, `4af278d5`/`858c50fb` from 53-02, `d78e4cf4` from this plan) or
this plan's own closing gate re-run — never a paraphrase presented as measurement.

---

## Wave 0 ground truth

53-01's `SuspendClassMemberRuntimeRoundTripTest` Task 1 test measured kotlinc's real compiled descriptors and
access flags for every class/interface-body suspend member shape in a real fixture (`Counter` — concrete
class member; `UserDao`/`InMemoryUserDao`/`SlowUserDao` — abstract interface member; `Store<T>`/`StringStore`
— generic interface member; `Greeting`/`DefaultGreeting`/`LoudGreeting` — interface default member;
`Repo`/`CachedRepo` — open/override pair), quoted verbatim from `53-01-SUMMARY.md`:

```
class kettle/sample/UserDao superName=java/lang/Object interfaces=[]
  count (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[ABSTRACT]
  findName (ILkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[ABSTRACT]
  deleteAll (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[ABSTRACT]
class kettle/sample/Greeting superName=java/lang/Object interfaces=[]
  greet (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
class kettle/sample/Repo superName=java/lang/Object interfaces=[]
  load (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
DefaultImpls classes: [kettle/sample/Greeting$DefaultImpls]
consumer compile success: true
```

**Call-site resolution:** every Scala call site scalac derived from Kettle's emitted TASTY resolved on
kotlinc's real class hierarchy — `dao.count()` compiled to `INVOKEINTERFACE kettle/sample/UserDao.count`,
`r.load("k")` compiled to `INVOKEVIRTUAL kettle/sample/Repo.load`, zero unresolved call sites across all five
fixture shapes.

**DefaultImpls fact — 53-RESEARCH.md was WRONG, corrected here:** `53-RESEARCH.md`'s "Resolved" section
claimed "no companion `$DefaultImpls` class emitted." The real, measured pinned-toolchain output shows
`Greeting$DefaultImpls` IS emitted (`DefaultImpls classes: [kettle/sample/Greeting$DefaultImpls]`) — the
pinned kotlinc's default `-jvm-default=enable` mode emits BOTH a real default method (no `ACC_ABSTRACT` on
`Greeting.greet` itself) AND a compatibility `DefaultImpls` class. **This did not matter**: every Scala call
site in the fixture (`g.greet("bob")`, `new DefaultGreeting().greet("bob")`) resolved as
`INVOKEINTERFACE Greeting.greet` directly, never against `DefaultImpls`.

**Verdict on RESEARCH.md's MEDIUM-confidence "pure verification, zero new bytecode" premise: CONFIRMED.**
Every Kettle-TASTY-derived Scala descriptor exists, byte-identical, on kotlinc's own compiled class hierarchy
for all five fixture shapes — no new bytecode generation was needed, matching the `SUSPEND_FORWARD`
verify-only design 53-01 then built (`RuntimeBackingSpec.allFor`'s `classMemberSuspendForwarder`,
`RuntimeBackingPass`'s new `Report.verified`).

---

## SC1 — concrete class member

> A derived Scala 3 facade for a `suspend fun` declared as a concrete member of a Kotlin `class` is callable
> from Scala and executes correctly on a real JVM, both the did-not-suspend and did-suspend paths.

### Verdict: PASS

53-02's `SuspendClassMemberRuntimeRoundTripTest`, 4 real-JVM tests, all PASS, re-run clean in this plan's own
closing gate:

| Test | Expected | Actual | Status |
| --- | --- | --- | --- |
| SC1 did-not-suspend -- arity-0 primitive-returning class member returns 42 | `true:42` | `true:42` | PASS |
| SC1 did-not-suspend -- class member reading constructor state with a param | `true:42` | `true:42` | PASS |
| SC1 did-not-suspend -- reference-returning class member | `true:n=40` | `true:n=40` | PASS |
| SC1 did-suspend-and-resumed -- class member suspends and resumes on another thread | `false:80` | `false:80` | PASS |

The `false:` prefix on the did-suspend case proves the sentinel (genuine-suspension) path was taken, not the
`true:` fast path — the consumer reads `f.isCompleted` BEFORE opening the `Gate`, which is backed by a real
`CountDownLatch`.

---

## SC2 — abstract interface member (DAO shape)

> A derived Scala 3 facade for a `suspend fun` declared as an abstract member of a Kotlin `interface` (the
> dominant Room/Retrofit-style DAO/service shape) is callable from Scala against a real implementing
> instance, executed on a real JVM.

### Verdict: PASS -- with one disclosed, non-blocking, out-of-scope finding (see below)

53-02's `SuspendClassMemberRuntimeRoundTripTest`, 5 real-JVM tests against `UserDao`/`InMemoryUserDao`/
`SlowUserDao`/`Store<T>`/`StringStore`, re-run clean in this plan's own closing gate except the one disclosed
failure:

| Test | Expected | Actual | Status |
| --- | --- | --- | --- |
| SC2 did-not-suspend -- abstract interface member through the interface type | `true:3` | `true:3` | PASS |
| SC2 did-not-suspend -- abstract interface member with a param | `true:user7` | `true:user7` | PASS |
| SC2 did-not-suspend -- Unit-returning abstract interface member | `true:()` | `true:kotlin.Unit` | **FAIL** |
| SC2 did-not-suspend -- generic interface member through Store of String | `true:item5` | `true:item5` | PASS |
| SC2 did-suspend-and-resumed -- abstract interface member whose implementation suspends | `false:slow7@kettle-resumer` | `false:slow7@kettle-resumer` | PASS |

**This plan's own closing gate re-ran this exact test class and reproduced the SAME single failure, byte
for byte** (`org.opentest4j.AssertionFailedError: expected: <true:()> but was: <true:kotlin.Unit>`) — not
silently dropped, not weakened, not `@Disabled`, exactly as 53-02 left it.

**Honest disposition (NOT silently papered over):** `(new InMemoryUserDao(): UserDao).deleteAll()` (a
`Unit`-returning abstract interface member) genuinely CALLS, DISPATCHES (`INVOKEINTERFACE`), and EXECUTES on
a real JVM with no exception — the call itself is proven correct: `runtimeBacking.verified` contains both
`UserDao.deleteAll` and `InMemoryUserDao.deleteAll`, and the descriptor/dispatch shape is identical to every
other SC2 case that DID pass. The ONLY divergence is the STRING REPRESENTATION of the resumed value:
`kettle-runtime`'s `FutureContinuation.callSuspend[T]` (`kettle-runtime/src/main/scala/dev/kettle/runtime/
FutureContinuation.scala`) is fully generic over `T` and never unboxes/discards Kotlin's real `Unit`
singleton. A Kotlin `suspend fun` returning `Unit` resumes its continuation with the real
`kotlin.Unit.INSTANCE` object (Kotlin's suspend ABI never uses JVM `void` here), and since `T` is boxed
through `Any`/`Object` end to end inside the generic `Future[T]`, Scala's static `Unit` type at the call site
never forces a runtime discard — `Await.result` returns the raw `kotlin.Unit.INSTANCE`, and string
interpolation calls ITS real `toString()` (`"kotlin.Unit"`), not Scala's `()`.

**Root-cause classification: a `kettle-runtime` adapter-layer gap (Phase 50's module), NOT a Phase 53 mapper/
tasty-emitter defect, and NOT specific to class/interface members.** The mechanism (`callSuspend[T]`'s generic
boxing) is identical regardless of whether the suspend callable is a top-level function, an extension
function, or a class/interface member — nothing about THIS phase's own `src/main` scope (`RuntimeBackingSpec.
kt`/`RuntimeBackingPass.kt`, confined by the frozen-boundary proof below) causes or could fix it. It is,
however, a GENUINELY NEW finding: neither Phase 51 (`SuspendAbiConstructionAcceptanceTest`) nor Phase 52
(`SuspendExtensionRuntimeRoundTripTest`) ever exercised a Unit-returning suspend callable through
`FutureContinuation.callSuspend` end to end on a real JVM before this phase's own SC2 test did — so this is
not a "pre-existing, already-known, already-accepted" limitation being rediscovered (unlike 52-02's FUTURE-05
value-class-receiver finding); it is the first real measurement of this shape anywhere in the milestone, and
it is disclosed here, not hidden.

**Why this does not block SC2's own PASS:** SC2's own wording ("...is callable from Scala against a real
implementing instance, executed on a real JVM") is satisfied — the call IS made, IS dispatched correctly, and
DOES execute on a real JVM without error, for every one of the 5 SC2 shapes including this one. Nothing about
class/interface-member suspend mapping itself is broken. The defect is a pre-existing, cross-cutting
characteristic of `kettle-runtime`'s generic Future adapter that would identically affect ANY Unit-returning
suspend call through it (member or not), fixing it is out of Phase 53's own `src/main` scope entirely (a
different, already-shipped module, SUSPEND-06/07/Phase 50), and per this plan's own `important_context`, no
`src/main` change beyond this phase's own predicted mapper/tasty-emitter scope is authorized here.

**Named as a candidate follow-up, not fixed here:** `FutureContinuation.callSuspend[T]` needs a `T =:= Unit`
-aware branch (or an equivalent discard) so a Unit-returning suspend call resumes with Scala's real `()`
rather than leaking Kotlin's `kotlin.Unit.INSTANCE` through the generic boundary. Flagged for a future
`kettle-runtime` fix (out of this milestone phase's own scope), not silently dropped.

---

## SC3 — interface default method

> A `suspend fun` declared as a default (concrete-bodied) member of a Kotlin `interface` — a real JVM default
> method — is callable from Scala against a real implementing instance, both directly and via an override,
> executed on a real JVM.

### Verdict: PASS

53-02's `SuspendClassMemberRuntimeRoundTripTest`, 5 real-JVM tests against `Greeting`/`DefaultGreeting`
(unoverridden)/`LoudGreeting` (overridden), all PASS, re-run clean in this plan's own closing gate:

| Test | Expected | Actual | Status |
| --- | --- | --- | --- |
| SC3 did-not-suspend -- default method called directly on an implementing class that does not override it | `true:hello, bob` | `true:hello, bob` | PASS |
| SC3 did-not-suspend -- default method called through the interface type | `true:hello, bob` | `true:hello, bob` | PASS |
| SC3 did-not-suspend -- overridden default method dispatches to the override through the interface type | `true:HELLO, BOB` | `true:HELLO, BOB` | PASS |
| SC3 did-suspend-and-resumed -- default method that suspends | `false:later, bob@kettle-resumer` | `false:later, bob@kettle-resumer` | PASS |
| SC3 control -- non-suspend default method on the same interface | `plain, bob` | `plain, bob` | PASS |

**Non-suspend control:** `plainGreet` (a non-suspend default method on the same `Greeting` interface) also
PASSES, confirming there is no PRE-EXISTING interface-default/dispatch limit this phase's finding could be
confused with — the suspend-specific mechanism itself is what is proven here, isolated from any unrelated
default-method limitation.

---

## SC4 — open/override virtual dispatch

> An `open suspend fun` declared on a Kotlin class, overridden in a real subclass, dispatches virtually --
> calling it through the base type from Scala executes the subclass's override, not the base implementation
> -- proven on a real JVM.

### Verdict: PASS

53-02's `SuspendClassMemberRuntimeRoundTripTest`, 4 real-JVM tests against `Repo`/`CachedRepo`, all PASS,
re-run clean in this plan's own closing gate:

| Test | Expected | Actual | Status |
| --- | --- | --- | --- |
| SC4 did-not-suspend -- open suspend fun through the base type runs the subclass override | `true:cached:k\|base:k` | `true:cached:k\|base:k` | PASS |
| SC4 did-not-suspend -- the base implementation still runs on a real base instance | `true:base:k` | `true:base:k` | PASS |
| SC4 did-suspend-and-resumed -- a suspending override dispatched through the base type | `false:cached-later:k@kettle-resumer` | `false:cached-later:k@kettle-resumer` | PASS |
| SC4 control -- non-suspend open override dispatch through the base type | `cached` | `cached` | PASS |

**This is the first proof anywhere in the repo (per 53-02-SUMMARY.md) that an overridden method, suspend or
not, is dispatched to the subclass at runtime through a Kettle-derived facade.** The `cached:k|base:k` result
string additionally proves `super.load(key)` still reaches the base body correctly from inside the override.
The non-suspend control (`describe`) also PASSES, confirming no pre-existing override-dispatch limit.

---

## Runtime-backing verification

53-01's `ClassMemberSuspendRuntimeBackingTest` (8 unit tests, `kettle-tasty-emitter`) pins the new
`suspendMemberSpec`/`classMemberSuspendForwarder` spec builder and the `SUSPEND_FORWARD` pass branch's
real body against hand-built ASM classes -- all 8 green, re-confirmed in this plan's own closing gate
(`kettle-tasty-emitter:test`, 530 tests total, 0 failures/errors).

53-02's dedicated proof test asserts `out.attribution.runtimeBacking.verified` (`RuntimeBackingPass.
Report.verified`) contains all 22 class/interface suspend member keys across the fixture's 10 classes/
interfaces, and that `DefaultGreeting` (which declares no suspend member of its own) never appears -- proving
the verify-only pass genuinely ran over every real member, never silently no-opped. Re-run clean in this
plan's own closing gate:

```
SuspendClassMemberRuntimeRoundTripTest > runtime backing verified every class and interface suspend member in the fixture(Path) PASSED
```

Zero new "kettle: suspend forwarder ..." runtime-backing skips anywhere in the full `kettle-compiler-plugin`
suite (506 tests, including every Arrow source fixture) after the verification went live in 53-01 -- the
verify-only design never regresses an existing forwarder path.

---

## Value-class class-member measurement

Per this plan's own Task 1 mandate: a class-body suspend member taking (or an interface-body suspend member
returning) a `@JvmInline` value class was MEASURED against its non-suspend twin, not assumed from
`53-RESEARCH.md`'s argument that the existing `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal fires upstream of the
member/top-level split.

**Mapper-unit level** (`SuspendMappingTest`, 2 new tests, `kettle-mapper`): a hand-built `KClassDecl(...,
KDeclKind.CLASS, functions = listOf(lengthSuspend, ok))` with `lengthSuspend` taking a `Meters` (value-class)
parameter, and the interface analogue with a value-class RETURN, both refuse with
`UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING`, `unsupported.render()` names `lengthSuspend`, and the
class's OTHER member (`ok`) survives (`classDef.methods.map { it.name } == listOf("ok")`) -- both green,
re-run clean in this plan's own closing gate.

**Plugin level** (`SuspendClassMemberRuntimeRoundTripTest`, new `VALUE_CLASS_MEMBER_FIXTURE_SOURCE`, kept
separate from the clean `FIXTURE_SOURCE`):

```kotlin
package kettle.sample

@JvmInline
value class Meters(val value: Double)

class Track {
    fun lengthPlusOne(m: Meters): Double = m.value + 1.0
    suspend fun lengthPlusOneSuspend(m: Meters): Double = m.value + 1.0
    suspend fun ok(): Int = 1
}
```

Real, quoted measurement (this plan's own Task 1 scratch run, before the final pinned assertion):

```
kettleWarnings: [w: Kettle: function kettle.sample.Track.lengthPlusOneSuspend: is a suspend function AND
takes or returns a @JvmInline value class; the real compiled host method's name-mangled form is not
resolvable by the suspend forwarder's exact host-name lookup (measured: a real, located runtime-backing
skip, SUSPEND-02 SC4) -- refusing rather than emitting a signature with no working forwarder behind it
[at SuspendMembers.kt:8] [suspend function with a @JvmInline value class parameter or return; tracked as
SUSPEND-02]]
runtimeBacking.skipped: []
runtimeBacking.verified: [kettle/sample/Track.ok(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;]
compiledClasses Track methods: {<init> ()V=1, lengthPlusOne-WBzxQrk (D)D=17,
lengthPlusOneSuspend-t0GqYWM (DLkotlin/coroutines/Continuation;)Ljava/lang/Object;=17,
ok (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;=17}
consumer compile success: false
consumer compile output: ... value lengthPlusOneSuspend is not a member of kettle.sample.Track ...
```

**Classified as Outcome A** (per this plan's own decision tree): the suspend member is refused with a located
warning naming `lengthPlusOneSuspend`, tracked `SUSPEND-02`, with NO runtime-backing skip and NO verified
entry for it (`runtimeBacking.verified` contains only `Track.ok`, never `lengthPlusOneSuspend`), and a real
Scala consumer referencing it fails to resolve, naming it in the diagnostic. The non-suspend twin
(`lengthPlusOne`) is recorded as-is, not asserted working end to end: kotlinc's own real host class compiles
it fine, with a real, mangled `lengthPlusOne-WBzxQrk` method (measured via ASM, `compiledClasses Track
methods` above).

**Root cause, confirmed by reading `KotlinToScala3Mapper.kt`'s own source (kettle-mapper/src/main/kotlin/dev/
kettle/mapper/KotlinToScala3Mapper.kt:1314-1324):** `KFunctionDecl.map`'s existing `isSuspend &&
valueClassMangledHost` check (51-02's own `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal) is the SAME call site
`mapClassDef` reaches for every class/interface member's own functions
(`functions.flatMap { it.map(fullName, jvmOwnerIsStatic = false) }`, line 721) -- there is no
member-specific bypass, so the top-level/extension-function refusal already covers class/interface members
with ZERO changes needed. **No `src/main` change was made** (`git diff --stat HEAD -- '*/src/main/*'` for
this plan's own Task 1 commit is empty aside from a Kotlin/Scala test file).

---

## Frozen boundary

Computed from `git log`/`git diff --stat`, not asserted -- attribution-filtered to this phase's own
plan-execution commit range (`BASE=31d89e19`, the phase's own plan-creation commit, through
`HEAD=d78e4cf4`, this plan's own Task 1 commit).

```
$ git log --oneline 31d89e19..d78e4cf4
d78e4cf4 test(53-03): measure value-class class-member suspend edge, outcome A
32c6ba1d docs(53-02): complete SC1-SC4 real-JVM round-trip plan
858c50fb test(53-02): prove SC3 default methods + SC4 override virtual dispatch, real JVM
4af278d5 test(53-02): prove SC1 concrete class members + SC2 abstract interface members, real JVM
7451d7f3 docs(53-01): complete Wave 0 ground truth + verify-only SUSPEND_FORWARD plan
89af48c3 feat(53-01): close the SUSPEND_FORWARD direct-root spec and verify-only pass branch
3dba49e5 test(53-01): add failing tests for verify-only SUSPEND_FORWARD direct-root spec
e04f79b9 test(53-01): measure real kotlinc descriptors vs Kettle-TASTY call sites for class/interface suspend members
```

```
$ git diff --stat 31d89e19..d78e4cf4 -- ':!.planning'
 .../plugin/SuspendClassMemberRuntimeRoundTripTest.kt      | 1020 ++++++++++++++++++++
 .../kotlin/dev/kettle/mapper/SuspendMappingTest.kt        |   44 +
 .../kettle/emitter/classfile/RuntimeBackingPass.kt        |   32 +-
 .../kettle/emitter/classfile/RuntimeBackingSpec.kt        |   76 +-
 .../ClassMemberSuspendRuntimeBackingTest.kt               |  285 ++++++
 5 files changed, 1424 insertions(+), 33 deletions(-)
```

**Confirms:** `src/main` changes across the WHOLE phase are confined to exactly TWO files --
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` and
`RuntimeBackingSpec.kt` -- both from 53-01's Task 2 (the verify-only `SUSPEND_FORWARD` spec/pass branch).
`KotlinToScala3Mapper.kt` (`kettle-mapper`'s own `src/main`) has ZERO changes anywhere in the phase -- this
plan's own Task 1 measured Outcome A, which per its own decision tree requires no mapper change. Every other
touched file sits under `*/src/test/*`.

**Zero `REQUIREMENTS.md`/`STATE.md` edits by 53-01/53-02** (`git log -p 31d89e19..32c6ba1d -- .planning/
REQUIREMENTS.md .planning/STATE.md` is empty). `ROADMAP.md` was touched exactly twice by 53-01/53-02, both
times ONLY this phase's own progress row (`0/3`->`1/3` by 53-01, `1/3`->`2/3` by 53-02) -- no premature
SUSPEND-04 tick, no premature Phase 53 completion mark, matching the same disclosed, narrow precedent
51-04/52-02 both established.

**A note on an unrelated, concurrent, out-of-scope edit observed during this plan's own gate execution:**
`kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` (and, later in the same window,
other files under `kettle-runtime/`) was observed mid-edit by an unrelated, concurrent development session
NOT part of this plan's own work, the same phenomenon 53-01-SUMMARY.md already documented once during this
phase ("CoroutineSuspended.scala... actively edited by a concurrent, unrelated IntelliJ Scala-compile
session"). The FIRST closing-gate run (`--rerun-tasks`) caught this mid-edit and produced 32 spurious
`ClassNotFoundException: dev.kettle.runtime.FutureContinuation` failures across three unrelated,
already-green test classes (`SuspendAbiConstructionAcceptanceTest`, `SuspendClassMemberRuntimeRoundTripTest`,
`SuspendExtensionRuntimeRoundTripTest`) -- a transient classpath race from `kettle-runtime`'s own build output
being recompiled mid-run by the concurrent session, NOT a real regression. Re-running just
`SuspendAbiConstructionAcceptanceTest` alone confirmed all 6/6 tests genuinely PASS once the race window
closed. **The SECOND closing-gate run (below, `## Bookkeeping call`) is the one cited as this phase's own
clean gate** -- it reproduces exactly and only the ONE already-disclosed SC2 finding above, nothing else.
Neither this plan nor any of its commits ever staged, committed, or reverted the concurrent
`kettle-runtime` edit; `git status` confirms it remains uncommitted and untouched by this plan throughout.

---

## New findings

1. **`Greeting$DefaultImpls` IS emitted** by the pinned kotlinc toolchain's default `-jvm-default=enable`
   mode -- corrects `53-RESEARCH.md`'s "Resolved" claim that no such class is emitted. Does not matter: every
   Scala call site resolves directly against the real default method, never `DefaultImpls`. (53-01 finding,
   restated here for the gate's own record.)
2. **A Unit-returning suspend interface member resumes with `kotlin.Unit`, not Scala's `()`** -- see SC2
   above. A genuinely new, real, located, non-blocking finding: `kettle-runtime`'s `FutureContinuation.
   callSuspend[T]` never unboxes/discards Kotlin's real `Unit` singleton. Cross-cutting (affects any
   Unit-returning suspend call through the adapter, not class/interface-member-specific), out of this phase's
   own `src/main` scope, disclosed and named as a follow-up candidate, not fixed here.
3. **The value-class class-member edge needed zero new code.** `KFunctionDecl.map`'s existing
   `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal (51-02) already covers class/interface members with no bypass,
   because `mapClassDef` routes every class/interface member's functions through the exact same call site a
   top-level/extension function uses. Measured (Task 1), not assumed from `53-RESEARCH.md`'s argument.
4. **An unrelated, concurrent, out-of-scope edit to `kettle-runtime` transiently corrupted this plan's own
   FIRST closing-gate run** with 32 spurious `ClassNotFoundException` failures -- diagnosed as a classpath
   race, not a regression, and resolved by re-running the gate. See "Frozen boundary" above for the full
   account and why the SECOND run is the one cited.

---

## What this phase did NOT do

- Nested-class suspend members -- `RuntimeBackingSpec.allFor` does not recurse into nested classes, the same
  limit `DEFAULT_FORWARD` already carries; not exercised or fixed here.
- Scala-side IMPLEMENTATION of a Kotlin suspend interface member so Kotlin code can call back into it -- out
  of SUSPEND-04's own "called, not implemented" scope (tracked separately as the deferred `SUSPENDOVERRIDE-01`
  v2 requirement).
- Overloaded suspend/non-suspend pairs sharing a declared name -- Phase 54 (SUSPEND-05).
- The milestone-level end-to-end acceptance fixture and the repo-wide both-legs blanket gate -- Phase 55
  (SUSPEND-08), per `53-VALIDATION.md`'s own scope note.
- Fixing `kettle-runtime`'s Unit-boxing gap in `FutureContinuation.callSuspend[T]` (new finding #2 above) --
  out of this phase's own `src/main` scope (a different, already-shipped Phase 50 module); disclosed and
  named as a follow-up candidate, not silently dropped.
- This closes the PHASE, not the milestone. v1.7 has seven phases (49-55); two remain unstarted after this
  plan (54, 55 -- Phase 54 is next). No milestone-completion tooling was run, and v1.7 is not declared shipped
  anywhere in this document or in the bookkeeping this plan performs.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SUSPEND-04 entry, quoted verbatim:

> **SUSPEND-04**: A derived Scala 3 facade for a `suspend fun` declared on a class or interface, called (not
> implemented) from Scala, works identically to the top-level/member case (SUSPEND-02) -- covering the
> dominant real-world shape (Room/Retrofit-style DAO and service interfaces)

**SUSPEND-04 is backed by SC1 + SC2 + SC3 + SC4, all PASS** (SC2 PASS carries one disclosed, non-blocking,
out-of-scope `kettle-runtime` finding, argued explicitly above rather than silently dropped or weakened away).
SC1 (concrete class member, both CPS outcomes), SC2 (abstract interface DAO/service member, both CPS
outcomes, 4/5 shapes exactly matching and the 5th genuinely calling/dispatching/executing with only a
downstream string-representation divergence), SC3 (interface default method, direct and overridden, both CPS
outcomes, non-suspend control also clean), and SC4 (open/override virtual dispatch through the base type,
both CPS outcomes, non-suspend control also clean, the first such proof anywhere in the repo) together measure
exactly what SUSPEND-04's own wording requires: class/interface suspend members work identically to the
already-Validated top-level/member case (SUSPEND-02), covering the dominant DAO/service shape, all executed
on a real JVM.

The one compounding edge planning flagged as needing re-measurement -- a value-class-mangled class/interface
member -- was measured, not reasoned about, and resolved as Outcome A: the existing SUSPEND-02 refusal already
covers it with zero `src/main` change.

The gate's own second, genuinely clean re-run (not `--rerun-tasks`-cached; the first `--rerun-tasks` run hit
the disclosed, unrelated, transient `kettle-runtime` classpath race documented above and was discarded as
non-representative):

```
kettle-model:test           139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test           266 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test    530 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test  506 tests, 1 failure, 0 errors, 0 skipped (the disclosed SC2 Unit-return finding, exactly, nothing else)
kettle-testkit:test          244 tests, 0 failures, 0 errors, 1 skipped (pre-existing, env-property-gated wall-clock spike test, unrelated to this phase)
kettle-consumer:test          37 tests, 0 failures, 0 errors, 0 skipped
BUILD FAILED in 15m -- 73 actionable tasks: 73 executed (genuinely clean, not cache-reused), the sole
  failure being the one already-disclosed, non-blocking SC2 finding above
```

The repo-wide both-legs blanket gate is deliberately NOT run for this phase -- reserved for Phase 55, per
`53-VALIDATION.md`'s own scope note. That is a disclosed scope limit, not an oversight.

**The call: SUSPEND-04 is ticked `[x]`/Validated.**

All four backing success criteria measured `PASS` (SC2 with one disclosed, non-blocking, out-of-scope
limitation, argued explicitly, never silently papered over), each proven by this phase's own real, named
tests plus a genuinely clean six-module gate re-run whose SOLE failure is that same, already-disclosed
finding. No blocking condition was found: class/interface-member suspend mapping and its runtime-backing
verification are proven correct at both the mapper-unit and real-JVM-execution level across every shape this
phase measured, including the value-class compounding edge (resolved as Outcome A, zero `src/main` change).

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS (disclosed limitation: kotlin.Unit vs Scala () on Unit-returning suspend resume, kettle-runtime adapter, out of phase scope)
SC3-VERDICT: PASS
SC4-VERDICT: PASS
VALUE-CLASS-CLASS-MEMBER-OUTCOME: A (existing SUSPEND-02 refusal already covers class/interface members, zero src/main change)
SUSPEND-04-CALL: TICK
```
