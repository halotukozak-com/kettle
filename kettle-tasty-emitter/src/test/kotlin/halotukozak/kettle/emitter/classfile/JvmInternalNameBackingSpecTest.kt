package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class JvmInternalNameBackingSpecTest {
    private val point = JvmInternalName("kettle/sample/Point")
    private val pointModule = JvmInternalName("kettle/sample/Point$")

    @Test
    fun `a spec is built from internal names and renders them verbatim`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = point,
            moduleInternalName = pointModule,
            simpleName = NES("Point"),
            facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [], defaultForwarders = []),
            parentInternalName = JvmInternalName("kettle/sample/Base"),
            interfaceInternalNames = [JvmInternalName("java/io/Serializable")],
        )

        val text = RuntimeBackingSpec.render(spec)

        text shouldContain "root kettle/sample/Point\n"
        text shouldContain "parent kettle/sample/Base\n"
        text shouldContain "interface java/io/Serializable\n"
        RuntimeBackingSpec.parse(text).rootInternalName shouldEqual point
    }

    @Test
    fun `a forwarder keeps its nullable companion owner as an internal name`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("scale"),
            descriptor = Descriptor("(D)D"),
            hostInternalName = point,
            hostIsStatic = true,
            companionOuterInternalName = JvmInternalName("kettle/sample/Money"),
            companionFieldName = NES("Companion"),
        )

        forwarder.companionOuterInternalName shouldEqual JvmInternalName("kettle/sample/Money")
        forwarder.hostInternalName shouldEqual point
    }

    @Test
    fun `a sidecar naming a dotted root fails with the offending value`() {
        val text = "kettle-backing 1\nkind facade\nroot kettle.sample.Point\nmodule \nsimple Point\n"

        shouldThrow<IllegalArgumentException> { RuntimeBackingSpec.parse(text) }
            .message
            .shouldNotBeNull() shouldContain "kettle.sample.Point"
    }

    @Test
    fun `a sidecar naming a descriptor as an interface fails with the offending value`() {
        val text = "kettle-backing 1\nkind facade\nroot kettle/sample/Point\nmodule \nsimple Point\n" +
            "interface Lkettle/sample/Named;\n"

        shouldThrow<IllegalArgumentException> { RuntimeBackingSpec.parse(text) }
            .message
            .shouldNotBeNull() shouldContain "Lkettle/sample/Named;"
    }

    @Test
    fun `internal name overloads of the ASM wrapper emit the same bytes as their string twins`() {
        fun emit(typed: Boolean): ByteArray =
            with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
                val name = JvmInternalName("kettle/sample/Twin")
                val superName = JvmInternalName("java/lang/Object")
                val iface = JvmInternalName("java/io/Serializable")
                if (typed) {
                    visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC or AccessFlag.SUPER, name, null, superName, [iface])
                } else {
                    visit(
                        ClassFileVersion.V1_8,
                        AccessFlag.PUBLIC or AccessFlag.SUPER,
                        JvmInternalName("kettle/sample/Twin"),
                        null,
                        JvmInternalName("java/lang/Object"),
                        [JvmInternalName("java/io/Serializable")],
                    )
                }
                with(
                    visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, NES("run"), Descriptor("()V"))
                        .shouldNotBeNull(),
                ) {
                    visitCode()
                    if (typed) {
                        visitTypeInsn(Opcode.NEW, superName)
                        visitInsn(Opcode.DUP)
                        visitMethodInsn(Opcode.INVOKESPECIAL, superName, NES("<init>"), Descriptor("()V"), false)
                        visitFieldInsn(Opcode.GETSTATIC, name, NES("INSTANCE"), Descriptor("Lkettle/sample/Twin;"))
                        visitInsn(Opcode.POP)
                        visitInsn(Opcode.POP)
                    } else {
                        visitTypeInsn(Opcode.NEW, JvmInternalName("java/lang/Object"))
                        visitInsn(Opcode.DUP)
                        visitMethodInsn(
                            Opcode.INVOKESPECIAL,
                            JvmInternalName("java/lang/Object"),
                            NES("<init>"),
                            Descriptor("()V"),
                            false,
                        )
                        visitFieldInsn(
                            Opcode.GETSTATIC,
                            JvmInternalName("kettle/sample/Twin"),
                            NES("INSTANCE"),
                            Descriptor("Lkettle/sample/Twin;"),
                        )
                        visitInsn(Opcode.POP)
                        visitInsn(Opcode.POP)
                    }
                    visitInsn(Opcode.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
                visitField(AccessFlag.PUBLIC or AccessFlag.STATIC, NES("INSTANCE"), Descriptor("Lkettle/sample/Twin;"))
                visitEnd()
                toByteArray()
            }

        emit(typed = true).toList() shouldEqual emit(typed = false).toList()
    }

    @Test
    fun `Type getObjectType accepts an internal name`() {
        Type.getObjectType(point).descriptor shouldEqual Descriptor("Lkettle/sample/Point;")
    }
}
