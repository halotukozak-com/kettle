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
 * DATA-02, proven the way ROADMAP.md words it: from REAL Kotlin source, through the real Kettle compiler
 * plugin, into TASTY a real Scala 3 compiler resolves and typechecks as a genuine Scala 3 `enum` — not from
 * hand-built fixtures.
 *
 * 04-06's `EnumShapeAcceptanceTest` proved the same enum shape from a hand-built `Scala3SourceUnit`, exactly
 * the pattern 03-VERIFICATION.md scored insufficient on its own for TYPE-04/05 in Phase 3. The difference
 * here is the input: a real `enum class` compiled by a real kotlinc with the real `KettlePluginRegistrar`
 * attached. This class is also the regression guard for the `UnsupportedOperationException`
 * `IrModuleExtractor` used to throw on `ClassKind.ENUM_CLASS` before 04-03 removed it — before Phase 4 an
 * enum class did not merely go unsupported, it crashed `IrGenerationExtension.generate` and failed the
 * user's whole Kotlin build.
 *
 * **What this class proves:** DATA-02's TASTY-representation half — real Kotlin source, through the real
 * plugin, into TASTY a real scalac resolves and typechecks as a genuine Scala 3 enum: every case nameable
 * with Kotlin's own spelling, the full companion scaffolding callable, and exhaustivity genuinely enforced
 * (live `@Child` metadata for a KOTLIN-derived enum, not just a hand-built one).
 *
 * **What this class does NOT prove:** runtime behaviour. `Color.RED` and `Color.values` all TYPECHECK here
 * but would throw `NoSuchMethodError` if actually EXECUTED, because Kettle authors `Color$.class` as an
 * empty carrier with no `MODULE$` and no method bodies — Kotlin's own bytecode has none of the Scala
 * protocol members either. 04-09 is the plan that gives the companion a real runtime backing and makes
 * these calls actually runnable.
 *
 * DATA-02 therefore stays `[ ]` Pending in REQUIREMENTS.md after this plan.
 */
class SimpleEnumAcceptanceTest {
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

    private fun colorFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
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
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        // Regression guard: before 04-03, IrModuleExtractor threw UnsupportedOperationException on
        // ClassKind.ENUM_CLASS and crashed IrGenerationExtension.generate, failing the whole Kotlin build.
        assertFalse(
            out.compilerMessages.contains("UnsupportedOperationException"),
            "the pre-04-03 enum crash regressed:\n" + out.compilerMessages,
        )
        assertTrue(out.files.contains("kettle/sample/Color.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Color.class"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Color$.class"), "files were: " + out.files)
    }

    @Test
    fun `a Scala 3 consumer names every case with Kotlin's own spelling`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer

                object C {
                  val c: kettle.sample.Color = kettle.sample.Color.RED
                }
                """.trimIndent(),
            )
        assertTrue(ok.success, "scalac rejected naming Color.RED with Kotlin's own spelling:\n" + ok.output)

        // Kotlin's case spelling is preserved verbatim (RED, not Red) -- Scala casing must NOT resolve.
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad

                object D {
                  val c: kettle.sample.Color = kettle.sample.Color.Red
                }
                """.trimIndent(),
            )
        assertFalse(
            bad.success,
            "Scala-cased 'Red' must not resolve -- Kettle preserves Kotlin's identifier verbatim:\n" + bad.output,
        )
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `the companion scaffolding is callable`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val consumer =
            //language=Scala
            """
            package kettle.consumer

            object C {
              val c: kettle.sample.Color = kettle.sample.Color.RED
              val vs: Array[kettle.sample.Color] = kettle.sample.Color.values
              val v: kettle.sample.Color = kettle.sample.Color.valueOf("RED")
              val f: kettle.sample.Color = kettle.sample.Color.fromOrdinal(0)
              val o: Int = kettle.sample.Color.ordinal(c)
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected a consumer calling the companion scaffolding:\n" + ok.output)
    }

    @Test
    fun `an exhaustive match compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val consumer =
            //language=Scala
            """
            package kettle.consumer

            object C {
              def describe(c: kettle.sample.Color): Int = c match {
                case kettle.sample.Color.RED => 0
                case kettle.sample.Color.GREEN => 1
                case kettle.sample.Color.BLUE => 2
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        // This is the assertion that proves the @Child metadata Kettle wrote is really read by scalac for a
        // KOTLIN-derived enum, not just a hand-built one: under -Werror a non-exhaustivity warning becomes a
        // hard error, so a clean, zero-output pass IS the proof it was both written and interpreted.
        assertTrue(ok.success, "scalac rejected an exhaustive match under -Werror:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings on an exhaustive match, got:\n" + ok.output)
    }

    @Test
    fun `a non-exhaustive match is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val consumer =
            //language=Scala
            """
            package kettle.consumer

            object C {
              def describe(c: kettle.sample.Color): Int = c match {
                case kettle.sample.Color.RED => 0
                case kettle.sample.Color.GREEN => 1
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        // If this ever measures success == true, that is a REAL FINDING about the emitted @Child metadata
        // for a KOTLIN-derived enum (it would mean exhaustivity silently didn't fire here even though
        // 04-06's hand-built twin caught it) -- not something to weaken the assertion for. See this plan's
        // own SUMMARY for what was actually measured.
        assertFalse(ok.success, "expected a non-exhaustive match to fail under -Werror:\n" + ok.output)
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    @Test
    fun `the TASTY is really read`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val x = kettle.sample.Color.NEVER_DECLARED
                }
                """.trimIndent(),
            )
        assertFalse(bad.success, "a case the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `tasty-query sees the enum shape`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass("kettle.sample.Color")

        val parents = inspector.parentNames(cls)
        assertTrue(parents.any { it.contains("Enum") }, "parents were: $parents")

        val module = inspector.moduleClass("kettle.sample.Color")
        val declared = inspector.declaredNames(module)
        listOf("RED", "GREEN", "BLUE", "values", "valueOf", "fromOrdinal", "ordinal", "MirroredMonoType").forEach {
            assertTrue(it in declared, "missing declared member $it, declared were: $declared")
        }
    }

    @Test
    fun `Kotlin's own enum statics are not exposed through the TASTY`(
        @TempDir tmp: Path,
    ) {
        val out = colorFixture(tmp)
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val e = kettle.sample.Color.entries
                }
                """.trimIndent(),
            )
        assertFalse(
            bad.success,
            "Kotlin's own synthesized 'entries' static must not resolve through the emitted TASTY view:\n" +
                bad.output,
        )
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `a mixed module of a data class, an enum, an object, a top-level function and an interface builds cleanly`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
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
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/mixed/Point.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/mixed/Shade.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/mixed/Registry.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains($$"kettle/mixed/Mixed$package.tasty"), "files were: " + out.files)
    }
}
