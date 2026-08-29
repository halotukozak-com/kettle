package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * [Scala3TastyEmitter] is the production counterpart of `EmittedDependency` (03-05's test helper): every
 * assertion here pins it as a thin wrapper over `NameTableWriter`/`Scala3TreePickler`/`TastyFileWriter`,
 * never a second implementation.
 */
class Scala3TastyEmitterTest {
    @Test
    fun `emit produces bytes with the tasty magic header and the matching uuid`() {
        val emitted = Scala3TastyEmitter().emit(CLASS_UNIT)

        assertArrayEquals(byteArrayOf(0x5C, 0xA1.toByte(), 0xAB.toByte(), 0x1F), emitted.tastyBytes.copyOf(4))
        assertEquals(16, emitted.uuid.size)

        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(CLASS_UNIT)
        val nameTable = names.toByteArray()
        assertArrayEquals(TastyFileWriter.uuidBytes(nameTable, asts), emitted.uuid)
    }

    @Test
    fun `emit is byte-identical to the manual pickle-assemble sequence for a class unit`() {
        val emitted = Scala3TastyEmitter().emit(CLASS_UNIT)

        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(CLASS_UNIT)
        val nameTable = names.toByteArray()
        val expectedTasty = TastyFileWriter.assemble(nameTable, asts)
        val expectedUuid = TastyFileWriter.uuidBytes(nameTable, asts)

        assertArrayEquals(expectedTasty, emitted.tastyBytes)
        assertArrayEquals(expectedUuid, emitted.uuid)
    }

    @Test
    fun `emit is byte-identical to the manual pickle-assemble sequence for an object unit`() {
        val emitted = Scala3TastyEmitter().emit(SOLO)

        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(SOLO)
        val nameTable = names.toByteArray()
        val expectedTasty = TastyFileWriter.assemble(nameTable, asts)
        val expectedUuid = TastyFileWriter.uuidBytes(nameTable, asts)

        assertArrayEquals(expectedTasty, emitted.tastyBytes)
        assertArrayEquals(expectedUuid, emitted.uuid)
    }

    @Test
    fun `writeTo a class unit writes exactly the tasty and no class file`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(CLASS_UNIT, tmp, createRootClassFile = false)

        assertTrue(Files.exists(tmp.resolve("kettle/emitted/Widget.tasty")))
        assertFalse(Files.exists(tmp.resolve("kettle/emitted/Widget.class")))
        assertEquals(listOf(tmp.resolve("kettle/emitted/Widget.tasty")), written)
    }

    @Test
    fun `writeTo an object unit writes the tasty plus an unattributed module class plus a MODULE_FACADE sidecar`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(SOLO, tmp, createRootClassFile = false)

        assertTrue(Files.exists(tmp.resolve("kettle/emitted/Solo.tasty")))
        val moduleClassPath = tmp.resolve($$"kettle/emitted/Solo$.class")
        assertTrue(Files.exists(moduleClassPath))
        assertFalse(
            String(Files.readAllBytes(moduleClassPath), Charsets.ISO_8859_1).contains("TASTY"),
            "the module class file must not carry the TASTY attribute (03-05 measurement)",
        )
        // 08-05: RuntimeBackingSpec.of() now returns a MODULE_FACADE spec for a plain object too, so the
        // sidecar RuntimeBackingPass later consumes to build a real MODULE$ is now also written here.
        val sidecarPath = tmp.resolve("kettle/emitted/Solo.module_facade.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertEquals(
            listOf(tmp.resolve("kettle/emitted/Solo.tasty"), moduleClassPath, sidecarPath),
            written,
        )
    }

    @Test
    fun `writeTo a facade unit writes an attributed root class plus tasty plus module class plus a MODULE_FACADE sidecar`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(TOPS, tmp, createRootClassFile = true)

        val tastyPath = tmp.resolve($$"kettle/emitted/Tops$package.tasty")
        val classPath = tmp.resolve($$"kettle/emitted/Tops$package.class")
        val moduleClassPath = tmp.resolve($$"kettle/emitted/Tops$package$.class")
        assertTrue(Files.exists(tastyPath))
        assertTrue(Files.exists(classPath))
        assertTrue(Files.exists(moduleClassPath))

        val classBytes = String(Files.readAllBytes(classPath), Charsets.ISO_8859_1)
        assertTrue(classBytes.contains("TASTY"), "the root class file must carry TASTY")
        assertTrue(classBytes.contains("Scala"), "the root class file must carry Scala")

        // 08-05: the $package facade now also gets a MODULE_FACADE sidecar (of() no longer returns null
        // for it), which RuntimeBackingPass consumes post-compile to build a real MODULE$ + forwarders.
        val sidecarPath = tmp.resolve($$"kettle/emitted/Tops$package.module_facade.kettle-backing")
        assertTrue(Files.exists(sidecarPath))
        assertEquals(listOf(tastyPath, classPath, moduleClassPath, sidecarPath), written)
    }

    @Test
    fun `writeTo creates missing package directories`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("does/not/exist/yet")
        Scala3TastyEmitter().writeTo(CLASS_UNIT, outDir, createRootClassFile = false)
        assertTrue(Files.exists(outDir.resolve("kettle/emitted/Widget.tasty")))
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val CLASS_UNIT =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = "Widget",
                classDef = Scala3ClassDef(PKG, "Widget", classParent = Scala3TypeRef.OBJECT),
            )

        val SOLO =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = "Solo",
                objectDef =
                    Scala3ObjectDef(
                        packageName = PKG,
                        simpleName = "Solo",
                        methods = listOf(Scala3DefDef("greet", Scala3TypeRef("java.lang", "String"))),
                    ),
            )

        val TOPS =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = $$"Tops$package",
                objectDef =
                    Scala3ObjectDef(
                        packageName = PKG,
                        simpleName = $$"Tops$package",
                        isSynthetic = true,
                        methods = listOf(Scala3DefDef("topFun", Scala3TypeRef("scala", "Int"))),
                    ),
            )
    }
}
