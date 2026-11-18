# Value-class audit and ranked candidates

Measured 2026-11-18 on `origin/main` 0140aee30 (detached worktree, jars built with `./gradlew --offline :kettle-util:jar :kettle-model:jar :kettle-metadata-frontend:jar :kettle-tasty-emitter:jar :kettle-testkit:jar`; `javap -public` figures come from those jars). Census: `.planning/tools/kotlin_census.py --root <worktree>`. Declarations are cited by name, not by line, because phase 188 file splits are in flight (lines shift; names do not). Nothing in this document changes code.

## 0. Re-measured numbers versus the 2026-11-14 context

| fact | stale (2026-11-14) | now | note |
|---|---|---|---|
| `src/main` Kotlin files (build modules) | 123 | 131 | +8 from 188 splits already merged (kettle-tasty-emitter 51 to 59) |
| `inline fun` in main | 36 (util 35, NonEmptyString 25, emitter 1) | 12 (util 10, metadata-frontend 1, emitter 1; NonEmptyString 1) | phase 201 removed the NonEmptyString inlines |
| value class declarations | 15 (roadmap said 13) | 15 = 13 top-level + 2 nested (`Type.Sort`, `ZipFile.ZipEntries`) | unchanged; the figure "12" is the top-level count minus `NonEmptyString`/`ZipFile`, the full count is 15 |
| `Scala3TreePickler.kt` | 1774 lines | 1761 lines | still one file; 188 split pending |
| `string_name_param` (census lens) | 79 | 91 | the four named files are unchanged (MethodVisitor 18, ClassVisitor 12, ClassFileFacts 18, ClassFactsMatchers 14); delta is AsmClassFacts 9, ConsumerJarOracle 3, CaseClassRuntimeBacking 4, ZipFile 3, SignedJarHygiene 2, FixtureDescription 2, others 1 each |
| `string_name_field` | 11 | 13 | ClassFileFacts 7, IrModuleExtractor 2, AsmClassFacts 1, MetadataReader 1, TastyFileWriter 1, KettleDoctorReport 1 |
| `MetadataDiagnostic.subject` | 1 ctor, 20 `skip(`, 6 test `skip(`, 11 constructions, 48 reads | still `val subject: String`; 19 main `diagnostics.skip(` calls (+ the declaration), 3 test calls, 1 main + 9 test constructions, 0 main reads, 47 test reads | all reads are tests |
| JVM internal-name type | none | none (`JvmInternalName` does not exist) | |
| V3 field/param count | "14+, not measured" | 105 declarations typed `NonEmptyString`/`String` whose name contains `InternalName` (emitter 80, metadata-frontend 14, model 7, compiler-plugin 2, testkit 1, mapper 0); name occurrences main: hostInternalName 148, rootInternalName 147, internalName 129, companionOuterInternalName 89, moduleInternalName 86, ownerInternalName 58, jvmOwnerInternalName 50; tests: rootInternalName 121, jvmOwnerInternalName 146, hostInternalName 133 | |

**Finding that changes V2.** The 30 emitter hits (ClassVisitor 12, MethodVisitor 18) are all inside the private `Bridge` classes whose methods override `org.objectweb.asm.ClassVisitor`/`MethodVisitor`. Their `String` parameters are the ASM signature and cannot change; the public wrapper API (`open fun visitParameter(name: NonEmptyString, ...)`, `visitAnnotation(descriptor: NonEmptyString, ...)`) is already typed. So V2's real scope is only the testkit facts (`ClassFileFacts`, `ClassFactsMatchers`: 32 params plus 7 fields) and `AsmClassFacts` in metadata-frontend (9 params plus 1 field), about 49 sites, not about 70.

## 1. Audit of the 15 existing declarations

Boxing rule applied: a value class is boxed when used as a generic argument, as a nullable over a primitive, through an interface it implements, or through a generic bound. Nullable over a non-null reference underlying type (String, ASM `Type`, `ZipFile`) is not boxed. Mangling facts come from `javap -public` on the jars above.

| # | declaration | underlying | uses (main tokens / files) | boxing at real use sites | mangling and visibility | verdict |
|---|---|---|---|---|---|---|
| 1 | `APIVersion` (AsmCode.kt) | Int | 31 / 8 | boxes only via `AsmCode<T>` generic helpers (`disjoint`, `intersects`, 15 uses repo-wide, mostly `AccessFlag`) and `Comparable`; none nullable | public `-impl` statics and `-hash` suffixes; emitter jar lists 902 mangled public members overall | keep |
| 2 | `ClassFileVersion` (AsmCode.kt) | Int | 38 / 4 | same as 1 | same | keep |
| 3 | `AccessFlag` (AsmCode.kt) | Int | 111 / 14 | boxes in `AccessFlag?` (ClassAccess, 2 sites: Int nullable) and `Map<NonEmptyString, AccessFlag>` (ModuleFacadeRuntimeBacking 3 sites, ValueClassErasureBridgeRuntimeBacking 1); `disjoint`/`intersects` calls box | `isPublic-impl`, `and-0QD9Rck`, `or-0QD9Rck`, `inv-r-dMcOY` public statics | keep; if the boxed Map sites ever show up in a profile, change those four to `Int`-keyed local helpers, not the class |
| 4 | `NewArrayType` (AsmCode.kt) | Int | 19 / 2 | no generic or nullable use | mangled | keep |
| 5 | `MethodHandleKind` (AsmCode.kt) | Int | 13 / 2 | none | mangled | keep |
| 6 | `FrameType` (AsmCode.kt) | Int | 14 / 4 | none | mangled | keep |
| 7 | `VerificationType` (AsmCode.kt) | Int | 9 / 1 | none | mangled | keep |
| 8 | `Opcode` (AsmCode.kt) | Int | 546 / 27 | none nullable or generic besides the self-reference `AsmCode<Opcode>`; hottest class, so the 15 `disjoint`/`intersects` helper calls are the only boxing risk and none use `Opcode` | mangled | keep |
| 9 | `ParsingOptions` (ClassReader.kt) | Int | 27 / 3 | none; does not implement `AsmCode`, so `or` is an ordinary mangled member | mangled | keep (candidate to join `AsmCode<T>` only if a second flag-combinator appears; not a priority) |
| 10 | `Type` (Type.kt) | ASM `Type` (reference) | 190 / 29 | `argumentTypes` returns `List<Type>` (boxes each element; 11 generic-argument uses, all in emitter) and is the only boxed path; non-nullable use dominates | `getArgumentTypes-impl(org.objectweb.asm.Type)` and similar statics, private constructor, public API of kettle-tasty-emitter | keep; `List<Type>` boxing is a known, accepted cost |
| 11 | `Type.Sort` (Type.kt) | Int | 2 tokens / 1 file | none | mangled | keep |
| 12 | `QualifiedRef` (emitter `model/QualifiedRef.kt`) | `NonEmptyString` (a value class over String) | 17 / 4 | `NonEmptyList<QualifiedRef>` in `MinimalClassDef.parents` boxes (1 site); the rest is direct | `getDottedName-_MszpII()` returns String; constants `getANY-AdXYxEU()` etc. | keep; the nested value class over a value class does unbox to String as the javap shows |
| 13 | `NonEmptyString` (util) | String | 1108 / 74 | 159 nullable uses (not boxed: reference underlying) and 132 generic-argument uses (`List`/`Set`/`Map`/`Pair`/`NonEmptyList`: boxed) | mangled public API in kettle-util jar (`substring-oMTeqTQ`, `plus-FCwFbaY`, ...); `@PublishedApi internal` constructor and `value` member remain (the inline contract); now only 1 `inline fun` | keep; the `@PublishedApi internal` pair stays as long as any inline function references it (1 left: confirm before removing) |
| 14 | `ZipFile` (util) | `java.util.zip.ZipFile` | 13 / 4 | no generic or nullable use | `all-HsN1c9A(java.util.zip.ZipFile)` etc. | keep |
| 15 | `ZipFile.ZipEntries` (util) | `Sequence<ZipEntry>` | 11 / 1 | `equals-impl0(Sequence, Sequence)`; implements `Sequence` by delegation, so use through the interface boxes (expected) | mangled | keep |

No declaration is a remove or change candidate. Nothing found that would reach reflection: `kettle-sbt-plugin` and `kettle-mill-plugin` reference none of `halotukozak.kettle.util|model|emitter|metadata`; `kettle-gradle-plugin` imports only `KettlePluginCoordinates` from model. `QualifiedRef` is the only value class the mapper could confuse with user code: it lives in the emitter's own `model` package and is never derived, so no mapper hazard.

## 2. Candidate census (String and Int standing for a domain concept)

Lens: names matching `name|owner|descriptor|desc|flags|index|version|internal`. Totals now: 91 String/Int parameters and 13 fields. Where the hits are:

| module | params | fields | what they are |
|---|---|---|---|
| kettle-tasty-emitter | 37 String + 28 Int | 1 String + 2 Int | 30 String params are private `Bridge` overrides of ASM (fixed by ASM); 16 `descriptor`, 13 `name`; 10 `varIndex`/7 `index` Ints in MethodVisitor are ASM local slots; 4 `rootDesc` CaseClassRuntimeBacking |
| kettle-testkit | 41 String | 8 String | ClassFileFacts (18 + 7), ClassFactsMatchers (14), ConsumerJarOracle 3, FixtureDescription 2 |
| kettle-metadata-frontend | 10 | 2 | AsmClassFacts 9 params + 1 field (`outerInternalName`), KotlinClassFile `internalName`, `declaredName` |
| kettle-consumer-support | 12 | 1 | `kettleVersion`/`scalaVersion` 6+6 in DerivedJarCache; `fileName` |
| kettle-mapper | 0 | 2 Int | `fileIndex`, `unitIndex` |
| kettle-consumer | 2 | 0 | SignedJarHygiene |
| kettle-compiler-plugin | 0 | 2 | IrModuleExtractor `owner`, `name` |
| kettle-util | 3 | 0 | ZipFile `name: String` (zip entry names) |

## 3. Ranked candidate list

Order key: risk ascending, then payoff, then dependency order. "Judgement" columns follow the four criteria in the phase context: boxing, mangling and Java-visible effect, reflection, and Kettle's own derivation.

| rank | id | candidate | sites | proposed type | boxing | mangling and Java-visible | reflection and derivation | verdict |
|---|---|---|---|---|---|---|---|---|
| 1 | V4 | `MetadataDiagnostic.subject` (metadata-frontend) | 1 main ctor + `skip(subject)` declaration, 19 main `skip` calls, 3 test `skip` calls, 9 test constructions, 47 test reads (0 main reads) | `NonEmptyString` | none in main: the field is a plain property, never a generic argument. Boxed only in test code that does `map { it.subject }` (1 site in SqldelightRuntime...ProofTest) | public constructor today is `(String, String, KSourceLocation)` and `getSubject()`; after: `getSubject-<hash>()` and a synthetic constructor (not callable from Java). Published module kettle-metadata-frontend. Allowed pre-1.0 | no reflection reader; no derivation involvement | **pilot** (see section 4) |
| 2 | V2a | testkit `ClassFileFacts`/`ClassFactsMatchers`/`MemberRef`/`DeclaredMember`/`ClassFacts` String names and descriptors | 32 params, 7 fields | `NonEmptyString` (names, descriptors) now; re-type to `JvmInternalName` with V3 | `ClassFacts.interfaces: List<String>`, `Set<MemberRef>`, `Map<String, ClassFacts>` box once typed (these are collection elements) | public API of kettle-testkit (published): data class component functions and `copy` get mangled | no reflection; no derivation | do after V4; low risk, test support only |
| 3 | V2b | metadata-frontend `AsmClassFacts` params and `outerInternalName`, `KotlinClassFile.internalName`, `declaredName` | 9 params + 3 fields | `NonEmptyString` now, `JvmInternalName` after V3 | `Map`/`List` returns box | public object `AsmClassFacts` and public class `KotlinClassFile`: `getInternalName()` becomes `getInternalName-<hash>()` | none | after V2a |
| 4 | V3 | distinct `JvmInternalName` replacing `NonEmptyString` for internal names | 105 declarations (emitter 80, metadata-frontend 14, model 7, compiler-plugin 2, testkit 1); ~400 main occurrences, ~420 test occurrences of the six main field names | new `JvmInternalName` (value class over `NonEmptyString` or over `String`: pick over `String` so `JvmInternalName?` does not need the nested-value-class nullable rule; verify with `javap` in the spike) | `companionOuterInternalName: NonEmptyString?` (89 occurrences) stays unboxed if it wraps String directly; `interfaceInternalNames: List<...>` boxes (12 occurrences). Also 66 occurrences in `RuntimeBackingSpecCodec` (sidecar encode/decode) | model jar public API: `getJvmOwnerInternalName--Z83QFw()` (4 functions) and `getJvmFacadeInternalName--Z83QFw()` (2) change hash; emitter spec classes public | sidecar format serializes names as strings, so no format change if the codec converts at its boundary (P3 fixtures unchanged expected) ; the mapper reads `jvmOwnerInternalName` 1 file | **high risk, do after the 188 splits settle**: it touches `RuntimeBackingSpec*` files being split now; needs its own plan and a spike for the nullable nested case |
| 5 | V7 | `Descriptor` type for JVM descriptors (`rootDesc`, `descriptor` params across testkit, emitter `CaseClassRuntimeBacking`, AsmClassFacts) | ~38 | new `Descriptor` | none notable | same pattern as V3 | none | defer; only worthwhile after V3 lands (shares the converter helpers) |
| 6 | V8 | `kettleVersion`/`scalaVersion` strings in `DerivedJarCache` | 12 params | `KettleVersion`/`ScalaVersion` | none | kettle-consumer-support is published; mangled | cache key string built from them, one place | optional, low payoff; skip unless the version milestone wants them |
| 7 | V9 | `fileIndex`/`unitIndex` (mapper `ModuleMapping`) | 2 fields | value classes over Int | boxed if put in collections; check `Map<Int, ...>` use first | internal types | none | optional; not measured further |
| closed | V5, V6 | the 14 queued model name fields and the RuntimeBackingSpec forwarder cluster | n/a | already `NonEmptyString` | | | | confirmed closed: no `String` name field remains in `kettle-model` (census 0 `string_name_*` hits) and `RuntimeBackingSpec.kt` has no `String` fields |
| rejected | | emitter Bridge String params (30), ASM `Int` slots (`varIndex`, `index`, `constantPoolEntryIndex`) | 30 + 20 | none | | | | not candidates: they are fixed by `org.objectweb.asm` signatures |

## 4. Pilot choice

**Pilot: V4 `MetadataDiagnostic.subject` to `NonEmptyString`.** Reasons it still holds on current main: exactly one constructor call site in main (`MetadataDiagnostics.skip`), 19 call sites that pass strings, zero main reads, no boxing, no reflection, and the change is mechanical.

Facts the pilot plan must handle that the stale context did not state:

1. Subject values are heterogeneous, not a single domain: internal names (`kmClass.name`), member names (`property.name`, `fn.name`), the literal `"<module>"`, and `"type-parameter id $id"`. A `NonEmptyString` accepts all of them, but this is "a non-blank label", not a JVM-name type; do not make V4 the template for V3.
2. Conversion at each of the 19 `skip` call sites can throw on a blank (`NES` is `require(isNotBlank())`). Current inputs are never blank; the pilot's first test should pin that a blank subject is a programming error, or use a total `toNonEmptyOrNull() ?: ...` only if a real blank source is found.
3. Test churn is larger than main churn: 47 `.subject` reads compare with `==`/`shouldBe` against `String` literals, which will not compile against a value class (`it.subject == "<module>"`); `"X" in it.subject` and `startsWith` still compile (CharSequence). Plan on `.toString()` or `NES(...)` at about 25 compare sites and on the 9 test constructions.
4. Public API change (allowed pre-1.0, list in the plan for P1): `MetadataDiagnostic.<init>(String, String, KSourceLocation)` becomes a synthetic constructor, `getSubject()` becomes `getSubject-<hash>()`; `MetadataDiagnostics.skip` parameter changes to the mangled form.
5. The 19 call sites live in `MetadataClassExtractor`, `MetadataModuleExtractor`, `MetadataMemberExtractor` and `MetadataTypeMapperImpl`; the running 188 split of mapper and extractor files (branch `refactor/split-mapper-and-extractor-files`) likely moves them. Start the pilot after that split merges to avoid redoing call-site edits (the split's exact file list was not inspected).

## 5. Public-API exposure (`javap -public`, jars built from 0140aee30)

| candidate | published module | current public signature | after |
|---|---|---|---|
| V4 | kettle-metadata-frontend | `MetadataDiagnostic(java.lang.String, java.lang.String, KSourceLocation)`; `getSubject()`; `MetadataDiagnostics.skip(KSourceLocation, String, String)` | constructor and `skip` take the mangled form; `getSubject-<hash>()` |
| V2b | kettle-metadata-frontend | `KotlinClassFile(String, ClassNode, KotlinClassMetadata)`, `getInternalName()` | mangled getter and constructor |
| V2a | kettle-testkit | `ClassFileFacts.referencesFrom(Path, String)`, `readAll(Path): Map<String, ClassFacts>`, `ClassFacts`/`MemberRef`/`DeclaredMember` components | mangled components; `readAll` key type changes (boxed `Map` key) |
| V3 | kettle-model, kettle-tasty-emitter | model: `getJvmOwnerInternalName--Z83QFw()` x4, `getJvmFacadeInternalName--Z83QFw()` x2 (already mangled for `NonEmptyString?`; hash changes); emitter: 57 public members mention `InternalName` | hash changes; spec class constructors change type |

Already-mangled baseline: the util jar's public `NonEmptyString`/`ZipFile` API and the emitter's 902 mangled public members show that published signatures are already hash-suffixed; the new changes follow the same pattern.

## 6. Impact on later plans

- 202-02 (pilot): stays V4, with the five facts in section 4 added to its action; start after the extractor split merges.
- 203 (batch): V2's scope shrinks to testkit facts plus AsmClassFacts (about 49 sites); V3 needs its own plan and a boxing spike; it must wait for the model and emitter splits to merge.
- Ranking validity: all rows cite declarations by name; if 188 moves `RuntimeBackingSpec` subclasses or `ModuleFacadeRuntimeBacking` to new files, only the file column changes.
