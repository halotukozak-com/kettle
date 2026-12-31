package halotukozak.kettle.metadata

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

private const val HOST = "kettle/scan/Host"
private const val ID_DESC = "(Ljava/lang/Object;)Ljava/lang/Object;"

private fun MethodVisitor.returnArgument() {
    visitCode()
    visitVarInsn(Opcodes.ALOAD, 0)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(1, 1)
    visitEnd()
}

private fun MethodVisitor.callMarkerThenReturnArgument() {
    visitCode()
    visitInsn(Opcodes.ICONST_0)
    visitLdcInsn("T")
    visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "kotlin/jvm/internal/Intrinsics",
        "reifiedOperationMarker",
        "(ILjava/lang/String;)V",
        false,
    )
    visitVarInsn(Opcodes.ALOAD, 0)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(2, 1)
    visitEnd()
}

private fun MethodVisitor.callMarkerThenReturnArgumentWithComputedKind() {
    visitCode()
    visitVarInsn(Opcodes.ILOAD, 1)
    visitLdcInsn("T")
    visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "kotlin/jvm/internal/Intrinsics",
        "reifiedOperationMarker",
        "(ILjava/lang/String;)V",
        false,
    )
    visitVarInsn(Opcodes.ALOAD, 0)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(2, 2)
    visitEnd()
}

private fun MethodVisitor.instantiateNestedClassThenReturnArgument() {
    visitCode()
    visitTypeInsn(Opcodes.NEW, "$HOST\$1")
    visitInsn(Opcodes.POP)
    visitVarInsn(Opcodes.ALOAD, 0)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(1, 1)
    visitEnd()
}

private fun MethodVisitor.instantiateNestedClassThenMarkerThenReturnArgument(marker: Pair<Int, String>) {
    visitCode()
    visitTypeInsn(Opcodes.NEW, "$HOST\$1")
    visitInsn(Opcodes.POP)
    visitVarInsn(Opcodes.ALOAD, 0)
    callMarker(marker.first, marker.second)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(2, 1)
    visitEnd()
}

private fun MethodVisitor.callMarker(kind: Int, name: String = "T") {
    if (kind in 0..5) visitInsn(Opcodes.ICONST_0 + kind) else visitIntInsn(Opcodes.BIPUSH, kind)
    visitLdcInsn(name)
    visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "kotlin/jvm/internal/Intrinsics",
        "reifiedOperationMarker",
        "(ILjava/lang/String;)V",
        false,
    )
}

private fun MethodVisitor.markerOfKindThenReturnArgument(vararg kinds: Int) {
    visitCode()
    visitVarInsn(Opcodes.ALOAD, 0)
    for (kind in kinds) callMarker(kind)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(2, 1)
    visitEnd()
}

private fun MethodVisitor.namedMarkersThenReturnArgument(vararg markers: Pair<Int, String>) {
    visitCode()
    visitVarInsn(Opcodes.ALOAD, 0)
    for ((kind, name) in markers) callMarker(kind, name)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(2, 1)
    visitEnd()
}

private fun MethodVisitor.markerThenIndy(
    bootstrapOwner: String,
    bootstrapName: String,
    bootstrapArguments: List<Any> = ["\u0001!"],
) {
    visitCode()
    visitVarInsn(Opcodes.ALOAD, 0)
    callMarker(3)
    visitInsn(Opcodes.POP)
    visitVarInsn(Opcodes.ALOAD, 0)
    visitInvokeDynamicInsn(
        "run",
        ID_DESC,
        Handle(
            Opcodes.H_INVOKESTATIC,
            bootstrapOwner,
            bootstrapName,
            "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;",
            false,
        ),
        *bootstrapArguments.toTypedArray(),
    )
    visitInsn(Opcodes.ARETURN)
    visitMaxs(2, 1)
    visitEnd()
}

private const val SUSPEND_DESC = "(Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
private const val DEFAULT_SUSPEND_DESC =
    "(Ljava/lang/Object;Lkotlin/coroutines/Continuation;ILjava/lang/Object;)Ljava/lang/Object;"

private fun MethodVisitor.inlineMarker(index: Int) {
    visitInsn(Opcodes.ICONST_0 + index)
    visitMethodInsn(Opcodes.INVOKESTATIC, "kotlin/jvm/internal/InlineMarker", "mark", "(I)V", false)
}

private fun MethodVisitor.suspendCall() {
    visitVarInsn(Opcodes.ALOAD, 0)
    visitVarInsn(Opcodes.ALOAD, 1)
    visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/scan/Other", "next", SUSPEND_DESC, false)
}

/** A suspend host: a class-literal marker, then [calls] suspend calls, each followed by [afterCall]. */
private fun ClassWriter.suspendHost(
    name: String,
    calls: Int,
    afterCall: MethodVisitor.() -> Unit,
) {
    val flags = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL
    visitMethod(flags, name, SUSPEND_DESC, null, null).apply {
        visitCode()
        callMarker(4)
        repeat(calls) {
            inlineMarker(0)
            suspendCall()
            inlineMarker(1)
            afterCall()
        }
        if (calls == 0) {
            visitInsn(Opcodes.ACONST_NULL)
            visitInsn(Opcodes.ARETURN)
        }
        visitMaxs(3, 2)
        visitEnd()
    }
}

private fun MethodVisitor.tailSuspendCall() {
    inlineMarker(0)
    suspendCall()
    inlineMarker(1)
    visitInsn(Opcodes.ARETURN)
}

/** A suspend host: a class-literal marker, then [body]. */
private fun ClassWriter.suspendMethod(
    name: String,
    descriptor: String = SUSPEND_DESC,
    body: MethodVisitor.() -> Unit,
) {
    val flags = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL
    visitMethod(flags, name, descriptor, null, null).apply {
        visitCode()
        callMarker(4)
        body()
        visitMaxs(3, 2)
        visitEnd()
    }
}

private fun hostClass(methods: ClassWriter.() -> Unit): ByteArray {
    val writer = ClassWriter(0)
    writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, HOST, null, "java/lang/Object", null)
    writer.methods()
    writer.visitEnd()
    return writer.toByteArray()
}

private fun ClassWriter.staticMethod(name: String, body: MethodVisitor.() -> Unit) {
    val flags = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC
    visitMethod(flags, name, ID_DESC, null, null).body()
}

private const val NESTED = "$HOST\$1"

private fun nestedClass(
    superName: String = "java/lang/Object",
    signature: String? = null,
    clinitReifies: Boolean = false,
    withMarker: Boolean = true,
    markerKind: Int = 3,
    readsOwnInstance: Boolean = false,
    withConstructor: Boolean = false,
): ByteArray {
    val writer = ClassWriter(0)
    writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, NESTED, signature, superName, null)
    if (withConstructor) {
        with(writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
            visitCode()
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 1)
            visitEnd()
        }
    }
    if (readsOwnInstance) {
        with(writer.visitMethod(Opcodes.ACC_PUBLIC, "self", "()V", null, null)) {
            visitCode()
            visitFieldInsn(Opcodes.GETSTATIC, NESTED, "INSTANCE", "L$NESTED;")
            visitInsn(Opcodes.POP)
            visitInsn(Opcodes.RETURN)
            visitMaxs(1, 1)
            visitEnd()
        }
    }
    if (withMarker) {
        writer.visitMethod(Opcodes.ACC_PUBLIC, "test", ID_DESC, null, null).markerOfKindThenReturnArgument(markerKind)
    }
    if (clinitReifies) {
        with(writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
            visitCode()
            visitMethodInsn(
                Opcodes.INVOKESTATIC,
                "kotlin/jvm/internal/Intrinsics",
                "needClassReification",
                "()V",
                false,
            )
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }
    writer.visitEnd()
    return writer.toByteArray()
}

private const val SUSPEND_LAMBDA = "kotlin/coroutines/jvm/internal/SuspendLambda"
private const val COMPLETION_DESC = "Lkotlin/coroutines/Continuation;"
private const val CREATE_DESC = "(Ljava/lang/Object;$COMPLETION_DESC)$COMPLETION_DESC"

/**
 * A suspend lambda as kotlinc emits one: a constructor taking the completion, a `create` that instantiates the
 * class itself, and an `invokeSuspend` holding [markerKinds] each followed by an `instanceof` placeholder.
 */
private fun suspendLambda(
    markerKinds: List<Int> = listOf(3, 4),
    constructors: Int = 1,
    createInstantiates: String? = NESTED,
    withCreate: Boolean = true,
    signature: String? = null,
    clinitReifies: Boolean = false,
): ByteArray {
    val writer = ClassWriter(0)
    writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, NESTED, signature, SUSPEND_LAMBDA, null)
    repeat(constructors) { index ->
        val descriptor = if (index == 0) "($COMPLETION_DESC)V" else "(I$COMPLETION_DESC)V"
        val completionSlot = if (index == 0) 1 else 2
        with(writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", descriptor, null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitInsn(Opcodes.ICONST_1)
            visitVarInsn(Opcodes.ALOAD, completionSlot)
            visitMethodInsn(Opcodes.INVOKESPECIAL, SUSPEND_LAMBDA, "<init>", "(I$COMPLETION_DESC)V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(3, 3)
            visitEnd()
        }
    }
    if (withCreate) {
        with(writer.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, "create", CREATE_DESC, null, null)) {
            visitCode()
            if (createInstantiates == null) {
                visitInsn(Opcodes.ACONST_NULL)
            } else {
                visitTypeInsn(Opcodes.NEW, createInstantiates)
                visitInsn(Opcodes.DUP)
                visitVarInsn(Opcodes.ALOAD, 2)
                visitMethodInsn(Opcodes.INVOKESPECIAL, createInstantiates, "<init>", "($COMPLETION_DESC)V", false)
            }
            visitInsn(Opcodes.ARETURN)
            visitMaxs(3, 3)
            visitEnd()
        }
    }
    with(writer.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, "invokeSuspend", ID_DESC, null, null)) {
        visitCode()
        visitVarInsn(Opcodes.ALOAD, 1)
        for (kind in markerKinds) {
            callMarker(kind)
            visitTypeInsn(Opcodes.INSTANCEOF, "java/lang/Object")
            visitInsn(Opcodes.POP)
            visitVarInsn(Opcodes.ALOAD, 1)
        }
        visitInsn(Opcodes.ARETURN)
        visitMaxs(2, 2)
        visitEnd()
    }
    if (clinitReifies) {
        with(writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
            visitCode()
            visitMethodInsn(
                Opcodes.INVOKESTATIC,
                "kotlin/jvm/internal/Intrinsics",
                "needClassReification",
                "()V",
                false,
            )
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }
    writer.visitEnd()
    return writer.toByteArray()
}

class ReifiedMarkerScanTest {
    private fun nestedIsSimple(nested: ByteArray?): Boolean {
        val bytes = hostClass { staticMethod("viaObject") { instantiateNestedClassThenReturnArgument() } }
        return AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("viaObject"), Descriptor(ID_DESC)) { name ->
            nested.takeIf { name.toString() == NESTED }
        }
    }

    @Test
    fun `a marker-bearing nested class that can be cloned keeps the host simple`() {
        nestedIsSimple(nestedClass()).shouldBeTrue()
    }

    @Test
    fun `a marker-free nested class keeps the host simple`() {
        nestedIsSimple(nestedClass(withMarker = false)).shouldBeTrue()
    }

    @Test
    fun `a nested class whose bytes cannot be read makes the host not simple`() {
        nestedIsSimple(null).shouldBeFalse()
    }

    @Test
    fun `a nested class extending a suspend lambda without a create that instantiates it makes the host not simple`() {
        nestedIsSimple(nestedClass(superName = SUSPEND_LAMBDA)).shouldBeFalse()
    }

    @Test
    fun `a nested suspend lambda with is-check and class-literal markers keeps the host simple`() {
        nestedIsSimple(suspendLambda()).shouldBeTrue()
        nestedIsSimple(suspendLambda(markerKinds = listOf(1, 3, 4))).shouldBeTrue()
    }

    @Test
    fun `a nested suspend lambda without any marker keeps the host simple`() {
        nestedIsSimple(suspendLambda(markerKinds = emptyList())).shouldBeTrue()
    }

    @Test
    fun `a nested suspend lambda holding a marker kind that is not simple makes the host not simple`() {
        nestedIsSimple(suspendLambda(markerKinds = listOf(3, 7))).shouldBeFalse()
    }

    @Test
    fun `a nested suspend lambda holding a typeOf marker keeps the host simple`() {
        nestedIsSimple(suspendLambda(markerKinds = listOf(3, 4, 6))).shouldBeTrue()
    }

    @Test
    fun `a nested class holding a typeOf marker keeps the host simple`() {
        nestedIsSimple(nestedClass(markerKind = 6)).shouldBeTrue()
    }

    @Test
    fun `the typeOf parameters include those of the classes the host instantiates`() {
        val bytes = hostClass {
            staticMethod("viaLambda") { instantiateNestedClassThenMarkerThenReturnArgument(6 to "A") }
        }
        val nested = suspendLambda(markerKinds = listOf(3, 4, 6))

        AsmClassFacts.reifiedTypeOfParameters(bytes, NES("viaLambda"), Descriptor(ID_DESC)) { name ->
            nested.takeIf { name.toString() == NESTED }
        } shouldEqual [NES("A"), NES("T")]
    }

    @Test
    fun `the typeOf parameters of an unreadable nested class are those of the host alone`() {
        val bytes = hostClass { staticMethod("viaLambda") { instantiateNestedClassThenReturnArgument() } }

        AsmClassFacts.reifiedTypeOfParameters(bytes, NES("viaLambda"), Descriptor(ID_DESC)).shouldBeEmpty()
    }

    @Test
    fun `a nested suspend lambda without a create keeps the host simple`() {
        nestedIsSimple(suspendLambda(withCreate = false)).shouldBeTrue()
    }

    @Test
    fun `a nested suspend lambda with a second constructor makes the host not simple`() {
        nestedIsSimple(suspendLambda(constructors = 2)).shouldBeFalse()
    }

    @Test
    fun `a nested suspend lambda whose create does not instantiate itself makes the host not simple`() {
        nestedIsSimple(suspendLambda(createInstantiates = null)).shouldBeFalse()
        nestedIsSimple(suspendLambda(createInstantiates = "$HOST\$2")).shouldBeFalse()
    }

    @Test
    fun `a nested suspend lambda with a superclass generic in a type variable makes the host not simple`() {
        nestedIsSimple(suspendLambda(signature = "Lkotlin/coroutines/jvm/internal/SuspendLambda<TT;>;")).shouldBeFalse()
    }

    @Test
    fun `a nested suspend lambda that is a singleton reached by instantiation makes the host not simple`() {
        nestedIsSimple(suspendLambda(clinitReifies = true)).shouldBeFalse()
    }

    @Test
    fun `a nested continuation of a suspend function keeps the host simple`() {
        nestedIsSimple(
            nestedClass(superName = "kotlin/coroutines/jvm/internal/ContinuationImpl", withConstructor = true),
        ).shouldBeTrue()
    }

    @Test
    fun `a nested restricted continuation makes the host not simple`() {
        nestedIsSimple(
            nestedClass(superName = "kotlin/coroutines/jvm/internal/RestrictedContinuationImpl"),
        ).shouldBeFalse()
    }

    @Test
    fun `a nested class with a superclass generic in a type variable makes the host not simple`() {
        nestedIsSimple(nestedClass(signature = "Lkettle/scan/Base<TT;>;")).shouldBeFalse()
    }

    @Test
    fun `a nested class with a concrete generic superclass keeps the host simple`() {
        nestedIsSimple(nestedClass(signature = "Lkettle/scan/Base<Ljava/lang/String;>;")).shouldBeTrue()
    }

    @Test
    fun `a nested class that reads its own INSTANCE field is checked once`() {
        nestedIsSimple(nestedClass(readsOwnInstance = true)).shouldBeTrue()
    }

    @Test
    fun `a nested singleton lambda makes the host not simple`() {
        nestedIsSimple(nestedClass(clinitReifies = true)).shouldBeFalse()
    }

    @Test
    fun `a host method without a marker call is marker free`() {
        val bytes = hostClass { staticMethod("plainInline") { returnArgument() } }

        AsmClassFacts
            .hostHoldsReifiedMarker(bytes, NES("plainInline"), Descriptor(ID_DESC))
            .shouldNotBeNull()
            .shouldBeFalse()
    }

    @Test
    fun `a host method that calls reifiedOperationMarker holds a marker`() {
        val bytes = hostClass { staticMethod("isA") { callMarkerThenReturnArgument() } }

        AsmClassFacts.hostHoldsReifiedMarker(bytes, NES("isA"), Descriptor(ID_DESC)).shouldNotBeNull().shouldBeTrue()
    }

    @Test
    fun `a marker in the default variant makes the host marker bearing`() {
        val bytes = hostClass {
            staticMethod("withDefault") { returnArgument() }
            staticMethod("withDefault\$default") { callMarkerThenReturnArgument() }
        }

        AsmClassFacts
            .hostHoldsReifiedMarker(bytes, NES("withDefault"), Descriptor(ID_DESC))
            .shouldNotBeNull()
            .shouldBeTrue()
    }

    @Test
    fun `a host that instantiates one of its own nested classes is treated as marker bearing`() {
        val bytes = hostClass { staticMethod("viaObject") { instantiateNestedClassThenReturnArgument() } }

        AsmClassFacts
            .hostHoldsReifiedMarker(bytes, NES("viaObject"), Descriptor(ID_DESC))
            .shouldNotBeNull()
            .shouldBeTrue()
    }

    @Test
    fun `a missing host method is unknown`() {
        val bytes = hostClass { staticMethod("plainInline") { returnArgument() } }

        AsmClassFacts.hostHoldsReifiedMarker(bytes, NES("absent"), Descriptor(ID_DESC)).shouldBeNull()
        AsmClassFacts.hostHoldsReifiedMarker(bytes, NES("plainInline"), Descriptor("()V")).shouldBeNull()
    }

    @Test
    fun `is, as and class-literal markers are simple`() {
        val bytes = hostClass { staticMethod("isA") { markerOfKindThenReturnArgument(3, 1, 4) } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("isA"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `a typeOf marker in the host is simple`() {
        val bytes = hostClass { staticMethod("kindOf") { markerOfKindThenReturnArgument(3, 6) } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("kindOf"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `the typeOf parameters of a host are the names its kind 6 markers carry`() {
        val bytes = hostClass {
            staticMethod("kindOf") {
                namedMarkersThenReturnArgument(3 to "A", 6 to "B", 6 to "C?", 6 to "B", 4 to "D")
            }
        }

        AsmClassFacts.reifiedTypeOfParameters(bytes, NES("kindOf"), Descriptor(ID_DESC)) shouldEqual
            [NES("B"), NES("C")]
    }

    @Test
    fun `the typeOf parameters include those of the default variant`() {
        val bytes = hostClass {
            staticMethod("withDefault") { namedMarkersThenReturnArgument(6 to "A") }
            staticMethod("withDefault\$default") { namedMarkersThenReturnArgument(6 to "A", 6 to "B") }
        }

        AsmClassFacts.reifiedTypeOfParameters(bytes, NES("withDefault"), Descriptor(ID_DESC)) shouldEqual
            [NES("A"), NES("B")]
    }

    @Test
    fun `a host without a typeOf marker has no typeOf parameters`() {
        val bytes = hostClass { staticMethod("isA") { markerOfKindThenReturnArgument(3, 1, 4) } }

        AsmClassFacts.reifiedTypeOfParameters(bytes, NES("isA"), Descriptor(ID_DESC)).shouldBeEmpty()
        AsmClassFacts.reifiedTypeOfParameters(bytes, NES("absent"), Descriptor(ID_DESC)).shouldBeEmpty()
    }

    @Test
    fun `a safe-cast marker is simple`() {
        val bytes = hostClass { staticMethod("safe") { markerOfKindThenReturnArgument(2) } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("safe"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `an as-cast and a safe cast to a nullable parameter are simple`() {
        val bytes = hostClass { staticMethod("nullable") { namedMarkersThenReturnArgument(1 to "T?", 2 to "T?") } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("nullable"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `an is-check against a nullable parameter is simple`() {
        val bytes = hostClass { staticMethod("isNullable") { namedMarkersThenReturnArgument(3 to "T?") } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("isNullable"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `a marker of an unknown kind is not simple`() {
        val bytes = hostClass { staticMethod("unknown") { markerOfKindThenReturnArgument(7) } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("unknown"), Descriptor(ID_DESC)).shouldBeFalse()
    }

    @Test
    fun `a host that instantiates one of its own nested classes is not simple`() {
        val bytes = hostClass { staticMethod("viaObject") { instantiateNestedClassThenReturnArgument() } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("viaObject"), Descriptor(ID_DESC)).shouldBeFalse()
    }

    @Test
    fun `a host whose default variant holds only simple markers is simple`() {
        val bytes = hostClass {
            staticMethod("withDefault") { markerOfKindThenReturnArgument(3) }
            staticMethod("withDefault\$default") { markerOfKindThenReturnArgument(3, 1) }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("withDefault"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `a host whose default variant holds a typeOf marker is simple`() {
        val bytes = hostClass {
            staticMethod("withDefault") { markerOfKindThenReturnArgument(3) }
            staticMethod("withDefault\$default") { markerOfKindThenReturnArgument(6) }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("withDefault"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `a marker call without constant operands is not simple`() {
        val bytes = hostClass { staticMethod("computed") { callMarkerThenReturnArgumentWithComputedKind() } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("computed"), Descriptor(ID_DESC)).shouldBeFalse()
    }

    @Test
    fun `a missing host method is not simple`() {
        val bytes = hostClass { staticMethod("plainInline") { returnArgument() } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("absent"), Descriptor(ID_DESC)).shouldBeFalse()
    }

    @Test
    fun `a string-concat invokedynamic keeps a host simple`() {
        val bytes = hostClass {
            staticMethod(
                "describe",
            ) { markerThenIndy("java/lang/invoke/StringConcatFactory", "makeConcatWithConstants") }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("describe"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `a typeSwitch invokedynamic over classes keeps a host simple`() {
        val labels = [Type.getObjectType("java/lang/String"), Type.getObjectType("java/lang/Integer")]
        val bytes = hostClass {
            staticMethod("kind") { markerThenIndy("java/lang/runtime/SwitchBootstraps", "typeSwitch", labels) }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("kind"), Descriptor(ID_DESC)).shouldBeTrue()
    }

    @Test
    fun `any other invokedynamic makes a host not simple`() {
        val bytes = hostClass {
            staticMethod("supplier") { markerThenIndy("java/lang/invoke/LambdaMetafactory", "metafactory") }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("supplier"), Descriptor(ID_DESC)).shouldBeFalse()
    }

    @Test
    fun `a suspend host that forwards to one suspend call and returns it is simple`() {
        val bytes = hostClass { suspendHost("forward", 1) { visitInsn(Opcodes.ARETURN) } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("forward"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host without a suspend call is simple`() {
        val bytes = hostClass { suspendHost("direct", 0) {} }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("direct"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that drops the result of its suspend call and carries on is simple`() {
        val bytes = hostClass { suspendHost("continues", 1) { visitInsn(Opcodes.POP) } }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("continues"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that casts and stores the result of its only suspend call is simple`() {
        val bytes = hostClass {
            suspendHost("stateful", 1) {
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 2)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("stateful"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host and its default bridge that store the result of a suspend call are simple`() {
        val bytes = hostClass {
            val store: MethodVisitor.() -> Unit = {
                inlineMarker(0)
                suspendCall()
                inlineMarker(1)
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 2)
            }
            suspendMethod("stateful", body = store)
            suspendMethod("stateful\$default", DEFAULT_SUSPEND_DESC, store)
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("stateful"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend member that stores the result of a virtual suspend call on its own instance is simple`() {
        val bytes = hostClass {
            visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, "member", SUSPEND_DESC, null, null).apply {
                visitCode()
                callMarker(4)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 2)
                inlineMarker(0)
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    HOST,
                    "fetch",
                    "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                    false,
                )
                inlineMarker(1)
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 3)
                visitVarInsn(Opcodes.ALOAD, 3)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(3, 4)
                visitEnd()
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("member"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that stores the results of two suspend calls is simple`() {
        val bytes = hostClass {
            suspendHost("twice", 2) {
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 2)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("twice"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that stores the result of a suspend call inside a try block is simple`() {
        val bytes = hostClass {
            suspendMethod("guardedStore") {
                val start = Label()
                val end = Label()
                val handler = Label()
                visitTryCatchBlock(start, end, handler, "java/lang/Throwable")
                visitLabel(start)
                inlineMarker(0)
                suspendCall()
                inlineMarker(1)
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 2)
                visitLabel(end)
                visitLabel(handler)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("guardedStore"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that returns one of two suspend calls is simple`() {
        val bytes = hostClass {
            suspendMethod("either") {
                val other = Label()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitJumpInsn(Opcodes.IFNULL, other)
                tailSuspendCall()
                visitLabel(other)
                tailSuspendCall()
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("either"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host whose returned suspend call sits in a try block is not simple`() {
        val bytes = hostClass {
            suspendMethod("guarded") {
                val start = Label()
                val end = Label()
                val handler = Label()
                visitTryCatchBlock(start, end, handler, "java/lang/Throwable")
                visitLabel(start)
                tailSuspendCall()
                visitLabel(end)
                visitLabel(handler)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("guarded"), Descriptor(SUSPEND_DESC)).shouldBeFalse()
    }

    @Test
    fun `a suspend host that hands a placeholder continuation to its returned suspend call is not simple`() {
        val bytes = hostClass {
            suspendMethod("placeholder") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitInsn(Opcodes.ACONST_NULL)
                inlineMarker(0)
                visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/scan/Other", "next", SUSPEND_DESC, false)
                inlineMarker(1)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("placeholder"), Descriptor(SUSPEND_DESC)).shouldBeFalse()
    }

    @Test
    fun `a suspend host that overwrites its continuation before a returned suspend call is not simple`() {
        val bytes = hostClass {
            suspendMethod("rebound") {
                visitInsn(Opcodes.ACONST_NULL)
                visitVarInsn(Opcodes.ASTORE, 1)
                tailSuspendCall()
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("rebound"), Descriptor(SUSPEND_DESC)).shouldBeFalse()
    }

    @Test
    fun `a suspend host that drops the result of an inlined suspend lambda call and carries on is simple`() {
        val bytes = hostClass {
            suspendMethod("lambda") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitTypeInsn(Opcodes.CHECKCAST, "kotlin/jvm/functions/Function1")
                visitVarInsn(Opcodes.ALOAD, 1)
                inlineMarker(0)
                visitMethodInsn(
                    Opcodes.INVOKEINTERFACE,
                    "kotlin/jvm/functions/Function1",
                    "invoke",
                    "(Ljava/lang/Object;)Ljava/lang/Object;",
                    true,
                )
                inlineMarker(1)
                visitInsn(Opcodes.POP)
                visitInsn(Opcodes.ACONST_NULL)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("lambda"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that hands a placeholder null to a suspend call whose result it stores is simple`() {
        val bytes = hostClass {
            suspendMethod("placeholderStored") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitInsn(Opcodes.ACONST_NULL)
                inlineMarker(0)
                visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/scan/Other", "next", SUSPEND_DESC, false)
                inlineMarker(1)
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 2)
                visitVarInsn(Opcodes.ALOAD, 2)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("placeholderStored"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that hands a local holding null to a suspend call whose result it stores is simple`() {
        val bytes = hostClass {
            suspendMethod("nullLocal") {
                visitInsn(Opcodes.ACONST_NULL)
                visitVarInsn(Opcodes.ASTORE, 2)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 2)
                inlineMarker(0)
                visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/scan/Other", "next", SUSPEND_DESC, false)
                inlineMarker(1)
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 3)
                visitVarInsn(Opcodes.ALOAD, 3)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("nullLocal"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }

    @Test
    fun `a suspend host that hands a local holding another value to a suspend call is not simple`() {
        val bytes = hostClass {
            suspendMethod("otherLocal") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ASTORE, 2)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 2)
                inlineMarker(0)
                visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/scan/Other", "next", SUSPEND_DESC, false)
                inlineMarker(1)
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 3)
                visitVarInsn(Opcodes.ALOAD, 3)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("otherLocal"), Descriptor(SUSPEND_DESC)).shouldBeFalse()
    }

    @Test
    fun `a suspend host that calls an inlined suspend lambda with a placeholder null continuation is simple`() {
        val bytes = hostClass {
            suspendMethod("lambdaPlaceholder") {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitTypeInsn(Opcodes.CHECKCAST, "kotlin/jvm/functions/Function2")
                visitVarInsn(Opcodes.ALOAD, 0)
                inlineMarker(3)
                visitInsn(Opcodes.ACONST_NULL)
                visitMethodInsn(
                    Opcodes.INVOKEINTERFACE,
                    "kotlin/jvm/functions/Function2",
                    "invoke",
                    "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
                    true,
                )
                visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String")
                visitVarInsn(Opcodes.ASTORE, 2)
                visitVarInsn(Opcodes.ALOAD, 2)
                visitInsn(Opcodes.ARETURN)
            }
        }

        AsmClassFacts.reifiedMarkersAreSimple(bytes, NES("lambdaPlaceholder"), Descriptor(SUSPEND_DESC)).shouldBeTrue()
    }
}
