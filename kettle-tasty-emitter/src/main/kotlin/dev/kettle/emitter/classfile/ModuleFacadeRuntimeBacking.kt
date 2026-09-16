package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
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
    data class Applied(val moduleBytes: ByteArray, val skippedMembers: List<String>)

    /** Loads [descriptors] onto the stack starting at [firstSlot], advancing by each type's real slot width. */
    private fun MethodVisitor.loadArgs(descriptors: List<String>, firstSlot: Int) =
        descriptors.fold(firstSlot) { slot, descriptor ->
            val type = Type.getType(descriptor)
            visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot)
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

    /** name+descriptor -> true when declared `ACC_STATIC`, gathered without visiting any code. */
    private data class HostShape(val members: Map<String, Boolean>)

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
    private fun resolveSuperInit(parentInternalName: String?, hostClassBytes: (String) -> ByteArray?): SuperInit {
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
            else -> fallback
        }
    }

    /**
     * Reads [hostClassBytes]' declared method members (name+descriptor -> is-static), using the exact ASM
     * `SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES` read-back idiom [ClassFileEditor]'s own private
     * `declaredMembersOf` uses (that function stays private — this is a copy of the idiom, not a visibility
     * widening).
     */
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
        val superInit = resolveSuperInit(spec.parentInternalName, hostClassBytes)

        val moduleBytes = ClassFileEditor.moduleClass(
            spec.moduleInternalName,
            interfaces = emptyList(),
            superInternalName = superInit.internalName,
            superInitDescriptor = superInit.descriptor,
            superInitArgs = superInit.args,
        ) {
            for (forwarder in spec.forwarders) {
                val name = forwarder.name
                val descriptor = forwarder.descriptor
                val hostDescriptor = forwarder.hostDescriptor
                val hostInternalName = forwarder.hostInternalName
                val hostIsStatic = forwarder.hostIsStatic
                val hostName = forwarder.hostName
                val companionOuterInternalName = forwarder.companionOuterInternalName
                val companionFieldName = forwarder.companionFieldName
                val varargElementInternalName = forwarder.varargElementInternalName
                val shape = shapeOf(hostInternalName)
                if (shape == null) {
                    skippedMembers += "kettle: ${spec.moduleInternalName}.$name forwards to " +
                        "$hostInternalName, which has no compiled class file; skipped"
                    continue
                }
                // hostName: the REAL Kotlin method name on the host -- equal to `name`
                // for a Kotlin `fun`, but a `get<Name>` getter for a `val` property, since kotlinc never
                // compiles a property to a bare-named method the way scalac's own VALDEF is called.
                // For a value-class-erased `fun`, the real host method carries kotlinc's
                // undocumented `-<hash>` name-mangle -- resolve it by scanning the compiled host `.class`
                // for the single method whose name is `<name>-<hash>` and whose descriptor is exactly the
                // (already-erased) forwarder descriptor. 0 or >1 candidates => skip with a located reason.
                // Every lookup below is keyed on hostDescriptor -- the REAL host method's own descriptor,
                // which for a vararg forwarder is the array shape, not this facade's own Seq-shaped one.
                val effectiveHostName: String
                val actualIsStatic: Boolean
                when (forwarder.hostNameResolution) {
                    RuntimeBackingSpec.HostNameResolution.EXACT -> {
                        val key = "$hostName$hostDescriptor"
                        val resolvedStatic = shape.members[key]
                        if (resolvedStatic == null) {
                            skippedMembers +=
                                "kettle: ${spec.moduleInternalName}.$name expected " +
                                "$hostInternalName.$hostName$hostDescriptor, but that host " +
                                "declares under '$hostName': " +
                                shape.members.keys.filter { it.startsWith(hostName) }
                            continue
                        }
                        effectiveHostName = hostName
                        actualIsStatic = resolvedStatic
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
                            continue
                        }
                        effectiveHostName = candidates.single().removeSuffix(hostDescriptor)
                        actualIsStatic = shape.members.getValue(candidates.single())
                    }
                }
                if (actualIsStatic != hostIsStatic) {
                    skippedMembers += "kettle: ${spec.moduleInternalName}.$name expected " +
                        "$hostInternalName.$effectiveHostName$hostDescriptor to be " +
                        "${if (hostIsStatic) "static" else "an instance method"}, but it is " +
                        "${if (actualIsStatic) "static" else "an instance method"}; skipped"
                    continue
                }

                val (facadeParamDescriptors, returnDescriptor) = splitDescriptor(descriptor)
                // The varargs access flag is deliberately never set here: under this Seq-shaped facade the
                // last parameter is a scala.collection.immutable.Seq, not an array, so the flag would
                // misdescribe the method's own real shape -- and dotc's own call-site erasure never reads it.
                method(name, descriptor) {
                    if (hostIsStatic) {
                        if (varargElementInternalName != null) {
                            loadArgsBridgingTrailingSeq(facadeParamDescriptors, varargElementInternalName, firstSlot = 1)
                        } else {
                            loadArgs(facadeParamDescriptors, firstSlot = 1)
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
                            loadArgsBridgingTrailingSeq(facadeParamDescriptors, varargElementInternalName, firstSlot = 1)
                        } else {
                            loadArgs(facadeParamDescriptors, firstSlot = 1)
                        }
                        visitMethodInsn(
                            Opcodes.INVOKEVIRTUAL,
                            hostInternalName,
                            effectiveHostName,
                            hostDescriptor,
                            false,
                        )
                    }
                    emitReturn(returnDescriptor)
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
                    continue
                }
                method(forwarder.name, forwarder.descriptor) {
                    this.emitBody(forwarder)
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
                    continue
                }
                method(alias.name, alias.descriptor) {
                    OperatorAliasRuntimeBacking.emitBody(this, alias)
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
                    continue
                }
                method(forwarder.name, forwarder.descriptor) {
                    CompanionFieldRuntimeBacking.emitBody(this, forwarder)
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
