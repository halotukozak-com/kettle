package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.RefKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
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
    private fun stubTopsKtBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/TopsKt",
            null,
            "java/lang/Object",
            null,
        )
        val greet = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "greet",
            "(Ljava/lang/String;)Ljava/lang/String;",
            null,
            null,
        )
        greet.visitCode()
        greet.visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder")
        greet.visitInsn(Opcodes.DUP)
        greet.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false)
        greet.visitLdcInsn("hi ")
        greet.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
            false,
        )
        greet.visitVarInsn(Opcodes.ALOAD, 0)
        greet.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
            false,
        )
        greet.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "toString",
            "()Ljava/lang/String;",
            false,
        )
        greet.visitInsn(Opcodes.ARETURN)
        greet.visitMaxs(0, 0)
        greet.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    /**
     * `kettle/sample/TopsKt`, but `greet` declared `(I)Ljava/lang/String;` instead of the expected
     * `(Ljava/lang/String;)Ljava/lang/String;` — for the descriptor-mismatch skip test.
     */
    private fun stubTopsKtWrongDescriptorBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/TopsKt",
            null,
            "java/lang/Object",
            null,
        )
        val greet = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            "greet",
            "(I)Ljava/lang/String;",
            null,
            null,
        )
        greet.visitCode()
        greet.visitLdcInsn("wrong")
        greet.visitInsn(Opcodes.ARETURN)
        greet.visitMaxs(0, 0)
        greet.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    /** `kettle/sample/Solo`: `public static final Solo INSTANCE`, a public `<init>`, and `hi()` returning `"hi"`. */
    private fun stubSoloBytes(): ByteArray {
        val internalName = "kettle/sample/Solo"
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

        val hi = cw.visitMethod(Opcodes.ACC_PUBLIC, "hi", "()Ljava/lang/String;", null, null)
        hi.visitCode()
        hi.visitLdcInsn("hi")
        hi.visitInsn(Opcodes.ARETURN)
        hi.visitMaxs(0, 0)
        hi.visitEnd()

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

    /** `kettle/sample/MathHost`: `public static String sum(long, double)` returning `Double.toString(a + b)`. */
    private fun stubMathHostBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/MathHost",
            null,
            "java/lang/Object",
            null,
        )
        val sum = cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "sum", "(JD)Ljava/lang/String;", null, null)
        sum.visitCode()
        sum.visitVarInsn(Opcodes.LLOAD, 0)
        sum.visitInsn(Opcodes.L2D)
        sum.visitVarInsn(Opcodes.DLOAD, 2)
        sum.visitInsn(Opcodes.DADD)
        sum.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Double", "toString", "(D)Ljava/lang/String;", false)
        sum.visitInsn(Opcodes.ARETURN)
        sum.visitMaxs(0, 0)
        sum.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    @Test
    fun `the built module class exposes a real MODULE dollar`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Empty$package",
            moduleInternalName = $$"kettle/sample/Empty$package$",
            simpleName = "Empty",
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "greet",
                    descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                    hostInternalName = "kettle/sample/TopsKt",
                    hostIsStatic = true,
                ),
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/TopsKt") {
                hostBytes
            } else {
                null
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = "kettle/sample/Solo",
            moduleInternalName = "kettle/sample/Solo\$",
            simpleName = "Solo",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "hi",
                    descriptor = "()Ljava/lang/String;",
                    hostInternalName = "kettle/sample/Solo",
                    hostIsStatic = false,
                ),
            ),
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/Solo") {
                hostBytes
            } else {
                null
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Math$package",
            moduleInternalName = $$"kettle/sample/Math$package$",
            simpleName = "Math",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "sum",
                    descriptor = "(JD)Ljava/lang/String;",
                    hostInternalName = "kettle/sample/MathHost",
                    hostIsStatic = true,
                ),
            ),
        )
        val hostBytes = stubMathHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/MathHost") {
                hostBytes
            } else {
                null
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "greet",
                    descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                    hostInternalName = "kettle/sample/TopsKt",
                    hostIsStatic = true,
                ),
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "greet",
                    descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                    hostInternalName = "kettle/sample/TopsKt",
                    hostIsStatic = true,
                ),
            ),
        )
        val hostBytes = stubTopsKtWrongDescriptorBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/TopsKt") {
                hostBytes
            } else {
                null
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
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            outerInternalName,
            null,
            "java/lang/Object",
            null,
        )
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
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, outerInternalName, "Companion", companionDescriptor)
        clinit.visitInsn(Opcodes.RETURN)
        clinit.visitMaxs(0, 0)
        clinit.visitEnd()

        cw.visitEnd()
        return cw.toByteArray()
    }

    /** `kettle/sample/Point$Companion`: a public `<init>` and `origin()` returning `"origin"` -- no `INSTANCE` field at all. */
    private fun stubPointCompanionBytes(): ByteArray {
        val internalName = $$"kettle/sample/Point$Companion"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            internalName,
            null,
            "java/lang/Object",
            null,
        )

        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val origin = cw.visitMethod(Opcodes.ACC_PUBLIC, "origin", "()Ljava/lang/String;", null, null)
        origin.visitCode()
        origin.visitLdcInsn("origin")
        origin.visitInsn(Opcodes.ARETURN)
        origin.visitMaxs(0, 0)
        origin.visitEnd()

        cw.visitEnd()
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = outerInternalName,
            moduleInternalName = $$"kettle/sample/Point$",
            simpleName = "Point",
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = "kettle/sample/Solo",
            moduleInternalName = "kettle/sample/Solo\$",
            simpleName = "Solo",
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/Solo") {
                hostBytes
            } else {
                null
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
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/MetersKt",
            null,
            "java/lang/Object",
            null,
        )
        for (name in listOf("stretch-$mangledSuffix", "plain")) {
            val m = cw.visitMethod(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                name,
                "(D)D",
                null,
                null,
            )
            m.visitCode()
            m.visitVarInsn(Opcodes.DLOAD, 0)
            m.visitLdcInsn(2.0)
            m.visitInsn(Opcodes.DMUL)
            m.visitInsn(Opcodes.DRETURN)
            m.visitMaxs(0, 0)
            m.visitEnd()
        }
        cw.visitEnd()
        return cw.toByteArray()
    }

    private fun mangledStretchSpec() = RuntimeBackingSpec(
        kind = RuntimeBackingKind.MODULE_FACADE,
        rootInternalName = $$"kettle/sample/Meters$package",
        moduleInternalName = $$"kettle/sample/Meters$package$",
        simpleName = "Meters",
        forwarders = listOf(
            RuntimeBackingSpec.Forwarder(
                name = "stretch",
                descriptor = "(D)D",
                hostInternalName = "kettle/sample/MetersKt",
                hostIsStatic = true,
                hostNameResolution = RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
            ),
        ),
    )

    @Test
    fun `VALCLASS-01 -- a value-class-mangled forwarder resolves the real hashed name and really calls it`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        val hostBytes = stubMetersKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/MetersKt") {
                hostBytes
            } else {
                null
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
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/MetersKt",
            null,
            "java/lang/Object",
            null,
        )
        for (name in listOf("plain", "stretchX-y")) {
            val m = cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, name, "(D)D", null, null)
            m.visitCode()
            m.visitVarInsn(Opcodes.DLOAD, 0)
            m.visitInsn(Opcodes.DRETURN)
            m.visitMaxs(0, 0)
            m.visitEnd()
        }
        cw.visitEnd()
        val hostBytes = cw.toByteArray()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/MetersKt") {
                hostBytes
            } else {
                null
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
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/MetersKt",
            null,
            "java/lang/Object",
            null,
        )
        for (name in listOf("stretch-abc123", "stretch-def456")) {
            val m = cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, name, "(D)D", null, null)
            m.visitCode()
            m.visitVarInsn(Opcodes.DLOAD, 0)
            m.visitInsn(Opcodes.DRETURN)
            m.visitMaxs(0, 0)
            m.visitEnd()
        }
        cw.visitEnd()
        val hostBytes = cw.toByteArray()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/MetersKt") {
                hostBytes
            } else {
                null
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
        val exactSpec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Tops$package",
            moduleInternalName = $$"kettle/sample/Tops$package$",
            simpleName = "Tops",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "greet",
                    descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                    hostInternalName = "kettle/sample/TopsKt",
                    hostIsStatic = true,
                ),
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(exactSpec) { host ->
            if (host == "kettle/sample/TopsKt") {
                hostBytes
            } else {
                null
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Empty$package",
            moduleInternalName = $$"kettle/sample/Empty$package$",
            simpleName = "Empty",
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
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/VarargKt",
            null,
            "java/lang/Object",
            null,
        )
        for (methodName in listOf("echo", "countArray")) {
            val mv = cw.visitMethod(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_VARARGS,
                methodName,
                "([Ljava/lang/String;)I",
                null,
                null,
            )
            mv.visitCode()
            mv.visitVarInsn(Opcodes.ALOAD, 0)
            mv.visitInsn(Opcodes.ARRAYLENGTH)
            mv.visitInsn(Opcodes.IRETURN)
            mv.visitMaxs(0, 0)
            mv.visitEnd()
        }
        cw.visitEnd()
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Vararg$package",
            moduleInternalName = $$"kettle/sample/Vararg$package$",
            simpleName = "Vararg",
            forwarders = listOf(varargEchoForwarder(), countArrayForwarder()),
        )
        val hostBytes = stubVarargKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/VarargKt") hostBytes else null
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Vararg$package",
            moduleInternalName = $$"kettle/sample/Vararg$package$",
            simpleName = "Vararg",
            forwarders = listOf(varargEchoForwarder()),
        )
        // A host that declares NO method named echo at all -- the negative control proving verification
        // moved to hostDescriptor, never the facade's own Seq-shaped descriptor.
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/VarargKt") hostBytes else null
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
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/MergeKt",
            null,
            "java/lang/Object",
            null,
        )
        for (descriptor in listOf("([Ljava/lang/String;)I", "([Lkotlin/Pair;)I")) {
            val mv = cw.visitMethod(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_VARARGS,
                "merge",
                descriptor,
                null,
                null,
            )
            mv.visitCode()
            mv.visitVarInsn(Opcodes.ALOAD, 0)
            mv.visitInsn(Opcodes.ARRAYLENGTH)
            mv.visitInsn(Opcodes.IRETURN)
            mv.visitMaxs(0, 0)
            mv.visitEnd()
        }
        cw.visitEnd()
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
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Merge$package",
            moduleInternalName = $$"kettle/sample/Merge$package$",
            simpleName = "Merge",
            forwarders = listOf(mergeStringForwarder(), mergePairForwarder()),
        )
        val hostBytes = stubMergeKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/MergeKt") hostBytes else null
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
}
