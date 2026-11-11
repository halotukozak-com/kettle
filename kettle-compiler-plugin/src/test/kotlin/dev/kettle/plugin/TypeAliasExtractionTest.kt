package dev.kettle.plugin

import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.string.shouldContainIgnoringCase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

/**
 * Drives every assertion through [KettleCompilation.compile] so it runs against IR a **real** kotlinc
 * produced (idiom copied from [IrModuleExtractorTest]).
 *
 * Covers: a public top-level `typealias` is no longer dropped by `IrModuleExtractor`'s
 * `else -> Unit` arm but surfaces on [KFileDecl.topLevelTypeAliases] with its expanded target, its
 * type-parameter names (non-empty only for a generic alias, carried so the mapper can refuse it) and a
 * real source location.
 *
 * ### Alias cycles (`a top-level alias cycle is rejected by kotlinc itself`)
 *
 * MEASURED, not assumed: kotlinc's own frontend rejects `typealias A = B; typealias B = A` before IR is
 * ever built (`RECURSIVE_TYPEALIAS_EXPANSION`). No Kettle-side cycle-refusal path is therefore reachable,
 * and `UnsupportedConstruct.TYPE_ALIAS` is deliberately NOT used for cycles — there is no dead code for it.
 */
class TypeAliasExtractionTest {
    private fun extract(fileName: String, source: String): KFileDecl {
        val result = KettleCompilation.compile(fileName to source)
        check(result.success) { "compilation failed:\n" + result.messages }
        return result.extractedModules
            .single()
            .files
            .single { it.fileName == NES(fileName) }
    }

    @Test
    fun `a public top-level typealias surfaces on topLevelTypeAliases with target and location`() {
        val file = extract(
            "Aliases.kt",
            //language=kotlin
            """
            package kettle.sample

            class Box(val v: Int)

            typealias Name = Box
            """.trimIndent(),
        )
        val alias = file.topLevelTypeAliases.single()
        assertEquals(NES("Name"), alias.name)
        assertEquals(NES("kettle.sample.Box"), alias.target.dottedName)
        alias.typeParameterNames.shouldBeEmpty()
        assertEquals(NES("Aliases.kt"), alias.location.fileName)
        assertNotEquals(0, alias.location.line, "a real source alias must carry a non-zero line")
    }

    @Test
    fun `a private or internal top-level typealias is not extracted`() {
        val file = extract(
            "Hidden.kt",
            //language=kotlin
            """
            package kettle.sample

            class Box(val v: Int)

            private typealias Secret = Box
            internal typealias Package = Box
            """.trimIndent(),
        )
        file.topLevelTypeAliases.shouldBeEmpty()
    }

    @Test
    fun `a generic typealias is extracted with its type-parameter names so the mapper can refuse it`() {
        val file = extract(
            "Generic.kt",
            //language=kotlin
            """
            package kettle.sample

            typealias Pair2<T> = kotlin.collections.List<T>
            """.trimIndent(),
        )
        val alias = file.topLevelTypeAliases.single()
        assertEquals(NES("Pair2"), alias.name)
        assertEquals(listOf("T"), alias.typeParameterNames)
    }

    @Test
    fun `a file that declares only a typealias still reports hasTopLevelDeclarations`() {
        val file = extract(
            "Only.kt",
            //language=kotlin
            """
            package kettle.sample

            class Box(val v: Int)

            typealias Only = Box
            """.trimIndent(),
        )
        file.topLevelFunctions.shouldBeEmpty()
        file.topLevelProperties.shouldBeEmpty()
        withClue($$"a typealias-only file must still get a $package unit") {
            file.hasTopLevelDeclarations.shouldBeTrue()
        }
    }

    @Test
    fun `a typealias to a function type surfaces with a kotlin FunctionN-shaped target`() {
        val file = extract(
            "Handler.kt",
            //language=kotlin
            """
            package kettle.sample

            typealias Handler = (Int) -> String
            """.trimIndent(),
        )
        val alias = file.topLevelTypeAliases.single()
        assertEquals(NES("Handler"), alias.name)
        assertEquals(NES("kotlin"), alias.target.packageName)
        assertEquals(NES("Function1"), alias.target.simpleName)
        assertEquals(
            listOf(
                NES("kotlin.Int"),
                NES("kotlin.String"),
            ),
            alias.target.typeArguments.map {
                it.dottedName
            },
        )
    }

    @Test
    fun `a top-level alias cycle is rejected by kotlinc itself, before Kettle ever sees it`() {
        val result = KettleCompilation.compile(
            "Cycle.kt" to
                //language=kotlin
                """
                package kettle.sample

                typealias A = B
                typealias B = A
                """.trimIndent(),
        )
        withClue("kotlinc must reject a top-level alias cycle at the frontend") { result.success.shouldBeFalse() }
        withClue("expected kotlinc's own recursive-typealias diagnostic") {
            result.messages shouldContainIgnoringCase "recursive"
        }
    }
}
