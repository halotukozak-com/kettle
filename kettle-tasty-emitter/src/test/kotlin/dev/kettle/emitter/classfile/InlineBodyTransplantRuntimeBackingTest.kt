package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Ok
import dev.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Skip
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.lang.reflect.Modifier
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves [InlineBodyTransplantRuntimeBacking] on hand-built ASM stubs reproducing the real, measured
 * `kotlin.Result.Companion.success`/`.failure` shape (`javap` on real `kotlin-stdlib-2.4.0.jar`): a
 * `public inline fun` compiles to a `private` instance method whose body never touches `this` (slot 0),
 * just loads its own parameter(s) and calls a PUBLIC static helper. Invoking the captured, replayed
 * instructions on a REAL JVM (never byte inspection alone) is what actually catches a wrong return type --
 * the real bug this mechanism's own earlier iteration had (`VerifyError: Bad return type`, fixed by
 * stripping the transplanted body's own trailing return and requiring exactly one).
 */
class InlineBodyTransplantRuntimeBackingTest {
    private fun write(
        tmp: Path,
        internalName: String,
        bytes: ByteArray
    ) {
        val file = tmp.resolve("$internalName.class")
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }

    private fun classpathLoader(tmp: Path): URLClassLoader =
        URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())

    /** `kettle/sample/MathHelper`: `public static final int doubleIt(int)` returning `arg * 2`. */
    private fun stubMathHelperBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/MathHelper",
                null,
                "java/lang/Object",
                null,
            )
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                    "doubleIt",
                    "(I)I",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitVarInsn(Opcodes.ILOAD, 0)
                visitInsn(Opcodes.ICONST_2)
                visitInsn(Opcodes.IMUL)
                visitInsn(Opcodes.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    /** `kettle/sample/Companion`: real, measured `kotlin.Result.Companion.success` shape --
     *  `private final int wrap(int)`: `iload_1; invokestatic MathHelper.doubleIt; ireturn` -- slot 0
     *  (`this`) is never read, exactly like the real `aload_1; invokestatic Result.constructor-impl;
     *  areturn` body `javap` showed on the real, unmodified jar. */
    private fun stubCompanionBytes(
        body: MethodVisitor.() -> Unit = {
            visitVarInsn(Opcodes.ILOAD, 1)
            visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/sample/MathHelper", "doubleIt", "(I)I", false)
            visitInsn(Opcodes.IRETURN)
        }
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/Companion",
            null,
            "java/lang/Object",
            null,
        )
        with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "wrap", "(I)I", null, null)) {
            visitCode()
            val endLabel = org.objectweb.asm.Label()
            body()
            // A trailing end-of-scope label, visited AFTER the body's own last instruction -- the exact real
            // shape every method compiled WITHOUT SKIP_DEBUG carries for its local-variable-table entries,
            // and the real cause of this mechanism's own earlier bug (a trailing label was wrongly treated as
            // "more code after the return", rejecting every single-return transplant target outright).
            visitLabel(endLabel)
            visitLocalVariable("this", "Lkettle/sample/Companion;", null, endLabel, endLabel, 0)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    private fun hostBytesOf(vararg entries: Pair<String, ByteArray>): (String) -> ByteArray? {
        val map = entries.toMap()
        return { internalName -> map[internalName] }
    }

    @Test
    fun `a private instance method that never touches slot 0 transplants and really executes on a real JVM`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val hostBytes = hostBytesOf(
            "kettle/sample/MathHelper" to stubMathHelperBytes(),
            "kettle/sample/Companion" to stubCompanionBytes(),
        )
        val result = InlineBodyTransplantRuntimeBacking.capture(
            "kettle/sample/Companion",
            "wrap",
            "(I)I",
            hostBytes,
        )
        check(result is Ok) { "expected a successful capture, got $result" }
        val ops = result.ops

        // Replay the captured instructions into a brand-new PUBLIC method on a fresh class, with its OWN
        // correctly-typed return appended by the caller -- exactly ModuleFacadeRuntimeBacking's own
        // integration shape.
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/Transplanted",
                null,
                "java/lang/Object",
                null,
            )
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            with(visitMethod(Opcodes.ACC_PUBLIC, "wrap", "(I)I", null, null)) {
                visitCode()
                ops.forEach { it(this) }
                visitInsn(Opcodes.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }

        write(tmp, "kettle/sample/MathHelper", hostBytes("kettle/sample/MathHelper")!!)
        write(tmp, "kettle/sample/Transplanted", cw.toByteArray())
        val loader = classpathLoader(tmp)
        val cls = Class.forName("kettle.sample.Transplanted", true, loader)
        val instance = cls.getDeclaredConstructor().newInstance()
        val method = cls.getMethod("wrap", Int::class.javaPrimitiveType)
        assertTrue(Modifier.isPublic(method.modifiers))
        assertEquals(42, method.invoke(instance, 21))
    }

    @Test
    fun `a private instance method reading slot 0 is rejected, never transplanted`() {
        val hostBytes = hostBytesOf(
            "kettle/sample/MathHelper" to stubMathHelperBytes(),
            "kettle/sample/Companion" to stubCompanionBytes(body = {
                visitVarInsn(Opcodes.ALOAD, 0)
                visitInsn(Opcodes.POP)
                visitVarInsn(Opcodes.ILOAD, 1)
                visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/sample/MathHelper", "doubleIt", "(I)I", false)
                visitInsn(Opcodes.IRETURN)
            }),
        )
        val result = InlineBodyTransplantRuntimeBacking.capture("kettle/sample/Companion", "wrap", "(I)I", hostBytes)
        check(result is Skip) { "expected a skip, got $result" }
        assertTrue(result.reason.contains("slot 0"), result.reason)
    }

    @Test
    fun `a private instance method calling a non-public target is rejected, never transplanted`() {
        val privateHelper = run {
            val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
            with(cw) {
                visit(
                    Opcodes.V1_8,
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                    "kettle/sample/PrivateHelper",
                    null,
                    "java/lang/Object",
                    null,
                )
                with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                    visitInsn(Opcodes.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
                with(visitMethod(Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC, "secret", "(I)I", null, null)) {
                    visitCode()
                    visitVarInsn(Opcodes.ILOAD, 0)
                    visitInsn(Opcodes.IRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
                visitEnd()
            }
            cw.toByteArray()
        }
        val hostBytes = hostBytesOf(
            "kettle/sample/PrivateHelper" to privateHelper,
            "kettle/sample/Companion" to stubCompanionBytes(body = {
                visitVarInsn(Opcodes.ILOAD, 1)
                visitMethodInsn(Opcodes.INVOKESTATIC, "kettle/sample/PrivateHelper", "secret", "(I)I", false)
                visitInsn(Opcodes.IRETURN)
            }),
        )
        val result = InlineBodyTransplantRuntimeBacking.capture("kettle/sample/Companion", "wrap", "(I)I", hostBytes)
        check(result is Skip) { "expected a skip, got $result" }
        assertTrue(result.reason.contains("non-public"), result.reason)
    }

    @Test
    fun `no matching private instance method on the host is a located skip`() {
        val hostBytes = hostBytesOf("kettle/sample/MathHelper" to stubMathHelperBytes())
        val result = InlineBodyTransplantRuntimeBacking.capture(
            "kettle/sample/MathHelper",
            "doubleIt",
            "(I)I",
            hostBytes,
        )
        check(result is Skip) { "expected a skip, got $result" }
        assertTrue(result.reason.contains("declares no private instance method"), result.reason)
    }
}
