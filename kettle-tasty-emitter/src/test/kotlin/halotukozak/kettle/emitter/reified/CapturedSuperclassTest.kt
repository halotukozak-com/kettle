package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

class CapturedSuperclassTest {
    private val superclass = JvmInternalName("kettle/sample/Reference")

    private fun anonymous(
        signature: String? = "Lkettle/sample/Reference<TT;>;",
        interfaces: List<JvmInternalName> = [],
        constructor: String = "()V",
        extraMethod: Boolean = false,
        field: Boolean = false,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            JvmInternalName("kettle/sample/Kt\$f\$\$inlined\$ref\$1"),
            signature,
            superclass,
            interfaces,
        )
        if (field) visitField(AccessFlag.PRIVATE, NES("state"), Descriptor("I"), null, null)
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor(constructor)).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, superclass, NES("<init>"), Descriptor("()V"), false)
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        if (extraMethod) {
            with(visitMethod(AccessFlag.PUBLIC, NES("extra"), Descriptor("()V")).shouldNotBeNull()) {
                visitCode()
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `an object expression of a generic superclass in a type variable is recognized`() {
        CapturedSuperclass.of(anonymous()) shouldEqual CapturedSuperclass.Captured(superclass, NES("T"))
    }

    @Test
    fun `a superclass with a concrete type argument is not captured`() {
        CapturedSuperclass.of(anonymous(signature = "Lkettle/sample/Reference<Ljava/lang/String;>;")).shouldBeNull()
    }

    @Test
    fun `a class without a generic signature is not captured`() {
        CapturedSuperclass.of(anonymous(signature = null)).shouldBeNull()
    }

    @Test
    fun `a class that implements an interface is not captured`() {
        CapturedSuperclass.of(anonymous(interfaces = [JvmInternalName("java/lang/Runnable")])).shouldBeNull()
    }

    @Test
    fun `a class with a field, another method or constructor arguments is not captured`() {
        CapturedSuperclass.of(anonymous(field = true)).shouldBeNull()
        CapturedSuperclass.of(anonymous(extraMethod = true)).shouldBeNull()
        CapturedSuperclass.of(anonymous(constructor = "(I)V")).shouldBeNull()
    }
}
