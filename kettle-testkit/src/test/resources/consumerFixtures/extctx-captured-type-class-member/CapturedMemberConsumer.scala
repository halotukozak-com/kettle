package kettle.consumer

import kettle.extctx.{Describer, Logger}

object CapturedMemberConsumer {
  given Logger with {
    def tag(): Int = 10
  }

  def run(): String =
    val describer = Describer("member")
    List(describer.describeMember[List[String]](), describer.describeMember[Int]()).mkString("\n")
}
