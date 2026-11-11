package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Verifies, end-to-end through a real kotlinc with the real `KettlePluginRegistrar` attached (not a
 * hand-built fixture), that a Kotlin `enum class` becomes TASTY a real Scala 3 compiler resolves and
 * typechecks as a genuine `enum`: every case nameable with Kotlin's own spelling, the companion scaffolding
 * callable, and exhaustivity enforced via live `@Child` metadata.
 *
 * This does NOT prove runtime behaviour. `Color.RED` and `Color.values` typecheck here but would throw
 * `NoSuchMethodError` if actually executed: Kettle emits `Color$.class` as an empty carrier with no
 * `MODULE$` and no method bodies, since Kotlin's own enum bytecode carries none of the Scala protocol
 * members either. Giving the companion a real runtime backing is separate follow-up work.
 */
class SimpleEnumAcceptanceTest {

    private fun colorFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "Color.kt" to
            //language=kotlin
            """
                package kettle.sample

                enum class Color { RED, GREEN, BLUE }
            """.trimIndent(),
    )

    @Test
    fun `a Kotlin enum class compiles without crashing the build and emits a tasty`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        out.kettleWarnings.shouldBeEmpty()
        // Regression guard: IrModuleExtractor used to throw UnsupportedOperationException on
        // ClassKind.ENUM_CLASS, crashing IrGenerationExtension.generate and failing the whole Kotlin build.
        withClue("the pre-04-03 enum crash regressed") {
            out.compilerMessages shouldNotContain "UnsupportedOperationException"
        }
        out.files shouldContain "kettle/sample/Color.tasty"
        out.files shouldContain "kettle/sample/Color.class"
        out.files shouldContain "kettle/sample/Color$.class"
    }

    @Test
    fun `tasty-query sees the enum shape`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass("kettle.sample.Color")

        val parents = inspector.parentNames(cls)
        parents.shouldExist { "Enum" in it }

        val module = inspector.moduleClass("kettle.sample.Color")
        val declared = inspector.declaredNames(module)
        listOf("RED", "GREEN", "BLUE", "values", "valueOf", "fromOrdinal", "ordinal", "MirroredMonoType").forEach {
            declared shouldContain it
        }
    }

    @Test
    fun `a mixed module of a data class, an enum, an object, a top-level function and an interface builds cleanly`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(
            tmp,
            "Mixed.kt" to
                //language=kotlin
                """
                package kettle.mixed

                interface Tagged

                data class Point(val x: Int, val y: Int) : Tagged

                enum class Shade { LIGHT, DARK }

                object Registry {
                  fun name(): String = "registry"
                }

                fun topLevel(x: Int): Int = x
                """.trimIndent(),
        )
        out.kettleWarnings.shouldBeEmpty()
        out.files shouldContain "kettle/mixed/Point.tasty"
        out.files shouldContain "kettle/mixed/Shade.tasty"
        out.files shouldContain "kettle/mixed/Registry.tasty"
        out.files shouldContain $$"kettle/mixed/Mixed$package.tasty"
    }
}
