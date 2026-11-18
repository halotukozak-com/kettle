# Phase 203: Value-Class and Name Batches - Context

**Gathered:** 2026-11-14, revised 2026-11-18 with the audit evidence (planning only; nothing executed)
**Requirements:** IDIOM-05
**Depends on:** Phase 202

## Goal

The approved candidates V2, V3 and V7 are migrated (V4 was the pilot of the previous phase) in small batches (at most about 600 sites each), every batch proven before the next starts.

## Decisions already made

- Every slice is behaviour-preserving. Where a slice cannot be, it is not a slice of this milestone (it becomes a candidate in the census).
- Value classes change JVM signatures (name mangling) and the published API, so this milestone lands before v1.0.0 freezes the API.
- Standing code style (user memory): plain idiomatic Kotlin, no clever constructs; `for`+`if` over `filter`/`forEach` chains when `continue`/`break` were removed; fewer comments (no phase or requirement citations in comments); semantic helpers (`isConstructor`-style) over raw flag tests; extension functions over thin wrapper subclasses.
- Execution style (user memory): test-first; do not run full suites locally, push the feature branch and watch GitHub CI; commit each validated slice before the next starts; ≤4-5 parallel agents; Sonnet for GSD executors; never merge PRs unasked, never post GitHub comments unasked.
- Slices of different phases touch the same files, so phases 199-204 execute strictly in number order; plans inside a phase list their own waves.
- Named proof for a slice (used by every slice plan below): (P1) public API parity: `javap -public -s -cp <module jar before> <classes>` equals the same listing after, for every class the slice touches, except the signatures a value-class plan intends to change (listed in its plan); (P2) per-module test counts and pass sets from CI before and after are identical (`.github/scripts/failing_tests.py` style comparison of the JUnit XML); (P3) for derivation output, the kettle-testkit regression fixtures (`expected.check`) are unchanged; (P4) ktlint and `allWarningsAsErrors` stay green.
- Batch size rule: no batch over about 600 construction and read sites; if the calibrated count is higher the batch is split before it starts. Final batch contents follow the approved RANKED-LIST/VALUE-CLASS-AUDIT; the five plans are the planned shape and are re-cut by the pilot calibration if a batch is over the limit.
- Each batch uses an isolated worktree (`git worktree add --detach`), never the main tree, and a full `--rerun` test run per affected module on CI.

## Verified starting facts (re-measured 2026-11-18 on main 0140aee30; source: the audit in phase 202)

- 131 `src/main` Kotlin files across the build modules (kettle-tasty-emitter 59 after the file splits already merged). `Scala3TreePickler.kt` is 1761 lines. `examples/` and buildSrc are separate.
- `inline fun`: 12 declarations in main (kettle-util 10, metadata-frontend 1, emitter 1); `NonEmptyString` keeps 1 after the earlier inline removal.
- Value classes declared today: 15 = 13 top-level + 2 nested (`Type.Sort`, `ZipFile.ZipEntries`): tasty-emitter `asm/AsmCode.kt` (APIVersion, ClassFileVersion, AccessFlag, NewArrayType, MethodHandleKind, FrameType, VerificationType, Opcode), `ClassReader.kt` ParsingOptions, `Type.kt` Type and nested Sort, `model/QualifiedRef.kt`; kettle-util `NonEmptyString` and `ZipFile` with ZipEntries. All 15 audited: keep.
- Raw name-like census lens: 91 `String`/`Int` parameters and 13 fields (stale: 79 and 11). 30 of the emitter hits (MethodVisitor 18, ClassVisitor 12) are private `Bridge` classes overriding `org.objectweb.asm` signatures; they cannot change, and the public wrapper API is already `NonEmptyString`. The real V2 scope is testkit `ClassFileFacts` (18 params, 7 fields), `ClassFactsMatchers` (14 params), `MemberRef`/`DeclaredMember`/`ClassFacts`, plus metadata-frontend `AsmClassFacts` (9 params, 1 field), `KotlinClassFile.internalName`, `declaredName`: about 49 sites.
- V3 (`JvmInternalName`, none exists today): 105 declarations typed `String`/`NonEmptyString` with `InternalName` in the name (emitter 80, metadata-frontend 14, model 7, compiler-plugin 2, testkit 1, mapper 0). Main occurrences: hostInternalName 148, rootInternalName 147, internalName 129, companionOuterInternalName 89, moduleInternalName 86, ownerInternalName 58, jvmOwnerInternalName 50; tests: rootInternalName 121, jvmOwnerInternalName 146, hostInternalName 133. 66 occurrences sit in `RuntimeBackingSpecCodec`. Over one batch, so it is cut into two plans after a spike.
- V7 (`Descriptor`): about 38 sites; after V3.
- V4 (`MetadataDiagnostic.subject`) is the pilot of phase 202 and is not part of this phase. Current facts for the record: 19 main `skip(` calls, 3 test calls, 1 main and 9 test constructions, 0 main reads, 47 test reads.
- V5 and V6 (the 14 queued model name fields, the RuntimeBackingSpec forwarder cluster) are closed: already `NonEmptyString`.
- Rejected (do not re-propose): NonEmptyList for `Scala3CopyOverload.suppliedIndices` and `Scala3CaseClass.caseAccessors`; typing the emitter `Bridge` String parameters and ASM `Int` slots (`varIndex`, `index`).
- Order decided by the user: file splits (merged) first, then this phase, then the sealed `Scala3SourceUnit` phase, then explicit-API mode. Do not start before the pilot and the file splits are merged.
- No `explicitApi` setting in any build script. ktlint 2.0.0-ALPHA-4 runs through buildSrc `KettleKtlint.kt` with `config/ktlint/baseline.xml`; Kotlin warnings are errors (`allWarningsAsErrors`).
- Related skills: kettle-type-driven-migration, kettle-value-class-derivation, kettle-kotlin-idiom-helpers, kettle-measurement-first-planning.

## Out of scope

Behaviour changes, new features, engine gap fixes (v2.6 gap pool), test hygiene beyond what a touched file needs, and publishing (v0.28).

## Plans (re-cut by the V3 spike: five internal-name slices)

| plan | candidate | scope | note |
|---|---|---|---|
| 203-01 | V2 | testkit `ClassFileFacts`/`ClassFactsMatchers`/`MemberRef`/`DeclaredMember`/`ClassFacts`, metadata-frontend `AsmClassFacts`, `KotlinClassFile.internalName`, `outerInternalName`, `declaredName` (about 49 sites) to `NonEmptyString` | emitter Bridge classes untouched |
| 203-02 | V3 spike | done: GO with changes (`JvmInternalName` over `String` in `kettle-util`, see 203-02-SPIKE.md) | no repo edits |
| 203-03 | V3 slice A | `JvmInternalName` type and tests, model, mapper, metadata-frontend (incl. V2 `KotlinClassFile` members), `IrModuleExtractor`, emitter builder read points (about 403 sites) | predicted getters `getJvmOwnerInternalName-CPufsO0` x4, `getJvmFacadeInternalName-CPufsO0` x2 |
| 203-03b | V3 slice B | `RuntimeBackingSpec*`, builders, codec, parse, sidecar format, ASM `JvmInternalName` overloads, spec tests (about 582 + read points) | never split spec from codec; conversion on read only in CodecParse |
| 203-03c | V3 slice C | module facade, case-class forwarders, case-class backing, `RuntimeBackingPass` and tests (about 368) | |
| 203-04a | V3 slice D | the other 14 RuntimeBacking passes, `ClassMemberTable` and tests (about 412) | |
| 203-04 | V3 slice E | rest of emitter, ASM wrapper cleanup (delete `NonEmptyString` overloads), testkit, V2 re-type (about 350-450) | zero-raw-declarations census checked only here |
| 203-05 | V7 | `Descriptor` (about 38 sites) | after slice E |

Waves: 203-01 and 203-02 (wave 1), 203-03 (wave 2, needs 203-01 merged), 203-03b (3), 203-03c (4), 203-04a (5), 203-04 (6, also needs 203-01), 203-05 (7). B, C, D touch the same files, so they run strictly in sequence. One pull request per plan, each a fresh branch from `origin/main`, never merged by the agent.

Descriptors, package names and flags are separate domain concepts; descriptors get their own `Descriptor` type in 203-05 and are never folded into `JvmInternalName`.
