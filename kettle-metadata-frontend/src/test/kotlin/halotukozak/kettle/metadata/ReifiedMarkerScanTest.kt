package halotukozak.kettle.metadata

import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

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

private fun MethodVisitor.instantiateNestedClassThenReturnArgument() {
    visitCode()
    visitTypeInsn(Opcodes.NEW, "$HOST\$1")
    visitInsn(Opcodes.POP)
    visitVarInsn(Opcodes.ALOAD, 0)
    visitInsn(Opcodes.ARETURN)
    visitMaxs(1, 1)
    visitEnd()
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

class ReifiedMarkerScanTest {
    @Test
    fun `a host method without a marker call is marker free`() {
        val bytes = hostClass { staticMethod("plainInline") { returnArgument() } }

        AsmClassFacts.hostHoldsReifiedMarker(bytes, "plainInline", ID_DESC).shouldNotBeNull().shouldBeFalse()
    }

    @Test
    fun `a host method that calls reifiedOperationMarker holds a marker`() {
        val bytes = hostClass { staticMethod("isA") { callMarkerThenReturnArgument() } }

        AsmClassFacts.hostHoldsReifiedMarker(bytes, "isA", ID_DESC).shouldNotBeNull().shouldBeTrue()
    }

    @Test
    fun `a marker in the default variant makes the host marker bearing`() {
        val bytes = hostClass {
            staticMethod("withDefault") { returnArgument() }
            staticMethod("withDefault\$default") { callMarkerThenReturnArgument() }
        }

        AsmClassFacts.hostHoldsReifiedMarker(bytes, "withDefault", ID_DESC).shouldNotBeNull().shouldBeTrue()
    }

    @Test
    fun `a host that instantiates one of its own nested classes is treated as marker bearing`() {
        val bytes = hostClass { staticMethod("viaObject") { instantiateNestedClassThenReturnArgument() } }

        AsmClassFacts.hostHoldsReifiedMarker(bytes, "viaObject", ID_DESC).shouldNotBeNull().shouldBeTrue()
    }

    @Test
    fun `a missing host method is unknown`() {
        val bytes = hostClass { staticMethod("plainInline") { returnArgument() } }

        AsmClassFacts.hostHoldsReifiedMarker(bytes, "absent", ID_DESC).shouldBeNull()
        AsmClassFacts.hostHoldsReifiedMarker(bytes, "plainInline", "()V").shouldBeNull()
    }
}
