package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.CaseClassRuntimeBacking.constructFromSuppliedAndFields
import halotukozak.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.CtorDefaultForwarderRuntimeBacking.emitApplyBody
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.plus
import org.objectweb.asm.Label

/**
 * Generates real, executable JVM bytecode for the Scala 3 case-class runtime protocol: the module class
 * (`Point$` -- `MODULE$`, `apply`/`unapply`/`toString`/`fromProduct`+bridge) and augmentation of kotlinc's
 * own root class (`copy`/`canEqual`/`productArity`/`productElement`/...). Every shape is measured verbatim
 * from real scalac output; this is a second ASM-importing file (beyond [ClassFileEditor]) because method
 * bodies for a branching protocol need `Type`/`Label`/`Opcode` directly.
 *
 * `copy` gets one `copy$default$N` getter per constructor parameter, returning the receiver's own field, so Scala
 * can omit or name any `copy` argument. The reduced `copy` overloads ([RuntimeBackingSpec.CopyOverload], see
 * [constructFromSuppliedAndFields]) remain for the call shapes they already serve.
 *
 * Deliberately NOT emitted (do not "complete" this without new measured evidence): `equals`/`hashCode`/
 * `toString` on the root -- kotlinc's data-class versions are already correct. Static forwarders
 * (`Point.apply`/etc.) -- measured that real consumers reach these only through `Point$.MODULE$`.
 */
internal object CaseClassRuntimeBacking {
    private val MIRROR_PRODUCT_INTERNAL_NAME = JvmInternalName($$"scala/deriving/Mirror$Product")
    private val BOXES_RUNTIME_INTERNAL_NAME = JvmInternalName("scala/runtime/BoxesRunTime")

    /**
     * [apply]'s payload. [rootBytes] is the augmented root class; [moduleBytes] is the freshly built module
     * class. [skippedForwarders] names every companion-method forwarder that was NOT emitted — empty for a
     * case class with no companion, or one declaring nothing beyond the synthesized `apply`/`unapply`.
     */
    class Applied(
        val rootBytes: ByteArray,
        val moduleBytes: ByteArray,
        val skippedForwarders: List<String> = [],
        val extraClasses: Map<JvmInternalName, ByteArray> = emptyMap(),
        val refusedReifiedHosts: List<RuntimeBackingPass.RefusedReifiedHost> = [],
    )

    // ---- shared bytecode-shape helpers ----

    private fun MethodVisitor.pushInt(value: Int) {
        visitLdcInsn(value)
    }

    /** Unboxes a boxed `Object` on the stack to primitive [descriptor], or `CHECKCAST`s for a reference type. */
    private fun MethodVisitor.unbox(descriptor: Descriptor) = when (
        val unboxMethod = JvmDescriptors.boxesRunTimeUnboxMethod(descriptor)
    ) {
        null -> visitTypeInsn(Opcode.CHECKCAST, Type.getType(descriptor))

        else -> {
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                BOXES_RUNTIME_INTERNAL_NAME,
                unboxMethod,
                Descriptor("(Ljava/lang/Object;)$descriptor"),
                false,
            )
        }
    }

    /** Boxes a primitive on the stack per [descriptor] into its wrapper type; a no-op for reference types. */
    private fun MethodVisitor.box(descriptor: Descriptor) {
        val boxed = JvmDescriptors.boxedInternalName(descriptor)
        if (boxed != null) {
            visitMethodInsn(Opcode.INVOKESTATIC, boxed, NES("valueOf"), Descriptor("($descriptor)L$boxed;"), false)
        }
    }

    /**
     * `GETFIELD this.<name>` reading [fieldDescriptor], then `box-impl` when the member exposes the box class
     * [memberDescriptor] instead -- a generic value class parameter, which kotlinc stores erased.
     */
    private fun MethodVisitor.loadMember(
        root: JvmInternalName,
        name: NonEmptyString,
        fieldDescriptor: Descriptor,
        memberDescriptor: Descriptor,
    ) {
        visitFieldInsn(Opcode.GETFIELD, root, name, fieldDescriptor)
        if (fieldDescriptor != memberDescriptor) {
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                Type.getType(memberDescriptor).internalName,
                NES("box-impl"),
                Descriptor("($fieldDescriptor)$memberDescriptor"),
                false,
            )
        }
    }

    /** `NEW root; DUP; <load args>; INVOKESPECIAL root.<init> ctorDescriptor; ARETURN` — shared by `apply`/`copy`. */
    private fun MethodVisitor.constructAndReturn(
        rootInternalName: JvmInternalName,
        ctorDescriptor: Descriptor,
        paramDescriptors: List<Descriptor>,
    ) {
        visitTypeInsn(Opcode.NEW, rootInternalName)
        visitInsn(Opcode.DUP)
        loadArgs(paramDescriptors, firstSlot = 1)
        visitMethodInsn(Opcode.INVOKESPECIAL, rootInternalName, CONSTRUCTOR_NAME, ctorDescriptor, false)
        visitInsn(Opcode.ARETURN)
    }

    /**
     * `NEW root; DUP; <for each ctor param: load from a local slot if its index is in [suppliedIndices],
     * else ALOAD 0 + GETFIELD this.<name>>; INVOKESPECIAL root.<init>; ARETURN` — the partial-`copy`
     * body. Local slots advance by the REAL JVM size of each SUPPLIED parameter only (a `long`/`double`
     * occupies two); an omitted parameter reads no slot, only the receiver's own field.
     */
    private fun MethodVisitor.constructFromSuppliedAndFields(
        rootInternalName: JvmInternalName,
        ctorDescriptor: Descriptor,
        accessors: List<RuntimeBackingSpec.Accessor>,
        fieldDescriptors: List<Descriptor>,
        suppliedIndices: List<Int>,
    ) {
        visitTypeInsn(Opcode.NEW, rootInternalName)
        visitInsn(Opcode.DUP)
        var slot = 1
        for ([index, accessor] in accessors.withIndex()) {
            val type = Type.getType(accessor.descriptor)
            if (index in suppliedIndices) {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
                slot += type.size
            } else {
                visitVarInsn(Opcode.ALOAD, 0)
                loadMember(rootInternalName, accessor.name, fieldDescriptors[index], accessor.descriptor)
            }
        }
        visitMethodInsn(Opcode.INVOKESPECIAL, rootInternalName, CONSTRUCTOR_NAME, ctorDescriptor, false)
        visitInsn(Opcode.ARETURN)
    }

    // ---- the Point$ module class ----

    /**
     * Builds the module class (`Point$`) from [spec]: `MODULE$` (from [ClassFileEditor.moduleClass]),
     * `apply`, `unapply`, `toString`, `fromProduct` and its erased bridge. [ctorDescriptor] is passed in
     * rather than derived here, because [apply] computes it from kotlinc's REAL field descriptors and both
     * halves must agree byte for byte.
     *
     * Also emits one forwarder method per [RuntimeBackingSpec.FacadeForwarders.forwarders] entry — a data class's OWN
     * Kotlin companion can declare methods beyond the synthesized `apply`/`unapply` (a custom `origin()`
     * factory), which `KotlinToScala3Mapper.mapDataClassCompanion` merges into this unit's TASTY companion
     * signature. [hostClassBytes] reads the real companion host's `.class` bytes for the same
     * descriptor-safety verification [ModuleFacadeRuntimeBacking] uses — a forwarder whose host is missing, or
     * does not declare the exact expected `name+descriptor`/staticness, is SKIPPED (appended to
     * [skippedForwarders]) rather than emitted as bytecode that lies. Defaults to always-skip (`{ null }`).
     */
    fun moduleClass(
        spec: RuntimeBackingSpec.CaseClass,
        ctorDescriptor: Descriptor,
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
        skippedForwarders: MutableList<String> = [],
        defaultApplies: List<RuntimeBackingSpec.CtorDefaultForwarder> = [],
    ): ByteArray {
        val root = spec.rootInternalName
        val module =
            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
            @Suppress("ForbiddenMethodCall")
            requireNotNull(spec.moduleInternalName) { "$root: a CaseClass spec always has a module" }
        val rootDesc = "L$root;"

        val hostShapes = mutableMapOf<JvmInternalName, ClassMemberTable?>()

        fun shapeOf(host: JvmInternalName): ClassMemberTable? = hostShapes.getOrPut(host) {
            hostClassBytes(host)?.let { ClassMemberTable.read(it) }
        }

        return ClassFileEditor.moduleClass(
            module,
            [MIRROR_PRODUCT_INTERNAL_NAME, JvmTypes.SERIALIZABLE],
        ) {
            applyUnapplyToStringMethods(spec, root, rootDesc, ctorDescriptor)
            reducedApplyMethods(defaultApplies, root, rootDesc)
            fromProductMethod(spec, root, rootDesc, ctorDescriptor)
            fromProductBridgeMethod(module, rootDesc)
            facadeForwarders(spec.facade?.withoutReifiedForwarders(), module, ::shapeOf, skippedForwarders)
            defaultForwarders(spec.facade, hostClassBytes, skippedForwarders)
            operatorAliasForwarders(spec.facade, hostClassBytes, skippedForwarders)
            fieldForwarders(spec.facade, hostClassBytes, skippedForwarders)
        }
    }

    private fun ClassFileEditor.Emitter.applyUnapplyToStringMethods(
        spec: RuntimeBackingSpec.CaseClass,
        root: JvmInternalName,
        rootDesc: String,
        ctorDescriptor: Descriptor,
    ) {
        val paramDescriptors = spec.accessors.map { it.descriptor }
        val applyDescriptor = paramDescriptors.asMethodDescriptor(rootDesc)

        method(ScalaRuntimeMemberNames.APPLY, applyDescriptor) {
            constructAndReturn(root, ctorDescriptor, paramDescriptors)
        }

        method(NES("unapply"), Descriptor("($rootDesc)$rootDesc")) {
            visitVarInsn(Opcode.ALOAD, 1)
            visitInsn(Opcode.ARETURN)
        }

        method(ScalaRuntimeMemberNames.TO_STRING, JvmNames.NO_ARG_STRING_DESCRIPTOR) {
            visitLdcInsn(spec.simpleName)
            visitInsn(Opcode.ARETURN)
        }
    }

    /** One reduced-arity `apply` per entry of [defaultApplies], each constructing [root] through kotlinc's marker+mask `<init>`. */
    private fun ClassFileEditor.Emitter.reducedApplyMethods(
        defaultApplies: List<RuntimeBackingSpec.CtorDefaultForwarder>,
        root: JvmInternalName,
        rootDesc: String,
    ) {
        for (forwarder in defaultApplies) {
            val paramDescriptors = Type.getArgumentTypes(forwarder.descriptor).map { it.descriptor }
            method(ScalaRuntimeMemberNames.APPLY, paramDescriptors.asMethodDescriptor(rootDesc)) {
                emitApplyBody(forwarder, root)
            }
        }
    }

    private fun ClassFileEditor.Emitter.fromProductMethod(
        spec: RuntimeBackingSpec.CaseClass,
        root: JvmInternalName,
        rootDesc: String,
        ctorDescriptor: Descriptor,
    ) {
        val productParam = JvmTypes.SCALA_PRODUCT.asDescriptor()
        method(ScalaRuntimeMemberNames.FROM_PRODUCT, Descriptor("($productParam)$rootDesc")) {
            visitTypeInsn(Opcode.NEW, root)
            visitInsn(Opcode.DUP)
            for ([index, accessor] in spec.accessors.withIndex()) {
                visitVarInsn(Opcode.ALOAD, 1)
                pushInt(index)
                visitMethodInsn(
                    Opcode.INVOKEINTERFACE,
                    JvmTypes.SCALA_PRODUCT,
                    ScalaRuntimeMemberNames.PRODUCT_ELEMENT,
                    JvmNames.INT_TO_OBJECT_DESCRIPTOR,
                    true,
                )
                unbox(accessor.descriptor)
            }
            visitMethodInsn(Opcode.INVOKESPECIAL, root, CONSTRUCTOR_NAME, ctorDescriptor, false)
            visitInsn(Opcode.ARETURN)
        }
    }

    private fun ClassFileEditor.Emitter.fromProductBridgeMethod(module: JvmInternalName, rootDesc: String) {
        // The bridge is not optional: summon[Mirror.ProductOf[Point]].fromProduct(...) compiles to
        // invokeinterface scala/deriving/Mirror$Product.fromProduct(Lscala/Product;)Ljava/lang/Object;,
        // which resolves against the erased interface method, not the specialised one.
        method(
            ScalaRuntimeMemberNames.FROM_PRODUCT,
            Descriptor("(${JvmTypes.SCALA_PRODUCT.asDescriptor()})Ljava/lang/Object;"),
            access = AccessFlag.PUBLIC or AccessFlag.BRIDGE or AccessFlag.SYNTHETIC,
        ) {
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ALOAD, 1)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                module,
                ScalaRuntimeMemberNames.FROM_PRODUCT,
                Descriptor("(${JvmTypes.SCALA_PRODUCT.asDescriptor()})$rootDesc"),
                false,
            )
            visitInsn(Opcode.ARETURN)
        }
    }

    /** Indices of the constructor parameters [bridge] takes boxed where kotlinc's own constructor takes them erased. */
    private fun boxedCtorIndices(bridge: RuntimeBackingSpec.GenericCtorBridge): Set<Int> {
        val boxed = Type.getArgumentTypes(bridge.descriptor)
        val host = Type.getArgumentTypes(bridge.hostDescriptor)
        return boxed.indices.filterTo(mutableSetOf()) { boxed[it] != host[it] }
    }

// ---- augmenting kotlinc's root class ----

    /** name -> descriptor for declared fields, plus the set of declared `<init>` descriptors. */
    private data class RootShape(
        val fieldDescriptors: Map<NonEmptyString, Descriptor>,
        val ctorDescriptors: Set<Descriptor>,
    )

    /** Reads [rootClassBytes]' declared fields and constructors via the shared `readDeclaredMembers` walker
     *  — the "descriptor safety rule". */
    private fun readRootShape(rootClassBytes: ByteArray): RootShape {
        val fields = mutableMapOf<NonEmptyString, Descriptor>()
        val ctors = mutableSetOf<Descriptor>()

        ClassReader(rootClassBytes).visit(
            onField = { _, name, descriptor ->
                fields[name] = descriptor
            },
            onMethod = { _, name, descriptor ->
                if (name.isConstructor) ctors += descriptor
            },
        )
        return RootShape(fields, ctors)
    }

    private fun MethodVisitor.emitProductElementSwitch(
        root: JvmInternalName,
        accessors: List<RuntimeBackingSpec.Accessor>,
        fieldDescriptors: List<Descriptor>,
    ) {
        visitVarInsn(Opcode.ILOAD, 1)
        val labels = Array(accessors.size) { Label() }
        val default = Label()
        visitTableSwitchInsn(0, accessors.size - 1, default, *labels)
        for ([index, accessor] in accessors.withIndex()) {
            visitLabel(labels[index])
            visitVarInsn(Opcode.ALOAD, 0)
            loadMember(root, accessor.name, fieldDescriptors[index], accessor.descriptor)
            box(accessor.descriptor)
            visitInsn(Opcode.ARETURN)
        }
        visitLabel(default)
        throwIndexOutOfBounds(indexSlot = 1)
    }

    private fun MethodVisitor.emitProductElementNameSwitch(accessors: List<RuntimeBackingSpec.Accessor>) {
        visitVarInsn(Opcode.ILOAD, 1)
        val labels = Array(accessors.size) { Label() }
        val default = Label()
        visitTableSwitchInsn(0, accessors.size - 1, default, *labels)
        for ([index, accessor] in accessors.withIndex()) {
            visitLabel(labels[index])
            visitLdcInsn(accessor.name)
            visitInsn(Opcode.ARETURN)
        }
        visitLabel(default)
        throwIndexOutOfBounds(indexSlot = 1)
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real `Point.class`) with the Scala 3 case-class protocol
     * described by [spec], and builds the companion module class alongside it.
     *
     * The DESCRIPTOR SAFETY RULE: never trusts the sidecar's descriptor over kotlinc's class file. Each
     * accessor is resolved to a REAL declared field; the constructor descriptor is rebuilt from those real
     * field descriptors, not from [spec]. If a field is missing, or no declared `<init>` matches the
     * rebuilt descriptor, backing is abandoned for this unit and a [BackingResult.Skipped] reason is
     * returned — this is what protects a mismatched model (e.g. a nullable Kotlin property) from producing
     * bytecode that lies.
     */
    fun apply(
        spec: RuntimeBackingSpec.CaseClass,
        rootClassBytes: ByteArray,
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
    ): BackingResult<Applied> {
        val shape = readRootShape(rootClassBytes)
        val root = spec.rootInternalName

        val realDescriptors = spec.accessors.map { (name) ->
            shape.fieldDescriptors[name] ?: return BackingResult.Skipped(
                "kettle: $root has no field '$name'; runtime backing skipped",
            )
        }
        val ctorDescriptor = realDescriptors.asMethodDescriptor("V")
        if (ctorDescriptor !in shape.ctorDescriptors) {
            return BackingResult.Skipped(
                "kettle: $root has no constructor $ctorDescriptor; runtime backing skipped",
            )
        }

        // A bridged generic value class parameter is stored erased but exposed boxed: the members Scala sees
        // carry the box class there and read the field through `box-impl`, and construction goes through the
        // public constructor taking the box class that the erasure bridge adds.
        val bridge = spec.genericCtorBridge
        val boxedIndices = bridge?.let { boxedCtorIndices(it) }.orEmpty()
        val realAccessors = spec.accessors.mapIndexed { index, accessor ->
            RuntimeBackingSpec.Accessor(
                accessor.name,
                if (index in boxedIndices) accessor.descriptor else realDescriptors[index],
            )
        }
        val memberCtorDescriptor = bridge?.descriptor ?: ctorDescriptor

        val augmentedRoot = ClassFileEditor.augment(
            rootClassBytes,
            addInterfaces = [JvmTypes.SCALA_PRODUCT, JvmTypes.SERIALIZABLE],
        ) {
            emitAccessorMethods(root, realAccessors, realDescriptors)
            emitCopyMethods(spec, root, memberCtorDescriptor, realAccessors, realDescriptors)
            emitProductShapeMethods(spec, root, realAccessors, realDescriptors)
            emitProductIteratorMethods()
        }

        val skippedForwarders = mutableListOf<String>()
        // Each reduced apply targets a marker+mask `<init>` on the root class itself, so it is verified against
        // the real class file like every other forwarder; a failing one is skipped with a reason.
        val verifiedApplies = spec.ctorDefaultApplies.filter { forwarder ->
            CtorDefaultForwarderRuntimeBacking.verify(forwarder, rootClassBytes)?.also { skippedForwarders += it } ==
                null
        }
        val baseModule = moduleClass(spec, memberCtorDescriptor, hostClassBytes, skippedForwarders, verifiedApplies)
        val module = ModuleFacadeRuntimeBacking
            .addSuspendAndBridgeMembers(baseModule, spec, spec.facade, externalClassBytes, hostClassBytes)
        return BackingResult.Backed(
            Applied(
                augmentedRoot,
                module.moduleBytes,
                skippedForwarders + module.skippedMembers,
                module.extraClasses,
                module.refusedReifiedHosts,
            ),
        )
    }

    private fun ClassFileEditor.Emitter.emitAccessorMethods(
        root: JvmInternalName,
        realAccessors: List<RuntimeBackingSpec.Accessor>,
        fieldDescriptors: List<Descriptor>,
    ) {
        for ([index, accessor] in realAccessors.withIndex()) {
            method(accessor.name, accessor.descriptor.asNoArgMethodDescriptor()) {
                visitVarInsn(Opcode.ALOAD, 0)
                loadMember(root, accessor.name, fieldDescriptors[index], accessor.descriptor)
                visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcode.IRETURN))
            }
        }

        for ([index, accessor] in realAccessors.withIndex()) {
            method(NES("_${index + 1}"), accessor.descriptor.asNoArgMethodDescriptor()) {
                visitVarInsn(Opcode.ALOAD, 0)
                loadMember(root, accessor.name, fieldDescriptors[index], accessor.descriptor)
                visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcode.IRETURN))
            }
        }
    }

    private fun ClassFileEditor.Emitter.emitCopyMethods(
        spec: RuntimeBackingSpec.CaseClass,
        root: JvmInternalName,
        ctorDescriptor: Descriptor,
        realAccessors: List<RuntimeBackingSpec.Accessor>,
        fieldDescriptors: List<Descriptor>,
    ) {
        val rootDesc = "L$root;"
        method(
            ScalaRuntimeMemberNames.COPY,
            realAccessors.map { it.descriptor }.asMethodDescriptor(rootDesc),
        ) {
            constructAndReturn(root, ctorDescriptor, realAccessors.map { it.descriptor })
        }

        for ([index, accessor] in realAccessors.withIndex()) {
            method(
                ScalaRuntimeMemberNames.defaultGetterName(ScalaRuntimeMemberNames.COPY, index),
                accessor.descriptor.asNoArgMethodDescriptor(),
            ) {
                visitVarInsn(Opcode.ALOAD, 0)
                loadMember(root, accessor.name, fieldDescriptors[index], accessor.descriptor)
                visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcode.IRETURN))
            }
        }

        // One real reduced-arity `copy` overload per spec.copyOverloads entry. Its omitted
        // arguments are read from the receiver's OWN current field (ALOAD 0; GETFIELD), which is
        // Scala's semantics for an omitted `copy` argument -- there is no kotlinc `copy$default$N`
        // to forward to. ClassFileEditor.Emitter.method silently skips an already-declared
        // name+descriptor, so a candidate colliding with the full-arity `copy` is a no-op (the
        // mapper's erasure filter should have prevented it upstream).
        for ((suppliedIndices) in spec.copyOverloads) {
            val supplied = suppliedIndices.joinToString("") { realAccessors[it].descriptor }
            method(ScalaRuntimeMemberNames.COPY, Descriptor("($supplied)$rootDesc")) {
                constructFromSuppliedAndFields(root, ctorDescriptor, realAccessors, fieldDescriptors, suppliedIndices)
            }
        }
    }

    private fun ClassFileEditor.Emitter.emitProductShapeMethods(
        spec: RuntimeBackingSpec.CaseClass,
        root: JvmInternalName,
        realAccessors: List<RuntimeBackingSpec.Accessor>,
        fieldDescriptors: List<Descriptor>,
    ) {
        method(NES("canEqual"), JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR) {
            visitVarInsn(Opcode.ALOAD, 1)
            visitTypeInsn(Opcode.INSTANCEOF, root)
            visitInsn(Opcode.IRETURN)
        }

        method(NES("productArity"), JvmNames.NO_ARG_INT_DESCRIPTOR) {
            pushInt(realAccessors.size)
            visitInsn(Opcode.IRETURN)
        }

        method(NES("productPrefix"), JvmNames.NO_ARG_STRING_DESCRIPTOR) {
            visitLdcInsn(spec.simpleName)
            visitInsn(Opcode.ARETURN)
        }

        method(ScalaRuntimeMemberNames.PRODUCT_ELEMENT, JvmNames.INT_TO_OBJECT_DESCRIPTOR) {
            emitProductElementSwitch(root, realAccessors, fieldDescriptors)
        }

        method(NES("productElementName"), JvmNames.INT_TO_STRING_DESCRIPTOR) {
            emitProductElementNameSwitch(realAccessors)
        }
    }

    private fun ClassFileEditor.Emitter.emitProductIteratorMethods() {
        method(NES("productIterator"), JvmNames.NO_ARG_ITERATOR_DESCRIPTOR) {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                JvmTypes.SCALA_PRODUCT,
                NES("productIterator$"),
                Descriptor("(${JvmTypes.SCALA_PRODUCT.asDescriptor()})Lscala/collection/Iterator;"),
                true,
            )
            visitInsn(Opcode.ARETURN)
        }

        method(NES("productElementNames"), JvmNames.NO_ARG_ITERATOR_DESCRIPTOR) {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                JvmTypes.SCALA_PRODUCT,
                NES("productElementNames$"),
                Descriptor("(${JvmTypes.SCALA_PRODUCT.asDescriptor()})Lscala/collection/Iterator;"),
                true,
            )
            visitInsn(Opcode.ARETURN)
        }
    }
}

/** The shared IOOBE block: `NEW ...; DUP; ILOAD indexSlot; Integer.toString; <init>(String); ATHROW`. */
internal fun MethodVisitor.throwIndexOutOfBounds(indexSlot: Int) {
    visitTypeInsn(Opcode.NEW, JvmInternalName("java/lang/IndexOutOfBoundsException"))
    visitInsn(Opcode.DUP)
    visitVarInsn(Opcode.ILOAD, indexSlot)
    visitMethodInsn(
        Opcode.INVOKESTATIC,
        JvmInternalName("java/lang/Integer"),
        NES("toString"),
        JvmNames.INT_TO_STRING_DESCRIPTOR,
        false,
    )
    visitMethodInsn(
        Opcode.INVOKESPECIAL,
        JvmInternalName("java/lang/IndexOutOfBoundsException"),
        CONSTRUCTOR_NAME,
        Descriptor("(Ljava/lang/String;)V"),
        false,
    )
    visitInsn(Opcode.ATHROW)
}
