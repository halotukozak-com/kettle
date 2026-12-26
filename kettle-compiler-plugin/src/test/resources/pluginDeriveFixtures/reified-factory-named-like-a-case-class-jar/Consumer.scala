package kettle.consumer.reifiedcasefactory

import kettle.sample.Key

object Consumer {
  def run: String =
    val user = Key[String]("user")
    val count = Key[Int]("count")
    s"${user.name}:${user.info.kotlinType}|${count.name}:${count.info.kotlinType}"
}
