package kettle.extern1

external fun nativeAdd(a: Int, b: Int): Int

class Bridge {
    external fun nativeTwice(a: Int): Int

    fun plain(): Int = 7
}
