package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 21 / CPARITY-02/03: grep-hard proof that the data/enum/sealed fixture jar (`kettle.dataenum.*`)
 * is a genuinely un-Kettled, plain-kotlinc-built, UNSIGNED jar that structurally carries every locked
 * construct this phase needs, and that the bodied enum entry's ASM `InnerClasses` signal is exactly the
 * shape 21-02's `KEnumEntry.hasBodyOverride` wiring depends on.
 *
 * PERMANENT — ships in CI as a regression guard, like `CoreFixtureHygieneTest`. Ticks no requirement ID.
 */
class DataEnumSealedFixtureHygieneTest {
    private val dataEnumSealedFixtureJarPath: Path by lazy {
        val raw =
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error(
                    "kettle.dataEnumSealedFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
                )
        Path.of(raw)
    }

    private fun classNode(entryName: String): ClassNode {
        ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
            val entry = zip.getEntry(entryName) ?: error("$entryName not found in jar")
            val bytes = zip.getInputStream(entry).use { it.readBytes() }
            val node = ClassNode()
            ClassReader(bytes).accept(node, ClassReader.SKIP_CODE)
            return node
        }
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.dataEnumSealedFixture.jar"))
        assertTrue(
            Files.exists(dataEnumSealedFixtureJarPath),
            "data/enum/sealed fixture jar does not exist: $dataEnumSealedFixtureJarPath",
        )
        ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            assertTrue(names.none { it.contains("dev/kettle") }, "found a dev/kettle entry: $names")
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            val classEntries = names.filter { it.endsWith(".class") }
            assertTrue(classEntries.isNotEmpty(), "no .class entries found in the jar: $names")
            classEntries.forEach { entryName ->
                val entry = zip.getEntry(entryName) ?: error("$entryName not found in jar")
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val text = String(bytes, StandardCharsets.ISO_8859_1)
                assertFalse(text.contains("TASTY"), "$entryName unexpectedly contains the ASCII bytes 'TASTY'")
                assertFalse(text.contains("dev/kettle"), "$entryName unexpectedly contains 'dev/kettle'")
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            val signatureEntries = names.filter { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) }
            assertTrue(signatureEntries.isEmpty(), "found signing entries, jar must be unsigned: $signatureEntries")
            val mrjarEntries = names.filter { it.startsWith("META-INF/versions/") }
            assertTrue(
                mrjarEntries.isEmpty(),
                "found META-INF/versions/ entries, jar must be single-release: $mrjarEntries",
            )
        }
    }

    @Test
    fun `all ten locked class entries are present`() {
        ZipFile(dataEnumSealedFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            val expected =
                listOf(
                    "kettle/dataenum/Money.class",
                    "kettle/dataenum/Ratio.class",
                    "kettle/dataenum/Palette.class",
                    "kettle/dataenum/Palette\$GREEN.class",
                    "kettle/dataenum/Suit.class",
                    "kettle/dataenum/Shape.class",
                    "kettle/dataenum/Circle.class",
                    "kettle/dataenum/Polygon.class",
                    "kettle/dataenum/Square.class",
                    "kettle/dataenum/Triangle.class",
                )
            expected.forEach { assertTrue(it in names, "missing $it: $names") }
        }
    }

    @Test
    fun `Palette's InnerClasses attribute lists only the bodied GREEN entry`() {
        val node = classNode("kettle/dataenum/Palette.class")
        val innerClassNames = node.innerClasses.map { it.name }
        // MEASURED (this test, real kotlinc 2.4.0): the bodied entry compiles to its own anonymous
        // subclass, listed in the owner's own ASM InnerClasses record; the plain entries are not.
        assertTrue(
            "kettle/dataenum/Palette\$GREEN" in innerClassNames,
            "expected kettle/dataenum/Palette\$GREEN in InnerClasses, got $innerClassNames",
        )
        assertFalse(
            "kettle/dataenum/Palette\$RED" in innerClassNames,
            "did not expect kettle/dataenum/Palette\$RED in InnerClasses, got $innerClassNames",
        )
        assertFalse(
            "kettle/dataenum/Palette\$BLUE" in innerClassNames,
            "did not expect kettle/dataenum/Palette\$BLUE in InnerClasses, got $innerClassNames",
        )
        // Record the measured shape so it is falsifiable: a future kotlinc change to this InnerClasses
        // record fails HERE, not four plans later against a confusing rung-3 symptom.
        println("MEASURED Palette InnerClasses: $innerClassNames")
    }

    @Test
    fun `Shape and Polygon are abstract, their leaves are not, and the two-file split is real`() {
        val shape = classNode("kettle/dataenum/Shape.class")
        val polygon = classNode("kettle/dataenum/Polygon.class")
        val circle = classNode("kettle/dataenum/Circle.class")
        val square = classNode("kettle/dataenum/Square.class")
        val triangle = classNode("kettle/dataenum/Triangle.class")

        assertTrue((shape.access and Opcodes.ACC_ABSTRACT) != 0, "Shape.class must carry ACC_ABSTRACT")
        assertTrue((polygon.access and Opcodes.ACC_ABSTRACT) != 0, "Polygon.class must carry ACC_ABSTRACT")
        assertFalse((circle.access and Opcodes.ACC_ABSTRACT) != 0, "Circle.class must not carry ACC_ABSTRACT")
        assertFalse((square.access and Opcodes.ACC_ABSTRACT) != 0, "Square.class must not carry ACC_ABSTRACT")
        assertFalse((triangle.access and Opcodes.ACC_ABSTRACT) != 0, "Triangle.class must not carry ACC_ABSTRACT")

        assertEquals("Shape.kt", shape.sourceFile, "Shape.class must report SourceFile=Shape.kt")
        assertEquals("Shape.kt", circle.sourceFile, "Circle.class must report SourceFile=Shape.kt")
        assertEquals("Shape.kt", polygon.sourceFile, "Polygon.class must report SourceFile=Shape.kt")
        assertEquals("ShapeExtras.kt", square.sourceFile, "Square.class must report SourceFile=ShapeExtras.kt")
        assertEquals("ShapeExtras.kt", triangle.sourceFile, "Triangle.class must report SourceFile=ShapeExtras.kt")
    }
}
