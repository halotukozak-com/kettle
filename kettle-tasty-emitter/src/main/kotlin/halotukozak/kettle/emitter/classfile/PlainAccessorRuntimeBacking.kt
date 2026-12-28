package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.kotlinGetterName
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * Generates real, executable JVM bytecode for a PLAIN (non-case, non-enum) Kotlin class's own constructor
 * `val`/`var` property accessors, on the class's own root (not a companion/module). `Scala3TreePickler`
 * already pickles [Scala3ClassDef.values][halotukozak.kettle.model.scala3.Scala3ClassDef.values] as real
 * class-body `VALDEF` members regardless of case-ness, so e.g. `class Box<out T>(val value: T)`'s `.value`
 * genuinely TYPECHECKS from Scala 3 today — [RuntimeBackingSpec] simply never gave it a runtime
 * implementation, a real, reproduced `NoSuchMethodError`.
 *
 * The fix reuses [CaseClassRuntimeBacking]'s proven case-accessor shape verbatim (`ALOAD 0; GETFIELD
 * root.name descriptor; <return>`): a constructor property's backing field is always named exactly the
 * property name, so no getter-name translation (unlike [ModuleFacadeRuntimeBacking]'s `hostName`) is
 * needed there.
 *
 * A class-BODY property's backing field can be named differently — a DELEGATED property (`val x by lazy {
 * ... }`) compiles a field literally named `x$delegate`, holding the wrapped `Lazy<T>` instance, never a
 * same-named `T`-typed field; this also covers any other body property whose getter does real work beyond
 * a trivial field read. Falls back to `INVOKEVIRTUAL`ing the real JavaBean-style getter ([kotlinGetterName])
 * whenever no same-named field exists. A MUTABLE (`var`) body property gets a real `<name>_=(T)Unit`
 * setter the same way, backing the `MUTABLE`-flagged VALDEF + sibling setter DEFDEF
 * `Scala3TreePickler.mutableSetterDefDef` pickles ([kotlinSetterName]/[ResolvedSetter]).
 *
 * Deliberately does NOT attempt a plain class's own companion — stays the out-of-scope shape
 * `RuntimeBackingSpecTest` documents ("of returns null only for a plain class with a companion").
 */
internal object PlainAccessorRuntimeBacking {
    /** A box class descriptor -> its primitive descriptor and the `<primitive>Value` unboxing method. */
    private val UNBOXED = listOf(
        Triple("Ljava/lang/Boolean;", "Z", "booleanValue"),
        Triple("Ljava/lang/Byte;", "B", "byteValue"),
        Triple("Ljava/lang/Character;", "C", "charValue"),
        Triple("Ljava/lang/Short;", "S", "shortValue"),
        Triple("Ljava/lang/Integer;", "I", "intValue"),
        Triple("Ljava/lang/Long;", "J", "longValue"),
        Triple("Ljava/lang/Float;", "F", "floatValue"),
        Triple("Ljava/lang/Double;", "D", "doubleValue"),
    ).associate { [box, primitive, method] -> Descriptor(box) to (Descriptor(primitive) to NES(method)) }

    /**
     * kotlinc erases a `Nothing`- or `Nothing?`-typed property to `java.lang.Void` on the host, where scalac keeps
     * `scala.runtime.Nothing$` and `scala.runtime.Null$`.
     */
    private fun Descriptor.withHostNothing(): Descriptor =
        if (this in JvmTypes.SCALA_NOTHING_DESCRIPTORS) JvmTypes.VOID_DESCRIPTOR else this

    private const val MAX_SUPERCLASS_CHAIN_HOPS = 16

    private fun superclassBytes(classBytes: ByteArray, hostClassBytes: (JvmInternalName) -> ByteArray?): ByteArray? {
        val superName = ClassReader(classBytes).superName
        if (superName == JvmTypes.OBJECT) return null
        return hostClassBytes(superName)
    }

    /** Final, non-private instance methods declared anywhere up [rootClassBytes]' superclass chain, as far
     *  as [hostClassBytes] can read it. A subclass that re-declares one of these fails to load with
     *  IncompatibleClassChangeError, and kotlinc's own final Java-interop bridges (`size()` over
     *  `getSize()`) already dispatch virtually to the subclass's getter, so no accessor is needed there. */
    private fun inheritedFinalMethods(
        rootClassBytes: ByteArray,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): Set<NonEmptyString> {
        val firstHostBytes = superclassBytes(rootClassBytes, hostClassBytes)
        return generateSequence(firstHostBytes) { bytes -> superclassBytes(bytes, hostClassBytes) }
            .take(MAX_SUPERCLASS_CHAIN_HOPS)
            .flatMap { ClassMemberTable.read(it).finalInstanceMethods }
            .toSet()
    }

    /** Where a resolved accessor's real value comes from — a same-named field (the common case,
     *  `GETFIELD`), or a JavaBean-style getter method when no same-named field exists (a
     *  delegated property, or any other body property whose getter does real work). */
    private sealed interface ResolvedAccessor {
        val name: NonEmptyString
        val descriptor: Descriptor

        data class Field(
            override val name: NonEmptyString,
            override val descriptor: Descriptor,
            /** The real field's descriptor: a class where [descriptor] is `Object` for a nullable `AnyVal` class. */
            val hostDescriptor: Descriptor = descriptor,
        ) : ResolvedAccessor

        data class Getter(
            override val name: NonEmptyString,
            override val descriptor: Descriptor,
            val getterMethodName: NonEmptyString,
            val hostDescriptor: Descriptor = descriptor,
            /** The `<primitive>Value` method unboxing a box-typed host getter into a primitive [descriptor]. */
            val unboxMethod: NonEmptyString? = null,
            /** [hostDescriptor] is the underlying type of the value class [descriptor], boxed with its `box-impl`. */
            val boxesValueClass: Boolean = false,
        ) : ResolvedAccessor
    }

    /** Where a resolved MUTABLE accessor's write goes — a same-named field (`PUTFIELD`), or a JavaBean-style
     *  setter method when no same-named field exists (the write-side mirror of [ResolvedAccessor]).
     *  Resolved independently of the accessor's own getter — in practice a real Kotlin `var` always compiles
     *  both `getX()`/`setX()` (or both are absent) together, but the DESCRIPTOR SAFETY RULE still applies
     *  per direction: a readable-but-unresolvable-to-write property keeps its getter and simply has no
     *  setter emitted, never bytecode that lies. */
    private sealed interface ResolvedSetter {
        val name: NonEmptyString
        val descriptor: Descriptor

        data class Field(
            override val name: NonEmptyString,
            override val descriptor: Descriptor,
            /** The real field's descriptor: `java.lang.Void` where [descriptor] is scalac's `Nothing$` or `Null$`. */
            val hostDescriptor: Descriptor = descriptor,
        ) : ResolvedSetter

        data class Setter(
            override val name: NonEmptyString,
            override val descriptor: Descriptor,
            val setterMethodName: NonEmptyString,
            /** The real setter's parameter descriptor: a primitive when [descriptor] is its box class. */
            val hostParamDescriptor: Descriptor = descriptor,
            /** [hostParamDescriptor] is the underlying type of the value class [descriptor], read with `unbox-impl`. */
            val unboxesValueClass: Boolean = false,
        ) : ResolvedSetter
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real root `.class`) with one accessor method per
     * [RuntimeBackingSpec.PlainAccessors.accessors] entry. Tries a same-named field first (`GETFIELD`, the common case,
     * matching [CaseClassRuntimeBacking.apply]'s own proven shape), then falls back to `INVOKEVIRTUAL`ing
     * the real JavaBean-style getter method when no same-named field exists — the
     * DESCRIPTOR SAFETY RULE either way: an accessor resolving to neither a matching field NOR a matching
     * getter method is SKIPPED (not emitted as bytecode that lies), and only the accessors that resolve
     * cleanly are backed — a single unrepresentable property does not sacrifice every other property on the
     * same class. An accessor whose exact name+descriptor an ancestor already declares final (readable via
     * [hostClassBytes]) is not written either — the JVM forbids re-declaring it, and the inherited final
     * bridge already dispatches virtually to this class's own getter.
     */
    fun apply(
        spec: RuntimeBackingSpec.PlainAccessors,
        rootClassBytes: ByteArray,
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
    ): BackingResult<ByteArray> {
        val root = spec.rootInternalName
        val table = ClassMemberTable.read(rootClassBytes)

        val realAccessors = resolveAccessors(spec, table)
        val realSetters = resolveSetters(spec, table)
        val alreadyBacked = spec.accessors.any { it.isDeclaredUnderItsJvmGetterName(table) }
        if (realAccessors.isEmpty() && realSetters.isEmpty() && alreadyBacked) {
            return BackingResult.Backed(rootClassBytes)
        }
        if (realAccessors.isEmpty()) {
            return BackingResult.Skipped(
                "kettle: $root has none of its expected fields or getter methods " +
                    "(${spec.accessors.map { it.name }}); runtime backing skipped",
            )
        }

        val inheritedFinal = inheritedFinalMethods(rootClassBytes, hostClassBytes)
        val accessorsToWrite = realAccessors.filterNot {
            NES("${it.name}()${it.descriptor}") in
                inheritedFinal
        }
        val settersToWrite = realSetters.filterNot {
            NES($$"$${it.name}_$eq($${it.descriptor})V") in inheritedFinal
        }
        if (accessorsToWrite.isEmpty() && settersToWrite.isEmpty()) return BackingResult.Backed(rootClassBytes)

        val hostIsInterface = ClassReader(rootClassBytes).access.isInterface
        val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = []) {
            for (accessor in accessorsToWrite) {
                accessorMethod(root, accessor, hostIsInterface)
            }
            for (setter in settersToWrite) {
                setterMethod(root, setter, hostIsInterface)
            }
        }
        return BackingResult.Backed(augmentedRoot)
    }

    /** The class already declares the accessor under the renamed getter's name: the Scala member needs no forwarder. */
    private fun RuntimeBackingSpec.Accessor.isDeclaredUnderItsJvmGetterName(table: ClassMemberTable): Boolean =
        jvmGetterName != null && table.methods[NES("$jvmGetterName${descriptor.asNoArgMethodDescriptor()}")] == false

    private fun resolveAccessors(
        spec: RuntimeBackingSpec.PlainAccessors,
        table: ClassMemberTable,
    ): List<ResolvedAccessor> {
        val fieldDescriptors = table.instanceFields
        return spec.accessors.mapNotNull { accessor ->
            when (val getter = accessor.jvmGetterName) {
                null -> resolveOwnAccessor(accessor, fieldDescriptors, table)

                else -> boxedTwin(accessor, getter, table) ?: nothingTwin(accessor, getter, table)
                    ?: mangledTwin(accessor, getter, table) ?: boxingMangledTwin(accessor, getter, table)
            }
        }
    }

    private fun resolveOwnAccessor(
        accessor: RuntimeBackingSpec.Accessor,
        fieldDescriptors: Map<NonEmptyString, Descriptor>,
        table: ClassMemberTable,
    ): ResolvedAccessor? = when (val real = fieldDescriptors[accessor.name]) {
        null -> {
            val getterName = kotlinGetterName(accessor.name)
            val hostDescriptor = accessor.hostDescriptor ?: accessor.descriptor.withHostNothing()
            val getterDescriptor = hostDescriptor.asNoArgMethodDescriptor()
            if (table.methods[NES("$getterName$getterDescriptor")] == false) {
                ResolvedAccessor.Getter(accessor.name, accessor.descriptor, getterName, hostDescriptor)
            } else {
                // kotlinc mangles a value-class-typed getter (`getLm-OiqZhf4`); take it only when unambiguous.
                table
                    .mangledCandidates(getterName, getterDescriptor, static = false)
                    .singleOrNull()
                    ?.let { real ->
                        ResolvedAccessor.Getter(accessor.name, accessor.descriptor, real, hostDescriptor)
                    } ?: boxedGetter(accessor, getterName, table)
            }
        }

        else -> if (accessor.hostDescriptor != null) {
            ResolvedAccessor.Field(accessor.name, accessor.descriptor, real)
        } else {
            ResolvedAccessor.Field(accessor.name, real)
        }
    }

    /**
     * A primitive-typed property whose real getter returns the box class: `IntRange.start` overrides the generic
     * `ClosedRange<Int>.start`, so kotlinc compiles it to `getStart()Integer`, while scalac calls `start()I`.
     */
    private fun boxedGetter(
        accessor: RuntimeBackingSpec.Accessor,
        getterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedAccessor.Getter? {
        val [box, unbox] = UNBOXED.entries.firstOrNull { it.value.first == accessor.descriptor }?.let {
            it.key to it.value.second
        } ?: return null
        return if (table.methods[NES("$getterName${box.asNoArgMethodDescriptor()}")] == false) {
            ResolvedAccessor.Getter(accessor.name, accessor.descriptor, getterName, box, unbox)
        } else {
            null
        }
    }

    /**
     * `override val v: Int` of a generic `Box<Int>` compiles to `getV()Integer`, while the Scala member is named after
     * the getter and erases to `getV()I`; the twin unboxes the real getter's result.
     */
    private fun boxedTwin(
        accessor: RuntimeBackingSpec.Accessor,
        getterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedAccessor.Getter? {
        val [box, unbox] = UNBOXED.entries.firstOrNull { it.value.first == accessor.descriptor }?.let {
            it.key to it.value.second
        } ?: return null
        return if (table.methods[NES("$getterName${accessor.descriptor.asNoArgMethodDescriptor()}")] == null &&
            table.methods[NES("$getterName${box.asNoArgMethodDescriptor()}")] == false
        ) {
            ResolvedAccessor.Getter(getterName, accessor.descriptor, getterName, box, unbox)
        } else {
            null
        }
    }

    /**
     * `override val v: Nothing` of a generic `Box<Nothing>` compiles to `getV()Void`, while the Scala member erases to
     * `getV()Nothing$`; the twin casts the real getter's result.
     */
    private fun nothingTwin(
        accessor: RuntimeBackingSpec.Accessor,
        getterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedAccessor.Getter? {
        val host = accessor.descriptor.withHostNothing()
        return if (host != accessor.descriptor &&
            table.methods[NES("$getterName${accessor.descriptor.asNoArgMethodDescriptor()}")] == null &&
            table.methods[NES("$getterName${host.asNoArgMethodDescriptor()}")] == false
        ) {
            ResolvedAccessor.Getter(getterName, accessor.descriptor, getterName, host)
        } else {
            null
        }
    }

    /**
     * `override var v: Id` of a generic `Cell<Id>` compiles to the name-mangled `getV-hash()I` next to a boxed `getV()`,
     * while the Scala member is named after the getter and erases to `getV()I`; the twin calls the mangled getter.
     */
    private fun mangledTwin(
        accessor: RuntimeBackingSpec.Accessor,
        getterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedAccessor.Getter? {
        val descriptor = accessor.descriptor.asNoArgMethodDescriptor()
        if (table.methods[NES("$getterName$descriptor")] != null) return null
        return table
            .mangledCandidates(getterName, descriptor, static = false)
            .singleOrNull()
            ?.let { real -> ResolvedAccessor.Getter(getterName, accessor.descriptor, real, accessor.descriptor) }
    }

    /**
     * `override var v: Id` of a generic `Cell<Id>` over a value class that stays boxed in Scala compiles to the
     * name-mangled `getV-hash()Underlying`; the twin named after the getter boxes its result with `box-impl`.
     */
    private fun boxingMangledTwin(
        accessor: RuntimeBackingSpec.Accessor,
        getterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedAccessor.Getter? {
        if (table.methods[NES("$getterName${accessor.descriptor.asNoArgMethodDescriptor()}")] != null) return null
        val [real, underlying] = table.mangledNoArgGetters(getterName).singleOrNull() ?: return null
        return ResolvedAccessor.Getter(
            getterName,
            accessor.descriptor,
            real,
            underlying,
            boxesValueClass = true,
        )
    }

    /** `override var v: Id` compiles to `setV-hash(Underlying)V`; the setter unboxes the value class with `unbox-impl`. */
    private fun boxingMangledSetter(
        accessor: RuntimeBackingSpec.Accessor,
        setterName: NonEmptyString,
        table: ClassMemberTable,
        underlyingFilter: Descriptor? = null,
    ): ResolvedSetter? {
        val candidates = table
            .mangledSingleParamSetters(setterName)
            .filter { underlyingFilter == null || it.second == underlyingFilter }
        val [real, underlying] = candidates.singleOrNull() ?: return null
        return ResolvedSetter.Setter(accessor.name, accessor.descriptor, real, underlying, unboxesValueClass = true)
    }

    private fun resolveSetters(
        spec: RuntimeBackingSpec.PlainAccessors,
        table: ClassMemberTable,
    ): List<ResolvedSetter> {
        val fieldDescriptors = table.instanceFields
        // The write-side mirror, only attempted for a MUTABLE
        // accessor -- a same-named field first (PUTFIELD, matching the getter's own GETFIELD fast path),
        // falling back to the real JavaBean-style setter method, then its own mangled fallback.
        return spec.accessors.filter { it.isMutable }.mapNotNull { accessor ->
            when (
                val real = fieldDescriptors[accessor.name]
            ) {
                null -> {
                    val setterName = kotlinSetterName(accessor.name)
                    val setterDescriptor = Descriptor("(${accessor.descriptor})V")
                    if (table.methods[NES("$setterName$setterDescriptor")] == false) {
                        ResolvedSetter.Setter(accessor.name, accessor.descriptor, setterName)
                    } else {
                        table
                            .mangledCandidates(setterName, setterDescriptor, static = false)
                            .singleOrNull()
                            ?.let { real ->
                                ResolvedSetter.Setter(accessor.name, accessor.descriptor, real)
                            } ?: hostTypedSetter(accessor, setterName, table)
                    }
                }

                else -> if (real == accessor.descriptor.withHostNothing() || accessor.hostDescriptor != null) {
                    ResolvedSetter.Field(accessor.name, accessor.descriptor, real)
                } else {
                    boxingMangledSetter(accessor, kotlinSetterName(accessor.name), table, underlyingFilter = real)
                        ?: ResolvedSetter.Field(accessor.name, real)
                }
            }
        }
    }

    /** A box-typed property whose real setter takes the primitive (a delegated `Cell<Int>` compiles
     *  `getValue(): Integer` next to `setValue(int)`); the accessor unboxes before calling it. */
    private fun unboxedSetter(
        accessor: RuntimeBackingSpec.Accessor,
        setterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedSetter? {
        val [primitive] = UNBOXED[accessor.descriptor] ?: return null
        return if (table.methods[NES("$setterName($primitive)V")] == false) {
            ResolvedSetter.Setter(accessor.name, accessor.descriptor, setterName, primitive)
        } else {
            null
        }
    }

    private fun hostTypedSetter(
        accessor: RuntimeBackingSpec.Accessor,
        setterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedSetter? = unboxedSetter(accessor, setterName, table) ?: nothingSetter(accessor, setterName, table)
        ?: boxingMangledSetter(accessor, setterName, table)

    /** A `Nothing?`-typed property whose real setter takes `Void`, where the Scala member takes `Null$`. */
    private fun nothingSetter(
        accessor: RuntimeBackingSpec.Accessor,
        setterName: NonEmptyString,
        table: ClassMemberTable,
    ): ResolvedSetter? {
        val host = accessor.descriptor.withHostNothing()
        return if (host != accessor.descriptor && table.methods[NES("$setterName($host)V")] == false) {
            ResolvedSetter.Setter(accessor.name, accessor.descriptor, setterName, host)
        } else {
            null
        }
    }

    private fun ClassFileEditor.Emitter.accessorMethod(
        root: JvmInternalName,
        accessor: ResolvedAccessor,
        hostIsInterface: Boolean,
    ) {
        method(accessor.name, accessor.descriptor.asNoArgMethodDescriptor()) {
            visitVarInsn(Opcode.ALOAD, 0)
            when (accessor) {
                is ResolvedAccessor.Field ->
                    visitFieldInsn(Opcode.GETFIELD, root, accessor.name, accessor.hostDescriptor)

                is ResolvedAccessor.Getter -> {
                    visitMethodInsn(
                        if (hostIsInterface) Opcode.INVOKEINTERFACE else Opcode.INVOKEVIRTUAL,
                        root,
                        accessor.getterMethodName,
                        accessor.hostDescriptor.asNoArgMethodDescriptor(),
                        hostIsInterface,
                    )
                    when {
                        accessor.boxesValueClass -> {
                            val box = Type.getType(accessor.descriptor).internalName
                            visitMethodInsn(
                                Opcode.INVOKESTATIC,
                                box,
                                JvmNames.BOX_IMPL,
                                Descriptor("(${accessor.hostDescriptor})L$box;"),
                                false,
                            )
                        }

                        accessor.unboxMethod != null -> visitMethodInsn(
                            Opcode.INVOKEVIRTUAL,
                            Type.getType(accessor.hostDescriptor).internalName,
                            accessor.unboxMethod,
                            Descriptor("()${accessor.descriptor}"),
                            false,
                        )

                        accessor.hostDescriptor != accessor.descriptor ->
                            visitTypeInsn(Opcode.CHECKCAST, Type.getType(accessor.descriptor).internalName)
                    }
                }
            }
            visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcode.IRETURN))
        }
    }

    /** Unboxes a box-typed argument into the host's primitive, or casts it to the host's `Void`. */
    private fun MethodVisitor.convertToHostParam(setter: ResolvedSetter.Setter) {
        if (setter.unboxesValueClass) {
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                Type.getType(setter.descriptor).internalName,
                JvmNames.UNBOX_IMPL,
                Descriptor("()${setter.hostParamDescriptor}"),
                false,
            )
            return
        }
        if (setter.hostParamDescriptor == setter.descriptor) return
        val unboxing = UNBOXED[setter.descriptor]
        if (unboxing != null) {
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                Type.getType(setter.descriptor).internalName,
                unboxing.second,
                Descriptor("()${setter.hostParamDescriptor}"),
                false,
            )
        } else {
            visitTypeInsn(Opcode.CHECKCAST, Type.getType(setter.hostParamDescriptor).internalName)
        }
    }

    private fun ClassFileEditor.Emitter.setterMethod(
        root: JvmInternalName,
        setter: ResolvedSetter,
        hostIsInterface: Boolean,
    ) {
        // NameTransformer encoding: TASTY's own
        // setter name stays the bare `x_=` (Scala3TreePickler.mutableSetterDefDef's own name,
        // matching real dotc's own TASTY spelling, measured by MutablePropertyGroundTruthTest),
        // but real scalac's OWN compiled JVM method name encodes the symbolic `=` character to
        // `$eq` -- `x_$eq`, not the bare `x_=` -- or a real consumer's compiled call site finds
        // no such method (measured: NoSuchMethodError: Counter.label_$eq(...) before this fix).
        // The suffix is always exactly "_=" (never a general operator name), so a fixed
        // substitution suffices -- no need for RuntimeBackingSpec's own general per-character
        // scalaJvmName encoder.
        method(NES($$"$${setter.name}_$eq"), Descriptor("(${setter.descriptor})V")) {
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Type.getType(setter.descriptor).getOpcode(Opcode.ILOAD), 1)
            when (setter) {
                is ResolvedSetter.Field -> {
                    if (setter.hostDescriptor != setter.descriptor) {
                        visitTypeInsn(Opcode.CHECKCAST, Type.getType(setter.hostDescriptor).internalName)
                    }
                    visitFieldInsn(Opcode.PUTFIELD, root, setter.name, setter.hostDescriptor)
                }

                is ResolvedSetter.Setter -> {
                    convertToHostParam(setter)
                    visitMethodInsn(
                        if (hostIsInterface) Opcode.INVOKEINTERFACE else Opcode.INVOKEVIRTUAL,
                        root,
                        setter.setterMethodName,
                        Descriptor("(${setter.hostParamDescriptor})V"),
                        hostIsInterface,
                    )
                }
            }
            visitInsn(Opcode.RETURN)
        }
    }
}
