package kettle.consumer

import kettle.sample.clsOf

object UseCls {
  def run: String = clsOf[String](classOf[String]).getName
}
