package kettle.consumer.reified

import kettle.sample.classNameOfT

object Consumer {
  def run: String = classNameOfT[String]()
}
