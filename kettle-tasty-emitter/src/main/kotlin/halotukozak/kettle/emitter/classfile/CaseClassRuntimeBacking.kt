package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.CaseClassRuntimeBacking.constructFromSuppliedAndFields
import halotukozak.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus
import org.objectweb.asm.Label

/**
 * Generates real, executable JVM bytecode for the Scala 3 case-class runtime protocol: the module class
 * (`Point$` -- `MODULE$`, `apply`/`unapply`/`toString`/`fromProduct`+bridge) and augmentation of kotlinc's
 * own root class (`copy`/`canEqual`/`productArity`/`productElement`/...). Every shape is measured verbatim
 * from real scalac output; this is a second ASM-importing file (beyond [ClassFileEditor]) because method
 * bodies for a branching protocol need `Type`/`Label`/`Opcode` directly.
 *
 * Deliberately NOT emitted (do not "complete" this without new measured evidence): `equals`/`hashCode`/
 * `toString` on the root -- kotlinc's data-class versions are already correct. Scala's
 * `copy$default$N`/`DEFAULTGETTER` mechanism -- out of scope; partial `copy` ships instead via
 * [RuntimeBackingSpec.CopyOverload] (see [constructFromSuppliedAndFields]), with a documented limitation:
 * when two candidate drops erase to the same descriptor, first-seen-wins keeps only the trailing-suffix
 * drop. Static forwarders (`Point.apply`/etc.) -- measured that real consumers reach these only through
 * `Point$.MODULE$`.
 */
internal object CaseClassRuntimeBacking {
    private val PRODUCT_INTERNAL_NAME = NES("scala/Product")
    private val MIRROR_PRODUCT_INTERNAL_NAME = NES($$"scala/deriving/Mirror$Product")
    private val SERIALIZABLE_INTERNAL_NAME = NES("java/io/Serializable")
    private val BOXES_RUNTIME_INTERNAL_NAME = NES("scala/runtime/BoxesRunTime")

    /**
     * [apply]'s payload. [rootBytes] is the augmented root class; [moduleBytes] is the freshly built module
     * class. [skippedForwarders] names every companion-method forwarder that was NOT emitted — empty for a
     * case class with no companion, or one declaring nothing beyond the synthesized `apply`/`unapply`.
     */
    class Applied(
        val rootBytes: ByteArray,
        val moduleBytes: ByteArray,
        val skippedForwarders: List<String> = [],
    )

    // ---- shared bytecode-shape helpers ----

    /** Loads [descriptors] onto the stack starting at [firstSlot], advancing by each type's real slot width. */
    private fun MethodVisitor.loadArgs(descriptors: List<NonEmptyString>, firstSlot: Int) {
        var slot = firstSlot
        for (descriptor in descriptors) {
            val type = Type.getType(descriptor)
            visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
            slot += type.size
        }
    }

    /** [loadArgs] from slot 1, with a trailing `Seq` copied into the host array when [varargElementInternalName] is set. */
    private fun MethodVisitor.loadForwarderArgs(
        descriptors: List<NonEmptyString>,
        varargElementInternalName: NonEmptyString?,
    ) {
        if (varargElementInternalName == null) {
            loadArgs(descriptors, firstSlot = 1)
        } else {
            loadArgsBridgingTrailingSeq(descriptors.map { Type.getType(it) }, varargElementInternalName, firstSlot = 1)
        }
    }

    /** LDCs a small int constant onto the stack. */
    private fun MethodVisitor.pushInt(value: Int) {
        visitLdcInsn(value)
    }

    /** Unboxes a boxed `Object` on the stack to primitive [descriptor], or `CHECKCAST`s for a reference type. */
    private fun MethodVisitor.unbox(descriptor: NonEmptyString) = when (
        val unboxMethod = JvmDescriptors.boxesRunTimeUnboxMethod(descriptor)
    ) {
        null -> {
            visitTypeInsn(Opcode.CHECKCAST, Type.getType(descriptor))
        }

        else -> {
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                BOXES_RUNTIME_INTERNAL_NAME,
                unboxMethod,
                NES("(Ljava/lang/Object;)$descriptor"),
                false,
            )
        }
    }

    /** Boxes a primitive on the stack per [descriptor] into its wrapper type; a no-op for reference types. */
    private fun MethodVisitor.box(descriptor: NonEmptyString) {
        val boxed = JvmDescriptors.boxedInternalName(descriptor)
        if (boxed != null) {
            visitMethodInsn(Opcode.INVOKESTATIC, boxed, NES("valueOf"), NES("($descriptor)L$boxed;"), false)
        }
    }

    /** `NEW root; DUP; <load args>; INVOKESPECIAL root.<init> ctorDescriptor; ARETURN` — shared by `apply`/`copy`. */
    private fun MethodVisitor.constructAndReturn(
        rootInternalName: NonEmptyString,
        ctorDescriptor: NonEmptyString,
        paramDescriptors: List<NonEmptyString>,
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
        rootInternalName: NonEmptyString,
        ctorDescriptor: NonEmptyString,
        accessors: List<RuntimeBackingSpec.Accessor>,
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
                visitFieldInsn(Opcode.GETFIELD, rootInternalName, accessor.name, accessor.descriptor)
            }
        }
        visitMethodInsn(Opcode.INVOKESPECIAL, rootInternalName, CONSTRUCTOR_NAME, ctorDescriptor, false)
        visitInsn(Opcode.ARETURN)
    }

    // ---- Task 1: the Point$ module class ----

    /**
     * Builds the module class (`Point$`) from [spec]: `MODULE$` (from [ClassFileEditor.moduleClass]),
     * `apply`, `unapply`, `toString`, `fromProduct` and its erased bridge. [ctorDescriptor] is passed in
     * rather than derived here, because [apply] computes it from kotlinc's REAL field descriptors and both
     * halves must agree byte for byte.
     *
     * Also emits one forwarder method per [RuntimeBackingSpec.FacadeForwarders.forwarders] entry — a data class's OWN
     * Kotlin companion can declare methods beyond the synthesized `apply`/`unapply` (a custom `origin()`
     * factory), which `KotlinToScala3Mapper.mapDataClassCompanion` merges into this unit's TASTY companion
     * signature and which needs runtime backing too. [hostClassBytes]
     * reads the real companion host's `.class` bytes for the same descriptor-safety verification
     * [ModuleFacadeRuntimeBacking] uses — a forwarder whose host is missing, or does not declare the exact
     * expected `name+descriptor`/staticness, is SKIPPED (appended to [skippedForwarders]) rather than
     * emitted as bytecode that lies. Defaults to always-skip (`{ null }`), which only matters once a spec
     * actually carries forwarders — an empty `spec.forwarders` list emits nothing here regardless.
     */
    fun moduleClass(
        spec: RuntimeBackingSpec.CaseClass,
        ctorDescriptor: NonEmptyString,
        hostClassBytes: (NonEmptyString) -> ByteArray? = { null },
        skippedForwarders: MutableList<String> = [],
    ): ByteArray {
        val root = spec.rootInternalName
        val module = requireNotNull(spec.moduleInternalName) { "$root: a CaseClass spec always has a module" }
        val rootDesc = "L$root;"
        val paramDescriptors = spec.accessors.map { it.descriptor }
        val applyDescriptor = paramDescriptors.asMethodDescriptor(rootDesc)

        val hostShapes = mutableMapOf<NonEmptyString, ClassMemberTable?>()

        fun shapeOf(host: NonEmptyString): ClassMemberTable? = hostShapes.getOrPut(host) {
            hostClassBytes(host)?.let { ClassMemberTable.read(it) }
        }

        return ClassFileEditor.moduleClass(
            module,
            [MIRROR_PRODUCT_INTERNAL_NAME, SERIALIZABLE_INTERNAL_NAME],
        ) {
            method(ScalaRuntimeMemberNames.APPLY, applyDescriptor) {
                constructAndReturn(root, ctorDescriptor, paramDescriptors)
            }

            method(NES("unapply"), NES("($rootDesc)$rootDesc")) {
                visitVarInsn(Opcode.ALOAD, 1)
                visitInsn(Opcode.ARETURN)
            }

            method(ScalaRuntimeMemberNames.TO_STRING, NES("()Ljava/lang/String;")) {
                visitLdcInsn(spec.simpleName)
                visitInsn(Opcode.ARETURN)
            }

            method(ScalaRuntimeMemberNames.FROM_PRODUCT, NES("(L$PRODUCT_INTERNAL_NAME;)$rootDesc")) {
                visitTypeInsn(Opcode.NEW, root)
                visitInsn(Opcode.DUP)
                for ([index, accessor] in spec.accessors.withIndex()) {
                    visitVarInsn(Opcode.ALOAD, 1)
                    pushInt(index)
                    visitMethodInsn(
                        Opcode.INVOKEINTERFACE,
                        PRODUCT_INTERNAL_NAME,
                        ScalaRuntimeMemberNames.PRODUCT_ELEMENT,
                        NES("(I)Ljava/lang/Object;"),
                        true,
                    )
                    unbox(accessor.descriptor)
                }
                visitMethodInsn(Opcode.INVOKESPECIAL, root, CONSTRUCTOR_NAME, ctorDescriptor, false)
                visitInsn(Opcode.ARETURN)
            }

            // The bridge is not optional: summon[Mirror.ProductOf[Point]].fromProduct(...) compiles to
            // invokeinterface scala/deriving/Mirror$Product.fromProduct(Lscala/Product;)Ljava/lang/Object;,
            // which resolves against the erased interface method, not the specialised one.
            method(
                ScalaRuntimeMemberNames.FROM_PRODUCT,
                NES("(L$PRODUCT_INTERNAL_NAME;)Ljava/lang/Object;"),
                access = AccessFlag.PUBLIC or AccessFlag.BRIDGE or AccessFlag.SYNTHETIC,
            ) {
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 1)
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    module,
                    ScalaRuntimeMemberNames.FROM_PRODUCT,
                    NES("(L$PRODUCT_INTERNAL_NAME;)$rootDesc"),
                    false,
                )
                visitInsn(Opcode.ARETURN)
            }

            for ([name, descriptor, hostInternalName, hostIsStatic, hostName, companionOuterInternalName, companionFieldName, _, hostDescriptor, varargElementInternalName] in spec.facade
                ?.forwarders
                .orEmpty()) {
                // A repeated parameter is a Seq on the Scala side and the host's array on the Kotlin side, so
                // the host lookup and the call use the host descriptor and the trailing Seq is copied into an array.
                val callDescriptor = if (varargElementInternalName != null) hostDescriptor else descriptor
                when (val shape = shapeOf(hostInternalName)) {
                    null -> {
                        skippedForwarders += "kettle: $module.$name forwards to $hostInternalName, " +
                            "which has no compiled class file; skipped"
                    }

                    else -> {
                        val key = hostName + callDescriptor
                        val actualIsStatic = shape.methods[key]
                        when {
                            actualIsStatic == null -> {
                                skippedForwarders += "kettle: $module.$name expected " +
                                    "$hostInternalName.$hostName$callDescriptor, but that host " +
                                    "declares under '$hostName': " +
                                    shape.methods.keys.filter { it.startsWith(hostName) }
                            }

                            actualIsStatic != hostIsStatic -> {
                                skippedForwarders += "kettle: $module.$name expected " +
                                    "$hostInternalName.$hostName$callDescriptor to be " +
                                    "${if (hostIsStatic) "static" else "an instance method"}, but it is " +
                                    "${if (actualIsStatic) "static" else "an instance method"}; skipped"
                            }

                            else -> {
                                val type = Type.getType(descriptor)
                                val paramDescriptors = type.argumentTypes.map { it.descriptor }
                                method(name, descriptor) {
                                    if (hostIsStatic) {
                                        loadForwarderArgs(
                                            paramDescriptors,
                                            varargElementInternalName,
                                        )
                                        visitMethodInsn(
                                            Opcode.INVOKESTATIC,
                                            hostInternalName,
                                            hostName,
                                            callDescriptor,
                                            false,
                                        )
                                    } else {
                                        // A COMPANION's singleton is a named static field on its OUTER class
                                        // (`GETSTATIC outer.<CompanionName>`), never an INSTANCE field on the companion
                                        // class itself -- the plain-object INSTANCE shape below is for every other instance
                                        // forwarder (a plain top-level `object`), which really does carry that field.
                                        if (companionOuterInternalName != null && companionFieldName != null) {
                                            visitFieldInsn(
                                                Opcode.GETSTATIC,
                                                companionOuterInternalName,
                                                companionFieldName,
                                                NES("L$hostInternalName;"),
                                            )
                                        } else {
                                            visitFieldInsn(
                                                Opcode.GETSTATIC,
                                                hostInternalName,
                                                JvmNames.INSTANCE,
                                                NES("L$hostInternalName;"),
                                            )
                                        }
                                        loadForwarderArgs(
                                            paramDescriptors,
                                            varargElementInternalName,
                                        )
                                        visitMethodInsn(
                                            Opcode.INVOKEVIRTUAL,
                                            hostInternalName,
                                            hostName,
                                            callDescriptor,
                                            false,
                                        )
                                    }
                                    emitReturn(type.returnType)
                                }
                            }
                        }
                    }
                }
            }

            // One new reduced-arity INSTANCE method per trailing-default-suffix overload among the
            // companion's own methods -- identical shape to ModuleFacadeRuntimeBacking's own use of
            // DefaultForwarderRuntimeBacking, just landing on THIS (case-class companion) module class.
            for (declared in spec.facade?.defaultForwarders.orEmpty()) {
                val hostBytes = hostClassBytes(declared.hostInternalName)
                val forwarder = DefaultForwarderRuntimeBacking.resolve(declared, hostBytes)
                val reason = DefaultForwarderRuntimeBacking.verify(forwarder, hostBytes)
                if (reason != null) {
                    skippedForwarders += reason
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(forwarder)
                    }
                }
            }

            // One new INSTANCE method per operator-alias forwarder among the companion's own methods --
            // identical shape to ModuleFacadeRuntimeBacking's own use of OperatorAliasRuntimeBacking, just
            // landing on THIS (case-class companion) module class.
            for (alias in spec.facade?.operatorAliases.orEmpty()) {
                val reason = OperatorAliasRuntimeBacking.verify(alias, hostClassBytes(alias.hostInternalName))
                if (reason != null) {
                    skippedForwarders += reason
                } else {
                    method(alias.name, alias.descriptor) {
                        OperatorAliasRuntimeBacking.emitBody(this, alias)
                    }
                }
            }

            // One new method per getter-less, field-backed companion val (the companion type-handle val
            // among them) -- identical shape to ModuleFacadeRuntimeBacking's own use of
            // CompanionFieldRuntimeBacking, just landing on THIS (case-class companion) module class.
            for (forwarder in spec.facade?.fieldForwarders.orEmpty()) {
                val reason = CompanionFieldRuntimeBacking.verify(
                    forwarder,
                    hostClassBytes(forwarder.fieldOwnerInternalName),
                )
                if (reason != null) {
                    skippedForwarders += reason
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(forwarder)
                    }
                }
            }
        }
    }

// ---- Task 2: augmenting kotlinc's root class ----

    /** name -> descriptor for declared fields, plus the set of declared `<init>` descriptors. */
    private data class RootShape(
        val fieldDescriptors: Map<NonEmptyString, NonEmptyString>,
        val ctorDescriptors: Set<NonEmptyString>,
    )

    /** Reads [rootClassBytes]' declared fields and constructors via the shared `readDeclaredMembers` walker
     *  — the "descriptor safety rule". */
    private fun readRootShape(rootClassBytes: ByteArray): RootShape {
        val fields = mutableMapOf<NonEmptyString, NonEmptyString>()
        val ctors = mutableSetOf<NonEmptyString>()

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
        root: NonEmptyString,
        accessors: List<RuntimeBackingSpec.Accessor>,
    ) {
        visitVarInsn(Opcode.ILOAD, 1)
        val labels = Array(accessors.size) { Label() }
        val default = Label()
        visitTableSwitchInsn(0, accessors.size - 1, default, *labels)
        for ([index, accessor] in accessors.withIndex()) {
            visitLabel(labels[index])
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(Opcode.GETFIELD, root, accessor.name, accessor.descriptor)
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
        hostClassBytes: (NonEmptyString) -> ByteArray? = { null },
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

        val realAccessors = spec.accessors.mapIndexed { index, accessor ->
            RuntimeBackingSpec.Accessor(accessor.name, realDescriptors[index])
        }
        val rootDesc = "L$root;"

        val augmentedRoot = ClassFileEditor.augment(
            rootClassBytes,
            addInterfaces = [PRODUCT_INTERNAL_NAME, SERIALIZABLE_INTERNAL_NAME],
        ) {
            for ((name, descriptor) in realAccessors) {
                method(name, descriptor.asNoArgMethodDescriptor()) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitFieldInsn(Opcode.GETFIELD, root, name, descriptor)
                    visitInsn(Type.getType(descriptor).getOpcode(Opcode.IRETURN))
                }
            }

            for ([index, accessor] in realAccessors.withIndex()) {
                method(NES("_${index + 1}"), accessor.descriptor.asNoArgMethodDescriptor()) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitFieldInsn(
                        Opcode.GETFIELD,
                        root,
                        accessor.name,
                        accessor.descriptor,
                    )
                    visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcode.IRETURN))
                }
            }

            method(
                ScalaRuntimeMemberNames.COPY,
                realAccessors.map { it.descriptor }.asMethodDescriptor(rootDesc),
            ) {
                constructAndReturn(root, ctorDescriptor, realAccessors.map { it.descriptor })
            }

            // One real reduced-arity `copy` overload per spec.copyOverloads entry. Its omitted
            // arguments are read from the receiver's OWN current field (ALOAD 0; GETFIELD), which is
            // Scala's semantics for an omitted `copy` argument -- there is no kotlinc `copy$default$N`
            // to forward to. ClassFileEditor.Emitter.method silently skips an already-declared
            // name+descriptor, so a candidate colliding with the full-arity `copy` is a no-op (the
            // mapper's erasure filter should have prevented it upstream).
            for ((suppliedIndices) in spec.copyOverloads) {
                val supplied = suppliedIndices.joinToString("") { realAccessors[it].descriptor }
                method(ScalaRuntimeMemberNames.COPY, NES("($supplied)$rootDesc")) {
                    constructFromSuppliedAndFields(root, ctorDescriptor, realAccessors, suppliedIndices)
                }
            }

            method(NES("canEqual"), NES("(Ljava/lang/Object;)Z")) {
                visitVarInsn(Opcode.ALOAD, 1)
                visitTypeInsn(Opcode.INSTANCEOF, root)
                visitInsn(Opcode.IRETURN)
            }

            method(NES("productArity"), NES("()I")) {
                pushInt(realAccessors.size)
                visitInsn(Opcode.IRETURN)
            }

            method(NES("productPrefix"), NES("()Ljava/lang/String;")) {
                visitLdcInsn(spec.simpleName)
                visitInsn(Opcode.ARETURN)
            }

            method(ScalaRuntimeMemberNames.PRODUCT_ELEMENT, NES("(I)Ljava/lang/Object;")) {
                emitProductElementSwitch(root, realAccessors)
            }

            method(NES("productElementName"), NES("(I)Ljava/lang/String;")) {
                emitProductElementNameSwitch(realAccessors)
            }

            method(NES("productIterator"), NES("()Lscala/collection/Iterator;")) {
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    PRODUCT_INTERNAL_NAME,
                    NES("productIterator$"),
                    NES("(L$PRODUCT_INTERNAL_NAME;)Lscala/collection/Iterator;"),
                    true,
                )
                visitInsn(Opcode.ARETURN)
            }

            method(NES("productElementNames"), NES("()Lscala/collection/Iterator;")) {
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    PRODUCT_INTERNAL_NAME,
                    NES("productElementNames$"),
                    NES("(L$PRODUCT_INTERNAL_NAME;)Lscala/collection/Iterator;"),
                    true,
                )
                visitInsn(Opcode.ARETURN)
            }
        }

        val skippedForwarders = mutableListOf<String>()
        val moduleBytes = moduleClass(spec, ctorDescriptor, hostClassBytes, skippedForwarders)
        return BackingResult.Backed(Applied(augmentedRoot, moduleBytes, skippedForwarders))
    }
}

/** The shared IOOBE block: `NEW ...; DUP; ILOAD indexSlot; Integer.toString; <init>(String); ATHROW`. */
internal fun MethodVisitor.throwIndexOutOfBounds(indexSlot: Int) {
    visitTypeInsn(Opcode.NEW, NES("java/lang/IndexOutOfBoundsException"))
    visitInsn(Opcode.DUP)
    visitVarInsn(Opcode.ILOAD, indexSlot)
    visitMethodInsn(
        Opcode.INVOKESTATIC,
        NES("java/lang/Integer"),
        NES("toString"),
        NES("(I)Ljava/lang/String;"),
        false,
    )
    visitMethodInsn(
        Opcode.INVOKESPECIAL,
        NES("java/lang/IndexOutOfBoundsException"),
        CONSTRUCTOR_NAME,
        NES("(Ljava/lang/String;)V"),
        false,
    )
    visitInsn(Opcode.ATHROW)
}
