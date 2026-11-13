# Phase 125 Gate Evidence

## Pre-change census

`PHASE_BASE: 5c724015e34803d3716f2a046c7d0901558e9ea8` (measured fresh via `git rev-parse HEAD` before Task 1's edits)

### `ref.packageName!!` / `owner.packageName!!` sites in `Scala3TreePickler.kt`

```
$ grep -n 'packageName!!' kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
1294:                    writeNat(names.qualified(ref.packageName!!))
1299:                    writeNat(names.qualified(ref.packageName!!))
1308:                writeNat(names.qualified(ref.packageName!!))
1386:                writeNat(names.qualified(owner.packageName!!))
1631:                writeNat(names.qualified(owner.packageName!!))
```

5 sites, matching the research's measured count (line numbers unchanged since 125-RESEARCH.md: 1294, 1299, 1308
in `typeRef()`; 1386 and 1631 both in `ownerModuleTypeRef()`, called from two places).

### `Scala3TypeRef(` construction-site count

```
$ grep -rn 'Scala3TypeRef(' --include='*.kt' . | grep -v /build/ | wc -l
345
$ grep -rln 'Scala3TypeRef(' --include='*.kt' . | grep -v /build/ | wc -l
48
```

345 occurrences in 48 files (research's snapshot, taken earlier the same day, measured 313 in 45 files — the
live tree has moved since, as expected on an actively-shared worktree; this plan does not depend on the exact
figure, only on it being re-measured fresh rather than trusted from the research doc).

### `.copy(typeArguments = ...)` sites

```
$ grep -rn 'copy(typeArguments' --include='*.kt' . | grep -v /build/
kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt:90:        return self.copy(typeArguments = self.typeArguments.map { it.renamed() })
kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt:102:        type = outerParam.type.copy(typeArguments = promoted.map { KTypeRef.typeParameter(it.name) }),
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:353:     * themselves and must have the mapped arguments re-attached (`it.copy(typeArguments = mappedArguments)`),
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:401:            nullableBox != null -> nullableBox.copy(typeArguments = mappedArguments)
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:403:            builtin != null -> builtin.copy(typeArguments = mappedArguments)
kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt:1051:        val ref = Scala3TypeRef.typeParam(NES("T")).copy(typeArguments = [Scala3TypeRef.ANY])
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:1164:            val head = ref.copy(typeArguments = [])
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:1350:        val head = ref.copy(typeArguments = [])
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:1571:        val head = ref.copy(typeArguments = [])
kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt:112:                        callRecursive(ref.copy(typeArguments = []), emptyMap(), hostAliases)
```

7 real `Scala3TypeRef.copy(typeArguments = ...)` call sites (the `NestedClassRouting.kt` line 90 hit and
line 102's `outerParam.type.copy(...)` both operate on `KTypeRef`, not `Scala3TypeRef` — confirmed by reading
each receiver's declared type — out of this phase's scope; line 353 is a KDoc comment, not code), matching the
research document's count.

### Foreign-dirty footprint

```
$ git status --short | wc -l
51
```

51 entries (one more than the research snapshot's 50: a separate concurrent session staged a new file,
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/Sort.kt`, between the research pass and this
plan's execution — unrelated to this plan, not touched). The foreign-dirty paths under
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/` (disclosure only, never touched by
this plan):

```
 M kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultGroundTruthTest.kt
 M kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt
 M kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
 M kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/AnnotationVisitor.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/AsmCode.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/ClassReader.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/ClassVisitor.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/ClassWriter.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/FieldVisitor.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/MethodVisitor.kt
AM kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/Sort.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/Type.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/AsmBytecodeHelpers.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassMemberTable.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CtorDefaultForwarderRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DummyValue.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/InlineBodyTransplantRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt
 M kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBacking.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionFieldRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CtorDefaultForwarderRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/InlineBodyTransplantRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBackingSpecTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt
 M kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt
?? .metals/
?? .openidea/
```

None of these were staged, stashed, reverted, or edited by this plan. `Scala3Tree.kt`'s own foreign diff
(import-block reorder + 2 unused `kotlin.contracts` imports) was re-confirmed confined to lines 3-9, outside
the `Scala3TypeRef` declaration region this plan reads from (lines 41-159) — this plan only reads that file,
never writes to it.

`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/Sort.kt` was already staged (`AM`) in the shared
index by a separate concurrent session before this plan's Task 1 commit. Every `git add`/`git commit` in this
plan used an explicit pathspec limited to this plan's own 2-3 files, so `Sort.kt` was never included in any
commit this plan made, and it remains staged-but-uncommitted in the index exactly as found, untouched.

GATE_BASE: 86918e86c6ab30cd8ff7362e439aa6afffdffd88

## Task 1: Before/after gate (2026-11-05)

`PHASE_HEAD: c8ef67f196230bf56f888259af74655552438649` (the 125-03 closing-docs commit; holds no `src` change over `2fd7150d`)

### Commit range PHASE_BASE..PHASE_HEAD

```
$ git log --format='%h %s' $PHASE_BASE..$PHASE_HEAD
c8ef67f1 docs(125-03): record plan closure and sync bookkeeping
2fd7150d refactor(125-03): match Scala3TypeRef variants exhaustively in the pickler
bbdb7ee8 docs(125): sync STATE.md's Current Position with Plan 125-02's completion
45d3e251 style(compiler-plugin,gradle-plugin): contains -> in and Pair/Triple -> named data classes
4ccf2e73 fix(mapper,testkit,compiler-plugin): migrate positional destructuring broken by Scala3TypeRef sealed hierarchy
31744998 fix(emitter): finish splitDescriptor removal, fix forwarder-access precedence inversion
e68928e4 docs(125-02): complete Scala3TypeRef sealed-hierarchy remodel plan
e1d5b967 refactor(125-02): remodel Scala3TypeRef as a sealed hierarchy
1cb31f2c fix(emitter): scan every ctor in resolveSuperInit before deciding tier
59377cff docs: lift classfile/asm exclusion, unblock DECOMP-01 as Phase 129
40e4207a refactor: small idiomatic touch-ups in NonEmptyString, Scala3Tree, KotlinDecls
c97b1f8d style(plugin): finish multi-dollar-string and collection-literal codemod
e3b6322f test(emitter): follow the ASM-wrapper package move in test sources
9f3fe0e7 refactor(emitter): finish ASM-wrapper package move to dev.kettle.emitter.asm
f6272a00 docs(125-01): complete GREEN-first pin plan
337334b7 docs(125-01): record gate base
86918e86 test(125-01): pin pickler bytes per Scala3TypeRef dispatch path
322f53fd test(125-01): pin Scala3TypeRef invariants, shapes and JvmErasure
```

**Disclosed, non-foreign-session but foreign-to-this-plan's-own-scope commits** (8, verified via `git show --stat` per SHA; none touches `Scala3TypeRef`, `Scala3TypeRefPicklingPinTest.kt`, or any Plan 01-03 pin test):

| SHA | Subject | Footprint |
|---|---|---|
| `9f3fe0e7` | refactor(emitter): finish ASM-wrapper package move | 27 files under `emitter/{asm,classfile}/` — pure package-move, mechanical |
| `e3b6322f` | test(emitter): follow the ASM-wrapper package move in test sources | 14 test files under `emitter/{,classfile/}` test dirs — same package-move fallout |
| `c97b1f8d` | style(plugin): finish multi-dollar-string and collection-literal codemod | 2 `kettle-compiler-plugin` test files — unrelated codemod |
| `40e4207a` | refactor: small idiomatic touch-ups in NonEmptyString, Scala3Tree, KotlinDecls | `Scala3Tree.kt` touch is a 2-line import reorder (lines 3-9), outside the `Scala3TypeRef` declaration region; plus `KotlinDecls.kt`/`NonEmptyString.kt` |
| `1cb31f2c` | fix(emitter): scan every ctor in resolveSuperInit before deciding tier | `KotlinDecls.kt`, `AsmCode.kt`, `ModuleFacadeRuntimeBacking.kt` — real bugfix, unrelated to `Scala3TypeRef` |
| `31744998` | fix(emitter): finish splitDescriptor removal, fix forwarder-access precedence inversion | `VarargOverloadDisambiguation.kt`, `AsmBytecodeHelpers.kt`, `CaseClassRuntimeBacking.kt`, `ClassFileEditor.kt`, `ModuleFacadeRuntimeBacking.kt`, `CaseClassRuntimeBackingTest.kt` — real bugfix (an inverted `isPublic` guard that silently skipped every public forwarder), unrelated to `Scala3TypeRef` |
| `45d3e251` | style(compiler-plugin,gradle-plugin): contains -> in and Pair/Triple -> named data classes | 2 test files, unrelated idiom sweep |
| `bbdb7ee8` | docs(125): sync STATE.md's Current Position | Doc-only, touches no `*/src/*` file |

These landed because the user explicitly lifted the milestone-wide exclusion on `kettle-tasty-emitter/.../emitter/{classfile,asm}/` mid-phase (`59377cff`, itself doc-only over `.planning/`), authorizing unrelated emitter work to proceed in parallel with this phase. `4ccf2e73` is legitimate Phase 125 fallout (Plan 02's sealed hierarchy broke 5 positional-destructuring call sites; this fixes them) and is counted as part of this phase's own footprint, not foreign.

### Scope guard (`-- '*/src/*'`)

`git diff --name-status $PHASE_BASE $PHASE_HEAD -- '*/src/*'` returns 61 files: the 8 expected Phase-125 files (`Scala3Tree.kt`, `JvmErasure.kt`, `Scala3TreeTest.kt`, `JvmErasureTest.kt`, `Scala3TypeMapping.kt`, `Scala3TreePickler.kt`, `Scala3TreePicklerTest.kt`, `Scala3TypeRefPicklingPinTest.kt`) plus 53 files, every one attributable to the 8 disclosed-foreign commits above (the `9f3fe0e7`/`e3b6322f` ASM-package-move pair accounts for 41 of them alone). None of the 53 is unattributed.

### Criterion 5 — CORRECTED

Plan text: "no correction, it holds literally." **This is now wrong** and is corrected here: `git diff --name-only $PHASE_BASE $PHASE_HEAD -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm` returns 27 files, not empty. `git log --oneline $PHASE_BASE..$PHASE_HEAD -- <those paths>` attributes every one of them to exactly 3 SHAs: `9f3fe0e7`, `1cb31f2c`, `31744998` — all three are in the disclosed-foreign table above, none is a 125-0x commit. **Phase 125's own commits (`322f53fd`, `86918e86`, `337334b7`, `f6272a00`, `e1d5b967`, `e68928e4`, `2fd7150d`, `c8ef67f1`, plus the legitimate-fallout `4ccf2e73`) never touch `classfile/` or `asm/`** — confirmed by checking each of those 9 SHAs individually against the two paths (zero hits). The raw `PHASE_BASE..PHASE_HEAD` range stopped being a clean proxy for "did this phase touch classfile/asm" the moment the milestone-wide exclusion was lifted and other authorized work landed in the same range; the correct criterion-5 check is "do *this phase's own* commits touch classfile/asm", which holds (0 hits), not the literal raw-range diff.

### Gate modules: per-testcase diff (GATE_BASE vs PHASE_HEAD, two detached worktrees)

Cache check: `grep -rln "DerivedJarCache\|defaultCacheRoot"` under kettle-model/mapper/tasty-emitter = 0 hits, so the two trees ran with modules interleaved (not strictly serialized), with one environmental retry (below).

| Module | Base tests | Head tests | Diff | BUILD (base) | BUILD (head) |
|---|---|---|---|---|---|
| kettle-model | 163 | 169 | exactly 6 `>` additions (all PASS): `every variant prints dottedName and its type arguments`, `the flat factory returns Alias carrying expansion and module`, `the flat factory returns Nested carrying the given owner`, `the flat factory returns TopLevel for a package-rooted ref`, `the flat factory returns TypeParam for a type-parameter ref`, `withTypeArguments keeps the variant and replaces the arguments` (all `Scala3TreeTest`, matching 125-02-SUMMARY.md's list exactly) | SUCCESSFUL (41s) | SUCCESSFUL (7s, after 1 retry — see below) |
| kettle-mapper | 445 | 445 | empty (byte-for-byte identical classname\|name\|status) | SUCCESSFUL | SUCCESSFUL |
| kettle-tasty-emitter | 740 | 740 | empty (byte-for-byte identical classname\|name\|status) | SUCCESSFUL (3m12s) | SUCCESSFUL (1m55s) |

Pass bar met for all 3 modules.

**One environmental retry, not a regression:** the first `:kettle-model:test` run on the head worktree failed at `compileTestKotlin` with `Unresolved reference 'util'` / `Cannot access class 'dev.kettle.util.NonEmptyString'` while 5 Gradle daemons + 2 Kotlin daemon versions were resolving dependencies simultaneously across 2 worktrees (`vm.loadavg` 1-min average peaked at 19, free pages dropped to ~21MB). Re-running `:kettle-model:test` alone immediately after on the same head worktree, with load back down to ~12, succeeded in 7s with zero code changes — confirming the first failure was build-tool-daemon contention under memory pressure, not a real compile break. Logged per `transient-build-failure-triage`.

### Warning counts (`clean compileKotlin compileTestKotlin`, `grep -c '^w: '`)

| Module | Base | Head | Head <= Base? |
|---|---|---|---|
| kettle-model | 48 | 48 | yes (equal) |
| kettle-mapper | 6 | 6 | yes (equal) |
| kettle-tasty-emitter | 71 | 70 | yes (lower) |

### Downstream compile-only modules (head tree, `compileKotlin compileTestKotlin --rerun`)

| Module | Result |
|---|---|
| kettle-compiler-plugin | BUILD SUCCESSFUL (19s) |
| kettle-metadata-frontend | BUILD SUCCESSFUL (7s) |
| kettle-consumer | BUILD SUCCESSFUL (3s) |
| kettle-testkit | BUILD SUCCESSFUL (10s) |
| kettle-gradle-plugin | BUILD SUCCESSFUL (11s) |

All 5 green on head; no base-tree comparison needed since none regressed.

### Criterion greps (against PHASE_HEAD committed content, `git show`)

- **C1** (`Scala3Tree.kt`): `^sealed class Scala3TypeRef` count = 1; `data class Scala3TypeRef(` count = 0; `^    data class (TopLevel|TypeParam|Nested|Alias)\(` count = 4. **PASS.**
- **C2**: no literal `init {` anywhere in the `Scala3TypeRef` declaration body (lines 42-254; the one `init {}` substring hit at line 99 is inside a KDoc comment describing the OLD removed shape, not code). The 4 R1-R4 `require(...)` calls are at lines 150/153/157/160, each exactly once, all inside `operator fun invoke` (starts line 141). **PASS.**
- **C3**: `git show $PHASE_BASE:<pickler> | grep -c packageName!!` = 5; `git show $PHASE_HEAD:<pickler> | grep -c packageName!!` = 0. **PASS.**
- **C5**: see "Criterion 5 — CORRECTED" above. **PASS** (on the corrected check: 0 hits among Phase 125's own 9 commits).

### Residual flat-factory callers (`git grep -n 'Scala3TypeRef(' $PHASE_HEAD -- '*/src/main/*.kt'`)

| Class of hit | Files / count | Disposition |
|---|---|---|
| kettle-mapper factory sites | `ClassDefMapping.kt` (1), `CompanionSynthesis.kt` (6), `NestedClassRouting.kt` (3), `Scala3TypeMapping.kt` (~16) | By design — `pkg: NonEmptyString?` stays nullable upstream; see deferred-items.md (a) |
| `RuntimeBackingSpecBuilders.kt` (off-limits per criterion 5) | 3 sites (lines 497, 499, 568) | Deferred alongside the `emitter/classfile/` ASM migration per decisions; see deferred-items.md (a) |
| Pickler factory site, nullable `Scala3ObjectDef.packageName` | `Scala3TreePickler.kt:859` (`standaloneOwner`) | Deliberately kept on the flat factory per 125-03's own decision — `Scala3ObjectDef.packageName` is nullable |
| `selfRef()` extension's second arm | `Scala3TreePickler.kt:1328` | By design — `Scala3ClassDef.packageName` is also nullable; the flat factory is the correct tool here too |
| Comment/KDoc, not code | `Scala3TreePickler.kt:854`, `Scala3TypeMapping.kt:194` | Not a real call site |
| Sealed subtype's own superclass-constructor syntax | `Scala3Tree.kt:60,70,82,100` (`: Scala3TypeRef()`, `: Scala3TypeRef(), PackageRooted`) | Not a factory call at all — Kotlin inheritance syntax for the 4 subtypes extending their sealed base; matched only because the grep pattern is a substring match |

No hit falls outside these 6 known categories. No new finding.

### Cleanup

`git worktree remove` on both trees; `git worktree list` shows only the main tree afterward. `git status --short | wc -l` = 2 (`.metals/`, `.openidea/` — both untracked IDE scratch, not real foreign-dirty files). **This is a full resolution, not a reduction**, of the 51-entry foreign-dirty footprint Plan 01 disclosed: the entire concurrent ASM-migration session's work has since been merged and committed (with the user's explicit mid-session authorization), not merely shrunk.

