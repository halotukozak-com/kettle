package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import dev.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitBody
import dev.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitSuspendCheckedBoxReturn
import dev.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitTransplantedBody
import dev.kettle.emitter.classfile.DirectBoxBridgeRuntimeBacking.emitUnboxImpl
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.castNothingArg
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.getterSourcedSuperInit
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.isKotlinDefaultDispatchCtor
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgs
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.loadArgsBridgingNothing
import dev.kettle.util.abort
import dev.kettle.util.assume
import dev.kettle.util.nn
import dev.kettle.util.nullable
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Generates real, executable JVM bytecode for a `$package` facade or a plain Kotlin `object`'s module
 * class: `MODULE$` (from [ClassFileEditor.moduleClass]) plus one thin forwarding method per member.
 *
 * This is the THIRD and simplest of Kettle's three runtime-backing shapes — no field reads, no branching,
 * no `StackMapTable` complexity, just `<load args>; INVOKESTATIC|INVOKEVIRTUAL; <return>`. It closes the
 * `NoSuchFieldError: MODULE$` gap carried forward for `$package` facades and plain objects, whose
 * module class Kettle previously wrote as [KettleClassFileWriter.emptyClass]'s zero-member stub. Follows
 * [CaseClassRuntimeBacking]'s own never-trust-a-computed-descriptor-over-the-real-class-file rule: a
 * forwarder is emitted ONLY when the real, kotlinc-emitted host `.class` declares the exact
 * `name + descriptor` it targets, with the expected `ACC_STATIC`-ness — anything else is SKIPPED with a
 * reason rather than emitted as bytecode that lies (a wrong forwarder is a `NoSuchMethodError` at the
 * consumer's runtime, which no typecheck catches).
 *
 * Forwarding shapes, grounded in measured facts:
 * ```
 * // static host (a file facade): ALOAD 1..N; INVOKESTATIC host.name descriptor; <return>
 * // instance host (a plain object): GETSTATIC host.INSTANCE Lhost;; ALOAD 1..N; INVOKEVIRTUAL host.name descriptor; <return>
 * ```
 * `loadArgs` is copied verbatim from [CaseClassRuntimeBacking] (it advances by `Type.size`, which is what
 * makes `long`/`double` parameters land in the right slots).
 */
internal object ModuleFacadeRuntimeBacking {
    /** [apply]'s payload. [moduleBytes] is the freshly built module class; [skippedMembers] names every
     *  forwarder that was NOT emitted. */
    class Applied(val moduleBytes: ByteArray, val skippedMembers: List<String>)

    /** Loads [descriptors] onto the stack starting at [firstSlot], advancing by each type's real slot width. */
    private fun MethodVisitor.loadArgs(descriptors: List<String>, firstSlot: Int) =
        descriptors.fold(firstSlot) { slot, descriptor ->
            val type = Type.getType(descriptor)
            visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot)
            slot + type.size
        }

    private const val SCALA_NOTHING_DESCRIPTOR = "Lscala/runtime/Nothing$;"
    private const val JAVA_VOID_DESCRIPTOR = "Ljava/lang/Void;"

    /** Emits `CHECKCAST java/lang/Void` exactly when [facadeParam] is scalac's own `Nothing$` shape and
     *  [hostParam] is kotlinc's real `Void` shape -- the verifier rejects passing a `scala.runtime.Nothing$`
     *  -typed reference where `java.lang.Void` is declared, even though a value of either type can only
     *  ever be `null`, so the cast never fails at runtime. */
    private fun MethodVisitor.castNothingArg(facadeParam: String, hostParam: String) {
        if (facadeParam == SCALA_NOTHING_DESCRIPTOR && hostParam == JAVA_VOID_DESCRIPTOR) {
            visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Void")
        }
    }

    /** The return-position mirror of [castNothingArg]: emits `CHECKCAST scala/runtime/Nothing$` exactly
     *  when the real host method just returned a `Void` and the facade declares scalac's `Nothing$` shape. */
    private fun MethodVisitor.castNothingReturn(facadeReturn: String, hostReturn: String) {
        if (hostReturn == JAVA_VOID_DESCRIPTOR && facadeReturn == SCALA_NOTHING_DESCRIPTOR) {
            visitTypeInsn(Opcodes.CHECKCAST, "scala/runtime/Nothing$")
        }
    }

    /** [loadArgs], but casts each loaded argument from its facade-declared shape to its host-declared shape
     *  via [castNothingArg] -- a true no-op (zero extra bytecode) whenever [facadeParamDescriptors] and
     *  [hostParamDescriptors] agree position for position, which is every def without a Nothing component. */
    private fun MethodVisitor.loadArgsBridgingNothing(
        facadeParamDescriptors: List<String>,
        hostParamDescriptors: List<String>,
        firstSlot: Int,
    ) = facadeParamDescriptors.foldIndexed(firstSlot) { index, slot, descriptor ->
        val type = Type.getType(descriptor)
        visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot)
        castNothingArg(descriptor, hostParamDescriptors[index])
        slot + type.size
    }

    /** [loadArgs], but `INVOKEVIRTUAL`s `kotlin/Result.unbox-impl` immediately after loading any argument
     *  whose facade-descriptor-level index is in [bridgedIndices] -- a suspend forwarder's own
     *  direct-position `kotlin.Result` parameter, reusing [DirectBoxBridgeRuntimeBacking.emitUnboxImpl]
     *  verbatim. An empty [bridgedIndices] behaves identically to plain [loadArgs]. When [hostDescriptors]
     *  is supplied, also applies [castNothingArg] per position, the same Nothing/Void bridge
     *  [loadArgsBridgingNothing] applies to an ordinary forwarder -- null (the default) skips it, since a
     *  suspend forwarder's return is already bare `Object` on both sides and needs no such bridge. */
    private fun MethodVisitor.loadArgsBridgingDirect(
        descriptors: List<String>,
        firstSlot: Int,
        bridgedIndices: Set<Int>,
        hostDescriptors: List<String>? = null,
    ) = descriptors.foldIndexed(firstSlot) { index, slot, descriptor ->
        val type = Type.getType(descriptor)
        visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot)
        if (index in bridgedIndices) {
            emitUnboxImpl()
        }
        hostDescriptors?.let { castNothingArg(descriptor, it[index]) }
        slot + type.size
    }

    private const val SCALA_SEQ_INTERNAL_NAME = "scala/collection/immutable/Seq"

    /**
     * Loads the leading args, then converts the trailing `scala.collection.immutable.Seq` argument into the
     * real `[L<element>;` array kotlinc's method expects. Branch-free -- javap-measured against real
     * `scala-library-2.13.x`, `size()I`/`copyToArray(Ljava/lang/Object;)I` both resolve through ordinary
     * superinterface lookup ([scala.collection.IterableOnceOps]'s own `default` methods).
     */
    private fun MethodVisitor.loadArgsBridgingTrailingSeq(
        facadeParamDescriptors: List<String>,
        elementInternalName: String,
        firstSlot: Int,
    ) {
        val seqSlot = loadArgs(facadeParamDescriptors.dropLast(1), firstSlot)
        visitVarInsn(Opcodes.ALOAD, seqSlot) // seq
        visitInsn(Opcodes.DUP) // seq, seq
        visitMethodInsn(Opcodes.INVOKEINTERFACE, SCALA_SEQ_INTERNAL_NAME, "size", "()I", true)
        visitTypeInsn(Opcodes.ANEWARRAY, elementInternalName) // seq, arr
        visitInsn(Opcodes.DUP_X1) // arr, seq, arr
        visitMethodInsn(
            Opcodes.INVOKEINTERFACE,
            SCALA_SEQ_INTERNAL_NAME,
            "copyToArray",
            "(Ljava/lang/Object;)I",
            true,
        ) // arr, count
        visitInsn(Opcodes.POP) // arr
    }

    /** name+descriptor -> (is it `ACC_STATIC`, is it `ACC_PUBLIC`), gathered without visiting any code. */
    private data class HostShape(val members: Map<String, Pair<Boolean, Boolean>>)

    /** A real, accessible superclass `<init>` [ClassFileEditor.moduleClass] can safely delegate to. */
    private data class SuperInit(
        val internalName: String,
        val descriptor: String,
        val args: List<ClassFileEditor.SuperCtorArg> = emptyList(),
    )

    private const val OBJECT_INTERNAL_NAME = "java/lang/Object"
    private const val PLAIN_NO_ARG_INIT_DESC = "()V"

    /**
     * Reads [parentInternalName]'s real `.class` (via [hostClassBytes]) for a PUBLIC or PROTECTED `<init>`
     * this module class's own `<init>` can call in `super()` position, preferring
     * [ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC] over a plain `()V` one — 08-08 measured (real
     * vendored `arrow.core.Option`/`None`) that Kotlin's own `private Option()` primary constructor is
     * NOT externally callable, but Kotlin always also generates a PUBLIC
     * `Option(DefaultConstructorMarker)` overload specifically for external subclass delegation, which is
     * exactly the one `None`'s own real `<init>` itself calls (`aload_0; aconst_null; invokespecial
     * Option.<init>(DefaultConstructorMarker); return`). When neither shape is confirmed PUBLIC/PROTECTED
     * on the real class file (including when [parentInternalName] is null, or the class file cannot be
     * read), this degrades to plain `java.lang.Object` — [ClassFileEditor.moduleClass]'s pre-08-08
     * behaviour — rather than emitting a `super()` call that would fail to link.
     */
    private fun resolveSuperInit(
        parentInternalName: String?,
        rootInternalName: String,
        hostClassBytes: (String) -> ByteArray?,
    ): SuperInit {
        val fallback = SuperInit(OBJECT_INTERNAL_NAME, PLAIN_NO_ARG_INIT_DESC)
        if (parentInternalName == null) return fallback
        val bytes = hostClassBytes(parentInternalName) ?: return fallback

        var hasMarkerCtor = false
        var hasPlainCtor = false
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    val isAccessible = access and (Opcodes.ACC_PUBLIC or Opcodes.ACC_PROTECTED) != 0
                    if (name == "<init>" && isAccessible) {
                        if (descriptor == ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC) hasMarkerCtor = true
                        if (descriptor == PLAIN_NO_ARG_INIT_DESC) hasPlainCtor = true
                    }
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return when {
            hasMarkerCtor -> SuperInit(
                parentInternalName,
                ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC,
                listOf(ClassFileEditor.SuperCtorArg.ConstNull("Lkotlin/jvm/internal/DefaultConstructorMarker;")),
            )

            hasPlainCtor -> SuperInit(parentInternalName, PLAIN_NO_ARG_INIT_DESC)

            else -> getterSourcedSuperInit(parentInternalName, bytes, rootInternalName, hostClassBytes) ?: fallback
        }
    }

    /** One real member [getterSourcedSuperInit]'s chain walk found that could supply a super-constructor
     *  argument: a real, accessible zero-arg instance getter; a real `access$get<X>$p` static bridge (with
     *  its declaring class and its single parameter's class, for [ClassFileEditor
     *  .SuperCtorArg.HostStaticAccessor]'s own owner/param fields); or, as a last resort, a real private
     *  instance field with no getter or bridge of its own, read reflectively. Keyed for matching by
     *  [returnDescriptor] — the JVM type the member actually produces. */
    private sealed interface SuperCtorArgCandidate {
        val returnDescriptor: String

        data class InstanceGetter(val name: String, override val returnDescriptor: String) : SuperCtorArgCandidate

        data class StaticAccessor(
            val ownerInternalName: String,
            val name: String,
            val paramInternalName: String,
            override val returnDescriptor: String,
        ) : SuperCtorArgCandidate

        /** A real private instance field declared on [ownerInternalName], with no accessible getter or
         *  `access$get` bridge of its own — the fourth, last-resort tier. Never placed in the main `pool`;
         *  only consulted per-parameter when the accessible pool has zero matches. */
        data class PrivateField(
            val ownerInternalName: String,
            val name: String,
            override val returnDescriptor: String,
        ) : SuperCtorArgCandidate
    }

    private const val MAX_SUPERCLASS_CHAIN_HOPS = 16

    private const val DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR = "Lkotlin/jvm/internal/DefaultConstructorMarker;"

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
    private fun isKotlinDefaultDispatchCtor(descriptor: String): Boolean {
        val params = Type.getMethodType(descriptor).argumentTypes
        if (params.size < 2) return false
        val marker = params.last()
        val mask = params[params.size - 2]
        return marker.descriptor == DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR && mask.descriptor == "I"
    }

    /** This descriptor's own param list with a trailing `(int, DefaultConstructorMarker)` pair appended --
     *  the exact shape [isKotlinDefaultDispatchCtor] recognizes as a REAL ctor's dispatch sibling. Used to
     *  identify, among several non-dispatch `<init>` candidates, which ONE is the genuine full-arity
     *  kotlinc ctor (its own dispatch sibling really exists) versus a Kettle-synthesized reduced-arity
     *  overload (which never has one). */
    private fun String.withTrailingMarkerAndMask(): String {
        val methodType = Type.getMethodType(this)
        val params = methodType.argumentTypes.map { it.descriptor } + listOf("I", DEFAULT_CONSTRUCTOR_MARKER_DESCRIPTOR)
        return "(${params.joinToString("")})${methodType.returnType.descriptor}"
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
        parentInternalName: String,
        parentBytes: ByteArray,
        rootInternalName: String,
        hostClassBytes: (String) -> ByteArray?,
    ): SuperInit? = nullable {
        val parentReader = ClassReader(parentBytes)
        assume(parentReader.access and Opcodes.ACC_ABSTRACT == 0)

        val candidateCtorDescriptors = mutableListOf<String>()
        val dispatchCtorDescriptors = mutableListOf<String>()
        ClassReader(parentBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    val isAccessible = access and (Opcodes.ACC_PUBLIC or Opcodes.ACC_PROTECTED) != 0
                    if (name == "<init>" && isAccessible && Type.getMethodType(descriptor).argumentTypes.isNotEmpty()) {
                        if (isKotlinDefaultDispatchCtor(descriptor)) {
                            dispatchCtorDescriptors += descriptor
                        } else {
                            candidateCtorDescriptors += descriptor
                        }
                    }
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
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
            candidateCtorDescriptors.size == 1 -> {
                candidateCtorDescriptors.single()
            }

            candidateCtorDescriptors.size > 1 && dispatchCtorDescriptors.isNotEmpty() -> {
                val fullArityMatches = candidateCtorDescriptors.filter { candidate ->
                    dispatchCtorDescriptors.any { it == candidate.withTrailingMarkerAndMask() }
                }
                fullArityMatches.singleOrNull().nn()
            }

            else -> {
                abort()
            }
        }

        val rootBytes = hostClassBytes(rootInternalName).nn()
        assume(declaresInstanceField(rootBytes, rootInternalName))

        // Walk rootInternalName's own superclass chain (root first), stopping at java.lang.Object, an
        // unreadable class, or MAX_SUPERCLASS_CHAIN_HOPS -- never visiting java.lang.Object itself, which is
        // what keeps its own toString()/getClass() out of the candidate pool below.
        val chainNodes = if (rootInternalName == OBJECT_INTERNAL_NAME) {
            emptyList()
        } else {
            generateSequence(rootInternalName to rootBytes) { (_, bytes) ->
                val superName = ClassReader(bytes).superName
                if (superName == null || superName == OBJECT_INTERNAL_NAME) {
                    null
                } else {
                    hostClassBytes(superName)?.let { superName to it }
                }
            }.take(MAX_SUPERCLASS_CHAIN_HOPS).toList()
        }
        val chainInternalNames = chainNodes.map { it.first }

        val pool = mutableListOf<SuperCtorArgCandidate>()
        val privateFields = mutableListOf<SuperCtorArgCandidate.PrivateField>()
        for ((className, bytes) in chainNodes) {
            ClassReader(bytes).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        val isAccessible = access and (Opcodes.ACC_PUBLIC or Opcodes.ACC_PROTECTED) != 0
                        val isStatic = access and Opcodes.ACC_STATIC != 0
                        val isBridgeOrSynthetic = access and (Opcodes.ACC_BRIDGE or Opcodes.ACC_SYNTHETIC) != 0
                        val returnDescriptor = splitDescriptor(descriptor).second
                        when {
                            name.startsWith("get") && !isStatic && !isBridgeOrSynthetic && isAccessible &&
                                descriptor.startsWith("()") -> {
                                pool += SuperCtorArgCandidate.InstanceGetter(name, returnDescriptor)
                            }

                            name.startsWith($$"access$get") && isStatic && access and Opcodes.ACC_PUBLIC != 0 -> {
                                val params = Type.getMethodType(descriptor).argumentTypes
                                val paramInternalName = params
                                    .singleOrNull()
                                    ?.descriptor
                                    ?.takeIf { it.startsWith("L") && it.endsWith(";") }
                                    ?.removeSurrounding("L", ";")
                                if (paramInternalName != null && paramInternalName in chainInternalNames) {
                                    pool += SuperCtorArgCandidate.StaticAccessor(
                                        className,
                                        name,
                                        paramInternalName,
                                        returnDescriptor,
                                    )
                                }
                            }
                        }
                        return null
                    }

                    override fun visitField(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        value: Any?,
                    ): FieldVisitor? {
                        val isStatic = access and Opcodes.ACC_STATIC != 0
                        val isPrivate = access and Opcodes.ACC_PRIVATE != 0
                        val isSynthetic = access and Opcodes.ACC_SYNTHETIC != 0
                        if (!isStatic && isPrivate && !isSynthetic) {
                            privateFields += SuperCtorArgCandidate.PrivateField(className, name, descriptor)
                        }
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
        }

        val args = mutableListOf<ClassFileEditor.SuperCtorArg>()
        for (paramDescriptor in Type.getMethodType(ctorDescriptor).argumentTypes.map { it.descriptor }) {
            val accessible = pool.filter { it.returnDescriptor == paramDescriptor }
            val match = when {
                accessible.size == 1 -> {
                    accessible.single()
                }

                accessible.isEmpty() && (paramDescriptor.startsWith("L") || paramDescriptor.startsWith("[")) -> {
                    privateFields.singleOrNull { it.returnDescriptor == paramDescriptor }.nn()
                }

                else -> {
                    abort()
                }
            }
            args += when (match) {
                is SuperCtorArgCandidate.InstanceGetter -> {
                    ClassFileEditor.SuperCtorArg.HostGetter(rootInternalName, match.name, paramDescriptor)
                }

                is SuperCtorArgCandidate.StaticAccessor -> {
                    ClassFileEditor.SuperCtorArg.HostStaticAccessor(
                        rootInternalName,
                        match.ownerInternalName,
                        match.name,
                        match.paramInternalName,
                        paramDescriptor,
                    )
                }

                is SuperCtorArgCandidate.PrivateField -> {
                    ClassFileEditor.SuperCtorArg.HostPrivateField(
                        rootInternalName,
                        match.ownerInternalName,
                        match.name,
                        paramDescriptor,
                    )
                }
            }
        }
        SuperInit(parentInternalName, ctorDescriptor, args)
    }

    /** True when [hostBytes] declares a `public static final INSTANCE` field of exactly `L<hostInternalName>;`
     *  -- a real Kotlin singleton, never a `$package` facade's own synthetic, kotlinc-never-compiled name. */
    private fun declaresInstanceField(hostBytes: ByteArray, hostInternalName: String): Boolean {
        var found = false
        ClassReader(hostBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    if (name == "INSTANCE" && access and Opcodes.ACC_STATIC != 0 &&
                        descriptor == "L$hostInternalName;"
                    ) {
                        found = true
                    }
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    /**
     * Reads [hostClassBytes]' declared method members (name+descriptor -> is-static), using the exact ASM
     * `SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES` read-back idiom [ClassFileEditor]'s own private
     * `declaredMembersOf` uses (that function stays private — this is a copy of the idiom, not a visibility
     * widening).
     */
    private fun readHostShape(hostClassBytes: ByteArray): HostShape {
        val members = mutableMapOf<String, Pair<Boolean, Boolean>>()
        ClassReader(hostClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    members["$name$descriptor"] =
                        (access and Opcodes.ACC_STATIC != 0) to (access and Opcodes.ACC_PUBLIC != 0)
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

    /** A [RuntimeBackingSpec.Forwarder] that passed every verify-or-skip check: [effectiveHostName] is the
     *  real host method name to invoke (may diverge from [RuntimeBackingSpec.Forwarder.hostName] under
     *  [RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED]), and [transplantOps] is non-null
     *  exactly when the real target is a non-public instance method reached via instruction transplant
     *  instead of a plain `INVOKESTATIC`/`INVOKEVIRTUAL`. */
    private data class ResolvedForwarder(
        val forwarder: RuntimeBackingSpec.Forwarder,
        val effectiveHostName: String,
        val transplantOps: List<(MethodVisitor) -> Unit>?,
    )

    /**
     * Builds [spec]'s module class with a real `MODULE$` plus one forwarding method per member in
     * [spec.forwarders], verified against the real host class bytes [hostClassBytes] supplies.
     *
     * @param hostClassBytes reads the real, kotlinc-emitted `.class` for a host internal name, or null when
     *   that class does not exist in the compiler output. A member whose host is missing, or whose exact
     *   name+descriptor is not declared on that host with the expected staticness, is SKIPPED with a
     *   reason — never forwarded blind.
     */
    fun apply(spec: RuntimeBackingSpec, hostClassBytes: (String) -> ByteArray?): BackingResult<Applied> {
        if (spec.kind != RuntimeBackingKind.MODULE_FACADE || spec.moduleInternalName.isBlank()) {
            return BackingResult.Skipped(
                "kettle: ModuleFacadeRuntimeBacking.apply called with kind=${spec.kind}, " +
                    "moduleInternalName='${spec.moduleInternalName}' -- not a MODULE_FACADE spec",
            )
        }

        // One real-class read per distinct host, not per member.
        val hostShapes = mutableMapOf<String, HostShape?>()

        fun shapeOf(host: String): HostShape? =
            hostShapes.getOrPut(host) { hostClassBytes(host)?.let { readHostShape(it) } }

        val skippedMembers = mutableListOf<String>()
        val superInit = resolveSuperInit(spec.parentInternalName, spec.rootInternalName, hostClassBytes)

        val moduleBytes = ClassFileEditor.moduleClass(
            spec.moduleInternalName,
            interfaces = spec.interfaceInternalNames,
            superInternalName = superInit.internalName,
            superInitDescriptor = superInit.descriptor,
            superInitArgs = superInit.args,
        ) {
            // hostName: the REAL Kotlin method name on the host -- equal to `name`
            // for a Kotlin `fun`, but a `get<Name>` getter for a `val` property, since kotlinc never
            // compiles a property to a bare-named method the way scalac's own VALDEF is called.
            // For a value-class-erased `fun`, the real host method carries kotlinc's
            // undocumented `-<hash>` name-mangle -- resolve it by scanning the compiled host `.class`
            // for the single method whose name is `<name>-<hash>` and whose descriptor is exactly the
            // (already-erased) forwarder descriptor. 0 or >1 candidates => skip with a located reason.
            // Every lookup below is keyed on hostDescriptor -- the REAL host method's own descriptor,
            // which for a vararg forwarder is the array shape, not this facade's own Seq-shaped one.
            //
            // Resolved first, for every forwarder, before any bytecode is emitted: several real,
            // measured gaps (a missing host, a name-mangle miscount, a staticness mismatch, a private
            // inline-body target) can only be told apart by walking this same verify chain, and a
            // resolve-then-emit split keeps that chain in one place instead of re-deriving
            // effectiveHostName/transplantOps inside the emission loop below.
            val resolvedForwarders = spec.forwarders.mapNotNull { forwarder ->
                val (name, _, hostInternalName, hostIsStatic, hostName, _, _, hostNameResolution, hostDescriptor, _) = forwarder
                val shape = shapeOf(hostInternalName)
                if (shape == null) {
                    skippedMembers += "kettle: ${spec.moduleInternalName}.$name forwards to " +
                        "$hostInternalName, which has no compiled class file; skipped"
                    return@mapNotNull null
                }
                val effectiveHostName: String
                val actualIsStatic: Boolean
                val actualIsPublic: Boolean
                when (hostNameResolution) {
                    RuntimeBackingSpec.HostNameResolution.EXACT -> {
                        val key = "$hostName$hostDescriptor"
                        val resolved = shape.members[key]
                        if (resolved == null) {
                            skippedMembers +=
                                "kettle: ${spec.moduleInternalName}.$name expected " +
                                "$hostInternalName.$hostName$hostDescriptor, but that host " +
                                "declares under '$hostName': " +
                                shape.members.keys.filter { it.startsWith(hostName) }
                            return@mapNotNull null
                        }
                        effectiveHostName = hostName
                        actualIsStatic = resolved.first
                        actualIsPublic = resolved.second
                    }

                    RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED -> {
                        val candidates = shape.members.keys.filter {
                            it.startsWith("$name-") && it.endsWith(hostDescriptor)
                        }
                        if (candidates.size != 1) {
                            skippedMembers +=
                                "kettle: ${spec.moduleInternalName}.$name -> a name-mangled " +
                                "value-class method on $hostInternalName: expected exactly one method " +
                                "matching '$name-*$hostDescriptor', found ${candidates.size}: " +
                                "$candidates; skipped"
                            return@mapNotNull null
                        }
                        effectiveHostName = candidates.single().removeSuffix(hostDescriptor)
                        val resolved = shape.members.getValue(candidates.single())
                        actualIsStatic = resolved.first
                        actualIsPublic = resolved.second
                    }
                }
                if (actualIsStatic != hostIsStatic) {
                    skippedMembers += "kettle: ${spec.moduleInternalName}.$name expected " +
                        "$hostInternalName.$effectiveHostName$hostDescriptor to be " +
                        "${if (hostIsStatic) "static" else "an instance method"}, but it is " +
                        "${if (actualIsStatic) "static" else "an instance method"}; skipped"
                    return@mapNotNull null
                }

                // Real, measured gap (IllegalAccessError on kotlin.Result.success/.failure, both
                // `public inline fun` on Result's companion -- see InlineBodyTransplantRuntimeBacking's own
                // KDoc): a forwarding target that genuinely exists with the right staticness can still be
                // NOT PUBLIC -- kotlinc compiles an inline function's own body to a private method nobody
                // ever calls directly (every real call site inlines it instead). INVOKEing it from this
                // facade is always IllegalAccessError. A static private target has no safe transplant
                // receiver story here (its own slot 0 may be a real, read parameter, not an unused `this`)
                // -- skipped outright; an instance one is attempted via instruction transplant.
                val transplantOps: List<(MethodVisitor) -> Unit>? = if (actualIsPublic) {
                    null
                } else if (actualIsStatic) {
                    skippedMembers += "kettle: ${spec.moduleInternalName}.$name forwards to non-public " +
                        "static $hostInternalName.$effectiveHostName$hostDescriptor; skipped (no safe " +
                        "way to call a private static target)"
                    return@mapNotNull null
                } else {
                    val result = InlineBodyTransplantRuntimeBacking.capture(
                        hostInternalName,
                        effectiveHostName,
                        hostDescriptor,
                        hostClassBytes,
                    )
                    if (result.ops == null) {
                        skippedMembers += requireNotNull(result.skipReason)
                        return@mapNotNull null
                    }
                    result.ops
                }

                ResolvedForwarder(forwarder, effectiveHostName, transplantOps)
            }

            for ((forwarder, effectiveHostName, transplantOps) in resolvedForwarders) {
                val (name, descriptor, hostInternalName, hostIsStatic, _, companionOuterInternalName, companionFieldName, _, hostDescriptor, varargElementInternalName) = forwarder
                val (facadeParamDescriptors, returnDescriptor) = splitDescriptor(descriptor)
                val (hostParamDescriptors, hostReturnDescriptor) = splitDescriptor(hostDescriptor)
                // The varargs access flag is deliberately never set here: under this Seq-shaped facade the
                // last parameter is a scala.collection.immutable.Seq, not an array, so the flag would
                // misdescribe the method's own real shape -- and dotc's own call-site erasure never reads it.
                method(name, descriptor) {
                    if (transplantOps != null) {
                        for (it in transplantOps) {
                            it(this)
                        }
                    } else if (hostIsStatic) {
                        if (varargElementInternalName != null) {
                            loadArgsBridgingTrailingSeq(
                                facadeParamDescriptors,
                                varargElementInternalName,
                                firstSlot = 1,
                            )
                        } else {
                            loadArgsBridgingNothing(facadeParamDescriptors, hostParamDescriptors, firstSlot = 1)
                        }
                        visitMethodInsn(
                            Opcodes.INVOKESTATIC,
                            hostInternalName,
                            effectiveHostName,
                            hostDescriptor,
                            false,
                        )
                    } else {
                        // Companion-facade gap: a COMPANION's singleton
                        // is a named static field on its OUTER class (`GETSTATIC outer.<CompanionName>`),
                        // never an INSTANCE field on the companion class itself -- mirrors
                        // CaseClassRuntimeBacking's own identical branch. Before this fix, a plain
                        // class's own companion facade (now built by `allFor`'s `companionFacadeSpec`)
                        // was the FIRST caller to ever reach this INSTANCE-only branch with a companion
                        // host, producing bytecode that read a real, reproduced
                        // `NoSuchFieldError: <Companion> INSTANCE` -- a companion class never declares
                        // one.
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
                        if (varargElementInternalName != null) {
                            loadArgsBridgingTrailingSeq(
                                facadeParamDescriptors,
                                varargElementInternalName,
                                firstSlot = 1,
                            )
                        } else {
                            loadArgsBridgingNothing(facadeParamDescriptors, hostParamDescriptors, firstSlot = 1)
                        }
                        visitMethodInsn(
                            Opcodes.INVOKEVIRTUAL,
                            hostInternalName,
                            effectiveHostName,
                            hostDescriptor,
                            false,
                        )
                    }
                    // transplantOps' own trailing return was already stripped by InlineBodyTransplantRuntimeBacking
                    // .capture (it carried the PRIVATE target's own real, erased return type, not this
                    // facade's) -- every path, transplanted or not, ends with this SAME, correctly-typed
                    // return. castNothingReturn is a no-op whenever the host didn't just return Void.
                    castNothingReturn(returnDescriptor, hostReturnDescriptor)
                    emitReturn(returnDescriptor)
                }
            }

            // One thin forwarder per suspend member -- IDENTICAL loadArgs/INVOKESTATIC|INVOKEVIRTUAL/
            // emitReturn body shape the spec.forwarders loop above already uses (51-03's own measurement: a
            // suspend forwarder's real ABI, one extra trailing reference parameter and an Object return, is
            // already handled correctly by this SAME mechanism with zero new emission code). Verified by
            // SuspendRuntimeBacking.verify FIRST, whose own skip reason is "suspend forwarder"-prefixed, so a
            // suspend-specific real-descriptor mismatch is diagnosable as such in a build log (SC2).
            for (forwarder in spec.suspendForwarders) {
                val reason = SuspendRuntimeBacking.verify(forwarder, hostClassBytes(forwarder.hostInternalName))
                if (reason != null) {
                    skippedMembers += reason
                } else {
                    val (facadeParamDescriptors, returnDescriptor) = splitDescriptor(forwarder.descriptor)
                    val (hostParamDescriptors, _) = splitDescriptor(forwarder.hostDescriptor)
                    method(forwarder.name, forwarder.descriptor) {
                        if (forwarder.hostIsStatic) {
                            loadArgsBridgingDirect(
                                facadeParamDescriptors,
                                firstSlot = 1,
                                forwarder.directBridgeParamIndices,
                                hostParamDescriptors,
                            )
                            visitMethodInsn(
                                Opcodes.INVOKESTATIC,
                                forwarder.hostInternalName,
                                forwarder.hostName,
                                forwarder.hostDescriptor,
                                false,
                            )
                        } else {
                            if (forwarder.companionOuterInternalName != null && forwarder.companionFieldName != null) {
                                visitFieldInsn(
                                    Opcodes.GETSTATIC,
                                    forwarder.companionOuterInternalName,
                                    forwarder.companionFieldName,
                                    "L${forwarder.hostInternalName};",
                                )
                            } else {
                                visitFieldInsn(
                                    Opcodes.GETSTATIC,
                                    forwarder.hostInternalName,
                                    "INSTANCE",
                                    "L${forwarder.hostInternalName};",
                                )
                            }
                            loadArgsBridgingDirect(
                                facadeParamDescriptors,
                                firstSlot = 1,
                                forwarder.directBridgeParamIndices,
                                hostParamDescriptors,
                            )
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                forwarder.hostInternalName,
                                forwarder.hostName,
                                forwarder.hostDescriptor,
                                false,
                            )
                        }
                        // A suspend function's own synchronous fast-path return -- a genuine, direct,
                        // non-nullable kotlin.Result<T> -- needs the COROUTINE_SUSPENDED-check-then-box-impl
                        // sequence kotlinc's own compiled invokeSuspend already uses at this exact position
                        // (evidence/62.2-01); every OTHER suspend forwarder keeps the plain, unmodified
                        // emitReturn shape.
                        if (forwarder.directBridgeReturn) {
                            emitSuspendCheckedBoxReturn()
                        } else {
                            emitReturn(returnDescriptor)
                        }
                    }
                }
            }

            // One new reduced-arity INSTANCE method per trailing-
            // default-suffix overload (default-value half) -- identical body shape to CaseClassRuntimeBacking's own use of
            // DefaultForwarderRuntimeBacking, just landing on THIS (facade/module/companion) class
            // instead of a real root class. Verified against the real host's own compiled bytes before
            // being emitted -- never bytecode that lies.
            for (forwarder in spec.defaultForwarders) {
                val reason = DefaultForwarderRuntimeBacking.verify(
                    forwarder,
                    hostClassBytes(forwarder.hostInternalName),
                )
                if (reason != null) {
                    skippedMembers += reason
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(forwarder)
                    }
                }
            }

            // One new INSTANCE method per operator-alias forwarder -- identical shape to
            // this object's own use of DefaultForwarderRuntimeBacking just above, just calling through
            // to the real, unchanged, plain-named method (INVOKEVIRTUAL, no mask/dummy suffix) instead
            // of bouncing through kotlinc's own `$default`. Verified against the real host's own
            // compiled bytes before being emitted -- never bytecode that lies.
            for (alias in spec.operatorAliases) {
                val reason = OperatorAliasRuntimeBacking.verify(alias, hostClassBytes(alias.hostInternalName))
                if (reason != null) {
                    skippedMembers += reason
                } else {
                    method(alias.name, alias.descriptor) {
                        OperatorAliasRuntimeBacking.emitBody(this, alias)
                    }
                }
            }

            // One new INSTANCE method per direct-position kotlin.Result box/unbox bridge -- identical
            // shape to this object's own use of OperatorAliasRuntimeBacking just above, plus the
            // unbox-impl/box-impl steps real kotlinc never inserts itself at this position. Verified
            // against the real host's own compiled bytes before being emitted -- never bytecode that lies.
            // Same real, measured gap InlineBodyTransplantRuntimeBacking's own KDoc describes
            // (IllegalAccessError on kotlin.Result.Companion.success/.failure, both `public inline fun`
            // compiled to a `private` JVM method) -- `verify` below only confirms EXISTENCE and
            // staticness, never public-ness, so a bridge whose real target is private needs the exact
            // same transplant-or-skip treatment the ordinary forwarders loop above already applies.
            val resolvedBridges = spec.directBoxBridges.mapNotNull { bridge ->
                val hostBytesForBridge = hostClassBytes(bridge.hostInternalName)
                val reason = DirectBoxBridgeRuntimeBacking.verify(bridge, hostBytesForBridge)
                if (reason != null) {
                    skippedMembers += reason
                    return@mapNotNull null
                }
                val bridgeTransplantOps: List<MethodVisitor.() -> Unit>? =
                    if (requireNotNull(hostBytesForBridge) { "verify already confirmed $bridge has host bytes" }
                            .let { DirectBoxBridgeRuntimeBacking.isPublicTarget(bridge, it) }
                    ) {
                        null
                    } else if (bridge.receiverSource == DefaultReceiverSource.NONE) {
                        skippedMembers += "kettle: ${spec.moduleInternalName}.${bridge.name} forwards to " +
                            "non-public static ${bridge.hostInternalName}.${bridge.hostName}${bridge.hostDescriptor}; " +
                            "skipped (no safe way to call a private static target)"
                        return@mapNotNull null
                    } else {
                        val result = InlineBodyTransplantRuntimeBacking.capture(
                            bridge.hostInternalName,
                            bridge.hostName,
                            bridge.hostDescriptor,
                            hostClassBytes,
                        )
                        if (result.ops == null) {
                            skippedMembers += requireNotNull(result.skipReason)
                            return@mapNotNull null
                        }
                        result.ops
                    }
                bridge to bridgeTransplantOps
            }

            for ((bridge, bridgeTransplantOps) in resolvedBridges) {
                method(bridge.name, bridge.descriptor) {
                    if (bridgeTransplantOps != null) {
                        emitTransplantedBody(bridge, bridgeTransplantOps)
                    } else {
                        emitBody(bridge)
                    }
                }
            }

            // One new method per getter-less, @JvmField-hoisted companion val -- identical
            // verify-then-emit shape to spec.operatorAliases just above, targeting a real STATIC FIELD
            // instead of a real method. Verified against the real field owner's own compiled bytes
            // before being emitted -- never bytecode that lies.
            for (forwarder in spec.fieldForwarders) {
                val reason = CompanionFieldRuntimeBacking.verify(
                    forwarder,
                    hostClassBytes(forwarder.fieldOwnerInternalName),
                )
                if (reason != null) {
                    skippedMembers += reason
                } else {
                    method(forwarder.name, forwarder.descriptor) {
                        CompanionFieldRuntimeBacking.emitBody(this, forwarder)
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
            if (hostClassBytes(spec.rootInternalName) != null) {
                method("equals", "(Ljava/lang/Object;)Z") {
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitVarInsn(Opcodes.ALOAD, 1)
                    val notSameRef = Label()
                    visitJumpInsn(Opcodes.IF_ACMPNE, notSameRef)
                    visitInsn(Opcodes.ICONST_1)
                    visitInsn(Opcodes.IRETURN)
                    visitLabel(notSameRef)
                    visitVarInsn(Opcodes.ALOAD, 1)
                    visitTypeInsn(Opcodes.INSTANCEOF, spec.rootInternalName)
                    visitInsn(Opcodes.IRETURN)
                }
            }
        }

        return BackingResult.Backed(Applied(moduleBytes, skippedMembers + spec.varargCollisionDiagnostics))
    }
}
