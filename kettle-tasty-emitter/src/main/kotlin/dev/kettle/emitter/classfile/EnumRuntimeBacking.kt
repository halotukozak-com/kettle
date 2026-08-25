package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.EnumRuntimeBacking.pushInt
import dev.kettle.emitter.classfile.EnumRuntimeBacking.throwIndexOutOfBounds
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Generates real, executable JVM bytecode for the Scala 3 enum runtime protocol: the module class
 * (`Color$` — `MODULE$`, case-aliasing static fields, `values`/`valueOf`/`fromOrdinal`/`ordinal`+bridge)
 * and augmentation of kotlinc's own root class (`Color` — `canEqual`/`productArity`/`productElement`/
 * `productPrefix`).
 *
 * Mirrors [CaseClassRuntimeBacking]'s structure (04-11); every shape here is measured from real scalac
 * 3.3.8 output — see 04-12-PLAN.md `<measured_facts>`. This is a third ASM-importing file (beyond
 * [ClassFileEditor] and [CaseClassRuntimeBacking]) for the identical reason: method BODIES for a
 * branching runtime protocol need `Type`/`Opcodes` directly, not just the declaration-level `Emitter`
 * surface [ClassFileEditor] exposes.
 *
 * [pushInt]/[throwIndexOutOfBounds] below are DELIBERATE, COMMENTED duplicates of the identically-named
 * private helpers in [CaseClassRuntimeBacking] (04-11) rather than a factored-out shared file — this
 * plan's own `<read_first>` note explicitly allows either approach, and `04-12-PLAN.md`'s
 * `files_modified` list does not include `CaseClassRuntimeBacking.kt`, so duplication (not a shared-file
 * refactor of a file this plan does not touch) is the one that stays in scope. Keep these two runtime
 * backing files independently readable per-requirement, matching 04-11's own file-per-plan pattern.
 *
 * Deliberately NOT emitted on the root class, and why (do not "complete" this inventory without new
 * measured evidence):
 *  - `ordinal`/`equals`/`hashCode` on the ROOT class: these are final, inherited from `java.lang.Enum`,
 *    and a final inherited method DOES satisfy an interface's abstract method under normal JVM interface
 *    dispatch (04-12-PLAN.md `<measured_facts>` — the same mechanism every `java.lang.Enum` subclass in
 *    existence uses to satisfy `Comparable<T>`'s abstract `compareTo` via `Enum`'s own final
 *    `compareTo`). No bridge is needed for `ordinal()`/`equals()`/`hashCode()` to satisfy
 *    `scala.reflect.Enum`/`scala.Equals`'s abstract requirements.
 *  - `toString`/`values`/`valueOf` on the ROOT class: kotlinc's own versions are already correct for a
 *    Scala consumer and [ClassFileEditor.Emitter.method] silently skips already-declared members anyway.
 *  - `productArity`/`productElement` are constant (always `0`) / always-throwing: this plan covers only
 *    PARAMETERLESS enums (`enum class Color { RED, GREEN, BLUE }`, the only shape 04-09's frozen
 *    `RuntimeContract` measures). `Scala3EnumCase` (`kettle-model/.../Scala3Tree.kt`) carries no
 *    per-case constructor-argument data as of 04-02/04-10, so there is nothing to vary per case — a
 *    future plan closing PARAMETERIZED-enum runtime execution (`enum class Planet(val mass: Double)`,
 *    already typecheck-tested by 04-08 but never executed) must extend `RuntimeBackingSpec`'s `ENUM`
 *    variant with accessor data before this method can do anything richer.
 *  - `productPrefix` IS overridden, deliberately: `scala.Product`'s DEFAULT `productPrefix` returns the
 *    empty string, not the case name — leaving it unoverridden would silently produce the wrong value
 *    rather than fail to compile (flagged by plan review as a real, easy-to-miss gap). It delegates to
 *    `java.lang.Enum`'s own real, final `name()`, which already carries the exact `RED`/`GREEN`/`BLUE`
 *    spelling (04-02 Decision A).
 */
internal object EnumRuntimeBacking {
    private const val MIRROR_SUM_INTERNAL_NAME = "scala/deriving/Mirror\$Sum"
    private const val SERIALIZABLE_INTERNAL_NAME = "java/io/Serializable"
    private const val PRODUCT_INTERNAL_NAME = "scala/Product"
    private const val SCALA_ENUM_INTERNAL_NAME = "scala/reflect/Enum"
    private const val JAVA_LANG_ENUM_INTERNAL_NAME = "java/lang/Enum"

    /** What [apply] produced. */
    sealed interface EnumBackingResult {
        /** [rootBytes] is the augmented root class; [moduleBytes] is the freshly built module class. */
        data class Backed(
            val rootBytes: ByteArray,
            val moduleBytes: ByteArray,
        ) : EnumBackingResult

        /** [reason] is a human-readable explanation, safe to print in a build log. */
        data class Skipped(
            val reason: String,
        ) : EnumBackingResult
    }

    // ---- shared bytecode-shape helpers, duplicated from CaseClassRuntimeBacking — see file KDoc ----

    /** LDCs a small int constant onto the stack. */
    private fun MethodVisitor.pushInt(value: Int) {
        visitLdcInsn(value)
    }

    /** The shared IOOBE block: `NEW ...; DUP; ILOAD indexSlot; Integer.toString; <init>(String); ATHROW`. */
    private fun MethodVisitor.throwIndexOutOfBounds(indexSlot: Int) {
        visitTypeInsn(Opcodes.NEW, "java/lang/IndexOutOfBoundsException")
        visitInsn(Opcodes.DUP)
        visitVarInsn(Opcodes.ILOAD, indexSlot)
        visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "toString", "(I)Ljava/lang/String;", false)
        visitMethodInsn(
            Opcodes.INVOKESPECIAL,
            "java/lang/IndexOutOfBoundsException",
            "<init>",
            "(Ljava/lang/String;)V",
            false,
        )
        visitInsn(Opcodes.ATHROW)
    }

    // ---- Task 1: the Color$ module class ----

    /**
     * Builds the module class (`Color$`) from [spec]: `MODULE$` (from [ClassFileEditor.moduleClass]),
     * case-aliasing static fields (one per `spec.entryNames`, assigned in `<clinit>` right after
     * `MODULE$` via [ClassFileEditor.Emitter.appendToClinit]), and
     * `values`/`valueOf`/`fromOrdinal`/`ordinal`+bridge. [rootDescriptor] is passed in rather than
     * derived here, for the same reason [CaseClassRuntimeBacking.moduleClass] takes `ctorDescriptor`:
     * [apply] computes it from kotlinc's REAL class, and both halves must agree byte for byte.
     */
    fun moduleClass(
        spec: RuntimeBackingSpec,
        rootDescriptor: String,
    ): ByteArray {
        val root = Type.getType(rootDescriptor).internalName
        val module = spec.moduleInternalName
        val entryNames = spec.entryNames
        val arrayDescriptor = "[$rootDescriptor"

        return ClassFileEditor.moduleClass(
            module,
            listOf(MIRROR_SUM_INTERNAL_NAME, SERIALIZABLE_INTERNAL_NAME),
        ) {
            entryNames.forEach { name ->
                field(name, rootDescriptor, Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL)
            }

            // Aliases MODULE$'s case fields onto kotlinc's OWN real, already-constructed enum constants —
            // there is nothing for Kettle to construct, only to copy a reference.
            appendToClinit {
                entryNames.forEach { name ->
                    visitFieldInsn(Opcodes.GETSTATIC, root, name, rootDescriptor)
                    visitFieldInsn(Opcodes.PUTSTATIC, module, name, rootDescriptor)
                }
            }

            method("values", "()$arrayDescriptor") {
                pushInt(entryNames.size)
                visitTypeInsn(Opcodes.ANEWARRAY, root)
                entryNames.forEachIndexed { index, name ->
                    visitInsn(Opcodes.DUP)
                    pushInt(index)
                    visitFieldInsn(Opcodes.GETSTATIC, module, name, rootDescriptor)
                    visitInsn(Opcodes.AASTORE)
                }
                visitInsn(Opcodes.ARETURN)
            }

            // Delegates straight to kotlinc's OWN Enum.valueOf-backed static, which already throws the
            // right IllegalArgumentException for an unknown name — no Kettle-added catch.
            method("valueOf", "(Ljava/lang/String;)$rootDescriptor") {
                visitVarInsn(Opcodes.ALOAD, 1)
                visitMethodInsn(Opcodes.INVOKESTATIC, root, "valueOf", "(Ljava/lang/String;)$rootDescriptor", false)
                visitInsn(Opcodes.ARETURN)
            }

            // Array index-out-of-bounds from AALOAD is exactly IndexOutOfBoundsException (a superclass of
            // ArrayIndexOutOfBoundsException) — no manual bounds check needed.
            method("fromOrdinal", "(I)$rootDescriptor") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, module, "values", "()$arrayDescriptor", false)
                visitVarInsn(Opcodes.ILOAD, 1)
                visitInsn(Opcodes.AALOAD)
                visitInsn(Opcodes.ARETURN)
            }

            method("ordinal", "($rootDescriptor)I") {
                visitVarInsn(Opcodes.ALOAD, 1)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, root, "ordinal", "()I", false)
                visitInsn(Opcodes.IRETURN)
            }

            // The bridge is not optional — same reasoning as CaseClassRuntimeBacking's fromProduct bridge:
            // a Mirror.Sum-typed consumer resolves against the erased scala/deriving/Mirror$Sum method.
            method(
                "ordinal",
                "(Ljava/lang/Object;)I",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_BRIDGE or Opcodes.ACC_SYNTHETIC,
            ) {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitTypeInsn(Opcodes.CHECKCAST, root)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, module, "ordinal", "($rootDescriptor)I", false)
                visitInsn(Opcodes.IRETURN)
            }
        }
    }

    // ---- Task 2: augmenting kotlinc's root class ----

    /** name -> true for every declared static field of the root's own descriptor, gathered without visiting code. */
    private fun readEntryFieldNames(
        rootClassBytes: ByteArray,
        rootDescriptor: String,
    ): Set<String> {
        val found = mutableSetOf<String>()
        ClassReader(rootClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    if (descriptor == rootDescriptor) found += name
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real `Color.class`) with the Scala 3 enum protocol described
     * by [spec], and builds the companion module class alongside it.
     *
     * Resolves each `spec.entryNames[i]` to a real declared static field of the root's own descriptor
     * (`"L" + spec.rootInternalName + ";"`) — mirrors [CaseClassRuntimeBacking.apply]'s descriptor safety
     * rule: never trusts the sidecar blindly. Missing -> [EnumBackingResult.Skipped].
     */
    fun apply(
        spec: RuntimeBackingSpec,
        rootClassBytes: ByteArray,
    ): EnumBackingResult {
        val root = spec.rootInternalName
        val rootDescriptor = "L$root;"
        val declaredEntryFields = readEntryFieldNames(rootClassBytes, rootDescriptor)

        for (name in spec.entryNames) {
            if (name !in declaredEntryFields) {
                return EnumBackingResult.Skipped(
                    "kettle: $root has no enum constant '$name'; runtime backing skipped",
                )
            }
        }

        val augmentedRoot =
            ClassFileEditor.augment(
                rootClassBytes,
                addInterfaces = listOf(PRODUCT_INTERNAL_NAME, SCALA_ENUM_INTERNAL_NAME),
            ) {
                method("canEqual", "(Ljava/lang/Object;)Z") {
                    visitVarInsn(Opcodes.ALOAD, 1)
                    visitTypeInsn(Opcodes.INSTANCEOF, root)
                    visitInsn(Opcodes.IRETURN)
                }

                method("productArity", "()I") {
                    pushInt(0)
                    visitInsn(Opcodes.IRETURN)
                }

                // Every call throws — arity is always 0 for the parameterless enums this plan covers (see
                // file KDoc).
                method("productElement", "(I)Ljava/lang/Object;") {
                    throwIndexOutOfBounds(indexSlot = 1)
                }

                method("productPrefix", "()Ljava/lang/String;") {
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitMethodInsn(
                        Opcodes.INVOKEVIRTUAL,
                        JAVA_LANG_ENUM_INTERNAL_NAME,
                        "name",
                        "()Ljava/lang/String;",
                        false,
                    )
                    visitInsn(Opcodes.ARETURN)
                }
            }

        val moduleBytes = moduleClass(spec, rootDescriptor)
        return EnumBackingResult.Backed(augmentedRoot, moduleBytes)
    }
}
