package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real kotlinc -> Kettle derivation proving the KMP `X.common.kt` file-naming
 * convention derives a legal `$package` facade module instead of being skipped.
 *
 * KMP source sets name a file `Handler.common.kt` so that the common and platform-specific declarations
 * for the same logical unit land in one JVM facade (kotlinc itself would otherwise mint two different
 * `XKt` classes). The extra dot in the file name used to produce an illegal JVM internal name for the
 * derived Scala module and silently dropped the whole unit from the derived jar.
 */
class DottedSourceFileFacadeAcceptanceTest {
    companion {
        //language=kotlin
        const val SOURCE = """
            package kettle.dottedfile

            typealias Handler = (Int) -> String

            fun twice(h: Handler, n: Int): String = h(n) + h(n)

            val GREETING: String = "hi"
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.fromFiles(
        tmp,
        [
            Files.createDirectories(tmp.resolve("src")).resolve("Handlers.common.kt").also {
                Files.writeString(it, SOURCE.trimIndent())
            },
        ],
    )

    @Test
    fun `a dotted source file derives a legal facade module`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        println("DOTTED-PRODUCER-TASTY: " + out.files.filter { it.endsWith(".tasty") })
        out.files shouldContain $$"kettle/dottedfile/Handlers_common$package.tasty"
        withClue("an illegal dotted facade name leaked into the output") {
            out.files.filter { $$"Handlers.common$package" in it }.shouldBeEmpty()
        }
    }
}
