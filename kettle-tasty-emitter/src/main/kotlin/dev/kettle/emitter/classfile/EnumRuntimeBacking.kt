package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.EnumRuntimeBacking.pushInt
import dev.kettle.emitter.classfile.EnumRuntimeBacking.throwIndexOutOfBounds
import dev.kettle.util.Name
import org.objectweb.asm.ClassReader
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Generates real, executable JVM bytecode for the Scala 3 enum runtime protocol: the module class
 * (`Color$` -- `MODULE$`, case-aliasing static fields, `values`/`valueOf`/`fromOrdinal`/`ordinal`+bridge)
 * and augmentation of kotlinc's own root class (`canEqual`/`productArity`/`productElement`/`productPrefix`).
 * Mirrors [CaseClassRuntimeBacking]'s structure; every shape here is measured from real scalac output.
 * [pushInt]/[throwIndexOutOfBounds] are deliberate duplicates of [CaseClassRuntimeBacking]'s identically
 * named helpers, not a shared file -- independent readability was judged worth the duplication.
 *
 * Deliberately NOT emitted on the root class (do not "complete" this inventory without new measured
 * evidence): `ordinal`/`equals`/`hashCode` are already final on `java.lang.Enum`, satisfying
 * `scala.reflect.Enum`'s abstract requirements via ordinary interface dispatch; `toString`/`values`/
 * `valueOf` are already correct on kotlinc's root; `productArity`/`productElement` stay constant/throwing
 * because `Scala3EnumCase` carries no per-case constructor data (a parameterized enum needs its own
 * `RuntimeBackingSpec` work first). `productPrefix` IS overridden -- `scala.Product`'s default returns
 * `""`, not the case name.
 */
internal object EnumRuntimeBacking {
    private val MIRROR_SUM_INTERNAL_NAME = Name($$"scala/deriving/Mirror$Sum")
    private val SERIALIZABLE_INTERNAL_NAME = Name("java/io/Serializable")
    private val PRODUCT_INTERNAL_NAME = Name("scala/Product")
    private val SCALA_ENUM_INTERNAL_NAME = Name("scala/reflect/Enum")
    private val JAVA_LANG_ENUM_INTERNAL_NAME = Name("java/lang/Enum")

    /** [apply]'s payload. [rootBytes] is the augmented root class; [moduleBytes] is the freshly built
     *  module class. */
    class Applied(val rootBytes: ByteArray, val moduleBytes: ByteArray)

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
    fun moduleClass(spec: RuntimeBackingSpec.EnumClass, rootDescriptor: String): ByteArray {
        val root = Type.getType(rootDescriptor).internalName
        val module = requireNotNull(spec.moduleInternalName) { "$root: an EnumClass spec always has a module" }
        val entryNames = spec.entryNames
        val arrayDescriptor = "[$rootDescriptor"

        return ClassFileEditor.moduleClass(
            module,
            [MIRROR_SUM_INTERNAL_NAME, SERIALIZABLE_INTERNAL_NAME],
        ) {
            for (name in entryNames) {
                field(Name(name), Name(rootDescriptor), Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL)
            }

            // Aliases MODULE$'s case fields onto kotlinc's OWN real, already-constructed enum constants —
            // there is nothing for Kettle to construct, only to copy a reference.
            appendToClinit {
                for (name in entryNames) {
                    visitFieldInsn(Opcodes.GETSTATIC, root, name, rootDescriptor)
                    visitFieldInsn(Opcodes.PUTSTATIC, module.toString(), name, rootDescriptor)
                }
            }

            method(Name("values"), Name("()$arrayDescriptor")) {
                pushInt(entryNames.size)
                visitTypeInsn(Opcodes.ANEWARRAY, root)
                entryNames.forEachIndexed { index, name ->
                    visitInsn(Opcodes.DUP)
                    pushInt(index)
                    visitFieldInsn(Opcodes.GETSTATIC, module.toString(), name, rootDescriptor)
                    visitInsn(Opcodes.AASTORE)
                }
                visitInsn(Opcodes.ARETURN)
            }

            // Delegates straight to kotlinc's OWN Enum.valueOf-backed static, which already throws the
            // right IllegalArgumentException for an unknown name — no Kettle-added catch.
            method(Name("valueOf"), Name("(Ljava/lang/String;)$rootDescriptor")) {
                visitVarInsn(Opcodes.ALOAD, 1)
                visitMethodInsn(Opcodes.INVOKESTATIC, root, "valueOf", "(Ljava/lang/String;)$rootDescriptor", false)
                visitInsn(Opcodes.ARETURN)
            }

            // Array index-out-of-bounds from AALOAD is exactly IndexOutOfBoundsException (a superclass of
            // ArrayIndexOutOfBoundsException) — no manual bounds check needed.
            method(Name("fromOrdinal"), Name("(I)$rootDescriptor")) {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, module.toString(), "values", "()$arrayDescriptor", false)
                visitVarInsn(Opcodes.ILOAD, 1)
                visitInsn(Opcodes.AALOAD)
                visitInsn(Opcodes.ARETURN)
            }

            method(Name("ordinal"), Name("($rootDescriptor)I")) {
                visitVarInsn(Opcodes.ALOAD, 1)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, root, "ordinal", "()I", false)
                visitInsn(Opcodes.IRETURN)
            }

            // The bridge is not optional — same reasoning as CaseClassRuntimeBacking's fromProduct bridge:
            // a Mirror.Sum-typed consumer resolves against the erased scala/deriving/Mirror$Sum method.
            method(
                Name("ordinal"),
                Name("(Ljava/lang/Object;)I"),
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_BRIDGE or Opcodes.ACC_SYNTHETIC,
            ) {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitTypeInsn(Opcodes.CHECKCAST, root)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, module.toString(), "ordinal", "($rootDescriptor)I", false)
                visitInsn(Opcodes.IRETURN)
            }
        }
    }

    // ---- Task 2: augmenting kotlinc's root class ----

    /** name -> true for every declared static field of the root's own descriptor, built via the shared
     *  [readDeclaredMembers] walker. */
    private fun readEntryFieldNames(rootClassBytes: ByteArray, rootDescriptor: Name): Set<String> = buildSet {
        readDeclaredMembers(
            ClassReader(rootClassBytes),
            onField = { _, name, descriptor -> if (descriptor == rootDescriptor) this += name.toString() },
        )
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real `Color.class`) with the Scala 3 enum protocol described
     * by [spec], and builds the companion module class alongside it.
     *
     * Resolves each `spec.entryNames[i]` to a real declared static field of the root's own descriptor
     * (`"L" + spec.rootInternalName + ";"`) — mirrors [CaseClassRuntimeBacking.apply]'s descriptor safety
     * rule: never trusts the sidecar blindly. Missing -> [BackingResult.Skipped].
     */
    fun apply(spec: RuntimeBackingSpec.EnumClass, rootClassBytes: ByteArray): BackingResult<Applied> {
        val root = spec.rootInternalName
        val rootDescriptor = Name("L$root;")
        val declaredEntryFields = readEntryFieldNames(rootClassBytes, rootDescriptor)

        for (name in spec.entryNames) {
            if (name !in declaredEntryFields) {
                return BackingResult.Skipped(
                    "kettle: $root has no enum constant '$name'; runtime backing skipped",
                )
            }
        }

        val augmentedRoot = ClassFileEditor.augment(
            rootClassBytes,
            addInterfaces = [PRODUCT_INTERNAL_NAME, SCALA_ENUM_INTERNAL_NAME],
        ) {
            method(Name("canEqual"), Name("(Ljava/lang/Object;)Z")) {
                visitVarInsn(Opcodes.ALOAD, 1)
                visitTypeInsn(Opcodes.INSTANCEOF, root.toString())
                visitInsn(Opcodes.IRETURN)
            }

            method(Name("productArity"), Name("()I")) {
                pushInt(0)
                visitInsn(Opcodes.IRETURN)
            }

            // Every call throws — arity is always 0 for the parameterless enums this covers (see file
            // KDoc).
            method(Name("productElement"), Name("(I)Ljava/lang/Object;")) {
                throwIndexOutOfBounds(indexSlot = 1)
            }

            method(Name("productPrefix"), Name("()Ljava/lang/String;")) {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    JAVA_LANG_ENUM_INTERNAL_NAME.toString(),
                    "name",
                    "()Ljava/lang/String;",
                    false,
                )
                visitInsn(Opcodes.ARETURN)
            }
        }

        val moduleBytes = moduleClass(spec, rootDescriptor.toString())
        return BackingResult.Backed(Applied(augmentedRoot, moduleBytes))
    }
}
