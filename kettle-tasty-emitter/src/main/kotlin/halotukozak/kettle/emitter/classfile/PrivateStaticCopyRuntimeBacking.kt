package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.FrameType
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Handle
import org.objectweb.asm.Label

/**
 * Copies a private static method, the body kotlinc keeps for a function every Kotlin caller inlines, into the
 * facade as a private static method of the same descriptor. Another private static it calls is copied along. A
 * body that reaches anything else the facade cannot access is skipped with the reason.
 */
internal object PrivateStaticCopyRuntimeBacking {
    sealed interface Result {
        /** [methods] to declare on the facade; the forwarder calls [entryName]. */
        data class Ok(val entryName: NonEmptyString, val methods: List<CopiedMethod>) : Result

        data class Skip(val reason: String) : Result
    }

    class CopiedMethod(
        val name: NonEmptyString,
        val descriptor: Descriptor,
        val replay: (MethodVisitor) -> Unit,
    )

    private data class Target(
        val owner: JvmInternalName,
        val name: NonEmptyString,
        val descriptor: Descriptor
    ) {
        val copyName: NonEmptyString
            get() = NES($$"kettle$copy$$${owner.toString().substringAfterLast('/')}$$$name")

        override fun toString(): String = "$owner.$name$descriptor"
    }

    fun copy(
        facade: JvmInternalName,
        host: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): Result {
        val root = declaring(host, name, descriptor, hostClassBytes)
            ?: return Result.Skip("kettle: $host declares no private static $name$descriptor to copy")
        val access = ClassAccess(hostClassBytes)
        val targets = linkedSetOf(root)
        val pending = mutableListOf(root)
        while (pending.isNotEmpty()) {
            val target = pending.removeLast()
            val scan = Scan(access, hostClassBytes)
            if (!visitBody(target, hostClassBytes, scan)) {
                return Result.Skip("kettle: $target has no compiled body to copy; skipped")
            }
            scan.rejected?.let { return Result.Skip("kettle: cannot copy $target -- $it; skipped") }
            for (called in scan.privateStatics) {
                if (targets.add(called)) pending += called
            }
        }
        val methods = targets.map { target ->
            CopiedMethod(target.copyName, target.descriptor) { visitor ->
                check(visitBody(target, hostClassBytes, Replay(visitor, facade, targets, hostClassBytes))) {
                    "$target was scanned and is gone"
                }
            }
        }
        return Result.Ok(root.copyName, methods)
    }

    /** The class up [owner]'s superclass chain that declares the member as a private static, or null. */
    private fun declaring(
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): Target? {
        var current: JvmInternalName = owner
        while (true) {
            val bytes = hostClassBytes(current) ?: return null
            var found: AccessFlag? = null
            ClassReader(bytes).visit(
                onMethod = { access, n, d -> if (n == name && d == descriptor) found = access },
            )
            found?.let { access ->
                return Target(current, name, descriptor).takeIf { !access.isPublic && access.isStatic }
            }
            if (current.toString() == "java/lang/Object") return null
            current = ClassReader(bytes).superName
        }
    }

    private fun visitBody(
        target: Target,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        body: MethodVisitor,
    ): Boolean {
        val bytes = hostClassBytes(target.owner) ?: return false
        var visited = false
        ClassReader(bytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name != target.name || descriptor != target.descriptor) return null
                    visited = true
                    return body
                }
            },
        )
        return visited
    }

    private fun isPlatform(owner: JvmInternalName): Boolean = owner.startsWith("java/") || owner.startsWith("javax/")

    /** Finds what [body] reaches that the facade cannot, and the private statics to copy along. */
    private class Scan(private val access: ClassAccess, private val hostClassBytes: (JvmInternalName) -> ByteArray?,) :
        MethodVisitor(APIVersion.ASM9) {
        val privateStatics = mutableListOf<Target>()
        var rejected: String? = null
            private set

        private fun reject(reason: String) {
            if (rejected == null) rejected = reason
        }

        private fun requireClass(owner: JvmInternalName) {
            val element = owner.toString().trimStart('[')
            val name = if (element == owner.toString()) {
                owner
            } else {
                // A primitive array element has no class to check.
                if (!element.startsWith('L')) return
                JvmInternalName(element.removePrefix("L").removeSuffix(";"))
            }
            if (!isPlatform(name) && !access.isPublicClass(name)) reject("$name is not public")
        }

        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) = requireClass(typeName)

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) {
            if (!isPlatform(owner) && !access.isPublicMember(owner, name, descriptor, isField = true)) {
                reject("field $owner.$name is not public")
            }
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            when {
                name.toString() == "reifiedOperationMarker" -> reject("it has a reified type check")

                owner.toString().startsWith('[') -> requireClass(owner)

                isPlatform(owner) || access.isPublicMember(owner, name, descriptor, isField = false) -> Unit

                // An interface method may be inherited from a superinterface, and none of them is private.
                opcode == Opcode.INVOKEINTERFACE && access.isPublicClass(owner) -> Unit

                else -> {
                    val called = declaring(owner, name, descriptor, hostClassBytes)
                    if (opcode == Opcode.INVOKESTATIC && called != null) {
                        privateStatics += called
                    } else {
                        reject("$owner.$name$descriptor is not public")
                    }
                }
            }
        }

        override fun visitLdcInsn(value: Any?) {
            if (value is org.objectweb.asm.Type && value.sort != org.objectweb.asm.Type.METHOD) {
                requireClass(JvmInternalName(value.internalName))
            }
        }

        override fun visitInvokeDynamicInsn(
            name: NonEmptyString,
            descriptor: Descriptor,
            bootstrapMethodHandle: Handle?,
            vararg bootstrapMethodArguments: Any?,
        ) {
            if (bootstrapMethodHandle?.owner != "java/lang/invoke/StringConcatFactory") {
                reject("invokedynamic $name")
            }
        }

        override fun visitTryCatchBlock(
            start: Label,
            end: Label,
            handler: Label,
            type: Type,
        ) = Unit

        override fun visitMultiANewArrayInsn(descriptor: Descriptor, numDimensions: Int) =
            requireClass(JvmInternalName(descriptor.toString()))

        override fun visitAnnotationDefault() = null

        override fun visitAnnotation(descriptor: Descriptor, visible: Boolean) = null

        override fun visitParameterAnnotation(
            parameter: Int,
            descriptor: Descriptor,
            visible: Boolean
        ) = null
    }

    /**
     * Writes the body into [target], retargeting calls to the copied statics. The caller opens and closes the
     * method, and frames are recomputed by the writer.
     */
    private class Replay(
        target: MethodVisitor,
        private val facade: JvmInternalName,
        private val copied: Set<Target>,
        private val hostClassBytes: (JvmInternalName) -> ByteArray?,
    ) : MethodVisitor(APIVersion.ASM9, target) {
        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            val called = if (opcode == Opcode.INVOKESTATIC) {
                declaring(owner, name, descriptor, hostClassBytes)?.takeIf { it in copied }
            } else {
                null
            }
            if (called == null) {
                super.visitMethodInsn(opcode, owner, name, descriptor, isInterface)
            } else {
                super.visitMethodInsn(opcode, facade, called.copyName, descriptor, false)
            }
        }

        override fun visitParameter(name: NonEmptyString, access: AccessFlag) = Unit

        override fun visitAnnotationDefault() = null

        override fun visitAnnotation(descriptor: Descriptor, visible: Boolean) = null

        override fun visitParameterAnnotation(
            parameter: Int,
            descriptor: Descriptor,
            visible: Boolean
        ) = null

        override fun visitAnnotableParameterCount(parameterCount: Int, visible: Boolean) = Unit

        override fun visitCode() = Unit

        override fun visitFrame(
            type: FrameType,
            numLocal: Int,
            local: Array<Any?>?,
            numStack: Int,
            stack: Array<Any?>?,
        ) = Unit

        override fun visitLineNumber(line: Int, start: Label) = Unit

        override fun visitLocalVariable(
            name: NonEmptyString,
            descriptor: Descriptor,
            signature: String?,
            start: Label,
            end: Label,
            index: Int,
        ) = Unit

        override fun visitMaxs(maxStack: Int, maxLocals: Int) = Unit

        override fun visitEnd() = Unit
    }
}
