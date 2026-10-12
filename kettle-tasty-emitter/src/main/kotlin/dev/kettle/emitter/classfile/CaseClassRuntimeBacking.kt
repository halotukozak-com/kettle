package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.CaseClassRuntimeBacking.constructFromSuppliedAndFields
import dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Generates real, executable JVM bytecode for the Scala 3 case-class runtime protocol: the module class
 * (`Point$` — `MODULE$`, `apply`/`unapply`/`toString`/`fromProduct` + its bridge) and augmentation of
 * kotlinc's own root class (`Point` — `x`/`y`/`_1`/`_2`/`copy`/`canEqual`/`productArity`/`productPrefix`/
 * `productElement`/`productElementName`/`productIterator`/`productElementNames`).
 *
 * Every shape here is measured verbatim from real scalac output. This is a second ASM-importing file
 * (beyond [ClassFileEditor]) by necessity: method BODIES for a branching runtime protocol need
 * `Type`/`Label`/`Opcodes` directly, not just the declaration-level `Emitter` surface [ClassFileEditor]
 * exposes.
 *
 * Deliberately NOT emitted, and why (do not "complete" this inventory without new measured evidence):
 *  - `equals`/`hashCode`/`toString` on the ROOT class: kotlinc's data-class versions already carry the
 *    exact descriptors (`(Ljava/lang/Object;)Z`, `()I`, `()Ljava/lang/String;`) and are semantically
 *    correct for a Scala consumer. [ClassFileEditor.Emitter.method] silently skips already-declared members
 *    anyway.
 *  - Scala's own `copy$default$N` / `HASDEFAULT` + `DEFAULTGETTER` default-getter mechanism: still NOT
 *    emitted — reproducing it would need new `Scala3TreePickler` name-table and modifier-flag work that is
 *    out of scope. Partial `copy` (`p.copy(x = 10)`) DOES ship: [dev.kettle.model.scala3.Scala3CopyOverload]
 *    on a synthesized reduced-arity `copy` `Scala3DefDef`, carried here as [RuntimeBackingSpec.CopyOverload],
 *    drives one extra REAL `copy` method per omittable parameter set whose omitted arguments are read with
 *    `ALOAD 0; GETFIELD this.<field>` (see [constructFromSuppliedAndFields]). Documented limitation: where
 *    two candidate overloads erase to the same JVM descriptor (`data class Point(val x: Int, val y: Int)` —
 *    drop-x and drop-y both `(I)LPoint;`), the mapper's first-seen-wins rule keeps only the trailing-suffix
 *    drop, so `p.copy(y = 20)` on such a class does not compile (arbitrary-subset omission stays a
 *    v2+ default-getter concern).
 *  - static forwarders (`Point.apply`/`Point.unapply`/`Point.fromProduct`): measured that a real consumer
 *    reaches these only through `Point$.MODULE$`, never through the root class directly, and
 *    `RuntimeContract.REQUIRED` carries no `Point.apply` entry — not emitted.
 */
internal object CaseClassRuntimeBacking {
    private const val PRODUCT_INTERNAL_NAME = "scala/Product"
    private const val MIRROR_PRODUCT_INTERNAL_NAME = "scala/deriving/Mirror\$Product"
    private const val SERIALIZABLE_INTERNAL_NAME = "java/io/Serializable"
    private const val BOXES_RUNTIME_INTERNAL_NAME = "scala/runtime/BoxesRunTime"

    /**
     * [apply]'s payload. [rootBytes] is the augmented root class; [moduleBytes] is the freshly built module
     * class. [skippedForwarders] names every companion-method forwarder that was NOT emitted — empty for a
     * case class with no companion, or one declaring nothing beyond the synthesized `apply`/`unapply`.
     */
    class Applied(
        val rootBytes: ByteArray,
        val moduleBytes: ByteArray,
        val skippedForwarders: List<String> = emptyList(),
    )

    /** name+descriptor -> true when declared `ACC_STATIC`, gathered without visiting any code. Mirrors
     *  [ModuleFacadeRuntimeBacking]'s own private copy of this idiom — see that object's KDoc for why the
     *  duplication is deliberate rather than shared. */
    private data class HostShape(val members: Map<String, Boolean>)

    private fun readHostShape(hostClassBytes: ByteArray): HostShape {
        val members = mutableMapOf<String, Boolean>()
        ClassReader(hostClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    members["$name$descriptor"] = access and Opcodes.ACC_STATIC != 0
                    return null
                }

                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? = null
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return HostShape(members)
    }

    /** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
    private fun MethodVisitor.emitReturn(returnDescriptor: String) {
        visitInsn(Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN))
    }

    /** Splits a JVM method descriptor `(...)ret` into its ordered parameter descriptors and its return descriptor. */
    private fun splitDescriptor(descriptor: String): Pair<List<String>, String> {
        val methodType = Type.getMethodType(descriptor)
        return methodType.argumentTypes.map { it.descriptor } to methodType.returnType.descriptor
    }

    // ---- shared bytecode-shape helpers ----

    /** Loads [descriptors] onto the stack starting at [firstSlot], advancing by each type's real slot width. */
    private fun MethodVisitor.loadArgs(descriptors: List<String>, firstSlot: Int) {
        var slot = firstSlot
        for (descriptor in descriptors) {
            val type = Type.getType(descriptor)
            visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot)
            slot += type.size
        }
    }

    /** LDCs a small int constant onto the stack. */
    private fun MethodVisitor.pushInt(value: Int) {
        visitLdcInsn(value)
    }

    /** Unboxes a boxed `Object` on the stack to primitive [descriptor], or `CHECKCAST`s for a reference type. */
    private fun MethodVisitor.unbox(descriptor: String) {
        val unboxMethod = JvmDescriptors.boxesRunTimeUnboxMethod(descriptor)
        if (unboxMethod != null) {
            visitMethodInsn(
                Opcodes.INVOKESTATIC,
                BOXES_RUNTIME_INTERNAL_NAME,
                unboxMethod,
                "(Ljava/lang/Object;)$descriptor",
                false,
            )
        } else {
            visitTypeInsn(Opcodes.CHECKCAST, Type.getType(descriptor).internalName)
        }
    }

    /** Boxes a primitive on the stack per [descriptor] into its wrapper type; a no-op for reference types. */
    private fun MethodVisitor.box(descriptor: String) {
        val boxed = JvmDescriptors.boxedInternalName(descriptor)
        if (boxed != null) {
            visitMethodInsn(Opcodes.INVOKESTATIC, boxed, "valueOf", "($descriptor)L$boxed;", false)
        }
    }

    /** `NEW root; DUP; <load args>; INVOKESPECIAL root.<init> ctorDescriptor; ARETURN` — shared by `apply`/`copy`. */
    private fun MethodVisitor.constructAndReturn(
        rootInternalName: String,
        ctorDescriptor: String,
        paramDescriptors: List<String>,
    ) {
        visitTypeInsn(Opcodes.NEW, rootInternalName)
        visitInsn(Opcodes.DUP)
        loadArgs(paramDescriptors, firstSlot = 1)
        visitMethodInsn(Opcodes.INVOKESPECIAL, rootInternalName, "<init>", ctorDescriptor, false)
        visitInsn(Opcodes.ARETURN)
    }

    /**
     * `NEW root; DUP; <for each ctor param: load from a local slot if its index is in [suppliedIndices],
     * else ALOAD 0 + GETFIELD this.<name>>; INVOKESPECIAL root.<init>; ARETURN` — the partial-`copy`
     * body. Local slots advance by the REAL JVM size of each SUPPLIED parameter only (a `long`/`double`
     * occupies two); an omitted parameter reads no slot, only the receiver's own field.
     */
    private fun MethodVisitor.constructFromSuppliedAndFields(
        rootInternalName: String,
        ctorDescriptor: String,
        accessors: List<RuntimeBackingSpec.Accessor>,
        suppliedIndices: List<Int>,
    ) {
        visitTypeInsn(Opcodes.NEW, rootInternalName)
        visitInsn(Opcodes.DUP)
        var slot = 1
        for ((index, accessor) in accessors.withIndex()) {
            val type = Type.getType(accessor.descriptor)
            if (index in suppliedIndices) {
                visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot)
                slot += type.size
            } else {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitFieldInsn(Opcodes.GETFIELD, rootInternalName, accessor.name, accessor.descriptor)
            }
        }
        visitMethodInsn(Opcodes.INVOKESPECIAL, rootInternalName, "<init>", ctorDescriptor, false)
        visitInsn(Opcodes.ARETURN)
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

    // ---- Task 1: the Point$ module class ----

    /**
     * Builds the module class (`Point$`) from [spec]: `MODULE$` (from [ClassFileEditor.moduleClass]),
     * `apply`, `unapply`, `toString`, `fromProduct` and its erased bridge. [ctorDescriptor] is passed in
     * rather than derived here, because [apply] computes it from kotlinc's REAL field descriptors and both
     * halves must agree byte for byte.
     *
     * Also emits one forwarder method per [RuntimeBackingSpec.forwarders] entry — a data class's OWN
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
        spec: RuntimeBackingSpec,
        ctorDescriptor: String,
        hostClassBytes: (String) -> ByteArray? = { null },
        skippedForwarders: MutableList<String> = mutableListOf(),
    ): ByteArray {
        val root = spec.rootInternalName
        val module = spec.moduleInternalName
        val rootDesc = "L$root;"
        val paramDescriptors = spec.accessors.map { it.descriptor }
        val applyDescriptor = "(" + paramDescriptors.joinToString("") + ")$rootDesc"

        val hostShapes = mutableMapOf<String, HostShape?>()

        fun shapeOf(host: String): HostShape? = hostShapes.getOrPut(host) {
            hostClassBytes(host)?.let { readHostShape(it) }
        }

        return ClassFileEditor.moduleClass(
            module,
            listOf(MIRROR_PRODUCT_INTERNAL_NAME, SERIALIZABLE_INTERNAL_NAME),
        ) {
            method("apply", applyDescriptor) {
                constructAndReturn(root, ctorDescriptor, paramDescriptors)
            }

            method("unapply", "($rootDesc)$rootDesc") {
                visitVarInsn(Opcodes.ALOAD, 1)
                visitInsn(Opcodes.ARETURN)
            }

            method("toString", "()Ljava/lang/String;") {
                visitLdcInsn(spec.simpleName)
                visitInsn(Opcodes.ARETURN)
            }

            method("fromProduct", "(L$PRODUCT_INTERNAL_NAME;)$rootDesc") {
                visitTypeInsn(Opcodes.NEW, root)
                visitInsn(Opcodes.DUP)
                for ((index, accessor) in spec.accessors.withIndex()) {
                    visitVarInsn(Opcodes.ALOAD, 1)
                    pushInt(index)
                    visitMethodInsn(
                        Opcodes.INVOKEINTERFACE,
                        PRODUCT_INTERNAL_NAME,
                        "productElement",
                        "(I)Ljava/lang/Object;",
                        true,
                    )
                    unbox(accessor.descriptor)
                }
                visitMethodInsn(Opcodes.INVOKESPECIAL, root, "<init>", ctorDescriptor, false)
                visitInsn(Opcodes.ARETURN)
            }

            // The bridge is not optional: summon[Mirror.ProductOf[Point]].fromProduct(...) compiles to
            // invokeinterface scala/deriving/Mirror$Product.fromProduct(Lscala/Product;)Ljava/lang/Object;,
            // which resolves against the erased interface method, not the specialised one.
            method(
                "fromProduct",
                "(L$PRODUCT_INTERNAL_NAME;)Ljava/lang/Object;",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_BRIDGE or Opcodes.ACC_SYNTHETIC,
            ) {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    module,
                    "fromProduct",
                    "(L$PRODUCT_INTERNAL_NAME;)$rootDesc",
                    false,
                )
                visitInsn(Opcodes.ARETURN)
            }

            for (forwarder in spec.forwarders) {
                val (name, descriptor, hostInternalName, hostIsStatic, hostName, companionOuterInternalName, companionFieldName) = forwarder
                if (forwarder.varargElementInternalName != null) {
                    // Seq-to-array forwarding is implemented for module facades only -- without this, the
                    // Seq-shaped facade descriptor would simply fail the shape.members lookup below and
                    // produce a confusing "expected ... but that host declares under ..." message for a
                    // shape that is deliberately unsupported here.
                    skippedForwarders += "kettle: $module.${forwarder.name} has a repeated (vararg) parameter; " +
                        "Seq-to-array forwarding is implemented for module facades only; skipped"
                    continue
                }
                when (val shape = shapeOf(hostInternalName)) {
                    null -> {
                        skippedForwarders +=
                            "kettle: $module.$name forwards to $hostInternalName, " +
                            "which has no compiled class file; skipped"
                    }

                    else -> {
                        val key = "$hostName$descriptor"
                        val actualIsStatic = shape.members[key]
                        when {
                            actualIsStatic == null -> {
                                skippedForwarders +=
                                    "kettle: $module.$name expected " +
                                    "$hostInternalName.$hostName$descriptor, but that host " +
                                    "declares under '$hostName': " +
                                    shape.members.keys.filter { it.startsWith(hostName) }
                            }

                            actualIsStatic != hostIsStatic -> {
                                skippedForwarders +=
                                    "kettle: $module.$name expected " +
                                    "$hostInternalName.$hostName$descriptor to be " +
                                    "${if (hostIsStatic) "static" else "an instance method"}, but it is " +
                                    "${if (actualIsStatic) "static" else "an instance method"}; skipped"
                            }

                            else -> {
                                val (fwdParamDescriptors, fwdReturnDescriptor) = splitDescriptor(descriptor)
                                method(name, descriptor) {
                                    if (hostIsStatic) {
                                        loadArgs(fwdParamDescriptors, firstSlot = 1)
                                        visitMethodInsn(
                                            Opcodes.INVOKESTATIC,
                                            hostInternalName,
                                            hostName,
                                            descriptor,
                                            false,
                                        )
                                    } else {
                                        // A COMPANION's singleton is a named static field on its OUTER class
                                        // (`GETSTATIC outer.<CompanionName>`), never an INSTANCE field on the companion
                                        // class itself -- the plain-object INSTANCE shape below is for every other instance
                                        // forwarder (a plain top-level `object`), which really does carry that field.
                                        if (companionOuterInternalName != null && companionFieldName != null) {
                                            visitFieldInsn(
                                                Opcodes.GETSTATIC,
                                                companionOuterInternalName,
                                                companionFieldName,
                                                "L$hostInternalName;",
                                            )
                                        } else {
                                            visitFieldInsn(
                                                Opcodes.GETSTATIC,
                                                hostInternalName,
                                                "INSTANCE",
                                                "L$hostInternalName;",
                                            )
                                        }
                                        loadArgs(fwdParamDescriptors, firstSlot = 1)
                                        visitMethodInsn(
                                            Opcodes.INVOKEVIRTUAL,
                                            hostInternalName,
                                            hostName,
                                            descriptor,
                                            false,
                                        )
                                    }
                                    emitReturn(fwdReturnDescriptor)
                                }
                            }
                        }
                    }
                }
            }

            // One new reduced-arity INSTANCE method per trailing-default-suffix overload among the
            // companion's own methods -- identical shape to ModuleFacadeRuntimeBacking's own use of
            // DefaultForwarderRuntimeBacking, just landing on THIS (case-class companion) module class.
            for (forwarder in spec.defaultForwarders) {
                val reason = DefaultForwarderRuntimeBacking.verify(
                    forwarder,
                    hostClassBytes(forwarder.hostInternalName),
                )
                if (reason != null) {
                    skippedForwarders += reason
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        this.emitBody(forwarder)
                    }
                }
            }

            // One new INSTANCE method per operator-alias forwarder among the companion's own methods --
            // identical shape to ModuleFacadeRuntimeBacking's own use of OperatorAliasRuntimeBacking, just
            // landing on THIS (case-class companion) module class.
            for (alias in spec.operatorAliases) {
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
            for (forwarder in spec.fieldForwarders) {
                val reason = CompanionFieldRuntimeBacking.verify(
                    forwarder,
                    hostClassBytes(forwarder.fieldOwnerInternalName),
                )
                if (reason != null) {
                    skippedForwarders += reason
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        CompanionFieldRuntimeBacking.emitBody(this, forwarder)
                    }
                }
            }
        }
    }

// ---- Task 2: augmenting kotlinc's root class ----

    /** name -> descriptor for declared fields, plus the set of declared `<init>` descriptors. */
    private data class RootShape(val fieldDescriptors: Map<String, String>, val ctorDescriptors: Set<String>)

    /** Reads [rootClassBytes]' declared fields and constructors without visiting any code — the "descriptor safety rule". */
    private fun readRootShape(rootClassBytes: ByteArray): RootShape {
        val fields = mutableMapOf<String, String>()
        val ctors = mutableSetOf<String>()
        ClassReader(rootClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    fields[name] = descriptor
                    return null
                }

                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name == "<init>") ctors += descriptor
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return RootShape(fields, ctors)
    }

    private fun MethodVisitor.emitProductElementSwitch(root: String, accessors: List<RuntimeBackingSpec.Accessor>) {
        visitVarInsn(Opcodes.ILOAD, 1)
        val labels = Array(accessors.size) { Label() }
        val default = Label()
        visitTableSwitchInsn(0, accessors.size - 1, default, *labels)
        for ((index, accessor) in accessors.withIndex()) {
            visitLabel(labels[index])
            visitVarInsn(Opcodes.ALOAD, 0)
            visitFieldInsn(Opcodes.GETFIELD, root, accessor.name, accessor.descriptor)
            box(accessor.descriptor)
            visitInsn(Opcodes.ARETURN)
        }
        visitLabel(default)
        throwIndexOutOfBounds(indexSlot = 1)
    }

    private fun MethodVisitor.emitProductElementNameSwitch(accessors: List<RuntimeBackingSpec.Accessor>) {
        visitVarInsn(Opcodes.ILOAD, 1)
        val labels = Array(accessors.size) { Label() }
        val default = Label()
        visitTableSwitchInsn(0, accessors.size - 1, default, *labels)
        for ((index, accessor) in accessors.withIndex()) {
            visitLabel(labels[index])
            visitLdcInsn(accessor.name)
            visitInsn(Opcodes.ARETURN)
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
        spec: RuntimeBackingSpec,
        rootClassBytes: ByteArray,
        hostClassBytes: (String) -> ByteArray? = { null },
    ): BackingResult<Applied> {
        val shape = readRootShape(rootClassBytes)
        val root = spec.rootInternalName

        val realDescriptors = mutableListOf<String>()
        for ((name) in spec.accessors) {
            val real = shape.fieldDescriptors[name] ?: return BackingResult.Skipped(
                "kettle: $root has no field '$name'; runtime backing skipped",
            )
            realDescriptors += real
        }
        val ctorDescriptor = "(" + realDescriptors.joinToString("") + ")V"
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
            addInterfaces = listOf(PRODUCT_INTERNAL_NAME, SERIALIZABLE_INTERNAL_NAME),
        ) {
            for ((name, descriptor) in realAccessors) {
                method(name, "()$descriptor") {
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitFieldInsn(Opcodes.GETFIELD, root, name, descriptor)
                    visitInsn(Type.getType(descriptor).getOpcode(Opcodes.IRETURN))
                }
            }

            for ((index, accessor) in realAccessors.withIndex()) {
                method("_${index + 1}", "()${accessor.descriptor}") {
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitFieldInsn(Opcodes.GETFIELD, root, accessor.name, accessor.descriptor)
                    visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcodes.IRETURN))
                }
            }

            method("copy", "(" + realAccessors.joinToString("") { it.descriptor } + ")$rootDesc") {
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
                method("copy", "($supplied)$rootDesc") {
                    constructFromSuppliedAndFields(root, ctorDescriptor, realAccessors, suppliedIndices)
                }
            }

            method("canEqual", "(Ljava/lang/Object;)Z") {
                visitVarInsn(Opcodes.ALOAD, 1)
                visitTypeInsn(Opcodes.INSTANCEOF, root)
                visitInsn(Opcodes.IRETURN)
            }

            method("productArity", "()I") {
                pushInt(realAccessors.size)
                visitInsn(Opcodes.IRETURN)
            }

            method("productPrefix", "()Ljava/lang/String;") {
                visitLdcInsn(spec.simpleName)
                visitInsn(Opcodes.ARETURN)
            }

            method("productElement", "(I)Ljava/lang/Object;") {
                emitProductElementSwitch(root, realAccessors)
            }

            method("productElementName", "(I)Ljava/lang/String;") {
                emitProductElementNameSwitch(realAccessors)
            }

            method("productIterator", "()Lscala/collection/Iterator;") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(
                    Opcodes.INVOKESTATIC,
                    PRODUCT_INTERNAL_NAME,
                    "productIterator\$",
                    "(L$PRODUCT_INTERNAL_NAME;)Lscala/collection/Iterator;",
                    true,
                )
                visitInsn(Opcodes.ARETURN)
            }

            method("productElementNames", "()Lscala/collection/Iterator;") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(
                    Opcodes.INVOKESTATIC,
                    PRODUCT_INTERNAL_NAME,
                    "productElementNames\$",
                    "(L$PRODUCT_INTERNAL_NAME;)Lscala/collection/Iterator;",
                    true,
                )
                visitInsn(Opcodes.ARETURN)
            }
        }

        val skippedForwarders = mutableListOf<String>()
        val moduleBytes = moduleClass(spec, ctorDescriptor, hostClassBytes, skippedForwarders)
        return BackingResult.Backed(Applied(augmentedRoot, moduleBytes, skippedForwarders))
    }
}
