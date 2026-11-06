# Phase 130 Plan 01: Whole-Milestone Scope Guard & Before/After Gate Evidence

Covers ROADMAP Phase 130 Success Criteria 1 and 2, and the gate-evidence half of Criterion 3, for
v2.11 (Phases 123-129).

## MILESTONE_BASE / MILESTONE_HEAD Re-Verification

Fresh re-check run at gate start (2026-11-06), before any Gradle work:

```
$ git log -1 --format='%H %ai %s' HEAD
ba8d7c4163d6dce502d303ce521beeb5cf4527d4 2026-11-06 17:37:06 +0100 docs(130): create phase plan

$ git status --short
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
 M kettle-util/src/main/kotlin/dev/kettle/util/Catching.kt
 M kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt
?? .metals/
?? .openidea/

$ git status --short | wc -l
6

$ git log -1 --format='%H %ai %s' 388d2b84
388d2b840709ffaee74f7f7dd5f20e000d5027b0 2026-11-05 17:12:27 +0100 docs(123): add validation strategy

$ git log -1 --format='%H %ai %s' 9dc1235b
9dc1235bdf76ceff21e134217a331409aa5d47b5 2026-11-06 17:19:11 +0100 refactor: centralize scattered NES() descriptor/name literals

$ git merge-base --is-ancestor 388d2b84 9dc1235b && echo YES
YES

$ git merge-base --is-ancestor 9dc1235b HEAD && echo YES
YES

$ git rev-list 388d2b84..9dc1235b --count
128

$ git diff --stat 9dc1235b HEAD -- . ':!.planning'
(empty)
```

The HEAD at gate start (`ba8d7c41`) is one commit later than the plan's own measurement time
(`7a3a67ae`), both `docs(130)`-only. The `git diff --stat 9dc1235b HEAD -- . ':!.planning'` command is
empty, confirming every commit after `9dc1235b` touches only `.planning/`. **MILESTONE_HEAD stays
`9dc1235b`** — it did not move, and no episode-7 foreign commit exists. The foreign-dirty set
(4 modified production files belonging to a live concurrent session, plus 2 untracked IDE-scratch
directories) is unchanged from the plan's own dispatch-time snapshot. None of these 4 files were touched,
staged, or committed by this plan. A second `git status --short | wc -l` taken a few seconds after the
first also read 6, confirming the tree was stable before any worktree was cut.

A second freshness re-check, run immediately before this evidence file was committed (after all Gradle
work finished), found `HEAD` still at `ba8d7c41` and `git status --short` still showing the same 6 lines
— no post-gate drift occurred during the roughly 2.5-hour gate. See "Post-Gate Drift" note at the end of
this file (none found).

## Commit Classification

`git log --format='%h %s' 388d2b84..9dc1235b` was classified per-commit into buckets, checked in the order
FOREIGN → FALLOUT125 → DOCS-UNTAGGED → DOCS-PHASE → PHASE-CODE → UNCLASSIFIED (see Task 1's `classify.sh`
and `commits.tsv` under the plan's scratchpad).

**Bucket counts (128 commits total):**

| Bucket | Count |
|---|---|
| PHASE-CODE | 43 |
| DOCS-PHASE | 74 |
| DOCS-UNTAGGED | 1 |
| FALLOUT125 | 1 |
| FOREIGN | 9 |
| **UNCLASSIFIED** | **0** |

This exactly matches the plan's planning-time measurement. Every DOCS-PHASE and DOCS-UNTAGGED commit was
confirmed `.planning/`-only: `git show --name-only --format= <sha> | grep -vc '^\.planning/'` printed `0`
for all 75 of them (74 DOCS-PHASE + 1 DOCS-UNTAGGED), with zero exceptions.

The 74 DOCS-PHASE commits are collapsed to the count above (all `docs(12N...)`/`docs(phase-12N)` subjects,
`.planning/`-only). Every non-DOCS-PHASE commit, listed individually:

```
DOCS-UNTAGGED  59377cff  docs: lift classfile/asm exclusion, unblock DECOMP-01 as Phase 129
FALLOUT125     4ccf2e73  fix(mapper,testkit,compiler-plugin): migrate positional destructuring broken by Scala3TypeRef sealed hierarchy
FOREIGN        1cb31f2c  fix(emitter): scan every ctor in resolveSuperInit before deciding tier
FOREIGN        31744998  fix(emitter): finish splitDescriptor removal, fix forwarder-access precedence inversion
FOREIGN        3325ca26  refactor: finish NonEmptyString consistency in sidecar format parsing
FOREIGN        40e4207a  refactor: small idiomatic touch-ups in NonEmptyString, Scala3Tree, KotlinDecls
FOREIGN        45d3e251  style(compiler-plugin,gradle-plugin): contains -> in and Pair/Triple -> named data classes
FOREIGN        9dc1235b  refactor: centralize scattered NES() descriptor/name literals
FOREIGN        9f3fe0e7  refactor(emitter): finish ASM-wrapper package move to dev.kettle.emitter.asm
FOREIGN        c97b1f8d  style(plugin): finish multi-dollar-string and collection-literal codemod
FOREIGN        e3b6322f  test(emitter): follow the ASM-wrapper package move in test sources
PHASE-CODE     00deb4d9  test(123-02): add failing tests for urlClassLoaderOf
PHASE-CODE     15929fa1  refactor(128-02): name the unary operator-alias check isUnaryOperatorAliasName
PHASE-CODE     1ce8ea07  refactor(123-03): route platform-parent plugin test classloaders through urlClassLoaderOf
PHASE-CODE     204a5a0d  test(129-01): pin run() dispatch for DEFAULT_FORWARD, CTOR_DEFAULT_FORWARD and OPERATOR_ALIAS sidecars
PHASE-CODE     27f0f854  refactor(123-03): route test-loader-parent plugin classloaders through urlClassLoaderOf
PHASE-CODE     2fd7150d  refactor(125-03): match Scala3TypeRef variants exhaustively in the pickler
PHASE-CODE     322f53fd  test(125-01): pin Scala3TypeRef invariants, shapes and JvmErasure
PHASE-CODE     3b010a4c  refactor(123-02): route kettle-testkit test classloaders through urlClassLoaderOf
PHASE-CODE     40920740  refactor(129-02): extract DirectBoxBridgeRoot, CtorDefaultForward, EnumClass and SuspendForward arms of RuntimeBackingPass.run
PHASE-CODE     456d3d64  refactor(123-02): route ScalaOracle and scalaRuntimeClasspath through urlClassLoaderOf
PHASE-CODE     4cadafe1  test(124-02): pin collision diagnostic names before facade.fullName reuse
PHASE-CODE     50b86392  refactor(128-01): mark DeriveKettleJar cacheable
PHASE-CODE     591399fa  refactor(128-03): strip phase citations and fix-history labels from Mill, MultiFile and CoreSurface tests
PHASE-CODE     5fca028a  refactor(123-01): share METADATA_DESC and annotationValue from MetadataReader
PHASE-CODE     61507ead  test(124-01): add failing test for qualifiedName
PHASE-CODE     638ed96e  refactor(124-02): reuse facade.fullName for collision diagnostic names
PHASE-CODE     6d3652e9  refactor(123-01): rename shared annotation-value helper to value
PHASE-CODE     72b03cd8  refactor(127-03): capture the vararg element name once in targetNames
PHASE-CODE     76ddde42  refactor(128-03): rename the http4k enclosing-bound field and the shadow-repo probe's cold/warm stages
PHASE-CODE     76f72116  style(123-01): incorporate external multi-dollar-string fix in SkewFixtureHygieneTest
PHASE-CODE     7d1f5e81  refactor(127-04): merge unrepresentableReason/Construct into one unrepresentableInfo
PHASE-CODE     7e525a43  refactor(128-01): share JUnit5 parallelism and JDK 21 launcher via buildSrc helpers
PHASE-CODE     86918e86  test(125-01): pin pickler bytes per Scala3TypeRef dispatch path
PHASE-CODE     86ac1378  refactor(126-03): extract DerivedJarAssembler COPY-FIRST explode into explodeIntoWorkDir
PHASE-CODE     87428361  refactor(123-01): use shared METADATA_DESC in metadata-version skew tests
PHASE-CODE     8c5db724  refactor(126-02): split isKotlinRuntimeJar zip signals into named predicates
PHASE-CODE     94594fde  style(123-03): incorporate external multi-dollar-string fix in DataClassRuntimeBackingTest
PHASE-CODE     9769bea9  refactor(124-02): declare jvmOwnerIsStatic once on Scala3JvmBackedMember
PHASE-CODE     98cda308  refactor(128-03): restate ConsumerJar, kotlinx-datetime and http4k proof KDoc in present tense
PHASE-CODE     993e010c  style(123-02): apply collection-literal and for-loop idiom to DerivedStdlibSelfConsistencyTest
PHASE-CODE     99ae29b1  refactor(124-01): route package/simple-name joins through qualifiedName
PHASE-CODE     a56ed34b  refactor(123-01): route kettle-testkit metadata fixtures through shared annotationValue
PHASE-CODE     a58697b3  refactor(129-02): extract ValueClass, ValueClassMemberBridgeRoot, ValueClassErasureBridge and ModuleFacade arms of RuntimeBackingPass.run
PHASE-CODE     b68526bc  refactor(126-04): extract keptMovingMethods from ModuleMapping migrateMethods
PHASE-CODE     bc012cbf  feat(124-01): add qualifiedName helper
PHASE-CODE     bd2319df  test(129-01): pin run() dispatch for DIRECT_BOX_BRIDGE, VALUE_CLASS and VALUE_CLASS_ERASURE_BRIDGE sidecars
PHASE-CODE     bebb09d1  fix(123-03): avoid Path's Iterable overload flattening the stdlib jar entry
PHASE-CODE     c2c50694  refactor(126-01): flatten ClassFileFacts readAll and referencesFrom visitor nesting
PHASE-CODE     cc2879d3  refactor(129-02): extract CaseClass, PlainAccessors, DefaultForward and OperatorAliasRoot arms of RuntimeBackingPass.run
PHASE-CODE     d962b53c  refactor(127-02): capture inner-class refusal reasons once in emittableNestedDecls
PHASE-CODE     e1784442  feat(123-02): add urlClassLoaderOf to kettle-util
PHASE-CODE     e1d5b967  refactor(125-02): remodel Scala3TypeRef as a sealed hierarchy
PHASE-CODE     f03bc949  refactor(127-01): name the moduleClassPath-implies-objectDef reason in Scala3TastyEmitter
```

(43 PHASE-CODE rows above, confirmed by count.) Zero rows are UNCLASSIFIED.

## Foreign-Commit Episodes

Per-commit classification (not filename-set subtraction) attributes every one of the 9 FOREIGN commits to
a named episode, each independently disclosed by an earlier phase's own GATE-EVIDENCE except episode 6b
(`9dc1235b`), disclosed here for the first time.

| # | Episode | SHA(s) | src/main or test footprint | Disclosed by |
|---|---|---|---|---|
| 1 | ASM-wrapper package move to `dev.kettle.emitter.asm` | `9f3fe0e7` (src/main, 24 files), `e3b6322f` (src/test, 14 files) | emitter `asm/` (new package, 8 files) + 16 `classfile/` call-site updates; test imports/anonymous-subclass updates in 14 files, no assertions changed | `125-GATE-EVIDENCE.md` |
| 2 | Multi-dollar-string / collection-literal codemod | `c97b1f8d` | `kettle-compiler-plugin` tests only (`AbstractMemberDefaultGroundTruthTest.kt`, `EnumRuntimeBackingTest.kt`) | `125-GATE-EVIDENCE.md` |
| 3 | Idiom touch-ups in NonEmptyString/Scala3Tree/KotlinDecls | `40e4207a` | `kettle-util/NonEmptyString.kt` (inline marker), `kettle-model/Scala3Tree.kt` (import reorder), `kettle-model/KotlinDecls.kt` (`by lazy` cache) | `125-GATE-EVIDENCE.md` |
| 4 | Emitter bug fixes (BEHAVIOR-CHANGING by own description) | `1cb31f2c`, `31744998` | `1cb31f2c`: `KotlinDecls.kt`, `AsmCode.kt`, `ModuleFacadeRuntimeBacking.kt` (3 files). `31744998`: `VarargOverloadDisambiguation.kt`, `AsmBytecodeHelpers.kt`, `CaseClassRuntimeBacking.kt`, `ClassFileEditor.kt`, `ModuleFacadeRuntimeBacking.kt` (5 main files) + `CaseClassRuntimeBackingTest.kt` | `125-GATE-EVIDENCE.md` |
| 5 | `contains -> in`, `Pair/Triple -> named data class` | `45d3e251` | `kettle-compiler-plugin`/`kettle-gradle-plugin` tests only (`ArrowEitherAcceptanceTest.kt`, `SbtPluginPurityTest.kt`) | `125-GATE-EVIDENCE.md` |
| 6a | NonEmptyString consistency in sidecar-format parsing | `3325ca26` | `RuntimeBackingSidecarFormat.kt`, `RuntimeBackingSpecCodec.kt` (0 insertions/deletions shown by `--stat` in this range since both files were net-neutral in line count; full diff is a String→NonEmptyString type migration) | `123-GATE-EVIDENCE.md` |
| 6b | Centralize scattered `NES()` descriptor/name literals | `9dc1235b` | 7 `kettle-mapper` files, new `kettle-model/ScalaRuntimeMemberNames.kt`, 6 `kettle-tasty-emitter/classfile` files (14 files total, 88 insertions / 54 deletions) | **first disclosed here** |

Not foreign:

- **`4ccf2e73`** (FALLOUT125) is Phase 125's own footprint, not a foreign commit: it migrates positional
  destructuring in `Scala3TypeMapping.kt` and 4 test files that broke when Phase 125's own `2fd7150d`-series
  work remodeled `Scala3TypeRef` into a sealed hierarchy. `125-GATE-EVIDENCE.md` classifies it as the
  phase's own fallout, not foreign.
- **`59377cff`** is a `.planning/`-only docs commit (`REQUIREMENTS.md`, `ROADMAP.md`) that lifted the
  `classfile/asm` exclusion to unblock Phase 129 as DECOMP-01. It touches zero production or test files, so
  it carries no src/main or src/test footprint at all and is not a scope-guard concern.

**SC1 verdict on the two behavior-changing foreign fixes.** `1cb31f2c` ("fix(emitter): scan every ctor in
resolveSuperInit before deciding tier") and `31744998` ("fix(emitter): finish splitDescriptor removal, fix
forwarder-access precedence inversion") are both **behavior-changing bug fixes by their own commit
messages** — `1cb31f2c` fixes a `resolveSuperInit` tier-detection scan that stopped before later
constructors could be seen; `31744998` fixes an inverted `isPublic` guard that misrouted every PUBLIC
forwarder into the wrong branch. Neither is v2.11 phase work (no phase in 123-129 names `resolveSuperInit`,
`splitDescriptor`, or forwarder-access precedence as its scope). They are named here as **disclosed foreign
exceptions to SC1**, not folded into any phase's own "zero behavior-affecting changes beyond the declared
refactors" claim.

**`9dc1235b` self-reported counts, independently re-confirmed.** The commit's own message states "No
behavior change: kettle-model (169/169), kettle-mapper (445/445), and kettle-tasty-emitter (746/746) tests
pass unchanged." This gate's own fresh MILESTONE_HEAD measurement (below, "Whole-Milestone Before/After
Test Gate") independently reproduces all three counts exactly: kettle-model 169/0/0/0, kettle-mapper
445/0/0/0, kettle-tasty-emitter 746/0/0/0. This is the first independent re-run of that self-reported claim,
and it confirms it.

## Scope Guard: src/main (per-commit attribution)

`git diff --name-status 388d2b84 9dc1235b -- '*/src/main/*'` lists 57 files: **3 Added, 54 Modified**,
matching the plan's planning-time count exactly. Every file was attributed by looking up each of its
in-range commits' bucket in the commit-classification table above (never by filename-set `comm -23`
subtraction, which would drop any file carrying both a phase and a foreign commit in the same range — see
the 6 MIXED files below).

**16 PHASE-only files** (FALLOUT125 counted as PHASE for this column; every commit on these files is
PHASE-CODE or FALLOUT125):

```
buildSrc/src/main/kotlin/DeriveKettleJar.kt                                              50b86392
buildSrc/src/main/kotlin/KettleGradleHelpers.kt                                           7e525a43
kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt 8c5db724
kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt                 86ac1378
kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt                    7d1f5e81
kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt                      d962b53c
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt             6d3652e9 5fca028a
kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt                         e1d5b967
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt              f03bc949
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt     a58697b3 40920740 cc2879d3
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt            99ae29b1
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt         2fd7150d e1d5b967
kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt                         c2c50694
kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt                            456d3d64
kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt                                 e1784442
kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt                                bc012cbf
```

**6 MIXED files** (carry at least one PHASE/FALLOUT125 commit AND at least one FOREIGN commit in range —
exactly the set a filename-set subtraction would have dropped):

```
kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt           9dc1235b 15929fa1 7d1f5e81
kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt             9dc1235b 7d1f5e81 b68526bc 638ed96e
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt        9dc1235b 7d1f5e81 4ccf2e73 e1d5b967
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt   1cb31f2c 40e4207a 99ae29b1
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt          e1d5b967 40e4207a 9769bea9 99ae29b1
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt  72b03cd8 31744998
```

**35 FOREIGN-only files** (every commit on these files is FOREIGN — no v2.11 phase commit touches them at
all):

```
kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt                                9dc1235b
kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt                                    9dc1235b
kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt                                 9dc1235b
kettle-mapper/src/main/kotlin/dev/kettle/mapper/EnumSynthesis.kt                                      9dc1235b
kettle-model/src/main/kotlin/dev/kettle/model/scala3/ScalaRuntimeMemberNames.kt                       9dc1235b
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/AnnotationVisitor.kt                      9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/AsmCode.kt                                1cb31f2c 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/ClassReader.kt                            9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/ClassVisitor.kt                           9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/ClassWriter.kt                            9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/FieldVisitor.kt                           9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/MethodVisitor.kt                          9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/Type.kt                                   9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/AsmBytecodeHelpers.kt               9dc1235b 31744998 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt          9dc1235b 31744998 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt                  9dc1235b 31744998 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassMemberTable.kt                 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt     9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CtorDefaultForwarderRuntimeBacking.kt 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt   9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt    9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DummyValue.kt                       9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt               9dc1235b 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/InlineBodyTransplantRuntimeBacking.kt 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt       31744998 1cb31f2c 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt      9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt      9dc1235b 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt      3325ca26
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt       9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt          3325ca26
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBacking.kt            9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt 9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt  9f3fe0e7
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBacking.kt         9dc1235b 9f3fe0e7
kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt                                        40e4207a
```

(35 rows, confirmed by count — matches 57 total minus 16 PHASE-only minus 6 MIXED.)

**Why a filename-level `comm -23` subtraction is not used:** It computes "files touched only by phase
commits" by set-subtracting "files touched by any foreign commit" from "files touched by any commit in
range." That subtraction is wrong whenever a single file carries both a phase commit and a foreign commit —
exactly the 6 MIXED files above would be dropped whole from the phase's own scope-guard list, hiding the
fact that a phase commit really did touch them. The research's earlier draft named roughly 11 such files;
remeasuring by the per-commit method this plan uses found the true MIXED set is exactly these 6, not ~11 —
a dated correction carried from the plan's own `<objective>` text, confirmed again here by this gate's own
fresh `files.tsv` derivation.

**SC1 verdict:** Every behavior-affecting src/main change across the whole v2.11 range is attributed to
either a declared phase commit (PHASE-CODE/FALLOUT125) or a named foreign commit (the 7 numbered episodes
above). Zero files and zero commits are unclassified.

## Zero-Drift-Elsewhere Guard

`git diff --name-only 388d2b84 9dc1235b | grep -v '^\.planning/' | grep -v '/src/main/' | grep -v '/src/test/'`
returns exactly 6 files, all `build.gradle.kts`:

| File | Attributed to |
|---|---|
| `kettle-coroutines-runtime/build.gradle.kts` | `7e525a43` (128-01) |
| `kettle-mapper/build.gradle.kts` | `7e525a43` (128-01) |
| `kettle-metadata-frontend/build.gradle.kts` | `7e525a43` (128-01) |
| `kettle-model/build.gradle.kts` | `7e525a43` (128-01) |
| `kettle-runtime/build.gradle.kts` | `7e525a43` (128-01) |
| `kettle-testkit/build.gradle.kts` | `456d3d64` (123-02) |

5 files attributed to `7e525a43` (sharing JUnit5-parallelism and JDK-21-launcher buildSrc helpers), 1 to
`456d3d64` (routing `ScalaOracle`/`scalaRuntimeClasspath` through `urlClassLoaderOf`). No other file outside
`.planning/`, `src/main/`, or `src/test/` changed anywhere in the whole-milestone range.

## src/test Sanity

`git diff --name-only 388d2b84 9dc1235b -- '*/src/test/*' | cut -d/ -f1 | sort | uniq -c` returns 54 files
across 9 modules, every one of which is one of the 12 gate modules:

| Module | Count |
|---|---|
| kettle-compiler-plugin | 9 |
| kettle-consumer | 1 |
| kettle-gradle-plugin | 3 |
| kettle-mapper | 3 |
| kettle-metadata-frontend | 1 |
| kettle-model | 2 |
| kettle-tasty-emitter | 19 |
| kettle-testkit | 14 |
| kettle-util | 2 |

54 files total, matching the plan's planning-time count exactly.

## Whole-Milestone Before/After Test Gate (12 modules, two sequential detached worktrees)

Two detached worktrees were cut: `wt-base` at `388d2b84`, `wt-head` at `9dc1235b`. `~/.kettle/consumer-cache`
was cleared before each tree's run. The BASE tree's full 12-module `:MODULE:test --rerun --continue
--no-build-cache` sequence ran to completion (one background job, polled via the `.done` marker and
`^BUILD` grep) before the HEAD tree's sequence started; the two never ran in parallel.

| Module | BASE T/F/E/S | HEAD T/F/E/S | BASE BUILD | HEAD BUILD | add | del | Wall-clock (BASE / HEAD) |
|---|---|---|---|---|---|---|---|
| kettle-util | 5/0/0/0 | 13/0/0/0 | SUCCESSFUL | SUCCESSFUL | 8 | 0 | 47s / 17s |
| kettle-model | 138/0/0/0 | 169/0/0/0 | SUCCESSFUL | SUCCESSFUL | 31 | 0 | 23s / 7s |
| kettle-mapper | 440/0/0/0 | 445/0/0/0 | SUCCESSFUL | SUCCESSFUL | 5 | 0 | 25s / 11s |
| kettle-metadata-frontend | 152/0/0/0 | 152/0/0/0 | SUCCESSFUL | SUCCESSFUL | 0 | 0 | 26s / 15s |
| kettle-consumer-support | 29/0/0/0 | 29/0/0/0 | SUCCESSFUL | SUCCESSFUL | 0 | 0 | 8s / 5s |
| kettle-coroutines-runtime | 15/0/0/0 | 15/0/0/0 | SUCCESSFUL | SUCCESSFUL | 0 | 0 | 51s / 48s |
| kettle-runtime | 35/4/0/0 | 35/4/0/0 | FAILED | FAILED | 0 | 0 | 19s / 18s |
| kettle-consumer | 44/0/0/0 | 44/0/0/0 | SUCCESSFUL | SUCCESSFUL | 0 | 0 | 21s / 22s |
| kettle-tasty-emitter | 731/0/0/0 | 746/0/0/0 | SUCCESSFUL | SUCCESSFUL | 15 | 0 | 1m 56s / 1m 52s |
| kettle-testkit | 371/0/0/1 | 371/0/0/1 | SUCCESSFUL | SUCCESSFUL | 0 | 0 | 5m 44s / 5m 41s |
| kettle-compiler-plugin | 666/0/0/0 | 666/0/0/0 | SUCCESSFUL | SUCCESSFUL | 0 | 0 | 12m 7s / 12m 26s |
| kettle-gradle-plugin | 71/22/0/0 | 71/22/0/0 | FAILED | FAILED | 0 | 0 | 33m 19s / 36m 9s |

**Total `add` = 59**, matching the expected per-module deltas exactly (8/31/5/0/0/0/0/0/15/0/0/0). **Total
`del` = 0** across all 12 modules — no testcase was removed, renamed, or changed status. Every `BUILD`
verdict agrees between BASE and HEAD per module. Every added `diff` line ends in ` PASS`.

**Head-only added testcases per module, by class:**

- `kettle-util` (+8): `ClassLoadingTest` +4, `QualifiedNameTest` +4
- `kettle-model` (+31): `JvmErasureTest` +12, `Scala3TreeTest` +19
- `kettle-mapper` (+5): `CompanionFactoryRelocationTest` +3, `CrossFileToplevelMergeTest` +2
- `kettle-tasty-emitter` (+15): `Scala3TypeRefPicklingPinTest` +9 (Phase 125), plus 6 single-test additions
  from Phase 129's `run()`-dispatch pins — `CtorDefaultForwarderRuntimeBackingTest` +1,
  `DefaultForwarderRuntimeBackingTest` +1, `OperatorAliasRuntimeBackingTest` +1,
  `classfile.DirectBoxBridgeRuntimeBackingSpecTest` +1, `classfile.ValueClassErasureBridgeRuntimeBackingTest` +1,
  `classfile.ValueClassRuntimeBackingSpecTest` +1

### Pre-existing failures/skips named

All three clusters below reproduce **byte-for-byte identically** on both BASE and HEAD (confirmed by
`diff` on the sorted `classname#name STATUS` case lists), so none counts as a regression:

- **`kettle-runtime`: 4 `DoubleResumeWithTest` failures**, identical on both trees:
  `a single resume logs nothing`, `failure then success keeps the failure`,
  `resuming and also returning a value keeps the resumed value`, `success then failure from a background
  thread`. Same cluster Phases 126-129 found pre-existing.
- **`kettle-gradle-plugin`: 22 `DerivedJarCache.Companion`-rooted failures**, identical on both trees, across
  18 classes: `KettleKmpGroundTruthDualTargetTest` (1), `KettleKmpGroundTruthTest` (1),
  `spike.KettleDoctorCrossToolTest` (1), `spike.MillBspExportProbeTest` (1),
  `spike.MillPluginArrowValidationTest` (1), `spike.MillPluginCacheNoOpTest` (1),
  `spike.MillPluginHostileNeighborTest` (2), `spike.MillPluginPurityTest` (2),
  `spike.MillPluginSubstitutionTest` (1), `spike.SbtBspExportProbeTest` (1),
  `spike.SbtPluginArrowValidationTest` (1), `spike.SbtPluginCacheNoOpTest` (1),
  `spike.SbtPluginHostileNeighborTest` (2), `spike.SbtPluginPurityTest` (2),
  `spike.SbtPluginSubstitutionTest` (1), `spike.SbtZincRecompileSetProbeTest` (1),
  `spike.ScalaCliExportMillTest` (1), `spike.ScalaCliExportSbtTest` (1). Same root cause Phases 126-128
  found.
- **`kettle-testkit`: 1 SKIP**, identical on both trees: `spike.ContextReuseCanaryTest#wall clock -
  per-compile ContextBase versus shared ContextBase(Path)`.

### First-ever MILESTONE_BASE measurements

`kettle-consumer-support`, `kettle-coroutines-runtime`, and `kettle-runtime` had never been measured at
`388d2b84` before this gate (earlier phase gates measured only the modules each phase touched). Fresh
measurement found 29/0/0/0, 15/0/0/0, and 35/4/0/0 respectively — all three match the plan's predicted
29/15/35+4 exactly.

### kettle-testkit note

v2.10's 1 FAIL (named in that milestone's own closing evidence) was **already absent at `388d2b84`** — this
gate's fresh BASE measurement shows `371/0/0/1` (0 failures, 1 pre-existing SKIP), confirming the fix
predates v2.11 and was not part of this milestone's own work.

### Freshness checks

`find <module>/build/test-results/test -name '*.xml' ! -newermt "@<tree's .start epoch>" | wc -l` printed
`0` for all 24 module/tree pairs, confirming every `--rerun` actually executed and every XML read for this
gate is fresh from this run, not a stale leftover.

### Gate-evidence sequencing hazard (disclosed, recovered)

The BASE and HEAD FROM-CACHE probes (next section) each run `:kettle-runtime:clean` and
`:kettle-coroutines-runtime:clean` between their two `deriveStdlibJar`/`deriveCoroutinesJar` invocations.
`:clean` deletes the whole module `build/` directory, including `build/test-results/test/*.xml` — the same
XML the 12-module comparison needs for those two modules. This is the identical hazard Phase 128's own
`deferred-items.md` names ("the BUILD-01 cache/warnings clean steps destroy the very test XML the
per-module comparison step needs for 3 modules"). Recovered the same way: after each tree's cache probes
finished, `:kettle-runtime:test :kettle-coroutines-runtime:test --rerun --continue --no-build-cache` was
re-run once per tree to regenerate the XML before extraction. Both reruns reproduced the exact same counts
already reported above (kettle-runtime 35/4/0/0, kettle-coroutines-runtime 15/0/0/0, identical on both
trees), so this recovery changed no figure in the table — it only restored the evidence trail.

## BUILD-01 cache-hit proof (buildSrc)

`git show 388d2b84:buildSrc/src/main/kotlin/DeriveKettleJar.kt | grep -cx '@CacheableTask'` → **0** (BASE has
no `@CacheableTask` annotation). `git show 9dc1235b:buildSrc/src/main/kotlin/DeriveKettleJar.kt | grep -cx
'@CacheableTask'` → **1** (HEAD has it, added by Phase 128's `50b86392`).

**BASE negative control** (`:kettle-runtime:deriveStdlibJar`/`:kettle-coroutines-runtime:deriveCoroutinesJar`
run, then `:clean`, then re-run with `--build-cache`): both `-2` logs show the derive task re-executing in
full (printing its own `Kettle: derived .../kotlin-stdlib-derived.jar — patched=... created=... backed=...
skipped=...` output) with **zero** `FROM-CACHE` lines. This is the expected BASE behavior since the task is
not cacheable there.

**HEAD positive proof**, with one disclosed retry. The first HEAD probe round (`head-cache-std-2.log`,
`head-cache-co-2.log`) showed **zero** `FROM-CACHE` lines on the first attempt, despite `@CacheableTask`
being present — both derive tasks fully re-executed instead of restoring from cache. Per the plan's own
remedy ("rerun that probe once with `--info`"), both probes were rerun with `--info` after a fresh `:clean`:

```
> Task :kettle-runtime:deriveStdlibJar FROM-CACHE
Build cache key for task ':kettle-runtime:deriveStdlibJar' is 8e56664ad53657b3e5980ee72e2c8a37
Loaded cache entry for task ':kettle-runtime:deriveStdlibJar' with cache key 8e56664ad53657b3e5980ee72e2c8a37

> Task :kettle-coroutines-runtime:deriveCoroutinesJar FROM-CACHE
```

Both retries hit `FROM-CACHE` cleanly. The most likely cause of the first miss: the `--info` log shows
`Reusing configuration cache.`/`Configuration cache entry reused.` on every invocation in this sequence,
including the one that missed the cache — a Gradle configuration-cache entry reused from the probe's own
*first* invocation (before `:clean` ran) appears to have masked the task-execution-level cache lookup on
that one run. This is a build-tooling quirk of running `deriveStdlibJar` → `clean` → `deriveStdlibJar` back
to back inside the same daemon session, not a regression of BUILD-01 itself: the retry, run the same way
except for the added `--info` flag, hit `FROM-CACHE` immediately. **BUILD-01 is re-proven on
MILESTONE_HEAD**, with this transient first-probe miss disclosed rather than hidden.

## Requirements Re-Confirmation

```
$ grep -cE '^- \[x\] \*\*(DEDUP|COMMENT|CALLBACK|INVARIANT|HELPER|BUILD|DECOMP)-[0-9]+\*\*' .planning/REQUIREMENTS.md
22
$ grep -cE '^\| (DEDUP|COMMENT|CALLBACK|INVARIANT|HELPER|BUILD|DECOMP)-[0-9]+ \| 12[3-9] \| Complete \|' .planning/REQUIREMENTS.md
22
```

Both counts are 22, matching the 22 requirements this milestone's 7 phases own (DEDUP-01..08, COMMENT-01,
CALLBACK-01..05, INVARIANT-01..05, HELPER-01, BUILD-01, DECOMP-01). No bookkeeping regression found; this
plan did not need to stop before Gradle.

## Worktree Cleanup

```
$ git worktree list
/Users/bartlomiejkozak/IdeaProjects/kettle  ba8d7c41 [master]
```

No `wt-base` or `wt-head` entries remain. `ps aux | grep -iE 'GradleDaemon|KotlinCompileDaemon' | grep -v
grep | wc -l` → **3** live daemons left running (not stopped, per standing instruction never to run
`--stop` on a shared daemon).

## Conclusion

**SC1 (whole-repo scope guard):** Every one of the 128 commits in `388d2b84..9dc1235b` is classified into
exactly one of PHASE-CODE (43), DOCS-PHASE (74), DOCS-UNTAGGED (1), FALLOUT125 (1), or FOREIGN (9, across 7
named episodes) — zero UNCLASSIFIED. Every one of the 57 src/main files in range is attributed per-commit
to PHASE-only (16), MIXED (6, named individually, not dropped by a filename-set subtraction), or
FOREIGN-only (35). The 6 non-src/non-test drift files are both attributed to phase commits. SC1 holds for
every phase's own declared refactor; the two foreign behavior-changing bug fixes (`1cb31f2c`, `31744998`)
are disclosed exceptions, not phase work.

**SC2 (fresh full-module before/after re-run):** All 12 gate modules are byte-for-byte identical in
per-testcase outcome between MILESTONE_BASE and MILESTONE_HEAD, apart from the 59 expected head-only PASS
additions (8/31/5/0/0/0/0/0/15/0/0/0, matching the predicted deltas exactly) and the named pre-existing
failures/skips (`kettle-runtime` 4, `kettle-gradle-plugin` 22, `kettle-testkit` 1 SKIP), all reproducing
identically on both trees. `BUILD-01` is re-proven on MILESTONE_HEAD (FROM-CACHE on both derive tasks, none
on BASE), after disclosing and recovering from one transient first-probe cache miss.

**Every named exception, in one place:**
1. `1cb31f2c`, `31744998` — foreign, behavior-changing bug fixes, not phase work (SC1 exception).
2. `4ccf2e73` — FALLOUT125, Phase 125's own fallout, not foreign.
3. `59377cff` — docs-only, no production/test footprint.
4. The first HEAD FROM-CACHE probe round missed the cache transiently; the `--info` retry hit it cleanly
   (BUILD-01 tooling quirk, not a regression).
5. The FROM-CACHE probes' own `:clean` steps wiped `kettle-runtime`'s and `kettle-coroutines-runtime`'s test
   XML on both trees; both were regenerated by a `--rerun` before extraction, reproducing the same figures.
6. `kettle-runtime`'s 4 `DoubleResumeWithTest` failures and `kettle-gradle-plugin`'s 22
   `DerivedJarCache.Companion`-rooted failures are pre-existing on both trees, not regressions.
7. `kettle-testkit`'s v2.10 1 FAIL was already resolved at `388d2b84`, predating v2.11.

## Post-Gate Drift

None. The fresh re-check immediately before this file's commit (`git log -1 --format='%H %s' HEAD` and
`git status --short`) found `HEAD` still at `ba8d7c41` and the same 6-line foreign-dirty status as at gate
start. `git diff --stat 9dc1235b HEAD -- . ':!.planning'` is still empty, so no new non-`.planning` commit
landed during this gate's roughly 2.5-hour run.
