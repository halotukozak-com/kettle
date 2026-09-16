# Phase 40 / Plan 40-01: Spike Findings — Open Question 1

## The Question (verbatim, 40-RESEARCH.md Open Question 1)

> does dotc erase a Scala `T*` call site made against a symbol whose parameter type dotc learned ONLY from
> a Kettle-written `.tasty` as `scala.<repeated>[T]` into a raw JVM array (`[Ljava/lang/String;`, matching
> the real kotlinc-compiled callee), or into a `scala.collection.immutable.Seq` wrapper (which typechecks
> but throws `NoSuchMethodError` at real JVM execution)?

## Method

A THROWAWAY, fully-reverted three-file production patch was applied (never committed):

1. `Scala3TypeMapping.kt`: `kotlin.Array<T>` (as opposed to the 8 primitive JVM array types, already
   handled) now maps to `Scala3TypeRef.array(mappedElement)` instead of falling through to the generic
   `else` branch (which previously produced an unresolvable `kotlin.Array[T]` reference — see the Task 2
   RED baseline, which measured exactly this failure mode).
2. `Scala3Tree.kt`: added `Scala3TypeRef.Companion.repeated(element)`, producing `scala.<repeated>[T]`.
3. `Scala3TreePickler.kt`: inside `defDef`'s params clause, the LAST parameter's `scala.Array[T]` type is
   swapped for `scala.<repeated>[T]` before pickling — the crudest possible way to make a trailing
   `Array<T>`-typed Kotlin parameter pickle as a Scala 3 repeated parameter.

Against the real, plain-kotlinc `varargFixture` jar (`kettle.vararg.echo(vararg parts: String): Int`),
four arms were run through the REAL production `DerivedJarAssembler.assemble`, a REAL Scala 3.9.0
`-Werror` compile, and REAL JVM execution — every fact below is MEASURED, not inferred.

## Per-Arm Results

| Arm | Description | Compiled? | Call-site descriptor measured | Executed? | Result/Exception |
|-----|-------------|-----------|-------------------------------|-----------|-------------------|
| A | `kettle.vararg.echo("a","b","c")` direct args | YES | `Echo$package$.echo(Lscala/collection/immutable/Seq;)I` | NO | `NoSuchMethodError: 'int kettle.vararg.Echo$package$.echo(scala.collection.immutable.Seq)'` |
| B | `kettle.vararg.echo(xs*)` spread, `xs: Array[String]` | YES | `Echo$package$.echo(Lscala/collection/immutable/Seq;)I` | NO | `NoSuchMethodError` (same shape as Arm A) |
| C | `kettle.vararg.echoPairs(("a",1), ("b",2))` parametrized element | NO | N/A | N/A | `[E007] Type Mismatch`: dotc reports `Note that I could not resolve reference kotlin.Pair` — a DIFFERENT, unrelated gap (`kotlin.Pair` itself has no `Scala3TypeMapping` entry at all; this spike's patch only added a `kotlin.Array` row). Confound: ARM C cannot isolate the array-vs-Seq question on its own — the call never reaches the vararg-erasure decision because the element type itself does not resolve first. |
| D | Re-run of Arm A, with Kettle's OWN `Echo$package$.echo` forwarder ADDITIONALLY carrying `ACC_VARARGS` (0x0080) on its real emitted classfile | YES | `Echo$package$.echo(Lscala/collection/immutable/Seq;)I` — IDENTICAL to Arm A | NO | `NoSuchMethodError: 'int kettle.vararg.Echo$package$.echo(scala.collection.immutable.Seq)'` — IDENTICAL to Arm A |

Arm D was run because Arm A did not produce a raw-array call site, per the plan's own trigger condition.

**Decisive measured fact:** in every arm that reached a valid call site, dotc's compile-time erasure of a
`scala.<repeated>[T]`-typed parameter — learned PURELY from Kettle-written `.tasty`, with NO accompanying
Java-sourced signal — is `scala.collection.immutable.Seq`, never a raw JVM array. Adding `ACC_VARARGS` to
the REAL callee classfile (Arm D) made zero difference to dotc's own erasure decision: dotc's `T*`
call-site erasure is driven ENTIRELY by the TASTY-declared repeated-parameter type, not by any bytecode-level
flag on the callee's own real classfile. This directly answers 40-RESEARCH.md's Open Question 2 as well:
`ACC_VARARGS` on Kettle's own forwarder is NOT load-bearing for the array-vs-Seq decision.

## Evidence Files

- `.planning/phases/40-generic-array-vararg-support/evidence/40-01-spike-arm-a-scala-3.9.0.txt`
- `.planning/phases/40-generic-array-vararg-support/evidence/40-01-spike-arm-b-scala-3.9.0.txt`
- `.planning/phases/40-generic-array-vararg-support/evidence/40-01-spike-arm-c-scala-3.9.0.txt`
- `.planning/phases/40-generic-array-vararg-support/evidence/40-01-spike-arm-d-scala-3.9.0.txt`
- `.planning/phases/40-generic-array-vararg-support/evidence/40-01-red-baseline-scala-3.9.0.txt` (Task 2)
- `.planning/phases/40-generic-array-vararg-support/evidence/40-01-red-baseline-consumer-scala-3.9.0.txt` (Task 2)

## VERDICT

VERDICT: C

## What Plans 40-02 .. 40-07 Must Do Differently

The naive `<repeated>[T]`-pickling approach (map `kotlin.Array<T>` in a trailing vararg position straight
to `scala.<repeated>[T]` in TASTY) does NOT produce a working call site — it typechecks cleanly but throws
`NoSuchMethodError` at real JVM execution on every measured arm, and the callee classfile's own
`ACC_VARARGS` bit cannot rescue it (Arm D). This is a real, load-bearing finding: plans 40-02 through 40-07
must be RE-SCOPED before any of them proceed against the original assumption.

**PLAN B (the re-scope option, NOT implemented in this plan):** Kettle fully controls both the descriptor
AND the body of the `$package`/`MODULE_FACADE` forwarder it emits (`ModuleFacadeRuntimeBacking.kt`,
`RuntimeBackingSpec.kt`). Since dotc's own call-site erasure of a `scala.<repeated>[T]` parameter is now
measured to be `Seq` (not a raw array) regardless of any classfile flag, the forwarder should instead be
emitted taking the Seq-shaped descriptor dotc actually calls with
(`(Lscala/collection/immutable/Seq;)I`, matching the TASTY signature exactly, satisfying dotc's
compile-time check), and CONVERT `Seq -> Array[T]` inside its own forwarder body (e.g.
`scala.collection.immutable.Seq.toArray` or an ASM-emitted equivalent) before `INVOKESTATIC`-ing the real
kotlinc-compiled vararg method with its real, unchanged `[Ljava/lang/String;`-shaped descriptor. This keeps
the TASTY-side `<repeated>[T]` pickling (needed for `T*` call-site SYNTAX to typecheck at all) but moves the
array/Seq ABI bridging entirely into Kettle's own already-controlled forwarder body — the same
`RuntimeBackingSpec`/`ModuleFacadeRuntimeBacking`/`DefaultForwarderRuntimeBacking` machinery Phase 38/39
already used for other ABI-bridging gaps (COMPANION-01/02, DEFAULTBRIDGE-01), rather than a genuinely new
architectural mechanism.

Concretely, downstream plans should now:
- Keep the `Scala3TypeMapping.kt` `kotlin.Array<T> -> Scala3TypeRef.array(element)` mapping (a real,
  independently-useful fix — it also makes the RED-baseline `kotlin.Array[String]`-unresolved failure mode
  from Task 2 go away for the plain, non-vararg `countArray(parts: Array<String>)` negative control).
- Keep `Scala3TypeRef.Companion.repeated(element)` and the pickler's last-param swap to
  `scala.<repeated>[T]` for a genuinely-vararg trailing parameter — this remains necessary for `T*` call
  SYNTAX to typecheck, confirmed working in every arm's COMPILE step.
- Change the FORWARDER-EMISSION side (not the pickler/mapper side): the module-facade/companion forwarder
  for a vararg method must be emitted with a `(Lscala/collection/immutable/Seq;...)...` parameter shape at
  the vararg position (matching what dotc's own erasure produces, confirmed identical across Arms A/B/D),
  convert that `Seq` to the real `Array<T>` inside the forwarder body, then `INVOKESTATIC`/`INVOKEVIRTUAL`
  the real kotlinc method with ITS real (unmodified) array descriptor.
- The `echoPairs`/parametrized-element shape (Arm C) additionally needs `kotlin.Pair` (or whatever
  parametrized element type is used) to resolve at all — this is a SEPARATE, pre-existing gap unrelated to
  vararg support; Arm C could not isolate the array-vs-Seq question for that reason and must be re-measured
  once (if) the element type itself resolves.
- `ACC_VARARGS` on Kettle's own forwarder (originally slated as "cheap insurance" for `VERDICT: A`/load-bearing
  for `VERDICT: B`) is NOT needed for correctness at all under `VERDICT: C` — it can still be added for
  Java-interop niceness (so a Java caller of the SAME derived jar also gets `f(x, y, z)` sugar), but it has
  zero effect on the Scala-side NoSuchMethodError this plan measured.
