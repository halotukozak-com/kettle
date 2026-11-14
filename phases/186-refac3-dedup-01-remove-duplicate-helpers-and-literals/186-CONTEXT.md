# Phase 186: Remove Duplicate Helpers and Literals - Context

Milestone v0.26. Builds on the open list in the code-duplication memory (BackingResult, ClassVisitor and RuntimeBackingSpec.kt are already RESOLVED).

## Open items (re-measured at planning time; 185-01 overrides the counts)
1. Missing `const` / constants in class bodies of tests: move literals (`PKG`, `ROOT`, `MARKER_DESC`) to a companion object or file scope. `const` is only legal top-level, in an object, or in a companion.
2. Hand-rolled type literals: `Scala3TypeRef("java.lang","String")` vs `Scala3TypeRef.STRING`; `KTypeRef` has no well-known constants in its companion at all (220+ sites on 2026-10-23). Adding constants to `KTypeRef` is a model change: it must not alter equality or serialised form; it touches kettle-model (not an engine hot file) but ~hundreds of test sites.
3. `jvmOwnerIsStatic = ` at 62 sites; judge per site whether it only repeats the default `true` (drop) or is deliberate (keep, and name it with a helper).
4. `URLClassLoader` plus temp-dir boilerplate: `kettle-util/.../ClassLoading.kt` (`urlClassLoaderOf`, tested by ClassLoadingTest) is the production home and is EXTENDED, not replaced; test copies move to the testkit utility layer by composition (skill kettle-test-authoring), after checking the module dependency graph.
5. `AnnotationNode.value`: defined in MetadataReader.kt (production) and testkit AnnotationNodeMatchers.kt now; confirm and merge only if the dependency graph allows (metadata-frontend production code must not depend on testkit).
6. Fixture-description and Gradle-probe/purity-gate boilerplate in `build.gradle.kts` files (see skill kettle-gradle-build-hygiene).

## Rules
- Test sources and testkit first (they are not engine files and do not conflict with Phase 151); main sources of the engine only if SLICE-MAP.md marks them startable.
- Idiom of replacements follows the skills kettle-kotlin-idiom-helpers and kotlin-no-indirection-wrappers. Idiomatic-Kotlin rewrites beyond the dedup itself are v0.30.
- One PR per plan; no mixed concerns.

## Corrections from the 185 slice map (2026-11-14, supersede the counts above)
- Item 1 (class-body constants): 0 sites remain; dropped from 186-01.
- Item 2 (well-known type constants): `KTypeRef` constants already exist and no literal copy of a `Scala3TypeRef` constant remains; the old 186-02 is removed, its only residue (KotlinDecls.kt:210, Nothing) moves to 188-05, the single owner of KotlinDecls.kt.
- Item 3 (`jvmOwnerIsStatic`): 62 sites, 28 `= true`, 22 of them in RuntimeBackingSpecTest.kt; the default exists only on `toScala3` (FunctionMapping.kt:65 and :600) and the two Scala3 def classes, so judge per site.
- Item 4 (`URLClassLoader`): 10 files, not 20.
- Item 5 (`AnnotationNode.value`): already one public definition; nothing to do.
- Item 6 (Gradle probes): owns kettle-testkit/build.gradle.kts (1384 lines) and kettle-compiler-plugin/build.gradle.kts (registerKotlinLineTestTask 120); both are not engine files and startable now.
- Plan count is now 2: 186-01 (redundant `jvmOwnerIsStatic = true`) and 186-02 (class-loading helper, Gradle probes).
