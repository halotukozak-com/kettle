# Phase 203: Value-Class and Name Batches - Context

**Gathered:** 2026-11-14 (planning only; nothing executed)
**Requirements:** IDIOM-05
**Depends on:** Phase 202

## Goal

The approved candidates V2, V3 and V4 are migrated in small batches (at most about 600 sites each), every batch proven before the next starts.

## Decisions already made

- Every slice is behaviour-preserving. Where a slice cannot be, it is not a slice of this milestone (it becomes a candidate in the census).
- Value classes change JVM signatures (name mangling) and the published API, so this milestone lands before v1.0.0 freezes the API.
- Standing code style (user memory): plain idiomatic Kotlin, no clever constructs; `for`+`if` over `filter`/`forEach` chains when `continue`/`break` were removed; fewer comments (no phase or requirement citations in comments); semantic helpers (`isConstructor`-style) over raw flag tests; extension functions over thin wrapper subclasses.
- Execution style (user memory): test-first; do not run full suites locally, push the feature branch and watch GitHub CI; commit each validated slice before the next starts; ≤4-5 parallel agents; Sonnet for GSD executors; never merge PRs unasked, never post GitHub comments unasked.
- Slices of different phases touch the same files, so phases 199-204 execute strictly in number order; plans inside a phase list their own waves.
- Named proof for a slice (used by every slice plan below): (P1) public API parity: `javap -public -s -cp <module jar before> <classes>` equals the same listing after, for every class the slice touches, except the signatures a value-class plan intends to change (listed in its plan); (P2) per-module test counts and pass sets from CI before and after are identical (`.github/scripts/failing_tests.py` style comparison of the JUnit XML); (P3) for derivation output, the kettle-testkit regression fixtures (`expected.check`) are unchanged; (P4) ktlint and `allWarningsAsErrors` stay green.
- Batch size rule: no batch over about 600 construction and read sites; if the calibrated count is higher the batch is split before it starts. Final batch contents follow the approved RANKED-LIST/VALUE-CLASS-AUDIT; the five plans are the planned shape and are re-cut by the pilot calibration if a batch is over the limit.
- Each batch uses an isolated worktree (`git worktree add --detach`), never the main tree, and a full `--rerun` test run per affected module on CI.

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

## Batches (replace the former A-F cut, which is stale)

| plan | candidate | scope | note |
|---|---|---|---|
| 203-01 | V2a | tasty-emitter `asm/` visitor APIs (MethodVisitor 18, ClassVisitor 12 String params) | ASM signature mirroring: members that override or mirror `org.objectweb.asm` keep `String` and gain typed extension overloads (skill kotlin-no-indirection-wrappers); only Kettle-owned declarations change; mangling risk checked by P1 |
| 203-02 | V2b | testkit facts (ClassFileFacts 18 params and 7 fields, ClassFactsMatchers 14) | testkit is consumed by every module's tests; count test sites first |
| 203-03 | V3a | new `JvmInternalName` in kettle-util or kettle-model (placed by the module graph), model fields rootInternalName, jvmOwnerInternalName, hostInternalName, companionOuterInternalName and the tasty-emitter forwarder cluster | after V2; sidecar format risk: the on-disk text must be byte-identical (P3 plus a round-trip test written first) |
| 203-04 | V3b | metadata-frontend (MetadataReader.internalName), AsmClassFacts.outerInternalName, remaining raw internal-name strings found by the census | cross-module; boundary conversion only at emission and classfile/metadata reading |
| 203-05 | V4 | `MetadataDiagnostic.subject` | skipped with a note in the summary if the value-class pilot already migrated it |

Descriptors, package names and flags are separate domain concepts; they are touched only if the audit ranks them in, never folded into `JvmInternalName`.
