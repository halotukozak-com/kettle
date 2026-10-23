package kettle.ref

sealed trait Result
case object Loading extends Result
case class Loaded(value: Int) extends Result
