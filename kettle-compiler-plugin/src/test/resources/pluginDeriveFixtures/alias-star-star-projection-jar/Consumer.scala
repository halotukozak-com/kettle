package kettle.consumer.aliasstar

import kettle.sample.{propCount, propKeys, Props}

object Consumer {
  def run: String = {
    val count: Props[?, ?] => Int = propCount
    val counts = new java.util.HashMap[String, Integer]()
    counts.put("a", Integer.valueOf(1))
    counts.put("b", Integer.valueOf(2))
    val names = new java.util.HashMap[Integer, String]()
    names.put(Integer.valueOf(1), "one")
    List(propCount(counts), count(names), propKeys(counts)).mkString(",")
  }
}
