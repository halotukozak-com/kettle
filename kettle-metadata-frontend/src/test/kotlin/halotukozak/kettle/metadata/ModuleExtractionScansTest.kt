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
                "4773ff2a63f277a064cceb4fa0c5cad7ba2682a1253d8e27a3236983f0b00b4b",
            "toy" to
                "3c0c7546504985b3b2075ead0397b15f97adb9712dfcec8a0becc2f13f65ed10",
            "dataEnumSealed" to
                "1080e756cb58838e68a15aac34527c2bca5fe039c4ac773beaf315672b253e5b",
            "nested" to
                "14c1a7369b410df0cf0a5c629899743a5ac1852ad6c98f817dd1a4ea83adaeb4",
            "reach" to
                "f851fd39269cb55fb160f553e76609f59c9a831809f20e5792f63df57440e0ed",
        )
    }
}
