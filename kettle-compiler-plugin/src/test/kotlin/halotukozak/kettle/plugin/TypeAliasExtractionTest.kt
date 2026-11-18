package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.string.shouldContainIgnoringCase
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
 * and no refusal exists for cycles.
 */
class TypeAliasExtractionTest {
    private fun extract(fileName: String, source: String): KFileDecl {
        val result = KettleCompilation.compile(fileName to source)
        result.shouldCompile()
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
        alias.name shouldEqual NES("Name")
        alias.target.dottedName shouldEqual NES("kettle.sample.Box")
        alias.typeParameterNames.shouldBeEmpty()
        alias.location.fileName shouldEqual NES("Aliases.kt")
        alias.location.line shouldNotEqual 0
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
        alias.name shouldEqual NES("Pair2")
        alias.typeParameterNames shouldEqual listOf("T")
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
        alias.name shouldEqual NES("Handler")
        alias.target.packageName shouldEqual NES("kotlin")
        alias.target.simpleName shouldEqual NES("Function1")
        alias.target.typeArguments.map { it.dottedName } shouldEqual listOf(NES("kotlin.Int"), NES("kotlin.String"))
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
        result.success.shouldBeFalse()
        result.messages shouldContainIgnoringCase "recursive"
    }
}
