package kettle.consumer.rawresultsam

import halotukozak.kettle.runtime.boxResult
import kettle.sample.feed
import scala.collection.mutable.ListBuffer

object Consumer {
  def run: String = {
    val seen = ListBuffer[String]()
    feed { (raw: Object) =>
      val result = boxResult[Integer](raw)
      seen += result.toString
    }
    seen.mkString("|")
  }
}
