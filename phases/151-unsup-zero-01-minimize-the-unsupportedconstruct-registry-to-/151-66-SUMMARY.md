---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 66
requirements: [UNSUP-ZERO-01]
completed: 2026-11-15
---

# 151-66 Summary: reified variants with bounded parameters, classpath targets and string concat

UNSUP-ZERO-01 stays unticked; only plan 39 completes it.

## Delivered

- Bounded reified parameters: for `<reified T : Comparable<T>>` or `<reified T : Throwable>` the placeholder after the marker is the bound class, not `Object`. The rewriter swaps any class placeholder and re-emits a `checkcast` to the bound after the replaced `Class.cast`, so later bytecode keeps its static type and verifies.
- Public targets outside the input jar: a call to a public member of a public class that is not in the input jar is accepted when the derivation classpath shows it public. Inherited members resolve up the superclass chain like the JVM does. The classpath only answers access questions; a class present in the input jar is judged from the input alone. The class bytes source is threaded from `DerivedJarAssembler.assemble(classpath)` through the attribution and runtime-backing passes with a default of none.
- String-concat `invokedynamic` (bootstrap `StringConcatFactory`, String/Integer constants only) is replayed. Lambda and every other bootstrap stays refused.
- Merged to `main` with green CI.

## Measured on the real jars

| library | ClassTag variants before | after |
|---|---|---|
| kotest-assertions-core 6.2.6 | 5 | 8 |
| jackson-module-kotlin 2.22.4 | 0 | 5 |

Both match the predicted ceiling.

## Not covered

- The Gradle, sbt and Mill entry (`TastyAttributionMain`) has no classpath parameter, so the outside-the-jar gate stays conservative there.
- `typeOf`, try/catch bodies (plan 67), anonymous classes (68), default parameters (69), jackson `TypeReference<T>` functions and member functions.
