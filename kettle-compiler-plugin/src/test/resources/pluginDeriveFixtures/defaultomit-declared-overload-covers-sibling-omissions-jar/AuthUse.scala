package kettle.consumer.auth

import kettle.sample.*

object AuthUse:
  def run: String =
    val c = new AuthConfig()
    c.basic("n", _.realm = "x")
    c.basic("n", "d", _.realm = "y")
    c.basic(_.realm = "z")
    c.log.toString
