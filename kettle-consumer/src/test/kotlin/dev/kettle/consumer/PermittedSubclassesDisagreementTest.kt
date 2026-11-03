package dev.kettle.consumer

import dev.kettle.mapper.mapped
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.tree.ClassNode
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream
import kotlin.io.path.readBytes

/**
 * Real-bytecode consumer-path proofs for the `PermittedSubclasses`/`@Metadata` precedence rule: the
 * unmodified `dataEnumSealedFixture` jar keeps sealing, and an ASM-patched copy whose `Shape.class`
 * `PermittedSubclasses` attribute disagrees with `@Metadata` refuses to seal instead.
 */
class PermittedSubclassesDisagreementTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataEnumSealedFixture.jar")
            ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private val shapeEntry = "kettle/dataenum/Shape.class"

    private fun sha256(path: Path): String =
        MessageDigest.getInstance("SHA-256").digest(path.readBytes()).joinToString("") {
            "%02x".format(it)
        }

    /**
     * A fresh COPY of [dataEnumSealedFixtureJar] with [shapeEntry] rewritten by [mutate], every other entry
     * copied byte-for-byte. The original fixture jar is opened read-only and never mutated.
     */
    private fun patchedJar(out: Path, mutate: (MutableList<String>) -> Unit): Path {
        val entries = ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.associate { entry ->
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                entry.name to if (entry.name == shapeEntry) patchedShapeBytes(bytes, mutate) else bytes
            }
        }
        Files.createDirectories(out.parent)
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in entries.keys.sorted()) {
                val zipEntry = ZipEntry(name)
                zipEntry.time = 0L
                zos.putNextEntry(zipEntry)
                zos.write(entries.getValue(name))
                zos.closeEntry()
            }
        }
        return out
    }

    private fun patchedShapeBytes(original: ByteArray, mutate: (MutableList<String>) -> Unit): ByteArray {
        val node = ClassNode()
        ClassReader(original).accept(node, 0)
        val permitted = node.permittedSubclasses.orEmpty().toMutableList()
        mutate(permitted)
        node.permittedSubclasses = permitted
        val writer = ClassWriter(0)
        node.accept(writer)
        return writer.toByteArray()
    }

    @Test
    fun `real fixture -- Shape and Polygon keep sealing with PermittedSubclasses consumed`() {
        val originalHashBefore = sha256(dataEnumSealedFixtureJar)
        val result = MetadataModuleExtractor.extractFrom(dataEnumSealedFixtureJar, [kotlinStdlibJar])
        val shapeDecl = result.module.files
            .flatMap { it.classes }
            .single { it.simpleName == Name("Shape") }
        assertTrue(
            shapeDecl.permittedSubclasses.isNotEmpty(),
            "expected the real fixture's Shape to carry a non-empty PermittedSubclasses",
        )

        val mapped = result.module.mapped()
        assertFalse(
            mapped.unsupported.any { it.reason.contains("PermittedSubclasses") },
            "expected no PermittedSubclasses-related refusal on the clean fixture, got: ${mapped.unsupported}",
        )
        val shapeClassDef = mapped.units
            .first { it.unit.classDef?.simpleName == Name("Shape") }
            .unit.classDef!!
        val polygonClassDef = mapped.units
            .first { it.unit.classDef?.simpleName == Name("Polygon") }
            .unit.classDef!!
        assertTrue(shapeClassDef.isSealed, "expected Shape to stay sealed")
        assertTrue(polygonClassDef.isSealed, "expected Polygon to stay sealed")

        assertEquals(
            originalHashBefore,
            sha256(dataEnumSealedFixtureJar),
            "the original fixture jar must never be mutated by this test",
        )
    }

    @Test
    fun `a PermittedSubclasses list missing a real child refuses to seal Shape`(
        @TempDir tmp: Path
    ) {
        val originalHashBefore = sha256(dataEnumSealedFixtureJar)
        var removed = ""
        val patched = patchedJar(tmp.resolve("missing-child.jar")) { permitted ->
            removed = permitted.removeAt(0)
        }
        val module = MetadataModuleExtractor.extractFrom(patched, [kotlinStdlibJar]).module
        val mapped = module.mapped()

        val refusals = mapped.unsupported.filter {
            it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE &&
                it.declarationName.toString().contains("Shape")
        }
        assertEquals(1, refusals.size, "expected exactly one Shape refusal, got: ${mapped.unsupported}")
        val reason = refusals.single().reason
        assertTrue(reason.contains("PermittedSubclasses"), "got: $reason")
        assertTrue(reason.contains(removed), "expected reason to name the removed entry '$removed', got: $reason")

        val shapeClassDef = mapped.units
            .first { it.unit.classDef?.simpleName == Name("Shape") }
            .unit.classDef!!
        assertFalse(shapeClassDef.isSealed, "expected Shape to be emitted unsealed")

        assertEquals(
            originalHashBefore,
            sha256(dataEnumSealedFixtureJar),
            "the original fixture jar must never be mutated",
        )
    }

    @Test
    fun `a PermittedSubclasses list with an unknown extra entry refuses to seal Shape`(
        @TempDir tmp: Path
    ) {
        val originalHashBefore = sha256(dataEnumSealedFixtureJar)
        val patched = patchedJar(tmp.resolve("extra-child.jar")) { permitted ->
            permitted.add("kettle/dataenum/Phantom")
        }
        val module = MetadataModuleExtractor.extractFrom(patched, [kotlinStdlibJar]).module
        val mapped = module.mapped()

        val refusals = mapped.unsupported.filter {
            it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE &&
                it.declarationName.toString().contains("Shape")
        }
        assertEquals(1, refusals.size, "expected exactly one Shape refusal, got: ${mapped.unsupported}")
        val reason = refusals.single().reason
        assertTrue(reason.contains("kettle/dataenum/Phantom"), "got: $reason")

        val shapeClassDef = mapped.units
            .first { it.unit.classDef?.simpleName == Name("Shape") }
            .unit.classDef!!
        assertFalse(shapeClassDef.isSealed, "expected Shape to be emitted unsealed")

        assertEquals(
            originalHashBefore,
            sha256(dataEnumSealedFixtureJar),
            "the original fixture jar must never be mutated",
        )
    }
}
