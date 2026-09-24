package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ClassFileFacts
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

        // Assertion 1: VarargOverloadDisambiguation.descriptorsOf, routed through the (originally
        // unmodified) methodForwarders block, already computed the real suspend descriptor for BOTH the
        // facade and host side of the one forwarder this spec carries -- no vararg-style facade/host
        // divergence. Looked up across BOTH spec.forwarders/spec.suspendForwarders: Task 2's own
        // classification change (landed in this same file after this measurement was first taken) now routes
        // an isSuspend def into spec.suspendForwarders instead -- the SAME Forwarder value, only reclassified
        // -- so this assertion stays a valid regression proof of the descriptor fact either way.
        val forwarder = (spec.forwarders + spec.suspendForwarders).single { it.name == "answer" }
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

    // ---- Task 2: RuntimeBackingKind.SUSPEND_FORWARD + suspendForwarders wiring (SC2) ----

    private fun suspendAnswerForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = "answer",
        descriptor = "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        hostInternalName = "kettle/sample/SuspKt",
        hostIsStatic = true,
    )

    @Test
    fun `a suspend forwarder is emitted via the SUSPEND_FORWARD classification, identical body shape to an ordinary forwarder`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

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
    }

    @Test
    fun `a suspend forwarder whose real descriptor does not match the host is SKIPPED with a suspend-specific reason, never crashes, never emitted`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        // Deliberately-broken host: declares NO method matching the expected suspend descriptor at all --
        // the negative control proving a real, located suspend-specific skip, never silent wrong-bytecode
        // emission (this plan's own acceptance bar).
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/SuspKt",
            null,
            "java/lang/Object",
            null,
        )
        cw.visitEnd()
        val brokenHostBytes = cw.toByteArray()

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") brokenHostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")
        val reason = result.value.skippedMembers.single()
        assertTrue(reason.contains("suspend forwarder"), "reason was: $reason")

        val facadeClass = ClassFileFacts.read(result.value.moduleBytes)
        assertTrue(facadeClass.methods.none { it.name == "answer" }, "must never be emitted: ${facadeClass.methods}")
    }

    @Test
    fun `an ordinary (non-suspend) forwarder on the same spec is unaffected by suspendForwarders processing`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val ordinaryForwarder = RuntimeBackingSpec.Forwarder(
            name = "greet",
            descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
            hostInternalName = "kettle/sample/SuspKt",
            hostIsStatic = true,
        )
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/SuspKt",
            null,
            "java/lang/Object",
            null,
        )
        val greet = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            "greet",
            "(Ljava/lang/String;)Ljava/lang/String;",
            null,
            null,
        )
        greet.visitCode()
        greet.visitVarInsn(Opcodes.ALOAD, 0)
        greet.visitInsn(Opcodes.ARETURN)
        greet.visitMaxs(0, 0)
        greet.visitEnd()
        val answer = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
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
        val hostBytes = cw.toByteArray()

        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            forwarders = listOf(ordinaryForwarder),
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/SuspKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        assertEquals("hi", moduleClass.getMethod("greet", String::class.java).invoke(module, "hi"))
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        assertEquals(
            "sentinel",
            moduleClass.getMethod("answer", Int::class.javaPrimitiveType, continuationClass).invoke(module, 1, null),
        )
    }

    @Test
    fun `RuntimeBackingKind SUSPEND_FORWARD round-trips through the sidecar format`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.SUSPEND_FORWARD,
            rootInternalName = "kettle/sample/Susp",
            moduleInternalName = $$"kettle/sample/Susp$",
            simpleName = "Susp",
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertTrue(rendered.contains("kind suspend_forward"), "rendered was: $rendered")
        val parsed = RuntimeBackingSpec.parse(rendered)
        assertEquals(RuntimeBackingKind.SUSPEND_FORWARD, parsed.kind)
    }

    @Test
    fun `spec suspendForwarders round-trips through the sidecar format alongside ordinary forwarders`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "greet",
                    descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                    hostInternalName = "kettle/sample/SuspKt",
                    hostIsStatic = true,
                ),
            ),
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        val parsed = RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec))
        assertEquals(spec.forwarders, parsed.forwarders)
        assertEquals(spec.suspendForwarders, parsed.suspendForwarders)
    }
}
