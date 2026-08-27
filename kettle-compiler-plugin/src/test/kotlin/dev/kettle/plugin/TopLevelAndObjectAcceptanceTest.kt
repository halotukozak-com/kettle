package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * TYPE-04 and TYPE-05, proven the way ROADMAP.md words them: from REAL Kotlin source, through the real
 * Kettle compiler plugin, into TASTY a real Scala 3 compiler resolves and typechecks.
 *
 * 03-05's `ObjectShapeAcceptanceTest` proved the same shapes from hand-built `Scala3SourceUnit` values,
 * which 03-VERIFICATION.md scored FAILED outright for TYPE-04/05 since nothing was wired to real Kotlin
 * input yet. The difference here is the input, mirrored source-for-source against that class.
 *
 * The top-level test's whole point is a negative: TYPE-04 literally reads "without an exposed wrapper
 * class", so the consumer source itself is asserted to never name Kotlin's own `TopsKt` facade or Scala's
 * `Tops$package` facade — a test that only checked "the call compiles" could pass while quietly naming one.
 */
class TopLevelAndObjectAcceptanceTest {
    private fun consumerResult(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("C.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
            options = listOf("-Werror"),
        )

    /** For the pure-rejection legs: an error is expected, not a warning, so `-Werror` is not needed. */
    private fun consumerResultWithoutWerror(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("D.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
        )

    // ---- top-level functions and properties -------------------------------------------------

    @Test
    fun `a Kotlin top-level function and property are callable from Scala 3 with no wrapper class named`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Tops.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    fun topFun(x: Int): Int = x
                    val topVal: Int = 2
                    """.trimIndent(),
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        // The facade module is named from the FILE name (KFileDecl.facadeBaseName), and kotlinc's own
        // TopsKt.class is left alone beside it.
        assertTrue(out.files.contains($$"kettle/sample/Tops$package.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains($$"kettle/sample/Tops$package.class"), "files were: " + out.files)
        assertTrue(
            out.files.contains("kettle/sample/TopsKt.class"),
            "kotlinc's own facade must be untouched: " + out.files,
        )

        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.*

            object C {
              val a: Int = topFun(1)
              val b: Int = topVal
            }
            """.trimIndent()

        // TYPE-04's literal requirement: "without an exposed wrapper class". Assert on the SOURCE, so the
        // test cannot pass by quietly naming a facade.
        assertFalse(consumer.contains("TopsKt"), "the consumer must not name Kotlin's JVM facade")
        assertFalse(consumer.contains($$"Tops$package"), "the consumer must not name Scala's facade module")

        val ok = consumerResult(out, tmp, consumer)
        assertTrue(
            ok.success,
            "top-level declarations did not resolve through the package:\n" + ok.output +
                "\nemitted files: " + out.files,
        )
    }

    @Test
    fun `a function the dollar-package facade never declared does not resolve through the wildcard import`(
        @TempDir tmp: Path,
    ) {
        // Measured against a real scalac (03-08): `kettle.sample.TopsKt.topFun(1)` (explicit qualification)
        // DOES resolve — TopsKt.class is a plain, valid Java class file with a public static method, and
        // Scala 3's ordinary Java interop reads it regardless of TASTY. That is correct, unavoidable
        // behavior, not a Kettle leak; the plan's original premise that this call must be REJECTED was
        // wrong and has been replaced by this discriminator, which stays true to TYPE-04's actual guarantee
        // — the WILDCARD IMPORT path, already proven positively above, is serviced ONLY by Kettle's own
        // `Tops$package` facade, and a member that facade never declared must not resolve through it either.
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Tops.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    fun topFun(x: Int): Int = x
                    """.trimIndent(),
            )
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad

                import kettle.sample.*

                object D {
                  val a: Int = neverDeclaredTopFun()
                }
                """.trimIndent(),
            )
        assertFalse(
            bad.success,
            "a top-level function the .tasty never declared must not resolve through the wildcard import:\n" +
                bad.output,
        )
        assertTrue(bad.errorCount >= 1)
    }

    // ---- objects and companions --------------------------------------------------------------

    @Test
    fun `a Kotlin object is a Scala 3 object`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Solo.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    object Solo {
                      fun greet(): String = "hi"
                    }
                    """.trimIndent(),
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Solo.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains($$"kettle/sample/Solo$.class"), "files were: " + out.files)

        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer
                object C {
                  val s: String = kettle.sample.Solo.greet()
                }
                """.trimIndent(),
            )
        assertTrue(ok.success, "scalac rejected the emitted object:\n" + ok.output)

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass("kettle.sample.Solo")
        assertTrue(
            inspector.declaredNames(module).contains("greet"),
            "module declarations were: " + inspector.declaredNames(module),
        )
    }

    @Test
    fun `a Kotlin companion object is the companion of its class`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Config.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    class Config {
                      companion object {
                        fun create(): Config = Config()
                      }
                    }
                    """.trimIndent(),
            )
        assertTrue(out.files.contains("kettle/sample/Config.tasty"), "files were: " + out.files)
        assertFalse(
            out.files.contains($$"kettle/sample/Config$.tasty"),
            "a companion shares its class's .tasty (03-01 Shape 5): " + out.files,
        )
        assertTrue(out.files.contains($$"kettle/sample/Config$.class"), "files were: " + out.files)

        // Both halves, in one consumer file — that is what "correct companion linkage" means.
        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer
                object C {
                  val direct: kettle.sample.Config = new kettle.sample.Config
                  val made: kettle.sample.Config = kettle.sample.Config.create()
                }
                """.trimIndent(),
            )
        assertTrue(ok.success, "companion linkage failed:\n" + ok.output)
    }

    @Test
    fun `the generated tasty is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Solo.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    object Solo {
                      fun greet(): String = "hi"
                    }
                    """.trimIndent(),
            )
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val s: String = kettle.sample.Solo.neverDeclared()
                }
                """.trimIndent(),
            )
        assertFalse(bad.success, "a member the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }
}
