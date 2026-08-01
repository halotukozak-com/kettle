package dev.kettle.testkit

import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class TastyQueryReadBackTest {

    companion object {
        private lateinit var outDir: Path
        private lateinit var inspector: TastyInspector

        @JvmStatic
        @BeforeAll
        fun compileFixture() {
            outDir = Files.createTempDirectory("kettle-readback-out")
            val result = ScalaOracle.compile(ScalaFixtures.placeholderSources(), outDir)
            check(result.success) { "fixture compilation failed:\n" + result.output }
            check(Files.exists(outDir.resolve(ScalaFixtures.PLACEHOLDER_TASTY_PATH))) {
                "no .tasty produced at " + ScalaFixtures.PLACEHOLDER_TASTY_PATH
            }
            inspector = TastyInspector.open(listOf(outDir, ScalaOracle.scala3LibraryJar))
        }
    }

    @Test
    fun `resolves the emitted class symbol`() {
        val cls = inspector.topLevelClass(ScalaFixtures.PLACEHOLDER_CLASS)
        assertEquals("Placeholder", cls.name().toString())
    }

    @Test
    fun `exposes declared members from the semantic model`() {
        val names = inspector.declaredNames(inspector.topLevelClass(ScalaFixtures.PLACEHOLDER_CLASS))
        assertTrue(names.containsAll(listOf("label", "count", "describe", "copy")), "declared members were: " + names)
    }

    @Test
    fun `exposes the case-class flag, which only TASTY carries`() {
        val cls = inspector.topLevelClass(ScalaFixtures.PLACEHOLDER_CLASS)
        assertTrue(cls.isCaseClass, "Placeholder should be seen as a case class")
    }

    @Test
    fun `exposes companion object members`() {
        val companion = inspector.moduleClass(ScalaFixtures.PLACEHOLDER_CLASS)
        val names = inspector.declaredNames(companion)
        assertTrue(names.contains("Default"), "companion members were: " + names)
    }

    @Test
    fun `exposes sealed hierarchy parent linkage`() {
        val markerA = inspector.topLevelClass(ScalaFixtures.MARKER_A_CLASS)
        val parents = inspector.parentNames(markerA)
        assertTrue(parents.any { it.contains("Marker") }, "parents were: " + parents)
    }

    @Test
    fun `fails loudly for a class that was never emitted`() {
        assertThrows(Exception::class.java) {
            inspector.topLevelClass("kettle.fixture.DoesNotExist")
        }
    }
}
