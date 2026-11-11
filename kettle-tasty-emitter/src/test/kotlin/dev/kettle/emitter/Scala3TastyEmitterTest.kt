package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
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
        assertArrayEquals(TastyFileWriter.uuidBytes(names, asts), emitted.uuid)
    }

    @Test
    fun `emit is byte-identical to the manual pickle-assemble sequence for a class unit`() {
        val emitted = Scala3TastyEmitter().emit(CLASS_UNIT)

        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(CLASS_UNIT)
        val expectedTasty = TastyFileWriter.assemble(names, asts)
        val expectedUuid = TastyFileWriter.uuidBytes(names, asts)

        assertArrayEquals(expectedTasty, emitted.tastyBytes)
        assertArrayEquals(expectedUuid, emitted.uuid)
    }

    @Test
    fun `emit is byte-identical to the manual pickle-assemble sequence for an object unit`() {
        val emitted = Scala3TastyEmitter().emit(SOLO)

        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(SOLO)
        val expectedTasty = TastyFileWriter.assemble(names, asts)
        val expectedUuid = TastyFileWriter.uuidBytes(names, asts)

        assertArrayEquals(expectedTasty, emitted.tastyBytes)
        assertArrayEquals(expectedUuid, emitted.uuid)
    }

    @Test
    fun `writeTo a class unit writes exactly the tasty and no class file`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(CLASS_UNIT, tmp, createRootClassFile = false)

        tmp.resolve("kettle/emitted/Widget.tasty").shouldExist()
        tmp.resolve("kettle/emitted/Widget.class").shouldNotExist()
        assertEquals(listOf(tmp.resolve("kettle/emitted/Widget.tasty")), written)
    }

    @Test
    fun `writeTo an object unit writes the tasty plus an unattributed module class plus a MODULE_FACADE sidecar`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(SOLO, tmp, createRootClassFile = false)

        tmp.resolve("kettle/emitted/Solo.tasty").shouldExist()
        val moduleClassPath = tmp.resolve($$"kettle/emitted/Solo$.class")
        moduleClassPath.shouldExist()
        withClue("the module class file must not carry the TASTY attribute (03-05 measurement)") {
            Files.readAllBytes(moduleClassPath).toString(Charsets.ISO_8859_1) shouldNotContain "TASTY"
        }
        // 08-05: RuntimeBackingSpec.of() now returns a MODULE_FACADE spec for a plain object too, so the
        // sidecar RuntimeBackingPass later consumes to build a real MODULE$ is now also written here.
        val sidecarPath = tmp.resolve("kettle/emitted/Solo.module_facade.kettle-backing")
        sidecarPath.shouldExist()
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
        tastyPath.shouldExist()
        classPath.shouldExist()
        moduleClassPath.shouldExist()

        val classBytes = Files.readAllBytes(classPath).toString(Charsets.ISO_8859_1)
        withClue("the root class file must carry TASTY") {
            classBytes shouldContain "TASTY"
        }
        withClue("the root class file must carry Scala") {
            classBytes shouldContain "Scala"
        }

        // 08-05: the $package facade now also gets a MODULE_FACADE sidecar (of() no longer returns null
        // for it), which RuntimeBackingPass consumes post-compile to build a real MODULE$ + forwarders.
        val sidecarPath = tmp.resolve($$"kettle/emitted/Tops$package.module_facade.kettle-backing")
        sidecarPath.shouldExist()
        assertEquals(listOf(tastyPath, classPath, moduleClassPath, sidecarPath), written)
    }

    @Test
    fun `writeTo creates missing package directories`(
        @TempDir tmp: Path,
    ) {
        val outDir = tmp.resolve("does/not/exist/yet")
        Scala3TastyEmitter().writeTo(CLASS_UNIT, outDir, createRootClassFile = false)
        outDir.resolve("kettle/emitted/Widget.tasty").shouldExist()
    }

    companion {
        val PKG = NES("kettle.emitted")

        val CLASS_UNIT = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES("Widget"),
            classDef = Scala3ClassDef(PKG, NES("Widget"), classParent = Scala3TypeRef.OBJECT),
        )

        val SOLO = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES("Solo"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("Solo"),
                methods = [Scala3DefDef(NES("greet"), Scala3TypeRef.STRING)],
            ),
        )

        val TOPS = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES($$"Tops$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES($$"Tops$package"),
                isSynthetic = true,
                methods = [Scala3DefDef(NES("topFun"), Scala3TypeRef.INT)],
            ),
        )
    }
}
