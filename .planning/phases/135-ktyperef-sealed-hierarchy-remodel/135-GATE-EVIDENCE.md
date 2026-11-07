# Phase 135 Gate Evidence

## SHAs

```
PHASE_BASE: 025f811ea47da900fb9b08034cf1ea7ecfc6655a
```

```
GATE_BASE: 2bac46b2d508b98d5ae1892d4627732f357b70cd
```

## Foreign-dirty census

Fresh preflight (`git status --short -- kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt
kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt`) printed nothing — all 6 paths this
plan reads from/writes to are clean. Proceeding without a blocker.

```
$ git status --short | wc -l
40
```

Full foreign-dirty listing (none of these are touched, staged, or committed by this plan):

```
 M .planning/milestones/v1.0-phases/04-data-classes-enums/04-10-SUMMARY.md
 M .planning/milestones/v1.5-phases/40-generic-array-vararg-support/40-05-PLAN.md
 M kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt
 M kettle-consumer-support/build.gradle.kts
 M kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt
 M kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt
 M kettle-consumer/src/test/kotlin/dev/kettle/consumer/ConsumerMainTest.kt
 M kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt
 M kettle-consumer/src/test/kotlin/dev/kettle/consumer/DeterministicAssemblyTest.kt
 M kettle-consumer/src/test/kotlin/dev/kettle/consumer/SealedRefusalTest.kt
 M kettle-consumer/src/test/kotlin/dev/kettle/consumer/SignedJarHygieneTest.kt
 M kettle-gradle-plugin/build.gradle.kts
 M kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ArrowTransformAcceptanceTest.kt
 M kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginArrowValidationTest.kt
 M kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginArrowValidationTest.kt
 M kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtZincRecompileSetProbeTest.kt
 M kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt
 M kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt
 M kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt
 M kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt
 M kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
 M kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt
 M kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/PermittedSubclassesExtractionTest.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionMain.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/ArrowGlueFixtureHygieneTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/ExtContextFixtureHygieneTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/NestedClassifierFixtureHygieneTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/ReachFixtureHygieneTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/A1Evidence.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AtomicfuRealLibraryConsumerProofTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CorruptedClassfileFixtureTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssemblyTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/PermittedSubclassesRealLibraryTest.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/QueryFacadeEvidence.kt
 M kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt
AM kettle-util/src/main/kotlin/dev/kettle/util/IO.kt
?? .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-SNAPSHOT-counts.txt
```

Every one of these belongs to a different, concurrently-running session (idiomatic-cleanup / `assertThrows`
migration / IO.kt rename work, plus an unrelated Phase 137 session's own untracked evidence snapshot). None
overlaps this plan's `files_modified`. Not staged, stashed, reverted, or inspected as if ours.

## Census

### a. `KTypeRef(` construction-site count

```
$ grep -rho "KTypeRef(" --include='*.kt' kettle-*/src | wc -l
317
```

```
$ grep -rl "KTypeRef(" --include='*.kt' kettle-*/src | sed 's|/src/.*||' | sort | uniq -c
   3 kettle-compiler-plugin
  32 kettle-mapper
   6 kettle-metadata-frontend
   3 kettle-model
   3 kettle-tasty-emitter
```

Matches the planning-time snapshot `[317]` exactly.

### b. Per-field single-field `.copy()` table (receiver confirmed KTypeRef on every hit)

```
$ for f in isNullable valueClassHasExtraSupertype overridesPrimitiveGenericSupertypeMember abbreviation simpleName typeArguments; do
    grep -rnE "\.copy\([^)]*\b$f =" --include='*.kt' kettle-*/src
  done
```

| Field | Sites | Files |
|---|---|---|
| `isNullable` | 6 (test only) | `Scala3TypeMappingTest.kt:499`, `ValueClassMappingTest.kt:159,160,455`, `FBoundedMethodTypeParamNarrowingTest.kt:154`, `JvmStaticObjectMemberMappingTest.kt:117` |
| `valueClassHasExtraSupertype` | 5 (test only) | `Scala3TypeMappingTest.kt:597`, `ValueClassMappingTest.kt:209,238,473`, `ValueClassMemberBridgeRuntimeBackingTest.kt:54` |
| `overridesPrimitiveGenericSupertypeMember` | 4 (all MAIN) | `IrModuleExtractor.kt:408`, `MetadataClassExtractor.kt:320`, `MetadataMemberExtractor.kt:101,181` |
| `abbreviation` | 1 (MAIN) | `MetadataTypeMapperImpl.kt:255` |
| `simpleName` | 1 (MAIN) — bare `copy(` with implicit receiver, not caught by the leading-dot grep above; found via `grep -rnE "\bcopy\([^)]*\bsimpleName ="` | `NestedClassRouting.kt:89` |
| `typeArguments` | 2 (MAIN) | `NestedClassRouting.kt:90,102` |

Total 19 sites, 8 main (4 `overridesPrimitiveGenericSupertypeMember` + 1 `abbreviation` + 1 `simpleName` + 2
`typeArguments`). Matches the planning-time snapshot's count and classification exactly (only line numbers
drifted by 1-4 lines, expected churn on a live shared worktree).

### c. `.copy(` setting `packageName =` or `isTypeParameterRef =` on a KTypeRef receiver

```
$ grep -rnE "copy\([^)]*(packageName|isTypeParameterRef)\s*=" --include='*.kt' kettle-*/src
kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt:69:                objectDef("Foo").copy(packageName = NES("other.pkg")),

$ grep -rn -A4 "\.copy($" --include='*.kt' kettle-*/src | grep -E "(packageName|isTypeParameterRef) ="
(4 coincidental hits in kettle-compiler-plugin differential-test helpers, none following an actual multi-line
.copy( call — false positives from the -A4 window landing on unrelated `if (f.packageName == NES(packageName)...)`
guard lines)
```

**0 KTypeRef `.copy(packageName=`/`.copy(isTypeParameterRef=` sites.** The one real hit
(`Scala3TreeTest.kt:69`) is on `objectDef(...)` (a `Scala3ObjectDef`/`KObject`-ish test builder), not `KTypeRef`
— confirmed by reading the call. Matches planning exactly: no required migration for Plan 03 here.

### d. Destructuring / reflection on KTypeRef

```
$ grep -rnE "val \([a-zA-Z_]+, ?[a-zA-Z_]+\) = .*KTypeRef" --include='*.kt' kettle-*/src   # none
$ grep -rnE "val \[[a-zA-Z_]+, ?[a-zA-Z_]+\] = .*KTypeRef" --include='*.kt' kettle-*/src   # none
$ grep -rnE "\(val (packageName|isTypeParameterRef)\)" --include='*.kt' kettle-*/src       # none
$ grep -rn "val typeArguments" --include='*.kt' kettle-*/src | grep -v "^kettle-model"
kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:637:        val typeArguments = if (everyStarSubstituted) {
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:315:            for ((val typeArguments) in chain) {
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt:330:        val typeArguments = typeArgumentsOf(packageName, type, kmClass)
$ grep -rn "KTypeRef::class" --include='*.kt' kettle-*/src
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt:511:
    val fieldNames = KTypeRef::class.java.declaredFields.map { it.name }
```

No positional destructuring anywhere. One name-based `for ((val typeArguments) in chain)` at
`Scala3TypeMapping.kt:315` — `typeArguments` stays a constructor property on the recommended design, so
unaffected. One reflection site, `ValueClassIrProbeTest.kt:511` (planning snapshot: `:512`, 1-line drift) —
read in full: it only asserts `declaredFields` contains `"valueClassUnderlying"`, unaffected by the `Shape`
remodel. Matches planning exactly.

### e. Main-source `packageName` null-check sites

```
$ grep -rnE "packageName(\!\!|\s*\?:|\s*[=!]= null|\?\.)|(requireNotNull|checkNotNull)\([^)]*packageName" --include='*.kt' kettle-*/src/main
kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt:148:        get() = (if (packageName == null) "" else packageName.toString().replace('.', '/') + "/") +
kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt:419:        if (packageName == null) {
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt:296:                    packageName?.let { pkg ->
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:152:            require(packageName == null == (isTypeParamRef || owner != null)) {
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:166:                    val rootPackage = checkNotNull(packageName) {
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:724:        require(owner == null || packageName != null) {
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:916:        get() = if (packageName == null) "" else packageName.toString().replace('.', '/') + "/"
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:92:        require(isTypeParameterRef == (packageName == null)) {
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt:65:
    if (packageName == null) simpleName else packageName.replace('.', '/') + "/" + simpleName
kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt:5:
    if (packageName == null) simpleName else NES("$packageName.$simpleName")
```

10 hits (matches planning's bracketed count exactly). Receiver classification, each individually confirmed by
reading its surrounding declaration:

| Hit | Receiver |
|---|---|
| `SealedHierarchySynthesis.kt:148` (private `KTypeRef.jvmInternalName` extension) | **KTypeRef — the only one** |
| `ModuleMapping.kt:419` | `KFileDecl` |
| `MetadataTypeMapperImpl.kt:296` | local parameter |
| `Scala3Tree.kt:152,166,724,916` (4 hits) | `Scala3TypeRef`/`Scala3ClassDef` |
| `KotlinDecls.kt:92` | `KTypeRef`'s own `require()` (the invariant this phase removes) |
| `KettleClassFileWriter.kt:65` | `String` parameter |
| `QualifiedName.kt:5` | `String` parameter |

`SealedHierarchySynthesis.kt:148` is the only KTypeRef-receiver main-source null-check outside the type's own
`require()` — matches planning exactly. Under the recommended `Shape`-nested design (`packageName` stays a
computed property delegating to `shape`), this site needs zero edits.

Same grep over `kettle-*/src/test`:

```
$ grep -rnE "packageName(\!\!|\s*\?:|\s*[=!]= null|\?\.)|(requireNotNull|checkNotNull)\([^)]*packageName" --include='*.kt' kettle-*/src/test
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt:275:                { it.packageName?.toString() },
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt:114:        if (f.packageName == null) f.fileName.toString() else "${f.packageName}.${f.fileName}"
kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/PermittedSubclassesExtractionTest.kt:90:    private fun KTypeRef.internalName(): String = (packageName?.let { "${it.replace('.', '/')}/" } ?: "") +
kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/PermittedSubclassesRealLibraryTest.kt:26:        } else if (decl.packageName == null) {
```

4 hits this run (planning-time snapshot described 2 differently-worded hits — see "Planning-vs-fresh drift"
below). Receivers individually confirmed: `DifferentialEquivalenceTest.kt:275` is `KFileDecl` (built two lines
above in the same lambda); `KModuleNormalizer.kt:114` is `KFileDecl` (`f: KFileDecl`); `PermittedSubclasses-
ExtractionTest.kt:90` is a `KTypeRef.internalName()` extension — **the only KTypeRef-receiver test hit**, same
file planning flagged, foreign-dirty, untouched; `PermittedSubclassesRealLibraryTest.kt:26` is `decl:
KClassDecl`. Substantively unchanged conclusion: exactly one KTypeRef-receiver test-source null-check site,
in a foreign-dirty file this phase does not edit.

### f. `isTypeParameterRef` reads in main

```
$ grep -rn "isTypeParameterRef" --include='*.kt' kettle-*/src/main
kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:648:            isTypeParameterRef = false,
kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt:411:    if (valueClassInSignature && returnType.isTypeParameterRef) {
kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt:770:    (arg.isTypeParameterRef && arg.simpleName == paramName) || arg.referencesTypeParam(paramName)
kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt:776:    (arg.isTypeParameterRef && arg.simpleName != paramName) || arg.referencesOtherTypeParam(paramName)
kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt:89:            if (isTypeParameterRef && simpleName in renames) copy(simpleName = renames.getValue(simpleName)) else this
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:247:            ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() ->
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:375:            isTypeParameterRef -> Scala3TypeRef.typeParam(simpleName)
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt:357:            isTypeParameterRef = false,
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:36: * [packageName] is empty exactly when [isTypeParameterRef] is true ...
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:43:    val isTypeParameterRef: Boolean = false,
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:92:        require(isTypeParameterRef == (packageName == null)) {
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:94:                "packageName='$packageName', isTypeParameterRef=$isTypeParameterRef"
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:122:            KTypeRef(packageName = null, simpleName = name, isTypeParameterRef = true)
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:364:        require(!type.isTypeParameterRef) { "a sealed subclass must be a named type, got ${type.dottedName}" }
```

Same read set as planning (only line numbers drifted by 1-4 lines): `FunctionMapping.kt:411,770,776`,
`NestedClassRouting.kt:89`, `Scala3TypeMapping.kt:247,375`, `KotlinDecls.kt:364` (`KSealedSubclass` require),
plus the two construction sites with `isTypeParameterRef = false` (`IrModuleExtractor.kt:648`,
`MetadataTypeMapperImpl.kt:357`).

## Gate closure

### g. Module dependency graph (`project(":...")` / `kettleConsumerTool()` per `build.gradle.kts`)

```
$ for f in */build.gradle.kts; do echo "$(dirname $f): $(grep -oE 'project\(":[a-z-]+"\)|kettleConsumerTool\(\)' $f | sort -u | tr '\n' ' ')"; done
buildSrc:
kettle-compiler-plugin: project(":kettle-consumer") project(":kettle-metadata-frontend") project(":kettle-runtime") project(":kettle-testkit")
kettle-consumer-support: project(":kettle-util")
kettle-consumer: project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-tasty-emitter") project(":kettle-util")
kettle-coroutines-runtime: kettleConsumerTool() project(":kettle-runtime") project(":kettle-testkit")
kettle-gradle-plugin: project(":kettle-consumer-support") project(":kettle-model") project(":kettle-testkit") project(":kettle-util")
kettle-mapper: project(":kettle-model") project(":kettle-util")
kettle-metadata-frontend: project(":kettle-model") project(":kettle-util")
kettle-model: project(":kettle-util")
kettle-runtime: kettleConsumerTool()
kettle-tasty-emitter: project(":kettle-consumer") project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-model") project(":kettle-testkit") project(":kettle-util")
kettle-testkit: project(":kettle-consumer") project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-model") project(":kettle-runtime") project(":kettle-tasty-emitter") project(":kettle-util")
kettle-util:
```

Applying the closure rule (every module depending directly or transitively on `kettle-model`, counting
`kettleConsumerTool()` as a dependency on `kettle-consumer`, plus `kettle-model` itself): `kettle-mapper` and
`kettle-metadata-frontend` depend on `kettle-model` directly; `kettle-tasty-emitter`, `kettle-testkit`,
`kettle-gradle-plugin` depend on it directly too; `kettle-compiler-plugin` and `kettle-consumer` depend on it
transitively via `kettle-metadata-frontend`/`kettle-mapper`; `kettle-runtime` and `kettle-coroutines-runtime`
depend on it transitively via `kettleConsumerTool()` -> `kettle-consumer` -> `kettle-mapper`/
`kettle-metadata-frontend`. `kettle-consumer-support` and `kettle-util` depend on neither `kettle-model` nor
`kettle-consumer` — excluded.

```
GATE_MODULES: kettle-model kettle-mapper kettle-metadata-frontend kettle-tasty-emitter kettle-consumer kettle-runtime kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin
```

Identical 10-module set to the planning-time list (order preserved from the plan's own decisions block; the
re-derivation above confirms the same closure independently rather than re-trusting the planning note).

### h. Scala legs

```
$ grep -n "kettleScalaLtsVersion\|kettleScalaLatestVersion" gradle.properties
18:kettleScalaLtsVersion=3.9.0
19:kettleScalaLatestVersion=3.9.0
```

Equal (both `3.9.0`) — single-leg matrix, matching planning.

### i. Shared-cache check

```
$ grep -rln "DerivedJarCache\|defaultCacheRoot" --include='*.kt' kettle-model kettle-mapper kettle-metadata-frontend kettle-tasty-emitter kettle-consumer kettle-runtime kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin | grep -v /build/
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginCacheNoOpTest.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginCacheNoOpTest.kt
```

Hits in `kettle-gradle-plugin`, matching planning.

```
CACHE_SERIAL: yes
```

Base and head trees must clear `~/.kettle/consumer-cache` before each run and run one after the other, never
in parallel, for any before/after gate Plan 02/04 runs against `kettle-gradle-plugin`.

## Planning-vs-fresh drift

- Item a: identical (317 / per-module counts unchanged).
- Item b: identical set and classification; line numbers drifted by 1-4 lines (`IrModuleExtractor.kt` 412->408,
  `MetadataClassExtractor.kt` 321->320, `MetadataMemberExtractor.kt` 102->101/182->181,
  `MetadataTypeMapperImpl.kt` 256->255) — expected churn on a live shared worktree, no new/removed site.
- Item c: identical (0 KTypeRef hits).
- Item d: identical; the reflection site's line number drifted by 1 (`:512`->`:511`).
- Item e main-source: identical (10 hits, same single KTypeRef-receiver site `SealedHierarchySynthesis.kt`,
  line drifted 149->148).
- Item e test-source: **textually different from the planning bracket** (planning described 2 hits —
  `KotlinDeclsTest.kt:23`'s `assertNull(ref.packageName)` and `PermittedSubclassesExtractionTest.kt:89`; this
  run's literal plan-specified grep pattern matched 4 different lines instead, because `assertNull(ref.
  packageName)`'s call-argument form does not match the `== null`/`!= null`/`?:`/`?.`/`!!` regex used). Read
  each of the 4 fresh hits individually (table above): only `PermittedSubclassesExtractionTest.kt:90` (the
  file planning named, now at line 90 not 89) is a KTypeRef receiver; the other 3 are `KFileDecl`/`KClassDecl`
  receivers never named by planning. Substantive conclusion unchanged either way: exactly one KTypeRef-
  receiver test-source null-check, in a foreign-dirty file this phase never edits.
- Item f: identical set; line numbers drifted by 1-4 lines, same as item b.
- Item g/h/i: identical GATE_MODULES, Scala-leg equality, and CACHE_SERIAL conclusion.

## Pins

8 new `@Test` functions appended to `KTypeRefTest.kt`, all GREEN against the pre-remodel flat `KTypeRef`:

- `a flat named ref exposes its package and is not a type-parameter ref`
- `typeParameter builds a package-less type-parameter ref`
- `a flat type-parameter ref equals the typeParameter factory result`
- `a type-parameter ref with a package is rejected with the invariant message`
- `a named ref without a package is rejected with the invariant message`
- `copying a non-invariant field keeps a type-parameter ref package-less`
- `copying a non-invariant field keeps a named ref package`
- `a type-parameter ref can carry type arguments`

Verified in a detached worktree (`git worktree add --detach wt-135-01 HEAD`, own-path patch applied, worktree
removed after):

```
$ ./gradlew :kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest" --rerun --console=plain
BUILD SUCCESSFUL in 4s
```

JUnit XML, `kettle-model/build/test-results/test/` inside the worktree:

| Class | tests | failures | errors |
|---|---|---|---|
| `KTypeRefTest` | 18 (10 pre-existing + 8 new) | 0 | 0 |
| `KotlinDeclsTest` | 41 | 0 | 0 |

One retry was needed: a first launch raced a second, stray background invocation of the same command against
the same worktree (`kettle-util:compileKotlin FAILED` with "Unable to delete directory", a classic concurrent-
build-in-one-tree contention per `kettle-gradle-build-hygiene`). Confirmed both stray processes had exited,
reran clean, got the result above. No pin needed its expectation corrected against measured behavior.
- Foreign-dirty footprint: 40 entries this run (not the 37-files-plus-`IO.kt` count narrated in the dispatch
  prompt, and not planning's unrelated earlier snapshot) — composition also differs (no `.metals/`/`.openidea/`
  lines this run; a new untracked `.planning/phases/137-.../137-SNAPSHOT-counts.txt` from an unrelated
  concurrent Phase 137 session). Expected on an actively-shared worktree; none of the 40 overlaps this plan's
  own 6 read-first paths or its 2 `files_modified` paths.
