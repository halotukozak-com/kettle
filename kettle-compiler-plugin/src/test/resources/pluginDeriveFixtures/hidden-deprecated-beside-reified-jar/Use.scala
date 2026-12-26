package kettle.consumer.hiddenreified

import kettle.sample.{kindOf, visible}

object Use {
  def run: String = visible() + "," + kindOf[String]("x") + "," + kindOf[Int]("x")
}
