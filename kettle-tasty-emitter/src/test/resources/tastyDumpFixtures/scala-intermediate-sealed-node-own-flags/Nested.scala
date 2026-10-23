package kettle.ref

sealed trait Nested
sealed trait NestedChild extends Nested
case class NestedLeaf(x: Int) extends NestedChild
case class OtherNestedChild(y: Int) extends Nested
