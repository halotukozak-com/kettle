package kettle.consumer.primitive

import kettle.sample.{directNames, javaName, javaObjectName}

object Consumer {
  def run: String = {
    val derived = List(javaName[Int](), javaObjectName[Int](), javaName[String]()).mkString(",")
    s"$derived|${directNames()}"
  }
}
