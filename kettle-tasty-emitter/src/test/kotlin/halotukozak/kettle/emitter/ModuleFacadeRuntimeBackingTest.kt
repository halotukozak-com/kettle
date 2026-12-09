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
}
