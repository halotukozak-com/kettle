package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.SuspendClause
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * A class/interface's own suspend member, abstract or concrete, gets a verify-only
 * [RuntimeBackingSpec.SuspendForward] spec against its own real root class -- never a facade, never a
 * write. See [RuntimeBackingSpec.SuspendForward.suspendForwarders] and [SuspendRuntimeBacking].
 */
class ClassMemberSuspendRuntimeBackingTest {
    private val pkg = NES("kettle.sample")

    private fun writeClass(
        tmp: Path,
        internalName: String,
        bytes: ByteArray
    ): Path {
        val file = tmp.resolve("$internalName.class")
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
        return file
    }

    private fun writeSidecar(tmp: Path, spec: RuntimeBackingSpec): Path {
        val file = tmp.resolve(
            "${spec.rootInternalName}.${RuntimeBackingSpec.sidecarKindTag(
                spec,
            )}.${RuntimeBackingSpec.SIDECAR_EXTENSION}",
        )
        Files.createDirectories(file.parent)
        Files.write(file, RuntimeBackingSpec.render(spec).toByteArray())
        return file
    }

    /** `kettle/sample/Counter`, an instance method `answer(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`. */
    private fun counterBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            "kettle/sample/Counter",
            null,
            "java/lang/Object",
            null,
        )
        with(
            visitMethod(
                Opcodes.ACC_PUBLIC,
                "answer",
                "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                null,
                null,
            ),
        ) {
            visitCode()
            visitLdcInsn("x")
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    private fun answerDef(): Scala3DefDef = Scala3DefDef(
        name = NES("answer"),
        returnType = Scala3TypeRef.INT,
        suspendClause = SuspendClause(
            Scala3Param(NES("\$completion"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
        ),
        jvmOwnerIsStatic = false,
    )

    @Test
    fun `allFor gives a plain class with a concrete suspend member one SUSPEND_FORWARD spec on its own root`() {
        val plainDef =
            Scala3DefDef(name = NES("size"), returnType = Scala3TypeRef.INT, jvmOwnerIsStatic = false)
        val classDef =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [answerDef(), plainDef],
            )
        val unit = Scala3SourceUnit(pkg, NES("Counter"), classDef)

        val specs = RuntimeBackingSpec.allFor(unit)
        val spec = assertInstanceOf(RuntimeBackingSpec.SuspendForward::class.java, specs.single())
        assertEquals("kettle/sample/Counter", spec.rootInternalName.toString())
        assertNull(spec.moduleInternalName?.toString())

        val forwarder = spec.suspendForwarders.single()
        assertEquals("answer", forwarder.name.toString())
        assertEquals("answer", forwarder.hostName.toString())
        assertEquals("(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", forwarder.descriptor.toString())
        assertEquals(forwarder.descriptor, forwarder.hostDescriptor)
        assertEquals("kettle/sample/Counter", forwarder.hostInternalName.toString())
        assertEquals(false, forwarder.hostIsStatic)
        assertEquals(RuntimeBackingSpec.HostNameResolution.EXACT, forwarder.hostNameResolution)
    }

    @Test
    fun `a trait's abstract and default suspend members are BOTH included`() {
        val countDef = Scala3DefDef(
            name = NES("count"),
            returnType = Scala3TypeRef.INT,
            suspendClause = SuspendClause(
                Scala3Param(NES("\$completion"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
            ),
            isAbstract = true,
            jvmOwnerIsStatic = false,
        )
        val greetDef = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(Scala3Param(NES("name"), Scala3TypeRef.STRING)),
            suspendClause = SuspendClause(
                Scala3Param(NES("\$completion"), Scala3TypeRef.continuation(Scala3TypeRef.STRING)),
            ),
            jvmOwnerIsStatic = false,
        )
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("UserDao"),
            kind = Scala3Trait,
            methods = listOf(countDef, greetDef),
        )
        val unit = Scala3SourceUnit(pkg, NES("UserDao"), classDef)

        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.SuspendForward>().single()
        assertEquals(listOf("count", "greet"), spec.suspendForwarders.map { it.name.toString() })
        assertEquals(
            "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            spec.suspendForwarders
                .single { it.name == NES("count") }
                .descriptor
                .toString(),
        )
        assertEquals(
            "(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            spec.suspendForwarders
                .single { it.name == NES("greet") }
                .descriptor
                .toString(),
        )
    }

    @Test
    fun `a class with no suspend member gets no SUSPEND_FORWARD spec`() {
        val plainDef =
            Scala3DefDef(name = NES("size"), returnType = Scala3TypeRef.INT, jvmOwnerIsStatic = false)
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Widget"),
            classParent = Scala3TypeRef.OBJECT,
            methods = listOf(plainDef),
        )
        val unit = Scala3SourceUnit(pkg, NES("Widget"), classDef)

        assertTrue(RuntimeBackingSpec.allFor(unit).none { it is RuntimeBackingSpec.SuspendForward })
    }

    @Test
    fun `the pass verifies a matching real root class, reports it verified, and leaves the bytes untouched`(
        @TempDir tmp: Path,
    ) {
        val classDef =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = listOf(answerDef()),
            )
        val unit = Scala3SourceUnit(pkg, NES("Counter"), classDef)
        val spec = RuntimeBackingSpec.allFor(unit).single()

        val classBytes = counterBytes()
        val classFile = writeClass(tmp, "kettle/sample/Counter", classBytes)
        val sidecar = writeSidecar(tmp, spec)

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertTrue(report.backed.isEmpty(), "unexpected backed: ${report.backed}")
        assertEquals(
            listOf("kettle/sample/Counter.answer(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            report.verified,
        )
        assertTrue(Files.readAllBytes(classFile).contentEquals(classBytes))
        assertTrue(Files.notExists(sidecar))
    }

    @Test
    fun `a descriptor mismatch is a located skip, never a crash, never a write`(
        @TempDir tmp: Path
    ) {
        val classDef =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = listOf(answerDef()),
            )
        val unit = Scala3SourceUnit(pkg, NES("Counter"), classDef)
        val spec = RuntimeBackingSpec.allFor(unit).single()

        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                "kettle/sample/Counter",
                null,
                "java/lang/Object",
                null,
            )
            with(visitMethod(Opcodes.ACC_PUBLIC, "answer", "()Ljava/lang/Object;", null, null)) {
                visitCode()
                visitLdcInsn("x")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        val classBytes = cw.toByteArray()

        val classFile = writeClass(tmp, "kettle/sample/Counter", classBytes)
        writeSidecar(tmp, spec)

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(1, report.skipped.size, "skips were: ${report.skipped}")
        val reason = report.skipped.single()
        assertTrue(reason.contains("suspend forwarder"), "reason was: $reason")
        assertTrue(
            reason.contains("kettle/sample/Counter.answer(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            "reason was: $reason",
        )
        assertTrue(report.verified.isEmpty())
        assertTrue(Files.readAllBytes(classFile).contentEquals(classBytes))
    }

    @Test
    fun `a static host method where an instance member is expected is a located skip`(
        @TempDir tmp: Path
    ) {
        val classDef =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = listOf(answerDef()),
            )
        val unit = Scala3SourceUnit(pkg, NES("Counter"), classDef)
        val spec = RuntimeBackingSpec.allFor(unit).single()

        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                "kettle/sample/Counter",
                null,
                "java/lang/Object",
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                    "answer",
                    "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn("x")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        val classBytes = cw.toByteArray()

        writeClass(tmp, "kettle/sample/Counter", classBytes)
        writeSidecar(tmp, spec)

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(1, report.skipped.size, "skips were: ${report.skipped}")
        assertTrue(report.skipped.single().contains("an instance method"), "reason was: ${report.skipped.single()}")
    }

    @Test
    fun `an abstract interface member is verified from its declaration alone`(
        @TempDir tmp: Path
    ) {
        val countDef = Scala3DefDef(
            name = NES("count"),
            returnType = Scala3TypeRef.INT,
            suspendClause = SuspendClause(
                Scala3Param(NES("\$completion"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
            ),
            isAbstract = true,
            jvmOwnerIsStatic = false,
        )
        val classDef =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("UserDao"),
                kind = Scala3Trait,
                methods = listOf(countDef),
            )
        val unit = Scala3SourceUnit(pkg, NES("UserDao"), classDef)
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.SuspendForward>().single()

        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT,
                "kettle/sample/UserDao",
                null,
                "java/lang/Object",
                null,
            )
            visitMethod(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
                "count",
                "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                null,
                null,
            ).visitEnd()
            visitEnd()
        }
        val classBytes = cw.toByteArray()

        writeClass(tmp, "kettle/sample/UserDao", classBytes)
        writeSidecar(tmp, spec.copy(rootInternalName = NES("kettle/sample/UserDao")))

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertEquals(
            listOf("kettle/sample/UserDao.count(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            report.verified,
        )
    }

    @Test
    fun `a SUSPEND_FORWARD spec with suspendForwarders round-trips through the sidecar`() {
        val classDef =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = listOf(answerDef()),
            )
        val unit = Scala3SourceUnit(pkg, NES("Counter"), classDef)
        val spec = RuntimeBackingSpec.allFor(unit).single()

        val parsed = RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec))
        assertEquals(spec, parsed)
    }
}
