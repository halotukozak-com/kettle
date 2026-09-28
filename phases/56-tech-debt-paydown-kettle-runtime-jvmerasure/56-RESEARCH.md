# Phase 56: Tech-Debt Paydown (kettle-runtime + JvmErasure) - Research

**Researched:** 2026-09-28
**Domain:** Internal compiler-correctness fixes — JVM singleton-object boxing (Scala/Kotlin interop) and JVM-erasure-based overload-collision keying (Kotlin compiler-plugin mapper internals)
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**RUNTIME-01 (Unit-boxing gap)**
- Root cause (already measured, Phase 53/54/55 gate evidence): `FutureContinuation.resumeWith(result: Any)`
  pattern-matches `value: T @unchecked` and completes the promise with whatever object kotlinc's compiled
  suspend call resumed with. For a `Unit`-returning suspend fun, that object is `kotlin.Unit.INSTANCE`
  (real Kotlin singleton), not Scala's `()` (`scala.runtime.BoxedUnit.UNIT`) — so a `Future[Unit]` resolves
  holding the wrong runtime value, observable via `toString()` (`"kotlin.Unit"` vs `"()"`) and reference
  checks.
- Expected fixed behavior: a real JVM execution of a `Unit`-returning suspend fun's did-not-suspend fast
  path resumes holding Scala's real `()` singleton, verified by reference/identity check (not a type check
  alone, since both singletons pass an `isInstanceOf[Unit]` check due to how `kotlin.Unit`/Scala `Unit`
  interact with JVM erasure).

**ERASURE-01 (overloadKey trap)**
- Root cause (already measured, Phase 54): `JvmErasure.overloadKey` (`kettle-mapper/JvmErasure.kt:104-106`)
  computes its key from `receiverParam + contextParams + params` only, omitting `trailingUsingParam` — so a
  suspend function and same-own-params non-suspend twin produce an identical key. Confirmed harmless today
  only because `resolveDefaultOverloadCollisions` (the sole consumer of `overloadKey`) only ever drops a
  `defaultForward`-carrying synthesized overload, and `isSuspend && hasDefault` is refused earlier and
  unconditionally — but `COROUTINES-02..06`'s own reverse-direction bridge may introduce new suspend-shaped
  synthesized forwarders this milestone can't yet fully characterize, so closing the gap now (rather than
  deferring again) removes a compounding risk before that work starts.
- Expected fixed behavior: `overloadKey` includes `trailingUsingParam` in its computed key; a new named
  regression test proves a suspend fn and a same-own-params non-suspend twin never produce an identical key
  (reusing/extending Phase 54's own pinned `tally`-pair regression test as the base case).

### Claude's Discretion

- Exact mechanism for detecting/converting the `kotlin.Unit.INSTANCE` singleton inside
  `FutureContinuation.resumeWith` — left to research/planning to resolve via real measurement (this
  project's own "measured, not assumed" discipline), not decided here. Candidate shapes worth measuring
  before choosing: (a) a runtime reference-equality check against `kotlin.Unit.INSTANCE` inside
  `resumeWith`/`complete`, converting to `()` when matched; (b) a type-class/evidence-based approach
  threaded through `Future.fromSuspend[T]`'s own type parameter; (c) a mapper/emitter-level special case
  for `Unit`-returning suspend functions instead of a runtime-side fix at all. Whichever is chosen must not
  regress the already-passing non-`Unit` CPS outcome tests (`CoroutineSuspendedIdentityTest`,
  `DoubleResumeWithTest`, `FutureContinuationOutcomesTest`).
- Whether the `overloadKey` fix needs a corresponding change anywhere `JvmDescriptors`/similar erasure
  tables are hand-duplicated across modules (this milestone's own pitfalls research flagged `JvmErasure`/
  `JvmDescriptors` as a documented hand-duplicated pair) — verify during planning whether this specific fix
  needs mirroring or is genuinely single-file.

### Deferred Ideas (OUT OF SCOPE)

None — discussion stayed within phase scope. (No interactive discussion was needed: both RUNTIME-01 and
ERASURE-01 are already fully root-caused with exactly one correct observable behavior, no founder-level
gray area — this is a "measure and fix" phase, matching Phase 51/53/54's own precedent.)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| RUNTIME-01 | `kettle-runtime`'s `Future.fromSuspend[T]` correctly unboxes Kotlin's real `Unit` singleton on the "did not suspend" fast path, instead of resuming with `kotlin.Unit.INSTANCE` where Scala's `()` is expected | Fix mechanism measured and verified (see "RUNTIME-01: Measured Fix Mechanism" below): reference-identity check in `FutureContinuation.complete`, the single choke point both the fast (`fromSuspend`) and suspended (`resumeWith`) paths already funnel through. Verified via real `javap` decompile of both `kotlin.Unit` and `scala.runtime.BoxedUnit` that both are genuine JVM singletons safe to reference-compare. |
| ERASURE-01 | `JvmErasure.overloadKey` (kettle-mapper) accounts for `Scala3DefDef.trailingUsingParam` so a suspend function and a same-own-params non-suspend twin never produce an identical key | Fix mechanism measured and verified (see "ERASURE-01: Measured Fix Mechanism" below): append `trailingUsingParam`'s descriptor to the existing `overloadKey` computation, mirroring the already-shipped, structurally identical pattern in `VarargOverloadDisambiguation.descriptorsOf` (`kettle-tasty-emitter`). Confirmed genuinely single-file (no `JvmDescriptors` mirroring needed — see "Don't Hand-Roll" / "Mirroring Investigation" below). Exact regression test to extend identified: `SuspendMappingTest.kt`'s pinned `tally`-pair test (lines 284-306). |
</phase_requirements>

## Summary

Both tech-debt items are narrow, single-mechanism, already-root-caused fixes confined to code this session
re-read and independently re-verified. Neither needs new dependencies, new modules, or new test
infrastructure — only targeted edits to two already-open production files plus their existing test
files/suites.

**RUNTIME-01** is fixable with a single, minimal change inside `FutureContinuation.complete(outcome:
Try[T])`: a reference-identity check (`eq`) against `kotlin.Unit.INSTANCE`, converting a matched `Success`
outcome to hold Scala's `().asInstanceOf[T]` instead. This is the correct choke point (not `resumeWith`
alone) because `Future.fromSuspend`'s own "did-not-suspend fast path" (the exact path the phase's SC1 names)
calls `continuation.complete(outcome.map(_.asInstanceOf[T]))` directly, bypassing `resumeWith` entirely —
fixing only `resumeWith` would silently miss the fast path this phase's own success criterion targets. Both
`kotlin.Unit` and `scala.runtime.BoxedUnit` were decompiled this session (real `javap` output below) and
confirmed to be genuine, singly-constructed static singletons safe for `eq`-based reference comparison, with
`toString()` values `"kotlin.Unit"` and `"()"` respectively — matching the phase's own quoted evidence
exactly.

**ERASURE-01** is fixable by appending `trailingUsingParam`'s erased descriptor (when non-null) to
`JvmErasure.overloadKey`'s existing parameter-descriptor concatenation, exactly mirroring
`VarargOverloadDisambiguation.descriptorsOf`'s already-shipped, structurally identical `trailing =
listOfNotNull(def.trailingUsingParam?.type)` pattern in `kettle-tasty-emitter`. This session confirmed via
direct code reading that no other erasure table needs mirroring for this specific fix: `overloadKey` exists
only in `kettle-mapper/JvmErasure.kt`, has exactly one production consumer
(`KotlinToScala3Mapper.resolveDefaultOverloadCollisions`, plus `CaseClassSynthesis.copyOverloads`, neither
of which is ever invoked on a suspend-derived `Scala3DefDef` — `copy`/`unapply`/etc. are never suspend), and
the sibling `kettle-tasty-emitter/JvmDescriptors.kt` has no `overloadKey`-shaped function to mirror (its own
consumer, `VarargOverloadDisambiguation`, already independently and correctly includes
`trailingUsingParam` in its own descriptor computation — it does not share `JvmErasure`'s bug at all).

Both fixes are additive (a new branch/append, not a rewrite of existing logic) and provably zero-impact on
every non-triggering path: for RUNTIME-01, any resumed value that is not reference-identical to
`kotlin.Unit.INSTANCE` takes the untouched branch; for ERASURE-01, `trailingUsingParam` is `null` on every
non-suspend `Scala3DefDef` (enforced by `Scala3Tree.kt`'s own `init` invariant, `(trailingUsingParam !=
null) == isSuspend`), so `overloadKey`'s new appended segment is the empty string for every existing
non-suspend call site — this directly satisfies SC3 (zero golden-byte movement on non-suspend paths).

**Primary recommendation:** Fix RUNTIME-01 inside `FutureContinuation.complete`, not `resumeWith` alone.
Fix ERASURE-01 by appending `descriptorOf(trailingUsingParam.type to emptyMap())` (guarded by
`listOfNotNull`) to `overloadKey`'s existing `joinToString` call, mirroring `VarargOverloadDisambiguation`'s
established idiom. Extend (don't duplicate) the existing pinned regression tests in both modules — the exact
test bodies to change are identified below.

## RUNTIME-01: Measured Fix Mechanism

### Current code (re-verified this session, `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala`)

```scala
final class FutureContinuation[T] extends Continuation[T]:
  private val promise = Promise[T]()

  def future: Future[T] = promise.future

  override def getContext: CoroutineContext = EmptyCoroutineContext.INSTANCE

  // kotlin.Result is an inline class: a success arrives as the bare value, a failure as a Result.Failure box.
  override def resumeWith(result: Any): Unit = result match
    case failure: Result.Failure => complete(Failure(failure.exception))
    case value: T @unchecked => complete(Success(value))

  private[runtime] def complete(outcome: Try[T]): Unit =
    if !promise.tryComplete(outcome) then
      FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome $outcome")

extension (companion: Future.type)
  def fromSuspend[T](call: Continuation[T] ?=> T | CoroutineSuspended): Future[T] =
    given continuation: FutureContinuation[T] = FutureContinuation[T]()
    Try(call) match
      case Success(CoroutineSuspended()) => ()
      case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))
    continuation.future
```

**Two independent call paths both reach `complete`:**
1. **The did-not-suspend fast path** (this phase's SC1, `fromSuspend`'s own `case outcome =>` branch): the
   raw compiled suspend call returns its value directly (no suspension), and `fromSuspend` calls
   `continuation.complete(outcome.map(_.asInstanceOf[T]))` — `resumeWith` is never invoked at all on this
   path.
2. **The suspended-then-resumed path**: a later JVM thread calls `continuation.resumeWith(result)`, which
   itself calls `complete(Success(value))`.

**This means `complete` is the single correct fix location** — fixing only inside `resumeWith` (as the
CONTEXT.md's candidate (a) phrasing might suggest in isolation) would miss path 1, which is exactly the path
this phase's own SC1 names ("did-not-suspend fast path").

### Bytecode verification (this session, real `javap` against the resolved dependency jars)

**`kotlin.Unit` (from `kotlin-stdlib-2.3.21.jar`, resolved via the Gradle wrapper distribution):**
```
public final class kotlin.Unit {
  public static final kotlin.Unit INSTANCE;
  private kotlin.Unit();
  public java.lang.String toString();   // returns "kotlin.Unit"
  static {};                             // constructs exactly once, stores to INSTANCE
}
```
No `equals`/`hashCode` override — falls back to `java.lang.Object`'s reference-identity default. Confirms:
`kotlin.Unit.INSTANCE` is a genuine, singly-constructed JVM singleton, safe for `eq`-based reference
comparison with zero risk of two distinct `kotlin.Unit` instances ever existing on the same JVM.

**`scala.runtime.BoxedUnit` (from `scala-library-3.8.3.jar`, resolved via the project's own Gradle cache):**
```
public final class scala.runtime.BoxedUnit implements java.io.Serializable {
  public static final scala.runtime.BoxedUnit UNIT;
  private java.lang.Object readResolve();   // returns UNIT (serialization singleton preservation)
  public boolean equals(java.lang.Object);  // reference-identity (if_acmpne) — not structural
  public java.lang.String toString();       // returns "()"
  static {};                                 // constructs exactly once, stores to UNIT
}
```
Confirms: Scala's `()`, when boxed into any generic/erased position (exactly what happens when a Scala
`Unit` value flows through `T` inside `Try[T]`/`Future[T]`), is always represented by this same singleton —
this is standard, unconditional Scala compiler behavior for boxing `Unit`, never a fresh allocation. `().
asInstanceOf[T]` at a generic call site always produces a reference to this exact object.

### Recommended fix shape (measured, not assumed)

```scala
private[runtime] def complete(outcome: Try[T]): Unit =
  val normalized = outcome match
    case Success(value) if value.asInstanceOf[AnyRef] eq kotlin.Unit.INSTANCE =>
      Success(().asInstanceOf[T])
    case other => other
  if !promise.tryComplete(normalized) then
    FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome $normalized")
```

This is candidate (a) from CONTEXT.md's discretion list, applied at the `complete` choke point rather than
`resumeWith` alone. It requires no change to `resumeWith`'s own `Result.Failure`-vs-value pattern match, no
new type-class machinery (ruling out candidate (b) — `Future.fromSuspend[T]`'s type parameter has no place
to thread evidence without changing its public signature, which the CONTEXT.md's "must not regress" note
argues against touching unnecessarily), and no mapper/emitter-level special case (ruling out candidate (c)
— the bug is generic-boxing-only, has nothing to do with what TASTY/bytecode Kettle emits, and a
mapper-level fix could not distinguish "this call happens not to suspend" from "this call suspends," both
of which flow through the same generic `T` regardless of emission shape).

### False-positive risk (explicitly argued, per CONTEXT.md's own request)

**Can a legitimate non-`Unit` `T` ever produce a value reference-identical to `kotlin.Unit.INSTANCE`?** No,
and provably so: `kotlin.Unit` is `final`, has exactly one `private` constructor invoked exactly once (in
its own `<clinit>`), and there is no other code path in the entire JVM that can construct a second
`kotlin.Unit` instance or otherwise obtain a reference identical to `INSTANCE` — `eq`-matching it is
therefore matching one specific, unforgeable object, never a coincidental collision. The only way
`resumeWith`/`complete` ever receives a value that IS `kotlin.Unit.INSTANCE` is if the real compiled Kotlin
suspend call genuinely resumed with that exact object — which happens if and only if the call's real,
compiled return value is Kotlin's `Unit`. Converting that to Scala's `()` is correct by construction: `Unit`
carries no data, so no information is lost, and no legitimate `T` other than a `Unit`-shaped one can ever
produce this reference. (A theoretical edge case — a suspend fun statically declared to return `kotlin.Any`
that happens, at runtime, to evaluate to the `Unit` singleton — still converts safely: `scala.runtime.
BoxedUnit.UNIT` is itself a valid `Any`/`AnyRef` instance, so the cast to `T` remains sound; nothing
downstream in `kettle-runtime` ever casts a resumed value back to `kotlin.Unit`'s own type.)

### Regression-safety for existing non-`Unit` tests

`CoroutineSuspendedIdentityTest`, `DoubleResumeWithTest`, and `FutureContinuationOutcomesTest` (read in full
this session, see Code Examples below) exercise `Int`/`Integer`-typed outcomes exclusively — none of their
resumed values is ever `kotlin.Unit.INSTANCE`, so the new `case Success(value) if value eq kotlin.Unit.
INSTANCE` branch never matches for any of them; they fall straight through to the unchanged `case other =>
other` branch, producing byte-for-byte identical behavior. This satisfies the "must not regress" instruction
in CONTEXT.md's Claude's Discretion section.

## ERASURE-01: Measured Fix Mechanism

### Current code (re-verified this session, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt:104-106`)

```kotlin
fun overloadKey(def: Scala3DefDef): String = def.name +
    (listOfNotNull(def.receiverParam) + def.contextParams + def.params)
        .joinToString("", "(", ")") { descriptorOf(it.type to emptyMap()) }
```

`trailingUsingParam` (the `using Continuation[T]` clause synthesized only for a suspend-derived
`Scala3DefDef`, see `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:338`) is never
consulted, so a suspend fn and a same-own-params non-suspend twin collide on `overloadKey`.

### The already-shipped sibling pattern to mirror (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt:42-51`)

```kotlin
fun descriptorsOf(def: Scala3DefDef): ForwarderDescriptors? {
    val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
    val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
    val own = def.params.map { it.type }
    val trailing = listOfNotNull(def.trailingUsingParam?.type)
    val effectiveReturn = if (def.isSuspend) Scala3TypeRef.OBJECT else def.returnType
    val host = JvmDescriptors.methodDescriptor(leading + own + trailing, effectiveReturn, typeParamBounds)
    ...
```

This function (the emitter-side analog, driving `VarargOverloadDisambiguationSuspendTest.kt`) already
correctly appends `trailingUsingParam` AFTER `own` params when computing its own descriptor key — confirming
both (a) the correct position (trailing, after `params`, matching `Scala3TreePickler`'s own real pickling
order) and (b) that this exact problem was already solved once in the sibling module; `JvmErasure.
overloadKey` in `kettle-mapper` is the one place this pattern was never applied.

### Recommended fix shape (measured, not assumed)

```kotlin
fun overloadKey(def: Scala3DefDef): String = def.name +
    (listOfNotNull(def.receiverParam) + def.contextParams + def.params + listOfNotNull(def.trailingUsingParam))
        .joinToString("", "(", ")") { descriptorOf(it.type to emptyMap()) }
```

Verified safe to reuse `descriptorOf` unmodified on `trailingUsingParam.type`: `Continuation<T>`
(`Scala3TypeRef("kotlin.coroutines", "Continuation", typeArguments = listOf(T))`, per `Scala3TypeRef.
continuation` at `kettle-model/.../Scala3Tree.kt:89-90`) is an *applied* type whose `simpleName` is not
`"Array"`, so `descriptorOf`'s existing applied-type branch (`JvmErasure.kt:85-87`) recurses on the raw
(type-argument-stripped) ref, landing in the final `else` branch and producing the constant descriptor
`Lkotlin/coroutines/Continuation;` regardless of `T` — correct JVM-erasure behavior (every `Continuation<T>`
erases identically, exactly like any other generic reference type) and requires zero change to
`descriptorOf` itself.

### Mirroring investigation (CONTEXT.md's open question — resolved this session)

**Question:** does `overloadKey`'s fix need mirroring anywhere `JvmDescriptors`/similar erasure tables are
hand-duplicated?

**Answer: No — confirmed via direct grep, genuinely single-file.**
- `grep -rn "overloadKey"` across the whole repo shows `overloadKey` is defined exactly once
  (`kettle-mapper/JvmErasure.kt:104`) and consumed at exactly two call sites, both inside `kettle-mapper`:
  `KotlinToScala3Mapper.resolveDefaultOverloadCollisions` (line 1055) and `CaseClassSynthesis.
  copyOverloads` (line 89, plus its `seen` set seed at line 89). Neither `kettle-tasty-emitter`'s
  `JvmDescriptors.kt` nor any other module defines an `overloadKey`-shaped function at all — there is
  nothing there to mirror.
- `JvmDescriptors.kt`'s own file header (re-read this session) explicitly documents itself as a deliberate,
  hand-duplicated *erasure-table* copy of `JvmErasure.kt`'s `descriptorOf`/`internalNameOf` pair specifically
  — not of `overloadKey`, which is a `kettle-mapper`-only collision-guard concept with no analog needed in
  the emitter (the emitter's own analogous need, vararg-overload collision detection, is served by
  `VarargOverloadDisambiguation.descriptorsOf`/`keyOf`, which — as shown above — already independently and
  correctly includes `trailingUsingParam`, so it does not share this bug and needs no change).
- `CaseClassSynthesis.copyOverloads`'s only `Scala3DefDef` construction sites (`fullArityCopy`, per-candidate
  `copy` overloads) never set `trailingUsingParam` (data-class `copy`/`unapply`/`apply` are never
  suspend-derived) — confirmed by `Scala3Tree.kt`'s own `init` invariant (`(trailingUsingParam != null) ==
  isSuspend`) plus direct reading of `CaseClassSynthesis.kt`. The fix is therefore a no-op for this call
  site (its appended segment is always the empty string), satisfying SC3 for this consumer too.

**Conclusion:** the fix is genuinely confined to `JvmErasure.kt`'s single `overloadKey` function. No
`JvmDescriptors.kt` (or any other file) mirroring is needed for ERASURE-01 specifically.

### Exact regression test to extend (Phase 54's own pinned test, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt:284-306`)

```kotlin
@Test
fun `a suspend and non-suspend pair whose own params erase identically collide on overloadKey yet both are kept`() {
    val plain = KFunctionDecl("tally", INT_REF, valueParameters = listOf(KValueParam("xs", LIST_OF_STRING_REF)))
    val suspend = KFunctionDecl(
        "tally", INT_REF,
        valueParameters = listOf(KValueParam("xs", LIST_OF_INT_REF)),
        isSuspend = true,
    )
    val file = KFileDecl(PKG, "Suspend.kt", topLevelFunctions = listOf(plain, suspend))
    val result = mapModule(KModule(listOf(file)))

    assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
    assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
    val (suspendDef, plainDef) = pairNamed(result.units.single().unit.objectDef!!.methods, "tally")
    assertEquals(
        JvmErasure.overloadKey(suspendDef),
        JvmErasure.overloadKey(plainDef),
        "overloadKey ignores the trailing Continuation, so both own-param lists erase to the same key",
    )
    assertNull(plainDef.defaultForward)
    assertNull(suspendDef.defaultForward)
}
```

This test currently PINS the collision as expected/harmless-today behavior (`assertEquals`). After the fix,
this is the exact test whose central assertion must flip: `assertNotEquals(JvmErasure.overloadKey
(suspendDef), JvmErasure.overloadKey(plainDef), ...)`, with the test name/comment updated to reflect the new
guarantee ("...no longer collide on overloadKey, both are kept"). The rest of the fixture (same `tally`
name, `List<String>` vs `List<Int>` own params — both erase identically to `Ljava/util/List;`, isolating the
`trailingUsingParam` contribution as the only source of the now-required distinction) needs no change — it
remains the precise minimal base case. This is the single most load-bearing regression test for SC2; the
plan should extend this test in place, not duplicate it elsewhere, per CONTEXT.md's own instruction to
"reuse/extend Phase 54's own pinned test."

**Note for planning:** the test's own `assertTrue(result.diagnostics.isEmpty())`/`assertTrue(result.
unsupported.isEmpty())` assertions and the fixture construction are unaffected by the fix — only the
`overloadKey` equality assertion itself needs to invert.

## Architecture Patterns

### Recommended approach for both fixes
Both fixes are pure, additive branches into already-correct control flow — no restructuring, no new types,
no new files. This matches the "measured and fix" pattern CONTEXT.md names for Phase 51/53/54's own
precedent: root-cause already fully understood, fix is the smallest change that closes the gap without
touching unrelated code.

### Test idiom to follow, kettle-runtime (Scala, JUnit 5)
The three existing test files share one shape: `Using.resource(new WarningCapture(loggerName)) { capture =>
... }` for anything exercising the double-resume log-and-drop path, plain `@Test def \`description\`():
Unit = ...` otherwise, and `Future.fromSuspend[Integer] { c ?=> SuspendFixtureKt.someFixture(args, c).
asInstanceOf[Integer | CoroutineSuspended] }` for anything driving a real compiled Kotlin fixture through
the public API. A new Unit-returning-fixture test should follow `FutureContinuationOutcomesTest`'s own
`` `synchronous success completes before fromSuspend returns` `` shape exactly, but assert `assertSame((),
result)` (or equivalently `assertTrue(result.asInstanceOf[AnyRef] eq ().asInstanceOf[AnyRef])`) instead of
`assertEquals(42, result)` — a reference/identity check, matching this phase's own SC1 wording ("asserted by
reference/identity check, not a type check alone").

### Test idiom to follow, kettle-mapper (Kotlin, JUnit 5, hand-built `KModule` fixtures)
`SuspendMappingTest.kt` builds `KFunctionDecl`/`KValueParam`/`KFileDecl`/`KModule` fixtures directly (no
TASTY bytes, no scalac) and asserts on the mapped `Scala3DefDef` tree — this is the correct, already-
established level for the ERASURE-01 regression test (a pure `overloadKey` computation, no runtime/emitter
involvement needed).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Detecting whether a resumed `Any` is Kotlin's `Unit` singleton | A type-tag/reflection-based `isInstanceOf[Unit]` check | Direct `eq` reference comparison against `kotlin.Unit.INSTANCE` | An `isInstanceOf` check is explicitly the WRONG mechanism here — this phase's own SC1 states both singletons pass an `isInstanceOf[Unit]` check due to how `kotlin.Unit`/Scala `Unit` interact with JVM erasure; only reference identity distinguishes them |
| A generic erasure-aware descriptor computation for `trailingUsingParam` | A new bespoke descriptor function | The existing `descriptorOf` (already handles applied/generic types correctly, already used for every other param) | `descriptorOf` already correctly erases `Continuation<T>` to a constant descriptor with zero new code needed — verified this session by tracing its applied-type branch |

**Key insight:** Both fixes are "extend the existing, already-correct machinery by one more input," not
"build something new" — the underlying descriptor/reference-comparison machinery Kettle needs already
exists and is already proven correct elsewhere in the same codebase (`VarargOverloadDisambiguation` for the
descriptor pattern, `CoroutineSuspended.unapply` for the reference-identity-matching idiom already used one
file away in the same module).

## Common Pitfalls

### Pitfall 1: Fixing `resumeWith` instead of (or without) `complete`
**What goes wrong:** A fix placed only inside `resumeWith`'s pattern match would miss `Future.fromSuspend`'s
own did-not-suspend fast path entirely, since that path calls `continuation.complete(...)` directly and
never invokes `resumeWith`.
**Why it happens:** CONTEXT.md's own phrasing ("inside `resumeWith`") can read as naming a single location;
the actual control flow has two independent entry points converging on `complete`.
**How to avoid:** Place the fix inside `complete(outcome: Try[T])`, which both paths already funnel through.
**Warning signs:** A fix that passes `CoroutineSuspendedIdentityTest`/`DoubleResumeWithTest` (which drive
`resumeWith` directly) but still fails a new fast-path Unit test built the way
`FutureContinuationOutcomesTest`'s own `` `synchronous success...` `` test is built (via `Future.
fromSuspend`, no explicit `resumeWith` call).

### Pitfall 2: Using `==`/`equals` instead of `eq` for the Unit-singleton check
**What goes wrong:** `scala.runtime.BoxedUnit.equals` (decompiled this session) already reduces to
reference identity (`if_acmpne`), but `kotlin.Unit` has no `equals` override at all, so `==` would fall back
to whatever `Any`/`AnyRef` default applies at the call site — for two genuinely different singleton types
(`kotlin.Unit` vs whatever `T` actually is), structural `==` could behave unpredictably or simply never
match, silently leaving the bug unfixed for edge-case `T`s.
**Why it happens:** `==`/`equals` "feels" more idiomatic in application code, but this phase's own SC1
explicitly requires the check be identity-based, not merely a type check — and only `eq` (reference
identity) actually pins the ONE object this fix is allowed to match.
**How to avoid:** Use Scala's `eq` (`AnyRef` reference equality) exclusively, matching the existing idiom
already used in the same module (`CoroutineSuspended.unapply`: `value.asInstanceOf[AnyRef] eq instance`).
**Warning signs:** A new test built the way `CoroutineSuspendedIdentityTest`'s own `` `matching uses
reference identity, not equals` `` test is built (an `alwaysEqual` object overriding `equals` to always
return `true`) would catch a `==`-based mistake immediately if such a test is added for the Unit-boxing fix
too — worth considering as a companion regression test.

### Pitfall 3: Forgetting `overloadKey`'s new segment must be a no-op for every non-suspend `Scala3DefDef`
**What goes wrong:** Any change to `overloadKey` that alters the computed key for an EXISTING non-suspend
def (e.g. appending a placeholder even when `trailingUsingParam` is null) would move golden bytes across
every existing default-argument-overload and `copy`-overload fixture, violating SC3.
**Why it happens:** An implementer might reach for a fixed-arity tuple/separator scheme instead of
`listOfNotNull`, accidentally changing the key's shape even when there's nothing to append.
**How to avoid:** Use `listOfNotNull(def.trailingUsingParam)` (matching the existing `listOfNotNull
(def.receiverParam)` idiom already in the same function) so the appended segment is genuinely empty — not a
placeholder — when `trailingUsingParam` is null.
**Warning signs:** Any diff in `DefaultArgumentGroundTruthTest`, `CaseClassSynthesis`-related tests, or any
other pre-existing `overloadKey`-consuming test's golden output after the fix.

## Code Examples

### `FutureContinuation.complete` — current (unfixed) state
```scala
// Source: kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala:24-26 (read this session)
private[runtime] def complete(outcome: Try[T]): Unit =
  if !promise.tryComplete(outcome) then
    FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome $outcome")
```

### `CoroutineSuspended.unapply` — the existing reference-identity idiom to mirror
```scala
// Source: kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala (read this session)
def unapply(value: Any): Boolean = value.asInstanceOf[AnyRef] eq instance
```

### `JvmErasure.overloadKey` — current (unfixed) state
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt:104-106 (read this session)
fun overloadKey(def: Scala3DefDef): String = def.name +
    (listOfNotNull(def.receiverParam) + def.contextParams + def.params)
        .joinToString("", "(", ")") { descriptorOf(it.type to emptyMap()) }
```

### `VarargOverloadDisambiguation.descriptorsOf` — the existing trailing-param-inclusion idiom to mirror
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt:41-51 (read this session)
val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
val own = def.params.map { it.type }
val trailing = listOfNotNull(def.trailingUsingParam?.type)
val effectiveReturn = if (def.isSuspend) Scala3TypeRef.OBJECT else def.returnType
val host = JvmDescriptors.methodDescriptor(leading + own + trailing, effectiveReturn, typeParamBounds)
```

## State of the Art

N/A — this phase closes internal tech debt using already-established, already-shipped patterns from the
same codebase (v1.7, Phases 50-54). There is no external ecosystem "state of the art" axis here; the fix
mechanisms are entirely internal to Kettle's own mapper/runtime modules.

## Open Questions

None remaining that block planning. Both fix mechanisms are measured, both regression-test extension points
are identified with exact line numbers, and the mirroring question CONTEXT.md flagged as open is resolved
(no mirroring needed).

One minor implementation-detail choice left for the planner/executor, not blocking: whether to add a
dedicated `` `matching uses reference identity, not equals` ``-style companion test for the Unit-boxing fix
(mirroring `CoroutineSuspendedIdentityTest`'s own such test for the suspension sentinel) — recommended but
not strictly required by the phase's three success criteria, which only require the reference/identity
assertion on the positive case (SC1) and the existing three test files staying green (SC3).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 everywhere (Kotlin: `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`; Scala: `kettle-runtime`, via the same JUnit 5 platform — `kettle-runtime`'s test sources are Kotlin fixtures + Scala test classes compiled together, see `kettle-runtime/build.gradle.kts`) |
| Config file | `kettle-runtime/build.gradle.kts` (existing, no changes needed), `kettle-mapper/build.gradle.kts` (existing, no changes needed) |
| Quick run command | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.*"` (RUNTIME-01) and `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (ERASURE-01) |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-runtime:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks` (per-leg; matches 55-VALIDATION.md's own precedent, with `:kettle-runtime:test` added since this phase touches that module directly for the first time in the v1.7/v2.0 regression chain), each leg also with `-PscalaTestVersion=3.3.8` for the LTS leg |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| RUNTIME-01 | `Future.fromSuspend`'s did-not-suspend fast path resumes holding Scala's real `()`, verified by reference identity | unit/integration | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.FutureContinuationOutcomesTest"` | ❌ Wave 0 — new test case needed (extend `FutureContinuationOutcomesTest.scala`) |
| RUNTIME-01 (regression) | Existing non-`Unit` CPS outcome tests stay green | unit/integration | `./gradlew :kettle-runtime:test` (whole module) | ✅ `CoroutineSuspendedIdentityTest.scala`, `DoubleResumeWithTest.scala`, `FutureContinuationOutcomesTest.scala` all exist |
| ERASURE-01 | `overloadKey` includes `trailingUsingParam`; suspend/non-suspend twin never collides | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` | ✅ Pinned test exists at `SuspendMappingTest.kt:284-306` — needs its central assertion flipped from `assertEquals` to `assertNotEquals`, not a new file |
| ERASURE-01 (regression) | Existing default-argument/`copy`-overload collision behavior unchanged | unit | `./gradlew :kettle-mapper:test` (whole module, 271 tests per 55-GATE-EVIDENCE.md's own count) | ✅ Existing suite |
| SC3 | Full v1.7 suspend-fixture regression suite (Phases 51-55) stays green, zero golden-byte movement on non-Unit paths | integration | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-runtime:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks` both legs | ✅ Existing suite (per-module counts recorded in `55-GATE-EVIDENCE.md`: `kettle-compiler-plugin:test` 523 tests, `kettle-mapper:test` 271, `kettle-runtime:test` 14, `kettle-tasty-emitter:test` 534) |

### Sampling Rate
- **Per task commit:** the targeted module test filter for whichever fix the task touches (`:kettle-runtime:test --tests "dev.kettle.runtime.*"` or `:kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"`)
- **Per wave merge:** full module suites for both touched modules (`:kettle-runtime:test`, `:kettle-mapper:test`), default leg, plus the `-PscalaTestVersion=3.3.8` leg
- **Phase gate:** the seven-module full-suite command above, both legs, matching 55-VALIDATION.md's own precedent — full suite green (zero golden-byte movement on non-Unit/non-suspend paths) before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] A new Unit-returning fixture function in `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` — none of the four existing fixtures (`syncSuccess`, `syncThrow`, `asyncSuccess`, `asyncFailure`, `resumesTwice`) returns `Unit`; the planner should decide whether a synchronous-only Unit fixture (matching SC1's specific "did-not-suspend fast path" wording) suffices, or whether an async Unit-returning fixture is also warranted for completeness (not required by SC1's literal wording, which names only the fast path).
- [ ] A new test case in `kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala` (or a new dedicated file, planner's choice) asserting reference identity (`eq`) between the resumed value and `()`/`BoxedUnit.UNIT`, not merely `isInstanceOf[Unit]` or `==` — per SC1's explicit wording.
- Framework install: none — JUnit 5 is already wired in both `kettle-runtime` and `kettle-mapper`.

*(No gaps for ERASURE-01 — the exact test to extend already exists at `SuspendMappingTest.kt:284-306`.)*

## Sources

### Primary (HIGH confidence — this session's own direct verification)
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` — read in full this session
- `kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala` — read in full this session
- `kettle-runtime/src/main/scala/dev/kettle/runtime/Continuation.scala` — read in full this session
- `kettle-runtime/src/test/scala/dev/kettle/runtime/{FutureContinuationOutcomesTest,CoroutineSuspendedIdentityTest,DoubleResumeWithTest}.scala` — read in full this session
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` — read in full this session
- `kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala` — read in full this session
- `kettle-runtime/build.gradle.kts` — read this session (module structure, purity-guard, mixed Kotlin/Scala test compilation)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` — read in full this session
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` (lines 55-100) — read this session
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines 1030-1120, plus `overloadKey`/`trailingUsingParam`/`isSuspend && hasDefault` grep hits) — read this session
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` (lines 1-45, 240-340) — read in full this session
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` (lines 1-70) — read this session
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (lines 300-370, `Scala3TypeRef.continuation` at line 89-90) — read this session
- Real `javap -p -c` decompile of `kotlin.Unit` from `kotlin-stdlib-2.3.21.jar` (resolved Gradle wrapper distribution) — run this session
- Real `javap -p -c` decompile of `scala.runtime.BoxedUnit` from `scala-library-3.8.3.jar` (resolved Gradle cache) — run this session
- `.planning/milestones/v1.7-phases/53-suspend-class-interface-members/53-GATE-EVIDENCE.md` (lines 85-140) — read this session, the original RUNTIME-01 disclosure
- `.planning/milestones/v1.7-phases/54-overloaded-suspend-non-suspend-pairs/54-GATE-EVIDENCE.md` — grepped this session, second RUNTIME-01/ERASURE-01 confirmation
- `.planning/milestones/v1.7-phases/55-milestone-acceptance-real-end-to-end-proof/55-VALIDATION.md` — read in full this session, source for the Validation Architecture test commands/counts
- `.planning/phases/56-tech-debt-paydown-kettle-runtime-jvmerasure/56-CONTEXT.md` — read in full this session
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 56 section, lines 238-252) — read this session
- `.planning/config.json` — read this session (`nyquist_validation: true`, confirming the Validation Architecture section is required)

### Secondary / Tertiary
None — this phase's scope is entirely internal to the repo's own already-written code and already-measured
gate evidence; no external library/ecosystem research was needed or performed. Context7/WebSearch were
deliberately not used since the highest-confidence source available (the repo's own source code plus direct
`javap` bytecode verification) already answers every question the phase raises.

## Metadata

**Confidence breakdown:**
- RUNTIME-01 fix mechanism: HIGH — verified via direct source reading plus real bytecode decompile of both
  singleton classes involved; false-positive risk explicitly argued and ruled out.
- ERASURE-01 fix mechanism: HIGH — verified via direct source reading of the exact function to change, its
  only consumers, and an already-shipped sibling implementation of the identical pattern; mirroring question
  resolved via grep, not assumption.
- Test extension points: HIGH — exact file/line numbers identified for both the new fast-path Unit test
  (RUNTIME-01) and the existing pinned test to flip (ERASURE-01).
- Regression-safety (SC3): HIGH — traced every existing `overloadKey`/`complete` consumer and confirmed the
  new code path is a provable no-op for every non-triggering existing case.

**Research date:** 2026-09-28
**Valid until:** No expiry pressure — this is internal-repo-only research with no external dependency-version
exposure; remains valid until the two target files (`FutureContinuation.scala`, `JvmErasure.kt`) are
next modified by an unrelated phase.
