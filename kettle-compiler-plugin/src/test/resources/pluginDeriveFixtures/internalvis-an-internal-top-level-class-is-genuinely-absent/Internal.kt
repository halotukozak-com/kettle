package kettle.sample

fun publicFun(): String = "public:" + internalFun()

internal fun internalFun(): String = "internal-value"

class Widget(val label: String) {
    fun publicMethod(): String = "widget:" + internalMethod()
    internal fun internalMethod(): String = "internal-method"
}

internal class InternalWidget(val x: Int)

internal val internalTopLevelVal: Int = 42
