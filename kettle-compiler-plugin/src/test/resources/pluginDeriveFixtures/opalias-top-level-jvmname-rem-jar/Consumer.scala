package kettle.consumer.toprem

import kettle.sample.*

object Consumer:
  def run: String =
    val total = new Expr[Integer]("total")
    val other = new Expr[Integer]("other")
    List((total % Integer.valueOf(3)).text, (total % other).text, total.mod(Integer.valueOf(7)).text).mkString("|")
