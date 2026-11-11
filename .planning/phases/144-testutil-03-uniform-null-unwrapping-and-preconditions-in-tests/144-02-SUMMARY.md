# Phase 144 Plan 02: Domain matchers Summary

Three lookup matchers (KModule class/function by name, jar entry bytes, ASM annotation value and `@Metadata` `mv`) so the batch plans replace `?: error(..)` tails with a matcher call.

Base: master a43c846e. Requirement: TESTUTIL-03 (plan 02 adds support only; the requirement stays open).

## REUSE / ADD table

| Shape | Decision | Catalogue entry or reason |
|-------|----------|---------------------------|
| S1 KModule class by simple name | ADD | 150-05 has only `shouldHaveKind`, `shouldHaveNoSuperClass` |
| S1 KModule function by name | ADD | same |
| S1 IR-module class lookups (3 sites) | no matcher | IR types, not KModule; `withClue { ...firstOrNull{..}.shouldNotBeNull() }` |
| Access-flag lookups (`SuspendClassMemberRuntimeRoundTripTest` 307-343) | REUSE | `dev.kettle.plugin.testing.shouldHaveValueFor` (compiler-plugin `LookupMatchers`, Map key lookup, failure lists keys); the file's `access()` returns `Int?` from a nested map, so `access(..).shouldNotBeNull()` also stays valid |
| S2 annotation value by key | ADD | not covered; `MetadataFixtures.metadataVersion()` is nullable and lives in metadata-frontend test code |
| S2 `@Metadata` `mv` helper | ADD | three call sites (`VersionSkewConsumerProofTest`, `SkewFixtureHygieneTest`, `TooNewMetadataVersionAssemblyTest`) are all kettle-testkit tests and import one location. `MetadataFixtures.patchMetadataVersion` (metadata-frontend) keeps its own code |
| S3b jar entry bytes | ADD | `JarEntryMatchers.shouldContainClassEntry` only asserts presence of a `.class`, returns the Path, not bytes |
| S3a system property "is not set" | NOT ADDED | RULES 5.2 keeps `withClue` verbatim |
| S3c `check(result is BackingResult..)` | no matcher | `shouldBeInstanceOf` |
| S3d `check(result.success)` | not examined here | `shouldHavePassed` / `shouldCompile` already exist; batches decide per receiver |

## Matcher catalogue

All return the found value; one-argument forms are `infix`. Failure type is `AssertionError`.

| Matcher | Package / location | Signature | Failure fragments |
|---------|--------------------|-----------|-------------------|
| `shouldContainClassNamed` | `dev.kettle.model.testing`, kettle-model testFixtures | `infix fun KModule.shouldContainClassNamed(simpleName: String): KClassDecl` | `class <name> not found in module (files: [<fileNames>])` |
| `containClassNamed` | same | `fun containClassNamed(simpleName: String): Matcher<KModule>` | negated: `module should not declare a class named <name> but does` |
| `shouldContainFunctionNamed` | same | `infix fun KModule.shouldContainFunctionNamed(name: String): KFunctionDecl` (top-level functions of a file first, then members of its classes depth-first incl. nested) | `function '<name>' not found (found: [<function names>])` |
| `containFunctionNamed` | same | `fun containFunctionNamed(name: String): Matcher<KModule>` | negated: `module should not declare a function named '<name>' but does` |
| `shouldContainEntry` | `dev.kettle.util`, kettle-util testFixtures (`JarEntryBytesMatchers.kt`) | `infix fun Path.shouldContainEntry(name: String): ByteArray` | `<jar> should contain <name> but had [<first 10 entry names>]` |
| `containEntry` | same | `fun containEntry(name: String): Matcher<Path>` | negated: `<jar> should not contain <name> but does` |
| `shouldHaveValue` | `dev.kettle.testkit.testing`, kettle-testkit testFixtures | `infix fun AnnotationNode.shouldHaveValue(key: String): Any` | `annotation <desc> should have a value for key '<key>' but its keys were: [<keys>]` (also when `values == null`: `keys were: []`) |
| `haveAnnotationValue` | same | `fun haveAnnotationValue(key: String): Matcher<AnnotationNode>` | negated: `should not have a value for key '<key>'` |
| `shouldHaveVisibleAnnotation` | same | `infix fun ClassNode.shouldHaveVisibleAnnotation(descriptor: String): AnnotationNode` | `<class> should carry the visible annotation <desc> but carried: [<descs>]` |
| `haveVisibleAnnotation` | same | `fun haveVisibleAnnotation(descriptor: String): Matcher<ClassNode>` | negated: `should not carry the visible annotation <desc>` |
| `metadataVersion` | same | `fun ClassNode.metadataVersion(): List<Int>` (the `mv` array of `@kotlin.Metadata`) | the two messages above (annotation absent, `'mv'` absent) |

Sites served: S1 -> `DifferentialSupport.classIn`, `SuspendDetectionDifferentialTest.functionNamed`, `ClassifierRefNormalizationTest.classNamed` (already converted to `withClue`, may switch); S3b -> the 16 `getBytes(..) ?: error` sites in 144-matcher-shapes.md; S2 -> the three testkit `mv` loops.

Consumer wiring (not done here, batch plans must check the build file does not need editing before using the matcher): `shouldContainEntry` is visible wherever `testFixtures(project(":kettle-util"))` is a test dependency (kettle-testkit, kettle-metadata-frontend); kettle-compiler-plugin and kettle-gradle-plugin do not declare it, so their 2+1 sites need that one dependency line or stay `withClue` + `shouldNotBeNull`. The kettle-testkit matchers are testFixtures, not `src/main` as the plan listed, because `asm-tree` is only on the testFixtures and test classpaths of kettle-testkit; main has only `asm`. `ZipFile.getBytes` in these sites is `dev.kettle.util.ZipFile` (kettle-util main).

## RED / GREEN

RED: with the three matcher sources moved away, `compileTestKotlin` for kettle-model, kettle-util and kettle-testkit reported 35 `e:` lines (Unresolved reference to the matchers). GREEN: with the sources restored, 0 `e:`; no new `w:` line (the only warnings are the five pre-existing `Unused return value of 'fold'` in kettle-testkit consumer tests).

## Parity (per-testcase compare exits 0)

| Module | Run | Before | After | Added class |
|--------|-----|--------|-------|-------------|
| kettle-model | full module | 229 | 237 | `KModuleLookupMatchersTest` (+8) |
| kettle-util | full module | 16 | 20 | `JarEntryBytesMatchersTest` (+4) |
| kettle-testkit | `dev.kettle.testkit.testing.*` | 43 | 51 | `AnnotationNodeMatchersTest` (+8) |

Baselines: `144-baselines/kettle-{model,util,testkit}-144-02.{before,after}.{totals,cases}`. The kettle-util baseline is an addition to the plan's file list (the jar-entry matcher lives there).

## Deviations from Plan

1. [Scope, plan-adjusted by 144-01 and the orchestrator] Added S3b (kettle-util testFixtures `JarEntryBytesMatchers.kt` and its test) and the `metadataVersion` helper; S1 includes the function lookup. No system-property helper.
2. [Rule 3] `AnnotationNodeMatchers.kt` placed in kettle-testkit `src/testFixtures` (package `dev.kettle.testkit.testing`) and its test in `src/test/.../testing/`, because `asm-tree` is not on the testkit main classpath and build files are off-limits.
3. The testkit parity run uses the filter `dev.kettle.testkit.testing.*` (the plan's `dev.kettle.testkit.ClassFactsMatchersTest` filter would not include the new test package).

## Known Stubs

None.

## Unverified

- Consumers outside kettle-testkit and kettle-metadata-frontend were not compiled against the new matchers (no batch uses them yet).
- Full kettle-testkit suite not run (only the matcher package; the plan edits no existing test).
