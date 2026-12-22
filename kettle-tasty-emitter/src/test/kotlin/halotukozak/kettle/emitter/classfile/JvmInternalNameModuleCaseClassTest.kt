package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Path
import java.security.MessageDigest

class JvmInternalNameModuleCaseClassTest {
    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun stubHost(internalName: String, instance: Boolean): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
            if (instance) {
                visitField(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                    "INSTANCE",
                    "L$internalName;",
                    null,
                    null,
                )
            }
            val access = if (instance) Opcodes.ACC_PUBLIC else Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC
            with(visitMethod(access, "greet", "(Ljava/lang/String;)Ljava/lang/String;", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, if (instance) 1 else 0)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    private fun greet(host: String, isStatic: Boolean) = RuntimeBackingSpec.Forwarder(
        name = NES("greet"),
        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
        hostInternalName = JvmInternalName(host),
        hostIsStatic = isStatic,
    )

    private fun stubPoint(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            "kettle/sample/Point",
            null,
            "java/lang/Object",
            null,
        )
        visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "x", "I", null, null)
        with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitVarInsn(Opcodes.ALOAD, 0)
            visitVarInsn(Opcodes.ILOAD, 1)
            visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Point", "x", "I")
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(Opcodes.ACC_PUBLIC, "getX", "()I", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/Point", "x", "I")
            visitInsn(Opcodes.IRETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `a module facade reads hosts by internal name and emits the recorded bytes`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [greet("kettle/sample/TopsKt", true), greet("kettle/sample/Solo", false)],
                defaultForwarders = [],
            ),
        )
        val hosts = mapOf(
            "kettle/sample/TopsKt" to stubHost("kettle/sample/TopsKt", instance = false),
            "kettle/sample/Solo" to stubHost("kettle/sample/Solo", instance = true),
        )

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host: JvmInternalName -> hosts[host.toString()] }

        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        val extraClassNames: Set<JvmInternalName> = result.value.extraClasses.keys
        extraClassNames shouldEqual emptySet()
        result.value.skippedMembers shouldEqual emptyList()
        sha256(result.value.moduleBytes) shouldEqual "1b86a6da997142adf51ba38cd1352df215eec6454695506c814d08e82cbce7de"
    }

    @Test
    fun `a case class reads hosts by internal name and emits the recorded bytes`() {
        val spec = RuntimeBackingSpec.CaseClass(
            rootInternalName = JvmInternalName("kettle/sample/Point"),
            moduleInternalName = JvmInternalName("kettle/sample/Point$"),
            simpleName = NES("Point"),
            accessors = [RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I"))],
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [greet("kettle/sample/TopsKt", true)],
                defaultForwarders = [],
            ),
        )
        val topsBytes = stubHost("kettle/sample/TopsKt", instance = false)

        val result = CaseClassRuntimeBacking.apply(spec, stubPoint()) { host: JvmInternalName ->
            topsBytes.takeIf { host.toString() == "kettle/sample/TopsKt" }
        }

        result.shouldBeInstanceOf<BackingResult.Backed<CaseClassRuntimeBacking.Applied>>()
        result.value.skippedForwarders shouldEqual emptyList()
        sha256(result.value.moduleBytes) shouldEqual "379a3b526b75d886297fe29a12ca4a7c1ceaf688d9c9207f044050f819acb449"
        sha256(result.value.rootBytes) shouldEqual "19e5e2bdb374f07bab320cc1e7f34f70b9a6ed2882b9fd902b81c07562b7d662"
    }

    private fun stubSuspendHost(internalName: String): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "L$internalName;",
                null,
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC,
                    "pick",
                    "(ZLkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitInsn(Opcodes.ACONST_NULL)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    @Test
    fun `a case class companion backs its suspend members`() {
        val pick = RuntimeBackingSpec.Forwarder(
            name = NES("pick"),
            descriptor = Descriptor("(ZLkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            hostInternalName = JvmInternalName("kettle/sample/Solo"),
            hostIsStatic = false,
        )
        val spec = RuntimeBackingSpec.CaseClass(
            rootInternalName = JvmInternalName("kettle/sample/Point"),
            moduleInternalName = JvmInternalName("kettle/sample/Point$"),
            simpleName = NES("Point"),
            accessors = [RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I"))],
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                suspendForwarders = [pick],
            ),
        )
        val solo = stubSuspendHost("kettle/sample/Solo")

        val result = CaseClassRuntimeBacking.apply(spec, stubPoint()) { host: JvmInternalName ->
            solo.takeIf { host.toString() == "kettle/sample/Solo" }
        }

        result.shouldBeInstanceOf<BackingResult.Backed<CaseClassRuntimeBacking.Applied>>()
        result.value.skippedForwarders shouldEqual emptyList()
        ClassFileFacts.read(result.value.moduleBytes).methods.any {
            it.name.toString() == "pick" &&
                it.descriptor == Descriptor("(ZLkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        } shouldEqual true
    }

    @Test
    fun `the pass driver reads external classes by internal name`(
        @TempDir tmp: Path
    ) {
        val report = RuntimeBackingPass.run(tmp) { name: JvmInternalName -> name.toString().let { null } }

        report.backed shouldEqual emptyList()
    }
}
