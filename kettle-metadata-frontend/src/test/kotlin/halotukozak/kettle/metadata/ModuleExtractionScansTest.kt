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
                "d8b73a2a198470c23352f0722a3ece1c3ac2b479360bb8e812e3f70e43646751",
            "toy" to
                "b6ebc25c980ff35969d1c65c3a0e58679aca729eb165a5e582b67db0a59442b4",
            "dataEnumSealed" to
                "770a4e835a616706a137ce72a3803f9cf8801b56012fbdbe69c7cad12e33d3a6",
            "nested" to
                "7b276c12e0d96d4fd332b3f163557c60c81d6657d4f510a150cf8070afb8558c",
            "reach" to
                "0a839a65ee371aa799164c051c4a5f556dbd5138f9e487327748ff26d43b441f",
        )
    }
}
