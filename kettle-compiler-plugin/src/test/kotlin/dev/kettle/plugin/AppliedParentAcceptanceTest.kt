package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * IR-plugin-path counterpart to the metadata path's already-fixed `AppliedIntRepo` proof: a class
 * implementing a generic interface with a fully concrete type argument (`identTpt` writing the
 * semantic APPLIEDtype tag, not the crashing APPLIEDtpt one) for the literal `class X : Interface<Concrete>` shape.
 */
class AppliedParentAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE = """
            package kettle.plugin.appliedparent

            interface Box<T> {
                fun get(): T
            }

            class StringBox(private val s: String) : Box<String> {
                override fun get(): String = s
            }
            """
    }

    @Test
    fun `class X extending Interface of Concrete derives, compiles, and executes on the IR-plugin path`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "StringBox.kt" to FIXTURE.trimIndent())
        val located = out.kettleWarnings.filter { it.contains("StringBox") }
        assertTrue(
            located.isEmpty(),
            "expected no located diagnostic for StringBox; warnings: ${out.kettleWarnings}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "StringBoxConsumer.scala" to
                    """
                    package kettle.consumer.appliedparent
                    import kettle.plugin.appliedparent.StringBox

                    object StringBoxConsumer:
                      def run: String = new StringBox("hi").get()
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertTrue(
            compiled.success,
            "MEASURED: class StringBox : Box<String> (an APPLIEDtype in a class's own PARENT position) " +
                "compiles on the IR-plugin path.\n\n${compiled.output}",
        )
        assertFalse(
            compiled.output.contains("scala.MatchError: 162"),
            "the APPLIEDtpt/162 crash must stay ABSENT on the IR-plugin path.\n\n${compiled.output}",
        )

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.appliedparent.StringBoxConsumer",
            "run",
        ) as String
        assertEquals("hi", result, "expected new StringBox(\"hi\").get() to read back as \"hi\"; got: $result")
    }
}
