package dev.kettle.testkit

import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Grep-hard proof that the data/enum/sealed fixture jar (`kettle.dataenum.*`) is a genuinely un-Kettled,
 * plain-kotlinc-built, unsigned jar that structurally carries every construct these tests need, and that
 * the bodied enum entry's ASM `InnerClasses` signal is exactly the shape `KEnumEntry.hasBodyOverride`
 * depends on. Ships in CI as a regression guard.
 */
class DataEnumSealedFixtureHygieneTest {
    private val dataEnumSealedFixtureJarPath: Path by lazy {
        val raw = System.getProperty("kettle.dataEnumSealedFixture.jar") ?: error(
            "kettle.dataEnumSealedFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        )
        Path.of(raw)
    }

    private fun classNode(entryName: String): ClassNode = ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
        val entry = zip[entryName] ?: error("$entryName not found in jar")
        val bytes = zip.getInputStream(entry).use { it.readBytes() }
        val node = ClassNode()
        ClassReader(bytes).accept(node, ClassReader.SKIP_CODE)
        node
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
        dataEnumSealedFixtureJarPath.shouldExist()
        val names = ZipFile(dataEnumSealedFixtureJarPath.toFile()).names
        names.filter { "dev/kettle" in it }.shouldBeEmpty()
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
            val classEntries = zip.classFiles().names
            withClue("no .class entries found in the jar") {
                classEntries.shouldNotBeEmpty()
            }
            for (entryName in classEntries) {
                val bytes = zip.getBytes(entryName) ?: error("$entryName not found in jar")
                val text = bytes.toString(StandardCharsets.ISO_8859_1)
                withClue(entryName) {
                    text shouldNotContain "TASTY"
                    text shouldNotContain "dev/kettle"
                }
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        val names = ZipFile(dataEnumSealedFixtureJarPath.toFile()).names
        val signatureEntries = names.filter { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) }
        withClue("jar must be unsigned") {
            signatureEntries.shouldBeEmpty()
        }
        val mrjarEntries = names.filter { it.startsWith("META-INF/versions/") }
        withClue("jar must be single-release") {
            mrjarEntries.shouldBeEmpty()
        }
    }

    @Test
    fun `all ten locked class entries are present`() {
        val names = ZipFile(dataEnumSealedFixtureJarPath.toFile()).names
        val expected = [
            "kettle/dataenum/Money.class",
            "kettle/dataenum/Ratio.class",
            "kettle/dataenum/Palette.class",
            $$"kettle/dataenum/Palette$GREEN.class",
            "kettle/dataenum/Suit.class",
            "kettle/dataenum/Shape.class",
            "kettle/dataenum/Circle.class",
            "kettle/dataenum/Polygon.class",
            "kettle/dataenum/Square.class",
            "kettle/dataenum/Triangle.class",
        ]
        for (it in expected) {
            names shouldContain it
        }
    }

    @Test
    fun `Palette's InnerClasses attribute lists only the bodied GREEN entry`() {
        val node = classNode("kettle/dataenum/Palette.class")
        val innerClassNames = node.innerClasses.map { it.name }
        // The bodied entry compiles to its own anonymous subclass, listed in the owner's own ASM
        // InnerClasses record; the plain entries are not.
        innerClassNames shouldContain $$"kettle/dataenum/Palette$GREEN"
        innerClassNames shouldNotContain $$"kettle/dataenum/Palette$RED"
        innerClassNames shouldNotContain $$"kettle/dataenum/Palette$BLUE"
        // Record the shape so a future kotlinc change to this InnerClasses record fails here, not later
        // against a confusing downstream symptom.
        println("MEASURED Palette InnerClasses: $innerClassNames")
    }

    @Test
    fun `Shape and Polygon are abstract, their leaves are not, and the two-file split is real`() {
        val shape = classNode("kettle/dataenum/Shape.class")
        val polygon = classNode("kettle/dataenum/Polygon.class")
        val circle = classNode("kettle/dataenum/Circle.class")
        val square = classNode("kettle/dataenum/Square.class")
        val triangle = classNode("kettle/dataenum/Triangle.class")

        withClue("Shape.class must carry ACC_ABSTRACT") {
            (shape.access and Opcodes.ACC_ABSTRACT) shouldNotBe 0
        }
        withClue("Polygon.class must carry ACC_ABSTRACT") {
            (polygon.access and Opcodes.ACC_ABSTRACT) shouldNotBe 0
        }
        withClue("Circle.class must not carry ACC_ABSTRACT") {
            (circle.access and Opcodes.ACC_ABSTRACT) shouldBe 0
        }
        withClue("Square.class must not carry ACC_ABSTRACT") {
            (square.access and Opcodes.ACC_ABSTRACT) shouldBe 0
        }
        withClue("Triangle.class must not carry ACC_ABSTRACT") {
            (triangle.access and Opcodes.ACC_ABSTRACT) shouldBe 0
        }

        withClue("Shape.class must report SourceFile=Shape.kt") {
            shape.sourceFile shouldBe "Shape.kt"
        }
        withClue("Circle.class must report SourceFile=Shape.kt") {
            circle.sourceFile shouldBe "Shape.kt"
        }
        withClue("Polygon.class must report SourceFile=Shape.kt") {
            polygon.sourceFile shouldBe "Shape.kt"
        }
        withClue("Square.class must report SourceFile=ShapeExtras.kt") {
            square.sourceFile shouldBe "ShapeExtras.kt"
        }
        withClue("Triangle.class must report SourceFile=ShapeExtras.kt") {
            triangle.sourceFile shouldBe "ShapeExtras.kt"
        }
    }
}
