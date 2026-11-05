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

