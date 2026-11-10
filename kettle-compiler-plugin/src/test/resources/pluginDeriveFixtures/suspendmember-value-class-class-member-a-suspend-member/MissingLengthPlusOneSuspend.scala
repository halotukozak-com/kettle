package kettle.consumer.suspend

import kettle.sample.Track

object MissingLengthPlusOneSuspend {
  def run: String = {
    val t = new Track()
    t.lengthPlusOneSuspend(???).toString
  }
}
