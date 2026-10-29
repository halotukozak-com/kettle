package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.RefKind
import dev.kettle.util.ifOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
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
 * [ExtensionRuntimeRoundTripTest][dev.kettle.plugin.ExtensionRuntimeRoundTripTest]'s job,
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
        URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())

    /** `kettle/sample/TopsKt`: `public static String greet(String)` returning `"hi " + arg`. */
    private fun stubTopsKtBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/TopsKt",
                null,
                "java/lang/Object",
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                    "greet",
                    "(Ljava/lang/String;)Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder")
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false)
                visitLdcInsn("hi ")
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/StringBuilder",
                    "append",
                    "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
                    false,
                )
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/StringBuilder",
                    "append",
                    "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
                    false,
                )
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/StringBuilder",
                    "toString",
                    "()Ljava/lang/String;",
                    false,
                )
                visitInsn(Opcodes.ARETURN)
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
    private fun stubTopsKtWrongDescriptorBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/TopsKt",
                null,
                "java/lang/Object",
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                    "greet",
                    "(I)Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn("wrong")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/Solo`: `public static final Solo INSTANCE`, a public `<init>`, and `hi()` returning `"hi"`. */
    private fun stubSoloBytes(): ByteArray {
        val internalName = "kettle/sample/Solo"
        val descriptor = "L$internalName;"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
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

            with(visitMethod(Opcodes.ACC_PUBLIC, "hi", "()Ljava/lang/String;", null, null)) {
                visitCode()
                visitLdcInsn("hi")
                visitInsn(Opcodes.ARETURN)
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
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/MathHost`: `public static String sum(long, double)` returning `Double.toString(a + b)`. */
    private fun stubMathHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/MathHost",
                null,
                "java/lang/Object",
                null,
            )
            with(visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "sum", "(JD)Ljava/lang/String;", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.LLOAD, 0)
                visitInsn(Opcodes.L2D)
                visitVarInsn(Opcodes.DLOAD, 2)
                visitInsn(Opcodes.DADD)
                visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Double", "toString", "(D)Ljava/lang/String;", false)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    @Test
    fun `the built module class exposes a real MODULE dollar`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Empty$package",
            moduleInternalName = $$"kettle/sample/Empty$package$",
            simpleName = "Empty",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty())

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Empty\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        assertNotNull(module)
        assertTrue(moduleClass.isInstance(module))
    }

    @Test
    fun `a static forwarder really calls the host`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "greet",
                        descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                        hostInternalName = "kettle/sample/TopsKt",
                        hostIsStatic = true,
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/TopsKt") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Tops\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val returned = moduleClass.getMethod("greet", String::class.java).invoke(module, "world")
        assertEquals("hi world", returned)
    }

    @Test
    fun `an instance forwarder reaches the host through INSTANCE`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = "kettle/sample/Solo",
            moduleInternalName = "kettle/sample/Solo\$",
            simpleName = "Solo",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "hi",
                        descriptor = "()Ljava/lang/String;",
                        hostInternalName = "kettle/sample/Solo",
                        hostIsStatic = false,
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/Solo") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/Solo", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Solo\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val returned = moduleClass.getMethod("hi").invoke(module)
        assertEquals("hi", returned)
    }

    @Test
    fun `a forwarder with long and double parameters loads the right slots`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Math$package",
            moduleInternalName = $$"kettle/sample/Math$package$",
            simpleName = "Math",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "sum",
                        descriptor = "(JD)Ljava/lang/String;",
                        hostInternalName = "kettle/sample/MathHost",
                        hostIsStatic = true,
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubMathHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/MathHost") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/MathHost", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Math\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val returned = moduleClass
            .getMethod("sum", Long::class.javaPrimitiveType, Double::class.javaPrimitiveType)
            .invoke(module, 7L, 2.5)
        // A naive slot++ (instead of slot += Type.size) would read the double's low half where the long's
        // second slot sits, producing garbage instead of 9.5.
        assertEquals("9.5", returned)
    }

    @Test
    fun `a forwarder whose host class is missing is skipped, not emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "greet",
                        descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                        hostInternalName = "kettle/sample/TopsKt",
                        hostIsStatic = true,
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")
        assertTrue(
            result.value.skippedMembers
                .single()
                .contains("kettle/sample/TopsKt"),
            "reason was: ${result.value.skippedMembers.single()}",
        )

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Tops\$package\$")

        assertThrows(NoSuchMethodException::class.java) {
            moduleClass.getMethod("greet", String::class.java)
        }
    }

    @Test
    fun `a forwarder whose descriptor does not match the host is skipped, not emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "greet",
                        descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                        hostInternalName = "kettle/sample/TopsKt",
                        hostIsStatic = true,
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubTopsKtWrongDescriptorBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/TopsKt") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Tops\$package\$")

        assertThrows(NoSuchMethodException::class.java) {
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
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                outerInternalName,
                null,
                "java/lang/Object",
                null,
            )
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
                visitFieldInsn(Opcodes.PUTSTATIC, outerInternalName, "Companion", companionDescriptor)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/Point$Companion`: a public `<init>` and `origin()` returning `"origin"` -- no `INSTANCE` field at all. */
    private fun stubPointCompanionBytes(): ByteArray {
        val internalName = $$"kettle/sample/Point$Companion"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                internalName,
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

            with(visitMethod(Opcodes.ACC_PUBLIC, "origin", "()Ljava/lang/String;", null, null)) {
                visitCode()
                visitLdcInsn("origin")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
        }
        return cw.toByteArray()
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
            rootInternalName = outerInternalName,
            moduleInternalName = $$"kettle/sample/Point$",
            simpleName = "Point",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "origin",
                        descriptor = "()Ljava/lang/String;",
                        hostInternalName = companionInternalName,
                        hostIsStatic = false,
                        companionOuterInternalName = outerInternalName,
                        companionFieldName = "Companion",
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val outerBytes = stubPointOuterBytes()
        val companionBytes = stubPointCompanionBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            when (host) {
                outerInternalName -> outerBytes
                companionInternalName -> companionBytes
                else -> null
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, outerInternalName, outerBytes)
        write(tmp, companionInternalName, companionBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Point\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val returned = moduleClass.getMethod("origin").invoke(module)
        assertEquals("origin", returned)
    }

    @Test
    fun `FIDELITY-13 -- the facade recognizes any instance of its real host class as equal`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = "kettle/sample/Solo",
            moduleInternalName = "kettle/sample/Solo\$",
            simpleName = "Solo",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/Solo") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        write(tmp, "kettle/sample/Solo", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val hostClass = loader.loadClass("kettle.sample.Solo")
        val facadeClass = loader.loadClass("kettle.sample.Solo\$")
        val facade = facadeClass.getField("MODULE\$").get(null)
        // stubSoloBytes' own <init> is public -- a real host's real INSTANCE, but built freshly here
        // (not the same reference as any INSTANCE field this stub happens to declare) to prove the facade
        // recognizes ANY instance of the real class, not merely one specific reference.
        val realInstance = hostClass.getDeclaredConstructor().newInstance()

        val equals = facadeClass.getMethod("equals", Any::class.java)
        assertTrue(equals.invoke(facade, realInstance) as Boolean, "facade.equals(a real Solo instance) should be true")
        assertTrue(equals.invoke(facade, facade) as Boolean, "facade.equals(itself) should be true")
        assertTrue(
            !(equals.invoke(facade, "not a Solo") as Boolean),
            "facade.equals(an unrelated object) should be false",
        )
        assertTrue(!(equals.invoke(facade, null) as Boolean), "facade.equals(null) should be false")
    }

    /**
     * `kettle/sample/MetersKt`: a kotlinc-value-class-mangled `stretch-abc123(D)D` static method returning
     * `arg * 2.0`, PLUS an unrelated `plain(D)D`. The real host method of a value-class-erased
     * top-level function is name-mangled with an undocumented `-<hash>` suffix; the module facade must
     * resolve it by a prefix + erased-descriptor `.class` scan, never by the bare Scala-visible name.
     */
    private fun stubMetersKtBytes(mangledSuffix: String = "abc123"): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/MetersKt",
                null,
                "java/lang/Object",
                null,
            )
            for (name in listOf("stretch-$mangledSuffix", "plain")) {
                with(
                    visitMethod(
                        Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                        name,
                        "(D)D",
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitVarInsn(Opcodes.DLOAD, 0)
                    visitLdcInsn(2.0)
                    visitInsn(Opcodes.DMUL)
                    visitInsn(Opcodes.DRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    private fun mangledStretchSpec() = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = $$"kettle/sample/Meters$package",
        moduleInternalName = $$"kettle/sample/Meters$package$",
        simpleName = "Meters",
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "stretch",
                    descriptor = "(D)D",
                    hostInternalName = "kettle/sample/MetersKt",
                    hostIsStatic = true,
                    hostNameResolution = RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
                ),
            ),
            defaultForwarders = emptyList(),
        ),
    )

    @Test
    fun `VALCLASS-01 -- a value-class-mangled forwarder resolves the real hashed name and really calls it`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        val hostBytes = stubMetersKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/MetersKt") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/MetersKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Meters\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val returned = moduleClass.getMethod("stretch", Double::class.javaPrimitiveType).invoke(module, 3.0)
        assertEquals(6.0, returned)
    }

    @Test
    fun `VALCLASS-01 -- zero matching mangled candidates is skipped with a located reason, never emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        // host declares only `plain(D)D` and `stretchTOOLONG-x(D)D` -- neither matches `stretch-*(D)D`.
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/MetersKt",
                null,
                "java/lang/Object",
                null,
            )
            for (name in listOf("plain", "stretchX-y")) {
                with(visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, name, "(D)D", null, null)) {
                    visitCode()
                    visitVarInsn(Opcodes.DLOAD, 0)
                    visitInsn(Opcodes.DRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        val hostBytes = cw.toByteArray()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/MetersKt") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")
        assertTrue(
            result.value.skippedMembers
                .single()
                .contains("name-mangled") &&
                result.value.skippedMembers
                    .single()
                    .contains("found 0"),
        )

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.Meters\$package\$")
        assertThrows(NoSuchMethodException::class.java) {
            moduleClass.getMethod("stretch", Double::class.javaPrimitiveType)
        }
    }

    @Test
    fun `VALCLASS-01 -- more than one matching mangled candidate is skipped with a located reason, never emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/MetersKt",
                null,
                "java/lang/Object",
                null,
            )
            for (name in listOf("stretch-abc123", "stretch-def456")) {
                with(visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, name, "(D)D", null, null)) {
                    visitCode()
                    visitVarInsn(Opcodes.DLOAD, 0)
                    visitInsn(Opcodes.DRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        val hostBytes = cw.toByteArray()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/MetersKt") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")
        assertTrue(
            result.value.skippedMembers
                .single()
                .contains("found 2"),
        )

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.Meters\$package\$")
        assertThrows(NoSuchMethodException::class.java) {
            moduleClass.getMethod("stretch", Double::class.javaPrimitiveType)
        }
    }

    @Test
    fun `VALCLASS-01 -- an EXACT forwarder against the same host is byte-identical to the pre-change output`(
        @TempDir tmp: Path,
    ) {
        // The EXACT path must be entirely unchanged: a plain `fun` forwarder still resolves by exact name.
        val exactSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(
                    RuntimeBackingSpec.Forwarder(
                        name = "greet",
                        descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                        hostInternalName = "kettle/sample/TopsKt",
                        hostIsStatic = true,
                    ),
                ),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(exactSpec) { host ->
            ifOrNull(host == "kettle/sample/TopsKt") {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")
        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, exactSpec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.Tops\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        assertEquals("hi world", moduleClass.getMethod("greet", String::class.java).invoke(module, "world"))
    }

    @Test
    fun `FIDELITY-13 -- a $package facade with no real host class gets no equals override`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Empty$package",
            moduleInternalName = $$"kettle/sample/Empty$package$",
            simpleName = "Empty",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        // hostClassBytes returns null for EVERY host, including spec.rootInternalName itself -- exactly the
        // real shape a `$package` facade has (Kettle's own synthetic name, which kotlinc never writes).
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Empty\$package\$")

        assertThrows(NoSuchMethodException::class.java) {
            moduleClass.getDeclaredMethod("equals", Any::class.java)
        }
    }

    // ---- Plan 40-05: the Seq-to-array adapter in a vararg forwarder's body ----

    /**
     * `kettle/sample/VarargKt`: `public static int echo(String[])` and `public static int
     * countArray(String[])`, both returning `arg.length` -- a real host declaring BOTH the vararg target
     * and a non-vararg sibling, exactly the same facade shape `echo`/`countArray` share on the real
     * `varargFixture`.
     */
    private fun stubVarargKtBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/VarargKt",
                null,
                "java/lang/Object",
                null,
            )
            for (methodName in listOf("echo", "countArray")) {
                with(
                    visitMethod(
                        Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_VARARGS,
                        methodName,
                        "([Ljava/lang/String;)I",
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitInsn(Opcodes.ARRAYLENGTH)
                    visitInsn(Opcodes.IRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    private fun varargEchoForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = "echo",
        descriptor = "(Lscala/collection/immutable/Seq;)I",
        hostInternalName = "kettle/sample/VarargKt",
        hostIsStatic = true,
        hostDescriptor = "([Ljava/lang/String;)I",
        varargElementInternalName = "java/lang/String",
    )

    private fun countArrayForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = "countArray",
        descriptor = "([Ljava/lang/String;)I",
        hostInternalName = "kettle/sample/VarargKt",
        hostIsStatic = true,
    )

    @Test
    fun `a vararg forwarder declares the Seq-shaped descriptor, never ACC_VARARGS, and bridges to the real array host`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Vararg$package",
            moduleInternalName = $$"kettle/sample/Vararg$package$",
            simpleName = "Vararg",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(varargEchoForwarder(), countArrayForwarder()),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubVarargKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/VarargKt") { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val facts = ClassFileFacts.read(result.value.moduleBytes)
        val echo = facts.methods.single { it.name == "echo" }
        assertEquals("(Lscala/collection/immutable/Seq;)I", echo.descriptor)
        assertEquals(0, echo.access and Opcodes.ACC_VARARGS, "ACC_VARARGS must never be set on the facade forwarder")

        val countArray = facts.methods.single { it.name == "countArray" }
        assertEquals("([Ljava/lang/String;)I", countArray.descriptor, "the non-vararg sibling is unchanged")
        assertEquals(0, countArray.access and Opcodes.ACC_VARARGS)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val refs = ClassFileFacts.referencesFrom(tmp, "")
        assertTrue(
            refs.any {
                it.kind == RefKind.METHOD && it.ownerInternalName == "kettle/sample/VarargKt" &&
                    it.name == "echo" && it.descriptor == "([Ljava/lang/String;)I"
            },
            "refs was: $refs",
        )
        assertTrue(
            refs.any {
                it.kind == RefKind.INTERFACE_METHOD && it.ownerInternalName == "scala/collection/immutable/Seq" &&
                    it.name == "copyToArray" && it.descriptor == "(Ljava/lang/Object;)I"
            },
            "refs was: $refs",
        )

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(ClassReader(result.value.moduleBytes), false, PrintWriter(verifyOutput))
        assertTrue(verifyOutput.toString().isBlank(), "CheckClassAdapter output was: $verifyOutput")
    }

    @Test
    fun `a vararg forwarder is SKIPPED with a reason quoting the host array descriptor when the real host declares no such method`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Vararg$package",
            moduleInternalName = $$"kettle/sample/Vararg$package$",
            simpleName = "Vararg",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(varargEchoForwarder()),
                defaultForwarders = emptyList(),
            ),
        )
        // A host that declares NO method named echo at all -- the negative control proving verification
        // moved to hostDescriptor, never the facade's own Seq-shaped descriptor.
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/VarargKt") { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        val reason = result.value.skippedMembers.singleOrNull { it.contains("echo") }
        assertNotNull(reason, "skips were: ${result.value.skippedMembers}")
        assertTrue(reason!!.contains("[Ljava/lang/String;"), "reason was: $reason")
        assertFalse(
            reason.contains("Lscala/collection/immutable/Seq;"),
            "the skip reason must name the HOST descriptor, not the facade's Seq-shaped one -- reason was: $reason",
        )
    }

    // ---- Plan 40-10: a disambiguated colliding vararg pair is emitted under two distinct facade names ----

    /**
     * `kettle/sample/MergeKt`: two overloads sharing the plain name `merge`, distinguished only by their
     * own array-shaped descriptors -- the real, unmodified kotlinc method pair a disambiguated forwarder
     * pair must both still invoke, under the SAME real name, never a renamed host method.
     */
    private fun stubMergeKtBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/MergeKt",
                null,
                "java/lang/Object",
                null,
            )
            for (descriptor in listOf("([Ljava/lang/String;)I", "([Lkotlin/Pair;)I")) {
                with(
                    visitMethod(
                        Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_VARARGS,
                        "merge",
                        descriptor,
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitInsn(Opcodes.ARRAYLENGTH)
                    visitInsn(Opcodes.IRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    private fun mergeStringForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = "merge\$vararg\$String",
        descriptor = "(Lscala/collection/immutable/Seq;)I",
        hostInternalName = "kettle/sample/MergeKt",
        hostIsStatic = true,
        hostName = "merge",
        hostDescriptor = "([Ljava/lang/String;)I",
        varargElementInternalName = "java/lang/String",
    )

    private fun mergePairForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = "merge\$vararg\$Pair",
        descriptor = "(Lscala/collection/immutable/Seq;)I",
        hostInternalName = "kettle/sample/MergeKt",
        hostIsStatic = true,
        hostName = "merge",
        hostDescriptor = "([Lkotlin/Pair;)I",
        varargElementInternalName = "kotlin/Pair",
    )

    @Test
    fun `two disambiguated vararg forwarders are both emitted under their distinct facade names, both Seq-shaped, both bridging to the real single-named host method`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/Merge$package",
            moduleInternalName = $$"kettle/sample/Merge$package$",
            simpleName = "Merge",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = listOf(mergeStringForwarder(), mergePairForwarder()),
                defaultForwarders = emptyList(),
            ),
        )
        val hostBytes = stubMergeKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/MergeKt") { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val facts = ClassFileFacts.read(result.value.moduleBytes)
        assertTrue(
            facts.methods.none { it.name == "merge" },
            "the facade must never declare a bare, ambiguous 'merge' -- methods were: ${facts.methods.map { it.name }}",
        )
        val mergeString = facts.methods.single { it.name == "merge\$vararg\$String" }
        assertEquals("(Lscala/collection/immutable/Seq;)I", mergeString.descriptor)
        val mergePair = facts.methods.single { it.name == "merge\$vararg\$Pair" }
        assertEquals("(Lscala/collection/immutable/Seq;)I", mergePair.descriptor)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val refs = ClassFileFacts.referencesFrom(tmp, "")
        assertTrue(
            refs.any {
                it.kind == RefKind.METHOD && it.ownerInternalName == "kettle/sample/MergeKt" &&
                    it.name == "merge" && it.descriptor == "([Ljava/lang/String;)I"
            },
            "refs was: $refs",
        )
        assertTrue(
            refs.any {
                it.kind == RefKind.METHOD && it.ownerInternalName == "kettle/sample/MergeKt" &&
                    it.name == "merge" && it.descriptor == "([Lkotlin/Pair;)I"
            },
            "refs was: $refs",
        )
        assertTrue(
            refs.any {
                it.kind == RefKind.INTERFACE_METHOD && it.ownerInternalName == "scala/collection/immutable/Seq" &&
                    it.name == "copyToArray" && it.descriptor == "(Ljava/lang/Object;)I"
            },
            "both forwarders must bridge Seq -> Array themselves -- refs was: $refs",
        )

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(ClassReader(result.value.moduleBytes), false, PrintWriter(verifyOutput))
        assertTrue(verifyOutput.toString().isBlank(), "CheckClassAdapter output was: $verifyOutput")
    }

    // -- resolveSuperInit's third, getter-sourced tier: the emitted facade's own `superName` resolves to a
    // real parent whose only accessible constructor takes arguments, IF every argument is sourced from a
    // real, accessible getter (or `access$get` bridge) reachable on the real host's own superclass chain --
    // never fabricated. Marker/plain precedence and five distinct decline paths are pinned alongside it.

    private enum class ExtraCtor { NONE, MARKER, PLAIN, KOTLIN_DEFAULT_DISPATCH, KOTLIN_DEFAULT_DISPATCH_PLUS_KETTLE_REDUCED_ARITY }

    /** `kettle/sample/Meta` -- trivial public class, public no-arg ctor. */
    private fun specMetaBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/Meta", null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/Fn` -- public class, public no-arg ctor, `public tag()Ljava/lang/String;`. */
    private fun specFnBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/Fn", null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            with(visitMethod(Opcodes.ACC_PUBLIC, "tag", "()Ljava/lang/String;", null, null)) {
                visitCode()
                visitLdcInsn("fn-tag")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/SpecRoot` -- real `java/lang/Object` grandparent: `<init>(String, Meta)V`, a public
     *  `getLocation()` and a PROTECTED `getParamMeta()` -- mirrors real `LensSpec`'s own mix of access
     *  levels, both reachable via INHERITED resolution off a subclass's own singleton. */
    private fun specRootBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/SpecRoot", null, "java/lang/Object", null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "location", "Ljava/lang/String;", null, null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "meta", "Lkettle/sample/Meta;", null, null)

            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC,
                    "<init>",
                    "(Ljava/lang/String;Lkettle/sample/Meta;)V",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/SpecRoot", "location", "Ljava/lang/String;")
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 2)
                visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/SpecRoot", "meta", "Lkettle/sample/Meta;")
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                    "getLocation",
                    "()Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/SpecRoot", "location", "Ljava/lang/String;")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    Opcodes.ACC_PROTECTED or Opcodes.ACC_FINAL,
                    "getParamMeta",
                    "()Lkettle/sample/Meta;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/SpecRoot", "meta", "Lkettle/sample/Meta;")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
        }
        return cw.toByteArray()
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
    private fun specBaseBytes(extraCtor: ExtraCtor = ExtraCtor.NONE, withAccessor: Boolean = true): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/SpecBase", null, "kettle/sample/SpecRoot", null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "fn", "Lkettle/sample/Fn;", null, null)

            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC,
                    "<init>",
                    "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitVarInsn(Opcodes.ALOAD, 2)
                visitMethodInsn(
                    Opcodes.INVOKESPECIAL,
                    "kettle/sample/SpecRoot",
                    "<init>",
                    "(Ljava/lang/String;Lkettle/sample/Meta;)V",
                    false,
                )
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 3)
                visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/SpecBase", "fn", "Lkettle/sample/Fn;")
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            if (extraCtor == ExtraCtor.MARKER) {
                with(
                    visitMethod(
                        Opcodes.ACC_PUBLIC,
                        "<init>",
                        "(Lkotlin/jvm/internal/DefaultConstructorMarker;)V",
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitInsn(Opcodes.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            if (extraCtor == ExtraCtor.PLAIN) {
                with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitInsn(Opcodes.RETURN)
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
                        Opcodes.ACC_PUBLIC,
                        "<init>",
                        "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;ILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitInsn(Opcodes.ACONST_NULL)
                    visitInsn(Opcodes.ACONST_NULL)
                    visitMethodInsn(
                        Opcodes.INVOKESPECIAL,
                        "kettle/sample/SpecRoot",
                        "<init>",
                        "(Ljava/lang/String;Lkettle/sample/Meta;)V",
                        false,
                    )
                    visitInsn(Opcodes.RETURN)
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
                        Opcodes.ACC_PUBLIC,
                        "<init>",
                        "(Ljava/lang/String;Lkettle/sample/Meta;)V",
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitVarInsn(Opcodes.ALOAD, 1)
                    visitVarInsn(Opcodes.ALOAD, 2)
                    visitInsn(Opcodes.ACONST_NULL)
                    visitInsn(Opcodes.ICONST_1)
                    visitInsn(Opcodes.ACONST_NULL)
                    visitMethodInsn(
                        Opcodes.INVOKESPECIAL,
                        "kettle/sample/SpecBase",
                        "<init>",
                        "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;ILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                        false,
                    )
                    visitInsn(Opcodes.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }

            if (withAccessor) {
                with(
                    visitMethod(
                        Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                        "access\$getFn\$p",
                        "(Lkettle/sample/SpecBase;)Lkettle/sample/Fn;",
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/SpecBase", "fn", "Lkettle/sample/Fn;")
                    visitInsn(Opcodes.ARETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }

            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                    "describe",
                    "()Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder")
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "kettle/sample/SpecRoot",
                    "getLocation",
                    "()Ljava/lang/String;",
                    false,
                )
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/StringBuilder",
                    "append",
                    "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
                    false,
                )
                visitLdcInsn("/")
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/StringBuilder",
                    "append",
                    "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
                    false,
                )
                visitVarInsn(Opcodes.ALOAD, 0)
                visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/SpecBase", "fn", "Lkettle/sample/Fn;")
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, "kettle/sample/Fn", "tag", "()Ljava/lang/String;", false)
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/StringBuilder",
                    "append",
                    "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
                    false,
                )
                visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/StringBuilder",
                    "toString",
                    "()Ljava/lang/String;",
                    false,
                )
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/Q` -- the real singleton fronting [specBaseBytes]'s parent, mirroring `Query.INSTANCE`:
     *  a private no-arg `<init>` calling the real 3-arg `super(...)`, a `<clinit>` assigning `INSTANCE`. */
    private fun specQBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                "kettle/sample/Q",
                null,
                "kettle/sample/SpecBase",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "Lkettle/sample/Q;",
                null,
                null,
            )

            with(visitMethod(Opcodes.ACC_PRIVATE, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitLdcInsn("query")
                visitTypeInsn(Opcodes.NEW, "kettle/sample/Meta")
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "kettle/sample/Meta", "<init>", "()V", false)
                visitTypeInsn(Opcodes.NEW, "kettle/sample/Fn")
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "kettle/sample/Fn", "<init>", "()V", false)
                visitMethodInsn(
                    Opcodes.INVOKESPECIAL,
                    "kettle/sample/SpecBase",
                    "<init>",
                    "(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V",
                    false,
                )
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
                visitCode()
                visitTypeInsn(Opcodes.NEW, "kettle/sample/Q")
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "kettle/sample/Q", "<init>", "()V", false)
                visitFieldInsn(Opcodes.PUTSTATIC, "kettle/sample/Q", "INSTANCE", "Lkettle/sample/Q;")
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
        }
        return cw.toByteArray()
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
        rootInternalName = "kettle/sample/Q",
        moduleInternalName = "kettle/sample/Q\$",
        simpleName = "Q",
        parentInternalName = "kettle/sample/SpecBase",
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = emptyList(),
            defaultForwarders = emptyList(),
        ),
    )

    /** Reads the real `INVOKESPECIAL <init>` target [owner]/descriptor this class's own `<init>` calls --
     *  the emitted evidence for which super-constructor shape [ModuleFacadeRuntimeBacking] actually chose,
     *  read from the real bytecode rather than inferred from the spec alone. */
    private fun superInitCallOf(classBytes: ByteArray): Pair<String, String> {
        var owner = ""
        var descriptor = ""
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    desc: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name != "<init>") return null
                    return object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Int,
                            insnOwner: String,
                            insnName: String,
                            insnDescriptor: String,
                            isInterface: Boolean,
                        ) {
                            if (opcode == Opcodes.INVOKESPECIAL && insnName == "<init>") {
                                owner = insnOwner
                                descriptor = insnDescriptor
                            }
                        }
                    }
                }
            },
            0,
        )
        return owner to descriptor
    }

    /** Every `owner.name` this class's own `<init>` invokes, in call order -- used by the PRECEDENCE pin to
     *  prove a real `access$get` bridge call is present and no `java/lang/reflect/Field` method is. */
    private fun initMethodInsnsOf(classBytes: ByteArray): List<String> {
        val insns = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    desc: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name != "<init>") return null
                    return object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Int,
                            insnOwner: String,
                            insnName: String,
                            insnDescriptor: String,
                            isInterface: Boolean,
                        ) {
                            insns += "$insnOwner.$insnName"
                        }
                    }
                }
            },
            0,
        )
        return insns
    }

    @Test
    fun `GETTERSOURCED -- a real parent whose only ctor takes args resolves via matching getters and copies real inherited state`(
        @TempDir tmp: Path,
    ) {
        val fixtures = specFixtureBytes()
        val spec = specQSpec()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        val describeOnHost = hostClass.getMethod("describe").invoke(hostInstance)
        val describeOnModule = moduleClass.getMethod("describe").invoke(module)
        assertEquals(
            describeOnHost,
            describeOnModule,
            "the facade's inherited state must be a real copy of the real singleton's, not a fabricated value",
        )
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
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)
        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V", descriptor)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        assertEquals(
            hostClass.getMethod("describe").invoke(hostInstance),
            moduleClass.getMethod("describe").invoke(module),
            "the facade's inherited state must be a real copy of the real singleton's, not a fabricated value",
        )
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
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)
        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V", descriptor)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        assertEquals(
            hostClass.getMethod("describe").invoke(hostInstance),
            moduleClass.getMethod("describe").invoke(module),
            "the facade's inherited state must be a real copy of the real singleton's, not a fabricated value",
        )
    }

    @Test
    fun `PRECEDENCE -- the DefaultConstructorMarker tier still wins over a genuinely getter-satisfiable ctor`() {
        val fixtures = mapOf("kettle/sample/SpecBase" to specBaseBytes(ExtraCtor.MARKER))
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("(Lkotlin/jvm/internal/DefaultConstructorMarker;)V", descriptor)
    }

    @Test
    fun `PRECEDENCE -- the plain no-arg tier still wins second over a genuinely getter-satisfiable ctor`() {
        val fixtures = mapOf("kettle/sample/SpecBase" to specBaseBytes(ExtraCtor.PLAIN))
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("()V", descriptor)
    }

    /** `kettle/sample/AmbigParent` -- ONE accessible arguments-taking ctor, `(Ljava/lang/String;)V`. */
    private fun ambigParentBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/AmbigParent", null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/String;)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/AmbigHost` -- INSTANCE-bearing singleton declaring TWO accessible
     *  `get*()Ljava/lang/String;` methods -- makes the `(String)V` parameter ambiguous, so the emitted
     *  facade's own `superName` must fall back to `java/lang/Object`. */
    private fun ambigHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                "kettle/sample/AmbigHost",
                null,
                "kettle/sample/AmbigParent",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "Lkettle/sample/AmbigHost;",
                null,
                null,
            )
            for (name in listOf("getA", "getB")) {
                with(
                    visitMethod(
                        Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                        name,
                        "()Ljava/lang/String;",
                        null,
                        null,
                    ),
                ) {
                    visitCode()
                    visitLdcInsn(name)
                    visitInsn(Opcodes.ARETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
        }
        return cw.toByteArray()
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
            rootInternalName = "kettle/sample/AmbigHost",
            moduleInternalName = "kettle/sample/AmbigHost\$",
            simpleName = "AmbigHost",
            parentInternalName = "kettle/sample/AmbigParent",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.AmbigHost\$")
        assertNotNull(moduleClass.getField("MODULE\$").get(null))
    }

    /** `kettle/sample/LonelyParent` -- ONE accessible arguments-taking ctor whose param type has no
     *  matching getter or `access$get` bridge anywhere on the host's chain. */
    private fun lonelyParentBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/LonelyParent", null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Lkettle/sample/Unmatched;)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/LonelyHost` -- INSTANCE-bearing singleton whose only getter (`getLocation`) returns
     *  an UNRELATED type, never matching [lonelyParentBytes]'s own ctor parameter -- the emitted facade's
     *  own `superName` must fall back to `java/lang/Object`. */
    private fun lonelyHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                "kettle/sample/LonelyHost",
                null,
                "kettle/sample/LonelyParent",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "Lkettle/sample/LonelyHost;",
                null,
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                    "getLocation",
                    "()Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn("lonely")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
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
            rootInternalName = "kettle/sample/LonelyHost",
            moduleInternalName = "kettle/sample/LonelyHost\$",
            simpleName = "LonelyHost",
            parentInternalName = "kettle/sample/LonelyParent",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.LonelyHost\$")
        assertNotNull(moduleClass.getField("MODULE\$").get(null))
    }

    /** `kettle/sample/AbstractParent` -- `ACC_ABSTRACT`, with an otherwise fully satisfiable ctor shape --
     *  the abstract check must decline the emitted facade's own `superName` BEFORE any getter matching is
     *  even attempted. */
    private fun abstractParentBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
                "kettle/sample/AbstractParent",
                null,
                "java/lang/Object",
                null,
            )
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/String;)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/AbstractHost` -- would otherwise satisfy [abstractParentBytes]'s ctor exactly. */
    private fun abstractHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                "kettle/sample/AbstractHost",
                null,
                "kettle/sample/AbstractParent",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "Lkettle/sample/AbstractHost;",
                null,
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                    "getLocation",
                    "()Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn("abstract-host")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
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
            rootInternalName = "kettle/sample/AbstractHost",
            moduleInternalName = "kettle/sample/AbstractHost\$",
            simpleName = "AbstractHost",
            parentInternalName = "kettle/sample/AbstractParent",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.AbstractHost\$")
        assertNotNull(moduleClass.getField("MODULE\$").get(null))
    }

    /** `kettle/sample/SoloParent` -- a real, otherwise fully satisfiable single-ctor parent, used to isolate
     *  ONE fact: a `$package` facade's own synthetic `rootInternalName` is never compiled by kotlinc, so
     *  `hostClassBytes(rootInternalName)` is null -- no real singleton to source real values from. */
    private fun soloParentBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/SoloParent", null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/String;)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    @Test
    fun `DECLINE -- a host with no real class file falls back to java lang Object`(
        @TempDir tmp: Path,
    ) {
        val fixtures = mapOf("kettle/sample/SoloParent" to soloParentBytes())
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = $$"kettle/sample/NoSingleton$package",
            moduleInternalName = $$"kettle/sample/NoSingleton$package$",
            simpleName = "NoSingleton",
            parentInternalName = "kettle/sample/SoloParent",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.NoSingleton\$package\$")
        assertNotNull(moduleClass.getField("MODULE\$").get(null))
    }

    /** `kettle/sample/MultiCtorParent` -- TWO accessible arguments-taking ctors -- the 0-or->1-candidates
     *  rule must decline regardless of whether either shape is individually getter-satisfiable. */
    private fun multiCtorParentBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/MultiCtorParent", null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/String;)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/MultiCtorHost` -- has a real `getLocation()` that would satisfy the `(String)V` shape
     *  if it were ever reached; it never is, since [multiCtorParentBytes] fails the 0-or->1 ctor-count rule
     *  first, and the emitted facade's own `superName` must fall back to `java/lang/Object`. */
    private fun multiCtorHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                "kettle/sample/MultiCtorHost",
                null,
                "kettle/sample/MultiCtorParent",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "Lkettle/sample/MultiCtorHost;",
                null,
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                    "getLocation",
                    "()Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn("multi")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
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
            rootInternalName = "kettle/sample/MultiCtorHost",
            moduleInternalName = "kettle/sample/MultiCtorHost\$",
            simpleName = "MultiCtorHost",
            parentInternalName = "kettle/sample/MultiCtorParent",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.MultiCtorHost\$")
        assertNotNull(moduleClass.getField("MODULE\$").get(null))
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
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        val hostClass = loader.loadClass("kettle.sample.Q")
        val hostInstance = hostClass.getField("INSTANCE").get(null)
        val describeOnHost = hostClass.getMethod("describe").invoke(hostInstance)
        val describeOnModule = moduleClass.getMethod("describe").invoke(module)
        assertEquals(
            describeOnHost,
            describeOnModule,
            "the facade's inherited state must be a real copy of the real singleton's, not a fabricated value",
        )

        val specBaseClass = loader.loadClass("kettle.sample.SpecBase")
        val fnField = specBaseClass.getDeclaredField("fn").apply { isAccessible = true }
        assertSame(
            fnField.get(hostInstance),
            fnField.get(module),
            "the private-field tier must copy the real singleton's own field value by reference, never fabricate one",
        )
    }

    @Test
    fun `PRECEDENCE -- a real access$get bridge still wins over a reflective private-field read`() {
        val fixtures = specFixtureBytes(withAccessor = true)
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = initMethodInsnsOf(result.value.moduleBytes)
        assertTrue(
            "kettle/sample/SpecBase.access\$getFn\$p" in insns,
            "expected the access\$getFn\$p bridge call, got $insns",
        )
        assertTrue(
            insns.none { it.startsWith("java/lang/reflect/Field.") },
            "the bridge must win over a reflective private-field read, got $insns",
        )
    }

    /** `kettle/sample/TwinParent` -- ONE ctor `(Ljava/util/List;)V`, TWO private fields of the same
     *  `Ljava/util/List;` type, no getters/bridges -- makes the private-field tier's own candidate
     *  ambiguous, so the emitted facade's own `superName` must fall back to `java/lang/Object`. */
    private fun twinParentBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/TwinParent", null, "java/lang/Object", null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "a", "Ljava/util/List;", null, null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "b", "Ljava/util/List;", null, null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/util/List;)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/TwinHost` -- INSTANCE-bearing singleton, no getters at all. */
    private fun twinHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                "kettle/sample/TwinHost",
                null,
                "kettle/sample/TwinParent",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "Lkettle/sample/TwinHost;",
                null,
                null,
            )
            visitEnd()
        }
        return cw.toByteArray()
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
            rootInternalName = "kettle/sample/TwinHost",
            moduleInternalName = "kettle/sample/TwinHost\$",
            simpleName = "TwinHost",
            parentInternalName = "kettle/sample/TwinParent",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.TwinHost\$")
        assertNotNull(moduleClass.getField("MODULE\$").get(null))
    }

    /** `kettle/sample/PrimParent` -- ONE ctor `(I)V`, one private `int` field, no getter/bridge -- the
     *  private-field tier must never take a primitive parameter, so the emitted facade's own `superName`
     *  must fall back to `java/lang/Object`. */
    private fun primParentBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/PrimParent", null, "java/lang/Object", null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "n", "I", null, null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        return cw.toByteArray()
    }

    /** `kettle/sample/PrimHost` -- INSTANCE-bearing singleton, no getters at all. */
    private fun primHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
                "kettle/sample/PrimHost",
                null,
                "kettle/sample/PrimParent",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "INSTANCE",
                "Lkettle/sample/PrimHost;",
                null,
                null,
            )
            visitEnd()
        }
        return cw.toByteArray()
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
            rootInternalName = "kettle/sample/PrimHost",
            moduleInternalName = "kettle/sample/PrimHost\$",
            simpleName = "PrimHost",
            parentInternalName = "kettle/sample/PrimParent",
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = emptyList(),
                defaultForwarders = emptyList(),
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.PrimHost\$")
        assertNotNull(moduleClass.getField("MODULE\$").get(null))
    }
}
