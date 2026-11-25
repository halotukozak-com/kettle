package kettle.lateinit1

class Holder {
    lateinit var name: String

    fun isNameSet(): Boolean = ::name.isInitialized
}
