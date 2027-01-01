package kettle.consumer.initializer

import kettle.sample.{initializationCount, tagged}

object Consumer {
  def run: String = {
    tagged[String]()
    tagged[Int]()
    initializationCount().toString
  }
}
