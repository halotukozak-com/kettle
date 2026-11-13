# Phase 135 Gate Evidence

## SHAs

```
PHASE_BASE: 025f811ea47da900fb9b08034cf1ea7ecfc6655a
```

```
GATE_BASE: 2bac46b2d508b98d5ae1892d4627732f357b70cd
```

```
PHASE_HEAD: 3095dee6cce50affc9849f5b066b7e86679b5119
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

## Baseline (GATE_BASE)

Captured by Plan 02, entirely inside a detached worktree (`$S/wt-135-base`, `git worktree add --detach ...
2bac46b2`), never touching the main tree's source. Preflight (same 4-path guard as this file's own census)
printed nothing before launch — no dirty `KotlinDecls.kt`/`IrModuleExtractor.kt`/`MetadataClassExtractor.kt`/
`MetadataTypeMapperImpl.kt`. `git -C $K show --stat --format=%s GATE_BASE` confirmed the `test(135-01)` pin
commit; `grep -c "require(isTypeParameterRef == (packageName == null))"` on the GATE_BASE blob of
`KotlinDecls.kt` = 1 (pre-remodel invariant present). `CACHE_SERIAL: yes`, so `~/.kettle/consumer-cache` was
`rm -rf`'d immediately before the worktree add.

- Launch: `2026-11-07T22:13:45Z` (worktree `HEAD` landed at `2bac46b2`). Finish: `2026-11-07T22:37:59Z` (last
  module's `BUILD` line) plus the two post-hoc warning runs (`:kettle-model` and `:kettle-mapper` `clean
  compileKotlin compileTestKotlin`, run after jar/case capture per the plan's own ordering, both
  `BUILD SUCCESSFUL`). Worktree removed after; `git worktree list` shows only the main tree.
- One background job, one `./gradlew :$m:test --rerun --continue --no-build-cache --console=plain` per
  module in `GATE_MODULES` order, each module's own invocation (no combined multi-module call). Every
  `base-<m>.log` has a `^BUILD` line and an mtime after the launch time; no rerun was needed for any module
  (no `EOFException`/`NoSuchFileException`/cut-off log).

### Per-module table

| Module | BUILD | tests | failures | errors | skipped | `.cases` lines |
|---|---|---|---|---|---|---|
| kettle-model | SUCCESSFUL in 1m 7s | 177 | 0 | 0 | 0 | 177 |
| kettle-mapper | SUCCESSFUL in 29s | 445 | 0 | 0 | 0 | 445 |
| kettle-metadata-frontend | SUCCESSFUL in 27s | 152 | 0 | 0 | 0 | 152 |
| kettle-tasty-emitter | FAILED in 2m 26s | 746 | 4 | 0 | 0 | 746 |
| kettle-consumer | FAILED in 24s | 45 | 3 | 0 | 0 | 45 |
| kettle-runtime | FAILED in 30s | 35 | 4 | 0 | 0 | 35 |
| kettle-testkit | FAILED in 6m 29s | 371 | 10 | 0 | 1 | 371 |
| kettle-compiler-plugin | FAILED in 11m 24s | 666 | 149 | 0 | 0 | 666 |
| kettle-coroutines-runtime | SUCCESSFUL in 26s | 15 | 0 | 0 | 0 | 15 |
| kettle-gradle-plugin | FAILED in 5s — **no XML, see below** | 0 | 0 | 0 | 0 | 0 |

`grep -c "KTypeRefTest#" base-kettle-model.cases` = 18 (10 pre-existing + 8 Plan-01 pins), all ` PASS` — the
exact pin set Plan 01 added, unmodified.

### kettle-gradle-plugin: no XML, failing task named

`:kettle-gradle-plugin:test` produced zero `build/test-results/test/*.xml` (confirmed by `find ... -name
'*.xml' | wc -l` = 0) because the build never reaches the test task: `:kettle-consumer-support:compileKotlin
FAILED` with `UNRESOLVED_IMPORT` on `KotlinJarClassifier.kt:3` (`import dev.kettle.util.ZipFile` —
`Unresolved reference 'util'`, plus ~20 cascading unresolved-reference errors in the same file).
`kettle-gradle-plugin` depends on `:kettle-consumer-support` (confirmed in this file's own item g), so its
whole build fails upstream. Root cause, read from history, not guessed: `kettle-consumer-support/
build.gradle.kts`'s `dependencies {}` block has never had a `project(":kettle-util")` entry (`git log -p
--follow` on that file shows no such line ever added), yet commit `ef113982` ("refactor: migrate ZipFile
call sites to the new wrapper and simplify to .names idiom", committed `2026-11-07 17:31:45 +0100`, 23
commits before GATE_BASE, confirmed an ancestor via `git merge-base --is-ancestor`) added the
`dev.kettle.util.ZipFile` import to `KotlinJarClassifier.kt` without adding the matching dependency. This is
baked into GATE_BASE's own committed history — not caused by this plan, this worktree, or any dirty-tree
state, and not new: `STATE.md`'s own Phase 141 closure note (closed earlier the same day) already names
"kettle-gradle-plugin's own :test task ... blocked ... by a pre-existing, unrelated environment/tooling gap
(missing kettle-util dependency on kettle-consumer-support, fixed only in the live main tree ...)". The live
main tree's foreign-dirty `kettle-consumer-support/build.gradle.kts` (listed in this file's own foreign-dirty
census) is exactly that uncommitted fix, made by a different, concurrently-running session — not something
this plan may stage, stash, or build on. Per the plan's own exception, this is recorded as the module's
baseline state (no `.cases` file; the failing task is named here) rather than treated as a captured count.

### Failing / skipped testcases (the pre-existing set Plan 04 must see unchanged)

**kettle-runtime (4 FAIL)** — all `DoubleResumeWithTest`, matching the plan's own "known pre-existing
failures" note exactly:
- `dev.kettle.runtime.DoubleResumeWithTest#a single resume logs nothing()`
- `dev.kettle.runtime.DoubleResumeWithTest#failure then success keeps the failure()`
- `dev.kettle.runtime.DoubleResumeWithTest#resuming and also returning a value keeps the resumed value()`
- `dev.kettle.runtime.DoubleResumeWithTest#success then failure from a background thread()`

**kettle-testkit (10 FAIL, 1 SKIP)** — the 1 SKIP (`ContextReuseCanaryTest`) matches the plan's own note; the
10 FAILs are a larger set than the plan's note named (see "Drift from the plan's own decisions" below):
`NativeScalaRuntimeShapeTest` (2), `ActualTypeAliasConsumerProofTest`, `AllLibrariesCollisionTest`,
`CollectionsLoggingHtmlKoinCollisionTest`, `CoroutinesDatetimeCollisionTest`,
`JsonReflectiveLibrariesCollisionTest`, `KotlinLoggingRealLibraryConsumerProofTest`,
`KotlinxSerializationJsonRealLibraryConsumerProofTest`, `MonomorphicActualTypeAliasConsumerProofTest` (1 each);
SKIP: `dev.kettle.testkit.spike.ContextReuseCanaryTest#wall clock - per-compile ContextBase versus shared
ContextBase(Path)`.

**kettle-tasty-emitter (4 FAIL)**: `GenericTypeAliasGroundTruthTest`, `IntersectionBoundGroundTruthTest`,
`MutableObjectRuntimeBackingTest` (2).

**kettle-consumer (3 FAIL)**: `DerivedJarAssemblerTest`, `DeterministicAssemblyTest`,
`SignedJarHygieneTest` (1 each).

**kettle-compiler-plugin (149 FAIL)** — by far the largest cluster; every failure read shares one root cause
(spot-checked `CompanionFactoryAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ContextParameterAcceptanceTest`
and others): the consumer-side Scala fixture generator emits an `org.opentest4j.AssertionFailedError:
consumer compilation against Kettle TASTY failed` with a `[E018] Syntax Error ... expression expected but
'val' found` — a Scala-3 optional-braces `def run: String = <newline, indented> val p = ...` body collapsed
onto one line with no newline before `val`, which is syntactically invalid without braces. This is a shared
test-fixture-generation defect, not a KTypeRef/sealed-hierarchy issue, and not introduced by Phase 135 (no
Phase-135 commit touches any fixture-generation code). The full 149-name list is in
`baseline/base-kettle-compiler-plugin.cases` (`grep ' FAIL$'`); not reproduced here for length.

Full per-module failing/skipped sets are preserved verbatim in each `baseline/base-<m>.cases` file
(`grep -E ' (FAIL|SKIP)$'`) — this section names the ones with few enough entries to quote directly, and
names the root cause and count for the ones that are not.

### Drift from the plan's own "known pre-existing failures" decision

The plan's `<decisions>` block names: "kettle-runtime 4 `DoubleResumeWithTest`, kettle-gradle-plugin 22
`DerivedJarCache.Companion`-cluster, kettle-testkit 1 SKIP." Measured today: `kettle-runtime` matches exactly
(4). `kettle-testkit`'s 1 SKIP matches exactly, but it also has 10 FAILs the note didn't mention.
`kettle-gradle-plugin` does NOT match — it has 0 tests executed (compile-blocked upstream), not a 22-failure
`DerivedJarCache.Companion` cluster. `kettle-tasty-emitter` (4), `kettle-consumer` (3) and
`kettle-compiler-plugin` (149) aren't mentioned in the note at all. This is not a defect in this plan's
measurement: `STATE.md`'s own same-day Phase 141 closure note independently confirms the `kettle-gradle-plugin`
compile-block finding verbatim, and Phase 141's gate reports the exact same `kettle-compiler-plugin` (666),
`kettle-tasty-emitter` (746), `kettle-mapper` (445), `kettle-testkit` (371), `kettle-metadata-frontend` (152)
test *counts* as "byte-identical" across its own base/head pair — corroborating that these are stable,
already-existing totals, not something this run introduced or measured wrong. The plan's decisions note was
simply written from an older (Phase 126-130) snapshot that predates several unrelated regressions landed
since. None of this blocks Plan 02's own job: the gate's pass criterion is Plan 04's `base-<m>.cases` vs
`head-<m>.cases` diff, not a match against this stale decision text, and that diff will see these exact same
pre-existing failures on both sides unless Plan 03's remodel (which never touches fixture-generation code,
`DoubleResumeWithTest`, or `kettle-consumer-support`) somehow changes them.

### Derived jars

- `kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar` → `baseline/base-std.names` (1584 entries),
  `baseline/base-std.crc` (1584 CRC32/name pairs).
- `kettle-coroutines-runtime/build/kettle-derived/kotlinx-coroutines-core-jvm-derived.jar` →
  `baseline/base-co.names` (1088 entries), `baseline/base-co.crc` (1088 CRC32/name pairs).

Both jars existed already from the module's own `test` run (no separate `deriveStdlibJar`-style task
invocation was needed).

### Warnings

`baseline/base-warnings.tsv` (captured after jar/case extraction, since `clean` wipes test results):

```
kettle-model	50
kettle-mapper	6
```

Both `./gradlew :M:clean :M:compileKotlin :M:compileTestKotlin --no-build-cache --console=plain` runs were
`BUILD SUCCESSFUL`.

### Overlap with Plan 03

Plan 03's 4 commits (`e0501261` 23:15:10, `f4ca64ab` 23:17:29, `70f945c6` 23:24:01, `8cb5a69f` 23:25:21,
all `2026-11-07 +0100`) landed on `master` entirely inside this baseline run's window (launch `22:13:45Z` =
`23:13:45+0100`, finish `22:37:59Z` = `23:37:59+0100`). `git worktree list`, sampled repeatedly while polling
this run, showed only this plan's own `wt-135-base` at the times checked (Plan 03's own `wt-135-verify`, if
used, had already been removed by the times sampled — consistent with Plan 03's last commit landing at
23:25:21, well before this run's own finish). Both plans ran their Gradle work in separate detached
worktrees with independent `build/`/`.gradle` state, so no build-directory contention occurred; a fresh
`git status --short -- kettle-model/.../KotlinDecls.kt kettle-compiler-plugin/.../IrModuleExtractor.kt
kettle-metadata-frontend/.../MetadataClassExtractor.kt kettle-metadata-frontend/.../MetadataTypeMapperImpl.kt`
after the worktree was removed printed nothing, confirming Plan 03 left no dirty hunks on the four guarded
producer files (it committed cleanly).

## Commit attribution (PHASE_BASE..PHASE_HEAD)

Ancestry confirmed: `git merge-base --is-ancestor PHASE_BASE GATE_BASE` and `... GATE_BASE PHASE_HEAD` both
true; a detached worktree checked out at `PHASE_HEAD` resolved to the identical SHA.

21 commits sit in `PHASE_BASE..PHASE_HEAD` (`git log --format='%h' PHASE_BASE..PHASE_HEAD | wc -l` = 21),
classified individually via `git show --stat` (never subtracted by filename set):

**Phase-135-owned (10):** `ec918c66`, `2bac46b2`, `c2aa481c`, `989750cb` (Plan 01); `e0501261`, `f4ca64ab`,
`70f945c6`, `8cb5a69f` (Plan 03); `4deecfcd`, `3095dee6` (Plan 02).

**Foreign, all docs-only, zero `*/src/*` footprint (11):** `87fcec5b` (137-01 freeze snapshot — 3 files
under `.planning/phases/137-.../`), `50ecfdbe` (137-01 classifier), `385b5913` (137-01 summary), `98bc750b`
(137-02 compiler-plugin triage), `33b45617` (137-02 remaining triage), `e788e3a4` (137-02 triage doc),
`22768246` (137-02 summary), `c52bfffd` (137-03 close — the only foreign commit touching a bookkeeping
file, `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`, never `*/src/*`), `56df6207` (137-03 summary),
`c945981a` (137 verify), `e7289e45` (a retroactive Phase 131 `VERIFICATION.md`) — the first 10 are all
Phase 137 (FIXTURE-01 triage, evidence, and closing bookkeeping), `e7289e45` is Phase 131's own doc.

That is 10 + 11 = 21 commits total, matching the range's full `git log` count exactly. Every one of the 11
foreign commits was individually confirmed via `git show --stat` to touch only paths under
`.planning/phases/137-.../`, `.planning/phases/131-.../`, or the 3 named bookkeeping files — never a
`*/src/*` path. The scope guard below independently confirms this: the entire 21-commit range changes
exactly 3 `*/src/*` files, all three of them Phase-135-owned.

## Scope guard

```
$ git diff --name-status PHASE_BASE PHASE_HEAD -- '*/src/*' '*.gradle.kts' buildSrc gradle.properties
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt
M	kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
M	kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt
```

Exactly the 3 declared files. Comment-hygiene grep on added lines (`[A-Z][A-Z0-9]+-[0-9]{2}|[Pp]hase
[0-9]+|[0-9]{3}-0[0-9]|no behavior change|extracted from`) = **0**.

## Head run

CACHE_SERIAL (`yes`) honored: `~/.kettle/consumer-cache` cleared immediately before launch; GATE_BASE's own
run (Plan 02) and this HEAD run never overlapped in time. One background job, one
`./gradlew :$m:test --rerun --continue --no-build-cache --console=plain` per module in `GATE_MODULES` order,
inside a fresh detached worktree (`git worktree add --detach ... PHASE_HEAD`, confirmed
`rev-parse HEAD` == PHASE_HEAD). Launch `2026-11-07T22:49:26Z`; finished (the `head.done` marker, plus the
post-hoc warnings runs) `2026-11-08T00:10Z`-ish, spanning the 5-hour session-reset gap disclosed by the
orchestrator (no other session landed on master in the gap: `git rev-parse HEAD` unchanged at
`3095dee6` before and after). Every module produced a fresh `^BUILD` line; no rerun was needed for any
module (no `EOFException`/`NoSuchFileException`/cut-off log on any of the 10 logs).

| Module | base BUILD | head BUILD | base tests/fail/err/skip | head tests/fail/err/skip | `.cases` diff |
|---|---|---|---|---|---|
| kettle-model | SUCCESSFUL 1m 7s | SUCCESSFUL 14s | 177/0/0/0 | 180/0/0/0 | **3 `>` lines, the 3 allowed Shape tests, all PASS** |
| kettle-mapper | SUCCESSFUL 29s | SUCCESSFUL 11s | 445/0/0/0 | 445/0/0/0 | empty |
| kettle-metadata-frontend (producer) | SUCCESSFUL 27s | SUCCESSFUL 13s | 152/0/0/0 | 152/0/0/0 | empty |
| kettle-tasty-emitter | FAILED 2m 26s | FAILED 2m 3s | 746/4/0/0 | 746/4/0/0 | empty |
| kettle-consumer | FAILED 24s | FAILED 19s | 45/3/0/0 | 45/3/0/0 | empty |
| kettle-runtime | FAILED 30s | FAILED 30s | 35/4/0/0 | 35/4/0/0 | empty |
| kettle-testkit | FAILED 6m 29s | FAILED 5m 21s | 371/10/0/1 | 371/10/0/1 | empty |
| kettle-compiler-plugin (producer) | FAILED 11m 24s | FAILED 11m 16s | 666/149/0/0 | 666/149/0/0 | empty |
| kettle-coroutines-runtime | SUCCESSFUL 26s | SUCCESSFUL 26s | 15/0/0/0 | 15/0/0/0 | empty |
| kettle-gradle-plugin | FAILED 5s, no XML | FAILED 3s, no XML | 0 (compile-blocked) | 0 (compile-blocked) | empty (both 0-line) |

Both real producers — `kettle-compiler-plugin` (IR path, `IrModuleExtractor`) and `kettle-metadata-frontend`
(`.kotlin_metadata` path, `MetadataClassExtractor`/`MetadataTypeMapperImpl`) — are called out explicitly:
identical base/head counts, identical BUILD verdict, empty `.cases` diff. `kettle-gradle-plugin` reproduces
the same pre-existing, already-disclosed upstream compile block (`:kettle-consumer-support:compileKotlin
FAILED`, `UNRESOLVED_IMPORT` on `dev.kettle.util.ZipFile`) on both trees — confirmed by name in the head
log's task list, same as the baseline section above; not a regression, not fixed, per the plan's own
exception path.

## Per-testcase verdict

**Allowed additions (kettle-model, all PASS):**
- `dev.kettle.model.intermediate.KTypeRefTest#a Named shape builds the same ref as the flat bridge()`
- `dev.kettle.model.intermediate.KTypeRefTest#the TypeParam shape builds the same ref as typeParameter()`
- `dev.kettle.model.intermediate.KTypeRefTest#the flat bridge picks the Named shape for a packaged ref()`

**Pre-existing failures/skips (byte-identical name set, both sides, confirmed via per-module `diff`):**
`kettle-runtime` 4 `DoubleResumeWithTest`; `kettle-testkit` 10 FAIL + 1 SKIP (`ContextReuseCanaryTest`);
`kettle-tasty-emitter` 4 (`GenericTypeAliasGroundTruthTest`, `IntersectionBoundGroundTruthTest`,
`MutableObjectRuntimeBackingTest` x2); `kettle-consumer` 3 (`DerivedJarAssemblerTest`,
`DeterministicAssemblyTest`, `SignedJarHygieneTest`); `kettle-compiler-plugin` 149 (shared Scala-fixture
`[E018]` syntax-error cluster, unrelated to KTypeRef). No flake rerun was needed: every per-module `diff`
was either empty or exactly the 3 allowed `>` lines — no testcase differed in a way the flake rule would
need to adjudicate.

## Derived jars

- `kotlin-stdlib-derived.jar`: `head-std.names` 1584 entries, **`diff base-std.names head-std.names` =
  empty** (hard bar met). `diff base-std.crc head-std.crc` = **empty** — CRCs identical too, no
  nondeterminism finding needed.
- `kotlinx-coroutines-core-jvm-derived.jar`: `head-co.names` 1088 entries, **`diff base-co.names
  head-co.names` = empty**. `diff base-co.crc head-co.crc` = **empty**.

## Warnings

Measured fresh in the head worktree (not cited from 135-03's own earlier measurement), after jar/case
capture, same `:M:clean :M:compileKotlin :M:compileTestKotlin --no-build-cache --console=plain` recipe as
the baseline:

```
kettle-model	50   (base: 50)
kettle-mapper	6    (base: 6)
```

Both `BUILD SUCCESSFUL`. Head is not higher than base for either module (equal, in fact).

## Criteria

**Criterion 1** (census measured fresh at kickoff, every drift recorded): see `## Planning-vs-fresh drift`
above (Plan 01); no correction needed from this plan.

**Criterion 2** (KTypeRef's exact shape at PHASE_HEAD), all checked against `git show PHASE_HEAD:<path>`
(never the working tree), `F = kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`:

| Check | Result |
|---|---|
| `grep -c "^data class KTypeRef("` | 1 |
| `grep -c "^sealed class KTypeRef"` | 0 |
| `grep -cF "sealed interface Shape"` | 1 |
| `grep -cF "data class Named(val packageName: NonEmptyString) : Shape"` | 1 |
| `grep -cF "data object TypeParam : Shape"` | 1 |
| `grep -cF "    val shape: Shape,"` | 1 |
| `grep -cF "val packageName: NonEmptyString? get() = (shape as? Named)?.packageName"` | 1 |
| `grep -cF "val isTypeParameterRef: Boolean get() = shape is TypeParam"` | 1 |
| `grep -cF "fun typeParameter(name: NonEmptyString): KTypeRef = KTypeRef(TypeParam, name)"` | 1 |
| `init {` inside the `KTypeRef` class body (`awk '/^data class KTypeRef\(/,/^}/'`) | 0 |
| invariant message prefix, whole file | 1 |
| invariant message prefix, inside `operator fun invoke` only | 1 |
| PHASE_BASE vs PHASE_HEAD verbatim message diff | only indentation changed (the string content is identical) |

All match the plan's exact spec.

**Criterion 3** (old packageName null-check migrated; `.copy()` sites untouched), all at PHASE_HEAD:

- **C3a** (main-source null-check grep, census item e). Note: the plan's literal `\s*` pattern does not
  match under `git grep -E` in this environment (confirmed: `git grep -E 'packageName\s*==\s*null' PHASE_HEAD`
  returns 0 hits on a file independently confirmed to contain that exact text via `git show | grep -E` with
  explicit spaces instead of `\s` — a `git grep`/`\s` compatibility gap, not a code defect, recorded per the
  `kettle-gsd-phase-workflow` grep-miswrapper precedent). Re-run via `git show PHASE_HEAD:<file> | grep -nE
  <pattern-with-explicit-spaces>` per main-source file touching `packageName`: 10 hits total (same count as
  PHASE_BASE's census item e). Outside `KotlinDecls.kt`: `ModuleMapping.kt:419` (`KFileDecl` receiver,
  unchanged), `MetadataTypeMapperImpl.kt:296` (local parameter, unchanged), `Scala3Tree.kt:152,166,724,916`
  (4 hits, `Scala3TypeRef`/`Scala3ClassDef` receivers, unchanged), `KettleClassFileWriter.kt:65` (`String`
  parameter, unchanged), `QualifiedName.kt:5` (`String` parameter, unchanged) — all identically classified
  to the PHASE_BASE census, confirmed unchanged by the scope guard (none of these files appear in the
  3-file diff). **`SealedHierarchySynthesis.kt` = 0 hits** (was 1 at PHASE_BASE) — the one real migration
  this phase made. `KotlinDecls.kt` itself carries 2 hits, both inside the companion `operator fun invoke`
  bridge (`require(isTypeParameterRef == (packageName == null))` and `val shape = if (packageName == null)
  ...`) — these are checks on the bridge's own flat `packageName` PARAMETER, not a property read on a
  `KTypeRef` instance, and are the intended surviving flat-bridge shape, not a residual of the old design.
- **C3b** (19 non-invariant `.copy()` sites byte-identical PHASE_BASE vs PHASE_HEAD). Stronger-than-required
  proof: since the scope guard (above) shows the *entire* `PHASE_BASE..PHASE_HEAD` range touches only 3
  `*/src/*` files, and none of the 19 `.copy()` sites live in any of those 3 files, every one of the 10
  files holding the 19 sites is file-level byte-identical between the two SHAs (`git diff PHASE_BASE
  PHASE_HEAD -- <file>` empty for each of: `Scala3TypeMappingTest.kt`, `ValueClassMappingTest.kt`,
  `FBoundedMethodTypeParamNarrowingTest.kt`, `JvmStaticObjectMemberMappingTest.kt`,
  `ValueClassMemberBridgeRuntimeBackingTest.kt`, `IrModuleExtractor.kt`, `MetadataClassExtractor.kt`,
  `MetadataMemberExtractor.kt`, `MetadataTypeMapperImpl.kt`, `NestedClassRouting.kt` — confirmed, 0 diff
  lines each). This subsumes the plan's per-site text-match check: a file with zero diff lines cannot have
  changed any single line inside it.
- **C3c**: `git grep -nE 'copy\([^)]*(packageName|isTypeParameterRef)\s*=' PHASE_HEAD -- '*.kt'` — 0 hits
  (same `\s` caveat as C3a noted; re-run with an explicit-space pattern also returns 0 hits). No
  KTypeRef-receiver `.copy(packageName=...)`/`.copy(isTypeParameterRef=...)` exists anywhere.

**Criterion 4** (before/after re-run, both producers + every consumer): see `## Head run` table above — all
10 `GATE_MODULES` modules identical apart from kettle-model's 3 allowed additions; both producers called out
explicitly with identical base/head counts.

## Worktree and foreign-dirty cleanup

`git worktree remove --force` run on `wt-135-head` after extraction; `git worktree list` shows only the main
tree. `git status --short | wc -l` = 40 at this plan's start of Task 2 (39 tracked foreign-dirty entries,
same composition as Plans 01-03's census, plus this plan's own new untracked `head/` directory before its
commit) — unchanged composition, no new foreign drift of concern, none overlapping this plan's own
`files_modified`.

## Gate verdict: PASS

Criteria 2, 3, and 4 all measured and passed on PHASE_HEAD with zero regression; derived-jar parity is
exact (names and CRCs); warning counts are not higher than base. INVARIANT-06 is ticked `[x]` in
REQUIREMENTS.md on the strength of this evidence.
