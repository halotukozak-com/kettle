package dev.kettle.emitter

import dev.kettle.emitter.support.writeUnit
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3EnumCase
import dev.kettle.model.scala3.Scala3EnumRoot
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.TermOwnerArg
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the enum's TASTY shape through a real Scala 3 compiler over a hand-built `Scala3SourceUnit`:
 * `Scala3TreePickler`'s enum output is not merely byte-shaped correctly — it round-trips through scalac,
 * is really read (not silently ignored), a Scala 3 consumer can name every case and call the companion
 * scaffolding, and — the payoff — the `@Child` exhaustivity metadata is really live: an exhaustive `match`
 * compiles clean under `-Werror` and a non-exhaustive one is diagnosed. Mirrors
 * `CaseClassShapeAcceptanceTest`'s structure and `ScalaOracle`/`TastyInspector` usage.
 *
 * This does NOT close the enum shape end to end: that still needs real Kotlin source driving the mapper
 * and pickler, plus a runtime backing for the companion.
 *
 * **Typechecking only** — read that literally. At this point the emitted `Color$.class` is an empty
 * carrier with no `MODULE$` and no method bodies — `Color.RED` / `Color.values` would throw
 * `NoSuchMethodError` if actually EXECUTED. Every test below proves scalac accepts and typechecks the
 * consumer source against the emitted TASTY; none of them execute the emitted class. The companion still
 * needs a real runtime backing to make these calls actually runnable.
 */
class EnumShapeAcceptanceTest {
    @Test
    fun `a pickled enum is accepted by real scalac`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        val ok = ScalaOracle.compile(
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
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue("scalac rejected the emitted enum:\n" + ok.output) { ok.success.shouldBeTrue() }
    }

    @Test
    fun `the companion scaffolding is callable`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              val c: kettle.emitted.Color = kettle.emitted.Color.RED
              val vs: Array[kettle.emitted.Color] = kettle.emitted.Color.values
              val v: kettle.emitted.Color = kettle.emitted.Color.valueOf("RED")
              val f: kettle.emitted.Color = kettle.emitted.Color.fromOrdinal(0)
              val o: Int = c.ordinal
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "scalac rejected a consumer calling the companion scaffolding:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }
    }

    @Test
    fun `an exhaustive match compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        //language=Scala
        val consumer = """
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
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // This is the assertion that proves the @Child metadata is live: under -Werror a non-exhaustivity
        // warning becomes a hard error, so a clean, zero-output pass IS the proof it was both written and
        // interpreted.
        withClue("scalac rejected an exhaustive match under -Werror:\n" + ok.output) { ok.success.shouldBeTrue() }
        ok.output.shouldBeBlank()
    }

    @Test
    fun `a non-exhaustive match is diagnosed`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C {
              val c: kettle.emitted.Color = kettle.emitted.Color.RED
              val n: Int = c match {
                case kettle.emitted.Color.RED => 0
                case kettle.emitted.Color.GREEN => 1
              }
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out4"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        // If this ever measures success == true, that is a REAL FINDING about the emitted @Child metadata
        // (it would mean the exhaustivity check silently didn't fire) — not something to weaken the
        // assertion for. See this plan's own SUMMARY for what was actually measured.
        withClue("expected a non-exhaustive match to fail under -Werror:\n" + ok.output) { ok.success.shouldBeFalse() }
        ok.output shouldContain Regex("exhaustiv|match", RegexOption.IGNORE_CASE)
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        val bad = ScalaOracle.compile(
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
            extraClasspath = [dep],
        )
        withClue("a case the TASTY never declared must not resolve:\n" + bad.output) { bad.success.shouldBeFalse() }
        bad.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    @Test
    fun `tasty-query sees the enum shape`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, UNIT)
        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val cls = inspector.topLevelClass("kettle.emitted.Color")

        val parents = inspector.parentNames(cls)
        parents.shouldExist { it.contains("Enum") }

        val moduleClass = inspector.moduleClass("kettle.emitted.Color")
        val declared = inspector.declaredNames(moduleClass)
        ["RED", "GREEN", "BLUE", "values", "valueOf", "fromOrdinal"].forEach {
            declared shouldContain it
        }
    }

    companion {
        val COLOR = Scala3TypeRef(NES("kettle.emitted"), NES("Color"))

        // Case names are Kotlin's RED/GREEN/BLUE (SCREAMING_SNAKE), not Scala's conventional Red/Green/Blue.
        // Kettle preserves the Kotlin identifier verbatim — renaming to Scala convention would break every
        // existing Kotlin caller's mental model and has no upside. Asserted explicitly throughout this file
        // so a later "tidy-up" cannot silently change it.
        val CLASS_DEF = Scala3ClassDef(
            packageName = NES("kettle.emitted"),
            simpleName = NES("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
            annotations = ["RED", "GREEN", "BLUE"].map {
                Scala3Annotation(argument = TermOwnerArg(COLOR, NES(it)))
            },
        )

        val OBJECT_DEF = Scala3ObjectDef(
            packageName = NES("kettle.emitted"),
            simpleName = NES("Color"),
            traitParents = [Scala3TypeRef.MIRROR_SUM],
            methods = [
                Scala3DefDef(NES("values"), Scala3TypeRef.array(COLOR), hasParamClause = false),
                Scala3DefDef(NES("valueOf"), COLOR, params = [Scala3Param(NES($$"$name"), Scala3TypeRef.STRING)]),
                Scala3DefDef(NES("fromOrdinal"), COLOR, params = [Scala3Param(NES("ordinal"), Scala3TypeRef.INT)]),
                Scala3DefDef(NES("ordinal"), Scala3TypeRef.INT, params = [Scala3Param(NES($$"x$0"), COLOR)]),
            ],
            enumCases = ["RED", "GREEN", "BLUE"].mapIndexed { i, n -> Scala3EnumCase(NES(n), i, COLOR) },
            typeAliases = [Scala3TypeAlias(NES("MirroredMonoType"), COLOR)],
        )

        val UNIT = Scala3SourceUnit(NES("kettle.emitted"), NES("Color"), CLASS_DEF, OBJECT_DEF)
    }
}
