@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.NewArrayType
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC
import halotukozak.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitSuspendCheckedBoxReturn
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitTransplantedBody
import halotukozak.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitUnboxImpl
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Ok
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Skip
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.castNothingArg
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.getterSourcedSuperInit
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.isKotlinDefaultDispatchCtor
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgs
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgsBridgingNothing
import halotukozak.kettle.emitter.classfile.ObjectTypeOverloadRuntimeBacking.isModuleOf
import halotukozak.kettle.emitter.classfile.ObjectTypeOverloadRuntimeBacking.loadHostInstance
import halotukozak.kettle.emitter.classfile.ObjectTypeOverloadRuntimeBacking.loadModuleInstance
import halotukozak.kettle.emitter.classfile.SuspendRuntimeBacking.emitBoxedValueClassReturn
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.removeSuffix
import halotukozak.kettle.util.removeSurrounding
import org.objectweb.asm.Label

/**
 * Generates real, executable JVM bytecode for a `$package` facade or a plain Kotlin `object`'s module
 * class: `MODULE$` (from [ClassFileEditor.moduleClass]) plus one thin forwarding method per member.
 *
 * Following [CaseClassRuntimeBacking], a forwarder is emitted ONLY when the real, kotlinc-emitted host `.class`
 * declares the exact `name + descriptor` it targets, with the expected `STATIC`-ness — anything else is SKIPPED with a
 * reason rather than emitted as bytecode that lies (a wrong forwarder is a `NoSuchMethodError` at the
 * consumer's runtime, which no typecheck catches).
 *
 * Forwarding shapes, grounded in measured facts:
 * ```
 * // static host (a file facade): ALOAD 1..N; INVOKESTATIC host.name descriptor; <return>
 * // instance host (a plain object): GETSTATIC host.INSTANCE Lhost;; ALOAD 1..N; INVOKEVIRTUAL host.name descriptor; <return>
 * ```
 */
internal object ModuleFacadeRuntimeBacking {
    /** [apply]'s payload. [moduleBytes] is the freshly built module class; [skippedMembers] names every
     *  forwarder that was NOT emitted, and [refusedReifiedHosts] the reified hosts among them whose variant the
     *  bytecode rewrite refused; [extraClasses] are the classes the emitted forwarders instantiate, by
     *  internal name, that the caller must write next to the module class. */
    class Applied(
        val moduleBytes: ByteArray,
        val skippedMembers: List<String>,
        val extraClasses: Map<JvmInternalName, ByteArray> = emptyMap(),
        val refusedReifiedHosts: List<RuntimeBackingPass.RefusedReifiedHost> = [],
    )

    /**
     * A refusal reason when the parameters the rewriter found reaching a `typeOf` marker differ from the ones the
     * signature promised a `KType` for, else `null`. The two are computed from the same bytecode by different code,
     * so a mismatch is a bug that must not reach a consumer as a wrongly-typed forwarder.
     */
    private fun kTypeMismatch(
        result: ReifiedClassVariantRewriter.Result.Ok,
        promised: List<NonEmptyString>,
        name: NonEmptyString,
    ): String? = ifOrNull(result.kTypeParameters.toSet() != promised.toSet()) {
        "kettle: $name was signed with KTypeOf evidence for $promised but its body reaches typeOf for " +
            "${result.kTypeParameters}; skipped"
    }

    /**
     * How a rewritten instance host reaches the object whose method it replays: through the companion's static field
     * on its outer class, or through the object's `INSTANCE`. `null` for a static host, which has none.
     */
    private fun hostInstanceLoader(forwarder: RuntimeBackingSpec.Forwarder): ((MethodVisitor) -> Unit)? =
        ifOrNull(!forwarder.hostIsStatic) {
            { visitor ->
                val outer = forwarder.companionOuterInternalName
                val field = forwarder.companionFieldName
                if (outer != null && field != null) {
                    visitor.visitFieldInsn(
                        Opcode.GETSTATIC,
                        outer,
                        field,
                        Descriptor("L${forwarder.hostInternalName};"),
                    )
                } else {
                    visitor.visitFieldInsn(
                        Opcode.GETSTATIC,
                        forwarder.hostInternalName,
                        JvmNames.INSTANCE,
                        Descriptor("L${forwarder.hostInternalName};"),
                    )
                }
            }
        }

    private fun MethodVisitor.loadArgs(args: List<Type>, firstSlot: Int) = args.fold(firstSlot) { slot, arg ->
        visitVarInsn(arg.getOpcode(Opcode.ILOAD), slot)
        slot + arg.size
    }

    private val SCALA_NOTHING_DESCRIPTOR = Descriptor("Lscala/runtime/Nothing$;")
    private val JAVA_VOID_DESCRIPTOR = Descriptor("Ljava/lang/Void;")

    /** Emits `CHECKCAST java/lang/Void` exactly when [facadeParam] is scalac's own `Nothing$` shape and
     *  [hostParam] is kotlinc's real `Void` shape -- the verifier rejects passing a `scala.runtime.Nothing$`
     *  -typed reference where `java.lang.Void` is declared, even though a value of either type can only
     *  ever be `null`, so the cast never fails at runtime. */
    private fun MethodVisitor.castNothingArg(facadeParam: Type, hostParam: Type) {
        if (facadeParam.descriptor == SCALA_NOTHING_DESCRIPTOR && hostParam.descriptor == JAVA_VOID_DESCRIPTOR) {
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Void"))
        }
    }

    /** The return-position mirror of [castNothingArg]: emits `CHECKCAST scala/runtime/Nothing$` exactly
     *  when the real host method just returned a `Void` and the facade declares scalac's `Nothing$` shape. */
    private fun MethodVisitor.castNothingReturn(facadeReturn: Descriptor, hostReturn: Descriptor) {
        if (hostReturn == JAVA_VOID_DESCRIPTOR && facadeReturn == SCALA_NOTHING_DESCRIPTOR) {
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("scala/runtime/Nothing$"))
        }
    }

    /** Emits `CHECKCAST` to [hostParam] when the facade declares a different class for the argument than the
     *  host: a type parameter with several interface bounds erases to the interface dotc picks on the facade
     *  and to the first bound on the host. */
    private fun MethodVisitor.castBoundArg(facadeParam: Type, hostParam: Type) {
        if (isBoundErasureDivergence(facadeParam, hostParam)) {
            visitTypeInsn(Opcode.CHECKCAST, hostParam.internalName)
        }
    }

    /** The return-position mirror of [castBoundArg]: casts the host's result to the facade's declared class. */
    private fun MethodVisitor.castBoundReturn(facadeReturn: Type, hostReturn: Type) {
        if (isBoundErasureDivergence(facadeReturn, hostReturn)) {
            visitTypeInsn(Opcode.CHECKCAST, facadeReturn.internalName)
        }
    }

    private fun isBoundErasureDivergence(facade: Type, host: Type): Boolean =
        facade.descriptor != host.descriptor && facade.descriptor.startsWith("L") && host.descriptor.startsWith("L") &&
            host.descriptor != JAVA_VOID_DESCRIPTOR && facade.descriptor != SCALA_NOTHING_DESCRIPTOR

    /** [loadArgs], but casts each loaded argument from its facade-declared shape to its host-declared shape
     *  via [castNothingArg] -- a true no-op (zero extra bytecode) whenever [facadeParams] and
     *  [hostParam] agree position for position, which is every def without a Nothing component. */
    private fun MethodVisitor.loadArgsBridgingNothing(
        facadeParams: List<Type>,
        hostParam: List<Type>,
        firstSlot: Int,
    ) {
        var slot = firstSlot
        for ([index, type] in facadeParams.withIndex()) {
            if (isModuleOf(type, hostParam[index])) {
                loadHostInstance(hostParam[index])
            } else {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
                castNothingArg(type, hostParam[index])
                castBoundArg(type, hostParam[index])
            }
            slot += type.size
        }
    }

    /** [loadArgs], but `INVOKEVIRTUAL`s `kotlin/Result.unbox-impl` immediately after loading any argument
     *  whose facade-descriptor-level index is in [bridgedIndices] -- a suspend forwarder's own
     *  direct-position `kotlin.Result` parameter, reusing [DirectBoxBridgeRuntimeBacking.emitUnboxImpl]
     *  verbatim. An empty [bridgedIndices] behaves identically to plain [loadArgs]. When [hostArgs]
     *  is supplied, also applies [castNothingArg] per position, the same Nothing/Void bridge
     *  [loadArgsBridgingNothing] applies to an ordinary forwarder -- null (the default) skips it, since a
     *  suspend forwarder's return is already bare `Object` on both sides and needs no such bridge. */
    private fun MethodVisitor.loadArgsBridgingDirect(
        types: List<Type>,
        firstSlot: Int,
        bridgedIndices: Set<Int>,
        hostArgs: List<Type>? = null,
    ) {
        var slot = firstSlot
        for ([index, type] in types.withIndex()) {
            if (hostArgs != null && isModuleOf(type, hostArgs[index])) {
                loadHostInstance(hostArgs[index])
            } else {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
                if (index in bridgedIndices) {
                    emitUnboxImpl()
                }
                hostArgs?.let { castNothingArg(type, it[index]) }
            }
            slot += type.size
        }
    }

    private val SCALA_SEQ_INTERNAL_NAME = JvmInternalName("scala/collection/immutable/Seq")

    /**
     * Loads the leading args, then converts the trailing `scala.collection.immutable.Seq` argument into the
     * real `[L<element>;` array kotlinc's method expects. Branch-free -- javap-measured against real
     * `scala-library-2.13.x`, `size()I`/`copyToArray(Ljava/lang/Object;)I` both resolve through ordinary
     * superinterface lookup (`scala.collection.IterableOnceOps`'s own `default` methods). A primitive array
     * ([elementInternalName] is its `[B`-style descriptor) is built with `NEWARRAY`; `copyToArray` stores the
     * boxed elements into it through `ScalaRunTime.array_update`, which unboxes. An array of arrays
     * ([elementInternalName] is its `[[I`-style descriptor) is built with `ANEWARRAY` of its component.
     */
    internal fun MethodVisitor.loadArgsBridgingTrailingSeq(
        facadeParams: List<Type>,
        elementInternalName: JvmInternalName,
        firstSlot: Int,
    ) {
        val seqSlot = loadArgs(facadeParams.dropLast(1), firstSlot)
        emitSeqToArray(seqSlot, elementInternalName)
    }

    /** Loads the `Seq` at [seqSlot] and leaves the host-shaped array copy of it on the stack. */
    internal fun MethodVisitor.emitSeqToArray(seqSlot: Int, elementInternalName: JvmInternalName) {
        visitVarInsn(Opcode.ALOAD, seqSlot) // seq
        visitInsn(Opcode.DUP) // seq, seq
        visitMethodInsn(Opcode.INVOKEINTERFACE, SCALA_SEQ_INTERNAL_NAME, NES("size"), Descriptor("()I"), true)
        visitNewArray(elementInternalName) // seq, arr
        visitInsn(Opcode.DUP_X1) // arr, seq, arr
        visitMethodInsn(
            Opcode.INVOKEINTERFACE,
            SCALA_SEQ_INTERNAL_NAME,
            NES("copyToArray"),
            Descriptor("(Ljava/lang/Object;)I"),
            true,
        ) // arr, count
        visitInsn(Opcode.POP) // arr
    }

    private val NEW_ARRAY_TYPES = mapOf(
        'Z' to NewArrayType.BOOLEAN,
        'B' to NewArrayType.BYTE,
        'C' to NewArrayType.CHAR,
        'S' to NewArrayType.SHORT,
        'I' to NewArrayType.INT,
        'J' to NewArrayType.LONG,
        'F' to NewArrayType.FLOAT,
        'D' to NewArrayType.DOUBLE,
    )

    /** `ANEWARRAY` takes the component's own descriptor when the component is itself an array (`[I` for `[[I`). */
    private fun MethodVisitor.visitNewArray(elementInternalName: JvmInternalName) {
        when {
            elementInternalName.isPrimitiveArrayDescriptor ->
                visitIntInsn(Opcode.NEWARRAY, NEW_ARRAY_TYPES.getValue(elementInternalName.toString()[1]).underlying)

            elementInternalName.isNestedArrayDescriptor ->
                visitTypeInsn(Opcode.ANEWARRAY, JvmInternalName(elementInternalName.toString().drop(1)))

            else -> visitTypeInsn(Opcode.ANEWARRAY, elementInternalName)
        }
    }

    /** A real, accessible superclass `<init>` [ClassFileEditor.moduleClass] can safely delegate to. */
    private data class SuperInit(
        val internalName: JvmInternalName,
        val descriptor: Descriptor,
        val args: List<ClassFileEditor.SuperCtorArg> = [],
    )

    private val OBJECT_INTERNAL_NAME = JvmInternalName("java/lang/Object")
    private val PLAIN_NO_ARG_INIT_DESC = JvmNames.NO_ARG_VOID_DESCRIPTOR

    /**
     * Reads [parentInternalName]'s real `.class` (via [hostClassBytes]) for a PUBLIC or PROTECTED `<init>`
     * this module class's own `<init>` can call in `super()` position, preferring
     * [ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC] over a plain `()V` one — measured directly on real
     * vendored `arrow.core.Option`/`None`: Kotlin's own `private Option()` primary constructor is
     * NOT externally callable, but Kotlin always also generates a PUBLIC
     * `Option(DefaultConstructorMarker)` overload specifically for external subclass delegation, which is
     * exactly the one `None`'s own real `<init>` itself calls (`aload_0; aconst_null; invokespecial
     * Option.<init>(DefaultConstructorMarker); return`). When neither shape is confirmed PUBLIC/PROTECTED
     * on the real class file (including when [parentInternalName] is null, or the class file cannot be
     * read), this degrades to plain `java.lang.Object` — [ClassFileEditor.moduleClass]'s original
     * fallback behaviour — rather than emitting a `super()` call that would fail to link.
     */
    private fun resolveSuperInit(
        parentInternalName: JvmInternalName?,
        rootInternalName: JvmInternalName,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): SuperInit = nullable {
        val bytes = hostClassBytes(parentInternalName.nn()).nn()

        var hasMarkerCtor = false
        var hasPlainCtor = false
        ClassReader(bytes).visit(
            onMethod = { access, name, descriptor ->
                if (name.isConstructor && access.isAccessible) {
                    when (descriptor) {
                        DEFAULT_CONSTRUCTOR_MARKER_DESC -> hasMarkerCtor = true
                        PLAIN_NO_ARG_INIT_DESC -> hasPlainCtor = true
                    }
                    if (hasMarkerCtor && hasPlainCtor) abort()
                }
            },
        )

        when {
            hasMarkerCtor -> SuperInit(
                parentInternalName,
                DEFAULT_CONSTRUCTOR_MARKER_DESC,
                [ClassFileEditor.SuperCtorArg.ConstNull(Descriptor("Lkotlin/jvm/internal/DefaultConstructorMarker;"))],
            )

            hasPlainCtor -> SuperInit(parentInternalName, PLAIN_NO_ARG_INIT_DESC)

            else -> getterSourcedSuperInit(parentInternalName, bytes, rootInternalName, hostClassBytes)
        }
    } ?: SuperInit(OBJECT_INTERNAL_NAME, PLAIN_NO_ARG_INIT_DESC)

    /** One real member [getterSourcedSuperInit]'s chain walk found that could supply a super-constructor
     *  argument: a real, accessible zero-arg instance getter; a real `access$get<X>$p` static bridge (with
     *  its declaring class and its single parameter's class, for [ClassFileEditor
     *  .SuperCtorArg.HostStaticAccessor]'s own owner/param fields); or, as a last resort, a real private
     *  instance field with no getter or bridge of its own, read reflectively. Keyed for matching by
     *  [returnDescriptor] — the JVM type the member actually produces. */
    private sealed interface SuperCtorArgCandidate {
        val returnDescriptor: Descriptor

        data class InstanceGetter(val name: NonEmptyString, override val returnDescriptor: Descriptor) :
            SuperCtorArgCandidate

        data class StaticAccessor(
            val ownerInternalName: JvmInternalName,
            val name: NonEmptyString,
            val paramInternalName: JvmInternalName,
            override val returnDescriptor: Descriptor,
        ) : SuperCtorArgCandidate

        /** A real private instance field declared on [ownerInternalName], with no accessible getter or
         *  `access$get` bridge of its own — the fourth, last-resort tier. Never placed in the main `pool`;
         *  only consulted per-parameter when the accessible pool has zero matches. */
        data class PrivateField(
            val ownerInternalName: JvmInternalName,
            val name: NonEmptyString,
            override val returnDescriptor: Descriptor,
        ) : SuperCtorArgCandidate
    }

    private const val MAX_SUPERCLASS_CHAIN_HOPS = 16

    private val DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR = Descriptor("Lkotlin/jvm/internal/DefaultConstructorMarker;")

    /**
     * True for kotlinc's own "has default-valued parameters" ctor-dispatch shape: the real DECLARED
     * parameter list plus a trailing `(..., int, DefaultConstructorMarker)` pair, generated ALONGSIDE a
     * shorter sibling ctor whenever at least one parameter has a Kotlin default value. Never callable
     * usefully from outside Kotlin -- a real caller needs to compute the bitmask of omitted positions
     * first, which this facade's `super()` call has no way to do -- so it must never be treated as a
     * normal candidate the shorter, real sibling ctor should lose to on ambiguity. The simpler no-arg-only
     * `(DefaultConstructorMarker)V` shape is a DIFFERENT, already-handled case (see
     * [ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC]'s own KDoc) -- this checks the general ARGS-taking
     * shape that check cannot match.
     */
    private fun isKotlinDefaultDispatchCtor(descriptor: Descriptor): Boolean {
        val params = Type.getMethodType(descriptor).argumentTypes
        if (params.size < 2) return false
        val marker = params.last()
        val mask = params[params.size - 2]
        return marker.descriptor == DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR && mask.descriptor == Descriptor("I")
    }

    /** This descriptor's own param list with a trailing `(int, DefaultConstructorMarker)` pair appended --
     *  the exact shape [isKotlinDefaultDispatchCtor] recognizes as a REAL ctor's dispatch sibling. Used to
     *  identify, among several non-dispatch `<init>` candidates, which ONE is the genuine full-arity
     *  kotlinc ctor (its own dispatch sibling really exists) versus a Kettle-synthesized reduced-arity
     *  overload (which never has one). */
    private fun Descriptor.withTrailingMarkerAndMask(): Descriptor {
        val methodType = Type.getMethodType(this)
        val params =
            methodType.argumentTypes.map { it.descriptor } +
                listOf(Descriptor("I"), DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR)
        return Descriptor("(${params.joinToString("")})${methodType.returnType.descriptor}")
    }

    /**
     * The third, getter-sourced `resolveSuperInit` tier: reached only when [parentInternalName]'s real
     * `.class` has neither a [ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC] nor a plain `()V` accessible
     * `<init>`. Resolves [parentInternalName]'s ONE accessible arguments-taking constructor IF AND ONLY IF
     * every one of its parameters can be sourced, unambiguously, from a real, accessible member reachable on
     * [rootInternalName]'s own superclass chain (the real Kotlin singleton this facade fronts) — never a
     * fabricated value. A reference-typed parameter with zero accessible getter or `access$get` bridge
     * candidates falls back to a single matching real private instance field on the chain, read reflectively
     * from the real singleton — still never fabricated; ambiguous or primitive still declines. Declines
     * (returns null, degrading the caller to plain `java.lang.Object`) the moment any single check fails: an
     * abstract parent, zero or more than one candidate constructor, a host with no real class file or no
     * `INSTANCE` singleton field, or any single parameter with zero or more than one matching candidate. A
     * decline is always a safe, silent degradation — this project never emits a
     * `super()` call it cannot prove links to a real, correctly-typed value.
     */
    private fun getterSourcedSuperInit(
        parentInternalName: JvmInternalName,
        parentBytes: ByteArray,
        rootInternalName: JvmInternalName,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): SuperInit? = nullable {
        val parentReader = ClassReader(parentBytes)
        assume(!parentReader.access.isAbstract)

        val candidateCtorDescriptors = mutableListOf<Descriptor>()
        val dispatchCtorDescriptors = mutableListOf<Descriptor>()

        ClassReader(parentBytes).visit(
            onMethod = { access, name, descriptor ->
                if (name.isConstructor && access.isAccessible &&
                    Type.getMethodType(descriptor).argumentTypes.isNotEmpty()
                ) {
                    if (isKotlinDefaultDispatchCtor(descriptor)) {
                        dispatchCtorDescriptors += descriptor
                    } else {
                        candidateCtorDescriptors += descriptor
                    }
                }
            },
        )

        // More than one non-dispatch candidate usually means genuine ambiguity -- EXCEPT when the parent's
        // primary ctor has a Kotlin default-valued parameter: kotlinc's own dispatch-marker sibling then
        // coexists with a REDUCED-ARITY `<init>` Kettle itself may have patched directly onto this very
        // class ([CtorDefaultForwarderRuntimeBacking], real measured gap via
        // `org.http4k.format.ConfigurableJackson`: its Kettle-synthesized 1-arg convenience ctor made this
        // tier see two "real" candidates and decline to `java.lang.Object`, silently dropping every
        // inherited member). The REAL, full-arity ctor is identifiable without guessing: it is the one
        // non-dispatch candidate whose own parameter list, with a trailing `(int,
        // DefaultConstructorMarker)` appended, exactly matches a genuinely-declared dispatch sibling --
        // every OTHER non-dispatch candidate is, by construction, missing that sibling and is treated as
        // Kettle's own reduced-arity overload rather than a second ambiguous real ctor.
        val ctorDescriptor = when {
            candidateCtorDescriptors.size == 1 -> candidateCtorDescriptors.single()

            candidateCtorDescriptors.size > 1 && dispatchCtorDescriptors.isNotEmpty() -> {
                val fullArityMatches = candidateCtorDescriptors.filter { candidate ->
                    candidate.withTrailingMarkerAndMask() in dispatchCtorDescriptors
                }
                fullArityMatches.singleOrNull().nn()
            }

            else -> abort()
        }

        val rootBytes = hostClassBytes(rootInternalName).nn()
        assume(declaresInstanceField(rootBytes, rootInternalName))

        // Walk rootInternalName's own superclass chain (root first), stopping at java.lang.Object, an
        // unreadable class, or MAX_SUPERCLASS_CHAIN_HOPS -- never visiting java.lang.Object itself, which is
        // what keeps its own toString()/getClass() out of the candidate pool below.
        val chainNodes = if (rootInternalName == OBJECT_INTERNAL_NAME) {
            []
        } else {
            generateSequence(rootInternalName to rootBytes) { [_, bytes] ->
                val superName = ClassReader(bytes).superName
                ifOrNull(superName != OBJECT_INTERNAL_NAME) {
                    hostClassBytes(superName)?.let { superName to it }
                }
            }.take(MAX_SUPERCLASS_CHAIN_HOPS).toList()
        }
        val chainInternalNames = chainNodes.map { it.first }

        val pool = mutableListOf<SuperCtorArgCandidate>()
        val privateFields = mutableListOf<SuperCtorArgCandidate.PrivateField>()
        for ([className, bytes] in chainNodes) {
            ClassReader(bytes).visit(
                onField = { access, name, descriptor ->
                    if (!access.isStatic && access.isPrivate && !access.isSynthetic) {
                        privateFields += SuperCtorArgCandidate.PrivateField(className, name, descriptor)
                    }
                },
                onMethod = { access, name, descriptor ->
                    val methodType = Type.getMethodType(descriptor)
                    when {
                        name.startsWith("get") && !access.isStatic && !access.isBridgeOrSynthetic &&
                            access.isAccessible &&
                            descriptor.startsWith(
                                "()",
                            ) -> {
                            pool += SuperCtorArgCandidate.InstanceGetter(
                                name,
                                methodType.returnType.descriptor,
                            )
                        }

                        name.startsWith($$"access$get") && access.isStatic && access.isPublic -> {
                            val paramInternalName = methodType.argumentTypes
                                .singleOrNull()
                                ?.descriptor
                                ?.takeIf {
                                    it.startsWith("L") && it.endsWith(";")
                                }?.removeSurrounding("L", ";")
                                ?.let { JvmInternalName(it.toString()) }

                            if (paramInternalName != null && paramInternalName in chainInternalNames) {
                                pool += SuperCtorArgCandidate.StaticAccessor(
                                    className,
                                    name,
                                    paramInternalName,
                                    methodType.returnType.descriptor,
                                )
                            }
                        }
                    }
                },
            )
        }

        val args = mutableListOf<ClassFileEditor.SuperCtorArg>()
        for (type in Type.getMethodType(ctorDescriptor).argumentTypes) {
            val descriptor = type.descriptor
            val accessible = pool.filter { it.returnDescriptor == descriptor }
            val match = when {
                accessible.size == 1 -> accessible.single()

                accessible.isEmpty() && (descriptor.startsWith("L") || descriptor.startsWith("[")) ->
                    privateFields
                        .singleOrNull { it.returnDescriptor == descriptor }
                        .nn()

                else -> abort()
            }
            args += when (match) {
                is SuperCtorArgCandidate.InstanceGetter -> {
                    ClassFileEditor.SuperCtorArg.HostGetter(
                        rootInternalName,
                        match.name,
                        descriptor,
                    )
                }

                is SuperCtorArgCandidate.StaticAccessor -> {
                    ClassFileEditor.SuperCtorArg.HostStaticAccessor(
                        rootInternalName,
                        match.ownerInternalName,
                        match.name,
                        match.paramInternalName,
                        descriptor,
                    )
                }

                is SuperCtorArgCandidate.PrivateField -> {
                    ClassFileEditor.SuperCtorArg.HostPrivateField(
                        rootInternalName,
                        match.ownerInternalName,
                        match.name,
                        descriptor,
                    )
                }
            }
        }
        SuperInit(parentInternalName, ctorDescriptor, args)
    }

    /** True when [hostBytes] declares a `public static final INSTANCE` field of exactly `L<hostInternalName>;`
     *  -- a real Kotlin singleton, never a `$package` facade's own synthetic, kotlinc-never-compiled name. */
    private fun declaresInstanceField(hostBytes: ByteArray, hostInternalName: JvmInternalName): Boolean {
        var found = false
        ClassReader(hostBytes).visit(
            onField = { access, name, descriptor ->
                if (name == JvmNames.INSTANCE && access.isStatic && descriptor == Descriptor("L$hostInternalName;")) {
                    found = true
                    abort()
                }
            },
        )
        return found
    }

    private fun readHostAccess(hostClassBytes: ByteArray) = buildMap {
        ClassReader(hostClassBytes).visit(
            onMethod = { access, name, descriptor ->
                this[NES("$name$descriptor")] = access
            },
        )
    }

    /**
     * [readHostAccess] of [hostClassBytes], extended with the static methods the host inherits from its
     * superclass chain. kotlinc compiles a `@file:JvmMultifileClass` facade (`SequencesKt`) as an empty public
     * class extending the chain of its parts (`SequencesKt___SequencesKt`, ...), each holding the real static
     * methods, so a member's recorded host is the facade although every method is declared higher up. JVM
     * `invokestatic` resolves such an inherited static through the facade, so the facade stays the call
     * target; only the verification must look at the parents. A member the host declares itself wins over an
     * inherited one with the same name and descriptor.
     */
    private fun readHostAccessWithInheritedStatics(
        hostBytes: ByteArray,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): Map<NonEmptyString, AccessFlag> {
        val access = readHostAccess(hostBytes).toMutableMap()
        for (parentBytes in superclassChainBytes(hostBytes, classBytes)) {
            for ((key, flags) in readHostAccess(parentBytes)) {
                if (flags.isStatic && !key.startsWith("<")) access.putIfAbsent(key, flags)
            }
        }
        return access
    }

    /** The class files of [hostBytes]'s superclass chain, nearest parent first, up to `java.lang.Object`. */
    internal fun superclassChainBytes(
        hostBytes: ByteArray,
        classBytes: (JvmInternalName) -> ByteArray?,
    ): List<ByteArray> = generateSequence(hostBytes) { bytes ->
        val superName = ClassReader(bytes).superName
        ifOrNull(superName != OBJECT_INTERNAL_NAME) { classBytes(superName) }
    }.drop(1).take(MAX_SUPERCLASS_CHAIN_HOPS).toList()

    /** A [RuntimeBackingSpec.Forwarder] that passed every verify-or-skip check: [effectiveHostName] is the
     *  real host method name to invoke (may diverge from [RuntimeBackingSpec.Forwarder.hostName] under
     *  [RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED]), and [transplantOps] is non-null
     *  exactly when the real target is a non-public instance method reached via instruction transplant
     *  instead of a plain `INVOKESTATIC`/`INVOKEVIRTUAL`. */
    private data class ResolvedForwarder(
        val forwarder: RuntimeBackingSpec.Forwarder,
        val effectiveHostName: NonEmptyString,
        val transplantOps: List<(MethodVisitor) -> Unit>?,
    )

    /**
     * Builds [spec]'s module class with a real `MODULE$` plus one forwarding method per member in
     * `spec.facade.forwarders`, verified against the real host class bytes [hostClassBytes] supplies.
     *
     * @param externalClassBytes reads a class outside the compiler output (the derivation classpath); the
     *   reified rewriter consults it only to decide whether a call target is public, never to find a host.
     * @param hostClassBytes reads the real, kotlinc-emitted `.class` for a host internal name, or null when
     *   that class does not exist in the compiler output. A member whose host is missing, or whose exact
     *   name+descriptor is not declared on that host with the expected staticness, is SKIPPED with a
     *   reason — never forwarded blind.
     */
    fun apply(
        spec: RuntimeBackingSpec.ModuleFacade,
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): BackingResult<Applied> {
        val moduleInternalName = spec.moduleInternalName ?: return BackingResult.Skipped(
            "kettle: ModuleFacadeRuntimeBacking.apply called with " +
                "moduleInternalName='null' -- not a usable ModuleFacade spec",
        )

        val hostShapes = mutableMapOf<JvmInternalName, Map<NonEmptyString, AccessFlag>?>()

        fun shapeOf(host: JvmInternalName): Map<NonEmptyString, AccessFlag>? = hostShapes.getOrPut(host) {
            hostClassBytes(host)?.let { readHostAccessWithInheritedStatics(it, hostClassBytes) }
        }

        val skippedMembers = mutableListOf<String>()
        val refusedReifiedHosts = mutableListOf<RuntimeBackingPass.RefusedReifiedHost>()
        val extraClasses = linkedMapOf<JvmInternalName, ByteArray>()

        context(_: BreakContext)
        fun skip(reason: String): Nothing {
            skippedMembers += reason
            abort()
        }

        fun refuseReified(
            owner: JvmInternalName,
            hostName: NonEmptyString,
            reason: String
        ) {
            skippedMembers += reason
            refusedReifiedHosts += RuntimeBackingPass.RefusedReifiedHost(owner, hostName, reason, spec.rootInternalName)
        }

        context(_: BreakContext)
        fun skipReified(
            owner: JvmInternalName,
            hostName: NonEmptyString,
            reason: String
        ): Nothing {
            refuseReified(owner, hostName, reason)
            abort()
        }

        val superInit = resolveSuperInit(spec.parentInternalName, spec.rootInternalName, hostClassBytes)

        // A module that is its own root is a Kotlin object's real class: add the forwarders to it.
        val augmentsObjectClass = moduleInternalName == spec.rootInternalName
        val build: ClassFileEditor.Emitter.() -> Unit = {
            // hostName: the REAL Kotlin method name on the host -- equal to `name` for a Kotlin `fun`,
            // but a `get<Name>` getter for a `val` property. For a value-class-erased `fun`, the real
            // host method carries kotlinc's undocumented `-<hash>` name-mangle -- resolved by scanning
            // the compiled host `.class` for the single method named `<name>-<hash>` whose descriptor
            // matches the already-erased forwarder descriptor (0 or >1 candidates => skip).
            //
            // Resolved first, for every forwarder, before any bytecode is emitted: several real,
            // measured gaps (a missing host, a name-mangle miscount, a staticness mismatch, a private
            // inline-body target) can only be told apart by walking this same verify chain.
            val resolvedForwarders = spec.facade.forwarders.mapNotNull { forwarder ->
                nullable {
                    val [
                        name,
                        _,
                        hostInternalName,
                        hostIsStatic,
                        hostName,
                        _,
                        _,
                        hostNameResolution,
                        hostDescriptor,
                    ] = forwarder
                    val shape = shapeOf(hostInternalName) ?: skip(
                        "kettle: $moduleInternalName.$name forwards to $hostInternalName, which has no compiled class file; skipped",
                    )
                    val effectiveHostName: NonEmptyString
                    val actualAccess: AccessFlag
                    when (hostNameResolution) {
                        RuntimeBackingSpec.HostNameResolution.EXACT -> {
                            val key = NES("$hostName$hostDescriptor")
                            actualAccess = shape[key] ?: skip(
                                "kettle: $moduleInternalName.$name expected " +
                                    "$hostInternalName.$hostName$hostDescriptor, but that host declares under " +
                                    "'$hostName': " +
                                    shape.keys.filter {
                                        it.startsWith(hostName)
                                    },
                            )
                            effectiveHostName = hostName
                        }

                        RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED -> {
                            val candidates = shape.keys.filter {
                                it.startsWith("$hostName-") && it.endsWith(hostDescriptor)
                            }
                            if (candidates.size != 1) {
                                skip(
                                    "kettle: $moduleInternalName.$name -> a name-mangled " +
                                        "value-class method on $hostInternalName: expected exactly one method " +
                                        "matching '$hostName-*$hostDescriptor', found ${candidates.size}: " +
                                        "$candidates; skipped",
                                )
                            }
                            effectiveHostName = candidates.single().removeSuffix(hostDescriptor)
                            actualAccess = shape.getValue(candidates.single())
                        }
                    }
                    if (actualAccess.isStatic != hostIsStatic) {
                        skip(
                            "kettle: $moduleInternalName.$name expected $hostInternalName.$effectiveHostName$hostDescriptor to be ${if (hostIsStatic) "static" else "an instance method"}, but it is ${if (actualAccess.isStatic) "static" else "an instance method"}; skipped",
                        )
                    }

                    // An object used as a type is bridged through `X.INSTANCE` / `X$.MODULE$`, which needs a readable
                    // object class with an INSTANCE field, and a body this forwarder emits itself (a transplanted
                    // or vararg-converted body does not bridge an object position).
                    val objectPositions = ObjectTypeOverloadRuntimeBacking
                        .objectPositions(forwarder.descriptor, hostDescriptor)
                    if (objectPositions.isNotEmpty()) {
                        ObjectTypeOverloadRuntimeBacking
                            .objectProblem(forwarder.descriptor, hostDescriptor) {
                                hostClassBytes(it) ?: externalClassBytes(it)
                            }?.let { skip("kettle: $moduleInternalName.$name: $it; skipped") }
                        if (forwarder.varargElementInternalName != null || !actualAccess.isPublic ||
                            forwarder.reifiedClassParams.isNotEmpty()
                        ) {
                            skip(
                                "kettle: $moduleInternalName.$name names an object type in a vararg, reified or non-public member; skipped",
                            )
                        }
                    }

                    // Real, measured gap (IllegalAccessError on kotlin.Result.success/.failure, both
                    // `public inline fun` on Result's companion -- see InlineBodyTransplantRuntimeBacking's own
                    // KDoc): a forwarding target that genuinely exists with the right staticness can still be
                    // NOT PUBLIC -- kotlinc compiles an inline function's own body to a private method nobody
                    // ever calls directly (every real call site inlines it instead). INVOKEing it from this
                    // facade is always IllegalAccessError. A static private target has no safe transplant
                    // receiver story here (its own slot 0 may be a real, read parameter, not an unused `this`)
                    // -- skipped outright; an instance one is attempted via instruction transplant.
                    val transplantOps: List<(MethodVisitor) -> Unit>? = when {
                        forwarder.reifiedClassParams.isNotEmpty() -> when (
                            val result = ReifiedClassVariantRewriter.rewrite(
                                hostClassBytes(hostInternalName).nn(),
                                effectiveHostName,
                                hostDescriptor,
                                forwarder.reifiedClassParams,
                                hostClassBytes,
                                externalClassBytes,
                                forwarder.reifiedKTypeParams.toSet(),
                                hostInstanceLoader(forwarder),
                            )
                        ) {
                            is ReifiedClassVariantRewriter.Result.Ok -> {
                                kTypeMismatch(result, forwarder.reifiedKTypeParams, forwarder.name)
                                    ?.let { skipReified(hostInternalName, hostName, it) }
                                extraClasses.putAll(result.extraClasses)
                                result.ops
                            }

                            is ReifiedClassVariantRewriter.Result.Skip ->
                                skipReified(hostInternalName, hostName, result.reason)
                        }

                        actualAccess.isPublic -> null

                        actualAccess.isStatic -> skip(
                            "kettle: $moduleInternalName.$name forwards to non-public static $hostInternalName.$effectiveHostName$hostDescriptor; skipped (no safe way to call a private static target)",
                        )

                        else -> when (
                            val result = InlineBodyTransplantRuntimeBacking.capture(
                                hostInternalName,
                                effectiveHostName,
                                hostDescriptor,
                                hostClassBytes,
                            )
                        ) {
                            is Ok -> result.ops
                            is Skip -> skip(result.reason)
                        }
                    }

                    ResolvedForwarder(forwarder, effectiveHostName, transplantOps)
                }
            }

            for ((forwarder, effectiveHostName, transplantOps) in resolvedForwarders) {
                val [
                    name,
                    descriptor,
                    hostInternalName,
                    hostIsStatic,
                    _,
                    companionOuterInternalName,
                    companionFieldName,
                    _,
                    hostDescriptor,
                    varargElementInternalName,
                ] = forwarder
                val descriptorTpe = Type.getMethodType(descriptor)
                val hostParamTpe = Type.getMethodType(hostDescriptor)

                // The varargs access flag is deliberately never set here: under this Seq-shaped facade the
                // last parameter is a scala.collection.immutable.Seq, not an array, so the flag would
                // misdescribe the method's own real shape -- and dotc's own call-site erasure never reads it.
                method(name, descriptor) {
                    when {
                        transplantOps != null -> {
                            for (fn in transplantOps) {
                                fn(this)
                            }
                        }

                        hostIsStatic -> {
                            if (varargElementInternalName != null) {
                                loadArgsBridgingTrailingSeq(
                                    descriptorTpe.argumentTypes,
                                    varargElementInternalName,
                                    firstSlot = 1,
                                )
                            } else {
                                loadArgsBridgingNothing(
                                    descriptorTpe.argumentTypes,
                                    hostParamTpe.argumentTypes,
                                    firstSlot = 1,
                                )
                            }
                            visitMethodInsn(
                                Opcode.INVOKESTATIC,
                                hostInternalName,
                                effectiveHostName,
                                hostDescriptor,
                                false,
                            )
                        }

                        else -> {
                            // Companion-facade gap: a COMPANION's singleton
                            // is a named static field on its OUTER class (`GETSTATIC outer.<CompanionName>`),
                            if (companionOuterInternalName != null && companionFieldName != null) {
                                visitFieldInsn(
                                    Opcode.GETSTATIC,
                                    companionOuterInternalName,
                                    companionFieldName,
                                    Descriptor("L$hostInternalName;"),
                                )
                            } else {
                                visitFieldInsn(
                                    Opcode.GETSTATIC,
                                    hostInternalName,
                                    JvmNames.INSTANCE,
                                    Descriptor("L$hostInternalName;"),
                                )
                            }
                            if (varargElementInternalName != null) {
                                loadArgsBridgingTrailingSeq(
                                    descriptorTpe.argumentTypes,
                                    varargElementInternalName,
                                    firstSlot = 1,
                                )
                            } else {
                                loadArgsBridgingNothing(
                                    descriptorTpe.argumentTypes,
                                    hostParamTpe.argumentTypes,
                                    firstSlot = 1,
                                )
                            }
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                hostInternalName,
                                effectiveHostName,
                                hostDescriptor,
                                false,
                            )
                        }
                    }
                    // transplantOps' own trailing return was already stripped by InlineBodyTransplantRuntimeBacking
                    // .capture (it carried the PRIVATE target's own real, erased return type, not this
                    // facade's) -- every path, transplanted or not, ends with this SAME, correctly-typed
                    // return. castNothingReturn is a no-op whenever the host didn't just return Void.
                    if (isModuleOf(descriptorTpe.returnType, hostParamTpe.returnType)) {
                        visitInsn(Opcode.POP)
                        loadModuleInstance(descriptorTpe.returnType)
                    } else {
                        castNothingReturn(descriptorTpe.returnType.descriptor, hostParamTpe.returnType.descriptor)
                        castBoundReturn(descriptorTpe.returnType, hostParamTpe.returnType)
                    }
                    emitReturn(descriptorTpe.returnType)
                }
            }

            for (forwarder in spec.facade.suspendForwarders) {
                when (
                    val resolved = SuspendRuntimeBacking
                        .resolve(forwarder, hostClassBytes(forwarder.hostInternalName))
                ) {
                    is BackingResult.Skipped -> skippedMembers += resolved.reason

                    is BackingResult.Backed -> {
                        val effectiveHostName = resolved.value
                        val forwarderType = Type.getType(forwarder.descriptor)
                        val hostType = Type.getType(forwarder.hostDescriptor)
                        val hostBytes = hostClassBytes(forwarder.hostInternalName)
                        val reifiedOps = when {
                            forwarder.reifiedClassParams.isEmpty() -> {
                                null
                            }

                            hostBytes == null -> {
                                refuseReified(
                                    forwarder.hostInternalName,
                                    forwarder.hostName,
                                    "kettle: $moduleInternalName.${forwarder.name}: no bytes for " +
                                        "${forwarder.hostInternalName}; skipped",
                                )
                                null
                            }

                            else -> when (
                                val result = ReifiedClassVariantRewriter.rewrite(
                                    hostBytes,
                                    effectiveHostName,
                                    forwarder.hostDescriptor,
                                    forwarder.reifiedClassParams,
                                    hostClassBytes,
                                    externalClassBytes,
                                    forwarder.reifiedKTypeParams.toSet(),
                                )
                            ) {
                                is ReifiedClassVariantRewriter.Result.Ok -> {
                                    val mismatch = kTypeMismatch(result, forwarder.reifiedKTypeParams, forwarder.name)
                                    if (mismatch == null) {
                                        extraClasses.putAll(result.extraClasses)
                                        result.ops
                                    } else {
                                        refuseReified(forwarder.hostInternalName, forwarder.hostName, mismatch)
                                        null
                                    }
                                }

                                is ReifiedClassVariantRewriter.Result.Skip -> {
                                    refuseReified(forwarder.hostInternalName, forwarder.hostName, result.reason)
                                    null
                                }
                            }
                        }
                        if (forwarder.reifiedClassParams.isNotEmpty() && reifiedOps == null) continue
                        method(forwarder.name, forwarder.descriptor) {
                            when {
                                reifiedOps != null -> for (fn in reifiedOps) fn(this)

                                forwarder.hostIsStatic -> {
                                    loadArgsBridgingDirect(
                                        forwarderType.argumentTypes,
                                        firstSlot = 1,
                                        forwarder.directBridgeParamIndices,
                                        hostType.argumentTypes,
                                    )
                                    visitMethodInsn(
                                        Opcode.INVOKESTATIC,
                                        forwarder.hostInternalName,
                                        effectiveHostName,
                                        forwarder.hostDescriptor,
                                        false,
                                    )
                                }

                                else -> {
                                    if (forwarder.companionOuterInternalName != null &&
                                        forwarder.companionFieldName != null
                                    ) {
                                        visitFieldInsn(
                                            Opcode.GETSTATIC,
                                            forwarder.companionOuterInternalName,
                                            forwarder.companionFieldName,
                                            Descriptor("L${forwarder.hostInternalName};"),
                                        )
                                    } else {
                                        visitFieldInsn(
                                            Opcode.GETSTATIC,
                                            forwarder.hostInternalName,
                                            JvmNames.INSTANCE,
                                            Descriptor("L${forwarder.hostInternalName};"),
                                        )
                                    }
                                    loadArgsBridgingDirect(
                                        forwarderType.argumentTypes,
                                        firstSlot = 1,
                                        forwarder.directBridgeParamIndices,
                                        hostType.argumentTypes,
                                    )
                                    visitMethodInsn(
                                        Opcode.INVOKEVIRTUAL,
                                        forwarder.hostInternalName,
                                        effectiveHostName,
                                        forwarder.hostDescriptor,
                                        false,
                                    )
                                }
                            }
                            // A suspend function's own synchronous fast-path return -- a genuine, direct,
                            // non-nullable kotlin.Result<T> -- needs the COROUTINE_SUSPENDED-check-then-box-impl
                            // sequence kotlinc's own compiled invokeSuspend already uses at this exact position
                            // (measured directly); every OTHER suspend forwarder keeps the plain, unmodified
                            // emitReturn shape.
                            val boxedReturn = forwarder.boxedReturn
                            when {
                                forwarder.directBridgeReturn -> emitSuspendCheckedBoxReturn()
                                boxedReturn != null -> emitBoxedValueClassReturn(boxedReturn)
                                else -> emitReturn(forwarderType.returnType)
                            }
                        }
                    }
                }
            }

            val rewrittenDefaultBridges =
                mutableMapOf<Pair<NonEmptyString, Descriptor>, ReifiedClassVariantRewriter.Result>()
            for (declared in spec.facade.defaultForwarders) {
                val hostBytes = hostClassBytes(declared.hostInternalName)
                val forwarder = DefaultForwarderRuntimeBacking.resolve(declared, hostBytes)
                val reason = DefaultForwarderRuntimeBacking.verify(forwarder, hostBytes)
                when {
                    reason != null -> skippedMembers += reason

                    forwarder.reifiedClassParams.isNotEmpty() -> {
                        val bridgeDescriptor = DefaultForwarderRuntimeBacking.reifiedBridgeDescriptor(forwarder)
                        val bridge = NES($$"$${forwarder.hostName}$default")
                        val rewritten = rewrittenDefaultBridges.getOrPut(bridge to bridgeDescriptor) {
                            ReifiedClassVariantRewriter.rewrite(
                                // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                                @Suppress("ForbiddenMethodCall") requireNotNull(hostBytes),
                                bridge,
                                forwarder.defaultMethodDescriptor,
                                forwarder.reifiedClassParams,
                                hostClassBytes,
                                externalClassBytes,
                                forwarder.reifiedKTypeParams.toSet(),
                            )
                        }
                        val mismatch = (rewritten as? ReifiedClassVariantRewriter.Result.Ok)
                            ?.let { kTypeMismatch(it, forwarder.reifiedKTypeParams, forwarder.name) }
                        when {
                            mismatch != null -> refuseReified(forwarder.hostInternalName, forwarder.hostName, mismatch)

                            rewritten is ReifiedClassVariantRewriter.Result.Skip ->
                                refuseReified(forwarder.hostInternalName, forwarder.hostName, rewritten.reason)

                            rewritten is ReifiedClassVariantRewriter.Result.Ok -> {
                                extraClasses.putAll(rewritten.extraClasses)
                                method(bridge, bridgeDescriptor, AccessFlag.PUBLIC or AccessFlag.SYNTHETIC) {
                                    for (op in rewritten.ops) op(this)
                                    emitReturn(Type.getReturnType(bridgeDescriptor))
                                }
                                method(forwarder.name, forwarder.descriptor) {
                                    emitBody(forwarder, reifiedBridgeOwner = moduleInternalName)
                                }
                            }
                        }
                    }

                    else -> method(forwarder.name, forwarder.descriptor) {
                        emitBody(forwarder)
                    }
                }
            }

            for (alias in spec.facade.operatorAliases) {
                val reason = OperatorAliasRuntimeBacking.verify(alias, hostClassBytes(alias.hostInternalName))
                if (reason != null) {
                    skippedMembers += reason
                } else {
                    method(alias.name, alias.descriptor) {
                        OperatorAliasRuntimeBacking.emitBody(this, alias)
                    }
                }
            }

            // Same real, measured gap InlineBodyTransplantRuntimeBacking's own KDoc describes
            // (IllegalAccessError on kotlin.Result.Companion.success/.failure, both `public inline fun`
            // compiled to a `private` JVM method) -- `verify` below only confirms EXISTENCE and
            // staticness, never public-ness, so a bridge whose real target is private needs the exact
            // same transplant-or-skip treatment the ordinary forwarders loop above already applies.
            val resolvedBridges = spec.facade.directBoxBridges.mapNotNull { declared ->
                nullable {
                    val hostBytesForBridge = hostClassBytes(declared.hostInternalName)
                    val inheritedHosts = hostBytesForBridge?.let { superclassChainBytes(it, hostClassBytes) }.orEmpty()
                    val bridge = when (
                        val resolved = DirectBoxBridgeRuntimeBacking
                            .resolve(declared, hostBytesForBridge, inheritedHosts)
                    ) {
                        is BackingResult.Backed -> resolved.value
                        is BackingResult.Skipped -> skip(resolved.reason)
                    }
                    val bridgeTransplantOps = when {
                        DirectBoxBridgeRuntimeBacking.isPublicTarget(
                            bridge,
                            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
                            @Suppress("ForbiddenMethodCall") requireNotNull(hostBytesForBridge) {
                                "verify already confirmed $bridge has host bytes"
                            },
                            inheritedHosts,
                        ) -> null

                        bridge.receiverSource == DefaultReceiverSource.NONE -> skip(
                            "kettle: $moduleInternalName.${bridge.name} forwards to " +
                                "non-public static " +
                                "${bridge.hostInternalName}.${bridge.hostName}${bridge.hostDescriptor}; " +
                                "skipped (no safe way to call a private static target)",
                        )

                        else -> when (
                            val result = InlineBodyTransplantRuntimeBacking.capture(
                                bridge.hostInternalName,
                                bridge.hostName,
                                bridge.hostDescriptor,
                                hostClassBytes,
                            )
                        ) {
                            is Ok -> result.ops
                            is Skip -> skip(result.reason)
                        }
                    }
                    bridge to bridgeTransplantOps
                }
            }

            for ([bridge, bridgeTransplantOps] in resolvedBridges) {
                method(bridge.name, bridge.descriptor) {
                    if (bridgeTransplantOps != null) {
                        emitTransplantedBody(bridge, bridgeTransplantOps)
                    } else {
                        emitBody(bridge)
                    }
                }
            }

            for (forwarder in spec.facade.fieldForwarders) {
                // A `MODULE$` field belongs to a module class this pass writes itself, possibly not yet.
                val reason = if (forwarder.fieldName == JvmNames.MODULE_FIELD) {
                    null
                } else {
                    CompanionFieldRuntimeBacking.verify(forwarder, hostClassBytes(forwarder.fieldOwnerInternalName))
                }
                if (reason != null) {
                    skippedMembers += (reason)
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(forwarder)
                    }
                }
            }

            // This facade is a separate object from the real Kotlin singleton it fronts, so a value real
            // Kotlin code produced is never `eq` to this class's MODULE$. javap-verified: a Scala 3
            // stable-id pattern (`case Off =>`) compiles to `Off$.MODULE$.equals(scrutinee)`, so
            // overriding equals() here makes the match succeed regardless of which side produced the
            // value -- sound since a singleton carries no state. Skipped for a `$package` facade, whose
            // `rootInternalName` is a synthetic name kotlinc never writes.
            //
            // Doesn't fix the reverse direction: a facade instance passed into real Kotlin `is Off` is a
            // hard JVM `instanceof`, unaffected by this override. Still open.
            if (!augmentsObjectClass && hostClassBytes(spec.rootInternalName) != null) {
                method(NES("equals"), Descriptor("(Ljava/lang/Object;)Z")) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitVarInsn(Opcode.ALOAD, 1)
                    val notSameRef = Label()
                    visitJumpInsn(Opcode.IF_ACMPNE, notSameRef)
                    visitInsn(Opcode.ICONST_1)
                    visitInsn(Opcode.IRETURN)
                    visitLabel(notSameRef)
                    visitVarInsn(Opcode.ALOAD, 1)
                    visitTypeInsn(Opcode.INSTANCEOF, spec.rootInternalName)
                    visitInsn(Opcode.IRETURN)
                }
            }
        }

        val moduleBytes = if (augmentsObjectClass) {
            val objectBytes = hostClassBytes(spec.rootInternalName)
                ?: return BackingResult.Skipped("kettle: $moduleInternalName has no compiled class file")
            ClassFileEditor.augment(objectBytes, build = build)
        } else {
            ClassFileEditor.moduleClass(
                moduleInternalName,
                interfaces = spec.interfaceInternalNames.map { it },
                superInternalName = superInit.internalName,
                superInitDescriptor = superInit.descriptor,
                superInitArgs = superInit.args,
                build = build,
            )
        }

        return BackingResult.Backed(
            Applied(
                moduleBytes,
                skippedMembers + spec.facade.varargCollisionDiagnostics,
                extraClasses,
                refusedReifiedHosts,
            ),
        )
    }
}
