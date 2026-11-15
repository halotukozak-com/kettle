# Reified widening: measured refusal distribution after the ClassTag variant (research, 2026-11-15)

Evidence for plans 65-69. Nothing here changes production code. Inputs: `151-REIFIED-CENSUS.md` (plan 05), `151-REIFIED-DECISION.md` (plan 09), `151-36-SUMMARY.md`, `151-50-SUMMARY.md`, and the code of `origin/main` at `a2d2bf3d2` (the merge that landed `ReifiedClassVariantRewriter`).

## Method (what was measured, how)

1. Detached worktree of `origin/main` under the scratchpad. A throwaway test (`ReifiedMeasureTest`, never committed, deleted with the worktree) calls the real `DerivedJarAssembler.assemble` on each real jar with the same classpath the existing consumer-proof tests use. It prints, from the derived jar, every facade method whose descriptor carries `Lscala/reflect/ClassTag;` (a lifted variant), plus the REIFIED mapper refusals and the "cannot rewrite reified" runtime-backing skips from the assembler's own report. The existing `KtorServerCoreRealLibraryConsumerProofTest`, `KotestAssertionsCoreRealLibraryConsumerProofTest`, `ArrowFxCoroutinesRealLibraryConsumerProofTest` and `JacksonModuleKotlinRealLibraryConsumerProofTest` derivation tests were also run first (all BUILD SUCCESSFUL, logs in the scratchpad) and print the same refusal lists.
2. The same test was re-run on the pre-change parent commit `c6c8450ec` (the first parent of `a2d2bf3d2`) for the before column.
3. All refusals are reported by the mapper as one message, `has a reified type parameter`, whatever the cause. The cause split therefore comes from a throwaway ASM scan of each real jar (`CauseScan.java`, scratchpad only). For every public method that holds `Intrinsics.reifiedOperationMarker` (or calls `needClassReification`, or spawns a marker-bearing anonymous class) it records the marker kinds and the shape flags the mapper and the rewriter gate on. Scan counts reconcile exactly with the derivation counts (table 2), so the split is not a guess.
4. The 4 broken variants in table 1 were confirmed on a real JVM: the derived `RaiseKt$package$.catch(Function0, Function1, ClassTag)` was called through reflection against the derived jar plus the real arrow-core, arrow-exception-utils, kotlin-stdlib and scala-library jars and threw `UnsupportedOperationException: This function has a reified type parameter and thus can only be inlined at compilation time, not called directly.`

Libraries and pins: ktor-server-core-jvm 3.6.1, kotest-assertions-core-jvm 6.2.6, arrow-core-jvm 2.3.0, arrow-fx-coroutines-jvm 2.3.0, jackson-module-kotlin 2.22.4 (the pins of the consumer-proof tests).

## Table 1: before and after the ClassTag variant (derivation-measured)

| library | functions with a reified refusal before (pre-change parent) | now: ClassTag variants emitted | now: mapper REIFIED refusals | now: rewriter skips |
|---|---|---|---|---|
| ktor-server-core | 25 | 0 | 25 | 0 |
| kotest-assertions-core | 51 | 5 | 42 | 4 |
| arrow-core | 9 | 6 (4 broken, see below) | 3 | 0 |
| arrow-fx-coroutines | 0 | 0 | 0 | 0 |
| jackson-module-kotlin | 19 | 0 | 14 | 5 |
| total | 104 | 11 | 84 | 9 |

Before = 104 refused, 0 variants. After = 11 variants (7 working, 4 broken), 93 still refused. The change moved 7 functions to working; ktor and jackson did not move at all.

The 5 kotest variants: `shouldNotBeInstanceOf`, `shouldNotBeTypeOf`, `TypeMatchers.instanceOf`, `beInstanceOf`, `beOfType` (class-literal flavour). The 2 working arrow variants are the two `filterIsInstance` overloads.

### The 4 broken arrow variants (new finding, correctness)

`EitherKt$package$.catch(Either, Function2, ClassTag)`, `RaiseKt$package$.catch(Function0, Function1, ClassTag)`, `RaiseKt$package$.catch(Function0, Function1, Function1, ClassTag)` and `RaiseKt$package$.recover(Function1, Function1, Function1, ClassTag)` are emitted and compile, and the body is only the ClassTag prologue followed by `invokestatic arrow/core/EitherKt__EitherKt.catch` (resp. `RaiseKt__RaiseKt.catchReified`, `recoverReified`), the real marker-bearing method. Cause: these functions live in `@JvmMultifileClass` files. The mapper's facts (marker present, markers simple) come from the part class `EitherKt__EitherKt`; the facade spec's `hostInternalName` is the facade `arrow/core/EitherKt`, whose method is a one-instruction forwarder to the part. `ReifiedClassVariantRewriter.rewrite` is given the facade bytes, finds no marker, accepts the three-instruction body and replays it. The part body, which still throws at run time, is never rewritten. The rewriter has no check that at least one marker was replaced. Mapper side: `MetadataModuleExtractor` merges part and facade (lines 152-210), `AsmClassFacts.hostHoldsReifiedMarker` is called on the bytes of the part.

## Table 2: cause attribution (ASM scan, 104 candidate functions in the 5 libraries)

Scan candidates per library equal derivation totals (ktor 25 = 25; kotest 51 = 5 + 42 + 4; arrow-core 9 = 6 + 3; jackson 19 plus 1 internal `checkTypeMismatch` that is not in the mapped API; arrow-fx 0). The kotest mapper refusals reconcile by cause: 25 marker-bearing anonymous class (23 plain, 2 also with defaults), 11 string-concat `invokedynamic`, 5 default-valued parameter, 1 member function = 42. Jackson mapper refusals: 14 = every function that creates the `object : TypeReference<T>() {}` class (11 `readValue`/`readValueTyped`/`convertValue`/`treeToValue` variants spawn it directly, plus `jacksonTypeRef` itself, plus `readValues` and `readValuesTyped` which spawn it and a marker-bearing iterator class). Jackson rewriter skips: 5 = `addMixIn` x3 and `configOverride` x2, all `calls non-public target com/fasterxml/jackson/databind/...`.

A function can have several causes. "Occurrences" counts functions carrying a cause; "sole" counts functions where it is the only cause (lifting it alone frees them).

| cause | occurrences | sole | by library |
|---|---|---|---|
| calls into a class outside the input jar (rewriter refuses: `hostClassBytes` reads only the extracted input jar) | 47 | 5 | ktor 13, kotest 11, arrow 5, jackson 18 |
| try/catch in the body (including the one `typeOfOrNull` inlines) | 44 | 1 | ktor 25, kotest 12, arrow 7 |
| marker-bearing anonymous class spawned by the body (crossinline lambda, object expression) | 39 | 23 | ktor 12, kotest 25, arrow 2 |
| `typeOf` marker (kind 6) | 25 | 0 | ktor 25 |
| bounded reified parameter (placeholder is the bound class, not `Object`) | 22 | 3 | kotest 17, arrow 5 |
| generic-superclass object expression (`TypeReference<T>`) | 14 | 1 | jackson 14 |
| anonymous class is a suspend lambda (state machine) | 13 | 0 | ktor 12, arrow 1 |
| string-concat `invokedynamic` (`StringConcatFactory`) | 11 | 0 | kotest 11 |
| suspend host | 7 | 0 | ktor 7 |
| default-valued parameter (`$default` sibling) | 7 | 4 | kotest 7 |
| member (non-static) function | 2 | 1 | kotest 1, arrow 1 |
| no blocker (lifted) | 7 | - | kotest 5, arrow 2 |

Not seen in these five libraries: `as?` (kind 2), enum kind (5), array kind (0), vararg, `switch`, `multianewarray`, a lambda `invokedynamic`. `as?` appears 3 times and `typeOf` 17 times in the census over all eight jars (koin carries the 3).

Scan-only side measurement (not derivation-verified): koin-core 4.2.2 has 163 candidate functions, 112 of them carry a default-valued parameter (89 together with a marker-bearing anonymous class); mockk 6; ktor-utils 11 (3 `typeOf`+try/catch, 1 suspend lambda, 3 members, 1 bounded); ktor-http 1 (bounded).

## Bounded reified parameters (new finding)

`ReifiedClassVariantRewriter` only swaps a placeholder when it is `java/lang/Object` (lines 245-285 for type instructions, 230-243 for the class literal). For `inline fun <reified T : Comparable<T>>` or `<reified T : Annotation>` kotlinc leaves `ldc java/lang/Comparable` or `ldc java/lang/annotation/Annotation` after the marker (read with `javap -c` on `BewithinKt.shouldBeWithin` and `jvmTypeMatchersKt.shouldHaveAnnotation`). The rewriter then reports `a reified marker is not directly followed by its operation`. This is the measured cause of 3 of the 4 kotest skips (`shouldBeWithin`, `shouldNotBeWithin`, `shouldHaveAnnotation`); the fourth is `customComparison` (try/catch). A `Throwable` bound also blocks arrow's `catch`/`recover`.

## Not measured

- Plugin (IR) mode: `ReifiedMarkerScan.kt` treats a call to any function with reified type parameters as marker-bearing, so delegation stays refused in IR mode; no real-library count exists for it (jar mode inlines the callee, so delegation is fine there). Plan 65 includes a fixture measurement for the multifile shape in IR mode.
- Context parameters: kotlinc 2.4 metadata does not show them in a bytecode scan; the mapper gate exists (`contextParameters.isEmpty()`), no library hit is known.
- Whether the cause sets above are complete: the scan does not model a call to a non-public member of the SAME input jar, instance-field access, `invokespecial`, or a non-public class in a type instruction. Every "newly liftable" figure below is therefore a ceiling that each plan must re-measure on the real jar after its change.

## Ranking

Newly liftable functions are cumulative in the implementation order of plans 65-69 (each step lifts only functions whose whole cause set is covered by the steps up to it). Ceiling figures, scan-derived, jackson `readValues*` counted as generic-superclass.

| plan | cause lifted | predicted newly working (5 libraries) | difficulty | test-first feasible |
|---|---|---|---|---|
| 65 | multifile part false lift: stop the 4 run-time failures | 0 (4 broken variants become honest refusals) | low | yes, unit plus real JVM call plus consumer proof |
| 66 | bounded placeholder, classpath-resolved public targets, string-concat `invokedynamic` | 8 (kotest 3, jackson 5) | low-medium | yes |
| 67 | try/catch (exception-table replay) | 16 (kotest 12, arrow 4, the arrow 4 become truly working) | medium | yes |
| 68 | marker-bearing anonymous classes (matchers, crossinline lambdas): clone with the tag classes as constructor state | 24 (kotest 23, arrow 1) | high | yes, hand-built ASM fixture, then real kotest matcher |
| 69 | default-valued parameters: rewrite the `$default` body and add the ClassTag to the default overloads | 7 (kotest 7, includes 2 that also spawn an anonymous class) | medium-high | yes after a measurement gate |

Cumulative: 7 working now, 15 after 66, 31 after 67, 55 after 68, 62 after 69, out of 104. Still refused after all five (42): ktor 25 (`typeOf`), jackson 14 (generic-superclass `TypeReference<T>`), kotest 1 and arrow 1 (member functions), arrow 1 (suspend lambda).

Why not the others:

- `typeOf` (ktor 25, all of ktor-server-core): the user DEFERRED the KType macro (memory `project_kettle_reified_ktype_macro_candidate`; plan 50 keeps marker-bearing `typeOf` out). A `Class` cannot carry generic arguments, so no variant of this plan family can serve it. Ktor stays at 0 until that milestone. 25 of 104 candidates (24 percent) wait on it.
- Jackson's 14 `TypeReference<T>` functions: `TypeReference`'s constructor reads `getClass().getGenericSuperclass()`, and the generic-argument variable is unresolved in the fallback class (`Signature: TypeReference<TT;>;`, `javap -v ExtensionsKt$jacksonTypeRef$1`). A cloned class with a `Class` field fixes `T::class` uses but not this generic super; it needs the full `KType`/`Type`, the same input as the deferred macro. Named Known gap, not planned.
- Member functions (2): instance rewriter, tiny yield, and kotlinc places members of objects differently from facades. Not planned.
- `as?`: zero hits in the five target libraries, 3 in koin. The mechanism is the existing `is` branch (kind 2 is followed by `instanceof Object` plus a null-branch, so it maps to `Class.isInstance`); it can ride along with plan 66 if the executor finds it free, otherwise it stays a Known gap. Enum kind (5) and array kind (0): zero hits anywhere in the census.
- Delegation in plugin mode: a front-end limitation (the IR scan cannot tell whether the callee's markers are simple); no library measurement, so no plan.

## Collision map

Plans 60-64 edit `FunctionMapping.kt`, `OverloadCollisionResolution.kt`, `RuntimeBackingSpec.kt`, `RuntimeBackingSpecBuilders.kt`, `RuntimeBackingSpecCodec.kt`, `RuntimeBackingPass.kt` and the value-class runtime-backing files. Plan 65 touches only `ReifiedClassVariantRewriter.kt` and tests, so it can run in wave 24 beside 60. Plan 66 threads a class-bytes source through `RuntimeBackingPass.kt`; plan 69 touches `FunctionMapping.kt`, the spec builders and the codec. Both therefore run after plan 64. Plans 66, 67 and 68 edit the same rewriter file and serialise. Closing plans 37 and 39 describe the reified lane; plan 69's last task re-checks their wording and counts.

## Citations to re-verify at execution time

Line numbers refer to `a2d2bf3d2`. Plans 60-64 may shift `FunctionMapping.kt` and `RuntimeBackingPass.kt`; re-read before editing.

- `ReifiedClassVariantRewriter.kt`: `TRUSTED_PREFIXES` line 67, `rewrite` 69, `isPublicClassOfInput` 195, ldc handling 230, type instruction handling 245, `visitFieldInsn` (static-field gate) 282, `visitMethodInsn` gate 298, `openMarker` (marker kinds) 321-343, `visitTryCatchBlock` 352, `visitInvokeDynamicInsn` 355.
- `ModuleFacadeRuntimeBacking.kt` 639-650 (the rewriter call), `RuntimeBackingPass.kt` `applyModuleFacade` (reads `rootDir` only; `run(rootDir)` is reached through `TastyAttributionPass.run`, called from `DerivedJarAssembler.kt` line 128 and from `TastyAttributionMain.kt` line 26), `ClassFileEditor.kt` lines 30-52 (`getCommonSuperClass` returns `java.lang.Object`), `FunctionMapping.kt` 185 (REIFIED refusal) and 352-360 (`reifiedClassVariantParams`), `AsmClassFacts.kt` 57-110 (`hostHoldsReifiedMarker`, `reifiedMarkersAreSimple`).
