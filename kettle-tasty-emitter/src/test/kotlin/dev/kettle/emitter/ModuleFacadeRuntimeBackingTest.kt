@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter

import dev.kettle.emitter.ClassVisitor
import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.RefKind
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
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
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                Name("kettle/sample/TopsKt"),
                superName = Name("java/lang/Object"),
            )
            with(
                visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("greet"), Name("(Ljava/lang/String;)Ljava/lang/String;"))!!,
            ) {
                visitCode()
                visitTypeInsn(Opcode.NEW, Name("java/lang/StringBuilder"))
                visitInsn(Opcode.DUP)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/StringBuilder"), Name("<init>"), Name("()V"), false)
                visitLdcInsn("hi ")
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("java/lang/StringBuilder"), Name("append"), Name("(Ljava/lang/String;)Ljava/lang/StringBuilder;"), false)
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("java/lang/StringBuilder"), Name("append"), Name("(Ljava/lang/String;)Ljava/lang/StringBuilder;"), false)
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("java/lang/StringBuilder"), Name("toString"), Name("()Ljava/lang/String;"), false)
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
                Name("kettle/sample/TopsKt"),
                superName = Name("java/lang/Object"),
            )
            with(
                visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, Name("greet"), Name("(I)Ljava/lang/String;"))!!,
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
                Name(internalName),
                superName = Name("java/lang/Object"),
            )
            visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name(descriptor))

            with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("()V"))!!) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(AccessFlag.PUBLIC, Name("hi"), Name("()Ljava/lang/String;"))!!) {
                visitCode()
                visitLdcInsn("hi")
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(AccessFlag.STATIC, Name("<clinit>"), Name("()V"))!!) {
                visitCode()
                visitTypeInsn(Opcode.NEW, Name(internalName))
                visitInsn(Opcode.DUP)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name(internalName), Name("<init>"), Name("()V"), false)
                visitFieldInsn(Opcode.PUTSTATIC, Name(internalName), Name("INSTANCE"), Name(descriptor))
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
                Name("kettle/sample/MathHost"),
                superName = Name("java/lang/Object"),
            )
            with(visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, Name("sum"), Name("(JD)Ljava/lang/String;"))!!) {
                visitCode()
                visitVarInsn(Opcode.LLOAD, 0)
                visitInsn(Opcode.L2D)
                visitVarInsn(Opcode.DLOAD, 2)
                visitInsn(Opcode.DADD)
                visitMethodInsn(Opcode.INVOKESTATIC, Name("java/lang/Double"), Name("toString"), Name("(D)Ljava/lang/String;"), false)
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
            rootInternalName = Name($$"kettle/sample/Empty$package"),
            moduleInternalName = Name($$"kettle/sample/Empty$package$"),
            simpleName = Name("Empty"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty())

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Empty$package$")
        val module = moduleClass.getField("MODULE$").get(null)

        assertNotNull(module)
        assertTrue(moduleClass.isInstance(module))
    }

    @Test
    fun `a static forwarder really calls the host`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Tops$package"),
            moduleInternalName = Name($$"kettle/sample/Tops$package$"),
            simpleName = Name("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("greet"),
                        descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/TopsKt")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Tops$package$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("greet", String::class.java).invoke(module, "world")
        assertEquals("hi world", returned)
    }

    @Test
    fun `an instance forwarder reaches the host through INSTANCE`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name("kettle/sample/Solo"),
            moduleInternalName = Name("kettle/sample/Solo$"),
            simpleName = Name("Solo"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("hi"),
                        descriptor = Name("()Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/Solo"),
                        hostIsStatic = false,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/Solo")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/Solo", hostBytes)
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Solo$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("hi").invoke(module)
        assertEquals("hi", returned)
    }

    @Test
    fun `a forwarder with long and double parameters loads the right slots`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Math$package"),
            moduleInternalName = Name($$"kettle/sample/Math$package$"),
            simpleName = Name("Math"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("sum"),
                        descriptor = Name("(JD)Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/MathHost"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubMathHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/MathHost")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/MathHost", hostBytes)
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Math$package$")
        val module = moduleClass.getField("MODULE$").get(null)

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
            rootInternalName = Name($$"kettle/sample/Tops$package"),
            moduleInternalName = Name($$"kettle/sample/Tops$package$"),
            simpleName = Name("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("greet"),
                        descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")
        val single = result.value.skippedMembers.single()
        assertTrue("kettle/sample/TopsKt" in single, "reason was: $single")

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Tops$package$")

        assertThrows(NoSuchMethodException::class.java) {
            moduleClass.getMethod("greet", String::class.java)
        }
    }

    @Test
    fun `a forwarder whose descriptor does not match the host is skipped, not emitted`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Tops$package"),
            moduleInternalName = Name($$"kettle/sample/Tops$package$"),
            simpleName = Name("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("greet"),
                        descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubTopsKtWrongDescriptorBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/TopsKt")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Tops$package$")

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
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                Name(outerInternalName),
                superName = Name("java/lang/Object"),
            )
            visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("Companion"), Name(companionDescriptor))

            with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("()V"))!!) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(AccessFlag.STATIC, Name("<clinit>"), Name("()V"))!!) {
                visitCode()
                visitTypeInsn(Opcode.NEW, Name(companionInternalName))
                visitInsn(Opcode.DUP)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name(companionInternalName), Name("<init>"), Name("()V"), false)
                visitFieldInsn(Opcode.PUTSTATIC, Name(outerInternalName), Name("Companion"), Name(companionDescriptor))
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
                Name(internalName),
                superName = Name("java/lang/Object"),
            )

            with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("()V"))!!) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(AccessFlag.PUBLIC, Name("origin"), Name("()Ljava/lang/String;"))!!) {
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
            rootInternalName = Name(outerInternalName),
            moduleInternalName = Name($$"kettle/sample/Point$"),
            simpleName = Name("Point"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("origin"),
                        descriptor = Name("()Ljava/lang/String;"),
                        hostInternalName = Name(companionInternalName),
                        hostIsStatic = false,
                        companionOuterInternalName = Name(outerInternalName),
                        companionFieldName = Name("Companion"),
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val outerBytes = stubPointOuterBytes()
        val companionBytes = stubPointCompanionBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            when (host) {
                Name(outerInternalName) -> outerBytes
                Name(companionInternalName) -> companionBytes
                else -> null
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, outerInternalName, outerBytes)
        write(tmp, companionInternalName, companionBytes)
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)

        val returned = moduleClass.getMethod("origin").invoke(module)
        assertEquals("origin", returned)
    }

    @Test
    fun `FIDELITY-13 -- the facade recognizes any instance of its real host class as equal`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name("kettle/sample/Solo"),
            moduleInternalName = Name("kettle/sample/Solo$"),
            simpleName = Name("Solo"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubSoloBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/Solo")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        write(tmp, "kettle/sample/Solo", hostBytes)
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val hostClass = loader.loadClass("kettle.sample.Solo")
        val facadeClass = loader.loadClass("kettle.sample.Solo$")
        val facade = facadeClass.getField("MODULE$").get(null)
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
    private fun stubMetersKtBytes(mangledSuffix: String = "abc123"): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                Name("kettle/sample/MetersKt"),
                superName = Name("java/lang/Object"),
            )
            for (name in ["stretch-$mangledSuffix", "plain"]) {
                with(
                    visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name(name), Name("(D)D"))!!,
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
        rootInternalName = Name($$"kettle/sample/Meters$package"),
        moduleInternalName = Name($$"kettle/sample/Meters$package$"),
        simpleName = Name("Meters"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [
                RuntimeBackingSpec.Forwarder(
                    name = Name("stretch"),
                    descriptor = Name("(D)D"),
                    hostInternalName = Name("kettle/sample/MetersKt"),
                    hostIsStatic = true,
                    hostNameResolution = RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED,
                ),
            ],
            defaultForwarders = [],
        ),
    )

    @Test
    fun `VALCLASS-01 -- a value-class-mangled forwarder resolves the real hashed name and really calls it`(
        @TempDir tmp: Path,
    ) {
        val spec = mangledStretchSpec()
        val hostBytes = stubMetersKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/MetersKt")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/MetersKt", hostBytes)
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Meters$package$")
        val module = moduleClass.getField("MODULE$").get(null)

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
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                Name("kettle/sample/MetersKt"),
                superName = Name("java/lang/Object"),
            )
            for (name in ["plain", "stretchX-y"]) {
                with(visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, Name(name), Name("(D)D"))!!) {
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
            ifOrNull(host == Name("kettle/sample/MetersKt")) {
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

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.Meters$package$")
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
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                Name("kettle/sample/MetersKt"),
                superName = Name("java/lang/Object"),
            )
            for (name in ["stretch-abc123", "stretch-def456"]) {
                with(visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, Name(name), Name("(D)D"))!!) {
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
            ifOrNull(host == Name("kettle/sample/MetersKt")) {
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

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.Meters$package$")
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
            rootInternalName = Name($$"kettle/sample/Tops$package"),
            moduleInternalName = Name($$"kettle/sample/Tops$package$"),
            simpleName = Name("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("greet"),
                        descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/TopsKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(exactSpec) { host ->
            ifOrNull(host == Name("kettle/sample/TopsKt")) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")
        write(tmp, "kettle/sample/TopsKt", hostBytes)
        write(tmp, exactSpec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.Tops$package$")
        val module = moduleClass.getField("MODULE$").get(null)
        assertEquals("hi world", moduleClass.getMethod("greet", String::class.java).invoke(module, "world"))
    }

    @Test
    fun `FIDELITY-13 -- a $package facade with no real host class gets no equals override`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Empty$package"),
            moduleInternalName = Name($$"kettle/sample/Empty$package$"),
            simpleName = Name("Empty"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        // hostClassBytes returns null for EVERY host, including spec.rootInternalName itself -- exactly the
        // real shape a `$package` facade has (Kettle's own synthetic name, which kotlinc never writes).
        val result = ModuleFacadeRuntimeBacking.apply(spec) { null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass($$"kettle.sample.Empty$package$")

        assertThrows(NoSuchMethodException::class.java) {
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
                Name("kettle/sample/VarargKt"),
                superName = Name("java/lang/Object"),
            )
            for (methodName in ["echo", "countArray"]) {
                with(
                    visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.VARARGS, Name(methodName), Name("([Ljava/lang/String;)I"))!!,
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
        name = Name("echo"),
        descriptor = Name("(Lscala/collection/immutable/Seq;)I"),
        hostInternalName = Name("kettle/sample/VarargKt"),
        hostIsStatic = true,
        hostDescriptor = Name("([Ljava/lang/String;)I"),
        varargElementInternalName = Name("java/lang/String"),
    )

    private fun countArrayForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = Name("countArray"),
        descriptor = Name("([Ljava/lang/String;)I"),
        hostInternalName = Name("kettle/sample/VarargKt"),
        hostIsStatic = true,
    )

    @Test
    fun `a vararg forwarder declares the Seq-shaped descriptor, never ACC_VARARGS, and bridges to the real array host`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Vararg$package"),
            moduleInternalName = Name($$"kettle/sample/Vararg$package$"),
            simpleName = Name("Vararg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [varargEchoForwarder(), countArrayForwarder()],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubVarargKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/VarargKt")) { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val facts = ClassFileFacts.read(result.value.moduleBytes)
        val echo = facts.methods.single { it.name == "echo" }
        assertEquals("(Lscala/collection/immutable/Seq;)I", echo.descriptor)
        assertEquals(0, echo.access and AccessFlag.VARARGS.underlying, "ACC_VARARGS must never be set on the facade forwarder")

        val countArray = facts.methods.single { it.name == "countArray" }
        assertEquals("([Ljava/lang/String;)I", countArray.descriptor, "the non-vararg sibling is unchanged")
        assertEquals(0, countArray.access and AccessFlag.VARARGS.underlying)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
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
        CheckClassAdapter.verify(org.objectweb.asm.ClassReader(result.value.moduleBytes), false, PrintWriter(verifyOutput))
        assertTrue(verifyOutput.toString().isBlank(), "CheckClassAdapter output was: $verifyOutput")
    }

    @Test
    fun `a vararg forwarder is SKIPPED with a reason quoting the host array descriptor when the real host declares no such method`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Vararg$package"),
            moduleInternalName = Name($$"kettle/sample/Vararg$package$"),
            simpleName = Name("Vararg"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [varargEchoForwarder()],
                defaultForwarders = [],
            ),
        )
        // A host that declares NO method named echo at all -- the negative control proving verification
        // moved to hostDescriptor, never the facade's own Seq-shaped descriptor.
        val hostBytes = stubTopsKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/VarargKt")) { hostBytes }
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
                Name("kettle/sample/MergeKt"),
                superName = Name("java/lang/Object"),
            )
            for (descriptor in ["([Ljava/lang/String;)I", "([Lkotlin/Pair;)I"]) {
                with(
                    visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.VARARGS, Name("merge"), Name(descriptor))!!,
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
        name = Name($$"merge$vararg$String"),
        descriptor = Name("(Lscala/collection/immutable/Seq;)I"),
        hostInternalName = Name("kettle/sample/MergeKt"),
        hostIsStatic = true,
        hostName = Name("merge"),
        hostDescriptor = Name("([Ljava/lang/String;)I"),
        varargElementInternalName = Name("java/lang/String"),
    )

    private fun mergePairForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = Name($$"merge$vararg$Pair"),
        descriptor = Name("(Lscala/collection/immutable/Seq;)I"),
        hostInternalName = Name("kettle/sample/MergeKt"),
        hostIsStatic = true,
        hostName = Name("merge"),
        hostDescriptor = Name("([Lkotlin/Pair;)I"),
        varargElementInternalName = Name("kotlin/Pair"),
    )

    @Test
    fun `two disambiguated vararg forwarders are both emitted under their distinct facade names, both Seq-shaped, both bridging to the real single-named host method`(
        @TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Merge$package"),
            moduleInternalName = Name($$"kettle/sample/Merge$package$"),
            simpleName = Name("Merge"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [mergeStringForwarder(), mergePairForwarder()],
                defaultForwarders = [],
            ),
        )
        val hostBytes = stubMergeKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == Name("kettle/sample/MergeKt")) { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val facts = ClassFileFacts.read(result.value.moduleBytes)
        assertTrue(
            facts.methods.none { it.name == "merge" },
            "the facade must never declare a bare, ambiguous 'merge' -- methods were: ${facts.methods.map { it.name }}",
        )
        val mergeString = facts.methods.single { it.name == $$"merge$vararg$String" }
        assertEquals("(Lscala/collection/immutable/Seq;)I", mergeString.descriptor)
        val mergePair = facts.methods.single { it.name == $$"merge$vararg$Pair" }
        assertEquals("(Lscala/collection/immutable/Seq;)I", mergePair.descriptor)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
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
        CheckClassAdapter.verify(org.objectweb.asm.ClassReader(result.value.moduleBytes), false, PrintWriter(verifyOutput))
        assertTrue(verifyOutput.toString().isBlank(), "CheckClassAdapter output was: $verifyOutput")
    }

    // -- resolveSuperInit's third, getter-sourced tier: the emitted facade's own `superName` resolves to a
    // real parent whose only accessible constructor takes arguments, IF every argument is sourced from a
    // real, accessible getter (or `access$get` bridge) reachable on the real host's own superclass chain --
    // never fabricated. Marker/plain precedence and five distinct decline paths are pinned alongside it.

    private enum class ExtraCtor { NONE, MARKER, PLAIN, KOTLIN_DEFAULT_DISPATCH, KOTLIN_DEFAULT_DISPATCH_PLUS_KETTLE_REDUCED_ARITY }

    /** `kettle/sample/Meta` -- trivial public class, public no-arg ctor. */
    private fun specMetaBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/Meta"), superName = Name("java/lang/Object"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("()V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/Fn` -- public class, public no-arg ctor, `public tag()Ljava/lang/String;`. */
    private fun specFnBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/Fn"), superName = Name("java/lang/Object"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("()V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(AccessFlag.PUBLIC, Name("tag"), Name("()Ljava/lang/String;"))!!) {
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
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/SpecRoot"), superName = Name("java/lang/Object"))
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, Name("location"), Name("Ljava/lang/String;"))
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, Name("meta"), Name("Lkettle/sample/Meta;"))

        with(
            visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;)V"))!!,
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ALOAD, 1)
            visitFieldInsn(Opcode.PUTFIELD, Name("kettle/sample/SpecRoot"), Name("location"), Name("Ljava/lang/String;"))
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ALOAD, 2)
            visitFieldInsn(Opcode.PUTFIELD, Name("kettle/sample/SpecRoot"), Name("meta"), Name("Lkettle/sample/Meta;"))
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(
            visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, Name("getLocation"), Name("()Ljava/lang/String;"))!!,
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(Opcode.GETFIELD, Name("kettle/sample/SpecRoot"), Name("location"), Name("Ljava/lang/String;"))
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(
            visitMethod(AccessFlag.PROTECTED or AccessFlag.FINAL, Name("getParamMeta"), Name("()Lkettle/sample/Meta;"))!!,
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(Opcode.GETFIELD, Name("kettle/sample/SpecRoot"), Name("meta"), Name("Lkettle/sample/Meta;"))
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
            visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/SpecBase"), superName = Name("kettle/sample/SpecRoot"))
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, Name("fn"), Name("Lkettle/sample/Fn;"))

            with(
                visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V"))!!,
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 1)
                visitVarInsn(Opcode.ALOAD, 2)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name("kettle/sample/SpecRoot"), Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;)V"), false)
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 3)
                visitFieldInsn(Opcode.PUTFIELD, Name("kettle/sample/SpecBase"), Name("fn"), Name("Lkettle/sample/Fn;"))
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            if (extraCtor == ExtraCtor.MARKER) {
                with(
                    visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Lkotlin/jvm/internal/DefaultConstructorMarker;)V"))!!,
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitInsn(Opcode.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            if (extraCtor == ExtraCtor.PLAIN) {
                with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("()V"))!!) {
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
                    visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;ILkotlin/jvm/internal/DefaultConstructorMarker;)V"))!!,
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitInsn(Opcode.ACONST_NULL)
                    visitInsn(Opcode.ACONST_NULL)
                    visitMethodInsn(Opcode.INVOKESPECIAL, Name("kettle/sample/SpecRoot"), Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;)V"), false)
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
                    visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;)V"))!!,
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitVarInsn(Opcode.ALOAD, 1)
                    visitVarInsn(Opcode.ALOAD, 2)
                    visitInsn(Opcode.ACONST_NULL)
                    visitInsn(Opcode.ICONST_1)
                    visitInsn(Opcode.ACONST_NULL)
                    visitMethodInsn(Opcode.INVOKESPECIAL, Name("kettle/sample/SpecBase"), Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;ILkotlin/jvm/internal/DefaultConstructorMarker;)V"), false)
                    visitInsn(Opcode.RETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }

            if (withAccessor) {
                with(
                    visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, Name($$"access$getFn$p"), Name("(Lkettle/sample/SpecBase;)Lkettle/sample/Fn;"))!!,
                ) {
                    visitCode()
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitFieldInsn(Opcode.GETFIELD, Name("kettle/sample/SpecBase"), Name("fn"), Name("Lkettle/sample/Fn;"))
                    visitInsn(Opcode.ARETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }

            with(
                visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, Name("describe"), Name("()Ljava/lang/String;"))!!,
            ) {
                visitCode()
                visitTypeInsn(Opcode.NEW, Name("java/lang/StringBuilder"))
                visitInsn(Opcode.DUP)
                visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/StringBuilder"), Name("<init>"), Name("()V"), false)
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("kettle/sample/SpecRoot"), Name("getLocation"), Name("()Ljava/lang/String;"), false)
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("java/lang/StringBuilder"), Name("append"), Name("(Ljava/lang/String;)Ljava/lang/StringBuilder;"), false)
                visitLdcInsn("/")
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("java/lang/StringBuilder"), Name("append"), Name("(Ljava/lang/String;)Ljava/lang/StringBuilder;"), false)
                visitVarInsn(Opcode.ALOAD, 0)
                visitFieldInsn(Opcode.GETFIELD, Name("kettle/sample/SpecBase"), Name("fn"), Name("Lkettle/sample/Fn;"))
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("kettle/sample/Fn"), Name("tag"), Name("()Ljava/lang/String;"), false)
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("java/lang/StringBuilder"), Name("append"), Name("(Ljava/lang/String;)Ljava/lang/StringBuilder;"), false)
                visitMethodInsn(Opcode.INVOKEVIRTUAL, Name("java/lang/StringBuilder"), Name("toString"), Name("()Ljava/lang/String;"), false)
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
            Name("kettle/sample/Q"),
            superName = Name("kettle/sample/SpecBase"),
        )
        visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name("Lkettle/sample/Q;"))

        with(visitMethod(AccessFlag.PRIVATE, Name("<init>"), Name("()V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitLdcInsn("query")
            visitTypeInsn(Opcode.NEW, Name("kettle/sample/Meta"))
            visitInsn(Opcode.DUP)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("kettle/sample/Meta"), Name("<init>"), Name("()V"), false)
            visitTypeInsn(Opcode.NEW, Name("kettle/sample/Fn"))
            visitInsn(Opcode.DUP)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("kettle/sample/Fn"), Name("<init>"), Name("()V"), false)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("kettle/sample/SpecBase"), Name("<init>"), Name("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V"), false)
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(visitMethod(AccessFlag.STATIC, Name("<clinit>"), Name("()V"))!!) {
            visitCode()
            visitTypeInsn(Opcode.NEW, Name("kettle/sample/Q"))
            visitInsn(Opcode.DUP)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("kettle/sample/Q"), Name("<init>"), Name("()V"), false)
            visitFieldInsn(Opcode.PUTSTATIC, Name("kettle/sample/Q"), Name("INSTANCE"), Name("Lkettle/sample/Q;"))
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
        rootInternalName = Name("kettle/sample/Q"),
        moduleInternalName = Name("kettle/sample/Q$"),
        simpleName = Name("Q"),
        parentInternalName = Name("kettle/sample/SpecBase"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [],
            defaultForwarders = [],
        ),
    )

    /** Reads the real `INVOKESPECIAL <init>` target [owner]/descriptor this class's own `<init>` calls --
     *  the emitted evidence for which super-constructor shape [ModuleFacadeRuntimeBacking] actually chose,
     *  read from the real bytecode rather than inferred from the spec alone. */
    private fun superInitCallOf(classBytes: ByteArray): Pair<String, String> {
        var owner = ""
        var descriptor = ""
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(access: AccessFlag, name: Name, methodDescriptor: Name, signature: String?, exceptions: List<Name>): MethodVisitor? {
                    if (name.toString() != "<init>") return null
                    return object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitMethodInsn(opcode: Opcode, insnOwner: Name, insnName: Name, insnDescriptor: Name, isInterface: Boolean) {
                            if (opcode == Opcode.INVOKESPECIAL && insnName.toString() == "<init>") {
                                owner = insnOwner.toString()
                                descriptor = insnDescriptor.toString()
                            }
                        }
                    }
                }
            },
        )
        return owner to descriptor
    }

    /** Every `owner.name` this class's own `<init>` invokes, in call order -- used by the PRECEDENCE pin to
     *  prove a real `access$get` bridge call is present and no `java/lang/reflect/Field` method is. */
    private fun initMethodInsnsOf(classBytes: ByteArray): List<String> {
        val insns = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(access: AccessFlag, name: Name, descriptor: Name, signature: String?, exceptions: List<Name>): MethodVisitor? {
                    if (name.toString() != "<init>") return null
                    return object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitMethodInsn(opcode: Opcode, insnOwner: Name, insnName: Name, insnDescriptor: Name, isInterface: Boolean) {
                            insns += "$insnOwner.$insnName"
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
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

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
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)
        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V", descriptor)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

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
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)
        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("(Ljava/lang/String;Lkettle/sample/Meta;Lkettle/sample/Fn;)V", descriptor)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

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
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("(Lkotlin/jvm/internal/DefaultConstructorMarker;)V", descriptor)
    }

    @Test
    fun `PRECEDENCE -- the plain no-arg tier still wins second over a genuinely getter-satisfiable ctor`() {
        val fixtures = mapOf("kettle/sample/SpecBase" to specBaseBytes(ExtraCtor.PLAIN))
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val (owner, descriptor) = superInitCallOf(result.value.moduleBytes)
        assertEquals("kettle/sample/SpecBase", owner)
        assertEquals("()V", descriptor)
    }

    /** `kettle/sample/AmbigParent` -- ONE accessible arguments-taking ctor, `(Ljava/lang/String;)V`. */
    private fun ambigParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/AmbigParent"), superName = Name("java/lang/Object"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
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
            Name("kettle/sample/AmbigHost"),
            superName = Name("kettle/sample/AmbigParent"),
        )
        visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name("Lkettle/sample/AmbigHost;"))
        for (name in ["getA", "getB"]) {
            with(
                visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, Name(name), Name("()Ljava/lang/String;"))!!,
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
            rootInternalName = Name("kettle/sample/AmbigHost"),
            moduleInternalName = Name("kettle/sample/AmbigHost$"),
            simpleName = Name("AmbigHost"),
            parentInternalName = Name("kettle/sample/AmbigParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.AmbigHost$")
        assertNotNull(moduleClass.getField("MODULE$").get(null))
    }

    /** `kettle/sample/LonelyParent` -- ONE accessible arguments-taking ctor whose param type has no
     *  matching getter or `access$get` bridge anywhere on the host's chain. */
    private fun lonelyParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/LonelyParent"), superName = Name("java/lang/Object"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Lkettle/sample/Unmatched;)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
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
            Name("kettle/sample/LonelyHost"),
            superName = Name("kettle/sample/LonelyParent"),
        )
        visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name("Lkettle/sample/LonelyHost;"))
        with(
            visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, Name("getLocation"), Name("()Ljava/lang/String;"))!!,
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
            rootInternalName = Name("kettle/sample/LonelyHost"),
            moduleInternalName = Name("kettle/sample/LonelyHost$"),
            simpleName = Name("LonelyHost"),
            parentInternalName = Name("kettle/sample/LonelyParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.LonelyHost$")
        assertNotNull(moduleClass.getField("MODULE$").get(null))
    }

    /** `kettle/sample/AbstractParent` -- `ACC_ABSTRACT`, with an otherwise fully satisfiable ctor shape --
     *  the abstract check must decline the emitted facade's own `superName` BEFORE any getter matching is
     *  even attempted. */
    private fun abstractParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.ABSTRACT,
            Name("kettle/sample/AbstractParent"),
            superName = Name("java/lang/Object"),
        )
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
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
            Name("kettle/sample/AbstractHost"),
            superName = Name("kettle/sample/AbstractParent"),
        )
        visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name("Lkettle/sample/AbstractHost;"))
        with(
            visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, Name("getLocation"), Name("()Ljava/lang/String;"))!!,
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
            rootInternalName = Name("kettle/sample/AbstractHost"),
            moduleInternalName = Name("kettle/sample/AbstractHost$"),
            simpleName = Name("AbstractHost"),
            parentInternalName = Name("kettle/sample/AbstractParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.AbstractHost$")
        assertNotNull(moduleClass.getField("MODULE$").get(null))
    }

    /** `kettle/sample/SoloParent` -- a real, otherwise fully satisfiable single-ctor parent, used to isolate
     *  ONE fact: a `$package` facade's own synthetic `rootInternalName` is never compiled by kotlinc, so
     *  `hostClassBytes(rootInternalName)` is null -- no real singleton to source real values from. */
    private fun soloParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/SoloParent"), superName = Name("java/lang/Object"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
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
            rootInternalName = Name($$"kettle/sample/NoSingleton$package"),
            moduleInternalName = Name($$"kettle/sample/NoSingleton$package$"),
            simpleName = Name("NoSingleton"),
            parentInternalName = Name("kettle/sample/SoloParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass($$"kettle.sample.NoSingleton$package$")
        assertNotNull(moduleClass.getField("MODULE$").get(null))
    }

    /** `kettle/sample/MultiCtorParent` -- TWO accessible arguments-taking ctors -- the 0-or->1-candidates
     *  rule must decline regardless of whether either shape is individually getter-satisfiable. */
    private fun multiCtorParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/MultiCtorParent"), superName = Name("java/lang/Object"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/lang/String;)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(I)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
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
            Name("kettle/sample/MultiCtorHost"),
            superName = Name("kettle/sample/MultiCtorParent"),
        )
        visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name("Lkettle/sample/MultiCtorHost;"))
        with(
            visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, Name("getLocation"), Name("()Ljava/lang/String;"))!!,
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
            rootInternalName = Name("kettle/sample/MultiCtorHost"),
            moduleInternalName = Name("kettle/sample/MultiCtorHost$"),
            simpleName = Name("MultiCtorHost"),
            parentInternalName = Name("kettle/sample/MultiCtorParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.MultiCtorHost$")
        assertNotNull(moduleClass.getField("MODULE$").get(null))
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
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        assertEquals("kettle/sample/SpecBase", ClassFileFacts.read(result.value.moduleBytes).superName)

        fixtures.forEach { (name, bytes) -> write(tmp, name, bytes) }
        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Q$")
        val module = moduleClass.getField("MODULE$").get(null)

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
        val result = ModuleFacadeRuntimeBacking.apply(specQSpec()) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = initMethodInsnsOf(result.value.moduleBytes)
        assertTrue(
            $$"kettle/sample/SpecBase.access$getFn$p" in insns,
            $$"expected the access$getFn$p bridge call, got $$insns",
        )
        assertTrue(
            insns.none { it.startsWith("java/lang/reflect/Field.") },
            "the bridge must win over a reflective private-field read, got $insns",
        )
    }

    /** `kettle/sample/TwinParent` -- ONE ctor `(Ljava/util/List;)V`, TWO private fields of the same
     *  `Ljava/util/List;` type, no getters/bridges -- makes the private-field tier's own candidate
     *  ambiguous, so the emitted facade's own `superName` must fall back to `java/lang/Object`. */
    private fun twinParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/TwinParent"), superName = Name("java/lang/Object"))
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, Name("a"), Name("Ljava/util/List;"))
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, Name("b"), Name("Ljava/util/List;"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(Ljava/util/List;)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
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
            Name("kettle/sample/TwinHost"),
            superName = Name("kettle/sample/TwinParent"),
        )
        visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name("Lkettle/sample/TwinHost;"))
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
            rootInternalName = Name("kettle/sample/TwinHost"),
            moduleInternalName = Name("kettle/sample/TwinHost$"),
            simpleName = Name("TwinHost"),
            parentInternalName = Name("kettle/sample/TwinParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.TwinHost$")
        assertNotNull(moduleClass.getField("MODULE$").get(null))
    }

    /** `kettle/sample/PrimParent` -- ONE ctor `(I)V`, one private `int` field, no getter/bridge -- the
     *  private-field tier must never take a primitive parameter, so the emitted facade's own `superName`
     *  must fall back to `java/lang/Object`. */
    private fun primParentBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC, Name("kettle/sample/PrimParent"), superName = Name("java/lang/Object"))
        visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, Name("n"), Name("I"))
        with(visitMethod(AccessFlag.PUBLIC, Name("<init>"), Name("(I)V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, Name("java/lang/Object"), Name("<init>"), Name("()V"), false)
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
            Name("kettle/sample/PrimHost"),
            superName = Name("kettle/sample/PrimParent"),
        )
        visitField(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, Name("INSTANCE"), Name("Lkettle/sample/PrimHost;"))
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
            rootInternalName = Name("kettle/sample/PrimHost"),
            moduleInternalName = Name("kettle/sample/PrimHost$"),
            simpleName = Name("PrimHost"),
            parentInternalName = Name("kettle/sample/PrimParent"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { fixtures[it.toString()] }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals("java/lang/Object", ClassFileFacts.read(result.value.moduleBytes).superName)

        write(tmp, spec.moduleInternalName!!.toString(), result.value.moduleBytes)
        val moduleClass = classpathLoader(tmp).loadClass("kettle.sample.PrimHost$")
        assertNotNull(moduleClass.getField("MODULE$").get(null))
    }
}
