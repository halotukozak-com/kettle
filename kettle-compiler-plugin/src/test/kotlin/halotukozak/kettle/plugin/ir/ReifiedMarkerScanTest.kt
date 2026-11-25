package halotukozak.kettle.plugin.ir

import halotukozak.kettle.plugin.support.KettleCompilation
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.junit.jupiter.api.Test

class ReifiedMarkerScanTest {
    private data class Verdict(val holdsMarker: Boolean?, val simple: Boolean)

    /** The verdicts are read inside the IR callback: lowering rewrites the bodies once generation returns. */
    private fun verdicts(source: String): Map<String, Verdict> {
        var captured: Map<String, Verdict>? = null
        val _ = KettleCompilation.compile(
            "Reified.kt" to source.trimIndent(),
            onIrModule = { module -> captured = module.reifiedFunctions() },
        )
        return withClue("onIrModule never fired") { captured.shouldNotBeNull() }
    }

    private fun IrModuleFragment.reifiedFunctions(): Map<String, Verdict> = files
        .flatMap { file -> file.declarations.flatMap { it.withNestedFunctions() } }
        .filter { function -> function.typeParameters.any { it.isReified } }
        .associate { it.name.asString() to Verdict(it.hostHoldsReifiedMarker, it.reifiedMarkersAreSimple) }

    private fun IrDeclaration.withNestedFunctions(): List<IrSimpleFunction> = when (this) {
        is IrSimpleFunction -> [this]
        is IrClass -> declarations.flatMap { it.withNestedFunctions() }
        else -> []
    }

    @Test
    fun `a cast or class reference mentioning the type parameter only in a type argument leaves no marker`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified T> safeList(x: Any?): List<T>? = x as? List<T>

            inline fun <reified T> castArray(x: Any?): Array<T> = x as Array<T>

            inline fun <reified T> arrayClass(): Any = Array<T>::class

            inline fun <reified T> safeBare(x: Any?): T? = x as? T

            inline fun <reified T> listAndBare(x: Any?): Pair<List<T>?, T?> = (x as? List<T>) to (x as? T)
            """,
        )
        verdicts["safeList"] shouldEqual Verdict(holdsMarker = false, simple = false)
        verdicts["castArray"] shouldEqual Verdict(holdsMarker = false, simple = false)
        verdicts["arrayClass"] shouldEqual Verdict(holdsMarker = false, simple = false)
        verdicts["safeBare"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["listAndBare"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `delegation to a same-module reified function with a simple body is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            inline fun <reified T> isInstance(x: Any?): Boolean = x is T

            inline fun <reified T> viaIsInstance(x: Any?): Boolean = isInstance<T>(x)

            inline fun <reified T> twoLevels(x: Any?): Boolean = viaIsInstance<T>(x)
            """,
        )
        verdicts["viaIsInstance"] shouldEqual Verdict(holdsMarker = true, simple = true)
        verdicts["twoLevels"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `a catchOrThrow-shaped companion member delegating with a lambda and constructor references is simple`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            open class Outcome<out E, out A> {
                companion object {
                    @JvmStatic
                    inline fun <reified T : Throwable, R> catchOrThrow(f: () -> R): Outcome<T, R> =
                        catching<T, R, Outcome<T, R>>(f, ::Done, ::Failed)
                }
            }

            class Done<out A>(val value: A) : Outcome<Nothing, A>()

            class Failed<out E>(val error: E) : Outcome<E, Nothing>()

            inline fun <A, B> catchAll(block: () -> A, transform: (A) -> B, catch: (Throwable) -> B): B =
                try { transform(block()) } catch (e: Throwable) { catch(e) }

            inline fun <reified T : Throwable, A, B> catching(block: () -> A, transform: (A) -> B, catch: (T) -> B): B =
                catchAll(block, transform) { t: Throwable -> if (t is T) catch(t) else throw t }
            """,
        )
        verdicts["catchOrThrow"] shouldEqual Verdict(holdsMarker = true, simple = true)
    }

    @Test
    fun `delegation the scan cannot follow stays unclassifiable`() {
        val verdicts = verdicts(
            """
            package kettle.sample

            import kotlin.reflect.typeOf

            inline fun <reified T> isInstance(x: Any?): Boolean = x is T

            inline fun <reified T> typeName(): String = typeOf<T>().toString()

            inline fun <reified T> viaTypeOf(): String = typeName<T>()

            inline fun <reified T> viaNestedArgument(x: Any?): Boolean = isInstance<List<T>>(x)

            inline fun <reified T> viaNullableArgument(x: Any?): Boolean = isInstance<T?>(x)

            inline fun <reified T> viaOtherModule(xs: List<Any?>): List<T> = xs.filterIsInstance<T>()

            fun <R> plainRun(f: () -> R): R = f()

            inline fun <reified T> checkedLater(x: Any?): Boolean = plainRun { x is T }

            inline fun <reified T> viaRegeneratedLambda(x: Any?): Boolean = checkedLater<T>(x)
            """,
        )
        verdicts["viaTypeOf"] shouldEqual Verdict(holdsMarker = true, simple = false)
        verdicts["viaNestedArgument"] shouldEqual Verdict(holdsMarker = true, simple = false)
        verdicts["viaNullableArgument"] shouldEqual Verdict(holdsMarker = true, simple = false)
        verdicts["viaOtherModule"] shouldEqual Verdict(holdsMarker = true, simple = false)
        verdicts["viaRegeneratedLambda"]?.simple shouldEqual false
    }
}
