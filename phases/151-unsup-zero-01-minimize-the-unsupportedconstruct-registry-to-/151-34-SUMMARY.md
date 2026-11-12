---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 34
subsystem: mapper, tasty-emitter
tags: [default-argument, overload-collision, probe]
status: STOPPED-AT-PROBE
requires: [151-33, 151-12]
provides: []
affects: [151-35]
requirements-completed: []
completed: 2026-11-12
---

# Phase 151 Plan 34: default-argument overload erasure collision Summary

Status: stopped at Task 1 (measurement-first probe). No production code, fixture or test was changed. The planned mechanism (real Scala default parameters whose default getters call kotlinc's `name$default`) is not realisable, so the plan's own rule applies: a failed probe stops the plan with the evidence recorded.

## Probe

Kotlin (kotlinc, local): `fun clash(a: Int, b: Int = a + 1, c: Int, d: Int = b * 2): Int`. javap of the compiled `ClashKt`:

```
public static final int clash(int, int, int, int);
public static int clash$default(int, int, int, int, int mask, java.lang.Object marker);
   // mask bit 1 set:  b = a + 1   (iload_0, iconst_1, iadd, istore_1)
   // mask bit 3 set:  d = b * 2   (iload_1, iconst_2, imul, istore_3)
   // then invokestatic clash(IIII)I, ireturn
```

Findings:

1. `name$default` returns the FUNCTION result, not a parameter value. The default expressions are inlined into its body. A Scala default getter (`clash$default$2: Int`) must return the value of one parameter, and there is no way to obtain it by calling `$default`: no mask value yields "the default of b".
2. Kotlin default expressions may read earlier parameters (`b = a + 1`, `d = b * 2`). A Scala default getter in the same parameter list cannot see earlier parameters at all, so even a re-computation of the expression would be impossible without the original Kotlin source.
3. The only workaround would be a sentinel returned by the getter and decoded by the callee to rebuild the mask. For `Int`, `Long`, `Boolean`, `Char`, etc. no value is reserved, so a legitimately supplied argument would be misread as omitted. That is a silent wrong result and is rejected (it would change behaviour, not just reach).

Second probe, scalac 3.9.0 local: Scala overloads for the colliding shape disambiguated with a trailing `(using DummyImplicit)` on one of the two JVM-colliding arities. Call `F.clash(1, 5, 3)` is rejected as `Ambiguous overload` between `(a, b, c)(using DummyImplicit)` and `(a, c, d)`: the collision is also a Scala-level overload ambiguity for positional calls (same Scala parameter types), not only a JVM erasure clash. The fallback (extra erasure differentiator) therefore does not fix it either. (Accessing `ClashKt.clash$default` from Scala source also fails to compile, as expected: it is reached only through bytecode backing.)

## Verdict

(c)-leaning for the exact plan mechanism; the shape `clash(a, b = .., c, d = ..)` stays refused as `DEFAULT_ARGUMENT`. This is not a (b) liftable shape by the measured mechanism, so rule 6 (a liftable (b) is never left as (c)) is not triggered; the refusal reason text could be sharpened by the closing plan, but a lift plan must not edit it.

Possible alternatives that would need an explicit decision (architectural, Rule 4):
- Resolve the positional ambiguity by emitting only the overloads whose Scala parameter-type lists are unique and refusing the rest of the subset (this is what ships today).
- A call-site transform (inline/macro in the Scala facade) that rebuilds the mask: not available without a macro layer.

## Files

Only this SUMMARY. No fixtures: the RED fixtures of Task 1 would have asserted behaviour that cannot be implemented, and `DefaultArgumentMappingTest`, `DefaultArgumentCollisionAcceptanceTest` and `KotlinxHtmlRealLibraryConsumerProofTest` pins stay as they are.

## Still fails after this lands

Everything the plan targeted: the erasure-collision half of `DEFAULT_ARGUMENT` (ktor 7, okio 12, kotest 5, mockk `verify`/`internalVerify`, kotlinx-html `html`) is unchanged. No library count moves.

## CI-PENDING

The facts above were measured on the local kotlinc and scalac 3.9.0 (not the pinned Kotlin compiler). Rule 5 requires a pinned-compiler fixture before the shape may be retained as a (c): none was added because the closing plan 35 owns that decision. REQUIREMENTS.md is not ticked.
