@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ClassFileEditor
import dev.kettle.emitter.classfile.DefaultReceiverSource
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.OperatorAliasRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingPass
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.classfile.render
import dev.kettle.emitter.support.InMemoryClassLoader
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves [OperatorAliasRuntimeBacking] (FIDELITY-02) produces real, loadable, EXECUTABLE bytecode: the
 * PRIMARY case ([RuntimeBackingKind.OPERATOR_ALIAS] — an ordinary Kotlin class member operator function's
 * alias, patched straight onto its own real root class, mirroring [DefaultForwarderRuntimeBacking] exactly
 * but with no dummy values/mask), plus the facade/companion cases (a plain `object`'s or a companion's own
 * operator member function, reached through [ModuleFacadeRuntimeBacking]/[ClassFileEditor.moduleClass]'s own
 * `spec.operatorAliases`), proven with actual invocation, never byte inspection alone — only invocation can
 * detect a `VerifyError` from a wrong stack shape. Every host class here is a hand-built ASM stub, mirroring
 * [ModuleFacadeRuntimeBackingTest]'s own idiom, with no kotlinc dependency at all.
 */
class OperatorAliasRuntimeBackingTest {
    private fun classLoader(vararg classes: Pair<String, ByteArray>): ClassLoader =
        InMemoryClassLoader(*classes, parent = ClassLoader.getPlatformClassLoader())

    /** `kettle/sample/Box`: a real, public, no-arg-constructible class with `public int get(int)` returning `i * 2`. */
    private fun stubBoxBytes(): ByteArray {
        val internalName = "kettle/sample/Box"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)

            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(Opcodes.ACC_PUBLIC, "get", "(I)I", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ILOAD, 1)
                visitInsn(Opcodes.ICONST_2)
                visitInsn(Opcodes.IMUL)
                visitInsn(Opcodes.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    /** `kettle/sample/Box`, but `get` declared STATIC -- for the "must be an instance method" skip test. */
    private fun stubBoxStaticGetBytes(): ByteArray {
        val internalName = "kettle/sample/Box"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "get", "(I)I", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ILOAD, 0)
                visitInsn(Opcodes.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }
    }

    /** `kettle/sample/OpsHost`: `public static final OpsHost INSTANCE`, a public `<init>`, and `invoke(int)` returning `i + 100`. */
    private fun stubOpsHostBytes(): ByteArray {
        val internalName = "kettle/sample/OpsHost"
        val descriptor = "L$internalName;"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                internalName,
                null,
                "java/lang/Object",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                descriptor,
                null,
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

            with(visitMethod(Opcodes.ACC_PUBLIC, "invoke", "(I)I", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ILOAD, 1)
                visitIntInsn(Opcodes.BIPUSH, 100)
                visitInsn(Opcodes.IADD)
                visitInsn(Opcodes.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
                visitCode()
                visitTypeInsn(Opcodes.NEW, internalName)
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, internalName, "<init>", "()V", false)
                visitFieldInsn(Opcodes.PUTSTATIC, internalName, "INSTANCE", descriptor)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    /** `kettle/sample/Point$Companion`: a public `<init>` and `invoke(int)` returning `i + 100` -- reached via
     *  a NAMED STATIC FIELD on an outer class (FIDELITY-09's own companion shape), never its own INSTANCE. */
    private fun stubCompanionBytes(): ByteArray {
        val internalName = $$"kettle/sample/Point$Companion"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)

            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(Opcodes.ACC_PUBLIC, "invoke", "(I)I", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ILOAD, 1)
                visitIntInsn(Opcodes.BIPUSH, 100)
                visitInsn(Opcodes.IADD)
                visitInsn(Opcodes.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    // ---- Primary case: RuntimeBackingKind.OPERATOR_ALIAS, patched straight onto the real root class ----

    @Test
    fun `apply augments the real root class with a real, executable alias method -- ALOAD_THIS`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = NES("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [alias],
        )
        val hostBytes = stubBoxBytes()
        val result = OperatorAliasRuntimeBacking.apply(spec, hostBytes)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")

        val loader = classLoader("kettle/sample/Box" to result.value.rootBytes)
        val boxClass = loader.loadClass("kettle.sample.Box")
        val instance = boxClass.getDeclaredConstructor().newInstance()

        // Both the real, unchanged plain-named method AND the new alias must work -- additive, not a replacement.
        assertEquals(10, boxClass.getMethod("get", Int::class.javaPrimitiveType).invoke(instance, 5))
        assertEquals(10, boxClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(instance, 5))
    }

    @Test
    fun `apply is Skipped when the real method genuinely does not exist on the host`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            realMethodName = NES("invoke"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = NES("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [alias],
        )
        val result = OperatorAliasRuntimeBacking.apply(spec, stubBoxBytes())
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("invoke"), "reason was: ${result.reason}")
    }

    @Test
    fun `apply skips one bad alias but still emits the other -- never aborts`() {
        val good = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val bad = good.copy(name = NES("unary_-"), realMethodName = NES("doesNotExist"))
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = NES("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [good, bad],
        )
        val result = OperatorAliasRuntimeBacking.apply(spec, stubBoxBytes())
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skipped.size, "skips were: ${result.value.skipped}")
        assertTrue(
            result.value.skipped
                .single()
                .contains("doesNotExist"),
        )

        val loader = classLoader("kettle/sample/Box" to result.value.rootBytes)
        val boxClass = loader.loadClass("kettle.sample.Box")
        val instance = boxClass.getDeclaredConstructor().newInstance()
        assertEquals(10, boxClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(instance, 5))
        assertThrows(NoSuchMethodException::class.java) {
            boxClass.getMethod("unary_-", Int::class.javaPrimitiveType)
        }
    }

    // ---- verify(): byte-level assertions, called directly (not through apply) ----

    @Test
    fun `verify accepts a genuinely-declared instance method with the exact descriptor`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        assertNull(OperatorAliasRuntimeBacking.verify(alias, stubBoxBytes()))
    }

    @Test
    fun `verify reports a null host class file`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val reason = OperatorAliasRuntimeBacking.verify(alias, null)
        assertNotNull(reason)
        assertTrue(reason!!.contains("no compiled class file"), "reason was: $reason")
    }

    @Test
    fun `verify reports a real method that is declared STATIC, not an instance method`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val reason = OperatorAliasRuntimeBacking.verify(alias, stubBoxStaticGetBytes())
        assertNotNull(reason)
        assertTrue(reason!!.contains("instance method"), "reason was: $reason")
    }

    // ---- Facade case: a plain Kotlin object's own operator member (GETSTATIC_INSTANCE) ----

    @Test
    fun `ModuleFacadeRuntimeBacking really emits and calls a GETSTATIC_INSTANCE operator alias`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES("kettle/sample/OpsHost"),
            moduleInternalName = NES("kettle/sample/OpsHost$"),
            simpleName = NES("OpsHost"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                operatorAliases = [
                    RuntimeBackingSpec.OperatorAlias(
                        name = NES("apply"),
                        descriptor = NES("(I)I"),
                        hostInternalName = NES("kettle/sample/OpsHost"),
                        realMethodName = NES("invoke"),
                        receiverSource = DefaultReceiverSource.GETSTATIC_INSTANCE,
                    ),
                ],
            ),
        )
        val hostBytes = stubOpsHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == NES("kettle/sample/OpsHost")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val loader = classLoader(
            "kettle/sample/OpsHost" to hostBytes,
            spec.moduleInternalName!!.toString() to result.value.moduleBytes,
        )
        val moduleClass = loader.loadClass("kettle.sample.OpsHost$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(module, 5)
        assertEquals(105, returned, "expected apply(5) to call through to the real invoke(5) = 5 + 100")
    }

    // ---- Companion case: GETSTATIC_COMPANION_FIELD, exercising emitBody's own companion-field receiver ----

    @Test
    fun `emitBody's GETSTATIC_COMPANION_FIELD receiver really reaches a companion through its outer's named field`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES($$"kettle/sample/Point$Companion"),
            realMethodName = NES("invoke"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = NES("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        assertNull(OperatorAliasRuntimeBacking.verify(alias, stubCompanionBytes()))

        // A hand-built moduleClass ("Point$") holding just the one alias method -- proves emitBody's own
        // GETSTATIC_COMPANION_FIELD branch, without needing the full case-class companion scaffolding
        // CaseClassRuntimeBacking's own apply() builds around it.
        val aliasHolderBytes = ClassFileEditor.moduleClass(NES("kettle/sample/Point$"), interfaces = []) {
            method(alias.name, alias.descriptor) {
                OperatorAliasRuntimeBacking.emitBody(this, alias)
            }
        }

        val loader = classLoader(
            "kettle/sample/Point" to pointOuterWithCompanionFieldBytes(),
            $$"kettle/sample/Point$Companion" to stubCompanionBytes(),
            "kettle/sample/Point$" to aliasHolderBytes,
        )
        val holderClass = loader.loadClass("kettle.sample.Point$")
        val holder = holderClass.getField("MODULE$").get(null)

        val returned = holderClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(holder, 5)
        assertEquals(105, returned, "expected apply(5) to call through Point.Companion.invoke(5) = 5 + 100")
    }

    /** `kettle/sample/Point`: a public `<init>` and a static field `Companion` holding a real [stubCompanionBytes] instance. */
    private fun pointOuterWithCompanionFieldBytes(): ByteArray {
        val internalName = "kettle/sample/Point"
        val companionInternalName = $$"kettle/sample/Point$Companion"
        val companionDescriptor = "L$companionInternalName;"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "Companion",
                companionDescriptor,
                null,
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

            with(visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
                visitCode()
                visitTypeInsn(Opcodes.NEW, companionInternalName)
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, companionInternalName, "<init>", "()V", false)
                visitFieldInsn(Opcodes.PUTSTATIC, internalName, "Companion", companionDescriptor)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    @Test
    fun `pass integration -- RuntimeBackingPass dispatches a OPERATOR_ALIAS sidecar to OperatorAliasRuntimeBacking`(
        @TempDir tempDir: Path,
    ) {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = NES("(I)I"),
            hostInternalName = NES("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = NES("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [alias],
        )
        val rootBytes = stubBoxBytes()
        val classFile = tempDir.resolve("kettle/sample/Box.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, rootBytes)

        val expected = OperatorAliasRuntimeBacking.apply(spec, rootBytes)
        check(expected is BackingResult.Backed) { "expected Backed, got $expected" }

        val sidecar = tempDir.resolve("kettle/sample/Box.operator_alias.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        assertFalse(Files.exists(sidecar), "the sidecar must be deleted after the pass runs")
        assertTrue(report.verified.isEmpty(), "unexpected verified entries: ${report.verified}")
        assertEquals(listOf(classFile), report.backed)
        assertEquals(expected.value.skipped, report.skipped)
        assertArrayEquals(expected.value.rootBytes, Files.readAllBytes(classFile))
    }
}
