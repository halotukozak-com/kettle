package halotukozak.kettle.metadata

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.allocatedBytes
import halotukozak.kettle.util.onSmallStack
import halotukozak.kettle.util.sha256
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * The extraction result of real fixture jars is pinned by hash, so a change to how the extractor walks the
 * class entries cannot change the module or the diagnostics it produces.
 */
class ModuleExtractionScansTest {
    private fun render(result: MetadataExtractionResult): String = buildString {
        appendLine(result.module)
        for (d in result.diagnostics) appendLine("diagnostic ${d.subject} | ${d.reason} | ${d.location}")
    }

    private fun digestOf(target: Path): String =
        sha256(render(MetadataModuleExtractor.extractFrom(target, [kotlinStdlibJar])).toByteArray())

    @Test
    fun `extraction of the fixture jars is unchanged`() {
        val actual = mapOf(
            "core" to coreFixtureJar,
            "toy" to toyFixtureJar,
            "dataEnumSealed" to dataEnumSealedFixtureJar,
            "nested" to nestedClassifierFixtureJar,
            "reach" to reachFixtureJar,
        ).mapValues { (_, jar) -> digestOf(jar) }
        withClue(actual.toString()) { actual shouldEqual PINNED }
    }

    /** [count] empty classes without `@Metadata`, as an exploded directory root. */
    private fun writeEmptyClasses(root: Path, count: Int) {
        val dir = Files.createDirectories(root.resolve("gen"))
        for (i in 0 until count) {
            val writer = ClassWriter(0)
            writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "gen/C$i", null, "java/lang/Object", null)
            writer.visitEnd()
            Files.write(dir.resolve("C$i.class"), writer.toByteArray())
        }
    }

    @Test
    fun `every class of the target is read once`(
        @TempDir root: Path
    ) {
        writeEmptyClasses(root, READ_COUNT_CLASSES)
        val reads = mutableMapOf<String, Int>()
        val index = ClasspathIndex.of([root]) { location ->
            reads.merge(location.entryName.toString(), 1, Int::plus)
            Files.readAllBytes(root.resolve(location.entryName.toString()))
        }
        MetadataModuleExtractor(index).extract(root).diagnostics.size shouldEqual READ_COUNT_CLASSES
        withClue("reads per class: ${reads.values.groupingBy { it }.eachCount()}") {
            reads.size shouldEqual READ_COUNT_CLASSES
            reads.values.maxOrNull() shouldEqual 1
        }
    }

    private fun extractionAllocation(root: Path, classes: Int): Long {
        val index = ClasspathIndex.of([root])
        val extractor = MetadataModuleExtractor(index)
        var bytes = 0L
        var diagnostics = 0
        onSmallStack(STACK_BYTES) { bytes = allocatedBytes { diagnostics = extractor.extract(root).diagnostics.size } }
        diagnostics shouldEqual classes
        return bytes
    }

    @Test
    fun `allocation at most doubles with the number of classes`(
        @TempDir root: Path
    ) {
        val sizes = [2000, 4000, 8000]
        val allocations = sizes.map { n ->
            val dir = Files.createDirectories(root.resolve("n$n"))
            writeEmptyClasses(dir, n)
            extractionAllocation(dir, n)
        }
        for ([smaller, larger] in allocations.zipWithNext()) {
            withClue("allocation $smaller then $larger bytes for a doubled class count, all: $allocations") {
                (larger.toDouble() / smaller) shouldBeLessThan MAX_RATIO_PER_DOUBLING
            }
        }
        withClue("allocation for ${sizes.last()} classes") { allocations.last() shouldBeLessThan MAX_BYTES_AT_LARGEST }
    }

    private companion object {
        const val READ_COUNT_CLASSES = 50
        const val STACK_BYTES = 64L shl 20
        const val MAX_RATIO_PER_DOUBLING = 2.2
        const val MAX_BYTES_AT_LARGEST = 45L shl 20
        val PINNED: Map<String, String> = mapOf(
            "core" to
                "f5c5847069bf93b2deee825ea7645d7c735ae99c8d1ef213364bc2230b8ee2c1",
            "toy" to
                "abe733a6e98fed4ab76a4ca887f5521bd70a593b60e1a44e9cbf108bc1301630",
            "dataEnumSealed" to
                "300c48b750b043c594c6c0ad4f1d082fd34e08eb3f0d528d426b5999e2d14bff",
            "nested" to
                "c7ccc0b821010280794c493ca5796172f66ff9651e2cff74f14dad434a4285ac",
            "reach" to
                "93b852351463e63b0e1f1b738fc5f379e00d11d33e525ddd1ce22031e96662d8",
        )
    }
}
