# Phase 243 Plan 05: Removal, docs and closure Summary

Removed the emitter machinery the single-instance object shape no longer reaches, updated the docs, and ran the local checks. Build-tool plugin suites and the other Scala legs were not run locally.

## Commits

- 921ccc610 emitter removal (kettle-tasty-emitter main and tests)
- f28530afe docs: unsupported-constructs page
- bacdc54e0 fixture descriptions (dropped the "spike:" prefix)
- (merge of origin/main was already done as e8dade9e9)

## What was removed, and how "not reached" was proven

Probe: temporary logging in the module-facade backing and the permitted-subclass patch, run over the full plugin-derive fixture suite and the full consumer fixture factory (Arrow, Koin, http4k, ktor, stdlib). Over roughly 7,000 facade builds, no spec ever had a parent class, only companion facades with interfaces (`Serializable`, `CoroutineContext.Key`, ktor plugin interfaces) occurred, and the permitted-subclass patch never fired. The probe was removed before committing.

Deleted:
- Object-position handling in the overload backing and the facade forwarders (`isModuleOf`, `objectPositions`, `loadHostInstance`, `loadModuleInstance`, `objectProblem`, the `INSTANCE` checks, the `X$.MODULE$` return). The builders already emitted no object overload.
- Super-constructor resolution for facades (`resolveSuperInit`, the getter, static-accessor and private-field tiers, `SuperCtorArg`, `ClassFileEditorSuperInit.kt`, the super parameters of `ClassFileEditor.moduleClass`).
- `ClassFileEditor.addPermittedSubclass` and its result type, `RuntimeBackingPass.addFacadeToSealedSupertypes`, the unused `onPermittedSubclass` hook in the ASM reader.
- `ModuleFacade.parentInternalName` and its sidecar `parent` line, with the builders that set it.
- Tests that only covered the above (module-class overload tests, four object facade forwarder tests, the super-init tiers, permitted-subclass tests, the sealed-interface pass test and its golden digests) and their helpers.

Diff over the three commits: 29 files, 571 insertions, 3541 deletions.

## Kept, and why

- The erasure overload backing (renamed `ErasureOverloadRuntimeBacking`, spec `ErasureOverload`, sidecar kind `erasure_overload`, line `erasureoverload`): still reached for multi-bound type parameters and `Nothing`. Its tests were rewritten around a `CharSequence`/`String` difference. The sidecar rename means jars derived earlier must be re-derived, which the docs already say.
- The `equals` override on non-augmented module facades: still emitted for companion and package facades (about 5,000 of them in the probe runs). I did not prove it is unneeded, so it stays.
- Interfaces on companion facades (`interfaceInternalNames`): reached.

## Docs

- Removed the two rows ("Passing a Kotlin `object` from Scala into Kotlin", "A Scala override of a member that takes a Kotlin `object`") from `docs/guide/unsupported-constructs.md`; added a paragraph in "Object and companion shapes" saying a jar derived by an earlier version has the old `Foo$` shape and must be re-derived, and Scala code compiled against it rebuilt.
- There is no FEATURE_PARITY.md or SUPPORT.md in the repository. Other guide pages, README and site content contain no stale object claims (the `Point$` mentions are for case-class companions, which is still true).
- Fixture expectations for Arrow `None` (`arrow-object-as-val-none`, `arrow-option-*`), the Koin and http4k object fixtures already assert one instance; only descriptions were touched.

## Checks (Scala 3.9.0, `--no-daemon`, after the last source change)

- PluginDeriveFixtureFactoryTest in full (inside kettle-compiler-plugin: 1424 tests, 1 skipped, 0 failed)
- ConsumerFixtureFactoryTest (inside kettle-testkit: 601, 0 failed)
- kettle-tasty-emitter 1038, 0 failed; kettle-model 280 and kettle-mapper 738 (their inputs did not change, Gradle reported the earlier passing run as up to date)
- root `ktlintCheck`, `detektMain` and `detektTest` for kettle-tasty-emitter: green
- `site` node tests: 97 pass, 43 skipped (need a built site), 0 fail; `.github/scripts` known-gaps unit test passes

## Not tested

- Build-tool plugin suites (Gradle, sbt, Mill), other Scala legs, Kotlin lines, Arrow and community builds: left to CI.
- detekt was run only for the touched module (kettle-tasty-emitter).
- Whether the `equals` override on module facades can go.
- The Docs Gradle `GuideDocsTest` was not run separately; it ran as part of kettle-model only if it lives there, and that module was up to date.
