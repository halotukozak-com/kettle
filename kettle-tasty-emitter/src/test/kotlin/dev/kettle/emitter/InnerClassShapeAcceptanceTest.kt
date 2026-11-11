package dev.kettle.emitter

import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * `InnerClassIrProbeTest`/`InnerClassGroundTruthTest` measured what kotlinc and real scalac each WRITE for
 * an inner class; THIS test proves real scalac READS what Kettle writes for that shape (the outer instance
 * folded in as the LEADING constructor parameter of a companion-hosted nested class).
 *
 * This is a SHAPE test at the emitter level, over a hand-built `Scala3SourceUnit` — it does NOT drive the
 * real Kotlin IR extractor or mapper. The rung-3 end-to-end proof (real kotlinc → real plugin → real
 * scalac → real JVM execution) is `InnerClassAcceptanceTest`, not this file.
 *
 * `Scala3TreePickler.kt` needed NO change for this shape: `Outer.Inner` is emitted through the SAME
 * companion-hosted-nested-class / ordinary-constructor-parameter pickler paths every other nested class
 * and constructor parameter already uses.
 */
class InnerClassShapeAcceptanceTest {
    @Test
    fun `a Kettle-emitted inner class resolves from a real Scala 3 consumer, outer instance first`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([OUTER_UNIT], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C:
              def make(o: kettle.emitted.Outer): kettle.emitted.Outer.Inner =
                new kettle.emitted.Outer.Inner(o, 5)
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out1"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "scalac rejected constructing the Kettle-emitted inner class, outer first:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }
    }

    @Test
    fun `the outer parameter is required, not optional`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([OUTER_UNIT], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer

            object D:
              def bad(): kettle.emitted.Outer.Inner = new kettle.emitted.Outer.Inner(5)
        """.trimIndent()
        val bad = ScalaOracle.compile(
            mapOf("D.scala" to consumer),
            tmp.resolve("out2"),
            extraClasspath = [dep],
        )
        // The single most important assertion in this file: this is the compile-time replacement for the
        // silent wrong-arity NoSuchMethodError this check exists to close.
        withClue("omitting the outer argument must fail to compile:\n" + bad.output) { bad.success.shouldBeFalse() }
        bad.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    @Test
    fun `the emitted inner class is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([OUTER_UNIT], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer.bad

            object E:
              val x: kettle.emitted.Outer.NotDeclared = null
        """.trimIndent()
        val bad = ScalaOracle.compile(
            mapOf("E.scala" to consumer),
            tmp.resolve("out3"),
            extraClasspath = [dep],
        )
        withClue("a type the TASTY never declared must not resolve:\n" + bad.output) { bad.success.shouldBeFalse() }
        bad.errorCount shouldBeGreaterThanOrEqualTo 1

        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass("kettle.emitted.Outer")
        inspector.declaredNames(module) shouldContain "Inner"
    }

    companion {
        val PKG = NES("kettle.emitted")

        val OUTER_REF = Scala3TypeRef(PKG, NES("Outer"))

        val OUTER_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Outer"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [Scala3Param(NES("label"), Scala3TypeRef.STRING)],
        )

        // The leading-outer shape Task 1's extractor now produces: [outer: kettle.emitted.Outer, n: Int].
        val INNER_CLASS = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Inner"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [Scala3Param(NES("outer"), OUTER_REF), Scala3Param(NES("n"), Scala3TypeRef.INT)],
            owner = OUTER_REF,
        )

        val OUTER_OBJECT = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("Outer"),
            nestedClasses = [INNER_CLASS],
        )

        val OUTER_UNIT = Scala3SourceUnit(PKG, NES("Outer"), classDef = OUTER_CLASS, objectDef = OUTER_OBJECT)
    }
}
