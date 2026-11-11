package dev.kettle.testkit

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldExist
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.nio.file.Files
import java.nio.file.Path

class TastyQueryReadBackTest {
    companion {
        private lateinit var outDir: Path
        private lateinit var inspector: TastyInspector

        @BeforeAll
        fun compileFixture() {
            outDir = Files.createTempDirectory("kettle-readback-out")
            val result = ScalaOracle.compile(ScalaFixtures.placeholderSources(), outDir)
            check(result.success) { "fixture compilation failed:\n" + result.output }
            check(Files.exists(outDir.resolve(ScalaFixtures.PLACEHOLDER_TASTY_PATH))) {
                "no .tasty produced at " + ScalaFixtures.PLACEHOLDER_TASTY_PATH
            }
            inspector = TastyInspector.open([outDir, ScalaOracle.scala3LibraryJar])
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
        names shouldContainAll ["label", "count", "describe", "copy"]
    }

    @Test
    fun `exposes the case-class flag, which only TASTY carries`() {
        val cls = inspector.topLevelClass(ScalaFixtures.PLACEHOLDER_CLASS)
        withClue("Placeholder should be seen as a case class") {
            cls.isCaseClass.shouldBeTrue()
        }
    }

    @Test
    fun `exposes companion object members`() {
        val companion = inspector.moduleClass(ScalaFixtures.PLACEHOLDER_CLASS)
        val names = inspector.declaredNames(companion)
        names shouldContain "Default"
    }

    @Test
    fun `exposes sealed hierarchy parent linkage`() {
        val markerA = inspector.topLevelClass(ScalaFixtures.MARKER_A_CLASS)
        val parents = inspector.parentNames(markerA)
        parents.shouldExist { it.contains("Marker") }
    }

    @Test
    fun `fails loudly for a class that was never emitted`() {
        assertThrows<Exception> {
            inspector.topLevelClass("kettle.fixture.DoesNotExist")
        }
    }
}
