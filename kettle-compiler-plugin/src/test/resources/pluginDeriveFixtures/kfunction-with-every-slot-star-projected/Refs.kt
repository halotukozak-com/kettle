package kettle.kfunction.star

import kotlin.reflect.KFunction1

data class FuncRef(val function: KFunction1<*, *>) {
    fun label(): String = function.name

    companion object {
        fun of(function: KFunction1<*, *>): FuncRef = FuncRef(function)
    }
}

fun KFunction1<*, *>.toRef(): FuncRef = FuncRef(this)

fun square(x: Int): Int = x * x

object Refs {
    val squareRef: KFunction1<*, *> = ::square
}
