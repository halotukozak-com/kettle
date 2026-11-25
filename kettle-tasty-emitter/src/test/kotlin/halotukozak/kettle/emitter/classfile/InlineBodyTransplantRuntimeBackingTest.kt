package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Ok
import halotukozak.kettle.emitter.classfile.InlineBodyTransplantRuntimeBacking.CaptureResult.Skip
import halotukozak.kettle.emitter.support.platformClassLoaderOf
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.lang.reflect.Modifier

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
    /** `kettle/sample/MathHelper`: `public static final int doubleIt(int)` returning `arg * 2`. */
    private fun stubMathHelperBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/MathHelper"),
                superName = JvmInternalName("java/lang/Object"),
            )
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
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                    NES("doubleIt"),
                    Descriptor("(I)I"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.ILOAD, 0)
                visitInsn(Opcode.ICONST_2)
                visitInsn(Opcode.IMUL)
                visitInsn(Opcode.IRETURN)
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
            visitVarInsn(Opcode.ILOAD, 1)
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                JvmInternalName("kettle/sample/MathHelper"),
                NES("doubleIt"),
                Descriptor("(I)I"),
                false,
            )
            visitInsn(Opcode.IRETURN)
        }
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            JvmInternalName("kettle/sample/Companion"),
            superName = JvmInternalName("java/lang/Object"),
        )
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
        with(visitMethod(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("wrap"), Descriptor("(I)I")).shouldNotBeNull()) {
            visitCode()
            val endLabel = org.objectweb.asm.Label()
            body()
            // A trailing end-of-scope label, visited AFTER the body's own last instruction -- the exact real
            // shape every method compiled WITHOUT SKIP_DEBUG carries for its local-variable-table entries,
            // and the real cause of this mechanism's own earlier bug (a trailing label was wrongly treated as
            // "more code after the return", rejecting every single-return transplant target outright).
            visitLabel(endLabel)
            visitLocalVariable(
                NES("this"),
                Descriptor("Lkettle/sample/Companion;"),
                null,
                endLabel,
                endLabel,
                0,
            )
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    private fun hostBytesOf(vararg entries: Pair<String, ByteArray>): (JvmInternalName) -> ByteArray? {
        val map = entries.associate { (name, bytes) -> JvmInternalName(name) to bytes }
        return { internalName -> map[internalName] }
    }

    @Test
    fun `a private instance method that never touches slot 0 transplants and really executes on a real JVM`() {
        val hostBytes = hostBytesOf(
            "kettle/sample/MathHelper" to stubMathHelperBytes(),
            "kettle/sample/Companion" to stubCompanionBytes(),
        )
        val result = InlineBodyTransplantRuntimeBacking.capture(
            JvmInternalName("kettle/sample/Companion"),
            NES("wrap"),
            Descriptor("(I)I"),
            hostBytes,
        )
        result.shouldBeInstanceOf<Ok>()
        val ops = result.ops

        // Replay the captured instructions into a brand-new PUBLIC method on a fresh class, with its OWN
        // correctly-typed return appended by the caller -- exactly ModuleFacadeRuntimeBacking's own
        // integration shape.
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/Transplanted"),
                superName = JvmInternalName("java/lang/Object"),
            )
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
            with(visitMethod(AccessFlag.PUBLIC, NES("wrap"), Descriptor("(I)I")).shouldNotBeNull()) {
                visitCode()
                ops.forEach { it(this) }
                visitInsn(Opcode.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }

        val loader = platformClassLoaderOf(
            "kettle/sample/MathHelper" to hostBytes(JvmInternalName("kettle/sample/MathHelper")).shouldNotBeNull(),
            "kettle/sample/Transplanted" to cw.toByteArray(),
        )
        val cls = Class.forName("kettle.sample.Transplanted", true, loader)
        val instance = cls.getDeclaredConstructor().newInstance()
        val method = cls.getMethod("wrap", Int::class.javaPrimitiveType)
        Modifier.isPublic(method.modifiers).shouldBeTrue()
        method.invoke(instance, 21) shouldEqual 42
    }

    @Test
    fun `a private instance method reading slot 0 is rejected, never transplanted`() {
        val hostBytes = hostBytesOf(
            "kettle/sample/MathHelper" to stubMathHelperBytes(),
            "kettle/sample/Companion" to stubCompanionBytes(body = {
                visitVarInsn(Opcode.ALOAD, 0)
                visitInsn(Opcode.POP)
                visitVarInsn(Opcode.ILOAD, 1)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmInternalName("kettle/sample/MathHelper"),
                    NES("doubleIt"),
                    Descriptor("(I)I"),
                    false,
                )
                visitInsn(Opcode.IRETURN)
            }),
        )
        val result = InlineBodyTransplantRuntimeBacking.capture(
            JvmInternalName("kettle/sample/Companion"),
            NES("wrap"),
            Descriptor("(I)I"),
            hostBytes,
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "slot 0"
    }

    @Test
    fun `a private instance method calling a non-public target is rejected, never transplanted`() {
        val privateHelper = run {
            val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
            with(cw) {
                visit(
                    ClassFileVersion.V1_8,
                    AccessFlag.PUBLIC or AccessFlag.SUPER,
                    JvmInternalName("kettle/sample/PrivateHelper"),
                    superName = JvmInternalName("java/lang/Object"),
                )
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
                with(
                    visitMethod(
                        AccessFlag.PRIVATE or AccessFlag.STATIC,
                        NES("secret"),
                        Descriptor("(I)I"),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ILOAD, 0)
                    visitInsn(Opcode.IRETURN)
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
                visitVarInsn(Opcode.ILOAD, 1)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmInternalName("kettle/sample/PrivateHelper"),
                    NES("secret"),
                    Descriptor("(I)I"),
                    false,
                )
                visitInsn(Opcode.IRETURN)
            }),
        )
        val result = InlineBodyTransplantRuntimeBacking.capture(
            JvmInternalName("kettle/sample/Companion"),
            NES("wrap"),
            Descriptor("(I)I"),
            hostBytes,
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "non-public"
    }

    @Test
    fun `no matching private instance method on the host is a located skip`() {
        val hostBytes = hostBytesOf("kettle/sample/MathHelper" to stubMathHelperBytes())
        val result = InlineBodyTransplantRuntimeBacking.capture(
            JvmInternalName("kettle/sample/MathHelper"),
            NES("doubleIt"),
            Descriptor("(I)I"),
            hostBytes,
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "declares no private instance method"
    }
}
