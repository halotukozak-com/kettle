package kettle.consumer.opalias

import kettle.sample.*

object Consumer:
  def run: String =
    import Ops.*
    val total = new Expr[Integer]("total")
    (total % Integer.valueOf(3)) + "|" + Ops.rem(total)(Integer.valueOf(4))
