# Phase 49 Plan 01: Suspend ABI Ground Truth -- Verdict

This document settles the two compiled-ABI facts the rest of v1.7 is built on. Phase 50 binds
`COROUTINE_SUSPENDED` in the new `kettle-runtime` module; Phase 51 emits TASTY shaped by the suspend
descriptor. Both consume the facts recorded here, not guesses. Every number below is quoted from this
phase's OWN committed, re-runnable test --
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt` -- and its real run
transcript, `evidence/49-01-suspend-abi-ground-truth.txt`, not from `.planning/research/STACK.md`, which is
a different session's evidence.

## SC1 -- ABI shape invariance

> A written verdict, backed by real `javap`/compiled-output evidence on the exact pinned Kotlin 2.4.0
> toolchain, records that the suspend ABI shape (`Continuation<T>` appended last, return erased to
> `Object`) is byte-identical across a synchronous-fast-path fixture and a genuinely-suspending fixture --
> tail-call-optimization/suspension-point shape does not change the external signature.

## Verdict: PASS

Both fixtures compile to the identical descriptor, and a primitive return is still erased to `Object`. From
`evidence/49-01-suspend-abi-ground-truth.txt`'s `## Machine-readable` block, verbatim:

```
ABI-DESCRIPTOR-GENUINELY-SUSPENDS: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
ABI-DESCRIPTOR-NEVER-SUSPENDS: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
ABI-DESCRIPTOR-IDENTICAL: yes
ABI-DESCRIPTOR-PRIMITIVE-RETURN: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
ABI-DESCRIPTOR-NONSUSPEND-CONTROL: (I)Ljava/lang/String;
ABI-DESCRIPTOR-SUSPEND-FUNCTION-TYPE-PARAM: (Lkotlin/jvm/functions/Function2;)Ljava/lang/String;
```

`genuinelySuspends` (a real `suspendCoroutine` call) and `neverSuspends` (a synchronous fast path kotlinc
can tail-call-optimize) compile to the same descriptor, `(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`
-- the `Continuation` parameter is appended last, and the return is erased to `Object` regardless of whether
the function's body actually suspends. `primitiveReturn`, declared `: Int`, compiles to that exact same
descriptor -- never `...)I` and never a boxed `Integer` descriptor -- confirming the erasure applies even to
primitive-returning suspend functions. The falsifiability control, `plainString` (a non-suspend function
with the same parameter list), compiles to the visibly different `(I)Ljava/lang/String;`, proving the
harness can actually distinguish a suspend descriptor from a non-suspend one rather than trivially agreeing
on everything. `higherOrder`, a suspend function TYPE parameter, compiles to
`(Lkotlin/jvm/functions/Function2;)Ljava/lang/String;` -- SC4 supporting evidence that the suspend function
TYPE's arity is bumped 1 -> 2 with `Continuation` folded in as the extra `Function2` parameter.

## SC2 -- the real COROUTINE_SUSPENDED accessor

> The real, public JVM accessor for `COROUTINE_SUSPENDED` is confirmed via direct `javap` decompilation
> against the pinned `kotlin-stdlib` jar and pinned in the same verdict doc, distinguishing it from any
> private/internal path.

## Verdict: PASS

From `evidence/49-01-suspend-abi-ground-truth.txt`'s `## Machine-readable` block, verbatim:

```
SENTINEL-ACCESSOR-CALL-OWNER: kotlin/coroutines/intrinsics/IntrinsicsKt
SENTINEL-ACCESSOR-DECLARING-CLASS: kotlin/coroutines/intrinsics/IntrinsicsKt__IntrinsicsKt
SENTINEL-ACCESSOR-DECLARING-CLASS-PUBLIC: no
SENTINEL-ACCESSOR-NAME-AND-DESCRIPTOR: getCOROUTINE_SUSPENDED ()Ljava/lang/Object;
SENTINEL-SINGLETON-IDENTITY-STABLE: yes
SENTINEL-CORE-REFLECTION-WITHOUT-SETACCESSIBLE: IllegalAccessException
```

**The single fact Phase 50 consumes, stated explicitly and unambiguously:** call
`kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()` (descriptor `()Ljava/lang/Object;`), a
normal compiled static call against the PUBLIC facade `kotlin.coroutines.intrinsics.IntrinsicsKt`; the
method is really declared on the package-private `kotlin.coroutines.intrinsics.IntrinsicsKt__IntrinsicsKt`,
so plain `Class.getMethod(...).invoke(null)` throws `IllegalAccessException` and must not be used; the
returned value is the `CoroutineSingletons.COROUTINE_SUSPENDED` enum constant and is reference-stable across
repeated invocations.

The public facade `IntrinsicsKt` declares no `getCOROUTINE_SUSPENDED` method of its own -- it extends
`IntrinsicsKt__IntrinsicsKt` and inherits the accessor. `IntrinsicsKt__IntrinsicsKt` is itself
package-private (no `public` modifier on its class declaration, confirmed independently by both the
committed ASM test's `ACC_PUBLIC == 0` assertion and the exploratory `javap` transcript in the evidence
file), and it declares `public static final Object getCOROUTINE_SUSPENDED()`. A `MethodHandles.publicLookup()`
invocation against the public facade resolves and succeeds with no `setAccessible` call, returns the same
reference on two invocations, and that reference is `kotlin.coroutines.intrinsics.CoroutineSingletons.COROUTINE_SUSPENDED`
by direct field-identity comparison (`assertSame`). Plain core reflection
(`Class.forName("kotlin.coroutines.intrinsics.IntrinsicsKt").getMethod("getCOROUTINE_SUSPENDED").invoke(null)`)
throws `IllegalAccessException`, because the resolved `Method`'s declaring class is the package-private
implementation class, not the public facade -- a real, measured JVM access-control asymmetry between core
reflection (checks the declaring class) and both real `invokestatic` and `MethodHandles.publicLookup()`
(check the symbolic reference's class).

## New findings

1. **`49-RESEARCH.md` predicted `IntrinsicsKt` would show a delegated static forwarder for
   `getCOROUTINE_SUSPENDED`; the real bytecode does not.** The multifile facade `IntrinsicsKt` declares only
   a single private no-arg constructor (`descriptor: ()V`) and inherits every method, including
   `getCOROUTINE_SUSPENDED`, from its superclass `IntrinsicsKt__IntrinsicsKt` -- confirmed by both the
   committed ASM test (`facade.methods.none { it.first == "getCOROUTINE_SUSPENDED" }`) and the exploratory
   `javap` output in the evidence file. This is also exactly why plain core reflection on the facade fails:
   there is no forwarder body on `IntrinsicsKt` for `Class.getMethod` to resolve to; the JVM's normal method
   resolution walks up to the real (package-private) declaring class instead.
2. No other divergence from the plan's pre-measured expected values was observed: every `ABI-*` and
   `SENTINEL-*` value in the evidence file's machine-readable block matches the plan's `important_context`
   predictions exactly, including the `ACC_FINAL` flag on the accessor, which the plan itself flagged as
   possibly absent and to be dropped from the assertion if unmeasured -- it was present, so the assertion
   was kept as written.

## What this verdict does NOT claim

- It is pinned to `kettleKotlinVersion=2.4.0` (resolved `kotlin-stdlib-2.4.0.jar`,
  SHA-256 `ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c`) and says nothing about the
  suspend ABI or accessor shape under any other kotlinc version.
- It measures the ABI of a suspend function DECLARATION only. It does not claim anything about suspend
  function TYPES beyond the one compiled descriptor recorded here
  (`ABI-DESCRIPTOR-SUSPEND-FUNCTION-TYPE-PARAM`) -- plan 49-02 owns the two front-ends' pre-lowering views of
  that same construct (SC4's IR/metadata half).
- It does not claim any Kettle mapper/emitter support for suspend functions exists. The Kettle IR plugin ran
  during every compile in this evidence (it is attached by `KettleCompilation.compile`), and it emitted no
  diagnostics for the suspend fixture (`none observed`, captured directly from `result.messages` via a
  throwaway scratch measurement); this says nothing about what a future mapper/emitter will do with the
  `isSuspend` flag Phase 51 consumes.

## Consumed by

- **Phase 50 (SUSPEND-06/07):** binds `Continuation[T]` and the `COROUTINE_SUSPENDED` sentinel in the new
  `kettle-runtime` module to the real call form named in the SC2 verdict above
  (`IntrinsicsKt.getCOROUTINE_SUSPENDED()`, never `getMethod(...).invoke(...)`), and uses
  `SENTINEL-SINGLETON-IDENTITY-STABLE: yes` as the basis for its own reference-identity regression test.
- **Phase 51 (SUSPEND-02):** shapes new union-return-type and trailing-`using`-clause TASTY emission around
  the SC1 verdict's invariant descriptor `(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`, which
  holds regardless of whether the mapped function actually suspends.
