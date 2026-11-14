# Phase 202: Value-Class Audit and Pilot - Context

**Gathered:** 2026-11-14 (planning only; nothing executed)
**Requirements:** IDIOM-04
**Depends on:** Phases 199 and 201

## Goal

The 15 existing value-class declarations are audited, every domain-concept String or primitive is ranked as a candidate with its boxing, mangling, Java-caller and reflection consequences, and one candidate is piloted end to end test-first.

## Decisions already made

- Every slice is behaviour-preserving. Where a slice cannot be, it is not a slice of this milestone (it becomes a candidate in the census).
- Value classes change JVM signatures (name mangling) and the published API, so this milestone lands before v1.0.0 freezes the API.
- Standing code style (user memory): plain idiomatic Kotlin, no clever constructs; `for`+`if` over `filter`/`forEach` chains when `continue`/`break` were removed; fewer comments (no phase or requirement citations in comments); semantic helpers (`isConstructor`-style) over raw flag tests; extension functions over thin wrapper subclasses.
- Execution style (user memory): test-first; do not run full suites locally, push the feature branch and watch GitHub CI; commit each validated slice before the next starts; ≤4-5 parallel agents; Sonnet for GSD executors; never merge PRs unasked, never post GitHub comments unasked.
- Slices of different phases touch the same files, so phases 199-204 execute strictly in number order; plans inside a phase list their own waves.
- Named proof for a slice (used by every slice plan below): (P1) public API parity: `javap -public -s -cp <module jar before> <classes>` equals the same listing after, for every class the slice touches, except the signatures a value-class plan intends to change (listed in its plan); (P2) per-module test counts and pass sets from CI before and after are identical (`.github/scripts/failing_tests.py` style comparison of the JUnit XML); (P3) for derivation output, the kettle-testkit regression fixtures (`expected.check`) are unchanged; (P4) ktlint and `allWarningsAsErrors` stay green.
- Judging criteria per candidate: boxing (generics, nullable, collections and interface implementations box a value class), JVM name mangling of functions that take it (published and Java-visible API), Java and reflection callers (kettle-gradle-plugin, kettle-consumer entry points, sbt and Mill plugins read the model through reflection or the classpath), and Kettle's own derivation of value classes (the mapper treats `@JvmInline` classes specially, so a Kettle-internal value class must not change what the mapper sees in user code).
- JVM internal names, descriptors, method and field names, package names, qualified names, access flags, indices, ids and versions are distinct domain concepts; they must not share one wrapper (the `hostInternalName` versus `Name` split from the migration queue).

## Verified starting facts (read-only grep, 2026-11-14)

- 126 `src/main` Kotlin files across the build modules (kettle-tasty-emitter 51, kettle-mapper 12, kettle-metadata-frontend 12, kettle-testkit 12, kettle-util 10, kettle-model 8, kettle-compiler-plugin 7, kettle-consumer 4, kettle-gradle-plugin 4, kettle-consumer-support 3; `examples/` and buildSrc are separate). The roadmap's "140 files" counted examples and buildSrc too, so the census must state its file set.
- Largest files: Scala3TreePickler.kt 1774 lines, RuntimeBackingSpecBuilders.kt 1351, Scala3Tree.kt 1040, ModuleFacadeRuntimeBacking.kt 969, FunctionMapping.kt 760.
- `inline fun`: 37 declarations in main sources: kettle-util 30 (one file family around NonEmptyString/NonEmptyList/ZipFile), kettle-tasty-emitter 6, kettle-model 1.
- Value classes declared today: tasty-emitter `asm/AsmCode.kt` (APIVersion, ClassFileVersion, AccessFlag, NewArrayType, MethodHandleKind, FrameType, VerificationType, Opcode), `ClassReader.kt` ParsingOptions, `Type.kt` Type and nested Sort, `model/QualifiedRef.kt` QualifiedRef; kettle-util `NonEmptyString` (with `@PublishedApi internal` members) and `ZipFile` with nested ZipEntries. That is 15 declarations including nested ones, against the roadmap's 13.
- Type-driven migration queue (user memory, measured 2026-10-30): 14 name-like fields in `kettle-model/.../intermediate/KotlinDecls.kt` and `.../scala3/Scala3Tree.kt`: KTypeRef.simpleName, KTypeParam.name, KValueParam.name, KFunctionDecl.name, KPropertyDecl.name, KClassDecl.simpleName, Scala3TypeRef.simpleName, Scala3TypeParam.name, Scala3Param.name, Scala3DefDef.name, Scala3ValDef.name, Scala3ClassDef.simpleName, Scala3ObjectDef.simpleName, Scala3SourceUnit.rootName; about 3400 construction sites (KClassDecl( ~285-393, Scala3DefDef( 263, Scala3ClassDef( ~128-189). Seven fields already migrated to `Name`/`NonEmptyList`. Rejected (do not re-propose): NonEmptyList for `Scala3CopyOverload.suppliedIndices` and `Scala3CaseClass.caseAccessors`. New candidates not yet measured: `MetadataDiagnostic.subject` (kettle-testkit) and the ~28 String fields in the RuntimeBackingSpec forwarder cluster, which mixes plain names (Name) with JVM internal names (`hostInternalName`, `companionOuterInternalName`) that need their own type, not Name.
- `!!` appears 3 times in main sources; `requireNotNull`/`checkNotNull` is concentrated in Scala3TreePickler.kt (5), RuntimeBackingSpecCodec.kt (4), RuntimeBackingSpecBuilders.kt (4), RuntimeBackingPass.kt (4), ClassMemberTable.kt (3).
- No `explicitApi` setting in any build script. ktlint 2.0.0-ALPHA-4 runs through buildSrc `KettleKtlint.kt` with `config/ktlint/baseline.xml`; Kotlin warnings are errors (`allWarningsAsErrors`).
- Related skills that apply during execution: kettle-type-driven-migration, kettle-value-class-derivation, kettle-kotlin-idiom-helpers, kotlin-continue-break-removal, kotlin-invariant-sealed-hierarchy, repo-wide-pattern-sweep, kettle-measurement-first-planning.

## Out of scope

Behaviour changes, new features, engine gap fixes (v2.6 gap pool), test hygiene beyond what a touched file needs, and publishing (v0.28).
