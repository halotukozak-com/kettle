package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the TASTY shape `Scala3TreePickler.defDef()` learned in 06-03 Task 1 — through a REAL scalac,
 * over hand-built `Scala3SourceUnit`s only. Mirrors `SealedShapeAcceptanceTest`'s structure and
 * `ScalaOracle` usage: every unit is emitted once into one shared `dep` directory, then a real Scala 3
 * consumer is compiled against it.
 *
 * This proves the TASTY shape and dot-syntax resolution from HAND-BUILT fixtures only; it proves NOTHING
 * about real Kotlin source (that is 06-06's job) and NOTHING about runtime execution — the emitted `.class`
 * files are signature carriers, and method bodies are Phase 7/BODY-01. `EXT-01` and `EXT-02` deliberately
 * stay `[ ]` Pending in `.planning/REQUIREMENTS.md` after this plan — only 06-06, after a full green two-leg
 * downstream gate driven by real Kotlin source, may close them.
 *
 * Consumers never construct a `Box`/`Money` and never invoke anything reflectively: this is a
 * typecheck-only rung, exactly like `TopLevelAndObjectAcceptanceTest` proved TYPE-04/05. Every consumer
 * takes the receiver as a function parameter instead of instantiating it.
 *
 * The EXT-02 test (same-named extensions on different receivers) is version-conditional, per
 * `ExtensionGroundTruthTest`'s own 06-01 finding — MEASUREMENT WINS over this plan's own original literal
 * instructions: SIP-54 multi-source extension resolution is architecturally absent below Scala 3.4.0 and
 * was never backported to the 3.3.x LTS branch, so on the project's 3.3.8 floor the same real fixture
 * genuinely fails with a plain import-ambiguity error, not silent resolution. See that test's own KDoc for
 * the full measurement.
 */
class ExtensionShapeAcceptanceTest {
    @Test
    fun `a Kettle-emitted extension method is callable via dot-syntax on its receiver type`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.emitted.BoxExt.*

            object C {
              def use(b: kettle.emitted.Box): Int = b.double()
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out1"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected dot-syntax resolution of the emitted extension method:\n" + ok.output)
    }

    @Test
    fun `a Kettle-emitted extension method with its own parameter is callable via dot-syntax`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.emitted.BoxExt.*

            object C {
              def use(b: kettle.emitted.Box): Int = b.plus(3)
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out2"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(
            ok.success,
            "scalac rejected dot-syntax resolution of the emitted extension method with its own parameter:\n" +
                ok.output,
        )
    }

    @Test
    fun `the consumer never names the enclosing object`() {
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.emitted.BoxExt.*

            object C {
              def use(b: kettle.emitted.Box): Int = b.double()
            }
            """.trimIndent()
        assertFalse(
            consumer.contains("BoxExt.double"),
            "the consumer must call double() via dot-syntax on the receiver, not a qualified static call " +
                "that would pass even without the EXTENSION tag",
        )
    }

    @Test
    fun `the SAME method WITHOUT extension tagging is NOT dot-callable`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.emitted.BoxPlain.*

            object D {
              def use(b: kettle.emitted.Box): Int = b.doubled()
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("D.scala" to consumer),
                tmp.resolve("out3"),
                extraClasspath = listOf(dep),
            )
        assertFalse(
            ok.success,
            "expected the untagged receiver-as-first-parameter method to be rejected as NOT dot-callable, " +
                "but it compiled:\n" + ok.output,
        )
        assertTrue(
            ok.output.contains("doubled"),
            "expected the diagnostic to mention the missing member 'doubled':\n" + ok.output,
        )
    }

    /**
     * The hand-built rung of EXT-02. **06-01's own ground truth (`ExtensionGroundTruthTest`,
     * `MEASURED_SIP54_MINIMUM_SCALA_MINOR`) already corrected 06-RESEARCH.md's claim that this scenario
     * works uniformly on both matrix legs — measurement confirmed SIP-54 (multi-source extension
     * resolution) is architecturally absent below Scala 3.4.0, never backported to the 3.3.x LTS branch.**
     * Running this fixture for real against the pinned 3.3.8 jar reproduces exactly that: a plain
     * import-ambiguity `[E008]` error, not silent resolution. Below 3.4.0 this test therefore asserts the
     * TRUE measured outcome (rejection); at/above 3.4.0 it asserts the originally-intended EXT-02 outcome
     * (clean compile, zero warnings, no ambiguity) — the same version-conditional idiom
     * `ExtensionGroundTruthTest` already established, referenced here by name rather than re-measured.
     */
    @Test
    fun `two Kettle-emitted extension methods with the same name and different receiver types resolve per the measured per-version SIP-54 capability`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.emitted.BoxExt.*
            import kettle.emitted.MoneyExt.*

            object E {
              def a(b: kettle.emitted.Box): String = b.describe()
              def m(x: kettle.emitted.Money): String = x.describe()
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("E.scala" to consumer),
                tmp.resolve("out4"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        if (currentScalaHasSip54()) {
            assertTrue(
                ok.success,
                "scalac rejected importing two same-named extension methods on different receiver types:\n" + ok.output,
            )
            assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
            assertFalse(ok.output.contains("Ambiguous"), "expected no ambiguity, got:\n" + ok.output)
        } else {
            assertFalse(
                ok.success,
                "expected pre-SIP-54 Scala ${ScalaOracle.scalaVersion} to still reject multi-source extension " +
                    "resolution (architecturally absent below 3.4.0, per ExtensionGroundTruthTest), but it compiled:\n" +
                    ok.output,
            )
            assertTrue(
                ok.output.contains("Reference to describe is ambiguous"),
                "expected dotc's pre-SIP-54 plain import-ambiguity diagnostic, got:\n" + ok.output,
            )
        }
    }

    /** True when [ScalaOracle.scalaVersion] is at or above `ExtensionGroundTruthTest.MEASURED_SIP54_MINIMUM_SCALA_MINOR`. */
    private fun currentScalaHasSip54(): Boolean {
        val parts = ScalaOracle.scalaVersion.split(".").mapNotNull { it.toIntOrNull() }
        val major = parts.getOrElse(0) { 0 }
        val minor = parts.getOrElse(1) { 0 }
        val (floorMajor, floorMinor) = ExtensionGroundTruthTest.MEASURED_SIP54_MINIMUM_SCALA_MINOR
        return major > floorMajor || (major == floorMajor && minor >= floorMinor)
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(BOX_UNIT, MONEY_UNIT, EXT_UNIT, MONEY_EXT_UNIT, PLAIN_UNIT).forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val BOX = Scala3TypeRef(PKG, "Box")
        val MONEY = Scala3TypeRef(PKG, "Money")

        // ---- receiver types (no members needed — bodies are Phase 7) ----------------------------

        val BOX_CLASS = Scala3ClassDef(packageName = PKG, simpleName = "Box", classParent = Scala3TypeRef.OBJECT)
        val BOX_UNIT = Scala3SourceUnit(PKG, "Box", classDef = BOX_CLASS)

        val MONEY_CLASS = Scala3ClassDef(packageName = PKG, simpleName = "Money", classParent = Scala3TypeRef.OBJECT)
        val MONEY_UNIT = Scala3SourceUnit(PKG, "Money", classDef = MONEY_CLASS)

        // ---- BoxExt: the extension methods this plan proves resolve via dot-syntax --------------

        val EXT_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "BoxExt",
                methods =
                    listOf(
                        Scala3DefDef("double", Scala3TypeRef.INT, receiverParam = Scala3Param("self", BOX)),
                        Scala3DefDef(
                            "plus",
                            Scala3TypeRef.INT,
                            receiverParam = Scala3Param("self", BOX),
                            params = listOf(Scala3Param("n", Scala3TypeRef.INT)),
                        ),
                        Scala3DefDef("describe", Scala3TypeRef.STRING, receiverParam = Scala3Param("self", BOX)),
                    ),
            )
        val EXT_UNIT = Scala3SourceUnit(PKG, "BoxExt", objectDef = EXT_OBJECT)

        // ---- MoneyExt: the same method NAME ("describe") on a DIFFERENT receiver type -----------

        val MONEY_EXT_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "MoneyExt",
                methods =
                    listOf(
                        Scala3DefDef("describe", Scala3TypeRef.STRING, receiverParam = Scala3Param("self", MONEY)),
                    ),
            )
        val MONEY_EXT_UNIT = Scala3SourceUnit(PKG, "MoneyExt", objectDef = MONEY_EXT_OBJECT)

        // ---- BoxPlain: the NEGATIVE CONTROL — same receiver-as-first-parameter shape, but no ----
        // ---- receiverParam and therefore no EXTENSION byte ---------------------------------------

        val PLAIN_OBJECT =
            Scala3ObjectDef(
                packageName = PKG,
                simpleName = "BoxPlain",
                methods =
                    listOf(
                        Scala3DefDef(
                            "doubled",
                            Scala3TypeRef.INT,
                            params = listOf(Scala3Param("self", BOX)),
                        ),
                    ),
            )
        val PLAIN_UNIT = Scala3SourceUnit(PKG, "BoxPlain", objectDef = PLAIN_OBJECT)
    }
}
