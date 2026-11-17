package kettle.consumer

import kettle.sample.countOf

object UseCount {
  def run: String = countOf[String]("a").toString
}
