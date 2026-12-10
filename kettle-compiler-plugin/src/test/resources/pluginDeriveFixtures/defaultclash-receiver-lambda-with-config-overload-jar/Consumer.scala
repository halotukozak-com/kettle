package kettle.consumer.defaultclashdsl

import kettle.sample.reader

object Consumer {
  def run: String = reader().delimiter.toString
}
