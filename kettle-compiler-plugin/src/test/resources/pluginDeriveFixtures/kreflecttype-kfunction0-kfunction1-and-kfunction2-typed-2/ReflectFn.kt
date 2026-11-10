package kettle.kreflect.fn

import kotlin.reflect.KFunction0
import kotlin.reflect.KFunction1
import kotlin.reflect.KFunction2

fun fortyTwo(): Int = 42
fun square(x: Int): Int = x * x
fun add(a: Int, b: Int): Int = a + b

object FunctionHandles {
    val fortyTwoRef: KFunction0<Int> = ::fortyTwo
    val squareRef: KFunction1<Int, Int> = ::square
    val addRef: KFunction2<Int, Int, Int> = ::add
}
