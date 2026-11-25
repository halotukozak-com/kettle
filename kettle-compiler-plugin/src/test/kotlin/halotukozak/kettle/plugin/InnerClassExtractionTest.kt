package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.allClasses
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * `IrModuleExtractor.extractClass`'s outer-param-folding — the fix for the silent outer-parameter
 * drop `InnerClassIrProbeTest` pinned. Reuses `InnerClassIrProbeTest`'s four fixture sources VERBATIM (so the extraction assertions here
 * and its measurements can never drift apart), plus one new fixture (`Clash`) exercising the
 * collision-safe outer-name synthesis.
 *
 * Every assertion on a synthesized parameter NAME asserts the literal `"outer"`/`"outer_"` — the value
 * `IrModuleExtractor.OUTER_BASE_NAME`'s collision walk actually produces — never a computed expression, so
 * the emitted contract is readable directly from this file.
 */
class InnerClassExtractionTest {
    private fun extract(tmp: Path): List<KClassDecl> {
        val result = KettleCompilation.compile(
            "Outer.kt" to InnerClassIrProbeTest.MONOMORPHIC_FIXTURE,
            "Holder.kt" to InnerClassIrProbeTest.STATIC_NESTED_FIXTURE,
            "GOuter.kt" to InnerClassIrProbeTest.GENERIC_OUTER_FIXTURE,
            "Solo.kt" to InnerClassIrProbeTest.NO_ARG_INNER_FIXTURE,
            "Clash.kt" to CLASH_FIXTURE,
            workingDir = tmp.toFile(),
        )
        result.shouldCompile()
        return allClasses(result.extractedModules)
    }

    companion {
        //language=kotlin
        const val CLASH_FIXTURE = """
            package kettle.sample

            class Clash(val label: String) {
                inner class Sub(val outer: Int) {
                    fun read(): String = label + ":" + outer
                }
            }
            """
    }

    @Test
    fun `Outer nested entry Inner has isInner true and the outer FIRST in primaryConstructorParams`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val inner = classes.first { it.fullName == NES("kettle.sample.Inner") }
        inner.isInner.shouldBeTrue()
        inner.primaryConstructorParams.map { it.name } shouldEqual listOf(NES("outer"), NES("n"))
    }

    @Test
    fun `the folded outer parameter's type is kettle sample Outer, not a type-parameter reference`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val inner = classes.first { it.fullName == NES("kettle.sample.Inner") }
        val outerParam = inner.primaryConstructorParams.first()
        outerParam.name shouldEqual NES("outer")
        outerParam.type.dottedName shouldEqual NES("kettle.sample.Outer")
        outerParam.type.isTypeParameterRef.shouldBeFalse()
    }

    @Test
    fun `Solo nested entry Bare has exactly one primaryConstructorParam, the outer`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val bare = classes.first { it.fullName == NES("kettle.sample.Bare") }
        bare.isInner.shouldBeTrue()
        bare.primaryConstructorParams.map { it.name } shouldEqual listOf(NES("outer"))
    }

    @Test
    fun `a collision on the synthesized outer name is resolved via the generateSequence walk`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val sub = classes.first { it.fullName == NES("kettle.sample.Sub") }
        sub.isInner.shouldBeTrue()
        // The declared `outer: Int` parameter keeps its own name; the folded-in outer instance is renamed
        // to "outer_" (the first name the collision walk finds free), and it stays FIRST.
        sub.primaryConstructorParams.map { it.name } shouldEqual listOf(NES("outer_"), NES("outer"))
    }

    @Test
    fun `class Plain, the static-nested control, is BIT-FOR-BIT unchanged from 13-01's measurement`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val plain = classes.first { it.fullName == NES("kettle.sample.Plain") }
        plain.isInner.shouldBeFalse()
        plain.primaryConstructorParams.map { it.name } shouldEqual listOf(NES("n"))
    }

    @Test
    fun `GOuter nested entry GInner has isInner true and isOuterGeneric true`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val ginner = classes.first { it.fullName == NES("kettle.sample.GInner") }
        ginner.isInner.shouldBeTrue()
        withClue("GOuter itself declares its own type parameter P, so GInner must be flagged isOuterGeneric") {
            ginner.isOuterGeneric.shouldBeTrue()
        }
    }
}
