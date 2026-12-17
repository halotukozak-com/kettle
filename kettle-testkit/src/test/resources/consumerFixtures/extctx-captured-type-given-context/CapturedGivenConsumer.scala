package kettle.consumer

import kettle.extctx.{describe, describePair, describeValue, Logger}

object CapturedGivenConsumer {
  given Logger with {
    def tag(): Int = 10
  }

  def run(): String =
    List(describe[List[String]](), describeValue[List[Int]](List(1)), describe[String](), describePair[List[String], Int]()).mkString("\n")
}
