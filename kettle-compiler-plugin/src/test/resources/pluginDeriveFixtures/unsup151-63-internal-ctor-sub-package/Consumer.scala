package kettle.sample.sub

import kettle.sample.{Count, UserId, describe}

object Consumer {
  def run: String = {
    val id = UserId("u2")
    List(id.v, Count(4).n + 1, describe(id)).mkString("|")
  }
}
