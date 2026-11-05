package dev.kettle.plugin

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Proves `IrModuleExtractor`'s new per-position override-boxing signal, directly against the extracted
 * `KModule` -- no derived jar or mapper needed for this unit-level proof.
 *
 * Three shapes, mirroring real kotlinc's own measured `AppliedIntRepo.of()` boxing defect:
 *  - overriding a generic interface's bare type parameter, bound to a primitive -> flagged
 *  - the same override bound to a REFERENCE type argument -> NOT flagged (no boxing conversion needed)
 *  - an ordinary, non-overriding `Int` return -> NOT flagged (ordinary primitive erasure is unchanged)
 */
class OverrideBoxingIrExtractionTest {
    private fun allClasses(modules: List<KModule>): List<KClassDecl> =
        modules.flatMap { it.files }.flatMap { it.classes }

    //language=kotlin
    private val fixture = """
        package kettle.sample

        interface GRepo<T> {
            fun of(): T
        }

        class AppliedIntRepo(private val n: Int) : GRepo<Int> {
            override fun of(): Int = n
        }

        class AppliedStringRepo(private val s: String) : GRepo<String> {
            override fun of(): String = s
        }

        class PlainInt {
            fun bare(): Int = 1
        }
    """.trimIndent()

    @Test
    fun `a primitive-bound generic-interface override return is flagged, a reference-bound one and a non-override are not`() {
        val result = KettleCompilation.compile("GRepo.kt" to fixture)
        check(result.success) { "reference compile failed:\n" + result.messages }
        val classes = allClasses(result.extractedModules)

        val intRepoOf = classes
            .first {
                it.fullName == NES(
                    "kettle.sample.AppliedIntRepo",
                )
            }.functions
            .single {
                it.name ==
                    NES("of")
            }
        assertTrue(
            intRepoOf.returnType.overridesPrimitiveGenericSupertypeMember,
            "AppliedIntRepo.of() overrides GRepo<T>.of()'s bare T, bound to Int -- expected the flag set",
        )

        val stringRepoOf = classes
            .first {
                it.fullName == NES(
                    "kettle.sample.AppliedStringRepo",
                )
            }.functions
            .single {
                it.name ==
                    NES("of")
            }
        assertFalse(
            stringRepoOf.returnType.overridesPrimitiveGenericSupertypeMember,
            "AppliedStringRepo.of() is bound to a REFERENCE type argument -- no boxing conversion is needed",
        )

        val plainBare = classes.first { it.fullName == NES("kettle.sample.PlainInt") }.functions.single {
            it.name ==
                NES("bare")
        }
        assertFalse(
            plainBare.returnType.overridesPrimitiveGenericSupertypeMember,
            "PlainInt.bare() does not override anything -- the ordinary primitive-erasure path is unchanged",
        )
    }
}
