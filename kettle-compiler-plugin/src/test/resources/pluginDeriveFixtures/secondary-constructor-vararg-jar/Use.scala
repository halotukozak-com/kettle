package kettle.consumer.ctorvararg

import kettle.sample.*

object Use:
  def run: String =
    val a = Missing("a")
    val b = Missing("b")
    val more = Seq[ValidationError](b, Missing("c"))
    List(
      new Invalid(a).errors.size,
      new Invalid(a, b, Missing("c")).errors.size,
      new Invalid(a, more*).errors.size,
      new Invalid(a, Array.empty[ValidationError]*).errors.size,
      Invalid(java.util.List.of[ValidationError](a, b)).errors.size
    ).mkString("|")
