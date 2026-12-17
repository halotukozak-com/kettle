package kettle.consumer.valuemembers

import kettle.sample.*

object Consumer:
  def run: String =
    val it = many().iterator()
    val first = it.next()
    scala.List(
      small().toString,
      many().isEmpty(),
      none().isEmpty(),
      many().containsAll(sevens()),
      first,
      many().toString.nonEmpty
    ).mkString(" ")
