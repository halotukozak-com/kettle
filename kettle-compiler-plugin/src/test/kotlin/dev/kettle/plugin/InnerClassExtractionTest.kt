package dev.kettle.plugin

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * 13-02 Task 1: `IrModuleExtractor.extractClass`'s outer-param-folding — the fix for 13-01's pinned silent
 * drop. Reuses `InnerClassIrProbeTest`'s four fixture sources VERBATIM (so the extraction assertions here
 * and 13-01's measurements can never drift apart), plus one new fixture (`Clash`) exercising the
 * collision-safe outer-name synthesis.
 *
 * Every assertion on a synthesized parameter NAME asserts the literal `"outer"`/`"outer_"` — the value
 * `IrModuleExtractor.OUTER_BASE_NAME`'s collision walk actually produces — never a computed expression, so
 * the emitted contract is readable directly from this file.
 */
class InnerClassExtractionTest {
    private fun allClasses(modules: List<KModule>): List<KClassDecl> {
        fun flatten(c: KClassDecl): List<KClassDecl> = listOf(c) + c.nested.flatMap(::flatten)
        return modules.flatMap { it.files }.flatMap { it.classes }.flatMap(::flatten)
    }

    private fun extract(tmp: Path): List<KClassDecl> {
        val result = KettleCompilation.compile(
            "Outer.kt" to InnerClassIrProbeTest.MONOMORPHIC_FIXTURE,
            "Holder.kt" to InnerClassIrProbeTest.STATIC_NESTED_FIXTURE,
            "GOuter.kt" to InnerClassIrProbeTest.GENERIC_OUTER_FIXTURE,
            "Solo.kt" to InnerClassIrProbeTest.NO_ARG_INNER_FIXTURE,
            "Clash.kt" to CLASH_FIXTURE,
            workingDir = tmp.toFile(),
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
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
        val inner = classes.first { it.fullName == Name("kettle.sample.Inner") }
        assertTrue(inner.isInner)
        assertEquals(listOf(Name("outer"), Name("n")), inner.primaryConstructorParams.map { it.name })
    }

    @Test
    fun `the folded outer parameter's type is kettle sample Outer, not a type-parameter reference`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val inner = classes.first { it.fullName == Name("kettle.sample.Inner") }
        val outerParam = inner.primaryConstructorParams.first()
        assertEquals(Name("outer"), outerParam.name)
        assertEquals(Name("kettle.sample.Outer"), outerParam.type.dottedName)
        assertFalse(outerParam.type.isTypeParameterRef)
    }

    @Test
    fun `Solo nested entry Bare has exactly one primaryConstructorParam, the outer`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val bare = classes.first { it.fullName == Name("kettle.sample.Bare") }
        assertTrue(bare.isInner)
        assertEquals(listOf(Name("outer")), bare.primaryConstructorParams.map { it.name })
    }

    @Test
    fun `a collision on the synthesized outer name is resolved via the generateSequence walk`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val sub = classes.first { it.fullName == Name("kettle.sample.Sub") }
        assertTrue(sub.isInner)
        // The declared `outer: Int` parameter keeps its own name; the folded-in outer instance is renamed
        // to "outer_" (the first name the collision walk finds free), and it stays FIRST.
        assertEquals(listOf(Name("outer_"), Name("outer")), sub.primaryConstructorParams.map { it.name })
    }

    @Test
    fun `class Plain, the static-nested control, is BIT-FOR-BIT unchanged from 13-01's measurement`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val plain = classes.first { it.fullName == Name("kettle.sample.Plain") }
        assertFalse(plain.isInner)
        assertEquals(listOf(Name("n")), plain.primaryConstructorParams.map { it.name })
    }

    @Test
    fun `GOuter nested entry GInner has isInner true and isOuterGeneric true`(
        @TempDir tmp: Path,
    ) {
        val classes = extract(tmp)
        val ginner = classes.first { it.fullName == Name("kettle.sample.GInner") }
        assertTrue(ginner.isInner)
        assertTrue(
            ginner.isOuterGeneric,
            "GOuter itself declares its own type parameter P, so GInner must be flagged isOuterGeneric",
        )
    }
}
