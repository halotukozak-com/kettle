# Ranked slice list (for user approval)

Date: 2026-11-14. Source: `IDIOM-BASELINE-199.md` plus read-only greps. Order key: risk ascending, sites ascending, dependency order. Proof types are P1 (javap API parity), P2 (test pass sets), P3 (testkit fixtures unchanged), P4 (ktlint and warnings-as-errors). Nothing here changes code.

## Findings that change the plan

1. **The 14 queued name fields are already `NonEmptyString`.** Every field in the queue (KTypeRef.simpleName ... Scala3SourceUnit.rootName) is typed `NonEmptyString` today in `KotlinDecls.kt` and `Scala3Tree.kt`. The "Name" migration the memory describes appears complete (798 `NonEmptyString` mentions in main). Phase 203's "14 queued core-model fields" scope is stale; only a confirm-and-close check is needed. Please confirm that "Name" means `NonEmptyString`; if a distinct `Name` type is intended, say so.
2. **The RuntimeBackingSpec forwarder cluster is already `NonEmptyString`** (88 `NonEmptyString` fields, zero `String` fields in `RuntimeBackingSpec.kt`). It needs no String-to-Name batch. A separate type for JVM internal names (`rootInternalName`, `hostInternalName`, `companionOuterInternalName`, `jvmOwnerInternalName`) remains an option, see V3.
3. Remaining raw `String` name-like declarations are few and concentrated: 11 fields and 79 parameters in total, 57 of the parameters in ASM-shaped visitor APIs and testkit facts.
4. The census counts 123 files, not 126.

## Construction-site counts (class-name followed by `(`, grep; fields are already migrated, so these size a hypothetical re-typing only)

| class | main | tests |
|---|---|---|
| KTypeRef | 22 | 366 |
| KTypeParam | 3 | 76 |
| KValueParam | 7 | 449 |
| KFunctionDecl | 3 | 284 |
| KPropertyDecl | 3 | 43 |
| KClassDecl | 3 | 340 |
| Scala3TypeParam | 3 | 35 |
| Scala3Param | 18 | 342 |
| Scala3DefDef | 23 | 266 |
| Scala3ValDef | 4 | 58 |
| Scala3ClassDef | 5 | 143 |
| Scala3ObjectDef | 11 | 132 |
| Scala3SourceUnit | 5 | 211 |
| Scala3TypeRef (sealed, 6 variants) | not counted | not counted |

The context text's "about 3400 construction sites" is the test-heavy total (test column sums to about 2750 plus fixtures); the main side is under 110.

`MetadataDiagnostic.subject` (kettle-metadata-frontend, `String`): 1 main construction site (`MetadataDiagnostics.skip`), 20 `skip(` call sites in main, 6 in tests, 11 `MetadataDiagnostic(` constructions in total (mostly tests), 48 `.subject` reads. Subjects are free-form class names or paths, not a closed domain; value-class payoff is low.

## Ranked rows

Rows R1-R10 are lens fixes (owner Phase 200 unless stated), V rows are value-class or type candidates (Phases 202-203), I rows are inline (Phase 201).

| # | candidate | module / file | sites | risk | proof | owner |
|---|---|---|---|---|---|---|
| 1 | `!!` removal (3 sites) | tasty-emitter RuntimeBackingSpecBuilders, InlineBodyTransplantRuntimeBacking; consumer DerivedJarAssembler | 3 | very low | P2 P4 | 200 |
| 2 | `else -> error/throw` catch-alls to exhaustive sealed `when` (6) | tasty-emitter RuntimeBackingSpecCodec 4, RuntimeBackingSidecarFormat 1; compiler-plugin KettleCommandLineProcessor 1 | 6 | low | P2 P4 | 200 |
| 3 | `else null` to `takeIf`/safe-call idiom (3) | util NonEmptyString, model KotlinDecls, mapper FunctionMapping | 3 | low | P2 P4 | 200 |
| 4 | unsafe `as T` (7) | tasty-emitter MethodVisitor 3, testkit ScalaOracle 2, metadata-frontend MetadataReader 1, gradle-plugin KettleGradlePlugin 1 | 7 | low | P1 P2 | 200 |
| 5 | `requireNotNull`/`checkNotNull` to sealed-variant fields (32; backlog from the sealed-hierarchy sweep) | Scala3TreePickler, RuntimeBackingSpecCodec, RuntimeBackingSpecBuilders, RuntimeBackingPass 4 each; ModuleMapping 3 | 32 | medium (model shape changes touch tests) | P1 P2 P3 | 200 |
| 6 | `.forEach` to `for` loops (7) | emitter NameTableWriter 2, metadata-frontend MetadataModuleExtractor 2, others 3 | 7 | very low | P2 P4 | 200 |
| 7 | `mutable*Of` to `buildList/buildMap/buildSet` where it is a local accumulator (88; builders already 16) | tasty-emitter RuntimeBackingSpecCodec 14, ModuleFacadeRuntimeBacking 7; mapper OverloadCollisionResolution 5 and 17 total | 88 | low-medium (only where the mutable value does not escape) | P2 P3 | 200 |
| 8 | `.let {` chains to named locals or helpers (102) | RuntimeBackingSpecBuilders 19, Scala3TreePickler 11, MetadataTypeMapperImpl 9, IrModuleExtractor 9, FunctionMapping 6 | 102 | medium (readability judgement per site) | P2 P3 | 200 |
| 9 | `Pair<`/`Triple<` to named data classes (19) | util DeepRecursive 5, testkit ClassFactsMatchers 4, mapper ModuleMapping 3 | 19 | low | P1 P2 | 200 |
| 10 | anonymous `object :` to named classes or extension helpers (11) | tasty-emitter ClassFileEditor 4, testkit ClassFileFacts 2 | 11 | low-medium | P1 P2 P3 | 200 |
| 11 | `as?` discipline (31) | RuntimeBackingSpecBuilders 6, KotlinDecls 6, MetadataClassExtractor 6, IrModuleExtractor 5 | 31 | medium | P2 P3 | 200 |
| I1 | inline audit: NonEmptyString family (25 `inline fun`, `@PublishedApi internal` members) | util NonEmptyString | 25 | medium (binary API of a value class) | P1 plus bytecode size | 201 |
| I2 | inline audit: Nullable, Reason, NonEmptyList, IO, Catching, tasty-emitter 1 | util | 11 | low | P1 plus size | 201 |
| V1 | audit of the 15 existing value classes (boxing, mangling, reflection) | tasty-emitter AsmCode 8, Type 2, ClassReader 1, QualifiedRef 1; util ZipFile 2, NonEmptyString 1 | 15 | none (audit) | n/a | 202 |
| V2 | String name params and fields in visitor/facts APIs to a typed name | tasty-emitter MethodVisitor 18 / ClassVisitor 12 params; testkit ClassFileFacts 18 params 7 fields, ClassFactsMatchers 14 | about 70 | medium (ASM signatures mirror `org.objectweb.asm`, mangling) | P1 P2 | 202 pilot, 203 batch |
| V3 | JVM internal-name type distinct from `NonEmptyString` (rootInternalName, jvmOwnerInternalName, hostInternalName, MetadataReader.internalName, AsmClassFacts.outerInternalName) | model, tasty-emitter, metadata-frontend | not measured, spans 14+ fields over 3 modules | high (cross-module signatures, sidecar format) | P1 P2 P3 | 203 only if approved |
| V4 | `MetadataDiagnostic.subject` | metadata-frontend | 1 constructor, 11 total constructions, 48 reads | low payoff | P1 P2 | candidate, recommend defer |
| V5 | the 14 queued core-model fields | model | already `NonEmptyString` | none | confirm only | close |
| V6 | RuntimeBackingSpec forwarder cluster to Name | tasty-emitter | already `NonEmptyString` | none | confirm only | close |

Ordering note: rows 1-4 and 6 can run first as one low-risk slice batch; 5 depends on no other row but is the largest model-shape change and should precede 11 (same files); 7 and 8 are the bulk and should run per module, smallest module first (compiler-plugin, consumer, metadata-frontend, mapper, then tasty-emitter last).

## Not slices (candidates kept out)

- `companion object` (12): AsmCode 8 and Type 2 hold constants for value classes; companion-block migration is a separate skill and a separate milestone.
- Public API changes from value classes cannot be behaviour-preserving; V2 and V3 are only slices if the user accepts mangled signatures before v1.0.0.

## Approval needed

Reply `approved`, or reorder/cut rows (cut rows move to a `Deferred` section). Specific questions: (a) is "Name" = `NonEmptyString`, so V5 and V6 are just closed; (b) V2/V3 in or out; (c) row 8 (`.let`, 102 sites) wholesale or only chains of three or more.

## Approval (user, 2026-11-14)

(a) "Name" = NonEmptyString; V5 and V6 are closed (confirmed in code: the model has no String name fields left). (b) V2 and V3 are IN. (c) Row 8 (`.let`): only chains of three or more or nested ones, not wholesale. (d) V4 (`MetadataDiagnostic.subject`) is IN (user: "rozwin").
