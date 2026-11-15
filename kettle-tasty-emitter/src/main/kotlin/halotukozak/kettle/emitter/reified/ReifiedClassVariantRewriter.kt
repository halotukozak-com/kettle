package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.FrameType
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.Type as AsmType

/**
 * Rewrites the compiled fallback body of a Kotlin `inline fun <reified T>` into the body of a method that
 * takes one extra trailing `scala.reflect.ClassTag` parameter per reified type parameter, which is what a
 * Scala `def f[T: ClassTag](...)` compiles to.
 *
 * kotlinc leaves `Intrinsics.reifiedOperationMarker(kind, "T")` in the fallback body, followed by a
 * placeholder operation on `java.lang.Object`; at a real call site the inliner swaps the placeholder for the
 * concrete type. For a bounded parameter (`<reified T : Comparable<T>>`) the placeholder is the bound
 * class instead of `Object`. A Scala caller cannot inline, so the placeholder is swapped here for the tag's
 * class. The prologue turns each tag into two `Class` locals: the raw `runtimeClass`, which is the primitive class for
 * `ClassTag.Int` (so `T::class.java` stays `int.class`, as in Kotlin), and a boxed one for `isInstance` and
 * `cast`, which fail on a primitive class for every boxed value:
 *
 * ```
 * kind 3 (is)         instanceof Object   ->  aload boxed; swap; invokevirtual Class.isInstance
 * kind 1 (as)         checkcast Object    ->  aload boxed; swap; invokevirtual Class.cast
 * kind 4 (class lit)  ldc Object.class    ->  aload raw
 * ```
 *
 * A bounded placeholder is swapped the same way. After the replaced `Class.cast` a `checkcast` to the bound
 * is re-emitted, so later bytecode keeps its static type.
 *
 * Delegation to another reified function needs nothing extra: kotlinc has already inlined the callee into
 * the host and relabelled its markers with the host's own parameter names.
 *
 * The result is an instruction list to be replayed into an INSTANCE method of a facade whose descriptor is
 * the host's descriptor followed by one `ClassTag` per entry of `reifiedParameterNames`: the host is static,
 * so every local slot shifts by one for the facade's `this`, and the host's own locals (everything above its
 * parameters) shift again past the tag parameters and the boxed-class locals the prologue adds. The raw
 * class overwrites its tag's slot. The trailing return is stripped, like
 * [InlineBodyTransplantRuntimeBacking.capture], so the caller emits its own correctly-typed one.
 *
 * A host that holds no marker is never rewritten, because replaying it would call a method that still
 * throws. The one exception is a `@JvmMultifileClass` facade stub (loads, one static call into a
 * `<host>__*` part class of the input, return): it is resolved one hop to the part method that holds the
 * markers, which is then rewritten.
 *
 * Calls to classes outside the input are accepted when [externalClassBytes] shows a public class declaring
 * the public member; it never makes a host or a multifile part resolvable. A string-concat `invokedynamic`
 * is replayed as is.
 *
 * A try/catch block is replayed with its labels, so the exception table stays valid; a handler type must be a
 * platform, stdlib or public class. A reified marker inside a handler is an ordinary is-check on the caught value.
 *
 * Anything outside the proven shapes (other marker kinds, `typeOf`, unknown parameter names,
 * switches, any other `invokedynamic`, calls into non-public members) is refused with a reason instead of
 * rewritten.
 */
internal object ReifiedClassVariantRewriter {
    sealed interface Result {
        data class Ok(
            val ops: List<(MethodVisitor) -> Unit>,
            val extraClasses: Map<NonEmptyString, ByteArray> = emptyMap(),
        ) : Result

        data class Skip(val reason: String) : Result
    }

    private const val IS_KIND = 3
    private const val AS_KIND = 1
    private const val CLASS_LITERAL_KIND = 4

    private val INTRINSICS = NES("kotlin/jvm/internal/Intrinsics")
    private val MARKER = NES("reifiedOperationMarker")
    private val OBJECT = NES("java/lang/Object")
    private val CLASS = NES("java/lang/Class")
    private val CLASS_TAG = NES("scala/reflect/ClassTag")
    private val METHOD_TYPE = NES("java/lang/invoke/MethodType")
    private val INIT = NES("<init>")
    private val TRUSTED_PREFIXES = listOf("java/", "javax/", "kotlin/")
    private const val STRING_CONCAT_FACTORY = "java/lang/invoke/StringConcatFactory"

    fun rewrite(
        hostBytes: ByteArray,
        hostName: NonEmptyString,
        hostDescriptor: NonEmptyString,
        reifiedParameterNames: List<NonEmptyString>,
        hostClassBytes: (NonEmptyString) -> ByteArray?,
        externalClassBytes: (NonEmptyString) -> ByteArray? = { null },
    ): Result = rewrite(
        hostBytes,
        hostName,
        hostDescriptor,
        reifiedParameterNames,
        hostClassBytes,
        externalClassBytes,
        followStub = true,
    )

    private fun rewrite(
        hostBytes: ByteArray,
        hostName: NonEmptyString,
        hostDescriptor: NonEmptyString,
        reifiedParameterNames: List<NonEmptyString>,
        hostClassBytes: (NonEmptyString) -> ByteArray?,
        externalClassBytes: (NonEmptyString) -> ByteArray?,
        followStub: Boolean,
    ): Result {
        var captured: Capture? = null
        val hostParameterSlots = Type.getArgumentTypes(hostDescriptor).sumOf { it.size }
        ClassReader(hostBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name != hostName || descriptor != hostDescriptor) return null
                    val capture = Capture(
                        reifiedParameterNames,
                        hostParameterSlots,
                        hostClassBytes,
                        externalClassBytes,
                        isStatic = access.isStatic,
                    )
                    captured = capture
                    return capture
                }
            },
        )
        val capture = captured ?: return Result.Skip(
            "kettle: the host declares no method $hostName$hostDescriptor to rewrite into a ClassTag-taking variant; skipped",
        )
        if (capture.markerCount == 0) {
            val part = if (followStub) capture.partTarget(ClassReader(hostBytes).className, hostClassBytes) else null
            return part?.let { (bytes, target) ->
                rewrite(
                    bytes,
                    target.name,
                    target.descriptor,
                    reifiedParameterNames,
                    hostClassBytes,
                    externalClassBytes,
                    followStub = false,
                )
            } ?: Result.Skip(
                "kettle: cannot rewrite reified $hostName$hostDescriptor -- ${capture.rejected ?: "the host holds no reified marker, so replaying it would call an unrewritten method"}; skipped",
            )
        }
        capture.rejected?.let {
            return Result.Skip("kettle: cannot rewrite reified $hostName$hostDescriptor -- $it; skipped")
        }
        return Result.Ok(capture.prologue() + capture.finishedOps())
    }

    private data class MethodRef(val owner: NonEmptyString, val name: NonEmptyString, val descriptor: NonEmptyString)

    private class Capture(
        private val reified: List<NonEmptyString>,
        private val hostParameterSlots: Int,
        hostClassBytes: (NonEmptyString) -> ByteArray?,
        externalClassBytes: (NonEmptyString) -> ByteArray?,
        isStatic: Boolean,
    ) : MethodVisitor(APIVersion.ASM9) {
        private val accessBytes: (NonEmptyString) -> ByteArray? = { hostClassBytes(it) ?: externalClassBytes(it) }
        private val ops = mutableListOf<(MethodVisitor) -> Unit>()

        var rejected: String? = if (isStatic) null else "the host method is not static"
            private set

        private var lastConst: Pair<Int, Int>? = null
        private var lastLdc: Triple<String, Int, Int>? = null
        private var pendingKind: Int? = null
        private var pendingParameter = 0
        private var lastReturnIndex = -1
        private var instructionCount = 0
        private var loadCount = 0
        private val staticCalls = mutableListOf<MethodRef>()

        var markerCount = 0
            private set
        private val labelIndices = mutableSetOf<Int>()
        private val tryCatchOps = mutableListOf<(MethodVisitor) -> Unit>()

        /**
         * Exception-table entries followed by the instructions to replay, without the trailing return. The
         * end-of-scope labels after the return are dropped unless an exception-table entry refers to one.
         */
        fun finishedOps(): List<(MethodVisitor) -> Unit> {
            val onlyLabelsAfterReturn = (lastReturnIndex + 1 until ops.size).all { it in labelIndices }
            val body = when {
                lastReturnIndex < 0 || !onlyLabelsAfterReturn -> ops
                tryCatchOps.isNotEmpty() -> ops.filterIndexed { index, _ -> index != lastReturnIndex }
                else -> ops.subList(0, lastReturnIndex)
            }
            return tryCatchOps + body
        }

        /**
         * The part method a `@JvmMultifileClass` facade stub forwards to, with its class bytes, or null when
         * the body is anything but parameter loads, one static call into a `<hostOwner>__*` class of the
         * input, and a return.
         */
        fun partTarget(
            hostOwner: NonEmptyString,
            hostClassBytes: (NonEmptyString) -> ByteArray?,
        ): Pair<ByteArray, MethodRef>? {
            val target = staticCalls.singleOrNull() ?: return null
            val forwardsOnly = lastReturnIndex >= 0 && instructionCount == loadCount + 2
            if (!forwardsOnly || !target.owner.startsWith("${hostOwner}__")) return null
            return hostClassBytes(target.owner)?.let { it to target }
        }

        private fun reject(reason: String) {
            if (rejected == null) rejected = reason
        }

        private fun slot(index: Int): Int = if (index < hostParameterSlots) index + 1 else index + 1 + 2 * reified.size

        private fun rawClassSlot(parameterIndex: Int): Int = hostParameterSlots + 1 + parameterIndex

        private fun boxedClassSlot(parameterIndex: Int): Int = hostParameterSlots + 1 + reified.size + parameterIndex

        /** Per tag: `raw = tag.runtimeClass(); boxed = MethodType.methodType(raw).wrap().returnType()`. */
        fun prologue(): List<(MethodVisitor) -> Unit> = reified.indices.map { i ->
            val raw = rawClassSlot(i)
            val boxed = boxedClassSlot(i)
            val op: (MethodVisitor) -> Unit = { visitor ->
                visitor.visitVarInsn(Opcode.ALOAD, raw)
                visitor.visitMethodInsn(
                    Opcode.INVOKEINTERFACE,
                    CLASS_TAG,
                    NES("runtimeClass"),
                    NES("()Ljava/lang/Class;"),
                    true,
                )
                visitor.visitInsn(Opcode.DUP)
                visitor.visitVarInsn(Opcode.ASTORE, raw)
                visitor.visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    METHOD_TYPE,
                    NES("methodType"),
                    NES("(Ljava/lang/Class;)Ljava/lang/invoke/MethodType;"),
                    false,
                )
                visitor.visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    METHOD_TYPE,
                    NES("wrap"),
                    NES("()Ljava/lang/invoke/MethodType;"),
                    false,
                )
                visitor.visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    METHOD_TYPE,
                    NES("returnType"),
                    NES("()Ljava/lang/Class;"),
                    false,
                )
                visitor.visitVarInsn(Opcode.ASTORE, boxed)
            }
            op
        }

        private fun add(op: (MethodVisitor) -> Unit) {
            if (pendingKind != null) {
                reject("a reified marker is not directly followed by its operation")
                pendingKind = null
            }
            ops += op
            instructionCount++
            lastConst = null
            lastLdc = null
        }

        private fun isTrusted(owner: NonEmptyString): Boolean = TRUSTED_PREFIXES.any { owner.startsWith(it) }

        private fun isPublicClass(owner: NonEmptyString): Boolean =
            accessBytes(owner)?.let { ClassReader(it).access.isPublic } ?: false

        /**
         * The owner is a public class and the first class up its superclass chain that declares the member
         * declares it public, which is how the JVM resolves the reference. A class whose bytes are unknown
         * ends the walk as refused.
         */
        private fun isPublicMember(
            owner: NonEmptyString,
            name: NonEmptyString,
            descriptor: NonEmptyString,
            isField: Boolean,
        ): Boolean {
            if (!isPublicClass(owner)) return false
            var declaring: NonEmptyString = owner
            while (true) {
                val bytes = accessBytes(declaring) ?: return false
                declaredAccess(bytes, name, descriptor, isField)?.let { return it.isPublic }
                if (declaring == OBJECT) return false
                declaring = ClassReader(bytes).superName
            }
        }

        private fun declaredAccess(
            bytes: ByteArray,
            name: NonEmptyString,
            descriptor: NonEmptyString,
            isField: Boolean,
        ): AccessFlag? {
            var found: AccessFlag? = null
            ClassReader(bytes).visit(
                onField = { access, n, d ->
                    if (isField && n == name && d == descriptor) {
                        found = access
                        abort()
                    }
                },
                onMethod = { access, n, d ->
                    if (!isField && n == name && d == descriptor) {
                        found = access
                        abort()
                    }
                },
            )
            return found
        }

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
            val shifted = slot(varIndex)
            if (opcode.underlying in Opcode.ILOAD.underlying..Opcode.ALOAD.underlying) loadCount++
            add { it.visitVarInsn(opcode, shifted) }
        }

        override fun visitIincInsn(varIndex: Int, increment: Int) {
            val shifted = slot(varIndex)
            add { it.visitIincInsn(shifted, increment) }
        }

        override fun visitInsn(opcode: Opcode) {
            val value = opcode.underlying - Opcode.ICONST_0.underlying
            when {
                opcode.underlying in Opcode.IRETURN.underlying..Opcode.RETURN.underlying -> {
                    add { it.visitInsn(opcode) }
                    lastReturnIndex = ops.lastIndex
                }

                value in 0..5 -> {
                    add { it.visitInsn(opcode) }
                    lastConst = value to ops.lastIndex
                }

                else -> add { it.visitInsn(opcode) }
            }
        }

        override fun visitIntInsn(opcode: Opcode, operand: Int) {
            add { it.visitIntInsn(opcode, operand) }
            if (opcode == Opcode.BIPUSH) lastConst = operand to ops.lastIndex
        }

        override fun visitLdcInsn(value: Any?) {
            val pendingKind = pendingKind
            if (pendingKind == CLASS_LITERAL_KIND && value is AsmType && value.sort == AsmType.OBJECT) {
                this.pendingKind = null
                val cls = rawClassSlot(pendingParameter)
                ops += { it.visitVarInsn(Opcode.ALOAD, cls) }
                return
            }
            val const = lastConst
            add { it.visitLdcInsn(value) }
            if (value is String && const != null && const.second == ops.lastIndex - 1) {
                lastLdc = Triple(value, const.first, const.second)
            }
        }

        override fun visitTypeInsn(opcode: Opcode, typeName: NonEmptyString) {
            val pendingKind = pendingKind
            val cls = boxedClassSlot(pendingParameter)
            when {
                pendingKind == IS_KIND && opcode == Opcode.INSTANCEOF -> {
                    this.pendingKind = null
                    ops += {
                        it.visitVarInsn(Opcode.ALOAD, cls)
                        it.visitInsn(Opcode.SWAP)
                        it.visitMethodInsn(Opcode.INVOKEVIRTUAL, CLASS, NES("isInstance"), NES("(Ljava/lang/Object;)Z"), false)
                    }
                }

                pendingKind == AS_KIND && opcode == Opcode.CHECKCAST -> {
                    this.pendingKind = null
                    if (typeName != OBJECT && !isTrusted(typeName) && !isPublicClass(typeName)) {
                        reject("a bound $typeName, which is neither a platform or stdlib class nor a public class")
                    }
                    ops += {
                        it.visitVarInsn(Opcode.ALOAD, cls)
                        it.visitInsn(Opcode.SWAP)
                        it.visitMethodInsn(
                            Opcode.INVOKEVIRTUAL,
                            CLASS,
                            NES("cast"),
                            NES("(Ljava/lang/Object;)Ljava/lang/Object;"),
                            false,
                        )
                        if (typeName != OBJECT) it.visitTypeInsn(Opcode.CHECKCAST, typeName)
                    }
                }

                !isTrusted(typeName) && !isPublicClass(typeName) -> {
                    reject("a type instruction on $typeName, which is neither a platform or stdlib class nor a public class")
                    add { it.visitTypeInsn(opcode, typeName) }
                }

                else -> add { it.visitTypeInsn(opcode, typeName) }
            }
        }

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: NonEmptyString,
            name: NonEmptyString,
            descriptor: NonEmptyString,
        ) {
            val staticAccess = opcode == Opcode.GETSTATIC || opcode == Opcode.PUTSTATIC
            when {
                !staticAccess -> reject("accesses instance field $owner.$name")
                !isTrusted(owner) && !isPublicMember(owner, name, descriptor, isField = true) ->
                    reject("reads or writes non-public field $owner.$name:$descriptor")
            }
            add { it.visitFieldInsn(opcode, owner, name, descriptor) }
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: NonEmptyString,
            name: NonEmptyString,
            descriptor: NonEmptyString,
            isInterface: Boolean,
        ) {
            if (owner == INTRINSICS && name == MARKER) {
                openMarker()
                return
            }
            when {
                opcode == Opcode.INVOKESPECIAL && !(name == INIT && (isTrusted(owner) || isPublicClass(owner))) ->
                    reject("invokespecial $owner.$name$descriptor")

                !isTrusted(owner) && !isPublicMember(owner, name, descriptor, isField = false) ->
                    reject("calls non-public target $owner.$name$descriptor")
            }
            if (opcode == Opcode.INVOKESTATIC) staticCalls += MethodRef(owner, name, descriptor)
            add { it.visitMethodInsn(opcode, owner, name, descriptor, isInterface) }
        }

        /** Consumes the `iconst kind; ldc "T"` just captured and arms the operation that must follow. */
        private fun openMarker() {
            val ldc = lastLdc
            if (ldc == null || pendingKind != null) {
                reject("a reified marker call is not preceded by its constant operands")
                return
            }
            val [name, kind, constIndex] = ldc
            markerCount++
            while (ops.size > constIndex) ops.removeLast()
            lastConst = null
            lastLdc = null
            val parameterIndex = reified.indexOf(NES(name))
            when {
                kind !in listOf(IS_KIND, AS_KIND, CLASS_LITERAL_KIND) ->
                    reject("marker kind $kind for '$name' is not an is-check, as-cast or class literal")

                parameterIndex < 0 -> reject("the marker names '$name', which has no ClassTag parameter ($reified)")

                else -> {
                    pendingKind = kind
                    pendingParameter = parameterIndex
                }
            }
        }

        override fun visitJumpInsn(opcode: Opcode, label: Label) = add { it.visitJumpInsn(opcode, label) }

        override fun visitLabel(label: Label) {
            ops += { it.visitLabel(label) }
            labelIndices += ops.lastIndex
        }

        override fun visitTryCatchBlock(start: Label, end: Label, handler: Label, type: Type) {
            val handlerType = type.internalName
            if (!isTrusted(handlerType) && !isPublicClass(handlerType)) {
                reject("a try/catch handler type $handlerType, which is neither a platform or stdlib class nor a public class")
            }
            tryCatchOps += { it.visitTryCatchBlock(start, end, handler, type) }
        }

        override fun visitInvokeDynamicInsn(
            name: NonEmptyString,
            descriptor: NonEmptyString,
            bootstrapMethodHandle: Handle?,
            vararg bootstrapMethodArguments: Any?,
        ) {
            val concat = bootstrapMethodHandle?.owner == STRING_CONCAT_FACTORY &&
                bootstrapMethodArguments.all { it is String || it is Int }
            if (concat) {
                add { it.visitInvokeDynamicInsn(name, descriptor, bootstrapMethodHandle, *bootstrapMethodArguments) }
            } else {
                reject("invokedynamic $name$descriptor")
            }
        }

        override fun visitMultiANewArrayInsn(descriptor: NonEmptyString, numDimensions: Int) =
            reject("multianewarray $descriptor")

        override fun visitTableSwitchInsn(min: Int, max: Int, dflt: Label, vararg labels: Label) =
            reject("tableswitch")

        override fun visitLookupSwitchInsn(dflt: Label, keys: IntArray?, labels: Array<Label>?) =
            reject("lookupswitch")

        override fun visitLineNumber(line: Int, start: Label) {}

        override fun visitFrame(type: FrameType, numLocal: Int, local: Array<Any?>?, numStack: Int, stack: Array<Any?>?) {}

        override fun visitLocalVariable(
            name: NonEmptyString,
            descriptor: NonEmptyString,
            signature: String?,
            start: Label,
            end: Label,
            index: Int,
        ) {}

        override fun visitMaxs(maxStack: Int, maxLocals: Int) {}

        override fun visitCode() {}

        override fun visitEnd() {
            if (pendingKind != null) reject("a reified marker is not followed by its operation")
        }
    }
}
