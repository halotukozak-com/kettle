# 235-06 DIAGNOSIS: arity-23 function type in arrow-functions

SCRATCH used: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p235-06` (logs, `out/` with plain and derived jars, TASTY print, candidate results, `parity/` digests, `scratch-src/` scratch tests that were never committed).
Cut: `origin/main` `b78a5d9f2`. Branch pushed as `fix/function-arity-above-22` (worktree branch name differs locally). Merge gate: the plan names #228 and #231 era PRs; the fix touches only `Scala3TypeMapping.kt`, which none of the open PRs (#244 testkit probe, #245 ci) edit, so the branch does not depend on #244.
Module key: `arrow-functions` (exists). The plan's files exist: `Scala3TypeMapping.kt`, `Scala3TypeMappingTest.kt`; `ArrowFunctionArityProofTest.kt` is new.

## Commands

1. Derive and check on 3.10.1 (scratch test, derived jar copied to SCRATCH): `./gradlew :kettle-testkit:test --rerun --tests '*ScratchFunctionsDumpTest' -PscalaTestVersion=3.10.1`
   `SCALACSUM 895 ok=1 failed=1 unref=893` (members, ok, failed, unreferenced).
2. Real dotc printer (`DerivedTastyLoadSweep.readTasty`) on `arrow/core/Partials$package.tasty`, `javap -p -s` on plain and derived classes, `unzip -l` on kotlin-stdlib, and hand-written spellings compiled with `ScalaOracle.compile` (`-Werror`) against kotlin-stdlib.

## The failing member (verbatim)

```
FAILED arrow.core.Partials$package.partially22Effect [Error] Cannot resolve reference to type kotlin.jvm.functions.type.Function23. (Surface.scala:3)
```
Only one member of the module fails; 893 of 895 are unreferenced (overloads with equal parameter counts), so this one member is the only measured arity-23 case, but the same type is emitted in 48 signatures (below).

## Real class (plain jar, javap)

`Partials.partially22Effect` takes a suspend function type with 22 parameters:
```
public static final <P1..P22, R> kotlin.jvm.functions.Function22<P1..P21, kotlin.coroutines.Continuation<? super R>, java.lang.Object> partially22Effect(kotlin.jvm.functions.FunctionN<? super P1, ... ? super P22, ? extends R>, P22);
descriptor: (Lkotlin/jvm/functions/FunctionN;Ljava/lang/Object;)Lkotlin/jvm/functions/Function22;
```
Kotlin metadata calls the parameter `kotlin/Function23` (22 parameters plus the continuation); the JVM class is `kotlin.jvm.functions.FunctionN<R>`.

## Stdlib classes (kotlin-stdlib 2.5.0-Beta2, `unzip -l`)

`kotlin/jvm/functions/Function0.class` .. `Function22.class` and `FunctionN.class` (25 entries in the package). `Function23` does not exist.

## Emitted tree (TastyPrinter, derived `Partials$package.tasty`, before the fix)

```
DEFDEF 142 [partially22Effect]
  PARAM 19 [self]
    APPLIEDtpt
      TYPEREF 141 [Function23]
        TERMREFpkg 25 [kotlin[Qualified . jvm][Qualified . functions]]
      TYPEREFdirect <P1> ... (23 arguments)
```
Name table: `141: Function23`. 44 `TYPEREF Function23` occurrences in this one file; none above 23 occurs.

## Hand-written candidates (Scala 3.10.1, `-Werror`, against kotlin-stdlib)

| Candidate | Result |
|---|---|
| `kotlin.jvm.functions.Function23[Int x 24]` (what Kettle emitted) | E008 `type Function23 is not a member of kotlin.jvm.functions` |
| `kotlin.jvm.functions.FunctionN[R]` | compiles |
| `FunctionN[? <: R]` | compiles |
| `FunctionN[Int, Int]` (all arguments) | E023 too many type arguments, expected `[R]` |
| `scala.runtime.FunctionXXL` | resolves, but erases to `FunctionXXL`, not the host method's `FunctionN` descriptor (link error at runtime) |
| tupled `(Tuple23) => R` | compiles, erases to `Function1`, wrong descriptor |

A Kotlin lambda value cannot be passed as `FunctionN` from a Scala lambda literal (SAM conversion does not apply to the vararg `invoke`); that holds for scalac-only references and is not caused by the mapping. Reference and call through the type work.

## Result after the fix (3 legs)

`SCALACSUM 895 ok=2 failed=0 unref=893` on 3.3.9, 3.9.0, 3.10.1; before: `ok=1 failed=1` on all three. Derived descriptor now `(Lkotlin/jvm/functions/FunctionN;Ljava/lang/Object;)Lkotlin/jvm/functions/Function22;`, equal to the host method.

## Expected differing classes (listed in advance, measured afterwards)

Only classes holding a function type above arity 22. Derived-jar digests (SHA-256 of every `.class` and `.tasty`), before vs after, Scala 3.10.1:
- kotlin-stdlib: 0 differing entries
- arrow-core: 0 differing entries
- arrow-functions: `arrow/core/Partials$package{.class,.tasty}`, `arrow/core/Partials$package$.class` (44 FunctionN signatures), `arrow/core/Currying$package{.class,.tasty}`, `arrow/core/Currying$package$.class` (4 signatures)

VERDICT: generator-bug
DECIDES: Task 2 runs: arity above 22 maps to `kotlin.jvm.functions.FunctionN[R]` in `Scala3TypeMapping` (one rule, named boundary constant). No intended negative proposed.

Caveat for the docs (plan 08): a function type with more than 22 parameters is reachable from Scala as `kotlin.jvm.functions.FunctionN[R]`. The parameter types are not part of the Scala type, and a Scala lambda literal cannot be passed for it (the vararg `invoke` is not a SAM). Proposed text for `docs/guide/feature-parity.md`, section "Known gaps and limitations found along the way": "A Kotlin function type with more than 22 parameters (for example a suspend function type with 22 parameters, 23 with the continuation) is typed as kotlin.jvm.functions.FunctionN[R] in Scala, as in Kotlin's own lowering: the parameter types are not visible in the Scala type and a lambda literal cannot be converted to it, so such members can be referenced but not called with an ordinary lambda."
