package kettle.sample

sealed interface Nested
sealed interface NestedChild : Nested
data class LeafA(val a: Int) : NestedChild
data class LeafB(val b: Int) : NestedChild
data class OtherChild(val y: Int) : Nested
