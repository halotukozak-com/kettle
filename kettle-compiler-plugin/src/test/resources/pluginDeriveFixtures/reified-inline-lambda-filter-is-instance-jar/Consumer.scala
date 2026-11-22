package kettle.consumer.inlinelambdafilter

import kettle.sample.Option
import kettle.sample.filterIsInstance

object Consumer {
  def run: String = {
    val str = new Option[Object]("text")
    val num = new Option[Object](Integer.valueOf(7))
    val none = new Option[Object](null)
    val options = List(
      filterIsInstance[String](str)().toString,
      filterIsInstance[String](num)().toString,
      filterIsInstance[Integer](num)().toString,
      filterIsInstance[String](none)().toString
    ).mkString(",")
    val source = new java.util.LinkedHashMap[String, Object]()
    source.put("a", "x")
    source.put("b", Integer.valueOf(1))
    source.put("c", "y")
    options + "|" + filterIsInstance[String, String](source)().toString + "|" + filterIsInstance[String, Integer](source)().toString
  }
}
