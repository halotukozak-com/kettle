package kettle.const3

class Cfg(val extra: Int) {
    fun total(): Int = DEFAULT + extra

    companion object {
        const val DEFAULT = 3
        const val TAG = "cfg"
    }
}
