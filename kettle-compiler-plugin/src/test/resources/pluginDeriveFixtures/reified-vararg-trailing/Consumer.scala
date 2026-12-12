package kettle.consumer.reifiedvararg

import kettle.sample.countAfter
import kettle.sample.countOf

object Consumer {
  def run: String = List(
    countOf[String]().toString,
    countOf[String]("a", Integer.valueOf(1), "b").toString,
    countOf[Int](Integer.valueOf(1), Integer.valueOf(2), "c").toString,
    countAfter[String]("n=", "a", "b", Integer.valueOf(3))
  ).mkString(",")
}
