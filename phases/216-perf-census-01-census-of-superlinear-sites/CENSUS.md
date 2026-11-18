# Performance Census (static part)

Source: origin/main at `04b01d17c` (2026-11-18), read from a detached tree; no repository file modified. Nothing below is measured yet.
Tool: `.planning/tools/perf_census.py <repo>` nominated 291 raw candidates (string-in-loop 150, io 45, collection-in-loop 35, parallelism 32, linear-scan-in-loop 25, sort-in-loop 4; of these ~9 are in `buildSrc`, which is build logic and out of scope). The regexes over-nominate (every `a + b` inside a lambda, every mutable field), so the rows below are the hand-triaged result, not the raw list.

Classes are preliminary: `superlinear-suspect` (S), `wasteful-suspect` (W), `harmless-with-bound` (H). Measurement methods: `n/2n` = cost at n and 2n, `alloc` = allocated bytes via `ThreadMXBean`, `calls` = call count, `heap` = heap peak, `e2e` = whole-pipeline run on CI.

## Recursion counts reconciled

`DeepRecursiveFunction`: 80 textual mentions over 14 files (grep, includes imports, KDoc, typealiases). Real code uses (comments, strings and imports stripped): 49 over 14 files. `callRecursive`: 77 textual over 14 files, 65 real call sites. The roadmap figure "about 190 uses over 13 files" is not reproduced by any count; the files number is 14 (13 plus `kettle-util/DeepRecursive.kt`, the helper itself). Per file (DRF uses / call sites): IrModuleExtractor 4/4, FunctionMappingProperty 0/2, NestedClassRouting 1/1, Scala3TypeMapping 3/5, MetadataClassExtractor 3/1, MetadataTypeMapperImpl 7/9, KotlinDecls 2/1, JvmErasure 2/10, Scala3Tree 4/3, RuntimeBackingSpecBuildersNested 2/3, NameTableWriter 1/1, Scala3TreePickler 3/4, Scala3TypePickler 14/13, DeepRecursive (util) 3/8.

## Area 1: recursive sites

Input dimensions: nesting depth of owners (object/class nesting), type-argument depth, qualified-name segments. The depth cost `DeepRecursiveFunction` itself adds is a continuation per level (linear). The risk is per-level copying of a result.

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 1.1 | `Scala3TypePickler.kt`: `typeRefFunction` Nested/TypeParam/UpperBoundedWildcard branches, `andType` | type-argument depth, owner depth | S | returns `ByteArray`, each level does `buffer{..} + <child ByteArray>`, so a depth-d nesting copies O(d^2) bytes (ByteRope is not used on this path, only in `Picked`) | n/2n and alloc over `List<List<...>>` depth sweep and a wildcard chain (`? <: ? <: ...`) |
| 1.2 | `Scala3TypePickler.kt`: `ownerReference`, `qualifier`, `rootQualifier` (called by `typeRef`) | owner depth | H (format-bound) | `findCurrent` is a single tailrec loop emitting THIS/TYPEREF per level; names are Theta(depth^2) by format | n/2n to confirm no extra factor vs the fixed `ownerModuleTypeRef` path |
| 1.3 | `Scala3TypePickler.kt`: `selfReference`, `classSymbolRef`, `classTypeParamSymbolRef` (`refTag + addrPlaceholder() + qual`) | owner depth | W | `ByteArray +` of `qualifier(owner.selfRef())` per type-param reference; one copy per reference, depth-proportional | alloc per reference at owner depth n/2n |
| 1.4 | `PickledFragments.kt`: `concatPicked`, `lengthFramedPicked`; `Scala3TreePickler`/`Scala3MemberPickler`/`Scala3TypePickler` `picked.copy(labels = picked.labels + ...)` (about 8 sites) | label count x nesting depth | S | `labels` is a `Map` copied at every concat and every `+`; ByteRope fixed bytes but labels and patches lists are still re-copied per level | n/2n over nested generic methods with k type params at depth d |
| 1.5 | `NameTableWriter.kt`: `qualifiedFunction` | dotted-name segments | H | `substringBeforeLast` per segment gives O(L^2) chars per name, L = name length; one interned entry per prefix | calls and alloc at 20000-deep name chain (existing deep-name test shape) |
| 1.6 | `RuntimeBackingSpecBuildersNested.kt`: `standaloneNestedModuleSpecsForFunction`, `nestedSpecsForFunction` (`[ownSpec] + callRecursive(...)`, `ownSpecs + ...orEmpty()`, `JvmDescriptors.internalNameOf(nestedRef)` per level) | object/class nesting depth, member count | S | result lists are rebuilt with `+` at each level (list copy of everything below) and the internal name of each level re-walks the whole owner chain | n/2n at depth 500..4000 (reference sweep) and a wide (many sibling nested objects) case |
| 1.7 | `Scala3Tree.kt`: `dottedNameFunction`, `toStringFunction` | owner depth, type-argument depth | S | Nested branch walks the owner chain per node and joins; `toString` of a type with arguments calls `dottedName` per node and `joinToString` per level, so nested arguments re-copy strings | n/2n and alloc over depth of `Nested` owners and nested type arguments |
| 1.8 | `JvmErasure.kt`: `internalNameOfFunction`, `descriptorOfFunction` (called from 1.6 and from the mapper per ref) | owner depth, number of calls | S | walks the owner chain once per call (O(d)); called per nested level in 1.6, so O(d^2) total on top of the format bound; no memoization | calls count per pipeline run, n/2n over owner depth |
| 1.9 | `MetadataTypeMapperImpl.kt`: `toKotlinFunction`, `typeArgumentsFunction`, `classifierRefFunction`, `abbreviationOfFunction`, `valueClassUnderlyingOfFunction` | type-argument depth, abbreviation chain | W | abbreviation and value-class underlying are re-resolved per use (no memo except the `ClasspathIndex.resolve` cache); `classifierRef` re-checks sealed ownership per ref | calls per class on arrow-core; n/2n over type-argument depth |
| 1.10 | `MetadataClassExtractor.kt`: `extractClassFunction` | nested class depth, member count | H | one pass per class; `declaredFunctions + extractedProperties.flatMap` (line ~330) is one concat per class, not per level | n/2n over nested depth and 2000-member class |
| 1.11 | `IrModuleExtractor.kt`: `extractClassFunction`, `toKotlin`; `receiverName` | nested depth, type-argument depth, parameter count | H | one `extractClass` per class; `receiverName` `generateSequence { it + "_" }.first { it !in takenNames }` is O(taken^2) but taken = context parameters | n/2n over nested depth only (no probe for receiverName; bound = parameter count) |
| 1.12 | `Scala3TypeMapping.kt`: `toScala3`, `unrepresentableInfoOf`; `NestedClassRouting.kt` `renamed`; `FunctionMappingProperty.kt` two functions; `KotlinDecls.kt` `toStringFunction` | type-argument depth | H | one visit per node, rebuilding the immutable tree; same string re-copy pattern as 1.7 only in `toStringFunction` | n/2n over type-argument depth, once for the mapper as a whole |
| 1.13 | `Scala3TreePickler.kt`: `pickleClass` (`typedef.copy(labels = ...)`), `annotation`, `constructorApply` (`+ typeTree + typeTree`), nested `listOf(pickleClass(cls)) + nested...firstOrNull` (line ~466) | class nesting depth | S | each nested class level concatenates picked results and does a linear `nestedObjects.firstOrNull` for its companion | n/2n over nested class depth and over sibling count (companion lookup is O(siblings) per class, O(s^2) total) |

## Area 2: collection and string loops

Dimension: member count per class or module, parameter count, overload count.

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 2.1 | `ModuleMapping.kt`: `migrateMethods` (`hostFacade.copy(methods = hostFacade.methods + moving)`, `updateFacade` copy per origin) | facade count x method count | S | immutable list rebuilt for every migrating origin; the enclosing loop runs per migrating name, so O(names x methods) | n/2n over number of facades with colliding names, and methods per facade |
| 2.2 | `ModuleMapping.kt`: `relocateCompanionNamedFactories` (`methods + moved`) | companion-named factories | H | one concat per relocated object | none beyond 2.1 sweep |
| 2.3 | `OverloadCollisionResolution.kt`: `defaultOverloadDroppedIndexSets` | defaulted non-trailing params d | H | enumerates 2^d - 1 subsets times suffixes, then sorts; guard `MAX_DEFAULT_SUBSET_CANDIDATES` caps it | confirm the cap value and that the guard short-circuits before allocation (calls at d = 10, 20) |
| 2.4 | `CaseClassSynthesis.kt`: `copyOverloads` | constructor params n | H | n trailing + n single drops, each `Scala3DefDef` built with `jvmOverloadKey` into a set; O(n^2) over key size, n bounded by 255 JVM params | n/2n over n = 50..250 |
| 2.5 | `ClassDefMapping.kt`/`FunctionMappingOverloads.kt`: `subList(0, keepCount).toList()` per overload | params x overloads | H | one copy per generated overload; sorted per overload (`dropped.sorted()`), small | covered by 2.4 sweep |
| 2.6 | `NestedClassRouting.kt`: `emittableNestedDecls` (`nestedDecls - refusedInner.map{...}.toSet()`), `hostCompanionNestedDecls` string prefix per nested | nested decl count | H | `List - Set` is linear; prefix string built per nested decl, linear | none |
| 2.7 | `RuntimeBackingSpecCodec.kt`: `render` (string `+` chain of suffixes, `sorted()` of bridged indices per render) | members per spec, specs per class | H | one render per spec, linear in member count; bounded by spec size | n/2n over members in a spec |
| 2.8 | `RuntimeBackingSpecBuildersForwarders.kt` / `...Facade.kt`: `directBridgeParamIndices.map { it + leading }` | params | H | per-forwarder, bounded by param count | none |
| 2.9 | `IrModuleExtractor.kt` lines 323/338/429: `.toList()` of sequences, `+` of lists | members per class | H | one materialization per class | none |
| 2.10 | `MetadataClassExtractor.kt` 216/228: `candidates.firstOrNull`, `constructors.firstOrNull` per class | constructors, candidates per class | H | linear in constructor count per class, called once per class | none |
| 2.11 | `MetadataModuleExtractor.kt`: `group.classes.toList()` etc. | module size | H | one copy per group | none |
| 2.12 | `testkit/DerivedSurfaceScalac.kt` `acc + compileLines(...)` | test harness only | H | test-support, out of the production pipeline | none |
| 2.13 | `buildSrc/KettleKtlint.kt` (9 nominations) | build logic | H | not part of the derived-jar pipeline | none |

Searched and clean: no `String +=` accumulator in a loop in production modules (the 146 string-in-loop nominations are `"..." + x` single concatenations, bounded per element; a sample of 20 was read and none builds a string across iterations).

## Area 3: lookups and data structures

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 3.1 | `Scala3TreePickler.kt` ~466 and `RuntimeBackingSpecBuildersNested.kt` ~138: `nestedObjects.firstOrNull { it.simpleName == cls.simpleName }` per nested class | sibling count s | S | linear companion lookup per class, O(s^2) for a type with s nested classes | n/2n over 1000/2000 nested classes in one object |
| 3.2 | `MetadataTypeMapperImpl.kt` / `MetadataClassExtractor.kt`: `ClasspathIndex.resolve` cache keyed by `NonEmptyString` | distinct classifiers | H | `ConcurrentHashMap` memo, O(1) per lookup; hashing cost is name length | hit rate and calls on arrow-core |
| 3.3 | `ClasspathIndex.kt`: `internalNames(root)` (`entries.filterValues { it.root == root }.keys.sorted()`) | classpath entries x roots | S | scans the whole entry map per root, so O(roots x total) plus sort; called per root | n/2n over a classpath of many jars (call count per run) |
| 3.4 | `ClasspathIndex.of` / `tocOf`: `duplicates += internalName` | classpath entries | H | one pass, first root wins | none |
| 3.5 | `NameTableWriter.kt`: `interned` map keyed by sealed `Key` (Signed holds `List<NonEmptyString>`) | name count | H | O(1) amortized; hashing a Signed key is O(params) | alloc of name table over 20000 names |
| 3.6 | `Scala3TypePickler.kt`/`Scala3MemberPickler.kt`: `methodTypeParamLabels.getValue(param.name)` | type params | H | map lookups, O(1) | none |
| 3.7 | `ModuleMapping.kt`: `objectDefAt(ref)`, `updateFacade` | facade count | H | both index by `(fileIndex, unitIndex)`, O(1); `updateFacade` copies the unit and the facade (shallow) per call | none beyond the 2.1 sweep |
| 3.8 | `defaultOverloadDroppedIndexSets` sort with `sumOf { 1 shl it }` per comparison | subsets | H | comparator recomputes `sumOf` per comparison; bounded by the candidate cap | none |

## Area 4: I/O and metadata reads

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 4.1 | `ClasspathIndex.kt`: `readBytes(location)` | classes read x jar entries | S | opens a new `java.util.zip.ZipFile` (reads the central directory, O(entries)) for EVERY class read and never closes it; for a stdlib-sized jar that is O(classes x entries) plus leaked handles until GC. `bytesOf` is also the `classpathClassBytes` callback of the attribution pass | calls and alloc per read; n/2n over a jar with 1000/2000/4000 entries reading 100 classes; open-file count on a many-class run |
| 4.2 | `RuntimeBackingPass.kt`: `apply*` read `Files.readAllBytes(rootClassFile)` and rewrite per spec | specs per class | W | a class backed by k specs is read, ASM-parsed, rewritten and written k times | count of reads per class on arrow-core; n/2n over specs per class |
| 4.3 | `TastyAttributionPass.kt`: for every `.tasty` reads the class twice (`hasTastyAttribute(readAllBytes)` then `readAllBytes` again to patch) | tasty units | W | two reads where one suffices on the patch path | calls count |
| 4.4 | `DerivedJarAssembler.kt`: `Files.walk(work)` three times (sidecar guard, `RuntimeBackingPass` sidecar walk, `TastyAttributionPass`, `writeJarDeterministically`, MRJAR walk) | files in jar | W | up to five directory walks of the exploded jar, each O(files) | calls count per run; share of wall time via e2e |
| 4.5 | `DerivedJarAssembler.explodeIntoWorkDir`: `Files.createDirectories(target.parent)` per entry; `entries.any { isSignatureFile }` | jar entries | H | O(entries), directory creation is idempotent | none |
| 4.6 | `KotlinJarClassifier.carriesKotlinMetadata`: reads entries until a metadata hit | entries | H | stops at first hit for Kotlin jars; reads every class of a non-Kotlin jar (full scan) for `scala3-library`, java jars | time on a non-Kotlin jar of stdlib size |
| 4.7 | `ClasspathIndex.bootstrapBytesOf`: platform classloader resource read per `java/`, `javax/` name | distinct JDK names | H | covered by the memo in `resolve` | none |
| 4.8 | `DerivedJarCache`: key `(sha256(jar), kettleVersion, scalaVersion)`, `contentHash` streams the whole jar | jar size | H / correctness note | one pass per lookup; the key does not include the classpath, although the derivation reads supertypes from it (staleness, not cost); a hit returns a file, so hit rate is 100% for an unchanged jar | hit/miss counts across two sbt/Mill runs; sbt/Mill/Gradle hash cost on stdlib-sized jar |
| 4.9 | `MultiReleaseJarSupport.patchVersionedCopies`: `readAllBytes` of every versioned class and its base tasty | versioned entries | H | once per versioned class; reads base tasty per class (re-read of the same tasty across versions) | n/2n over versions |

## Area 5: memory

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 5.1 | `DerivedJarAssembler.assembleFromModule`: `module`, `extracted`, `mapped` (all `MappedUnit`/`Scala3SourceUnit`) held until the method returns, while emission writes per-unit output | classes in module | W | whole model plus all units alive across emit, backing and attribution; the metadata `KmClass` objects are held in `ResolvedClassifier` caches for the whole `ClasspathIndex` lifetime | heap peak on kotlin-stdlib and on arrow-core (`-Xmx` sweep: smallest passing heap at n and 2n modules) |
| 5.2 | `ClasspathIndex.cache`: `ConcurrentHashMap` of `Optional<ResolvedClassifier>` retaining `KotlinClassFile` (the parsed ASM node and bytes) | resolved classifiers | S | every resolved classifier keeps its parsed `ClassNode` forever; grows with classes resolved, not only classes extracted | heap histogram after extraction on stdlib |
| 5.3 | `NameTableWriter.entries`/`interned` | names per unit | H | per unit only (a new writer per `emit`), freed after the unit | alloc per unit on 20000-deep chain |
| 5.4 | `Picked.patches`/`labels`/`ByteRope` | depth | H | ByteRope shares leaves; labels/patches are small unless 1.4 is real | covered by 1.4 |
| 5.5 | `RuntimeBackingPass` holds `rootBytes` plus ASM tree per spec | class size | H | transient per spec | covered by 4.2 |

## Area 6: parallelism

Searched: `launch`, `async`, `Dispatchers`, `parallel*`, `Executors`, `ForkJoinPool`, `synchronized` over all production `src/main`. There is none; the only concurrency primitive is `ConcurrentHashMap` in `ClasspathIndex`. The 32 "parallelism" nominations from the tool are mutable collections (a heuristic for shared state), all read as local or per-instance.

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 6.1 | `DerivedJarAssembler.assembleFromModule`: sequential `for ((unit, ...) in mapped.units)` with a fresh `Scala3TastyEmitter()` and `NameTableWriter` per unit | units per jar | W | units are independent in shape (own writer, own output paths) so per-unit emission is a candidate; idle cores on a stdlib-sized jar | e2e wall time per phase of the run (extract / map / emit / backing / attribution) to bound the gain before any change |
| 6.2 | Shared state if parallelized: top-level `DeepRecursiveFunction` vals (stateless), `JvmErasure`/`JvmDescriptors` objects, `RuntimeBackingSpec.allFor`, `ClasspathIndex.cache` (concurrent) | n/a | H | no mutable global found in the pickler path; `AnonymousClassCloner.singletons/factsByName` and `ModuleFacadeRuntimeBacking.hostShapes` are per-call locals or per-instance, to be confirmed | read-only audit already done for the emit path; confirm `AnonymousClassCloner` and ASM visitors per-instance |
| 6.3 | `RuntimeBackingPass`: sidecars processed sequentially, but two specs for the same class rewrite the same `.class` | classes | W | would need grouping by class before any parallelism; ties to 4.2 | none yet |
| 6.4 | `MetadataModuleExtractor`: extraction sequential over classes with a shared `MetadataDiagnostics.items` list | classes | W | candidate, needs a thread-safe sink | e2e phase share |

## Area 7: tool overhead

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 7.1 | `KettleDerivedJarTransform.transform`: `execOperations.javaexec` of `ConsumerMain` per Kotlin jar | Kotlin jars on the classpath | W | one cold JVM per derived dependency (JIT cold, class load of kettle tool classpath each time); the classifier and runtime-jar guards run before it | cold vs warm Gradle run of the existing consumer integration fixtures on CI: time per transform, number of javaexec |
| 7.2 | `KettleDerivedJarTransform`: `dependencyArtifacts.files.plus(resolutionClasspath.files).distinct()` passed as args | classpath size | H | one list per jar, linear; but each jar passes the full resolution classpath to `ClasspathIndex.of`, which TOC-scans every classpath jar (`tocOf`) for every derived jar | calls of `tocOf` per run on a 30-jar classpath, e2e |
| 7.3 | `KettleGradlePlugin`: per-compilation JavaExec `kettleAttachTasty` with `upToDateWhen { false }` | compilations | W | forces a JVM launch every build even when nothing changed (documented as cheap, not measured) | warm Gradle no-op build, time of the task |
| 7.4 | sbt `KettleClasspathOverride`/Mill `KettleClasspathOverride`: `sbt.Fork.java` per miss, `DerivedJarCache` lookup per jar, `contentHash` per jar per classpath evaluation | jars per classpath | W | content hash is recomputed on every classpath evaluation (full read of each jar); only the derivation is cached | cold and warm sbt/Mill run on CI, time in hashing |
| 7.5 | derivation start-up inside `ConsumerMain` | startup | W | metadata extraction plus kettle class loading is the fixed cost per process | cold run on a single small jar vs stdlib-sized jar to split fixed and per-class cost |
| 7.6 | Mill: `kettle-mill-plugin` has no `src/main`, sources in `src/` | n/a | n/a | note only | none |

## Area 8: emitted-code runtime cost

Searched: `kettle-runtime/src/main/scala` (4 files: `conversions.scala`, `FutureContinuation.scala`, `CoroutineSuspended.scala`, `extractors.scala`, `suspend.scala`) and the forwarder shapes built by the runtime-backing passes.

| id | site | dimension | class | why | measurement |
|---|---|---|---|---|---|
| 8.1 | `conversions.scala`: `kotlinUnitToScala`, `scalaUnitToKotlin` (match on `(unit: Any)`, `unit == ()`) | call count | W | `Any` boxing and a pattern match per conversion; `==` on `Unit | T` boxes | allocation per call over a fixed loop (JMH-free: `ThreadMXBean` over 10^7 calls) |
| 8.2 | `FutureContinuation.scala`, `suspend.scala`: suspend bridge per call | suspend calls | S/W | continuation object and `Future` per call; double resume guard | alloc per suspend call over a fixed loop; compare with the Kotlin original `suspend` call |
| 8.3 | Derived forwarders from `RuntimeBackingPass` (default forwarders, box/unbox bridges, `ModuleFacade` `MODULE$` access, operator aliases) | call count | W | each forwarder adds one frame and possibly boxing of value classes or defaults bitmask; `javap -c` per shape | `javap` inspection per shape plus alloc per call in a fixed loop vs calling the Kotlin member directly |
| 8.4 | `CaseClassRuntimeBacking`: generated `copy`/`productElement` overload fan-out (2.4) | params | H | extra overloads cost class size, not call time | class size delta n/2n over params |

## Unverified

- 1.9, 1.10, 1.11, 1.12 are classified from names and a head read; the bodies were not read line by line.
- 8.2 and 8.3 are read at the `javap`-shape level only through the builder code, no emitted bytecode was inspected.
- 6.2 `AnonymousClassCloner` and ASM visitor state not audited.
- The "S" in 1.1, 1.3, 1.4, 1.6, 1.7, 1.8, 1.13, 3.1, 3.3, 4.1 and 5.2 is a read of the code, not a number.

## Ranking inputs for the next step

Highest expected gain first by reading (to be re-ordered by measurement): 4.1 (per-class zip reopen, real inputs are jars with thousands of entries), 3.1/1.13 (companion lookup, quadratic in siblings), 3.3 (per-root filter of the whole entry map), 1.6/1.8 (owner-chain re-walk per nested level), 1.1/1.7 (ByteArray and string re-copy by type-argument depth), 1.4 (labels map copy), 4.2/4.4 (repeated class reads and tree walks), 7.1/7.3 (process-per-jar and always-run attribution task), 5.2 (retained parsed classifiers).
