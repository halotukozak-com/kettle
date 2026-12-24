package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.EnumRuntimeBacking.pushInt
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor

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
    private val MIRROR_SUM_INTERNAL_NAME = JvmInternalName($$"scala/deriving/Mirror$Sum")
    private val SCALA_ENUM_INTERNAL_NAME = JvmInternalName("scala/reflect/Enum")
    private val JAVA_LANG_ENUM_INTERNAL_NAME = JvmInternalName("java/lang/Enum")

    /** [apply]'s payload. [rootBytes] is the augmented root class; [moduleBytes] is the freshly built
     *  module class. */
    class Applied(
        val rootBytes: ByteArray,
        val moduleBytes: ByteArray,
        val skippedForwarders: List<String> = [],
        val extraClasses: Map<JvmInternalName, ByteArray> = emptyMap(),
        val refusedReifiedHosts: List<RuntimeBackingPass.RefusedReifiedHost> = [],
    )

    // ---- shared bytecode-shape helpers, duplicated from CaseClassRuntimeBacking — see file KDoc ----

    /** LDCs a small int constant onto the stack. */
    private fun MethodVisitor.pushInt(value: Int) {
        visitLdcInsn(value)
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
        spec: RuntimeBackingSpec.EnumClass,
        rootDescriptor: Descriptor,
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
        skippedForwarders: MutableList<String> = [],
    ): ByteArray {
        val root = Type.getType(rootDescriptor).internalName
        val module =
            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
            @Suppress("ForbiddenMethodCall")
            requireNotNull(spec.moduleInternalName) { "$root: an EnumClass spec always has a module" }
        val entryNames = spec.entryNames
        val arrayDescriptor = Descriptor("[$rootDescriptor")
        val hostShapes = mutableMapOf<JvmInternalName, ClassMemberTable?>()

        fun shapeOf(host: JvmInternalName): ClassMemberTable? = hostShapes.getOrPut(host) {
            hostClassBytes(host)?.let { ClassMemberTable.read(it) }
        }

        return ClassFileEditor.moduleClass(
            module,
            [MIRROR_SUM_INTERNAL_NAME, JvmTypes.SERIALIZABLE],
        ) {
            for (name in entryNames) {
                field(name, rootDescriptor, AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL)
            }

            // Aliases MODULE$'s case fields onto kotlinc's OWN real, already-constructed enum constants —
            // there is nothing for Kettle to construct, only to copy a reference.
            appendToClinit {
                for (name in entryNames) {
                    visitFieldInsn(Opcode.GETSTATIC, root, name, rootDescriptor)
                    visitFieldInsn(Opcode.PUTSTATIC, module, name, rootDescriptor)
                }
            }

            valuesMethod(entryNames, module, root, rootDescriptor, arrayDescriptor)
            valueOfMethod(root, rootDescriptor)
            fromOrdinalMethod(module, rootDescriptor, arrayDescriptor)
            ordinalMethods(module, root, rootDescriptor)
            facadeForwarders(spec.facade, module, ::shapeOf, skippedForwarders)
            defaultForwarders(spec.facade, hostClassBytes, skippedForwarders)
            operatorAliasForwarders(spec.facade, hostClassBytes, skippedForwarders)
            fieldForwarders(spec.facade, hostClassBytes, skippedForwarders)
        }
    }

    private fun ClassFileEditor.Emitter.valuesMethod(
        entryNames: List<NonEmptyString>,
        module: JvmInternalName,
        root: JvmInternalName,
        rootDescriptor: Descriptor,
        arrayDescriptor: Descriptor,
    ) {
        method(NES("values"), arrayDescriptor.asNoArgMethodDescriptor()) {
            pushInt(entryNames.size)
            visitTypeInsn(Opcode.ANEWARRAY, root)
            entryNames.forEachIndexed { index, name ->
                visitInsn(Opcode.DUP)
                pushInt(index)
                visitFieldInsn(Opcode.GETSTATIC, module, name, rootDescriptor)
                visitInsn(Opcode.AASTORE)
            }
            visitInsn(Opcode.ARETURN)
        }
    }

    private fun ClassFileEditor.Emitter.valueOfMethod(root: JvmInternalName, rootDescriptor: Descriptor) {
        // Delegates straight to kotlinc's OWN Enum.valueOf-backed static, which already throws the
        // right IllegalArgumentException for an unknown name — no Kettle-added catch.
        method(ScalaRuntimeMemberNames.VALUE_OF, Descriptor("(Ljava/lang/String;)$rootDescriptor")) {
            visitVarInsn(Opcode.ALOAD, 1)
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                root,
                ScalaRuntimeMemberNames.VALUE_OF,
                Descriptor("(Ljava/lang/String;)$rootDescriptor"),
                false,
            )
            visitInsn(Opcode.ARETURN)
        }
    }

    private fun ClassFileEditor.Emitter.fromOrdinalMethod(
        module: JvmInternalName,
        rootDescriptor: Descriptor,
        arrayDescriptor: Descriptor,
    ) {
        // Array index-out-of-bounds from AALOAD is exactly IndexOutOfBoundsException (a superclass of
        // ArrayIndexOutOfBoundsException) — no manual bounds check needed.
        method(NES("fromOrdinal"), Descriptor("(I)$rootDescriptor")) {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                module,
                NES("values"),
                arrayDescriptor.asNoArgMethodDescriptor(),
                false,
            )
            visitVarInsn(Opcode.ILOAD, 1)
            visitInsn(Opcode.AALOAD)
            visitInsn(Opcode.ARETURN)
        }
    }

    private fun ClassFileEditor.Emitter.ordinalMethods(
        module: JvmInternalName,
        root: JvmInternalName,
        rootDescriptor: Descriptor,
    ) {
        method(ScalaRuntimeMemberNames.ORDINAL, Descriptor("($rootDescriptor)I")) {
            visitVarInsn(Opcode.ALOAD, 1)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                root,
                ScalaRuntimeMemberNames.ORDINAL,
                JvmNames.NO_ARG_INT_DESCRIPTOR,
                false,
            )
            visitInsn(Opcode.IRETURN)
        }

        // The bridge is not optional — same reasoning as CaseClassRuntimeBacking's fromProduct bridge:
        // a Mirror.Sum-typed consumer resolves against the erased scala/deriving/Mirror$Sum method.
        method(
            ScalaRuntimeMemberNames.ORDINAL,
            JvmNames.OBJECT_TO_INT_DESCRIPTOR,
            access = AccessFlag.PUBLIC or AccessFlag.BRIDGE or AccessFlag.SYNTHETIC,
        ) {
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ALOAD, 1)
            visitTypeInsn(Opcode.CHECKCAST, root)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                module,
                ScalaRuntimeMemberNames.ORDINAL,
                Descriptor("($rootDescriptor)I"),
                false,
            )
            visitInsn(Opcode.IRETURN)
        }
    }

    // ---- Task 2: augmenting kotlinc's root class ----

    /** name -> true for every declared static field of the root's own descriptor, built via the shared
     *  `readDeclaredMembers` walker. */
    private fun readEntryFieldNames(rootClassBytes: ByteArray, rootDescriptor: Descriptor): Set<NonEmptyString> =
        buildSet {
            ClassReader(rootClassBytes).visit(
                onField = { _, name, descriptor ->
                    if (descriptor == rootDescriptor) this += name
                },
            )
        }

    /** Adds the enum's public property accessors through the plain-class accessor backing; an enum none of
     *  whose properties resolve keeps [rootBytes] unchanged. */
    private fun withPropertyAccessors(spec: RuntimeBackingSpec.EnumClass, rootBytes: ByteArray): ByteArray {
        if (spec.accessors.isEmpty()) return rootBytes
        val plain = RuntimeBackingSpec.PlainAccessors(
            rootInternalName = spec.rootInternalName,
            moduleInternalName = null,
            simpleName = spec.simpleName,
            accessors = spec.accessors,
        )
        return when (val result = PlainAccessorRuntimeBacking.apply(plain, rootBytes)) {
            is BackingResult.Backed -> result.value
            is BackingResult.Skipped -> rootBytes
        }
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real `Color.class`) with the Scala 3 enum protocol described
     * by [spec], and builds the companion module class alongside it.
     *
     * Resolves each `spec.entryNames[i]` to a real declared static field of the root's own descriptor
     * (`"L" + spec.rootInternalName + ";"`) — mirrors [CaseClassRuntimeBacking.apply]'s descriptor safety
     * rule: never trusts the sidecar blindly. Missing -> [BackingResult.Skipped].
     */
    fun apply(
        spec: RuntimeBackingSpec.EnumClass,
        rootClassBytes: ByteArray,
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
    ): BackingResult<Applied> {
        val root = spec.rootInternalName
        val rootDescriptor = root.asDescriptor()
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
            addInterfaces = [JvmTypes.SCALA_PRODUCT, SCALA_ENUM_INTERNAL_NAME],
        ) {
            rootProtocolMethods(root)
        }

        val rootBytes = withPropertyAccessors(spec, augmentedRoot)
        val skippedForwarders = mutableListOf<String>()
        val baseModule = moduleClass(spec, rootDescriptor, hostClassBytes, skippedForwarders)
        val module = ModuleFacadeRuntimeBacking
            .addSuspendAndBridgeMembers(baseModule, spec, spec.facade, externalClassBytes, hostClassBytes)
        return BackingResult.Backed(
            Applied(
                rootBytes,
                module.moduleBytes,
                skippedForwarders + module.skippedMembers,
                module.extraClasses,
                module.refusedReifiedHosts,
            ),
        )
    }

    private fun ClassFileEditor.Emitter.rootProtocolMethods(root: JvmInternalName) {
        method(NES("canEqual"), JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR) {
            visitVarInsn(Opcode.ALOAD, 1)
            visitTypeInsn(Opcode.INSTANCEOF, root)
            visitInsn(Opcode.IRETURN)
        }

        method(NES("productArity"), JvmNames.NO_ARG_INT_DESCRIPTOR) {
            pushInt(0)
            visitInsn(Opcode.IRETURN)
        }

        // Every call throws — arity is always 0 for the parameterless enums this covers (see file
        // KDoc).
        method(ScalaRuntimeMemberNames.PRODUCT_ELEMENT, JvmNames.INT_TO_OBJECT_DESCRIPTOR) {
            throwIndexOutOfBounds(indexSlot = 1)
        }

        method(NES("productPrefix"), JvmNames.NO_ARG_STRING_DESCRIPTOR) {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JAVA_LANG_ENUM_INTERNAL_NAME,
                NES("name"),
                JvmNames.NO_ARG_STRING_DESCRIPTOR,
                false,
            )
            visitInsn(Opcode.ARETURN)
        }
    }
}
