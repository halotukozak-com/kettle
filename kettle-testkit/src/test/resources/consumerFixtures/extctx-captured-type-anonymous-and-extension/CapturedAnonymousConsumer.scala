package kettle.consumer

import kettle.extctx.{describeAnonymous, describeAt, Logger, Point}

object CapturedAnonymousConsumer {
  given Logger with {
    def tag(): Int = 3
  }

  def run(): String = describeAnonymous[Array[Int]]() + "\n" + describeAt[List[String]](Point(1, 2))(Nil)
}
