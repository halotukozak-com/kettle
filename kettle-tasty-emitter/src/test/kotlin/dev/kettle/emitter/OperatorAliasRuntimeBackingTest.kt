package dev.kettle.emitter

import dev.kettle.emitter.classfile.ClassFileEditor
import dev.kettle.emitter.classfile.DefaultReceiverSource
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.OperatorAliasRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.net.URLClassLoader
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
    private fun write(
        tmp: Path,
        internalName: String,
        bytes: ByteArray,
    ) {
        val file = tmp.resolve("$internalName.class")
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }

    private fun classpathLoader(tmp: Path): URLClassLoader =
        URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())

    /** `kettle/sample/Box`: a real, public, no-arg-constructible class with `public int get(int)` returning `i * 2`. */
    private fun stubBoxBytes(): ByteArray {
        val internalName = "kettle/sample/Box"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)

        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val get = cw.visitMethod(Opcodes.ACC_PUBLIC, "get", "(I)I", null, null)
        get.visitCode()
        get.visitVarInsn(Opcodes.ILOAD, 1)
        get.visitInsn(Opcodes.ICONST_2)
        get.visitInsn(Opcodes.IMUL)
        get.visitInsn(Opcodes.IRETURN)
        get.visitMaxs(0, 0)
        get.visitEnd()

        cw.visitEnd()
        return cw.toByteArray()
    }

    /** `kettle/sample/Box`, but `get` declared STATIC -- for the "must be an instance method" skip test. */
    private fun stubBoxStaticGetBytes(): ByteArray {
        val internalName = "kettle/sample/Box"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
        val get = cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "get", "(I)I", null, null)
        get.visitCode()
        get.visitVarInsn(Opcodes.ILOAD, 0)
        get.visitInsn(Opcodes.IRETURN)
        get.visitMaxs(0, 0)
        get.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    /** `kettle/sample/OpsHost`: `public static final OpsHost INSTANCE`, a public `<init>`, and `invoke(int)` returning `i + 100`. */
    private fun stubOpsHostBytes(): ByteArray {
        val internalName = "kettle/sample/OpsHost"
        val descriptor = "L$internalName;"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            internalName,
            null,
            "java/lang/Object",
            null,
        )
        cw.visitField(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL, "INSTANCE", descriptor, null, null)

        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val invoke = cw.visitMethod(Opcodes.ACC_PUBLIC, "invoke", "(I)I", null, null)
        invoke.visitCode()
        invoke.visitVarInsn(Opcodes.ILOAD, 1)
        invoke.visitIntInsn(Opcodes.BIPUSH, 100)
        invoke.visitInsn(Opcodes.IADD)
        invoke.visitInsn(Opcodes.IRETURN)
        invoke.visitMaxs(0, 0)
        invoke.visitEnd()

        val clinit = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)
        clinit.visitCode()
        clinit.visitTypeInsn(Opcodes.NEW, internalName)
        clinit.visitInsn(Opcodes.DUP)
        clinit.visitMethodInsn(Opcodes.INVOKESPECIAL, internalName, "<init>", "()V", false)
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, internalName, "INSTANCE", descriptor)
        clinit.visitInsn(Opcodes.RETURN)
        clinit.visitMaxs(0, 0)
        clinit.visitEnd()

        cw.visitEnd()
        return cw.toByteArray()
    }

    /** `kettle/sample/Point$Companion`: a public `<init>` and `invoke(int)` returning `i + 100` -- reached via
     *  a NAMED STATIC FIELD on an outer class (FIDELITY-09's own companion shape), never its own INSTANCE. */
    private fun stubCompanionBytes(): ByteArray {
        val internalName = $$"kettle/sample/Point$Companion"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)

        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val invoke = cw.visitMethod(Opcodes.ACC_PUBLIC, "invoke", "(I)I", null, null)
        invoke.visitCode()
        invoke.visitVarInsn(Opcodes.ILOAD, 1)
        invoke.visitIntInsn(Opcodes.BIPUSH, 100)
        invoke.visitInsn(Opcodes.IADD)
        invoke.visitInsn(Opcodes.IRETURN)
        invoke.visitMaxs(0, 0)
        invoke.visitEnd()

        cw.visitEnd()
        return cw.toByteArray()
    }

    // ---- Primary case: RuntimeBackingKind.OPERATOR_ALIAS, patched straight onto the real root class ----

    @Test
    fun `apply augments the real root class with a real, executable alias method -- ALOAD_THIS`(
        @TempDir tmp: Path,
    ) {
        val alias =
            RuntimeBackingSpec.OperatorAlias(
                name = "apply",
                descriptor = "(I)I",
                hostInternalName = "kettle/sample/Box",
                realMethodName = "get",
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
            )
        val spec =
            RuntimeBackingSpec(
                kind = RuntimeBackingKind.OPERATOR_ALIAS,
                rootInternalName = "kettle/sample/Box",
                moduleInternalName = "",
                simpleName = "Box",
                operatorAliases = listOf(alias),
            )
        val hostBytes = stubBoxBytes()
        val result = OperatorAliasRuntimeBacking.apply(spec, hostBytes)
        check(result is OperatorAliasRuntimeBacking.BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.skipped.isEmpty(), "unexpected skips: ${result.skipped}")

        write(tmp, "kettle/sample/Box", result.rootBytes)
        val loader = classpathLoader(tmp)
        val boxClass = loader.loadClass("kettle.sample.Box")
        val instance = boxClass.getDeclaredConstructor().newInstance()

        // Both the real, unchanged plain-named method AND the new alias must work -- additive, not a replacement.
        assertEquals(10, boxClass.getMethod("get", Int::class.javaPrimitiveType).invoke(instance, 5))
        assertEquals(10, boxClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(instance, 5))
    }

    @Test
    fun `apply is Skipped when the real method genuinely does not exist on the host`(
        @TempDir tmp: Path,
    ) {
        val alias =
            RuntimeBackingSpec.OperatorAlias(
                name = "apply",
                descriptor = "(I)I",
                hostInternalName = "kettle/sample/Box",
                realMethodName = "invoke",
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
            )
        val spec =
            RuntimeBackingSpec(
                kind = RuntimeBackingKind.OPERATOR_ALIAS,
                rootInternalName = "kettle/sample/Box",
                moduleInternalName = "",
                simpleName = "Box",
                operatorAliases = listOf(alias),
            )
        val result = OperatorAliasRuntimeBacking.apply(spec, stubBoxBytes())
        check(result is OperatorAliasRuntimeBacking.BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("invoke"), "reason was: ${result.reason}")
    }

    @Test
    fun `apply skips one bad alias but still emits the other -- never aborts`(
        @TempDir tmp: Path,
    ) {
        val good =
            RuntimeBackingSpec.OperatorAlias(
                name = "apply",
                descriptor = "(I)I",
                hostInternalName = "kettle/sample/Box",
                realMethodName = "get",
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
            )
        val bad = good.copy(name = "unary_-", realMethodName = "doesNotExist")
        val spec =
            RuntimeBackingSpec(
                kind = RuntimeBackingKind.OPERATOR_ALIAS,
                rootInternalName = "kettle/sample/Box",
                moduleInternalName = "",
                simpleName = "Box",
                operatorAliases = listOf(good, bad),
            )
        val result = OperatorAliasRuntimeBacking.apply(spec, stubBoxBytes())
        check(result is OperatorAliasRuntimeBacking.BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.skipped.size, "skips were: ${result.skipped}")
        assertTrue(result.skipped.single().contains("doesNotExist"))

        write(tmp, "kettle/sample/Box", result.rootBytes)
        val loader = classpathLoader(tmp)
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
        val alias =
            RuntimeBackingSpec.OperatorAlias(
                name = "apply",
                descriptor = "(I)I",
                hostInternalName = "kettle/sample/Box",
                realMethodName = "get",
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
            )
        assertNull(OperatorAliasRuntimeBacking.verify(alias, stubBoxBytes()))
    }

    @Test
    fun `verify reports a null host class file`() {
        val alias =
            RuntimeBackingSpec.OperatorAlias(
                name = "apply",
                descriptor = "(I)I",
                hostInternalName = "kettle/sample/Box",
                realMethodName = "get",
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
            )
        val reason = OperatorAliasRuntimeBacking.verify(alias, null)
        assertNotNull(reason)
        assertTrue(reason!!.contains("no compiled class file"), "reason was: $reason")
    }

    @Test
    fun `verify reports a real method that is declared STATIC, not an instance method`() {
        val alias =
            RuntimeBackingSpec.OperatorAlias(
                name = "apply",
                descriptor = "(I)I",
                hostInternalName = "kettle/sample/Box",
                realMethodName = "get",
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
            )
        val reason = OperatorAliasRuntimeBacking.verify(alias, stubBoxStaticGetBytes())
        assertNotNull(reason)
        assertTrue(reason!!.contains("instance method"), "reason was: $reason")
    }

    // ---- Facade case: a plain Kotlin object's own operator member (GETSTATIC_INSTANCE) ----

    @Test
    fun `ModuleFacadeRuntimeBacking really emits and calls a GETSTATIC_INSTANCE operator alias`(
        @TempDir tmp: Path,
    ) {
        val spec =
            RuntimeBackingSpec(
                kind = RuntimeBackingKind.MODULE_FACADE,
                rootInternalName = "kettle/sample/OpsHost",
                moduleInternalName = "kettle/sample/OpsHost\$",
                simpleName = "OpsHost",
                operatorAliases =
                    listOf(
                        RuntimeBackingSpec.OperatorAlias(
                            name = "apply",
                            descriptor = "(I)I",
                            hostInternalName = "kettle/sample/OpsHost",
                            realMethodName = "invoke",
                            receiverSource = DefaultReceiverSource.GETSTATIC_INSTANCE,
                        ),
                    ),
            )
        val hostBytes = stubOpsHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host ==
                "kettle/sample/OpsHost"
            ) {
                hostBytes
            } else {
                null
            }
        }
        check(result is ModuleFacadeRuntimeBacking.FacadeBackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.skippedMembers.isEmpty(), "unexpected skips: ${result.skippedMembers}")

        write(tmp, "kettle/sample/OpsHost", hostBytes)
        write(tmp, spec.moduleInternalName, result.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.OpsHost\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val returned = moduleClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(module, 5)
        assertEquals(105, returned, "expected apply(5) to call through to the real invoke(5) = 5 + 100")
    }

    // ---- Companion case: GETSTATIC_COMPANION_FIELD, exercising emitBody's own companion-field receiver ----

    @Test
    fun `emitBody's GETSTATIC_COMPANION_FIELD receiver really reaches a companion through its outer's named field`(
        @TempDir tmp: Path,
    ) {
        val alias =
            RuntimeBackingSpec.OperatorAlias(
                name = "apply",
                descriptor = "(I)I",
                hostInternalName = $$"kettle/sample/Point$Companion",
                realMethodName = "invoke",
                receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
                companionOuterInternalName = "kettle/sample/Point",
                companionFieldName = "Companion",
            )
        assertNull(OperatorAliasRuntimeBacking.verify(alias, stubCompanionBytes()))

        // A hand-built moduleClass ("Point$") holding just the one alias method -- proves emitBody's own
        // GETSTATIC_COMPANION_FIELD branch, without needing the full case-class companion scaffolding
        // CaseClassRuntimeBacking's own apply() builds around it.
        val aliasHolderBytes =
            ClassFileEditor.moduleClass($$"kettle/sample/Point$", interfaces = emptyList()) {
                method(alias.name, alias.descriptor) {
                    OperatorAliasRuntimeBacking.emitBody(this, alias)
                }
            }

        write(tmp, "kettle/sample/Point", pointOuterWithCompanionFieldBytes())
        write(tmp, $$"kettle/sample/Point$Companion", stubCompanionBytes())
        write(tmp, $$"kettle/sample/Point$", aliasHolderBytes)
        val loader = classpathLoader(tmp)
        val holderClass = loader.loadClass("kettle.sample.Point\$")
        val holder = holderClass.getField("MODULE\$").get(null)

        val returned = holderClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(holder, 5)
        assertEquals(105, returned, "expected apply(5) to call through Point.Companion.invoke(5) = 5 + 100")
    }

    /** `kettle/sample/Point`: a public `<init>` and a static field `Companion` holding a real [stubCompanionBytes] instance. */
    private fun pointOuterWithCompanionFieldBytes(): ByteArray {
        val internalName = "kettle/sample/Point"
        val companionInternalName = $$"kettle/sample/Point$Companion"
        val companionDescriptor = "L$companionInternalName;"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
        cw.visitField(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "Companion",
            companionDescriptor,
            null,
            null,
        )

        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val clinit = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)
        clinit.visitCode()
        clinit.visitTypeInsn(Opcodes.NEW, companionInternalName)
        clinit.visitInsn(Opcodes.DUP)
        clinit.visitMethodInsn(Opcodes.INVOKESPECIAL, companionInternalName, "<init>", "()V", false)
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, internalName, "Companion", companionDescriptor)
        clinit.visitInsn(Opcodes.RETURN)
        clinit.visitMaxs(0, 0)
        clinit.visitEnd()

        cw.visitEnd()
        return cw.toByteArray()
    }
}
