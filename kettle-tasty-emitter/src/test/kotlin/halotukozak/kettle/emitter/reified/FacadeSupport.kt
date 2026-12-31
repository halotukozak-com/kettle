package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldBeBlank
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Loads a facade whose single instance method [name]`[descriptor]` carries [ops] plus [returnOpcode], with
 * [extraClasses] defined next to it. With a [parent] the facade is also run through `CheckClassAdapter`, and the
 * frame computation resolves common super classes in that loader; without one the classes load from
 * [defaultParent]. A [receiver] adds a public field `receiver` of that type for the ops to read.
 */
internal fun loadVariantFacade(
    name: String,
    descriptor: String,
    ops: List<(MethodVisitor) -> Unit>,
    returnOpcode: Opcode,
    extraClasses: Map<JvmInternalName, ByteArray>,
    parent: ClassLoader?,
    defaultParent: ClassLoader,
    receiver: JvmInternalName? = null,
): Any {
    val cw = ClassWriter(
        ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS,
        commonSuperClass = parent?.let(::commonSuperClassIn),
    )
    with(cw) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            JvmInternalName("kettle/sample/Facade"),
            superName = JvmInternalName("java/lang/Object"),
        )
        if (receiver != null) visitField(AccessFlag.PUBLIC, NES("receiver"), Descriptor("L$receiver;"))
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(AccessFlag.PUBLIC, NES(name), Descriptor(descriptor)).shouldNotBeNull()) {
            visitCode()
            ops.forEach { it(this) }
            visitInsn(returnOpcode)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
    }
    val facadeBytes = cw.toByteArray()
    if (parent != null) {
        val checkerOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(facadeBytes),
            parent,
            false,
            PrintWriter(checkerOutput),
        )
        checkerOutput.toString().shouldBeBlank()
    }
    val loader = InMemoryClassLoader(
        "kettle/sample/Facade" to facadeBytes,
        *extraClasses.map { (className, bytes) -> className.toString() to bytes }.toTypedArray(),
        parent = parent ?: defaultParent,
    )
    return Class.forName("kettle.sample.Facade", true, loader).getDeclaredConstructor().newInstance()
}

/** The frame computation's common super class, answered from [loader] and `Object` when a class is not there. */
private fun commonSuperClassIn(loader: ClassLoader): (JvmInternalName, JvmInternalName) -> JvmInternalName =
    { first, second ->
        try {
            var one = Class.forName(first.toString().replace('/', '.'), false, loader)
            val two = Class.forName(second.toString().replace('/', '.'), false, loader)
            when {
                one.isAssignableFrom(two) -> first

                two.isAssignableFrom(one) -> second

                one.isInterface || two.isInterface -> JvmInternalName("java/lang/Object")

                else -> {
                    while (!one.isAssignableFrom(two)) one = one.superclass
                    JvmInternalName(one.name.replace('.', '/'))
                }
            }
        } catch (_: ClassNotFoundException) {
            JvmInternalName("java/lang/Object")
        }
    }
