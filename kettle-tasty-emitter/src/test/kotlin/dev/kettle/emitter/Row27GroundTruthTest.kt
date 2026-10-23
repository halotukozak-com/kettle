package dev.kettle.emitter

/**
 * **MEASUREMENT ONLY.**
 *
 * Records, against the pinned real `scala3-compiler_3` in this repo, the exact TASTY shape scalac itself
 * pickles for a generic class's primary-constructor type-parameter clause. This is the target shape for
 * generic-constructor inference. The current (broken) inference behaviour is PINNED by the KDoc + three tests of
 * `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt`.
 *
 * ### What this measurement actually found (both matrix legs)
 *
 * The pre-spike hypothesis (the acceptance test's own KDoc)
 * was that real scalac pickles the primary constructor's type-parameter clause as a **`SHAREDtype`**
 * address back-reference to the class-level `TYPEPARAM`. **That is wrong.** Real scalac writes:
 *
 * ```
 * DEFDEF(130) name="<init>"
 *   TYPEPARAM(133) name="T"            <- a FRESH TYPEPARAM node, exactly like a generic method's own
 *     TYPEBOUNDStpt(164)                  (Kettle's constructorLevelTypeParam already writes this shape)
 *   PARAM(134) name="x"
 *     IDENTtpt(111) name="T"
 *       TYPEREFdirect(63)             <- the reference to T is a LOCAL-SYMBOL ADDRESS, not a by-name chain
 *   TYPEREF Unit
 *   STABLE
 * ```
 *
 * So the primary constructor is pickled **exactly like a generic method** (`fun <T> ...`): a fresh
 * `TYPEPARAM` node, and every reference to that parameter inside the constructor is a `TYPEREFdirect`
 * byte-address reference to the constructor's own type-parameter symbol — the *same* address-bookkeeping
 * mechanism 08-06 already added for method type parameters (`Scala3TreePickler.defDef` /
 * `selfReference` / `Picked` / `Patch` / `resolvePatches`), resolved DEFDEF-locally at `pickle()`'s single
 * top-level resolution point.
 *
 * Kettle's `Scala3TreePickler.primaryConstructor` instead writes the value-parameter type via
 * `identTpt(param.type, cls)`, which for a class type parameter resolves through the owner-qualified
 * by-name chain `IDENTtpt(T) -> TYPEREF T -> THIS -> TYPEREF Box -> TERMREFpkg <pkg>` — i.e. the constructor
 * parameter's type is the class *member* projection `Box#T`, not the constructor's own type parameter. That
 * is the measured root cause of `Found: Circle, Required: Nothing & Box#T`.
 *
 * The fix is therefore NOT the "genuine architectural departure from Invariant 1" the research feared: it
 * is the existing DEFDEF-local 08-06 machinery applied to `primaryConstructor` (give it a
 * `patchScopeCounter` scope, write its `typeParams` as labelled `Picked`s, thread its value-parameter types
 * through `selfAwareTpt`). No cross-`TEMPLATE`/`DEFDEF` address bookkeeping is required. Task 2's prototype
 * validates this.
 *
 * Run on BOTH matrix legs independently (`-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4`,
 * sequentially — the documented concurrent-Gradle-build corruption hazard, 08-05 / 08-10).
 *
 * Migrated to the folder-per-test TASTY-dump fixtures `scala-primary-ctor-fresh-typeparam` and
 * `scala-primary-ctor-two-typeparams` (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 */
class Row27GroundTruthTest
