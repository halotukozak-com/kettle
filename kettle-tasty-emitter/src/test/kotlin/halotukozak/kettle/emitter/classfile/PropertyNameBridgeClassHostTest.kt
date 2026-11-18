package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode

/**
 * The property-name bridge on an abstract CLASS host (not an interface): `kindLike()` forwards to the real
 * `getKindLike()`, and the formerly abstract `getKindLike()` forwards back to `kindLike()`. Both calls must be
 * `INVOKEVIRTUAL` -- an `INVOKEINTERFACE` against a class method fails linkage with an
 * `IncompatibleClassChangeError` -- proven here by really loading the patched class and calling through a
 * subclass that overrides only one side, the way a Scala subclass (`kindLike`) or a Kotlin one
 * (`getKindLike`) would.
 */
class PropertyNameBridgeClassHostTest {
    private val host = JvmInternalName("kettle/sample/AbstractBody")
    private val stringDescriptor = "()Ljava/lang/String;"

    private fun abstractHostBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER or Opcodes.ACC_ABSTRACT,
                host.toString(),
                null,
                "java/lang/Object",
                null,
            )
            visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null).apply {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitMethod(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
                "getKindLike",
                stringDescriptor,
                null,
                null,
            ).visitEnd()
            visitEnd()
            toByteArray()
        }

    private fun subclassOverriding(
        name: String,
        method: String,
        value: String,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, name, null, host.toString(), null)
        visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null).apply {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, host.toString(), "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitMethod(Opcodes.ACC_PUBLIC, method, stringDescriptor, null, null).apply {
            visitCode()
            visitLdcInsn(value)
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    private fun patchedHost(): ByteArray {
        val classDef = Scala3ClassDef(
            packageName = NES("kettle.sample"),
            simpleName = NES("AbstractBody"),
            classParent = Scala3TypeRef.OBJECT,
            isAbstract = true,
            values = [
                Scala3ValDef(
                    NES("kindLike"),
                    Scala3TypeRef.STRING,
                    isAbstract = true,
                    jvmGetterName = NES("getKindLike"),
                ),
            ],
        )
        val spec = RuntimeBackingSpec
            .of(
                Scala3ClassUnit(
                    NES("kettle.sample"),
                    NES("AbstractBody"),
                    classDef,
                ),
            ).shouldBeInstanceOf<RuntimeBackingSpec.DirectBoxBridgeRoot>()
        val result = DirectBoxBridgeRuntimeBacking.apply(spec, abstractHostBytes())
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        return result.value.rootBytes
    }

    private class BytesLoader(private val classes: Map<String, ByteArray>) :
        ClassLoader(BytesLoader::class.java.classLoader) {
        override fun findClass(name: String): Class<*> {
            val bytes = classes[name.replace('.', '/')] ?: throw ClassNotFoundException(name)
            return defineClass(name, bytes, 0, bytes.size)
        }
    }

    private fun call(instance: Any, method: String): Any? = instance.javaClass.getMethod(method).invoke(instance)

    @Test
    fun `both bridge directions call the class host with INVOKEVIRTUAL and the getter is no longer abstract`() {
        val node = ClassNode().also { ClassReader(patchedHost()).accept(it, 0) }
        val calls = node.methods
            .filter { it.desc == stringDescriptor }
            .associate { m ->
                m.name to
                    m.instructions.filterIsInstance<MethodInsnNode>().map {
                        "${it.opcode} ${it.owner}.${it.name} itf=${it.itf}"
                    }
            }
        calls shouldEqual
            mapOf(
                "kindLike" to ["${Opcodes.INVOKEVIRTUAL} $host.getKindLike itf=false"],
                "getKindLike" to ["${Opcodes.INVOKEVIRTUAL} $host.kindLike itf=false"],
            )
        node.methods.single { it.name == "getKindLike" }.access and Opcodes.ACC_ABSTRACT shouldEqual 0
    }

    @Test
    fun `a subclass overriding only kindLike or only getKindLike answers through both names`() {
        val loader = BytesLoader(
            mapOf(
                host.toString() to patchedHost(),
                "kettle/sample/ScalaStyle" to subclassOverriding("kettle/sample/ScalaStyle", "kindLike", "scala"),
                "kettle/sample/KotlinStyle" to subclassOverriding("kettle/sample/KotlinStyle", "getKindLike", "kotlin"),
            ),
        )
        val scalaStyle = loader.loadClass("kettle.sample.ScalaStyle").getConstructor().newInstance()
        val kotlinStyle = loader.loadClass("kettle.sample.KotlinStyle").getConstructor().newInstance()

        listOf(call(scalaStyle, "kindLike"), call(scalaStyle, "getKindLike")) shouldEqual listOf("scala", "scala")
        listOf(call(kotlinStyle, "kindLike"), call(kotlinStyle, "getKindLike")) shouldEqual listOf("kotlin", "kotlin")
    }
}
