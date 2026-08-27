package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves DATA-02's TASTY shape through a real Scala 3 compiler over a hand-built `Scala3SourceUnit`:
 * `Scala3TreePickler`'s new enum output (04-06 Tasks 1/2) is not merely byte-shaped correctly — it
 * round-trips through scalac, is really read (not silently ignored), a Scala 3 consumer can name every
 * case and call the companion scaffolding, and — the payoff — the `@Child` exhaustivity metadata is really
 * live: an exhaustive `match` compiles clean under `-Werror` and a non-exhaustive one is diagnosed.
 * Mirrors `CaseClassShapeAcceptanceTest`'s structure and `ScalaOracle`/`TastyInspector` usage.
 *
 * This does NOT close DATA-02: that needs real Kotlin source driving the mapper and pickler (04-08) and a
 * runtime backing for the companion (04-09) — see this plan's own objective.
 *
 * **Typechecking only** — read that literally. At this point in the phase the emitted `Color$.class` is an
 * empty carrier with no `MODULE$` and no method bodies — `Color.RED` / `Color.values` would throw
 * `NoSuchMethodError` if actually EXECUTED. Every test below proves scalac accepts and typechecks the
 * consumer source against the emitted TASTY; none of them execute the emitted class. 04-09 is the plan that
 * gives the companion a real runtime backing and makes these calls actually runnable.
 */
class EnumShapeAcceptanceTest {
    @Test
    fun `a pickled enum is accepted by real scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        val ok =
            ScalaOracle.compile(
                mapOf(
                    "C.scala" to
                        //language=Scala
                        """
                        package kettle.consumer

                        object C {
                          val c: kettle.emitted.Color = kettle.emitted.Color.RED
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected the emitted enum:\n" + ok.output)
    }

    @Test
    fun `the companion scaffolding is callable`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val c: kettle.emitted.Color = kettle.emitted.Color.RED
              val vs: Array[kettle.emitted.Color] = kettle.emitted.Color.values
              val v: kettle.emitted.Color = kettle.emitted.Color.valueOf("RED")
              val f: kettle.emitted.Color = kettle.emitted.Color.fromOrdinal(0)
              val o: Int = c.ordinal
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected a consumer calling the companion scaffolding:\n" + ok.output)
    }

    @Test
    fun `an exhaustive match compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val c: kettle.emitted.Color = kettle.emitted.Color.RED
              val n: Int = c match {
                case kettle.emitted.Color.RED => 0
                case kettle.emitted.Color.GREEN => 1
                case kettle.emitted.Color.BLUE => 2
              }
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        // This is the assertion that proves the @Child metadata is live: under -Werror a non-exhaustivity
        // warning becomes a hard error, so a clean, zero-output pass IS the proof it was both written and
        // interpreted.
        assertTrue(ok.success, "scalac rejected an exhaustive match under -Werror:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings on an exhaustive match, got:\n" + ok.output)
    }

    @Test
    fun `a non-exhaustive match is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              val c: kettle.emitted.Color = kettle.emitted.Color.RED
              val n: Int = c match {
                case kettle.emitted.Color.RED => 0
                case kettle.emitted.Color.GREEN => 1
              }
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        // If this ever measures success == true, that is a REAL FINDING about the emitted @Child metadata
        // (it would mean the exhaustivity check silently didn't fire) — not something to weaken the
        // assertion for. See this plan's own SUMMARY for what was actually measured.
        assertFalse(ok.success, "expected a non-exhaustive match to fail under -Werror:\n" + ok.output)
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        val bad =
            ScalaOracle.compile(
                mapOf(
                    "D.scala" to
                        //language=Scala
                        """
                        package kettle.consumer.bad

                        object D {
                          val x = kettle.emitted.Color.NEVER_DECLARED
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out5"),
                extraClasspath = listOf(dep),
            )
        assertFalse(bad.success, "a case the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `tasty-query sees the enum shape`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass("kettle.emitted.Color")

        val parents = inspector.parentNames(cls)
        assertTrue(parents.any { it.contains("Enum") }, "parents were: $parents")

        val moduleClass = inspector.moduleClass("kettle.emitted.Color")
        val declared = inspector.declaredNames(moduleClass)
        listOf("RED", "GREEN", "BLUE", "values", "valueOf", "fromOrdinal").forEach {
            assertTrue(it in declared, "missing declared member $it, declared were: $declared")
        }
    }

    private fun writeUnit(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        Scala3TastyEmitter().writeTo(UNIT, outDir, createRootClassFile = true)
        return outDir
    }

    private companion object {
        val COLOR = Scala3TypeRef("kettle.emitted", "Color")

        // Case names are Kotlin's RED/GREEN/BLUE (SCREAMING_SNAKE), not Scala's conventional Red/Green/Blue.
        // Kettle preserves the Kotlin identifier verbatim — renaming to Scala convention would break every
        // existing Kotlin caller's mental model and has no upside. Asserted explicitly throughout this file
        // so a later "tidy-up" cannot silently change it.
        val CLASS_DEF =
            Scala3ClassDef(
                packageName = "kettle.emitted",
                simpleName = "Color",
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.REFLECT_ENUM),
                isEnum = true,
                isSealed = true,
                isAbstract = true,
                annotations =
                    listOf("RED", "GREEN", "BLUE").map {
                        Scala3Annotation(
                            Scala3TypeRef.CHILD_ANNOTATION,
                            termArgumentOwner = COLOR,
                            termArgumentName = it,
                        )
                    },
            )

        val OBJECT_DEF =
            Scala3ObjectDef(
                packageName = "kettle.emitted",
                simpleName = "Color",
                traitParents = listOf(Scala3TypeRef.MIRROR_SUM),
                methods =
                    listOf(
                        Scala3DefDef("values", Scala3TypeRef.array(COLOR), hasParamClause = false),
                        Scala3DefDef("valueOf", COLOR, params = listOf(Scala3Param($$"$name", Scala3TypeRef.STRING))),
                        Scala3DefDef("fromOrdinal", COLOR, params = listOf(Scala3Param("ordinal", Scala3TypeRef.INT))),
                        Scala3DefDef("ordinal", Scala3TypeRef.INT, params = listOf(Scala3Param($$"x$0", COLOR))),
                    ),
                enumCases = listOf("RED", "GREEN", "BLUE").mapIndexed { i, n -> Scala3EnumCase(n, i, COLOR) },
                typeAliases = listOf(Scala3TypeAlias("MirroredMonoType", COLOR)),
            )

        val UNIT = Scala3SourceUnit("kettle.emitted", "Color", CLASS_DEF, OBJECT_DEF)
    }
}
