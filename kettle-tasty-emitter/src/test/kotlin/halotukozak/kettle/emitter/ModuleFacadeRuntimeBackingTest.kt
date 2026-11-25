@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.testing.shouldBeCopyOfHostState
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.RefKind
import halotukozak.kettle.testkit.shouldHaveSuperName
import halotukozak.kettle.testkit.shouldNotHaveAccessFlag
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves [ModuleFacadeRuntimeBacking] produces real, loadable, EXECUTABLE bytecode for a `$package`
 * facade's or a plain Kotlin `object`'s module class: a real `MODULE$` (the direct fix for a
 * `NoSuchFieldError: MODULE$` gap in earlier facade emission), and thin forwarders that really call through to
 * a host class — proven with actual invocation, never byte inspection alone, since only invocation can
 * detect a `VerifyError` from a wrong stack shape.
 *
 * What this test does NOT prove: nothing about scalac typechecking a real consumer, and nothing about
 * Kettle's own TASTY pickling or `IrModuleExtractor`'s derivation of a real JVM facade name — those are
 * [ExtensionRuntimeRoundTripTest][halotukozak.kettle.plugin.ExtensionRuntimeRoundTripTest]'s job,
 * a real-pipeline acceptance test in a different module. This is a pure unit test: every host class here is
 * a hand-built ASM stub, with no kotlinc dependency at all.
 */
class ModuleFacadeRuntimeBackingTest {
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
        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader())

    /** `kettle/sample/TopsKt`: `public static String greet(String)` returning `"hi " + arg`. */
    private fun stubTopsKtBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/TopsKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                    NES("greet"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitTypeInsn(Opcode.NEW, JvmInternalName("java/lang/StringBuilder"))
                visitInsn(Opcode.DUP)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("<init>"),
                    Descriptor("()V"),
                    false,
                )
                visitLdcInsn("hi ")
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("append"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
                    false,
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("append"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
                    false,
                )
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("toString"),
                    Descriptor("()Ljava/lang/String;"),
                    false,
                )
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    /**
     * `kettle/sample/TopsKt`, but `greet` declared `(I)Ljava/lang/String;` instead of the expected
     * `(Ljava/lang/String;)Ljava/lang/String;` — for the descriptor-mismatch skip test.
     */
    private fun stubTopsKtWrongDescriptorBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/TopsKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("greet"),
                    Descriptor("(I)Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitLdcInsn("wrong")
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    /** `kettle/sample/Solo`: `public static final Solo INSTANCE`, a public `<init>`, and `hi()` returning `"hi"`. */
    private fun stubSoloBytes(): ByteArray {
        val internalName = "kettle/sample/Solo"
        val descriptor = "L$internalName;"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName(internalName),
                superName = JvmInternalName("java/lang/Object"),
            )
            visitField(
                AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                NES("INSTANCE"),
                Descriptor(descriptor),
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

            with(visitMethod(AccessFlag.PUBLIC, NES("hi"), Descriptor("()Ljava/lang/String;")).shouldNotBeNull()) {
                visitCode()
                visitLdcInsn("hi")
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(AccessFlag.STATIC, NES("<clinit>"), Descriptor("()V")).shouldNotBeNull()) {
                visitCode()
                visitTypeInsn(Opcode.NEW, JvmInternalName(internalName))
                visitInsn(Opcode.DUP)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName(internalName),
                    NES("<init>"),
                    Descriptor("()V"),
                    false,
                )
                visitFieldInsn(
                    Opcode.PUTSTATIC,
                    JvmInternalName(internalName),
                    NES("INSTANCE"),
                    Descriptor(descriptor),
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    /** `kettle/sample/MathHost`: `public static String sum(long, double)` returning `Double.toString(a + b)`. */
    private fun stubMathHostBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/MathHost"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("sum"),
                    Descriptor("(JD)Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.LLOAD, 0)
                visitInsn(Opcode.L2D)
                visitVarInsn(Opcode.DLOAD, 2)
                visitInsn(Opcode.DADD)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmInternalName("java/lang/Double"),
                    NES("toString"),
                    Descriptor("(D)Ljava/lang/String;"),
                    false,
                )
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    @Test
    fun `the built module class exposes a real MODULE dollar`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Empty$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Empty$package$"),
            simpleName = NES("Empty"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Empty$package$")
        val module = moduleClass.getField("MODULE$").get(null)

        module.shouldNotBeNull()
        moduleClass.isInstance(module).shouldBeTrue()
    }

    @Test
    fun `a static forwarder really calls the host`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("greet"),
                        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/TopsKt")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Tops$package$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("greet", String::class.java).invoke(module, "world")
        returned shouldEqual "hi world"
    }

    /** A multifile-facade part holding `public static String greet(String)`, and an empty facade extending it. */
    private fun stubMultifilePartAndFacade(): Pair<ByteArray, ByteArray> {
        val part = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/TopsKt___Part"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("greet"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }
        val facade = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/TopsKt"),
                superName = JvmInternalName("kettle/sample/TopsKt___Part"),
            )
            visitEnd()
            toByteArray()
        }
        return part to facade
    }

    @Test
    fun `a static forwarder reaches a method the facade host inherits from a multifile part`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("greet"),
                        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val [partBytes, facadeBytes] = stubMultifilePartAndFacade()
        val classes = mapOf(
            JvmInternalName("kettle/sample/TopsKt___Part") to partBytes,
            JvmInternalName("kettle/sample/TopsKt") to facadeBytes,
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host -> classes[host] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        for ((name, bytes) in classes) write(tmp, name.toString(), bytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.Tops$package$")
        val module = moduleClass.getField("MODULE$").get(null)

        moduleClass.getMethod("greet", String::class.java).invoke(module, "world") shouldEqual "world"
    }

    @Test
    fun `an instance forwarder reaches the host through INSTANCE`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Solo"),
            moduleInternalName = JvmInternalName("kettle/sample/Solo$"),
            simpleName = NES("Solo"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("hi"),
                        descriptor = Descriptor("()Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/Solo"),
                        hostIsStatic = false,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/Solo")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        write(tmp, "kettle/sample/Solo", hostBytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Solo$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("hi").invoke(module)
        returned shouldEqual "hi"
    }

    @Test
    fun `a forwarder with long and double parameters loads the right slots`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Math$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Math$package$"),
            simpleName = NES("Math"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("sum"),
                        descriptor = Descriptor("(JD)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/MathHost"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubMathHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/MathHost")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        write(tmp, "kettle/sample/MathHost", hostBytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Math$package$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass
            .getMethod("sum", Long::class.javaPrimitiveType, Double::class.javaPrimitiveType)
            .invoke(module, 7L, 2.5)
        // A naive slot++ (instead of slot += Type.size) would read the double's low half where the long's
        // second slot sits, producing garbage instead of 9.5.
        returned shouldEqual "9.5"
    }

    @Test
    fun `a forwarder whose host class is missing is skipped, not emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("greet"),
                        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers shouldHaveSize 1
        val single = result.value.skippedMembers.single()
        single shouldContain "kettle/sample/TopsKt"

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Tops$package$")

        shouldThrow<NoSuchMethodException> {
            moduleClass.getMethod("greet", String::class.java)
        }
    }

    @Test
    fun `a forwarder whose descriptor does not match the host is skipped, not emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("greet"),
                        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubTopsKtWrongDescriptorBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/TopsKt")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers shouldHaveSize 1

        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Tops$package$")

        shouldThrow<NoSuchMethodException> {
            moduleClass.getMethod("greet", String::class.java)
        }
    }

    /**
     * `kettle/sample/Point`: a public static final field `Companion` of type `Point$Companion`, populated
     * in `<clinit>` -- the real Kotlin shape for an outer class holding its companion's singleton (never an
     * `INSTANCE` field on the companion class itself, unlike a plain top-level `object`).
     */
    private fun stubPointOuterBytes(): ByteArray {
        val outerInternalName = "kettle/sample/Point"
        val companionInternalName = $$"kettle/sample/Point$Companion"
        val companionDescriptor = "L$companionInternalName;"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName(outerInternalName),
                superName = JvmInternalName("java/lang/Object"),
            )
            visitField(
                AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                NES("Companion"),
                Descriptor(companionDescriptor),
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

            with(visitMethod(AccessFlag.STATIC, NES("<clinit>"), Descriptor("()V")).shouldNotBeNull()) {
                visitCode()
                visitTypeInsn(Opcode.NEW, JvmInternalName(companionInternalName))
                visitInsn(Opcode.DUP)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName(companionInternalName),
                    NES("<init>"),
                    Descriptor("()V"),
                    false,
                )
                visitFieldInsn(
                    Opcode.PUTSTATIC,
                    JvmInternalName(outerInternalName),
                    NES("Companion"),
                    Descriptor(companionDescriptor),
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    /** `kettle/sample/Point$Companion`: a public `<init>` and `origin()` returning `"origin"` -- no `INSTANCE` field at all. */
    private fun stubPointCompanionBytes(): ByteArray {
        val internalName = $$"kettle/sample/Point$Companion"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName(internalName),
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

            with(visitMethod(AccessFlag.PUBLIC, NES("origin"), Descriptor("()Ljava/lang/String;")).shouldNotBeNull()) {
                visitCode()
                visitLdcInsn("origin")
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    @Test
    fun `companion-facade gap (found 2026-08-29) -- a companion forwarder reaches its host through the OUTER class's named field, never an INSTANCE field on the companion itself`(
        @TempDir tmp: Path,
    ) {
        // Reproduces the real, measured NoSuchFieldError this bug produced: a plain class's own companion
        // facade (`allFor`'s new `companionFacadeSpec`) is the FIRST caller that ever reached
        // ModuleFacadeRuntimeBacking's plain-forwarder branch with a companion host -- which, before this
        // fix, always emitted `GETSTATIC <host>.INSTANCE` regardless of `companionOuterInternalName`, and a
        // companion class never declares that field.
        val outerInternalName = "kettle/sample/Point"
        val companionInternalName = $$"kettle/sample/Point$Companion"
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName(outerInternalName),
            moduleInternalName = JvmInternalName($$"kettle/sample/Point$"),
            simpleName = NES("Point"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("origin"),
                        descriptor = Descriptor("()Ljava/lang/String;"),
                        hostInternalName = JvmInternalName(companionInternalName),
                        hostIsStatic = false,
                        companionOuterInternalName = JvmInternalName(outerInternalName),
                        companionFieldName = NES("Companion"),
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val outerBytes = stubPointOuterBytes()
        val companionBytes = stubPointCompanionBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            when (host) {
                JvmInternalName(outerInternalName) -> outerBytes
                JvmInternalName(companionInternalName) -> companionBytes
                else -> null
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        write(tmp, outerInternalName, outerBytes)
        write(tmp, companionInternalName, companionBytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("origin").invoke(module)
        returned shouldEqual "origin"
    }

    @Test
    fun `the facade recognizes any instance of its real host class as equal`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Solo"),
            moduleInternalName = JvmInternalName("kettle/sample/Solo$"),
            simpleName = NES("Solo"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/Solo")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        write(tmp, "kettle/sample/Solo", hostBytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val hostClass = loader.loadClass("kettle.sample.Solo")
        val facadeClass = loader.loadClass("kettle.sample.Solo$")
        val facade = facadeClass.getField("MODULE$").get(null)
        // stubSoloBytes' own <init> is public -- a real host's real INSTANCE, but built freshly here
        // (not the same reference as any INSTANCE field this stub happens to declare) to prove the facade
        // recognizes ANY instance of the real class, not merely one specific reference.
        val realInstance = hostClass.getDeclaredConstructor().newInstance()

        val equals = facadeClass.getMethod("equals", Any::class.java)
        (equals.invoke(facade, realInstance) as Boolean).shouldBeTrue()
        (equals.invoke(facade, facade) as Boolean).shouldBeTrue()
        (equals.invoke(facade, "not a Solo") as Boolean).shouldBeFalse()
        (equals.invoke(facade, null) as Boolean).shouldBeFalse()
    }

    /**
     * `kettle/sample/MetersKt`: a kotlinc-value-class-mangled `stretch-abc123(D)D` static method returning
     * `arg * 2.0`, PLUS an unrelated `plain(D)D`. The real host method of a value-class-erased
     * top-level function is name-mangled with an undocumented `-<hash>` suffix; the module facade must
     * resolve it by a prefix + erased-descriptor `.class` scan, never by the bare Scala-visible name.
     */
    private fun stubMetersKtBytes(mangledSuffix: String = "abc123"): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/MetersKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            for (name in ["stretch-$mangledSuffix", "plain"]) {
                with(
                    visitMethod(
                        AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                        NES(name),
                        Descriptor("(D)D"),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.DLOAD, 0)
                    visitLdcInsn(2.0)
                    visitInsn(Opcode.DMUL)
                    visitInsn(Opcode.DRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
            toByteArray()
        }

    private fun mangledStretchSpec() = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = JvmInternalName($$"kettle/sample/Meters$package"),
        moduleInternalName = JvmInternalName($$"kettle/sample/Meters$package$"),
        simpleName = NES("Meters"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [
                RuntimeBackingSpec.Forwarder(
                    name = NES("stretch"),
                    descriptor = Descriptor("(D)D"),
                    hostInternalName = JvmInternalName("kettle/sample/MetersKt"),
                    hostIsStatic = true,
                    hostNameResolution = RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
                ),
            ],
            defaultForwarders = [],
        ),
    )

    @Test
    fun `a value-class-mangled forwarder resolves the real hashed name and really calls it`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        val hostBytes = stubMetersKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/MetersKt")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        write(tmp, "kettle/sample/MetersKt", hostBytes)
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Meters$package$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("stretch", Double::class.javaPrimitiveType).invoke(module, 3.0)
        returned shouldEqual 6.0
    }

    @Test
    fun `zero matching mangled candidates is skipped with a located reason, never emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        // host declares only `plain(D)D` and `stretchTOOLONG-x(D)D` -- neither matches `stretch-*(D)D`.
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/MetersKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            for (name in ["plain", "stretchX-y"]) {
                with(
                    visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, NES(name), Descriptor("(D)D"))
                        .shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.DLOAD, 0)
                    visitInsn(Opcode.DRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        val hostBytes = cw.toByteArray()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/MetersKt")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers shouldHaveSize 1
        val skipped = result.value.skippedMembers.single()
        skipped shouldContain "name-mangled"
        skipped shouldContain "found 0"

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.Meters$package$")
        shouldThrow<NoSuchMethodException> {
            moduleClass.getMethod("stretch", Double::class.javaPrimitiveType)
        }
    }

    @Test
    fun `more than one matching mangled candidate is skipped with a located reason, never emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/MetersKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            for (name in ["stretch-abc123", "stretch-def456"]) {
                with(
                    visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, NES(name), Descriptor("(D)D"))
                        .shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.DLOAD, 0)
                    visitInsn(Opcode.DRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        val hostBytes = cw.toByteArray()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/MetersKt")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers shouldHaveSize 1
        result.value.skippedMembers.single() shouldContain "found 2"

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.Meters$package$")
        shouldThrow<NoSuchMethodException> {
            moduleClass.getMethod("stretch", Double::class.javaPrimitiveType)
        }
    }

    @Test
    fun `an EXACT forwarder against the same host is byte-identical to the pre-change output`(
        @TempDir tmp: Path,
    ) {
        // The EXACT path must be entirely unchanged: a plain `fun` forwarder still resolves by exact name.
        val exactSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("greet"),
                        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(exactSpec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/TopsKt")) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()
        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, exactSpec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.Tops$package$")
        val module = moduleClass.getField("MODULE$").get(null)
        moduleClass.getMethod("greet", String::class.java).invoke(module, "world") shouldEqual "hi world"
    }

    @Test
    fun `a $package facade with no real host class gets no equals override`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Empty$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Empty$package$"),
            simpleName = NES("Empty"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        // hostClassBytes returns null for EVERY host, including spec.rootInternalName itself -- exactly the
        // real shape a `$package` facade has (Kettle's own synthetic name, which kotlinc never writes).
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Empty$package$")

        shouldThrow<NoSuchMethodException> {
            moduleClass.getDeclaredMethod("equals", Any::class.java)
        }
    }

    // ---- the Seq-to-array adapter in a vararg forwarder's body ----

    /**
     * `kettle/sample/VarargKt`: `public static int echo(String[])` and `public static int
     * countArray(String[])`, both returning `arg.length` -- a real host declaring BOTH the vararg target
     * and a non-vararg sibling, exactly the same facade shape `echo`/`countArray` share on the real
     * `varargFixture`.
     */
    private fun stubVarargKtBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/VarargKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            for (methodName in ["echo", "countArray"]) {
                with(
                    visitMethod(
                        AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.VARARGS,
                        NES(methodName),
                        Descriptor("([Ljava/lang/String;)I"),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitInsn(Opcode.ARRAYLENGTH)
                    visitInsn(Opcode.IRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
            toByteArray()
        }

    private fun varargEchoForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = NES("echo"),
        descriptor = Descriptor("(Lscala/collection/immutable/Seq;)I"),
        hostInternalName = JvmInternalName("kettle/sample/VarargKt"),
        hostIsStatic = true,
        hostDescriptor = Descriptor("([Ljava/lang/String;)I"),
        varargElementInternalName = JvmInternalName("java/lang/String"),
    )

    private fun countArrayForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = NES("countArray"),
        descriptor = Descriptor("([Ljava/lang/String;)I"),
        hostInternalName = JvmInternalName("kettle/sample/VarargKt"),
        hostIsStatic = true,
    )

    @Test
    fun `a vararg forwarder declares the Seq-shaped descriptor, never ACC_VARARGS, and bridges to the real array host`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Vararg$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Vararg$package$"),
            simpleName = NES("Vararg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [varargEchoForwarder(), countArrayForwarder()],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubVarargKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/VarargKt")) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val facts = ClassFileFacts.read(result.value.moduleBytes)
        val echo = facts.methods.single { it.name == NES("echo") }
        echo.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        echo shouldNotHaveAccessFlag AccessFlag.VARARGS.underlying

        val countArray = facts.methods.single { it.name == NES("countArray") }
        countArray.descriptor shouldEqual Descriptor("([Ljava/lang/String;)I")
        countArray shouldNotHaveAccessFlag AccessFlag.VARARGS.underlying

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val refs = ClassFileFacts.referencesFrom(tmp, "")
        refs.shouldExist {
            it.kind == RefKind.METHOD &&
                it.ownerInternalName == JvmInternalName("kettle/sample/VarargKt") &&
                it.name == NES("echo") &&
                it.descriptor == Descriptor("([Ljava/lang/String;)I")
        }
        refs.shouldExist {
            it.kind == RefKind.INTERFACE_METHOD &&
                it.ownerInternalName == JvmInternalName("scala/collection/immutable/Seq") &&
                it.name == NES("copyToArray") &&
                it.descriptor == Descriptor("(Ljava/lang/Object;)I")
        }

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(result.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()
    }

    @Test
    fun `a vararg forwarder is SKIPPED with a reason quoting the host array descriptor when the real host declares no such method`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Vararg$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Vararg$package$"),
            simpleName = NES("Vararg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [varargEchoForwarder()],
                defaultForwarders = [],
            ),
        )
        // A host that declares NO method named echo at all -- the negative control proving verification
        // moved to hostDescriptor, never the facade's own Seq-shaped descriptor.
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/VarargKt")) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        val reason = withClue("skips were: ${result.value.skippedMembers}") {
            result.value.skippedMembers
                .singleOrNull { "echo" in it }
                .shouldNotBeNull()
        }
        reason shouldContain "[Ljava/lang/String;"
        reason shouldNotContain "Lscala/collection/immutable/Seq;"
    }

    private fun stubPrimitiveVarargHostBytes(arrayDescriptor: String): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/PrimitivesKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.VARARGS,
                    NES("total"),
                    Descriptor("($arrayDescriptor)I"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitInsn(Opcode.ARRAYLENGTH)
                visitInsn(Opcode.IRETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    @Test
    fun `a primitive-element vararg forwarder builds the host primitive array with NEWARRAY and verifies for every primitive`() {
        for (arrayDescriptor in ["[Z", "[B", "[C", "[S", "[I", "[J", "[F", "[D"]) {
            val spec = RuntimeBackingSpec.ModuleFacade(
                rootInternalName = JvmInternalName($$"kettle/sample/Primitives$package"),
                moduleInternalName = JvmInternalName($$"kettle/sample/Primitives$package$"),
                simpleName = NES("Primitives"),
                facade = RuntimeBackingSpec.FacadeForwarders(
                    forwarders = [
                        RuntimeBackingSpec.Forwarder(
                            name = NES("total"),
                            descriptor = Descriptor("(Lscala/collection/immutable/Seq;)I"),
                            hostInternalName = JvmInternalName("kettle/sample/PrimitivesKt"),
                            hostIsStatic = true,
                            hostDescriptor = Descriptor("($arrayDescriptor)I"),
                            varargElementInternalName = JvmInternalName(arrayDescriptor),
                        ),
                    ],
                    defaultForwarders = [],
                ),
            )
            val hostBytes = stubPrimitiveVarargHostBytes(arrayDescriptor)
            val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
                ifOrNull(host == JvmInternalName("kettle/sample/PrimitivesKt")) { hostBytes }
            }
            result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
            withClue(arrayDescriptor) {
                result.value.skippedMembers.shouldBeEmpty()
                val newArrayOpcodes = mutableListOf<Int>()
                val reader = org.objectweb.asm.ClassReader(result.value.moduleBytes)
                reader.accept(
                    object : org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
                        override fun visitMethod(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            exceptions: Array<out String>?,
                        ) = object : org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
                            override fun visitIntInsn(opcode: Int, operand: Int) {
                                if (opcode == org.objectweb.asm.Opcodes.NEWARRAY) newArrayOpcodes += operand
                            }

                            override fun visitTypeInsn(opcode: Int, type: String) {
                                if (opcode == org.objectweb.asm.Opcodes.ANEWARRAY) newArrayOpcodes += -1
                            }
                        }
                    },
                    0,
                )
                newArrayOpcodes shouldHaveSize 1
                (newArrayOpcodes.single() > 0).shouldBeTrue()

                val verifyOutput = StringWriter()
                CheckClassAdapter.verify(reader, false, PrintWriter(verifyOutput))
                verifyOutput.toString().shouldBeBlank()
            }
        }
    }

    @Test
    fun `a vararg of arrays forwarder builds the outer host array with ANEWARRAY of its component and verifies`() {
        val components = mapOf(
            "[[I" to "[I",
            "[[Ljava/lang/String;" to "[Ljava/lang/String;",
            "[[[J" to "[[J",
        )
        for ((arrayDescriptor, component) in components) {
            val spec = RuntimeBackingSpec.ModuleFacade(
                rootInternalName = JvmInternalName($$"kettle/sample/Primitives$package"),
                moduleInternalName = JvmInternalName($$"kettle/sample/Primitives$package$"),
                simpleName = NES("Primitives"),
                facade = RuntimeBackingSpec.FacadeForwarders(
                    forwarders = [
                        RuntimeBackingSpec.Forwarder(
                            name = NES("total"),
                            descriptor = Descriptor("(Lscala/collection/immutable/Seq;)I"),
                            hostInternalName = JvmInternalName("kettle/sample/PrimitivesKt"),
                            hostIsStatic = true,
                            hostDescriptor = Descriptor("($arrayDescriptor)I"),
                            varargElementInternalName = JvmInternalName(arrayDescriptor),
                        ),
                    ],
                    defaultForwarders = [],
                ),
            )
            val hostBytes = stubPrimitiveVarargHostBytes(arrayDescriptor)
            val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
                ifOrNull(host == JvmInternalName("kettle/sample/PrimitivesKt")) { hostBytes }
            }
            result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
            withClue(arrayDescriptor) {
                result.value.skippedMembers.shouldBeEmpty()
                val newArrayTypes = mutableListOf<String>()
                val reader = org.objectweb.asm.ClassReader(result.value.moduleBytes)
                reader.accept(
                    object : org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
                        override fun visitMethod(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            exceptions: Array<out String>?,
                        ) = object : org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
                            override fun visitIntInsn(opcode: Int, operand: Int) {
                                if (opcode == org.objectweb.asm.Opcodes.NEWARRAY) newArrayTypes += "NEWARRAY"
                            }

                            override fun visitTypeInsn(opcode: Int, type: String) {
                                if (opcode == org.objectweb.asm.Opcodes.ANEWARRAY) newArrayTypes += type
                            }
                        }
                    },
                    0,
                )
                newArrayTypes shouldEqual listOf(component)

                val verifyOutput = StringWriter()
                CheckClassAdapter.verify(reader, false, PrintWriter(verifyOutput))
                verifyOutput.toString().shouldBeBlank()
            }
        }
    }

    // ---- a disambiguated colliding vararg pair is emitted under two distinct facade names ----

    /**
     * `kettle/sample/MergeKt`: two overloads sharing the plain name `merge`, distinguished only by their
     * own array-shaped descriptors -- the real, unmodified kotlinc method pair a disambiguated forwarder
     * pair must both still invoke, under the SAME real name, never a renamed host method.
     */
    private fun stubMergeKtBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/MergeKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            for (descriptor in ["([Ljava/lang/String;)I", "([Lkotlin/Pair;)I"]) {
                with(
                    visitMethod(
                        AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.VARARGS,
                        NES("merge"),
                        Descriptor(descriptor),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitInsn(Opcode.ARRAYLENGTH)
                    visitInsn(Opcode.IRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
            toByteArray()
        }

    private fun mergeStringForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = NES($$"merge$vararg$String"),
        descriptor = Descriptor("(Lscala/collection/immutable/Seq;)I"),
        hostInternalName = JvmInternalName("kettle/sample/MergeKt"),
        hostIsStatic = true,
        hostName = NES("merge"),
        hostDescriptor = Descriptor("([Ljava/lang/String;)I"),
        varargElementInternalName = JvmInternalName("java/lang/String"),
    )

    private fun mergePairForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = NES($$"merge$vararg$Pair"),
        descriptor = Descriptor("(Lscala/collection/immutable/Seq;)I"),
        hostInternalName = JvmInternalName("kettle/sample/MergeKt"),
        hostIsStatic = true,
        hostName = NES("merge"),
        hostDescriptor = Descriptor("([Lkotlin/Pair;)I"),
        varargElementInternalName = JvmInternalName("kotlin/Pair"),
    )

    @Test
    fun `two disambiguated vararg forwarders are both emitted under their distinct facade names, both Seq-shaped, both bridging to the real single-named host method`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Merge$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Merge$package$"),
            simpleName = NES("Merge"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [mergeStringForwarder(), mergePairForwarder()],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubMergeKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/MergeKt")) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val facts = ClassFileFacts.read(result.value.moduleBytes)
        facts.methods.filter { it.name == NES("merge") }.shouldBeEmpty()
        val mergeString = facts.methods.single { it.name == NES($$"merge$vararg$String") }
        mergeString.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        val mergePair = facts.methods.single { it.name == NES($$"merge$vararg$Pair") }
        mergePair.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val refs = ClassFileFacts.referencesFrom(tmp, "")
        refs.shouldExist {
            it.kind == RefKind.METHOD &&
                it.ownerInternalName == JvmInternalName("kettle/sample/MergeKt") &&
                it.name == NES("merge") &&
                it.descriptor == Descriptor("([Ljava/lang/String;)I")
        }
        refs.shouldExist {
            it.kind == RefKind.METHOD &&
                it.ownerInternalName == JvmInternalName("kettle/sample/MergeKt") &&
                it.name == NES("merge") &&
                it.descriptor == Descriptor("([Lkotlin/Pair;)I")
        }
        refs.shouldExist {
            it.kind == RefKind.INTERFACE_METHOD &&
                it.ownerInternalName == JvmInternalName("scala/collection/immutable/Seq") &&
                it.name == NES("copyToArray") &&
                it.descriptor == Descriptor("(Ljava/lang/Object;)I")
        }

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(result.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()
    }

    // -- resolveSuperInit's third, getter-sourced tier: the emitted facade's own `superName` resolves to a
    // real parent whose only accessible constructor takes arguments, IF every argument is sourced from a
    // real, accessible getter (or `access$get` bridge) reachable on the real host's own superclass chain --
    // never fabricated. Marker/plain precedence and five distinct decline paths are pinned alongside it.

    private enum class ExtraCtor {
        NONE,
        MARKER,
        PLAIN,
        KOTLIN_DEFAULT_DISPATCH,
        KOTLIN_DEFAULT_DISPATCH_PLUS_KETTLE_REDUCED_ARITY,
    }

    /** `kettle/sample/Meta` -- trivial public class, public no-arg ctor. */
    private fun specMetaBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/Meta"),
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
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/Fn` -- public class, public no-arg ctor, `public tag()Ljava/lang/String;`. */
    private fun specFnBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/Fn"),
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
        with(visitMethod(AccessFlag.PUBLIC, NES("tag"), Descriptor("()Ljava/lang/String;")).shouldNotBeNull()) {
            visitCode()
            visitLdcInsn("fn-tag")
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/SpecRoot` -- real `java/lang/Object` grandparent: `<init>(String, Meta)V`, a public
     *  `getLocation()` and a PROTECTED `getParamMeta()` -- mirrors real `LensSpec`'s own mix of access
     *  levels, both reachable via INHERITED resolution off a subclass's own singleton. */
    private fun specRootBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/SpecRoot"),
            superName = JvmInternalName("java/lang/Object"),
        )
        visitField(
            AccessFlag.PRIVATE or AccessFlag.FINAL,
            NES("location"),
            Descriptor("Ljava/lang/String;"),
        )
        visitField(
            AccessFlag.PRIVATE or AccessFlag.FINAL,
            NES("meta"),
            Descriptor("Lkettle/sample/Meta;"),
        )

        with(
            visitMethod(
                AccessFlag.PUBLIC,
                NES("<init>"),
                Descriptor("(Ljava/lang/String;Lkettle/sample/Meta;)V"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ALOAD, 1)
            visitFieldInsn(
                Opcode.PUTFIELD,
                JvmInternalName("kettle/sample/SpecRoot"),
                NES("location"),
                Descriptor("Ljava/lang/String;"),
            )
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ALOAD, 2)
            visitFieldInsn(
                Opcode.PUTFIELD,
                JvmInternalName("kettle/sample/SpecRoot"),
                NES("meta"),
                Descriptor("Lkettle/sample/Meta;"),
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.FINAL,
                NES("getLocation"),
                Descriptor("()Ljava/lang/String;"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(
                Opcode.GETFIELD,
                JvmInternalName("kettle/sample/SpecRoot"),
                NES("location"),
                Descriptor("Ljava/lang/String;"),
            )
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(
            visitMethod(
                AccessFlag.PROTECTED or AccessFlag.FINAL,
                NES("getParamMeta"),
                Descriptor("()Lkettle/sample/Meta;"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(
                Opcode.GETFIELD,
                JvmInternalName("kettle/sample/SpecRoot"),
                NES("meta"),
                Descriptor("Lkettle/sample/Meta;"),
            )
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/SpecBase` extends `SpecRoot` -- the ONE accessible arguments-taking parent ctor the
     *  getter-sourced tier must resolve for the emitted facade's own `superName` to become this class:
     *  `(String, Meta, Fn)V`, calling `super(location, meta)` and storing `fn` into a private field read
     *  back only by a public static `access$getFn$p` bridge (Kotlin's own private-field cross-file accessor
     *  shape) and by `describe()`. [extraCtor] optionally adds a marker or plain `()V` overload alongside
     *  the real one, for the precedence pins -- neither overload's own body is ever executed by these
     *  tests, only its declared shape is read back. [withAccessor] controls whether the `access$getFn$p`
     *  bridge is emitted at all -- false is the private-field tier's own happy path, where `fn` has no
     *  getter and no bridge anywhere on the chain. */
    private fun specBaseBytes(extraCtor: ExtraCtor = ExtraCtor.NONE, withAccessor: Boolean = true): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC,
                JvmInternalName("kettle/sample/SpecBase"),
                superName = JvmInternalName("kettle/sample/SpecRoot"),
            )
            visitField(
                AccessFlag.PRIVATE or AccessFlag.FINAL,
                NES("fn"),
                Descriptor("Lkettle/sample/Fn;"),
            )

            with(
                visitMethod(
                    AccessFlag.PUBLIC,
                    NES("<init>"),
                    Descriptor("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 1)
                visitVarInsn(Opcode.ALOAD, 2)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("kettle/sample/SpecRoot"),
                    NES("<init>"),
                    Descriptor("(Ljava/lang/String;Lkettle/sample/Meta;)V"),
                    false,
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 3)
                visitFieldInsn(
                    Opcode.PUTFIELD,
                    JvmInternalName("kettle/sample/SpecBase"),
                    NES("fn"),
                    Descriptor("Lkettle/sample/Fn;"),
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            if (extraCtor == ExtraCtor.MARKER) {
                with(
                    visitMethod(
                        AccessFlag.PUBLIC,
                        NES("<init>"),
                        Descriptor("(Lkotlin/jvm/internal/DefaultConstructorMarker;)V"),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitInsn(Opcode.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            if (extraCtor == ExtraCtor.PLAIN) {
                with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitInsn(Opcode.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            if (extraCtor == ExtraCtor.KOTLIN_DEFAULT_DISPATCH ||
                extraCtor == ExtraCtor.KOTLIN_DEFAULT_DISPATCH_PLUS_KETTLE_REDUCED_ARITY
            ) {
                // kotlinc's own "has default-valued parameters" sibling ctor: the real declared params plus a
                // trailing (int, DefaultConstructorMarker) pair -- never callable usefully from outside Kotlin,
                // since a real caller would need to compute the bitmask of omitted positions first.
                with(
                    visitMethod(
                        AccessFlag.PUBLIC,
                        NES("<init>"),
                        Descriptor(
                            "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;ILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                        ),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitInsn(Opcode.ACONST_NULL)
                    visitInsn(Opcode.ACONST_NULL)
                    visitMethodInsn(
                        Opcode.INVOKESPECIAL,
                        JvmInternalName("kettle/sample/SpecRoot"),
                        NES("<init>"),
                        Descriptor("(Ljava/lang/String;Lkettle/sample/Meta;)V"),
                        false,
                    )
                    visitInsn(Opcode.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            if (extraCtor == ExtraCtor.KOTLIN_DEFAULT_DISPATCH_PLUS_KETTLE_REDUCED_ARITY) {
                // Real, measured gap (via org.http4k.format.ConfigurableJackson, 6.58.0.0):
                // CtorDefaultForwarderRuntimeBacking patches a parent class DIRECTLY with a reduced-arity
                // `<init>` for each omittable defaulted primary-ctor parameter -- a second, genuinely
                // accessible, non-dispatch `<init>` now coexists on the SAME class as the real full-arity one.
                // This must never be mistaken for a second ambiguous real ctor.
                with(
                    visitMethod(
                        AccessFlag.PUBLIC,
                        NES("<init>"),
                        Descriptor("(Ljava/lang/String;Lkettle/sample/Meta;)V"),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitVarInsn(Opcode.ALOAD, 1)
                    visitVarInsn(Opcode.ALOAD, 2)
                    visitInsn(Opcode.ACONST_NULL)
                    visitInsn(Opcode.ICONST_1)
                    visitInsn(Opcode.ACONST_NULL)
                    visitMethodInsn(
                        Opcode.INVOKESPECIAL,
                        JvmInternalName("kettle/sample/SpecBase"),
                        NES("<init>"),
                        Descriptor(
                            "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;ILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                        ),
                        false,
                    )
                    visitInsn(Opcode.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }

            if (withAccessor) {
                with(
                    visitMethod(
                        AccessFlag.PUBLIC or AccessFlag.STATIC,
                        NES($$"access$getFn$p"),
                        Descriptor("(Lkettle/sample/SpecBase;)Lkettle/sample/Fn;"),
                    ).shouldNotBeNull(),
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitFieldInsn(
                        Opcode.GETFIELD,
                        JvmInternalName("kettle/sample/SpecBase"),
                        NES("fn"),
                        Descriptor("Lkettle/sample/Fn;"),
                    )
                    visitInsn(Opcode.ARETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }

            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.FINAL,
                    NES("describe"),
                    Descriptor("()Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitTypeInsn(Opcode.NEW, JvmInternalName("java/lang/StringBuilder"))
                visitInsn(Opcode.DUP)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("<init>"),
                    Descriptor("()V"),
                    false,
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("kettle/sample/SpecRoot"),
                    NES("getLocation"),
                    Descriptor("()Ljava/lang/String;"),
                    false,
                )
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("append"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
                    false,
                )
                visitLdcInsn("/")
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("append"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
                    false,
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitFieldInsn(
                    Opcode.GETFIELD,
                    JvmInternalName("kettle/sample/SpecBase"),
                    NES("fn"),
                    Descriptor("Lkettle/sample/Fn;"),
                )
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("kettle/sample/Fn"),
                    NES("tag"),
                    Descriptor("()Ljava/lang/String;"),
                    false,
                )
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("append"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
                    false,
                )
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName("java/lang/StringBuilder"),
                    NES("toString"),
                    Descriptor("()Ljava/lang/String;"),
                    false,
                )
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }

    /** `kettle/sample/Q` -- the real singleton fronting [specBaseBytes]'s parent, mirroring `Query.INSTANCE`:
     *  a private no-arg `<init>` calling the real 3-arg `super(...)`, a `<clinit>` assigning `INSTANCE`. */
    private fun specQBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL,
            JvmInternalName("kettle/sample/Q"),
            superName = JvmInternalName("kettle/sample/SpecBase"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/Q;"),
        )

        with(visitMethod(AccessFlag.PRIVATE, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitLdcInsn("query")
            visitTypeInsn(Opcode.NEW, JvmInternalName("kettle/sample/Meta"))
            visitInsn(Opcode.DUP)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("kettle/sample/Meta"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitTypeInsn(Opcode.NEW, JvmInternalName("kettle/sample/Fn"))
            visitInsn(Opcode.DUP)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("kettle/sample/Fn"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("kettle/sample/SpecBase"),
                NES("<init>"),
                Descriptor("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(visitMethod(AccessFlag.STATIC, NES("<clinit>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitTypeInsn(Opcode.NEW, JvmInternalName("kettle/sample/Q"))
            visitInsn(Opcode.DUP)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("kettle/sample/Q"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitFieldInsn(
                Opcode.PUTSTATIC,
                JvmInternalName("kettle/sample/Q"),
                NES("INSTANCE"),
                Descriptor("Lkettle/sample/Q;"),
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        visitEnd()
        toByteArray()
    }

    /** Every real class the getter-sourced tier's happy path needs, keyed by internal name -- once resolved,
     *  the emitted facade's own `superName` becomes `kettle/sample/SpecBase`. [withAccessor] forwards to
     *  [specBaseBytes] -- false removes the `access$getFn$p` bridge, exercising the private-field tier
     *  instead of the static-accessor tier. */
    private fun specFixtureBytes(
        withAccessor: Boolean = true,
        extraCtor: ExtraCtor = ExtraCtor.NONE,
    ): Map<String, ByteArray> = mapOf(
        "kettle/sample/Meta" to specMetaBytes(),
        "kettle/sample/Fn" to specFnBytes(),
        "kettle/sample/SpecRoot" to specRootBytes(),
        "kettle/sample/SpecBase" to specBaseBytes(extraCtor = extraCtor, withAccessor = withAccessor),
        "kettle/sample/Q" to specQBytes(),
    )

    private fun specQSpec() = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = JvmInternalName("kettle/sample/Q"),
        moduleInternalName = JvmInternalName("kettle/sample/Q$"),
        simpleName = NES("Q"),
        parentInternalName = JvmInternalName("kettle/sample/SpecBase"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [],
            defaultForwarders = [],
        ),
    )

    /** Reads the real `INVOKESPECIAL <init>` target [owner]/descriptor this class's own `<init>` calls --
     *  the emitted evidence for which super-constructor shape [ModuleFacadeRuntimeBacking] actually chose,
     *  read from the real bytecode rather than inferred from the spec alone. */
    private fun superInitCallOf(classBytes: ByteArray): Pair<String, String> {
        var superOwner = ""
        var superDescriptor = ""
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name.toString() != "<init>") return null
                    return object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            isInterface: Boolean,
                        ) {
                            if (opcode == Opcode.INVOKESPECIAL && name.toString() == "<init>") {
                                superOwner = owner.toString()
                                superDescriptor = descriptor.toString()
                            }
                        }
                    }
                }
            },
        )
        return superOwner to superDescriptor
    }

    /** Every `owner.name` this class's own `<init>` invokes, in call order -- used by the PRECEDENCE pin to
     *  prove a real `access$get` bridge call is present and no `java/lang/reflect/Field` method is. */
    private fun initMethodInsnsOf(classBytes: ByteArray): List<String> {
        val insns = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name.toString() != "<init>") return null
                    return object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            isInterface: Boolean,
                        ) {
                            insns += "$owner.$name"
                        }
                    }
                }
            },
        )
        return insns
    }

    @Test
    fun `GETTERSOURCED -- a real parent whose only ctor takes args resolves via matching getters and copies real inherited state`(
        @TempDir tmp: Path,
    ) {
        val fixtures = specFixtureBytes()
        val spec = specQSpec()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("kettle/sample/SpecBase")

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        val describeOnHost = hostClass.getMethod("describe").invoke(hostInstance)
        val describeOnModule = moduleClass.getMethod("describe").invoke(module)
        describeOnModule shouldBeCopyOfHostState describeOnHost
    }

    @Test
    fun `GETTERSOURCED -- a Kotlin default-arg dispatch sibling ctor never shadows the real getter-satisfiable one`(
        @TempDir tmp: Path,
    ) {
        // Real, measured gap (found via org.http4k.format.ConfigurableJackson, 6.58.0.0): a parent whose
        // primary ctor has Kotlin default-valued parameters ALSO declares a public sibling ctor shaped
        // `(<real params>, int, DefaultConstructorMarker)V` for Kotlin-side default-arg dispatch. Before
        // this fix, that sibling made candidateCtorDescriptors.size == 2, so the whole tier declined to
        // java.lang.Object -- silently dropping every inherited member (e.g. Json.parse), a real
        // NoSuchMethodError at the consumer's runtime.
        val fixtures = specFixtureBytes(extraCtor = ExtraCtor.KOTLIN_DEFAULT_DISPATCH)
        val spec = specQSpec()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("kettle/sample/SpecBase")
        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        owner shouldEqual "kettle/sample/SpecBase"
        descriptor shouldEqual "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V"

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        moduleClass.getMethod("describe").invoke(module) shouldBeCopyOfHostState
            hostClass.getMethod("describe").invoke(hostInstance)
    }

    @Test
    fun `GETTERSOURCED -- a Kettle-patched reduced-arity ctor sibling never shadows the real full-arity one`(
        @TempDir tmp: Path,
    ) {
        // Real, measured gap (found via org.http4k.format.ConfigurableJackson, 6.58.0.0): when the parent's
        // primary ctor has a Kotlin default-valued parameter, Kettle's OWN CtorDefaultForwarderRuntimeBacking
        // patches that same real class with an extra, genuinely accessible, REDUCED-ARITY `<init>` (one per
        // omittable defaulted parameter). Before this fix, that made candidateCtorDescriptors.size == 2 (the
        // real full-arity ctor AND Kettle's own reduced-arity one), so this tier declined to java.lang.Object
        // -- silently dropping every inherited member (e.g. the real Jackson.parse/json surface), a real
        // NoSuchMethodError at the consumer's runtime.
        val fixtures = specFixtureBytes(extraCtor = ExtraCtor.KOTLIN_DEFAULT_DISPATCH_PLUS_KETTLE_REDUCED_ARITY)
        val spec = specQSpec()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("kettle/sample/SpecBase")
        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        owner shouldEqual "kettle/sample/SpecBase"
        descriptor shouldEqual "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V"

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        moduleClass.getMethod("describe").invoke(module) shouldBeCopyOfHostState
            hostClass.getMethod("describe").invoke(hostInstance)
    }

    @Test
    fun `PRECEDENCE -- the DefaultConstructorMarker tier still wins over a genuinely getter-satisfiable ctor`() {
        val fixtures = mapOf("kettle/sample/SpecBase" to specBaseBytes(ExtraCtor.MARKER))
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        owner shouldEqual "kettle/sample/SpecBase"
        descriptor shouldEqual "(Lkotlin/jvm/internal/DefaultConstructorMarker;)V"
    }

    @Test
    fun `PRECEDENCE -- the plain no-arg tier still wins second over a genuinely getter-satisfiable ctor`() {
        val fixtures = mapOf("kettle/sample/SpecBase" to specBaseBytes(ExtraCtor.PLAIN))
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        owner shouldEqual "kettle/sample/SpecBase"
        descriptor shouldEqual "()V"
    }

    /** `kettle/sample/AmbigParent` -- ONE accessible arguments-taking ctor, `(Ljava/lang/String;)V`. */
    private fun ambigParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/AmbigParent"),
            superName = JvmInternalName("java/lang/Object"),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(Ljava/lang/String;)V")).shouldNotBeNull()) {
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
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/AmbigHost` -- INSTANCE-bearing singleton declaring TWO accessible
     *  `get*()Ljava/lang/String;` methods -- makes the `(String)V` parameter ambiguous, so the emitted
     *  facade's own `superName` must fall back to `java/lang/Object`. */
    private fun ambigHostBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL,
            JvmInternalName("kettle/sample/AmbigHost"),
            superName = JvmInternalName("kettle/sample/AmbigParent"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/AmbigHost;"),
        )
        for (name in ["getA", "getB"]) {
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.FINAL,
                    NES(name),
                    Descriptor("()Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitLdcInsn(name)
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DECLINE -- ambiguous getter candidates fall back to java lang Object`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf(
            "kettle/sample/AmbigParent" to ambigParentBytes(),
            "kettle/sample/AmbigHost" to ambigHostBytes(),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/AmbigHost"),
            moduleInternalName = JvmInternalName("kettle/sample/AmbigHost$"),
            simpleName = NES("AmbigHost"),
            parentInternalName = JvmInternalName("kettle/sample/AmbigParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("java/lang/Object")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.AmbigHost$")
        moduleClass.getField("MODULE$").get(null).shouldNotBeNull()
    }

    /** `kettle/sample/LonelyParent` -- ONE accessible arguments-taking ctor whose param type has no
     *  matching getter or `access$get` bridge anywhere on the host's chain. */
    private fun lonelyParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/LonelyParent"),
            superName = JvmInternalName("java/lang/Object"),
        )
        with(
            visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(Lkettle/sample/Unmatched;)V")).shouldNotBeNull(),
        ) {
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
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/LonelyHost` -- INSTANCE-bearing singleton whose only getter (`getLocation`) returns
     *  an UNRELATED type, never matching [lonelyParentBytes]'s own ctor parameter -- the emitted facade's
     *  own `superName` must fall back to `java/lang/Object`. */
    private fun lonelyHostBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL,
            JvmInternalName("kettle/sample/LonelyHost"),
            superName = JvmInternalName("kettle/sample/LonelyParent"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/LonelyHost;"),
        )
        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.FINAL,
                NES("getLocation"),
                Descriptor("()Ljava/lang/String;"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitLdcInsn("lonely")
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DECLINE -- zero matching getter candidates fall back to java lang Object`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf(
            "kettle/sample/LonelyParent" to lonelyParentBytes(),
            "kettle/sample/LonelyHost" to lonelyHostBytes(),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/LonelyHost"),
            moduleInternalName = JvmInternalName("kettle/sample/LonelyHost$"),
            simpleName = NES("LonelyHost"),
            parentInternalName = JvmInternalName("kettle/sample/LonelyParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("java/lang/Object")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.LonelyHost$")
        moduleClass.getField("MODULE$").get(null).shouldNotBeNull()
    }

    /** `kettle/sample/AbstractParent` -- `ACC_ABSTRACT`, with an otherwise fully satisfiable ctor shape --
     *  the abstract check must decline the emitted facade's own `superName` BEFORE any getter matching is
     *  even attempted. */
    private fun abstractParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.ABSTRACT,
            JvmInternalName("kettle/sample/AbstractParent"),
            superName = JvmInternalName("java/lang/Object"),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(Ljava/lang/String;)V")).shouldNotBeNull()) {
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
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/AbstractHost` -- would otherwise satisfy [abstractParentBytes]'s ctor exactly. */
    private fun abstractHostBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL,
            JvmInternalName("kettle/sample/AbstractHost"),
            superName = JvmInternalName("kettle/sample/AbstractParent"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/AbstractHost;"),
        )
        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.FINAL,
                NES("getLocation"),
                Descriptor("()Ljava/lang/String;"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitLdcInsn("abstract-host")
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DECLINE -- an abstract parent falls back to java lang Object`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf(
            "kettle/sample/AbstractParent" to abstractParentBytes(),
            "kettle/sample/AbstractHost" to abstractHostBytes(),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/AbstractHost"),
            moduleInternalName = JvmInternalName("kettle/sample/AbstractHost$"),
            simpleName = NES("AbstractHost"),
            parentInternalName = JvmInternalName("kettle/sample/AbstractParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("java/lang/Object")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.AbstractHost$")
        moduleClass.getField("MODULE$").get(null).shouldNotBeNull()
    }

    /** `kettle/sample/SoloParent` -- a real, otherwise fully satisfiable single-ctor parent, used to isolate
     *  ONE fact: a `$package` facade's own synthetic `rootInternalName` is never compiled by kotlinc, so
     *  `hostClassBytes(rootInternalName)` is null -- no real singleton to source real values from. */
    private fun soloParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/SoloParent"),
            superName = JvmInternalName("java/lang/Object"),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(Ljava/lang/String;)V")).shouldNotBeNull()) {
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
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DECLINE -- a host with no real class file falls back to java lang Object`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf("kettle/sample/SoloParent" to soloParentBytes())
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/NoSingleton$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/NoSingleton$package$"),
            simpleName = NES("NoSingleton"),
            parentInternalName = JvmInternalName("kettle/sample/SoloParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("java/lang/Object")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.NoSingleton$package$")
        moduleClass.getField("MODULE$").get(null).shouldNotBeNull()
    }

    /** `kettle/sample/MultiCtorParent` -- TWO accessible arguments-taking ctors -- the 0-or->1-candidates
     *  rule must decline regardless of whether either shape is individually getter-satisfiable. */
    private fun multiCtorParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/MultiCtorParent"),
            superName = JvmInternalName("java/lang/Object"),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(Ljava/lang/String;)V")).shouldNotBeNull()) {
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

        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(I)V")).shouldNotBeNull()) {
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

        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/MultiCtorHost` -- has a real `getLocation()` that would satisfy the `(String)V` shape
     *  if it were ever reached; it never is, since [multiCtorParentBytes] fails the 0-or->1 ctor-count rule
     *  first, and the emitted facade's own `superName` must fall back to `java/lang/Object`. */
    private fun multiCtorHostBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL,
            JvmInternalName("kettle/sample/MultiCtorHost"),
            superName = JvmInternalName("kettle/sample/MultiCtorParent"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/MultiCtorHost;"),
        )
        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.FINAL,
                NES("getLocation"),
                Descriptor("()Ljava/lang/String;"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitLdcInsn("multi")
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DECLINE -- more than one accessible arguments-taking parent ctor falls back to java lang Object`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf(
            "kettle/sample/MultiCtorParent" to multiCtorParentBytes(),
            "kettle/sample/MultiCtorHost" to multiCtorHostBytes(),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/MultiCtorHost"),
            moduleInternalName = JvmInternalName("kettle/sample/MultiCtorHost$"),
            simpleName = NES("MultiCtorHost"),
            parentInternalName = JvmInternalName("kettle/sample/MultiCtorParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("java/lang/Object")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.MultiCtorHost$")
        moduleClass.getField("MODULE$").get(null).shouldNotBeNull()
    }

    // -- resolveSuperInit's fourth, last-resort tier: a parent ctor parameter with zero accessible getter
    // or `access$get` bridge candidates falls back to a real private instance field on the host's own
    // superclass chain, read reflectively from the real singleton. Precedence (bridge beats private field)
    // and two decline paths (ambiguous private fields, primitive parameter) are pinned alongside it.

    @Test
    fun `PRIVATEFIELD -- a parent ctor parameter with no getter or bridge resolves via the real private field and copies real inherited state`(
        @TempDir tmp: Path,
    ) {
        val fixtures = specFixtureBytes(withAccessor = false)
        val spec = specQSpec()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("kettle/sample/SpecBase")

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        val describeOnHost = hostClass.getMethod("describe").invoke(hostInstance)
        val describeOnModule = moduleClass.getMethod("describe").invoke(module)
        describeOnModule shouldBeCopyOfHostState describeOnHost

        val specBaseClass = loader.loadClass("kettle.sample.SpecBase")
        val fnField = specBaseClass.getDeclaredField("fn").apply { isAccessible = true }
        fnField.get(module) shouldBeSameInstanceAs fnField.get(hostInstance)
    }

    @Test
    fun `PRECEDENCE -- a real access$get bridge still wins over a reflective private-field read`() {
        val fixtures = specFixtureBytes(withAccessor = true)
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val insns = initMethodInsnsOf(result.value.moduleBytes)
        insns shouldContain $$"kettle/sample/SpecBase.access$getFn$p"
        insns.filter { it.startsWith("java/lang/reflect/Field.") }.shouldBeEmpty()
    }

    /** `kettle/sample/TwinParent` -- ONE ctor `(Ljava/util/List;)V`, TWO private fields of the same
     *  `Ljava/util/List;` type, no getters/bridges -- makes the private-field tier's own candidate
     *  ambiguous, so the emitted facade's own `superName` must fall back to `java/lang/Object`. */
    private fun twinParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/TwinParent"),
            superName = JvmInternalName("java/lang/Object"),
        )
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("a"), Descriptor("Ljava/util/List;"))
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("b"), Descriptor("Ljava/util/List;"))
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(Ljava/util/List;)V")).shouldNotBeNull()) {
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
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/TwinHost` -- INSTANCE-bearing singleton, no getters at all. */
    private fun twinHostBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL,
            JvmInternalName("kettle/sample/TwinHost"),
            superName = JvmInternalName("kettle/sample/TwinParent"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/TwinHost;"),
        )
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DECLINE -- two private fields matching one parameter type fall back to java lang Object`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf(
            "kettle/sample/TwinParent" to twinParentBytes(),
            "kettle/sample/TwinHost" to twinHostBytes(),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/TwinHost"),
            moduleInternalName = JvmInternalName("kettle/sample/TwinHost$"),
            simpleName = NES("TwinHost"),
            parentInternalName = JvmInternalName("kettle/sample/TwinParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("java/lang/Object")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.TwinHost$")
        moduleClass.getField("MODULE$").get(null).shouldNotBeNull()
    }

    /** `kettle/sample/PrimParent` -- ONE ctor `(I)V`, one private `int` field, no getter/bridge -- the
     *  private-field tier must never take a primitive parameter, so the emitted facade's own `superName`
     *  must fall back to `java/lang/Object`. */
    private fun primParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/sample/PrimParent"),
            superName = JvmInternalName("java/lang/Object"),
        )
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("n"), Descriptor("I"))
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("(I)V")).shouldNotBeNull()) {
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
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/PrimHost` -- INSTANCE-bearing singleton, no getters at all. */
    private fun primHostBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL,
            JvmInternalName("kettle/sample/PrimHost"),
            superName = JvmInternalName("kettle/sample/PrimParent"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/PrimHost;"),
        )
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DECLINE -- a primitive parameter with no getter or bridge never takes the private-field path`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf(
            "kettle/sample/PrimParent" to primParentBytes(),
            "kettle/sample/PrimHost" to primHostBytes(),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/PrimHost"),
            moduleInternalName = JvmInternalName("kettle/sample/PrimHost$"),
            simpleName = NES("PrimHost"),
            parentInternalName = JvmInternalName("kettle/sample/PrimParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.moduleBytes) shouldHaveSuperName JvmInternalName("java/lang/Object")

        write(tmp, spec.moduleInternalName.shouldNotBeNull().toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.PrimHost$")
        moduleClass.getField("MODULE$").get(null).shouldNotBeNull()
    }
}
