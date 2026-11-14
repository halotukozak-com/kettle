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

- 123 `src/main` Kotlin files across the build modules (kettle-tasty-emitter 51, kettle-mapper 12, kettle-metadata-frontend 12, kettle-testkit 12, kettle-util 10, kettle-model 8, kettle-compiler-plugin 7, kettle-consumer 4, kettle-gradle-plugin 4, kettle-consumer-support 3; `examples/` and buildSrc are separate). The earlier figures of 126 and 140 were an arithmetic slip and a count that included examples and buildSrc; BASELINE.md states the file set.
- Largest files: Scala3TreePickler.kt 1774 lines, RuntimeBackingSpecBuilders.kt 1351, Scala3Tree.kt 1040, ModuleFacadeRuntimeBacking.kt 969, FunctionMapping.kt 760.
- `inline fun`: 36 declarations in main sources after the census script fix: kettle-util 35 (NonEmptyString 25), kettle-tasty-emitter 1.
- Value classes declared today: tasty-emitter `asm/AsmCode.kt` (APIVersion, ClassFileVersion, AccessFlag, NewArrayType, MethodHandleKind, FrameType, VerificationType, Opcode), `ClassReader.kt` ParsingOptions, `Type.kt` Type and nested Sort, `model/QualifiedRef.kt` QualifiedRef; kettle-util `NonEmptyString` (with `@PublishedApi internal` members) and `ZipFile` with nested ZipEntries. That is 15 declarations including nested ones, against the roadmap's 13.
- Measured 2026-11-14 (RANKED-LIST.md): the 14 queued name fields and the RuntimeBackingSpec forwarder cluster are already `NonEmptyString` (user: "Name" means `NonEmptyString`; rows V5 and V6 are closed). Remaining raw `String` name-like declarations: 11 fields and 79 parameters, 57 of the parameters in ASM-shaped visitor APIs and testkit facts (MethodVisitor 18, ClassVisitor 12, ClassFileFacts 18 params and 7 fields, ClassFactsMatchers 14).
- Rejected (do not re-propose): NonEmptyList for `Scala3CopyOverload.suppliedIndices` and `Scala3CaseClass.caseAccessors`.
- Approved by the user 2026-11-14 and in scope: V2 (String name params and fields in the visitor and facts APIs to a typed name), V3 (a JVM internal-name type distinct from `NonEmptyString`, for example `JvmInternalName`: rootInternalName, jvmOwnerInternalName, hostInternalName, companionOuterInternalName, MetadataReader.internalName, AsmClassFacts.outerInternalName; spans model, tasty-emitter and metadata-frontend, about 14 or more fields, not yet measured), V4 (`MetadataDiagnostic.subject` in kettle-metadata-frontend: 1 main constructor site, 20 `skip(` calls in main and 6 in tests, 11 constructions, 48 `.subject` reads). V3 runs after V2.
- No `explicitApi` setting in any build script. ktlint 2.0.0-ALPHA-4 runs through buildSrc `KettleKtlint.kt` with `config/ktlint/baseline.xml`; Kotlin warnings are errors (`allWarningsAsErrors`).
- Related skills that apply during execution: kettle-type-driven-migration, kettle-value-class-derivation, kettle-kotlin-idiom-helpers, kotlin-continue-break-removal, kotlin-invariant-sealed-hierarchy, repo-wide-pattern-sweep, kettle-measurement-first-planning.

## Out of scope

Behaviour changes, new features, engine gap fixes (v2.6 gap pool), test hygiene beyond what a touched file needs, and publishing (v0.28).

## Candidates carried into the audit (user-approved 2026-11-14)

V2 (typed name for String name params and fields in visitor and facts APIs), V3 (distinct JVM internal-name type), V4 (`MetadataDiagnostic.subject`). V5 and V6 are closed and need no audit row beyond a confirmation line. V4 is the expected pilot (smallest, one main construction site, no ASM mirroring); the audit may choose otherwise with reasons.
