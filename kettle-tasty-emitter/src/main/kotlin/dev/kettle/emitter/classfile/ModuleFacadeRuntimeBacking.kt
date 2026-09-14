package dev.kettle.emitter.classfile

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
 * `NoSuchFieldError: MODULE$` gap Phase 7 carried forward for `$package` facades and plain objects, whose
 * module class Kettle previously wrote as [KettleClassFileWriter.emptyClass]'s zero-member stub. Follows
 * [CaseClassRuntimeBacking]'s own never-trust-a-computed-descriptor-over-the-real-class-file rule: a
 * forwarder is emitted ONLY when the real, kotlinc-emitted host `.class` declares the exact
 * `name + descriptor` it targets, with the expected `ACC_STATIC`-ness — anything else is SKIPPED with a
 * reason rather than emitted as bytecode that lies (a wrong forwarder is a `NoSuchMethodError` at the
 * consumer's runtime, which no typecheck catches).
 *
 * Forwarding shapes, grounded in 08-02-SUMMARY.md's measured facts:
 * ```
 * // static host (a file facade): ALOAD 1..N; INVOKESTATIC host.name descriptor; <return>
 * // instance host (a plain object): GETSTATIC host.INSTANCE Lhost;; ALOAD 1..N; INVOKEVIRTUAL host.name descriptor; <return>
 * ```
 * `loadArgs` is copied verbatim from [CaseClassRuntimeBacking] (it advances by `Type.size`, which is what
 * makes `long`/`double` parameters land in the right slots).
 */
internal object ModuleFacadeRuntimeBacking {
    /** What [apply] produced. */
    sealed interface FacadeBackingResult {
        /** [moduleBytes] is the freshly built module class; [skippedMembers] names every forwarder that was NOT emitted. */
        data class Backed(
            val moduleBytes: ByteArray,
            val skippedMembers: List<String>,
        ) : FacadeBackingResult

        /** [reason] is a human-readable explanation, safe to print in a build log. */
        data class Skipped(
            val reason: String,
        ) : FacadeBackingResult
    }

    /** Loads [descriptors] onto the stack starting at [firstSlot], advancing by each type's real slot width. */
    private fun MethodVisitor.loadArgs(
        descriptors: List<String>,
        firstSlot: Int,
    ) {
        var slot = firstSlot
        for (descriptor in descriptors) {
            val type = Type.getType(descriptor)
            visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot)
            slot += type.size
        }
    }

    /** name+descriptor -> true when declared `ACC_STATIC`, gathered without visiting any code. */
    private data class HostShape(
        val members: Map<String, Boolean>,
    )

    /** A real, accessible superclass `<init>` [ClassFileEditor.moduleClass] can safely delegate to. */
    private data class SuperInit(
        val internalName: String,
        val descriptor: String,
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
            hasMarkerCtor -> SuperInit(parentInternalName, ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC)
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
    fun apply(
        spec: RuntimeBackingSpec,
        hostClassBytes: (String) -> ByteArray?,
    ): FacadeBackingResult {
        if (spec.kind != RuntimeBackingKind.MODULE_FACADE || spec.moduleInternalName.isBlank()) {
            return FacadeBackingResult.Skipped(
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

        val moduleBytes =
            ClassFileEditor.moduleClass(
                spec.moduleInternalName,
                interfaces = emptyList(),
                superInternalName = superInit.internalName,
                superInitDescriptor = superInit.descriptor,
            ) {
                spec.forwarders.forEach { forwarder ->
                    val shape = shapeOf(forwarder.hostInternalName)
                    if (shape == null) {
                        skippedMembers +=
                            "kettle: ${spec.moduleInternalName}.${forwarder.name} forwards to " +
                                "${forwarder.hostInternalName}, which has no compiled class file; skipped"
                        return@forEach
                    }
                    // hostName (FIDELITY-10): the REAL Kotlin method name on the host -- equal to `name`
                    // for a Kotlin `fun`, but a `get<Name>` getter for a `val` property, since kotlinc never
                    // compiles a property to a bare-named method the way scalac's own VALDEF is called.
                    // VALCLASS-01: for a value-class-erased `fun`, the real host method carries kotlinc's
                    // undocumented `-<hash>` name-mangle -- resolve it by scanning the compiled host `.class`
                    // for the single method whose name is `<name>-<hash>` and whose descriptor is exactly the
                    // (already-erased) forwarder descriptor. 0 or >1 candidates => skip with a located reason.
                    val effectiveHostName: String
                    val actualIsStatic: Boolean
                    when (forwarder.hostNameResolution) {
                        RuntimeBackingSpec.HostNameResolution.EXACT -> {
                            val key = "${forwarder.hostName}${forwarder.descriptor}"
                            val resolvedStatic = shape.members[key]
                            if (resolvedStatic == null) {
                                skippedMembers +=
                                    "kettle: ${spec.moduleInternalName}.${forwarder.name} expected " +
                                        "${forwarder.hostInternalName}.${forwarder.hostName}${forwarder.descriptor}, but that host " +
                                        "declares under '${forwarder.hostName}': " +
                                        shape.members.keys.filter { it.startsWith(forwarder.hostName) }
                                return@forEach
                            }
                            effectiveHostName = forwarder.hostName
                            actualIsStatic = resolvedStatic
                        }
                        RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED -> {
                            val candidates =
                                shape.members.keys.filter {
                                    it.startsWith("${forwarder.name}-") && it.endsWith(forwarder.descriptor)
                                }
                            if (candidates.size != 1) {
                                skippedMembers +=
                                    "kettle: ${spec.moduleInternalName}.${forwarder.name} -> a name-mangled " +
                                        "value-class method on ${forwarder.hostInternalName}: expected exactly one method " +
                                        "matching '${forwarder.name}-*${forwarder.descriptor}', found ${candidates.size}: " +
                                        "$candidates; skipped"
                                return@forEach
                            }
                            effectiveHostName = candidates.single().removeSuffix(forwarder.descriptor)
                            actualIsStatic = shape.members.getValue(candidates.single())
                        }
                    }
                    if (actualIsStatic != forwarder.hostIsStatic) {
                        skippedMembers +=
                            "kettle: ${spec.moduleInternalName}.${forwarder.name} expected " +
                                "${forwarder.hostInternalName}.$effectiveHostName${forwarder.descriptor} to be " +
                                "${if (forwarder.hostIsStatic) "static" else "an instance method"}, but it is " +
                                "${if (actualIsStatic) "static" else "an instance method"}; skipped"
                        return@forEach
                    }

                    val (paramDescriptors, returnDescriptor) = splitDescriptor(forwarder.descriptor)
                    method(forwarder.name, forwarder.descriptor) {
                        if (forwarder.hostIsStatic) {
                            loadArgs(paramDescriptors, firstSlot = 1)
                            visitMethodInsn(
                                Opcodes.INVOKESTATIC,
                                forwarder.hostInternalName,
                                effectiveHostName,
                                forwarder.descriptor,
                                false,
                            )
                        } else {
                            // FIDELITY-09/companion-facade gap (found 2026-08-29): a COMPANION's singleton
                            // is a named static field on its OUTER class (`GETSTATIC outer.<CompanionName>`),
                            // never an INSTANCE field on the companion class itself -- mirrors
                            // CaseClassRuntimeBacking's own identical branch. Before this fix, a plain
                            // class's own companion facade (now built by `allFor`'s `companionFacadeSpec`)
                            // was the FIRST caller to ever reach this INSTANCE-only branch with a companion
                            // host, producing bytecode that read a real, reproduced
                            // `NoSuchFieldError: <Companion> INSTANCE` -- a companion class never declares
                            // one.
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
                            loadArgs(paramDescriptors, firstSlot = 1)
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                forwarder.hostInternalName,
                                effectiveHostName,
                                forwarder.descriptor,
                                false,
                            )
                        }
                        emitReturn(returnDescriptor)
                    }
                }

                // FIDELITY-01 (default-value half): one new reduced-arity INSTANCE method per trailing-
                // default-suffix overload -- identical body shape to CaseClassRuntimeBacking's own use of
                // DefaultForwarderRuntimeBacking, just landing on THIS (facade/module/companion) class
                // instead of a real root class. Verified against the real host's own compiled bytes before
                // being emitted -- never bytecode that lies.
                spec.defaultForwarders.forEach { forwarder ->
                    val reason = DefaultForwarderRuntimeBacking.verify(forwarder, hostClassBytes(forwarder.hostInternalName))
                    if (reason != null) {
                        skippedMembers += reason
                        return@forEach
                    }
                    method(forwarder.name, forwarder.descriptor) {
                        DefaultForwarderRuntimeBacking.emitBody(this, forwarder)
                    }
                }

                // FIDELITY-02: one new INSTANCE method per operator-alias forwarder -- identical shape to
                // this object's own use of DefaultForwarderRuntimeBacking just above, just calling through
                // to the real, unchanged, plain-named method (INVOKEVIRTUAL, no mask/dummy suffix) instead
                // of bouncing through kotlinc's own `$default`. Verified against the real host's own
                // compiled bytes before being emitted -- never bytecode that lies.
                spec.operatorAliases.forEach { alias ->
                    val reason = OperatorAliasRuntimeBacking.verify(alias, hostClassBytes(alias.hostInternalName))
                    if (reason != null) {
                        skippedMembers += reason
                        return@forEach
                    }
                    method(alias.name, alias.descriptor) {
                        OperatorAliasRuntimeBacking.emitBody(this, alias)
                    }
                }

                // COMPANION-01: one new method per getter-less, @JvmField-hoisted companion val -- identical
                // verify-then-emit shape to spec.operatorAliases just above, targeting a real STATIC FIELD
                // instead of a real method. Verified against the real field owner's own compiled bytes
                // before being emitted -- never bytecode that lies.
                spec.fieldForwarders.forEach { forwarder ->
                    val reason = CompanionFieldRuntimeBacking.verify(forwarder, hostClassBytes(forwarder.fieldOwnerInternalName))
                    if (reason != null) {
                        skippedMembers += reason
                        return@forEach
                    }
                    method(forwarder.name, forwarder.descriptor) {
                        CompanionFieldRuntimeBacking.emitBody(this, forwarder)
                    }
                }

                // FIDELITY-12/13 (.planning/REQUIREMENTS.md): this module class is a runtime identity
                // PARALLEL to the real Kotlin singleton it fronts (spec.rootInternalName's own INSTANCE
                // field), not the same object -- so a value REAL Kotlin code produced (e.g. a function
                // returning a plain `object`) is never `eq` to this class's own MODULE$. javap-verified
                // against real scalac 3.3.8: a Scala 3 stable-id pattern (`case Off =>`) compiles to
                // `Off$.MODULE$.equals(scrutinee)` -- the FACADE is the equals() receiver, the real value is
                // the argument -- so overriding equals() HERE (never touching the real class's own compiled
                // bytecode) is sufficient to make that match succeed regardless of which side produced the
                // value. Sound for any object-shaped facade: a singleton carries no state, so any instance
                // of the real host class IS the same value by construction. Only added when a real host
                // class actually exists (a `$package` facade's `rootInternalName` is Kettle's own synthetic
                // name that kotlinc never writes -- nothing there to recognize as equal).
                //
                // Does NOT fix the reverse direction -- a Scala-constructed facade instance passed into real
                // Kotlin code that does `is Off` (a hard JVM `instanceof`, unaffected by any equals()
                // override) -- still open, see FIDELITY-13's own note in REQUIREMENTS.md.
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

        return FacadeBackingResult.Backed(moduleBytes, skippedMembers)
    }
}
