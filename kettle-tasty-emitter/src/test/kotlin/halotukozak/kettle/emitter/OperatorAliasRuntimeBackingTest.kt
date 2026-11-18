@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.ClassFileEditor
import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import halotukozak.kettle.emitter.classfile.OperatorAliasRuntimeBacking
import halotukozak.kettle.emitter.classfile.RootBytesWithSkips
import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.support.platformClassLoaderOf
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves [OperatorAliasRuntimeBacking] produces real, loadable, EXECUTABLE bytecode: the
 * PRIMARY case ([RuntimeBackingKind.OPERATOR_ALIAS] — an ordinary Kotlin class member operator function's
 * alias, patched straight onto its own real root class, mirroring [DefaultForwarderRuntimeBacking] exactly
 * but with no dummy values/mask), plus the facade/companion cases (a plain `object`'s or a companion's own
 * operator member function, reached through [ModuleFacadeRuntimeBacking]/[ClassFileEditor.moduleClass]'s own
 * `spec.operatorAliases`), proven with actual invocation, never byte inspection alone — only invocation can
 * detect a `VerifyError` from a wrong stack shape. Every host class here is a hand-built ASM stub, mirroring
 * [ModuleFacadeRuntimeBackingTest]'s own idiom, with no kotlinc dependency at all.
 */
class OperatorAliasRuntimeBackingTest {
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
     *  a NAMED STATIC FIELD on an outer class, never its own INSTANCE. */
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
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = JvmInternalName("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [alias],
        )
        val hostBytes = stubBoxBytes()
        val result = OperatorAliasRuntimeBacking.apply(spec, hostBytes)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()

        val loader = platformClassLoaderOf("kettle/sample/Box" to result.value.rootBytes)
        val boxClass = loader.loadClass("kettle.sample.Box")
        val instance = boxClass.getDeclaredConstructor().newInstance()

        // Both the real, unchanged plain-named method AND the new alias must work -- additive, not a replacement.
        boxClass.getMethod("get", Int::class.javaPrimitiveType).invoke(instance, 5) shouldEqual 10
        boxClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(instance, 5) shouldEqual 10
    }

    @Test
    fun `apply is Skipped when the real method genuinely does not exist on the host`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            realMethodName = NES("invoke"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = JvmInternalName("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [alias],
        )
        val result = OperatorAliasRuntimeBacking.apply(spec, stubBoxBytes())
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "invoke"
    }

    @Test
    fun `apply skips one bad alias but still emits the other -- never aborts`() {
        val good = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val bad = good.copy(name = NES("unary_-"), realMethodName = NES("doesNotExist"))
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = JvmInternalName("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [good, bad],
        )
        val result = OperatorAliasRuntimeBacking.apply(spec, stubBoxBytes())
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped shouldHaveSize 1
        result.value.skipped.single() shouldContain "doesNotExist"

        val loader = platformClassLoaderOf("kettle/sample/Box" to result.value.rootBytes)
        val boxClass = loader.loadClass("kettle.sample.Box")
        val instance = boxClass.getDeclaredConstructor().newInstance()
        boxClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(instance, 5) shouldEqual 10
        shouldThrow<NoSuchMethodException> {
            boxClass.getMethod("unary_-", Int::class.javaPrimitiveType)
        }
    }

    // ---- verify(): byte-level assertions, called directly (not through apply) ----

    @Test
    fun `verify accepts a genuinely-declared instance method with the exact descriptor`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        OperatorAliasRuntimeBacking.verify(alias, stubBoxBytes()).shouldBeNull()
    }

    @Test
    fun `verify reports a null host class file`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val reason = OperatorAliasRuntimeBacking.verify(alias, null).shouldNotBeNull()
        reason shouldContain "no compiled class file"
    }

    @Test
    fun `verify reports a real method that is declared STATIC, not an instance method`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val reason = OperatorAliasRuntimeBacking.verify(alias, stubBoxStaticGetBytes()).shouldNotBeNull()
        reason shouldContain "instance method"
    }

    // ---- Facade case: a plain Kotlin object's own operator member (GETSTATIC_INSTANCE) ----

    @Test
    fun `ModuleFacadeRuntimeBacking really emits and calls a GETSTATIC_INSTANCE operator alias`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/OpsHost"),
            moduleInternalName = JvmInternalName("kettle/sample/OpsHost$"),
            simpleName = NES("OpsHost"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                operatorAliases = [
                    RuntimeBackingSpec.OperatorAlias(
                        name = NES("apply"),
                        descriptor = Descriptor("(I)I"),
                        hostInternalName = JvmInternalName("kettle/sample/OpsHost"),
                        realMethodName = NES("invoke"),
                        receiverSource = DefaultReceiverSource.GETSTATIC_INSTANCE,
                    ),
                ],
            ),
        )
        val hostBytes = stubOpsHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/OpsHost")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val loader = platformClassLoaderOf(
            "kettle/sample/OpsHost" to hostBytes,
            spec.moduleInternalName.shouldNotBeNull().toString() to result.value.moduleBytes,
        )
        val moduleClass = loader.loadClass("kettle.sample.OpsHost$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(module, 5)
        withClue("expected apply(5) to call through to the real invoke(5) = 5 + 100") {
            returned shouldEqual 105
        }
    }

    // ---- Companion case: GETSTATIC_COMPANION_FIELD, exercising emitBody's own companion-field receiver ----

    @Test
    fun `emitBody's GETSTATIC_COMPANION_FIELD receiver really reaches a companion through its outer's named field`() {
        val alias = RuntimeBackingSpec.OperatorAlias(
            name = NES("apply"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName($$"kettle/sample/Point$Companion"),
            realMethodName = NES("invoke"),
            receiverSource = DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
            companionOuterInternalName = JvmInternalName("kettle/sample/Point"),
            companionFieldName = NES("Companion"),
        )
        OperatorAliasRuntimeBacking.verify(alias, stubCompanionBytes()).shouldBeNull()

        // A hand-built moduleClass ("Point$") holding just the one alias method -- proves emitBody's own
        // GETSTATIC_COMPANION_FIELD branch, without needing the full case-class companion scaffolding
        // CaseClassRuntimeBacking's own apply() builds around it.
        val aliasHolderBytes = ClassFileEditor.moduleClass(JvmInternalName("kettle/sample/Point$"), interfaces = []) {
            method(alias.name, alias.descriptor) {
                OperatorAliasRuntimeBacking.emitBody(this, alias)
            }
        }

        val loader = platformClassLoaderOf(
            "kettle/sample/Point" to pointOuterWithCompanionFieldBytes(),
            $$"kettle/sample/Point$Companion" to stubCompanionBytes(),
            "kettle/sample/Point$" to aliasHolderBytes,
        )
        val holderClass = loader.loadClass("kettle.sample.Point$")
        val holder = holderClass.getField("MODULE$").get(null)

        val returned = holderClass.getMethod("apply", Int::class.javaPrimitiveType).invoke(holder, 5)
        withClue("expected apply(5) to call through Point.Companion.invoke(5) = 5 + 100") {
            returned shouldEqual 105
        }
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
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            realMethodName = NES("get"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.OperatorAliasRoot(
            rootInternalName = JvmInternalName("kettle/sample/Box"),
            moduleInternalName = null,
            simpleName = NES("Box"),
            operatorAliases = [alias],
        )
        val rootBytes = stubBoxBytes()
        val classFile = tempDir.resolve("kettle/sample/Box.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, rootBytes)

        val expected = OperatorAliasRuntimeBacking.apply(spec, rootBytes)
        expected.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val sidecar = tempDir.resolve("kettle/sample/Box.operator_alias.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        sidecar.shouldNotExist()
        report.verified.shouldBeEmpty()
        report.backed shouldEqual listOf(classFile)
        report.skipped shouldEqual expected.value.skipped
        Files.readAllBytes(classFile).toList() shouldEqual expected.value.rootBytes.toList()
    }
}
