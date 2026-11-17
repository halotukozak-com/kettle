---
phase: 200-idiom-02-idiom-slices
plan: 03
requirements: [IDIOM-02]
completed: 2026-11-17
status: partial (mapper, metadata-frontend, tasty-emitter); rest deferred
---

# 200-03 Summary: builders and named pair types (partial)

Draft PR: https://github.com/halotukozak-com/kettle/pull/140 (branch `idiom/200-03-builders-and-named-pairs`), 3 commits.

## Census (main sources, whole repo) before -> after

- mutable_collection 101 -> 93; builder_collection 17 -> 25; pair_triple 28 -> 16.

## Applied

- Row 7 (buildList/buildMap/buildSet, non-escaping locals only): ClassDefMapping (2), OverloadCollisionResolution (1), NestedClassRouting.promoteOuterTypeParams (1), VarargOverloadDisambiguation (1), InterfaceStaticForwarderRuntimeBacking (2), RuntimeBackingSidecarFormat.parseSidecarSuffixes (1).
- Row 9 (named data classes, all file-local except MappedFile and SplitBoxedReturn which are internal because they appear in internal signatures): MappedFile (ModuleMapping), OperatorSignature (OverloadCollisionResolution), TocEntry (ClasspathIndex), FileGroupKey (MetadataModuleExtractor), StaticMethod (InterfaceStaticForwarder), DescribedDef (Vararg), SplitBoxedReturn (SidecarFormat). These are the only expected P1 (javap) differences; no public signature changed.

## Deferred, with reason

- Row 7: accumulators that escape or are fed by several parallel lists (IrModuleExtractor / MetadataModuleExtractor 4 lists, MultiReleaseJarSupport 3, RuntimeBackingSpecCodec 17, TastyAttributionPass 4, RuntimeBackingPass 4, CaseClassRuntimeBacking, ModuleFacadeRuntimeBacking, ClassMemberTable); `skipped` lists passed to helpers; FunctionMapping.synthesizeDefaultOverloads (`forwarders` is read mid-way via `[primary] + forwarders`); ModuleMapping `keptMethods`; `mapTo(mutableSetOf())` sites (already one-liners); fields (`private val ... = mutableListOf`); Scala3Tree/JvmErasure (loop var needed after the loop).
- Row 9: DeepRecursive typealiases (generic util API), ClassFactsMatchers `Pair<String,String>` (public `"name" to "desc"` infix API used in tests), MetadataClassExtractor.primitiveBoundOverridePositions (test-visible), ReifiedClassVariantRewriter and AnonymousClassCloner held-state pairs (ASM-visitor state, separate concern).

## Proof

Run locally, one module per invocation: `./gradlew :kettle-mapper|:kettle-metadata-frontend|:kettle-tasty-emitter:compileKotlin :...:compileTestKotlin` BUILD SUCCESSFUL; `ktlintFormat` then `ktlintCheck` BUILD SUCCESSFUL; targeted tests (mapper 75, emitter 27, metadata-frontend 14, 0 failures). Not run: full suites, javap P1 diff, JUnit XML P2 comparison (left to CI on the draft PR). Note: `ktlintFormat` also reformats two unrelated files (kettle-consumer PermittedSubclassesDisagreementTest, kettle-util Digests.kt) that already fail `ktlintCheck` on main; reverted, not part of the PR.
