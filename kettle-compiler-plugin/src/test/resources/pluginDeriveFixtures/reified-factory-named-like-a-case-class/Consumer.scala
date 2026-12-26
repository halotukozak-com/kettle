package kettle.consumer.reifiedcasefactory

import kettle.sample.Key

object Consumer {
  def run: String =
    val user = Key[String]("user")
    val count = Key[Int]("count")
    val viaCtor = Key[String]("plain", user.`type`)
    s"${user.name}:${user.`type`}|${count.name}:${count.`type`}|${viaCtor == user.copy(name = "plain")}"
}
