package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.shouldBeAbstract
import halotukozak.kettle.testkit.testing.shouldBeFreeOfKettleMarkers
import halotukozak.kettle.testkit.testing.shouldBeSingleReleaseJar
import halotukozak.kettle.testkit.testing.shouldBeUnsignedJar
import halotukozak.kettle.testkit.testing.shouldHaveSourceFile
import halotukozak.kettle.testkit.testing.shouldNotBeAbstract
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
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
        val raw = withClue(
            "kettle.dataEnumSealedFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
        }
        Path.of(raw)
    }

    private fun classNode(entryName: String): ClassNode = ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
        val entry = withClue("$entryName not found in jar") { zip[entryName].shouldNotBeNull() }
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
        names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
            val classEntries = zip.classFiles().names
            classEntries.shouldNotBeEmpty()
            for (entryName in classEntries) {
                val bytes = withClue("$entryName not found in jar") { zip.getBytes(entryName).shouldNotBeNull() }
                val text = bytes.toString(StandardCharsets.ISO_8859_1)
                text shouldBeFreeOfKettleMarkers entryName
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        val names = ZipFile(dataEnumSealedFixtureJarPath.toFile()).names
        names.shouldBeUnsignedJar()
        names.shouldBeSingleReleaseJar()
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
        names shouldContainAll expected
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

        shape.shouldBeAbstract()
        polygon.shouldBeAbstract()
        circle.shouldNotBeAbstract()
        square.shouldNotBeAbstract()
        triangle.shouldNotBeAbstract()

        shape shouldHaveSourceFile "Shape.kt"
        circle shouldHaveSourceFile "Shape.kt"
        polygon shouldHaveSourceFile "Shape.kt"
        square shouldHaveSourceFile "ShapeExtras.kt"
        triangle shouldHaveSourceFile "ShapeExtras.kt"
    }
}
