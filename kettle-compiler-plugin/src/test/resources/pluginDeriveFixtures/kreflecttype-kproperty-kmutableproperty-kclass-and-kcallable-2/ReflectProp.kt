package kettle.kreflect.prop

import kotlin.reflect.KCallable
import kotlin.reflect.KClass
import kotlin.reflect.KMutableProperty0
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KMutableProperty2
import kotlin.reflect.KProperty0
import kotlin.reflect.KProperty1
import kotlin.reflect.KProperty2

val answer: Int = 42
var counter: Int = 0

class Box(var value: Int) {
    val doubled: Int get() = value * 2
}

object PropertyHandles {
    val answerRef: KProperty0<Int> = ::answer
    val counterRef: KMutableProperty0<Int> = ::counter
    val doubledRef: KProperty1<Box, Int> = Box::doubled
    val valueRef: KMutableProperty1<Box, Int> = Box::value
    val pairRef: KProperty2<Box, String, Int>? = null
    val mutablePairRef: KMutableProperty2<Box, String, Int>? = null
    val boxClass: KClass<Box> = Box::class
    val answerCallable: KCallable<Int> = ::answer
}
