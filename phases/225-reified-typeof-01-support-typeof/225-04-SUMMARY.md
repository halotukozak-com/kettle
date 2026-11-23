# 225-04 summary

PR #278, branch `feat/reified-typeof-rewriter`, head f68465c03 (red commit 8714aad69 first). Scratch: /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p225-04

## Done
- `ReifiedClassVariantRewriter`: new input `kTypeParameters` (reified parameters whose evidence is a `KType`, same slot as the ClassTag it replaces, so descriptor position is unchanged); kind 6 accepted; `aconst_null` after the marker replaced by `aload kType`; `Result.Ok.kTypeParameters` lists the parameters that reach kind 6; extra local per KType parameter placed after the boxed locals (no KType parameter -> identical slots).
- Prologue for a KType parameter: `kType = param; raw = getJavaClass((KClass) kType.getClassifier()); boxed` as before.
- `ReifiedMarkerOps`: `TYPE_OF_KIND`, `typeOfValue`, `classOfType`.
- Tests (in ReifiedClassVariantRewriterTest + new TypeOfHosts.kt): 14 new rows, 60 total. Real arrow-raise-ktor-server RespondOrRaiseKt.raise rewritten in the emitter test module (probe `arrowRaiseKtorServerProbe` in kettle-tasty-emitter/build.gradle.kts), CheckClassAdapter + verifier, TypeInfo.kotlinType equals typeOf for List<User>, String, List<List<User>>.
- Red evidence: all kind-6 rows failed with "marker kind 6 for 'T' is not an is-check, as-cast or class literal"; the KType-only row failed with IncompatibleClassChangeError (KType passed where ClassTag was expected). The red commit also contains the unused `kTypeParameters` plumbing so the tests compile.
- Op-count pin for ClassTag-only hosts measured on unfixed code: isA 5, castTo 5, classNameOfT 6, either 12, isA$default 12 (unchanged after).

## Deviations
1. Nullable marker: the plan said inline `new TypeReference(classifier, arguments, true)`. Measured: with kotlin-reflect on the class path kotlinc's `typeOf<String?>()` is a `KTypeImpl` and `Reflection.typeOf` also returns `KTypeImpl`; a hand-made `TypeReference` is NOT equal to it (toString `java.lang.String?` vs `kotlin.String?`). Used `Reflection.nullableTypeOf(Class, KTypeProjection[])` with the class from the classifier and the arguments list instead (equal in both worlds, idempotent for an already nullable type). Note for the macro owner: `KTypeOf.nullable` in kettle-runtime-reflect uses `new TypeReference(...)` and has the same latent inequality when kotlin-reflect is present (not exercised here).
2. `kTypeParameters` is an INPUT of the rewriter (the descriptor is fixed by the caller before the bytes are read) and the OUTPUT list is the set actually reaching kind 6; the plan described only the output.
3. KClassOf cross-check not written as a test row (the emitter test module has no kettle-runtime-reflect dependency, per the plan). KClassOf is defined as `kTypeOf[T].getClassifier.asInstanceOf[KClass[T]]`, the same classifier cast the rewriter uses; the emitter test asserts the derived Class equals the ClassTag variant's for User, java.util.List, Int, Array[User].
4. Observation (pre-existing, not changed): kotlinc's inline `T::class.java` for T=Int is `java.lang.Integer`, while every rewritten variant (ClassTag or KType evidence) returns primitive `int`. Tests assert the variant behaviour (`int`).
5. No parity digests (BEFORE/AFTER derived jars for arrow-core, kotest, koin) were produced; ClassTag-only paths are identical by construction and pinned by op counts plus the existing rows.

## Verification
Emitter ReifiedClassVariantRewriterTest 60/0/0 on 3.3.9, 3.9.0, 3.10.1. Wider emitter set (*Reified*, *AnonymousClass*, *ModuleFacade*, *DefaultForwarder*) 120 tests, 0 failures. testkit ReifiedClassTagSmokeTest 6/0/0 and ArrowConsumerProofTest 15/0/0 on all three. scalafmtFormat, ktlintCheck, detektMain/detektTest green (detekt prints "compiler errors found during analysis", present before this change). No fixture folder (plan: invisible to users).
