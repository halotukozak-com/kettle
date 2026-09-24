package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * MEASUREMENT (51-03 Task 1): does the pre-existing, ordinary `Forwarder`/[ModuleFacadeRuntimeBacking]
 * mechanism -- unmodified, with `def.isSuspend` NOT yet excluded from `RuntimeBackingSpec`'s own
 * `methodForwarders` block -- already emit a CORRECT suspend forwarder body, now that
 * `VarargOverloadDisambiguation.descriptorsOf` (51-01) is suspend-aware? Answered by routing a real,
 * hand-built suspend [Scala3DefDef] through the REAL, currently-unmodified `RuntimeBackingSpec.allFor` ->
 * `ModuleFacadeRuntimeBacking.apply` pipeline -- no shortcuts, no directly-constructed `Forwarder`.
 *
 * MEASURED CONCLUSION: YES, unmodified. `VarargOverloadDisambiguation.descriptorsOf` already computes the
 * exact real suspend descriptor (`(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`) for a suspend
 * `def` routed through the existing `methodForwarders` block (assertion 1, below), and
 * `ModuleFacadeRuntimeBacking.apply`'s existing verify-then-emit loop accepts it and emits a correct
 * `ILOAD 1; ALOAD 2; INVOKESTATIC; ARETURN` body with ZERO new code (assertion 2) -- a real, reflective
 * invocation through a freshly loaded facade class returns the host's own sentinel value, and
 * `CheckClassAdapter.verify` reports no bytecode error (assertion 3). This means suspend forwarding needs NO
 * new emission logic: Task 2's own job is a thin, distinctly-NAMED classification (`RuntimeBackingKind
 * .SUSPEND_FORWARD` + `RuntimeBackingSpec.suspendForwarders`) plus a suspend-specific, separately-prefixed
 * verify step (mirroring [dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.verify]'s shape), not
 * a new body-emission mechanism.
 */
class SuspendRuntimeBackingTest {
    // Parented on THIS test's own classloader (not the platform loader) so `kotlin.coroutines.Continuation`
    // -- a real kotlin-stdlib class this test's own descriptor references -- resolves.
    private fun classpathLoader(tmp: Path): URLClassLoader =
        URLClassLoader(arrayOf(tmp.toUri().toURL()), javaClass.classLoader)

    private fun write(tmp: Path, internalName: String, bytes: ByteArray) {
        val file = tmp.resolve("$internalName.class")
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }

    /**
     * `kettle/sample/SuspKt`: a real, hand-built (ASM `ClassWriter`, no kotlinc involved) STATIC method
     * `public static Object answer(int, Continuation)` that ignores its `Continuation` argument entirely and
     * returns a fixed sentinel `String` -- the exact real ABI shape `49-VERDICT.md` measured for a
     * synchronous-fast-path suspend function (`(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`).
     */
    private fun stubSuspKtBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/SuspKt",
            null,
            "java/lang/Object",
            null,
        )
        val answer = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "answer",
            "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            null,
            null,
        )
        answer.visitCode()
        answer.visitLdcInsn("sentinel")
        answer.visitInsn(Opcodes.ARETURN)
        answer.visitMaxs(0, 0)
        answer.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    @Test
    fun `measurement -- the ordinary Forwarder mechanism, unmodified, already emits a correct suspend forwarder body`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val def = Scala3DefDef(
            name = "answer",
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.INT)),
            isSuspend = true,
            jvmOwnerInternalName = "kettle/sample/SuspKt",
            jvmOwnerIsStatic = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = "kettle.sample",
            simpleName = $$"Susp$package",
            isSynthetic = true,
            methods = listOf(def),
            jvmFacadeInternalName = "kettle/sample/SuspKt",
        )
        val unit = Scala3SourceUnit(
            packageName = "kettle.sample",
            rootName = $$"Susp$package",
            objectDef = objectDef,
        )

        val specs = RuntimeBackingSpec.allFor(unit)
        val spec = specs.single()

        // Assertion 1: VarargOverloadDisambiguation.descriptorsOf, routed through the EXISTING (unmodified)
        // methodForwarders block, already computed the real suspend descriptor for BOTH the facade and host
        // side of the one forwarder this spec carries -- no vararg-style facade/host divergence.
        val forwarder = spec.forwarders.single { it.name == "answer" }
        assertEquals("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;", forwarder.descriptor)
        assertEquals(forwarder.descriptor, forwarder.hostDescriptor)

        // Assertion 2: ModuleFacadeRuntimeBacking.apply's existing verify-then-emit loop, unmodified, accepts
        // this forwarder against a real (hand-built) host class and emits it with ZERO skips.
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        // Assertion 3: the emitted facade bytecode is real, loadable, and genuinely calls through to the
        // host's own sentinel value -- proven by actual invocation, never byte inspection alone -- and passes
        // ASM's own bytecode verifier with no output.
        write(tmp, "kettle/sample/SuspKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        val returned = moduleClass
            .getMethod("answer", Int::class.javaPrimitiveType, continuationClass)
            .invoke(module, 1, null)
        assertEquals("sentinel", returned)

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(ClassReader(result.value.moduleBytes), false, PrintWriter(verifyOutput))
        assertTrue(verifyOutput.toString().isBlank(), "CheckClassAdapter output was: $verifyOutput")
    }
}
