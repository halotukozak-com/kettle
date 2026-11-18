# Plan 203-03 Summary: JvmInternalName (slice A)

PR: https://github.com/halotukozak-com/kettle/pull/183 (stacked on #182, base fix/typed-name-test-comparisons). CI: all checks pass (test-launchers skipped).

## Done
- `JvmInternalName` value class in kettle-util with invariant (not blank, no `.`, no parens, `;`/`[` only in array form), `toString()` raw.
- RED first: JvmInternalNameTest (9) and RuntimeBackingSidecarIdentityTest (parse-then-write identity), then implementation.
- Migrated six model fields, JvmErasure.internalNameOf, ClasspathIndex, metadata extractors, IrModuleExtractor, Scala3Matchers, mapper construction sites.
- About 190 main lines in 20 files, about 200 test lines in 36 files (estimate was 403 sites).

## Binary-visible
getJvmOwnerInternalName-CPufsO0 (x4), getJvmFacadeInternalName-CPufsO0 (x2), JvmErasure.internalNameOf-nko-qsI, ClasspathIndex.{resolve,bytesOf,kmClassOf}-CqSxqZY, getInternalName-5sZBprA, getOuterInternalName-5sZBprA. Fields stay unboxed String.

## Temporary conversions (removed when emitter migrates)
RuntimeBackingSpecBuildersFacade (12 read points), JvmDescriptors.internalNameOf, DerivedJarAssembler adapter lambda, MetadataDiagnostics.skip subjects, two test host comparisons.

## Silent traps found and fixed
Raw-string shouldBe against typed values in MetadataReaderTest, ClasspathIndexTest, ClassifierRefNormalizationTest, MultiFileClassGroundTruthTest.

## Deviations
Adapter lambda in DerivedJarAssembler; JvmErasure.internalNameOf typed; stacked on #182.

## Not migrated
KClassDecl.permittedSubclasses, RuntimeBackingSpec family, ASM wrapper, testkit ClassFacts.

## Unverified locally (CI covered)
Full emitter, testkit, consumer suites.
