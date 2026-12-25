package kettle.sample

sealed class PrimitiveNode {
    abstract val value: Any?
}

data class BooleanNode(override val value: Boolean) : PrimitiveNode()

data class LongNode(override val value: Long) : PrimitiveNode()

data class DoubleNode(override val value: Double) : PrimitiveNode()

data class StringNode(override val value: String) : PrimitiveNode()
