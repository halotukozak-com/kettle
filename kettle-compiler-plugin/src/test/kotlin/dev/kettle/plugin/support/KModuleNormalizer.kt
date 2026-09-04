package dev.kettle.plugin.support

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Normalizes two `KModule` trees so the ONLY differences that survive are genuine fidelity divergences
 * between the IR front-end (`IrModuleExtractor`, the ORACLE) and the metadata front-end
 * (`MetadataModuleExtractor`). Every normalization below is justified by a specific row of
 * `19-SPIKE-VERDICT.md` §4 -- do not add one without citing its row.
 */
object KModuleNormalizer {
    fun normalize(module: KModule): KModule = TODO("RED: not yet implemented")

    fun describe(
        expected: KModule,
        actual: KModule,
    ): List<String> = TODO("RED: not yet implemented")
}

/**
 * Self-test for [KModuleNormalizer] -- kept in this file (not `DifferentialEquivalenceTest`) so that class's
 * own test count stays exactly 4 (its own acceptance criterion, EXTRACT-05).
 */
class KModuleNormalizerTest {
    private fun point(line: Int = 1) =
        KClassDecl(
            packageName = "kettle.core",
            simpleName = "Point",
            kind = KDeclKind.CLASS,
            superClass = KTypeRef(packageName = "kotlin", simpleName = "Any"),
            functions =
                listOf(
                    KFunctionDecl(
                        name = "sum",
                        returnType = KTypeRef(packageName = "kotlin", simpleName = "Int"),
                        location = KSourceLocation("Shapes.kt", line),
                    ),
                ),
            properties =
                listOf(
                    KPropertyDecl(name = "y", type = KTypeRef("kotlin", "Int")),
                    KPropertyDecl(name = "x", type = KTypeRef("kotlin", "Int")),
                ),
            location = KSourceLocation("Shapes.kt", line),
        )

    private fun moduleOf(vararg classes: KClassDecl) =
        KModule(files = listOf(KFileDecl(packageName = "kettle.core", fileName = "Shapes.kt", classes = classes.toList())))

    @Test
    fun `normalizing the same KModule twice yields equal results`() {
        val module = moduleOf(point())
        assertEquals(KModuleNormalizer.normalize(module), KModuleNormalizer.normalize(module))
    }

    @Test
    fun `two KModules differing only in declaration order normalize to equal values`() {
        val greeter = KClassDecl(packageName = "kettle.core", simpleName = "Greeter", kind = KDeclKind.INTERFACE)
        val a = moduleOf(point(), greeter)
        val b = moduleOf(greeter, point().copy(properties = point().properties.reversed()))
        assertEquals(KModuleNormalizer.normalize(a), KModuleNormalizer.normalize(b))
    }

    @Test
    fun `two KModules differing only in KSourceLocation-line normalize to equal values with no reported divergence`() {
        val a = moduleOf(point(line = 1))
        val b = moduleOf(point(line = 42))
        assertEquals(KModuleNormalizer.normalize(a), KModuleNormalizer.normalize(b))
        val diff = KModuleNormalizer.describe(a, b)
        assertTrue(diff.isEmpty(), "expected no divergence, got: $diff")
    }
}
