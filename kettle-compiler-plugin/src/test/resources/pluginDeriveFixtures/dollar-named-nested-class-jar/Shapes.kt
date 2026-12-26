package kettle.dollar

class Holder {
    class `$inner`(val value: String) {
        fun describe(): String = "inner:$value"
    }
}
